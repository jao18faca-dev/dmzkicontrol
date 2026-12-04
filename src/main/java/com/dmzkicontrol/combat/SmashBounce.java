package com.dmzkicontrol.combat;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.network.CombatFxS2C;
import com.dmzkicontrol.network.ComboHitS2C;
import com.dmzkicontrol.network.KiControlNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Quicar na parede e no chao (combate aberto, 5.5): o inimigo arremessado pelo golpe pesado que bate numa parede ou
 * no chao com forca racha o lugar (rachaduras so desenhadas, nenhum bloco sai), levanta a poeira do proprio bloco,
 * fica tonto um instante e volta quicando na direcao de quem bateu. A perseguicao (dash) fica liberada de novo e o
 * proximo golpe tira mais, como nas lutas do anime em que o inimigo afunda na montanha e o heroi ja esta em cima.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SmashBounce {
    private static final class Flight {
        UUID attacker;
        long start, until;
        Vec3 vel = Vec3.ZERO;
        boolean wall, ground;
    }

    /** Rachadura desenhada: id de quem "quebra" (um por bloco), lugar, tick em que some. */
    private record Crack(int id, BlockPos pos, long until) {}

    private static final Map<Integer, Flight> FLYING = new HashMap<>();
    private static final Map<ServerLevel, List<Crack>> CRACKS = new HashMap<>();
    private static int crackIds;

    /** Velocidade minima (blocos/tick) para rachar a parede; no chao vale a queda. */
    private static final double WALL_SPEED = 0.55, GROUND_SPEED = 0.32;

    private SmashBounce() {}

    /** Chamado pelo golpe pesado ({@link CombatFlow}): acompanha o voo do inimigo por 3 s. */
    static void track(ServerPlayer sp, LivingEntity victim, long now) {
        if (victim instanceof Player || !KiControlConfig.get().combat.impactFeel) return; // o voo do jogador e do cliente dele
        Flight f = new Flight();
        f.attacker = sp.getUUID();
        f.start = now;
        f.until = now + 60;
        f.vel = victim.getDeltaMovement();
        FLYING.put(victim.getId(), f);
    }

    /**
     * Antes do movimento de cada tick: o choque do tick anterior ja marcou {@code horizontalCollision}/{@code onGround}
     * e zerou a velocidade no eixo da batida; a velocidade guardada e a de antes do choque.
     */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (FLYING.isEmpty()) return;
        LivingEntity v = event.getEntity();
        if (v.level().isClientSide()) return;
        Flight f = FLYING.get(v.getId());
        if (f == null) return;
        long now = v.level().getGameTime();
        if (!v.isAlive() || now > f.until || (f.wall && f.ground)) {
            FLYING.remove(v.getId());
            return;
        }
        Vec3 before = f.vel, after = v.getDeltaMovement();
        if (now > f.start + 1) {
            double hs = before.horizontalDistance();
            if (!f.wall && v.horizontalCollision && hs > WALL_SPEED) {
                f.wall = true;
                wall(v, f, before, after, hs);
                after = v.getDeltaMovement();
            } else if (!f.ground && v.onGround() && Math.max(-before.y, hs * 0.6) > GROUND_SPEED && now > f.start + 3) {
                f.ground = true;
                ground(v, f, before);
                after = v.getDeltaMovement();
            }
        }
        f.vel = after;
    }

    private static void wall(LivingEntity v, Flight f, Vec3 before, Vec3 after, double hs) {
        ServerLevel level = (ServerLevel) v.level();
        // o eixo que bateu e o que perdeu a velocidade no choque
        boolean xHit = Math.abs(before.x) > 1e-3 && Math.abs(after.x) < Math.abs(before.x) * 0.5;
        boolean zHit = Math.abs(before.z) > 1e-3 && Math.abs(after.z) < Math.abs(before.z) * 0.5;
        if (!xHit && !zHit) {
            if (Math.abs(before.x) >= Math.abs(before.z)) xHit = true;
            else zHit = true;
        }
        Direction face = xHit && (!zHit || Math.abs(before.x) >= Math.abs(before.z))
                ? (before.x > 0 ? Direction.EAST : Direction.WEST)
                : (before.z > 0 ? Direction.SOUTH : Direction.NORTH);
        double half = v.getBbWidth() / 2 + 0.4;
        Vec3 mid = v.position().add(0, v.getBbHeight() * 0.5, 0);
        BlockPos hit = BlockPos.containing(mid.add(face.getStepX() * half, 0, face.getStepZ() * half));
        if (!solid(level, hit)) hit = BlockPos.containing(v.position().add(face.getStepX() * half, 0.5, face.getStepZ() * half));
        if (!solid(level, hit)) hit = hit.above();
        if (!solid(level, hit)) return; // bateu numa quina fina: sem rachadura
        BlockState state = level.getBlockState(hit);
        double power = Math.min(1.6, hs);
        double radius = 0.9 + v.getBbWidth() * 0.5 + power * 0.6;
        crackPlane(level, hit, face, radius);
        Vec3 c = Vec3.atCenterOf(hit).add(-face.getStepX() * 0.55, 0, -face.getStepZ() * 0.55);
        burst(level, c, state, power, false);
        // volta quicando para longe da parede, na direcao de quem bateu
        Vec3 back = new Vec3(-face.getStepX(), 0, -face.getStepZ());
        v.setDeltaMovement(back.scale(0.32 + 0.22 * power).add(0, 0.28, 0));
        v.hurtMarked = true;
        after(v, f, level);
    }

    private static void ground(LivingEntity v, Flight f, Vec3 before) {
        ServerLevel level = (ServerLevel) v.level();
        BlockPos under = BlockPos.containing(v.getX(), v.getY() - 0.2, v.getZ());
        if (!solid(level, under)) under = under.below();
        if (!solid(level, under)) return;
        BlockState state = level.getBlockState(under);
        double fall = Math.min(1.4, Math.max(-before.y, before.horizontalDistance() * 0.6));
        double radius = 0.8 + v.getBbWidth() * 0.5 + fall * 1.1;
        crackPlane(level, under, Direction.UP, radius);
        burst(level, Vec3.atCenterOf(under).add(0, 0.55, 0), state, fall, true);
        // quica para cima, perdendo a maior parte do embalo
        Vec3 h = before.multiply(0.35, 0, 0.35);
        v.setDeltaMovement(h.add(0, 0.22 + 0.3 * Math.min(1, fall), 0));
        v.hurtMarked = true;
        after(v, f, level);
    }

    /** Tonto um instante, a perseguicao volta a valer e quem bateu sente o choque. */
    private static void after(LivingEntity v, Flight f, ServerLevel level) {
        long now = level.getGameTime();
        if (v instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 22, 5, false, false, false));
        }
        ServerPlayer sp = level.getServer().getPlayerList().getPlayer(f.attacker);
        int atkId = sp != null ? sp.getId() : v.getId();
        KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> v), new ComboHitS2C(atkId, v.getId(), 0, ComboHitS2C.BOUNCE));
        if (sp != null && sp.level() == level && sp.distanceTo(v) < 40) {
            CombatFlow.reopenChase(sp, v, now + 20);
            KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new CombatFxS2C(CombatFxS2C.SMASH));
        }
    }

    /** Poeira e pedacos do proprio bloco, estouro e o som do bloco rachando. */
    private static void burst(ServerLevel level, Vec3 c, BlockState state, double power, boolean floor) {
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, state);
        int n = (int) (30 + 40 * power);
        double sx = floor ? 1.2 : 0.6, sy = floor ? 0.2 : 0.8;
        level.sendParticles(dust, c.x, c.y, c.z, n, sx, sy, sx, 0.25);
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.x, c.y, c.z, 6, sx, sy, sx, 0.02);
        level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 12, 0.3, 0.3, 0.3, 0.5);
        level.playSound(null, BlockPos.containing(c), state.getSoundType().getBreakSound(), SoundSource.BLOCKS, 1.4f, 0.6f);
        sound(level, c, "minecraft:entity.generic.explode", 0.55f, 1.35f);
        sound(level, c, KiControlMod.MODID + ":enc.heavy", 0.9f, 0.8f);
    }

    /** Rachaduras (a marca de quebrar bloco do Minecraft) num disco no plano da batida; somem em 6 s. */
    private static void crackPlane(ServerLevel level, BlockPos center, Direction face, double radius) {
        int r = (int) Math.ceil(radius);
        long until = level.getGameTime() + 120;
        List<Crack> list = CRACKS.computeIfAbsent(level, k -> new ArrayList<>());
        for (int a = -r; a <= r; a++) {
            for (int b = -r; b <= r; b++) {
                double d = Math.sqrt(a * a + b * b);
                if (d > radius) continue;
                BlockPos p = switch (face.getAxis()) {
                    case X -> center.offset(0, a, b);
                    case Z -> center.offset(a, b, 0);
                    default -> center.offset(a, 0, b);
                };
                if (!solid(level, p)) continue;
                int stage = Math.max(1, (int) Math.round(9 - 7 * d / Math.max(1, radius)));
                int id = 0x7D000000 + (crackIds++ & 0xFFFFF);
                level.destroyBlockProgress(id, p, stage);
                list.add(new Crack(id, p, until));
            }
        }
    }

    private static boolean solid(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return !s.isAir() && s.getFluidState().isEmpty() && s.isCollisionShapeFullBlock(level, p);
    }

    private static void sound(ServerLevel level, Vec3 at, String id, float vol, float pitch) {
        SoundEvent ev = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(id));
        if (ev == null) ev = SoundEvent.createVariableRangeEvent(new ResourceLocation(id));
        level.playSound(null, at.x, at.y, at.z, ev, SoundSource.PLAYERS, vol, pitch);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        List<Crack> list = CRACKS.get(level);
        if (list == null || list.isEmpty()) return;
        long now = level.getGameTime();
        for (Iterator<Crack> it = list.iterator(); it.hasNext(); ) {
            Crack c = it.next();
            if (now >= c.until() || now < c.until() - 600) {
                level.destroyBlockProgress(c.id(), c.pos(), -1);
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        FLYING.clear();
        CRACKS.clear();
    }
}
