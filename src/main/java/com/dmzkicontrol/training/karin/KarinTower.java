package com.dmzkicontrol.training.karin;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.training.TrainingKit;
import com.dragonminez.common.events.DMZEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Torre Karin, como no Dragon Ball:
 * <ul>
 *   <li><b>Subida</b>: agache na escada da torre (a escada invisivel do DMZ, la embaixo) e suba ate o Karin antes do
 *   tempo acabar. So com as maos: voar, nuvem, dash ou teletransporte encerram. 5 niveis, cada um com menos tempo.</li>
 *   <li><b>Agua Sagrada</b>: la em cima, agache e clique no Karin. Ele pula pela plataforma quando voce chega perto;
 *   um golpe que encoste nele vence (o Goku levou tres dias). Libera depois de subir sem voar.</li>
 * </ul>
 * Recompensa em TP pelo {@link TrainingKit#reward} (curva dos prazos e ganhos equilibrados juntos).
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class KarinTower {
    private static final ResourceLocation LADDER = new ResourceLocation("dragonminez", "invisible_ladder_block");
    private static final ResourceLocation KARIN = new ResourceLocation("dragonminez", "master_karin");
    private static final ResourceLocation TOWER_MUSIC = new ResourceLocation("dragonminez", "menu_music_9");
    private static final int MAX_LEVEL = 5;
    private static final String CLIMB_LEVEL = "karin_climb_level";
    private static final String CLIMB_BEST = "karin_climb_best";
    private static final String WATER_LEVEL = "karin_water_level";
    private static final String WATER_NEXT = "karin_water_next";
    /** Segundos da subida por nivel (a escada sobe 4 blocos/s: ~12 s so de escada). */
    private static final int[] CLIMB_SECONDS = {60, 45, 34, 26, 20};
    private static final int WATER_SECONDS = 60;
    private static final double[] WATER_REACT = {2.8, 3.3, 3.8, 4.3, 4.8};
    private static final double[] WATER_LEAP = {4.0, 4.5, 5.0, 5.5, 6.0};
    private static final int[] WATER_LEAP_TICKS = {9, 8, 7, 6, 5};
    private static final int[] WATER_REST_TICKS = {12, 9, 7, 5, 3};
    private static final double[] WATER_POINTS = {2.0, 2.5, 3.0, 3.5, 4.0};

    // ================================================================ subida

    private static final class Climb {
        final UUID player;
        final ServerLevel level;
        final int lvl;
        final double bottom, top;
        final int ladTop;
        final Vec3 karin;
        final long start, deadline;
        final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
        double best, lastClimbY;
        Vec3 last;
        int marks;

        Climb(ServerPlayer sp, int lvl, double bottom, int ladTop, double top, Vec3 karin) {
            this.player = sp.getUUID();
            this.level = sp.serverLevel();
            this.lvl = lvl;
            this.bottom = bottom;
            this.top = top;
            this.ladTop = ladTop;
            this.karin = karin;
            this.start = level.getGameTime();
            this.deadline = start + CLIMB_SECONDS[lvl - 1] * 20L;
            this.best = sp.getY();
            this.lastClimbY = sp.getY();
            this.last = sp.position();
        }

        /** Altura da escada (o DMZ termina a escada numa sala embaixo da plataforma do Karin). */
        double height() {
            return Math.max(1, ladTop + 1 - bottom);
        }
    }

    private static final Map<UUID, Climb> CLIMBS = new HashMap<>();
    private static final Map<UUID, Long> HINTED = new HashMap<>();

    private KarinTower() {}

    private static boolean isLadder(BlockState s) {
        return LADDER.equals(ForgeRegistries.BLOCKS.getKey(s.getBlock()));
    }

    private static boolean isKarin(Entity e) {
        return KARIN.equals(ForgeRegistries.ENTITY_TYPES.getKey(e.getType()));
    }

    /** O pe do jogador esta na escada da torre? Devolve o bloco da escada (ou null). */
    private static BlockPos ladderAt(ServerPlayer sp) {
        BlockPos p = sp.blockPosition();
        for (BlockPos q : new BlockPos[]{p, p.above(), p.north(), p.south(), p.east(), p.west()}) {
            if (isLadder(sp.level().getBlockState(q))) return q;
        }
        return null;
    }

    private static int ladderBottom(ServerLevel l, BlockPos at) {
        BlockPos.MutableBlockPos m = at.mutable();
        int y = at.getY();
        for (int i = 0; i < 80 && isLadder(l.getBlockState(m.setY(y - 1))); i++) y--;
        return y;
    }

    private static int ladderTop(ServerLevel l, BlockPos at) {
        BlockPos.MutableBlockPos m = at.mutable();
        int y = at.getY();
        for (int i = 0; i < 120 && isLadder(l.getBlockState(m.setY(y + 1))); i++) y++;
        return y;
    }

    private static Entity karinNear(ServerLevel l, Vec3 at, double r, double up) {
        return l.getEntities((Entity) null, new AABB(at.x - r, at.y - 8, at.z - r, at.x + r, at.y + up, at.z + r), KarinTower::isKarin)
                .stream().min(Comparator.comparingDouble(e -> e.position().distanceToSqr(at))).orElse(null);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) return;
        if (sp.tickCount % 5 != 0 || CLIMBS.containsKey(sp.getUUID()) || WATERS.containsKey(sp.getUUID())) return;
        if (!sp.onClimbable()) return;
        BlockPos lad = ladderAt(sp);
        if (lad == null) return;
        ServerLevel l = sp.serverLevel();
        int bottom = ladderBottom(l, lad);
        if (sp.getY() - bottom > 4) return;
        if (sp.isShiftKeyDown()) {
            startClimb(sp, lad, bottom, false);
            return;
        }
        long now = l.getGameTime();
        Long last = HINTED.get(sp.getUUID());
        if (last == null || now - last > 60) {
            HINTED.put(sp.getUUID(), now);
            sp.displayClientMessage(Component.translatable("training.dmzkicontrol.karin.hint").withStyle(ChatFormatting.YELLOW), true);
        }
    }

    static boolean startClimb(ServerPlayer sp, BlockPos lad, int bottom, boolean test) {
        ServerLevel l = sp.serverLevel();
        int ladTop = ladderTop(l, lad);
        Entity karin = karinNear(l, new Vec3(lad.getX() + 0.5, ladTop, lad.getZ() + 0.5), 16, 24);
        double top = karin != null ? karin.getY() : ladTop + 7;
        Vec3 kpos = karin != null ? karin.position() : new Vec3(lad.getX() + 0.5, top, lad.getZ() + 0.5);
        int lvl = Mth.clamp(TrainingKit.getInt(sp, CLIMB_LEVEL), 0, MAX_LEVEL - 1) + 1;
        Climb c = new Climb(sp, lvl, bottom, ladTop, top, kpos);
        CLIMBS.put(sp.getUUID(), c);
        c.bar.addPlayer(sp);
        TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.karin.climb.title", lvl).withStyle(ChatFormatting.GOLD),
                Component.translatable("training.dmzkicontrol.karin.climb.sub", CLIMB_SECONDS[lvl - 1]));
        l.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.9f, 1.0f);
        SoundEvent music = ForgeRegistries.SOUND_EVENTS.getValue(TOWER_MUSIC);
        if (music != null) {
            // "Climbing The Tower" do proprio DMZ, tocando do pe da torre (alcance de 64 blocos)
            l.playSound(null, lad.getX() + 0.5, bottom + c.height() / 2, lad.getZ() + 0.5, music, SoundSource.RECORDS, 4f, 1f);
        }
        return true;
    }

    private static void tickClimb(ServerPlayer sp, Climb c) {
        long now = c.level.getGameTime();
        if (!sp.isAlive() || sp.level() != c.level) {
            endClimb(sp, c, "left");
            return;
        }
        Vec3 pos = sp.position();
        if (pos.distanceTo(c.last) > 6 || sp.isPassenger()) {
            endClimb(sp, c, sp.isPassenger() ? "fly" : "teleport");
            return;
        }
        c.last = pos;
        if (sp.onClimbable() || sp.onGround()) c.lastClimbY = Math.max(c.lastClimbY, sp.getY());
        if (sp.getAbilities().flying || (!sp.onClimbable() && !sp.onGround() && sp.getY() > c.lastClimbY + 2.5)) {
            endClimb(sp, c, "fly");
            return;
        }
        c.best = Math.max(c.best, sp.getY());
        if (sp.getY() < c.best - 8) {
            endClimb(sp, c, "fall");
            return;
        }
        if (sp.getY() >= c.ladTop + 0.5) {
            endClimb(sp, c, "win");
            return;
        }
        if (now > c.deadline) {
            endClimb(sp, c, "time");
            return;
        }
        double frac = Mth.clamp((sp.getY() - c.bottom) / c.height(), 0, 1);
        int mark = (int) (frac * 4);
        if (mark > c.marks && mark < 4) {
            c.marks = mark;
            c.level.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8f, 1.0f + mark * 0.25f);
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2 / 16;
                c.level.sendParticles(sp, ParticleTypes.END_ROD, true, sp.getX() + Math.cos(a) * 1.4, sp.getY() + 0.8, sp.getZ() + Math.sin(a) * 1.4, 1, 0, 0.05, 0, 0.01);
            }
        }
        long left = Math.max(0, c.deadline - now);
        c.bar.setProgress((float) frac);
        c.bar.setColor(left < (c.deadline - c.start) / 4 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
        c.bar.setName(Component.translatable("training.dmzkicontrol.karin.climb.bar", c.lvl, MAX_LEVEL,
                (int) Math.max(0, sp.getY() - c.bottom), (int) c.height(), (left + 19) / 20));
    }

    private static void endClimb(ServerPlayer sp, Climb c, String why) {
        CLIMBS.remove(c.player);
        c.bar.removeAllPlayers();
        sp.connection.send(new ClientboundStopSoundPacket(TOWER_MUSIC, SoundSource.RECORDS));
        boolean win = why.equals("win");
        double frac = Mth.clamp((c.best - c.bottom) / c.height(), 0, 1);
        long ticks = c.level.getGameTime() - c.start;
        String secs = String.format(java.util.Locale.ROOT, "%.1f", ticks / 20.0);
        int done = TrainingKit.getInt(sp, CLIMB_LEVEL);
        long tp;
        if (win) {
            arrive(sp, c);
            boolean first = c.lvl > done;
            tp = TrainingKit.reward(sp, (1.0 + 0.4 * c.lvl) * (first ? 2.0 : 1.0));
            if (first) TrainingKit.putInt(sp, CLIMB_LEVEL, c.lvl);
            int best = TrainingKit.getInt(sp, CLIMB_BEST);
            boolean record = best <= 0 || ticks < best;
            if (record) TrainingKit.putInt(sp, CLIMB_BEST, (int) ticks);
            c.level.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.1f);
            c.level.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 0.2, sp.getZ(), 20, 0.6, 0.1, 0.6, 0.03);
            TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.karin.climb.end.win").withStyle(ChatFormatting.GOLD),
                    Component.translatable("training.dmzkicontrol.karin.climb.end_time", secs));
            sp.sendSystemMessage(Component.translatable(record ? "training.dmzkicontrol.karin.climb.summary_record" : "training.dmzkicontrol.karin.climb.summary",
                    c.lvl, secs, tp).withStyle(ChatFormatting.YELLOW));
            if (first && c.lvl < MAX_LEVEL) sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.karin.climb.next", c.lvl + 1).withStyle(ChatFormatting.GREEN));
            if (done < 1) sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.karin.water.unlocked").withStyle(ChatFormatting.AQUA));
        } else {
            tp = frac > 0.1 && !why.equals("teleport") && !why.equals("fly") ? TrainingKit.reward(sp, 0.4 * frac) : 0;
            TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.karin.climb.end." + why).withStyle(ChatFormatting.RED),
                    Component.translatable("training.dmzkicontrol.karin.climb.end_height", (int) (c.best - c.bottom), (int) c.height()));
            if (tp > 0) sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.karin.climb.partial", (int) (c.best - c.bottom), (int) c.height(), tp).withStyle(ChatFormatting.YELLOW));
        }
    }

    /**
     * No DMZ a escada acaba numa sala debaixo da plataforma (o resto so voando): quem chega no topo da escada sai no
     * piso, ao lado do Karin.
     */
    private static void arrive(ServerPlayer sp, Climb c) {
        Entity karin = karinNear(c.level, c.karin, 6, 6);
        if (karin == null) return;
        List<Vec3> spots = platform(c.level, karin.blockPosition());
        Vec3 at = spots.stream().filter(v -> v.distanceTo(karin.position()) >= 2.5)
                .min(Comparator.comparingDouble(v -> v.distanceTo(karin.position()))).orElse(null);
        if (at == null) return;
        c.level.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 0.5, sp.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
        Vec3 look = karin.position().subtract(at);
        sp.teleportTo(c.level, at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90f, 0f);
        sp.fallDistance = 0;
    }

    // ================================================================ Agua Sagrada

    private static final class Water {
        final UUID player;
        final ServerLevel level;
        final int lvl;
        final int karinId;
        final Vec3 home;
        final boolean hadNoAi;
        final List<Vec3> spots;
        final long end;
        final int total;
        final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        Vec3 from, to;
        long leapStart, leapEnd, nextMove;
        Vec3 last;
        int airTicks;

        Water(ServerPlayer sp, Entity karin, int lvl, boolean hadNoAi, List<Vec3> spots) {
            this.player = sp.getUUID();
            this.level = sp.serverLevel();
            this.lvl = lvl;
            this.karinId = karin.getId();
            this.home = karin.position();
            this.hadNoAi = hadNoAi;
            this.spots = spots;
            this.total = WATER_SECONDS * 20;
            this.end = level.getGameTime() + total;
            this.last = sp.position();
        }
    }

    private static final Map<UUID, Water> WATERS = new HashMap<>();

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer sp) || !sp.isShiftKeyDown() || !isKarin(event.getTarget())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Water old = WATERS.get(sp.getUUID());
        if (old != null) {
            endWater(sp, old, "left");
            return;
        }
        startWater(sp, event.getTarget(), false);
    }

    static void startWater(ServerPlayer sp, Entity karin, boolean test) {
        if (!test && TrainingKit.getInt(sp, CLIMB_LEVEL) < 1) {
            sp.displayClientMessage(Component.translatable("training.dmzkicontrol.karin.water.need_climb").withStyle(ChatFormatting.GOLD), false);
            return;
        }
        int now = (int) (sp.server.overworld().getGameTime() / 20);
        int wait = TrainingKit.getInt(sp, WATER_NEXT) - now;
        if (!test && wait > 0) {
            String time = wait >= 60 ? (wait / 60) + " min" : wait + " s";
            sp.displayClientMessage(Component.translatable("training.dmzkicontrol.karin.water.rest", time).withStyle(ChatFormatting.GOLD), false);
            return;
        }
        for (Water w : WATERS.values()) {
            if (w.karinId == karin.getId()) {
                sp.displayClientMessage(Component.translatable("training.dmzkicontrol.karin.water.busy").withStyle(ChatFormatting.GOLD), false);
                return;
            }
        }
        List<Vec3> spots = platform(sp.serverLevel(), karin.blockPosition());
        if (spots.size() < 6) {
            sp.displayClientMessage(Component.translatable("training.dmzkicontrol.karin.not_found").withStyle(ChatFormatting.GOLD), false);
            return;
        }
        int lvl = Mth.clamp(TrainingKit.getInt(sp, WATER_LEVEL), 0, MAX_LEVEL - 1) + 1;
        boolean hadNoAi = karin instanceof Mob m && m.isNoAi();
        if (karin instanceof Mob m) m.setNoAi(true);
        Water w = new Water(sp, karin, lvl, hadNoAi, spots);
        w.nextMove = w.level.getGameTime() + 10;
        WATERS.put(sp.getUUID(), w);
        w.bar.addPlayer(sp);
        TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.karin.water.title", lvl).withStyle(ChatFormatting.AQUA),
                Component.translatable("training.dmzkicontrol.karin.water.sub", WATER_SECONDS));
        w.level.playSound(null, karin.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1f, 1f);
    }

    /** Chao livre da plataforma do Karin (ate 11 blocos dele, na mesma altura): onde ele pode pousar. */
    private static List<Vec3> platform(ServerLevel l, BlockPos home) {
        List<Vec3> out = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -11; dx <= 11; dx++) {
            for (int dz = -11; dz <= 11; dz++) {
                if (dx * dx + dz * dz > 121) continue;
                for (int dy = -1; dy <= 1; dy++) {
                    int x = home.getX() + dx, y = home.getY() + dy, z = home.getZ() + dz;
                    if (!l.getBlockState(m.set(x, y - 1, z)).isFaceSturdy(l, m, net.minecraft.core.Direction.UP)) continue;
                    if (!l.getBlockState(m.set(x, y, z)).getCollisionShape(l, m).isEmpty()) continue;
                    if (!l.getBlockState(m.set(x, y + 1, z)).getCollisionShape(l, m).isEmpty()) continue;
                    out.add(new Vec3(x + 0.5, y, z + 0.5));
                    break;
                }
            }
        }
        return out;
    }

    private static void tickWater(ServerPlayer sp, Water w) {
        long now = w.level.getGameTime();
        Entity k = w.level.getEntity(w.karinId);
        if (k == null || !k.isAlive() || !sp.isAlive() || sp.level() != w.level) {
            endWater(sp, w, "left");
            return;
        }
        Vec3 pos = sp.position();
        if (pos.distanceTo(w.last) > 8 || sp.isPassenger()) {
            endWater(sp, w, "fly");
            return;
        }
        w.last = pos;
        if (sp.getAbilities().flying) {
            endWater(sp, w, "fly");
            return;
        }
        boolean high = !sp.onGround() && sp.getY() > w.home.y + 3;
        w.airTicks = high ? w.airTicks + 1 : 0;
        if (w.airTicks > 20) {
            endWater(sp, w, "fly");
            return;
        }
        if (sp.getY() < w.home.y - 3 || pos.distanceTo(w.home) > 16) {
            endWater(sp, w, "fall");
            return;
        }
        if (now >= w.end) {
            endWater(sp, w, "time");
            return;
        }
        if (sp.getBoundingBox().inflate(0.15).intersects(k.getBoundingBox())) {
            endWater(sp, w, "win");
            return;
        }
        moveKarin(sp, w, k, now);
        float frac = Mth.clamp((w.end - now) / (float) w.total, 0f, 1f);
        w.bar.setProgress(frac);
        w.bar.setColor(frac < 0.25f ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE);
        w.bar.setName(Component.translatable("training.dmzkicontrol.karin.water.bar", w.lvl, MAX_LEVEL, (int) ((w.end - now + 19) / 20)));
    }

    private static void moveKarin(ServerPlayer sp, Water w, Entity k, long now) {
        int i = w.lvl - 1;
        if (w.to != null) {
            double t = Mth.clamp((now - w.leapStart) / (double) Math.max(1, w.leapEnd - w.leapStart), 0, 1);
            double arc = 4 * 1.1 * t * (1 - t);
            Vec3 p = w.from.lerp(w.to, t).add(0, arc, 0);
            k.setDeltaMovement(p.subtract(k.position()));
            k.moveTo(p.x, p.y, p.z, k.getYRot(), 0f);
            if (t >= 1) {
                w.to = null;
                k.setDeltaMovement(Vec3.ZERO);
                w.nextMove = now + WATER_REST_TICKS[i];
            }
            return;
        }
        // olha para o jogador, sossegado
        Vec3 look = sp.position().subtract(k.position());
        k.setYRot((float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90f);
        k.setYHeadRot(k.getYRot());
        if (now < w.nextMove || sp.position().distanceTo(k.position()) > WATER_REACT[i]) return;
        Vec3 best = null;
        double bestScore = -1e9;
        for (int n = 0; n < 24; n++) {
            Vec3 c = w.spots.get(sp.getRandom().nextInt(w.spots.size()));
            double d = c.distanceTo(k.position());
            if (d < 2.5 || d > WATER_LEAP[i] + 1.5) continue;
            double score = c.distanceTo(sp.position()) + sp.getRandom().nextDouble() * 0.8;
            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        if (best == null) return;
        w.from = k.position();
        w.to = best;
        w.leapStart = now;
        w.leapEnd = now + WATER_LEAP_TICKS[i];
        w.level.playSound(null, k.blockPosition(), SoundEvents.CAT_AMBIENT, SoundSource.NEUTRAL, 0.35f, 1.4f);
        w.level.sendParticles(ParticleTypes.CLOUD, w.from.x, w.from.y + 0.1, w.from.z, 5, 0.2, 0.05, 0.2, 0.02);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Water w = WATERS.get(sp.getUUID());
        if (w == null || event.getTarget().getId() != w.karinId) return;
        event.setCanceled(true);
        if (sp.distanceTo(event.getTarget()) <= 4.0) endWater(sp, w, "win");
    }

    /** Durante a Agua Sagrada ninguem machuca o Karin. */
    @SubscribeEvent
    public static void onHurt(LivingAttackEvent event) {
        if (WATERS.isEmpty() || !isKarin(event.getEntity())) return;
        for (Water w : WATERS.values()) {
            if (w.karinId == event.getEntity().getId()) {
                event.setCanceled(true);
                return;
            }
        }
    }

    private static void endWater(ServerPlayer sp, Water w, String why) {
        WATERS.remove(w.player);
        w.bar.removeAllPlayers();
        Entity k = w.level.getEntity(w.karinId);
        if (k != null) {
            k.setDeltaMovement(Vec3.ZERO);
            k.moveTo(w.home.x, w.home.y, w.home.z, k.getYRot(), 0f);
            if (k instanceof Mob m) m.setNoAi(w.hadNoAi);
        }
        boolean win = why.equals("win");
        int done = TrainingKit.getInt(sp, WATER_LEVEL);
        int clock = (int) (sp.server.overworld().getGameTime() / 20);
        if (win) {
            boolean first = w.lvl > done;
            long tp = TrainingKit.reward(sp, WATER_POINTS[w.lvl - 1] * (first ? 2.0 : 1.0));
            if (first) TrainingKit.putInt(sp, WATER_LEVEL, w.lvl);
            TrainingKit.putInt(sp, WATER_NEXT, clock + 600);
            w.level.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.2f);
            w.level.playSound(null, sp.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1f, 1.3f);
            w.level.sendParticles(ParticleTypes.SPLASH, sp.getX(), sp.getY() + 1.2, sp.getZ(), 30, 0.4, 0.3, 0.4, 0.1);
            w.level.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1, sp.getZ(), 12, 0.4, 0.5, 0.4, 0.03);
            TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.karin.water.end.win").withStyle(ChatFormatting.AQUA),
                    Component.translatable("training.dmzkicontrol.karin.water.end_sub", w.lvl));
            sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.karin.water.summary", w.lvl, tp).withStyle(ChatFormatting.YELLOW));
            if (first && w.lvl < MAX_LEVEL) sp.sendSystemMessage(Component.translatable("training.dmzkicontrol.karin.water.next", w.lvl + 1).withStyle(ChatFormatting.GREEN));
        } else {
            if (!why.equals("left")) TrainingKit.putInt(sp, WATER_NEXT, clock + 10);
            TrainingKit.title(sp, Component.translatable("training.dmzkicontrol.karin.water.end." + why).withStyle(ChatFormatting.RED),
                    Component.translatable("training.dmzkicontrol.karin.water.end_sub", w.lvl));
        }
    }

    // ================================================================ comuns

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || (CLIMBS.isEmpty() && WATERS.isEmpty())) return;
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        for (Climb c : new ArrayList<>(CLIMBS.values())) {
            ServerPlayer sp = server.getPlayerList().getPlayer(c.player);
            if (sp == null) {
                CLIMBS.remove(c.player);
                c.bar.removeAllPlayers();
            } else tickClimb(sp, c);
        }
        for (Water w : new ArrayList<>(WATERS.values())) {
            ServerPlayer sp = server.getPlayerList().getPlayer(w.player);
            if (sp == null) {
                WATERS.remove(w.player);
                w.bar.removeAllPlayers();
                Entity k = w.level.getEntity(w.karinId);
                if (k != null) {
                    k.moveTo(w.home.x, w.home.y, w.home.z, k.getYRot(), 0f);
                    if (k instanceof Mob m) m.setNoAi(w.hadNoAi);
                }
            } else tickWater(sp, w);
        }
    }

    @SubscribeEvent
    public static void onDash(DMZEvent.PlayerDashEvent event) {
        ServerPlayer sp = event.getPlayer();
        if (sp == null || !event.isCancelable()) return;
        if (!CLIMBS.containsKey(sp.getUUID()) && !WATERS.containsKey(sp.getUUID())) return;
        event.setCanceled(true);
        sp.displayClientMessage(Component.translatable("training.dmzkicontrol.karin.no_dash").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        HINTED.remove(id);
        Climb c = CLIMBS.remove(id);
        if (c != null) c.bar.removeAllPlayers();
        Water w = WATERS.remove(id);
        if (w != null) {
            w.bar.removeAllPlayers();
            Entity k = w.level.getEntity(w.karinId);
            if (k != null) {
                k.moveTo(w.home.x, w.home.y, w.home.z, k.getYRot(), 0f);
                if (k instanceof Mob m) m.setNoAi(w.hadNoAi);
            }
        }
    }

    // ================================================================ teste

    /** /dmzkarin subida: leva ao pe da escada da torre mais perto e comeca. */
    static int testClimb(ServerPlayer sp) {
        Entity karin = karinNear(sp.serverLevel(), sp.position(), 96, 160);
        if (karin == null) return notFound(sp);
        ServerLevel l = sp.serverLevel();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockPos k = karin.blockPosition();
        for (int dy = 4; dy <= 20; dy++) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    if (!isLadder(l.getBlockState(m.set(k.getX() + dx, k.getY() - dy, k.getZ() + dz)))) continue;
                    int bottom = ladderBottom(l, m);
                    BlockPos foot = new BlockPos(m.getX(), bottom, m.getZ());
                    sp.teleportTo(l, foot.getX() + 0.5, bottom, foot.getZ() + 0.5, sp.getYRot(), 0f);
                    startClimb(sp, foot, bottom, true);
                    return 1;
                }
            }
        }
        return notFound(sp);
    }

    /** Botao do dialogo do Karin: a Agua Sagrada com as regras normais (subida feita, descanso), perto dele. */
    static int playerWater(ServerPlayer sp) {
        Entity karin = karinNear(sp.serverLevel(), sp.position(), 10, 10);
        if (karin == null) return notFound(sp);
        Water old = WATERS.get(sp.getUUID());
        if (old != null) {
            endWater(sp, old, "left");
            return 1;
        }
        startWater(sp, karin, false);
        return 1;
    }

    /** /dmzkarin agua: leva para perto do Karin e comeca, sem pedir a subida nem o descanso. */
    static int testWater(ServerPlayer sp) {
        Entity karin = karinNear(sp.serverLevel(), sp.position(), 96, 160);
        if (karin == null) return notFound(sp);
        List<Vec3> spots = platform(sp.serverLevel(), karin.blockPosition());
        Vec3 at = spots.stream().filter(v -> v.distanceTo(karin.position()) > 4).findFirst().orElse(karin.position());
        sp.teleportTo(sp.serverLevel(), at.x, at.y, at.z, sp.getYRot(), 0f);
        startWater(sp, karin, true);
        return 1;
    }

    private static int notFound(ServerPlayer sp) {
        sp.displayClientMessage(Component.translatable("training.dmzkicontrol.karin.not_found").withStyle(ChatFormatting.GOLD), false);
        return 0;
    }
}
