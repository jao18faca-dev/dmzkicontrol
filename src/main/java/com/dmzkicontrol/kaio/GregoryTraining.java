package com.dmzkicontrol.kaio;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.training.TrainingKit;
import com.dragonminez.common.events.DMZEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * O segundo treino do Senhor Kaio, depois do Bubbles: acertar o grilo Gregory. Ele pula para longe quando voce chega
 * perto, cada vez mais rapido e mais longe; um golpe que encoste nele vence. A pe, sem voar, sem dash e sem
 * teletransporte, como o Goku na gravidade 10x. Comeca pela aba "Treinar" do Senhor Kaio ou por /dmzkaio gregory.
 * O Gregory e o do DMZ Sparking (modelo e entidade dele); sem o Sparking o treino fica indisponivel.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GregoryTraining {
    private static final ResourceLocation GREGORY = new ResourceLocation("dmzsparking", "saga_gregory");
    private static final String TAG = "dmzkicontrol_gregory";
    private static final String LEVEL_KEY = "gregory_level";

    /** Maior nivel do Gregory ja vencido (0 = nunca). */
    public static int levelDone(ServerPlayer sp) {
        return TrainingKit.getInt(sp, LEVEL_KEY);
    }
    private static final String NEXT_KEY = "gregory_next";
    private static final int MAX_LEVEL = 5;
    private static final int SECONDS = 60;
    private static final int REST_SECONDS = 600;
    private static final int FAIL_REST_SECONDS = 10;
    /** Por nivel: distancia que o assusta, comprimento do pulo, ticks do pulo, ticks parado entre pulos. */
    private static final double[] REACT = {3.6, 4.2, 4.8, 5.4, 6.0};
    private static final double[] LEAP = {5.0, 6.0, 7.0, 8.0, 9.0};
    private static final int[] LEAP_TICKS = {11, 10, 9, 8, 7};
    private static final int[] REST_TICKS = {14, 11, 8, 6, 4};
    private static final double[] POINTS = {1.5, 2.0, 2.5, 3.0, 3.5};
    private static final double AREA = 13;

    private static final class Session {
        final UUID player;
        final ServerLevel level;
        final int lvl;
        final Vec3 home;
        final long end;
        final int total;
        final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
        int gregoryId = -1;
        Vec3 from, to;
        long leapStart, leapEnd, nextMove;
        Vec3 last;
        int airTicks;
        long nextChirp;

        Session(ServerPlayer sp, Vec3 home, int lvl) {
            this.player = sp.getUUID();
            this.level = sp.serverLevel();
            this.lvl = lvl;
            this.home = home;
            this.total = SECONDS * 20;
            this.end = level.getGameTime() + total;
            this.last = sp.position();
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    /** Gregory que sai de cena: id -> tick em que some. */
    private static final Map<Integer, Long> LEAVING = new HashMap<>();

    private GregoryTraining() {}

    public static boolean available() {
        return ForgeRegistries.ENTITY_TYPES.containsKey(GREGORY);
    }

    private static int clockSeconds(ServerPlayer sp) {
        return (int) (sp.server.overworld().getGameTime() / 20);
    }

    // ------------------------------------------------------------ inicio

    /** Comeca o treino com o Gregory em volta de {@code home} (a casa do Senhor Kaio). */
    public static void tryStart(ServerPlayer sp, Vec3 home, boolean test) {
        if (SESSIONS.containsKey(sp.getUUID())) {
            end(sp, SESSIONS.get(sp.getUUID()), "left");
            return;
        }
        if (!available()) {
            sp.displayClientMessage(Component.translatable("training.dmzkicontrol.gregory.no_sparking").withStyle(ChatFormatting.RED), false);
            return;
        }
        if (!test && BubblesTraining.levelDone(sp) < 1) {
            sp.displayClientMessage(Component.translatable("training.dmzkicontrol.gregory.need_bubbles").withStyle(ChatFormatting.GOLD), false);
            return;
        }
        int wait = TrainingKit.getInt(sp, NEXT_KEY) - clockSeconds(sp);
        if (!test && wait > 0) {
            String time = wait >= 60 ? (wait / 60) + " min" : wait + " s";
            sp.displayClientMessage(Component.translatable("training.dmzkicontrol.gregory.rest", time).withStyle(ChatFormatting.GOLD), false);
            return;
        }
        for (Session o : SESSIONS.values()) {
            if (o.level == sp.serverLevel() && o.home.distanceTo(home) < 40) {
                sp.displayClientMessage(Component.translatable("training.dmzkicontrol.gregory.busy").withStyle(ChatFormatting.GOLD), false);
                return;
            }
        }
        int lvl = Mth.clamp(TrainingKit.getInt(sp, LEVEL_KEY), 0, MAX_LEVEL - 1) + 1;
        Session s = new Session(sp, home, lvl);
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(GREGORY);
        Entity g = type == null ? null : type.create(s.level);
        if (g == null) {
            sp.displayClientMessage(Component.translatable("training.dmzkicontrol.gregory.no_sparking").withStyle(ChatFormatting.RED), false);
            return;
        }
        // nasce a uns 5 blocos do jogador, do lado da casa
        Vec3 away = sp.position().subtract(home);
        double ang = away.horizontalDistanceSqr() < 0.01 ? sp.getRandom().nextDouble() * Math.PI * 2 : Math.atan2(away.z, away.x) + Math.PI;
        Vec3 spot = ground(s, sp.position().add(Math.cos(ang) * 5, 0, Math.sin(ang) * 5));
        if (spot == null) spot = ground(s, home);
        if (spot == null) spot = sp.position();
        g.moveTo(spot.x, spot.y, spot.z, (float) Math.toDegrees(ang) - 90f, 0f);
        g.setNoGravity(true);
        g.setInvulnerable(true);
        g.setSilent(true);
        g.addTag(TAG);
        if (g instanceof Mob m) {
            m.setNoAi(true);
            m.setPersistenceRequired();
        }
        s.level.addFreshEntity(g);
        s.gregoryId = g.getId();
        s.nextMove = s.level.getGameTime() + 20;
        SESSIONS.put(sp.getUUID(), s);
        s.bar.addPlayer(sp);
        TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.gregory.title", lvl).withStyle(ChatFormatting.GREEN),
                Component.translatable("training.dmzkicontrol.gregory.sub", SECONDS));
        s.level.playSound(null, g.blockPosition(), SoundEvents.SILVERFISH_AMBIENT, SoundSource.NEUTRAL, 0.8f, 1.9f);
        s.level.sendParticles(ParticleTypes.CLOUD, spot.x, spot.y + 0.3, spot.z, 10, 0.3, 0.1, 0.3, 0.02);
    }

    /** Chao em (x, z) perto da altura da casa; null se for parede, telhado ou buraco. */
    private static Vec3 ground(Session s, Vec3 at) {
        int x = Mth.floor(at.x), z = Mth.floor(at.z);
        if (!s.level.isLoaded(new BlockPos(x, Mth.floor(s.home.y), z))) return null;
        int y = s.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(y - s.home.y) > 4) return null;
        return new Vec3(x + 0.5, y, z + 0.5);
    }

    // ------------------------------------------------------------ relogio

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        if (!LEAVING.isEmpty()) leave(server);
        if (SESSIONS.isEmpty()) return;
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            ServerPlayer sp = server.getPlayerList().getPlayer(s.player);
            if (sp == null) {
                SESSIONS.remove(s.player);
                s.bar.removeAllPlayers();
                Entity g = s.level.getEntity(s.gregoryId);
                if (g != null) g.discard();
                continue;
            }
            tick(sp, s);
        }
    }

    private static void tick(ServerPlayer sp, Session s) {
        long now = s.level.getGameTime();
        Entity g = s.level.getEntity(s.gregoryId);
        if (g == null || !g.isAlive()) {
            end(sp, s, "lost");
            return;
        }
        String fail = check(sp, s, now);
        if (fail != null) {
            end(sp, s, fail);
            return;
        }
        move(sp, s, g, now);
        float frac = Mth.clamp((s.end - now) / (float) s.total, 0f, 1f);
        s.bar.setProgress(frac);
        s.bar.setColor(frac < 0.25f ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.GREEN);
        s.bar.setName(Component.translatable("training.dmzkicontrol.gregory.bar", s.lvl, MAX_LEVEL, (int) Math.max(0, (s.end - now + 19) / 20),
                (int) Math.round(sp.position().distanceTo(g.position()))));
    }

    /** null = tudo certo; senao, o motivo da falha. */
    private static String check(ServerPlayer sp, Session s, long now) {
        if (!sp.isAlive() || sp.level() != s.level) return "left";
        if (now >= s.end) return "time";
        Vec3 pos = sp.position();
        double moved = pos.subtract(s.last).horizontalDistance();
        s.last = pos;
        if (moved > 10.0 || sp.isPassenger()) return "teleport";
        if (sp.getAbilities().flying) return "fly";
        int ground = s.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sp.getBlockX(), sp.getBlockZ());
        boolean high = !sp.onGround() && !sp.isInWater() && sp.getY() > ground + 4;
        s.airTicks = high ? s.airTicks + 1 : 0;
        if (s.airTicks > 30) return "fly";
        if (pos.distanceTo(s.home) > 45) return "lost";
        return null;
    }

    /** O Gregory: pula para longe quando voce chega perto; parado, da pulinhos e canta. */
    private static void move(ServerPlayer sp, Session s, Entity g, long now) {
        int i = s.lvl - 1;
        if (s.to != null) {
            double t = Mth.clamp((now - s.leapStart) / (double) Math.max(1, s.leapEnd - s.leapStart), 0, 1);
            double len = s.from.distanceTo(s.to);
            double arc = 4 * (0.6 + len * 0.16) * t * (1 - t);
            Vec3 p = s.from.lerp(s.to, t).add(0, arc, 0);
            Vec3 step = p.subtract(g.position());
            g.moveTo(p.x, p.y, p.z, g.getYRot(), 0f);
            g.setDeltaMovement(step);
            if (now % 2 == 0) s.level.sendParticles(ParticleTypes.WHITE_ASH, p.x, p.y + 0.4, p.z, 2, 0.1, 0.1, 0.1, 0);
            if (t >= 1) {
                s.to = null;
                g.setDeltaMovement(Vec3.ZERO);
                s.nextMove = now + REST_TICKS[i];
                s.level.sendParticles(ParticleTypes.CLOUD, p.x, p.y + 0.1, p.z, 4, 0.2, 0.05, 0.2, 0.01);
            }
            return;
        }
        double d = sp.position().distanceTo(g.position());
        if (now >= s.nextChirp) {
            s.nextChirp = now + 30 + sp.getRandom().nextInt(30);
            s.level.playSound(null, g.blockPosition(), SoundEvents.SILVERFISH_AMBIENT, SoundSource.NEUTRAL, 0.5f, 1.8f + sp.getRandom().nextFloat() * 0.3f);
        }
        if (now < s.nextMove) return;
        if (d < REACT[i]) {
            leap(sp, s, g, now, LEAP[i], LEAP_TICKS[i], true);
        } else if (sp.getRandom().nextInt(40) == 0) {
            // pulinho a toa, de provocacao
            leap(sp, s, g, now, 1.5, 6, false);
        }
    }

    private static void leap(ServerPlayer sp, Session s, Entity g, long now, double len, int ticks, boolean flee) {
        Vec3 here = g.position();
        Vec3 best = null;
        double bestScore = -1e9;
        double base = sp.getRandom().nextDouble() * Math.PI * 2;
        for (int k = 0; k < 14; k++) {
            double a = base + k * Math.PI * 2 / 14;
            double l = len * (0.75 + sp.getRandom().nextDouble() * 0.35);
            Vec3 c = ground(s, here.add(Math.cos(a) * l, 0, Math.sin(a) * l));
            if (c == null || c.distanceTo(s.home) > AREA) continue;
            double score = flee ? c.distanceTo(sp.position()) - 0.4 * c.distanceTo(s.home) : sp.getRandom().nextDouble();
            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        if (best == null) best = ground(s, s.home);
        if (best == null) return;
        s.from = here;
        s.to = best;
        s.leapStart = now;
        s.leapEnd = now + ticks;
        Vec3 dir = best.subtract(here);
        g.setYRot((float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90f);
        g.setYHeadRot(g.getYRot());
        s.level.playSound(null, g.blockPosition(), SoundEvents.RABBIT_JUMP, SoundSource.NEUTRAL, flee ? 0.9f : 0.5f, 1.6f + s.lvl * 0.06f);
        if (flee) s.level.sendParticles(ParticleTypes.CLOUD, here.x, here.y + 0.1, here.z, 6, 0.25, 0.05, 0.25, 0.03);
    }

    // ------------------------------------------------------------ o golpe

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        Entity target = event.getTarget();
        if (!target.getTags().contains(TAG)) return;
        event.setCanceled(true);
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Session s = SESSIONS.get(sp.getUUID());
        if (s == null || s.gregoryId != target.getId()) return;
        if (sp.distanceTo(target) > 4.5) return;
        end(sp, s, "win");
    }

    /** Ninguem machuca o Gregory do treino (rajadas, outros mods). */
    @SubscribeEvent
    public static void onHurt(LivingAttackEvent event) {
        if (event.getEntity().getTags().contains(TAG)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onDash(DMZEvent.PlayerDashEvent event) {
        ServerPlayer sp = event.getPlayer();
        if (sp == null || !SESSIONS.containsKey(sp.getUUID()) || !event.isCancelable()) return;
        event.setCanceled(true);
        sp.displayClientMessage(Component.translatable("training.dmzkicontrol.gregory.no_dash").withStyle(ChatFormatting.RED), true);
    }

    // ------------------------------------------------------------ fim

    private static void end(ServerPlayer sp, Session s, String why) {
        SESSIONS.remove(s.player);
        s.bar.removeAllPlayers();
        boolean win = why.equals("win");
        Entity g = s.level.getEntity(s.gregoryId);
        long now = s.level.getGameTime();
        if (g != null) {
            g.setDeltaMovement(Vec3.ZERO);
            Vec3 p = g.position();
            if (win) {
                s.level.playSound(null, g.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.45f, 1.7f);
                s.level.sendParticles(ParticleTypes.CRIT, p.x, p.y + 0.6, p.z, 24, 0.3, 0.3, 0.3, 0.3);
                s.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y + 1.1, p.z, 12, 0.25, 0.1, 0.25, 0.05);
            }
            LEAVING.put(g.getId(), now + (win ? 50 : 20));
        }
        int first = TrainingKit.getInt(sp, LEVEL_KEY);
        long tp = 0;
        if (win) {
            boolean isFirst = s.lvl > first;
            tp = TrainingKit.reward(sp, POINTS[s.lvl - 1] * (isFirst ? 2.0 : 1.0));
            if (isFirst) TrainingKit.putInt(sp, LEVEL_KEY, s.lvl);
            TrainingKit.putInt(sp, NEXT_KEY, clockSeconds(sp) + REST_SECONDS);
            s.level.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.3f);
        } else if (!why.equals("left")) {
            TrainingKit.putInt(sp, NEXT_KEY, clockSeconds(sp) + FAIL_REST_SECONDS);
            s.level.playSound(null, sp.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.6f, 1.2f);
        }
        TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.gregory.end." + why).withStyle(win ? ChatFormatting.GREEN : ChatFormatting.RED),
                Component.translatable("training.dmzkicontrol.gregory.end_sub", s.lvl));
        if (win) {
            sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.gregory.summary", s.lvl, tp).withStyle(ChatFormatting.YELLOW));
            if (s.lvl > first && s.lvl < MAX_LEVEL) sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.gregory.next", s.lvl + 1).withStyle(ChatFormatting.GREEN));
            if (s.lvl > first && s.lvl == MAX_LEVEL) sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.gregory.master").withStyle(ChatFormatting.GOLD));
        }
    }

    private static void leave(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        var it = LEAVING.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (now < e.getValue()) continue;
            it.remove();
            for (ServerLevel l : server.getAllLevels()) {
                Entity g = l.getEntity(e.getKey());
                if (g != null && g.getTags().contains(TAG)) {
                    Vec3 p = g.position();
                    l.sendParticles(ParticleTypes.POOF, p.x, p.y + 0.4, p.z, 8, 0.2, 0.2, 0.2, 0.02);
                    g.discard();
                }
            }
        }
    }

    /** Gregory de treino que ficou salvo no mundo (servidor fechou no meio): some ao carregar. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(TAG)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Session s = SESSIONS.remove(event.getEntity().getUUID());
        if (s == null) return;
        s.bar.removeAllPlayers();
        Entity g = s.level.getEntity(s.gregoryId);
        if (g != null) g.discard();
    }
}
