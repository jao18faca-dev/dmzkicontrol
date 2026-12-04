package com.dmzkicontrol.training;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.network.KiControlNetwork;
import com.dmzkicontrol.network.TrainBlastS2C;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Treino do Piccolo (o do Gohan no deserto): agache e clique com o botao direito no Piccolo. Ele dispara
 * rajadas cada vez mais rapidas - uma, duas, em leque, em sequencia, vindo dos lados - e fecha com o
 * Makankosappo: carrega na testa, a mira trava (linha fina no ar) e o raio sai num estalo. Desvie de tudo.
 * Sem tecla nova: e so se mexer. 5 niveis; cada vitoria sobe um.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PiccoloDodge {
    private static final String LEVEL_KEY = "piccolo_level";
    private static final String BEST_KEY = "piccolo_best";
    private static final int VOLLEYS = 8;
    private static final int MAX_LEVEL = 5;

    private static final class Blast {
        final int id;
        Vec3 from, dir;
        final double speed;
        final float size;
        long launch;
        boolean fired;
        /** Leque: 0 = vai no jogador; 1 / -1 = abre para um lado. */
        int wide;

        Blast(int id, Vec3 from, double speed, float size, long launch) {
            this.id = id;
            this.from = from;
            this.speed = speed;
            this.size = size;
            this.launch = launch;
        }
    }

    private static final class Session {
        final UUID player;
        final int masterId;
        final ServerLevel level;
        final int lvl;
        final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
        final List<Blast> blasts = new ArrayList<>();
        int volley = -1;
        long nextVolley;
        int fired, dodged, hits;
        // Makankosappo
        long beamFire = -1, beamLock = -1;
        Vec3 beamFrom, beamDir;

        Session(ServerPlayer sp, Entity master, int lvl) {
            this.player = sp.getUUID();
            this.masterId = master.getId();
            this.level = sp.serverLevel();
            this.lvl = lvl;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static int nextId = 1;

    private PiccoloDodge() {}

    // ------------------------------------------------------------ inicio

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer sp) || !sp.isShiftKeyDown()) return;
        Entity target = event.getTarget();
        if (!TrainingKit.isMaster(target, "master_piccolo")) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        begin(sp, target);
    }

    /** Comeca (ou para) a esquiva. Chamado pelo botao da aba Treinar do Piccolo (5.3). */
    public static void begin(ServerPlayer sp, Entity target) {
        Session old = SESSIONS.get(sp.getUUID());
        if (old != null) {
            end(sp, old, "stopped");
            return;
        }
        int lvl = Mth.clamp(TrainingKit.getInt(sp, LEVEL_KEY), 0, MAX_LEVEL - 1) + 1;
        Session s = new Session(sp, target, lvl);
        SESSIONS.put(sp.getUUID(), s);
        s.bar.addPlayer(sp);
        s.nextVolley = s.level.getGameTime() + 60;
        TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.piccolo.title", lvl).withStyle(ChatFormatting.GREEN),
                Component.translatable("training.dmzkicontrol.piccolo.sub"));
        TrainingKit.sound(s.level, target.blockPosition(), "dragonminez:ki_charge_loop", 0.6f, 0.8f);
    }

    // ------------------------------------------------------------ ritmo das ondas

    private static double speed(Session s) {
        return 0.75 + 0.12 * s.lvl;
    }

    private static int charge(Session s) {
        return Math.max(7, 15 - s.lvl);
    }

    private static int gap(Session s) {
        return Math.max(18, 38 - 4 * s.lvl);
    }

    /** Monta a onda i: quantas rajadas, de onde saem e quando. */
    private static void volley(ServerPlayer sp, Session s, LivingEntity master, int i, long now) {
        Vec3 hand = hand(master);
        Vec3 side = side(master, sp);
        int ch = charge(s);
        double v = speed(s);
        switch (i) {
            case 0, 1 -> add(s, sp, hand, v, 0.55f, now + ch);
            case 2 -> {
                add(s, sp, hand, v, 0.55f, now + ch);
                add(s, sp, hand, v, 0.55f, now + ch + 7);
            }
            case 3 -> {
                // leque: a do meio no jogador, duas abrindo para os lados (desvio e por cima ou para tras)
                add(s, sp, hand, v, 0.55f, now + ch);
                add(s, sp, hand.add(side.scale(0.6)), v, 0.5f, now + ch).wide = 1;
                add(s, sp, hand.add(side.scale(-0.6)), v, 0.5f, now + ch).wide = -1;
            }
            case 4 -> {
                for (int k = 0; k < 5; k++) add(s, sp, hand, v * 1.05, 0.45f, now + ch + k * 5L);
            }
            case 5 -> {
                // dos dois lados ao mesmo tempo: ele some e aparece, as rajadas vem cruzando
                add(s, sp, hand.add(side.scale(4)).add(0, 1.5, 0), v, 0.55f, now + ch + 2);
                add(s, sp, hand.add(side.scale(-4)).add(0, 1.5, 0), v, 0.55f, now + ch + 8);
            }
            case 6 -> {
                for (int k = 0; k < 7; k++) add(s, sp, hand.add(side.scale((k % 2 == 0 ? 1 : -1) * 0.5)), v * 1.12, 0.45f, now + ch + k * 4L);
            }
            default -> {
                // Makankosappo: carrega 2,5 s; a mira trava 0,4 s antes do disparo
                Vec3 head = master.position().add(0, master.getBbHeight() * 0.92, 0);
                s.beamFrom = head;
                s.beamFire = now + 50;
                s.beamLock = s.beamFire - 8;
                send(sp, new TrainBlastS2C(TrainBlastS2C.BEAM_CHARGE, 0, head.x, head.y, head.z, 0, 0, 0, 0, 0.35f, s.beamFire, master.getId()));
                TrainingKit.sound(s.level, master.blockPosition(), "dragonminez:ki_charge_loop", 0.8f, 1.4f);
                sp.displayClientMessage(Component.translatable("training.dmzkicontrol.piccolo.makanko").withStyle(ChatFormatting.YELLOW), true);
                return;
            }
        }
        master.swing(InteractionHand.MAIN_HAND, true);
    }

    /** Uma rajada nova: aparece carregando na mao e sai no tick {@code launch}, mirando onde o jogador estiver. */
    private static Blast add(Session s, ServerPlayer sp, Vec3 from, double speed, float size, long launch) {
        Blast b = new Blast(nextId++, from, speed, size, launch);
        s.blasts.add(b);
        send(sp, new TrainBlastS2C(TrainBlastS2C.CHARGE, b.id, from.x, from.y, from.z, 0, 0, 0, 0, size, launch, 0));
        return b;
    }

    // ------------------------------------------------------------ relogio

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SESSIONS.isEmpty()) return;
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            ServerPlayer sp = server.getPlayerList().getPlayer(s.player);
            if (sp == null) {
                SESSIONS.remove(s.player);
                s.bar.removeAllPlayers();
                continue;
            }
            tick(sp, s);
        }
    }

    private static void tick(ServerPlayer sp, Session s) {
        long now = s.level.getGameTime();
        Entity me = s.level.getEntity(s.masterId);
        if (!(me instanceof LivingEntity master) || !master.isAlive()) {
            end(sp, s, "stopped");
            return;
        }
        if (!sp.isAlive() || sp.level() != s.level || sp.distanceToSqr(master) > 44 * 44) {
            end(sp, s, "left");
            return;
        }
        if (sp.getHealth() < sp.getMaxHealth() * 0.15f) {
            end(sp, s, "fainted");
            return;
        }
        face(master, sp);
        Vec3 chest = sp.position().add(0, sp.getBbHeight() * 0.55, 0);

        // as rajadas: saem na hora, voam reto e o servidor confere se passaram pelo corpo
        for (Blast b : new ArrayList<>(s.blasts)) {
            if (!b.fired) {
                if (now < b.launch) continue;
                b.fired = true;
                Vec3 aim = b.wide != 0 ? spread(b.from, chest, b.wide) : chest;
                b.dir = aim.subtract(b.from).normalize();
                b.launch = now;
                s.fired++;
                send(sp, new TrainBlastS2C(TrainBlastS2C.FIRE, b.id, b.from.x, b.from.y, b.from.z,
                        (float) b.dir.x, (float) b.dir.y, (float) b.dir.z, (float) b.speed, b.size, now, 0));
                TrainingKit.sound(s.level, BlockPos.containing(b.from), "dragonminez:kiblast_shoot", 0.7f, 1.1f + s.lvl * 0.04f);
                continue;
            }
            double age = now - b.launch;
            Vec3 p = b.from.add(b.dir.scale(b.speed * age));
            Vec3 q = b.from.add(b.dir.scale(b.speed * Math.max(0, age - 1)));
            if (distToSegment(chest, q, p) < 0.7 + b.size * 0.4) {
                s.blasts.remove(b);
                s.hits++;
                float dmg = sp.getMaxHealth() * (0.05f + 0.01f * s.lvl);
                sp.hurt(s.level.damageSources().indirectMagic(master, master), dmg);
                send(sp, new TrainBlastS2C(TrainBlastS2C.POP, b.id, p.x, p.y, p.z, 0, 0, 0, 0, 1.2f, now, 1));
                TrainingKit.sound(s.level, sp.blockPosition(), "dragonminez:ki_explosion_impact", 0.7f, 1.2f);
            } else if (b.speed * age > 48) {
                s.blasts.remove(b);
                s.dodged++;
                send(sp, new TrainBlastS2C(TrainBlastS2C.POP, b.id, p.x, p.y, p.z, 0, 0, 0, 0, 0, now, 0));
            }
        }

        // Makankosappo
        if (s.beamFire >= 0) {
            if (now <= s.beamLock || s.beamDir == null) {
                s.beamDir = chest.subtract(s.beamFrom).normalize();
            }
            if (now >= s.beamLock && now < s.beamFire && now % 2 == 0) {
                // mira travada: linha fina no ar ate onde o jogador estava
                DustParticleOptions line = new DustParticleOptions(new Vector3f(1f, 0.85f, 0.2f), 0.45f);
                for (double k = 1; k < 30; k += 1.0) {
                    Vec3 p = s.beamFrom.add(s.beamDir.scale(k));
                    s.level.sendParticles(sp, line, true, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                }
            }
            if (now == s.beamFire) {
                send(sp, new TrainBlastS2C(TrainBlastS2C.BEAM_FIRE, 0, s.beamFrom.x, s.beamFrom.y, s.beamFrom.z,
                        (float) s.beamDir.x, (float) s.beamDir.y, (float) s.beamDir.z, 0, 0.5f, now, 16));
                TrainingKit.sound(s.level, master.blockPosition(), "dragonminez:laserbeam", 1f, 0.8f);
                s.fired++;
                Vec3 rel = chest.subtract(s.beamFrom);
                double along = Math.max(0, rel.dot(s.beamDir));
                if (rel.subtract(s.beamDir.scale(along)).length() < 1.0) {
                    s.hits++;
                    sp.hurt(s.level.damageSources().indirectMagic(master, master), sp.getMaxHealth() * (0.12f + 0.02f * s.lvl));
                    s.level.sendParticles(ParticleTypes.CRIT, chest.x, chest.y, chest.z, 14, 0.3, 0.4, 0.3, 0.3);
                } else {
                    s.dodged++;
                    sp.displayClientMessage(Component.translatable("training.dmzkicontrol.piccolo.makanko_dodged").withStyle(ChatFormatting.GOLD), true);
                }
                master.swing(InteractionHand.MAIN_HAND, true);
            }
            if (now > s.beamFire + 20) {
                s.beamFire = -1;
                s.beamDir = null;
            }
        }

        // proxima onda
        if (s.volley < VOLLEYS - 1) {
            boolean busy = s.beamFire >= 0;
            for (Blast b : s.blasts) if (!b.fired) busy = true;
            if (!busy && now >= s.nextVolley) {
                s.volley++;
                volley(sp, s, master, s.volley, now);
                s.nextVolley = now + gap(s) + charge(s) + 30;
            }
        } else if (s.blasts.isEmpty() && s.beamFire < 0) {
            end(sp, s, s.hits <= allowedHits(s) ? "win" : "fail");
            return;
        }
        bar(s);
    }

    private static int allowedHits(Session s) {
        return Math.max(1, 5 - s.lvl);
    }

    private static Vec3 spread(Vec3 from, Vec3 chest, int sign) {
        // leque: mira um pouco para o lado do jogador (a do meio e que vai nele)
        Vec3 d = chest.subtract(from);
        Vec3 side = new Vec3(-d.z, 0, d.x).normalize();
        return chest.add(side.scale(sign * 2.2));
    }

    private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len2 = ab.lengthSqr();
        if (len2 < 1e-9) return p.distanceTo(a);
        double t = Mth.clamp(p.subtract(a).dot(ab) / len2, 0, 1);
        return p.distanceTo(a.add(ab.scale(t)));
    }

    private static Vec3 hand(LivingEntity m) {
        Vec3 fwd = Vec3.directionFromRotation(0, m.getYRot());
        return m.position().add(0, m.getBbHeight() * 0.62, 0).add(fwd.scale(0.7));
    }

    private static Vec3 side(LivingEntity m, ServerPlayer sp) {
        Vec3 d = sp.position().subtract(m.position());
        return new Vec3(-d.z, 0, d.x).normalize();
    }

    private static void face(LivingEntity m, ServerPlayer sp) {
        Vec3 d = sp.position().subtract(m.position());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
        m.setYRot(yaw);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
    }

    private static void bar(Session s) {
        int total = VOLLEYS;
        s.bar.setProgress(Mth.clamp((s.volley + 1) / (float) total, 0f, 1f));
        s.bar.setColor(s.hits > allowedHits(s) ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.GREEN);
        s.bar.setName(Component.translatable("training.dmzkicontrol.piccolo.bar", s.lvl, Math.max(0, s.volley + 1), total, s.dodged, s.hits, allowedHits(s)));
    }

    private static void send(ServerPlayer sp, TrainBlastS2C m) {
        KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp), m);
    }

    // ------------------------------------------------------------ fim

    private static void end(ServerPlayer sp, Session s, String why) {
        SESSIONS.remove(s.player);
        s.bar.removeAllPlayers();
        send(sp, new TrainBlastS2C(TrainBlastS2C.CLEAR, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
        boolean win = why.equals("win");
        double points = 0.07 * s.dodged + (win ? 0.5 + 0.35 * s.lvl : 0);
        long tp = TrainingKit.reward(sp, points);
        if (win && s.lvl < MAX_LEVEL) TrainingKit.putInt(sp, LEVEL_KEY, s.lvl);
        boolean record = win && s.lvl > TrainingKit.getInt(sp, BEST_KEY);
        if (record) TrainingKit.putInt(sp, BEST_KEY, s.lvl);
        TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.piccolo.end." + why).withStyle(win ? ChatFormatting.GOLD : ChatFormatting.RED),
                Component.translatable("training.dmzkicontrol.piccolo.end_sub", s.dodged, s.fired));
        sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.piccolo.summary", s.dodged, s.hits, tp).withStyle(ChatFormatting.YELLOW));
        if (win && s.lvl < MAX_LEVEL) sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.piccolo.next", s.lvl + 1).withStyle(ChatFormatting.GREEN));
        if (win) s.level.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.2f);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Session s = SESSIONS.remove(event.getEntity().getUUID());
        if (s != null) s.bar.removeAllPlayers();
    }
}
