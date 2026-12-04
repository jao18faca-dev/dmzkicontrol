package com.dmzkicontrol.trial;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Correr o Caminho da Serpente (saga Saiyajin): do palacio do Senhor Enma ate o planeta do Senhor Kaio, a pe, como o
 * Goku. A estrada e a do proprio Outro Mundo do DMZ (z 71 a 996, ~1.100 blocos, sobe e desce entre y 127 e 205); os
 * pontos de passagem foram tirados do mapa dele. Quem cai da estrada despenca pelas nuvens rumo ao Inferno: volta ao
 * ultimo ponto e perde 20 segundos (o Senhor Kaio contou que o Goku caiu uma vez).
 */
final class SnakeWay extends Trial {
    static final ResourceKey<Level> OTHERWORLD = ResourceKey.create(Registries.DIMENSION, new ResourceLocation("dragonminez", "otherworld"));
    /** Comeco: logo atras do palacio do Enma, olhando para o caminho (+z). */
    private static final Vec3 START = new Vec3(0.5, 158, 76.5);
    /** Pontos de passagem (x, altura de pe, z), a cada ~50 blocos de estrada. O ultimo e o fim, colado no planeta. */
    private static final double[][] POINTS = {
            {0.5, 159, 114.5}, {-24.5, 163, 151.5}, {-29.5, 135, 188.5}, {-29.5, 129, 235.5}, {-30.0, 160, 272.5},
            {-59.5, 163, 308.5}, {-59.5, 163, 358.5}, {-59.5, 160, 407.5}, {-59.5, 172, 452.5}, {-46.0, 193, 487.5},
            {-14.0, 196, 522.5}, {-17.0, 199, 557.5}, {-29.5, 202, 600.5}, {-29.5, 206, 649.5}, {-29.5, 179, 688.5},
            {-29.5, 145, 724.5}, {-29.5, 141, 772.5}, {-29.5, 172, 809.5}, {-29.5, 172, 859.5}, {-29.5, 168, 908.5},
            {-20.0, 167, 952.5}, {5.0, 174, 989.5}, {13.5, 179, 996.5}};
    /** Altura mais baixa de pe na estrada a cada 10 blocos de z (a partir de z 70): abaixo disso, caiu. */
    private static final int[] FLOOR = {150, 155, 155, 156, 157, 158, 158, 160, 161, 152, 142, 131, 130, 129, 128, 127, 127, 128, 139,
            149, 158, 159, 160, 161, 161, 161, 161, 161, 161, 160, 159, 158, 158, 158, 158, 158, 158, 159, 168, 178, 189, 190, 191, 192,
            192, 194, 195, 195, 197, 198, 198, 198, 199, 200, 201, 201, 202, 203, 204, 195, 187, 176, 168, 159, 147, 142, 141, 141, 140,
            139, 140, 146, 158, 168, 170, 170, 170, 170, 170, 169, 168, 167, 167, 166, 166, 165, 164, 164, 165, 166, 167, 167, 173};
    private static final double LENGTH = 1114;

    SnakeWay() {
        super("snake_way", "master_enma", 5, true);
    }

    @Override
    public String refuse(ServerPlayer sp, @Nullable Entity master, boolean command) {
        return sp.server.getLevel(OTHERWORLD) == null ? "no_otherworld" : null;
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    static int floorAt(double z) {
        int i = Mth.clamp((int) Math.floor((z - 70) / 10.0), 0, FLOOR.length - 1);
        return FLOOR[i];
    }

    private static final class R extends Run {
        int next;
        long fallingSince = -1;
        int falls;
        Vec3 respawn = START;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            airAllowed = true;
            noDash = false;
            max = POINTS.length;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            level = sp.server.getLevel(OTHERWORLD);
            teleport(sp, START, 0f, 0f);
            double secs = LENGTH / (3.8 + 0.45 * lvl) + 25;
            limit(now, (int) Math.round(secs * 20));
            TrialFx.sound(level, START, "dragonminez:tp", 0.8f, 1.0f);
        }

        private Vec3 point(int i) {
            double[] p = POINTS[Mth.clamp(i, 0, POINTS.length - 1)];
            return new Vec3(p[0], p[1], p[2]);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            cur = next;
            extra = falls;
            Vec3 pos = sp.position();
            // caiu da estrada: despenca rumo ao Inferno e volta ao ultimo ponto
            if (fallingSince < 0 && !sp.onGround() && pos.y < floorAt(pos.z) - 8) {
                fallingSince = now;
                falls++;
                sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0, false, false, false));
                TrialFx.soundTo(sp, "minecraft:item.elytra.flying", 0.6f, 1.2f);
                sp.displayClientMessage(Component.translatable("trial.dmzkicontrol.snake_way.fell").withStyle(ChatFormatting.RED), true);
            }
            if (fallingSince >= 0) {
                if (now - fallingSince > 10) {
                    level.sendParticles(sp, ParticleTypes.FLAME, true, pos.x, pos.y - 6, pos.z, 6, 2, 1, 2, 0.02);
                }
                if (now - fallingSince >= 32) {
                    fallingSince = -1;
                    Vec3 look = point(next).subtract(respawn);
                    float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90f;
                    teleport(sp, respawn, yaw, 0f);
                    sp.setDeltaMovement(Vec3.ZERO);
                    deadline -= 400;
                    TrialFx.sound(level, respawn, "dragonminez:tp_short", 0.8f, 0.9f);
                }
                return null;
            }
            Vec3 target = point(next);
            if (now % 3 == 0) {
                TrialFx.ring(level, sp, target.add(0, 0.1, 0), 2.6, TrialFx.GOLD, 18, now * 0.05);
                TrialFx.pillar(level, sp, target, 16, true);
            }
            if (now % 8 == 0 && next + 1 < POINTS.length) TrialFx.pillar(level, sp, point(next + 1), 10, false);
            double dx = pos.x - target.x, dz = pos.z - target.z;
            if (dx * dx + dz * dz < 6.5 * 6.5 && Math.abs(pos.y - target.y) < 8) {
                respawn = target;
                next++;
                cur = next;
                TrialFx.soundTo(sp, "minecraft:entity.experience_orb.pickup", 0.9f, 0.8f + next * 0.04f);
                level.sendParticles(sp, ParticleTypes.HAPPY_VILLAGER, true, target.x, target.y + 1, target.z, 14, 0.8, 0.6, 0.8, 0);
                if (next >= POINTS.length) {
                    // chegou no fim do caminho, colado no planeta do Senhor Kaio
                    level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 1, pos.z, 60, 1.2, 1.2, 1.2, 0.3);
                    return "win";
                }
                sp.displayClientMessage(Component.translatable("trial.dmzkicontrol.snake_way.split", next, POINTS.length,
                        Trials.clock((int) (now - startTick))).withStyle(ChatFormatting.YELLOW), true);
            }
            return null;
        }

        @Override
        public int record(long now) {
            // cada queda custa 20 segundos tambem no recorde
            return (int) (now - startTick) + falls * 400;
        }

        @Override
        public double points(boolean win) {
            return win ? 2.0 + 0.5 * lvl : 0.07 * next;
        }
    }
}
