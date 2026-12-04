package com.dmzkicontrol.training;

import com.dmzkicontrol.KiControlMod;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Treino do Mestre Kame (a entrega de leite do Goku e do Kuririn): agache e clique com o botao direito no
 * Mestre Kame. Com o casco nas costas (lentidao), passe pelos pontos de entrega marcados no terreno - colunas de
 * luz que dao para ver de longe - e volte ate ele antes do tempo acabar. Sem voar: e a pe, nadando e pulando.
 * 5 niveis: mais pontos, mais longe, casco mais pesado.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MilkRun {
    private static final String LEVEL_KEY = "roshi_level";
    private static final String BEST_KEY = "roshi_best";
    private static final int MAX_LEVEL = 5;

    private static final class Session {
        final UUID player;
        final int roshiId;
        final ServerLevel level;
        final int lvl;
        final List<Vec3> points = new ArrayList<>();
        final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        int next;
        long legStart, deadline;
        int airTicks;
        Vec3 last;

        Session(ServerPlayer sp, Entity roshi, int lvl) {
            this.player = sp.getUUID();
            this.roshiId = roshi.getId();
            this.level = sp.serverLevel();
            this.lvl = lvl;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private MilkRun() {}

    // ------------------------------------------------------------ inicio

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer sp) || !sp.isShiftKeyDown()) return;
        Entity roshi = event.getTarget();
        if (!TrainingKit.isMaster(roshi, "master_roshi")) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        begin(sp, roshi);
    }

    /** Comeca (ou para, se ja estiver correndo) a entrega. Chamado pelo botao da aba Treinar do Mestre Kame (5.3). */
    public static void begin(ServerPlayer sp, Entity roshi) {
        Session old = SESSIONS.get(sp.getUUID());
        if (old != null) {
            end(sp, old, "stopped");
            return;
        }
        int lvl = Mth.clamp(TrainingKit.getInt(sp, LEVEL_KEY), 0, MAX_LEVEL - 1) + 1;
        Session s = new Session(sp, roshi, lvl);
        route(s, roshi.position(), sp.getRandom());
        SESSIONS.put(sp.getUUID(), s);
        s.bar.addPlayer(sp);
        s.last = sp.position();
        startLeg(sp, s);
        TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.roshi.title", lvl).withStyle(ChatFormatting.GOLD),
                Component.translatable("training.dmzkicontrol.roshi.sub", s.points.size() - 1));
        s.level.playSound(null, sp.blockPosition(), SoundEvents.ARMOR_EQUIP_TURTLE, SoundSource.PLAYERS, 1f, 0.8f);
    }

    /** Caminho em volta do Mestre Kame: cada ponto um pouco mais longe, sem sair de 90 blocos dele; o ultimo e ele. */
    private static void route(Session s, Vec3 home, RandomSource r) {
        int n = 3 + s.lvl;
        double ang = r.nextDouble() * Math.PI * 2;
        Vec3 p = home;
        for (int i = 0; i < n; i++) {
            ang += (r.nextDouble() - 0.5) * 1.6;
            double dist = 18 + r.nextDouble() * 10 + s.lvl * 2;
            Vec3 q = p.add(Math.cos(ang) * dist, 0, Math.sin(ang) * dist);
            if (q.distanceTo(home) > 90) {
                // vira de volta para casa
                ang = Math.atan2(home.z - p.z, home.x - p.x) + (r.nextDouble() - 0.5);
                q = p.add(Math.cos(ang) * dist, 0, Math.sin(ang) * dist);
            }
            int y = s.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(q.x), Mth.floor(q.z));
            p = new Vec3(Math.floor(q.x) + 0.5, y, Math.floor(q.z) + 0.5);
            s.points.add(p);
        }
        s.points.add(home);
    }

    private static int amp(Session s) {
        return Math.min(2, (s.lvl - 1) / 2);
    }

    private static void startLeg(ServerPlayer sp, Session s) {
        long now = s.level.getGameTime();
        Vec3 from = s.next == 0 ? sp.position() : s.points.get(s.next - 1);
        Vec3 to = s.points.get(s.next);
        double dist = Math.sqrt(Math.pow(to.x - from.x, 2) + Math.pow(to.z - from.z, 2)) + Math.abs(to.y - from.y) * 1.5;
        // a pe, correndo com o casco: ~5 blocos/s menos a lentidao, com folga que diminui a cada nivel
        double speed = 5.0 * (1 - 0.15 * (amp(s) + 1));
        double secs = dist / speed * (1.45 - 0.06 * s.lvl) + 3;
        s.legStart = now;
        s.deadline = now + Math.round(secs * 20);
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
        if (!sp.isAlive() || sp.level() != s.level) {
            end(sp, s, "left");
            return;
        }
        // o casco: lentidao renovada sem bolinhas na tela
        if (now % 20 == 0) sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, amp(s), false, false, true));
        // sem voar e sem teletransporte
        if (sp.isPassenger() || (s.last != null && sp.position().distanceTo(s.last) > 9)) {
            end(sp, s, "teleport");
            return;
        }
        s.last = sp.position();
        int ground = s.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sp.getBlockX(), sp.getBlockZ());
        boolean flying = !sp.onGround() && !sp.isInWater() && !sp.onClimbable() && sp.getY() > ground + 2.5;
        s.airTicks = flying ? s.airTicks + 1 : 0;
        if (s.airTicks == 20) sp.displayClientMessage(Component.translatable("training.dmzkicontrol.roshi.nofly").withStyle(ChatFormatting.RED), true);
        if (s.airTicks > 60) {
            end(sp, s, "flew");
            return;
        }
        Vec3 target = s.points.get(s.next);
        boolean last = s.next == s.points.size() - 1;
        if (last) {
            Entity roshi = s.level.getEntity(s.roshiId);
            if (roshi != null) target = roshi.position();
        }
        marker(sp, s, target, true, now);
        if (!last) marker(sp, s, s.points.get(s.next + 1), false, now);
        double dx = sp.getX() - target.x, dz = sp.getZ() - target.z;
        if (dx * dx + dz * dz < (last ? 9 : 6.25) && Math.abs(sp.getY() - target.y) < 4) {
            if (last) {
                end(sp, s, "win");
                return;
            }
            s.next++;
            s.level.playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 0.9f + s.next * 0.08f);
            s.level.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.x, target.y + 1, target.z, 12, 0.6, 0.6, 0.6, 0);
            sp.displayClientMessage(Component.translatable(s.next == s.points.size() - 1 ? "training.dmzkicontrol.roshi.back" : "training.dmzkicontrol.roshi.point",
                    s.next, s.points.size() - 1).withStyle(ChatFormatting.YELLOW), true);
            startLeg(sp, s);
        } else if (now > s.deadline) {
            end(sp, s, "time");
            return;
        }
        bar(sp, s, now, target);
    }

    /** Ponto de entrega: anel no chao e uma coluna de luz (a do proximo ponto, mais fraca). */
    private static void marker(ServerPlayer sp, Session s, Vec3 p, boolean main, long now) {
        if (now % (main ? 3 : 8) != 0) return;
        DustParticleOptions ring = new DustParticleOptions(main ? new Vector3f(1f, 0.85f, 0.25f) : new Vector3f(0.7f, 0.7f, 0.7f), main ? 1.2f : 0.8f);
        int pts = main ? 16 : 8;
        for (int i = 0; i < pts; i++) {
            double a = i * Math.PI * 2 / pts + now * 0.05;
            s.level.sendParticles(sp, ring, true, p.x + Math.cos(a) * 1.6, p.y + 0.15, p.z + Math.sin(a) * 1.6, 1, 0, 0, 0, 0);
        }
        int h = main ? 14 : 8;
        for (int y = 0; y < h; y += main ? 1 : 2) {
            s.level.sendParticles(sp, main ? ParticleTypes.END_ROD : ParticleTypes.WHITE_ASH, true, p.x, p.y + 0.5 + y, p.z, 1, 0.05, 0.1, 0.05, 0);
        }
    }

    private static void bar(ServerPlayer sp, Session s, long now, Vec3 target) {
        float frac = Mth.clamp((s.deadline - now) / (float) Math.max(1, s.deadline - s.legStart), 0f, 1f);
        s.bar.setProgress(frac);
        s.bar.setColor(frac < 0.25f ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
        int dist = (int) Math.sqrt(Math.pow(sp.getX() - target.x, 2) + Math.pow(sp.getZ() - target.z, 2));
        s.bar.setName(Component.translatable("training.dmzkicontrol.roshi.bar", s.lvl, s.next, s.points.size() - 1, dist,
                (int) Math.max(0, (s.deadline - now) / 20)));
    }

    // ------------------------------------------------------------ fim

    private static void end(ServerPlayer sp, Session s, String why) {
        SESSIONS.remove(s.player);
        s.bar.removeAllPlayers();
        sp.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        boolean win = why.equals("win");
        int done = win ? s.points.size() - 1 : s.next;
        double points = 0.12 * done + (win ? 0.6 + 0.3 * s.lvl : 0);
        long tp = TrainingKit.reward(sp, points);
        if (win && s.lvl < MAX_LEVEL) TrainingKit.putInt(sp, LEVEL_KEY, s.lvl);
        if (win && s.lvl > TrainingKit.getInt(sp, BEST_KEY)) TrainingKit.putInt(sp, BEST_KEY, s.lvl);
        TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.roshi.end." + why).withStyle(win ? ChatFormatting.GOLD : ChatFormatting.RED),
                Component.translatable("training.dmzkicontrol.roshi.end_sub", done, s.points.size() - 1));
        sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.roshi.summary", done, tp).withStyle(ChatFormatting.YELLOW));
        if (win && s.lvl < MAX_LEVEL) sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.roshi.next", s.lvl + 1).withStyle(ChatFormatting.GREEN));
        if (win) s.level.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.2f);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Session s = SESSIONS.remove(event.getEntity().getUUID());
        if (s != null) s.bar.removeAllPlayers();
    }
}
