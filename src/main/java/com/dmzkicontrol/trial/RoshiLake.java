package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Nadar no lago (treino do Mestre Kame): voltas a nado em volta das boias marcadas na agua perto dele, antes do
 * tempo. Sair da agua por mais de 3 segundos, ou voar, acaba o treino.
 */
final class RoshiLake extends Trial {
    RoshiLake() {
        super("roshi_lake", "master_roshi", 5, true);
    }

    private static int radius(int lvl) {
        return 7 + lvl;
    }

    /** Superficie da agua na coluna (y do bloco de agua de cima), ou MIN_VALUE. */
    private static int water(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        BlockPos p = new BlockPos(x, y, z);
        return level.getFluidState(p).is(FluidTags.WATER) && level.getFluidState(p.below()).is(FluidTags.WATER) ? y : Integer.MIN_VALUE;
    }

    /** Centro de um circulo de agua de raio r perto de c. */
    @Nullable
    static Vec3 findLake(ServerLevel level, Vec3 c, int r) {
        for (int d = 0; d <= 56; d += 4) {
            int n = d == 0 ? 1 : 12;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n;
                int x = Mth.floor(c.x + Math.cos(a) * d), z = Mth.floor(c.z + Math.sin(a) * d);
                int y = water(level, x, z);
                if (y == Integer.MIN_VALUE) continue;
                boolean ok = true;
                for (int k = 0; k < 12 && ok; k++) {
                    double b = k * Math.PI * 2 / 12;
                    for (double rr : new double[]{r * 0.5, r, r + 1.5}) {
                        if (water(level, Mth.floor(x + 0.5 + Math.cos(b) * rr), Mth.floor(z + 0.5 + Math.sin(b) * rr)) != y) {
                            ok = false;
                            break;
                        }
                    }
                }
                if (ok) return new Vec3(x + 0.5, y + 0.9, z + 0.5);
            }
        }
        return null;
    }

    @Override
    public String refuse(ServerPlayer sp, @Nullable Entity master, boolean command) {
        Vec3 c = master != null ? master.position() : sp.position();
        return findLake(sp.serverLevel(), c, radius(1)) == null ? "no_lake" : null;
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        Vec3 center;
        int buoys, laps, r;
        int dryTicks;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
        }

        private Vec3 buoy(int i) {
            double a = (i % buoys) * Math.PI * 2 / buoys;
            return center.add(Math.cos(a) * r, 0, Math.sin(a) * r);
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            Vec3 c = master != null ? master.position() : sp.position();
            r = radius(lvl);
            center = findLake(level, c, r);
            if (center == null) {
                r = radius(1);
                center = findLake(level, c, r);
            }
            buoys = 6 + lvl / 2;
            laps = lvl >= 4 ? 3 : 2;
            max = buoys * laps;
            Vec3 start = buoy(buoys - 1).lerp(center, 0.15);
            teleport(sp, start.add(0, -0.6, 0), sp.getYRot(), 0f);
            double chord = 2 * r * Math.sin(Math.PI / buoys);
            limit(now, (int) ((max * chord / (2.4 + 0.25 * lvl) + 15) * 20));
            TrialFx.sound(level, start, "minecraft:entity.player.splash", 1f, 1f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            extra = cur / buoys + 1;
            if (sp.isInWater() || sp.isUnderWater()) dryTicks = 0;
            else if (sp.onGround() && ++dryTicks > 60) return "left_water";
            Vec3 b = buoy(cur);
            if (now % 3 == 0) {
                TrialFx.ring(level, sp, b, 1.6, TrialFx.GOLD, 14, now * 0.07);
                TrialFx.pillar(level, sp, b, 6, true);
                TrialFx.ring(level, sp, buoy(cur + 1), 1.2, TrialFx.GREY, 8, 0);
            }
            if (now % 10 == 0) {
                for (int i = 0; i < buoys; i++) {
                    Vec3 q = buoy(i);
                    level.sendParticles(sp, ParticleTypes.BUBBLE_POP, true, q.x, q.y + 0.1, q.z, 2, 0.2, 0, 0.2, 0);
                }
            }
            Vec3 p = sp.position();
            double dx = p.x - b.x, dz = p.z - b.z;
            if (dx * dx + dz * dz < 2.6 * 2.6 && Math.abs(p.y - b.y) < 3) {
                cur++;
                TrialFx.soundTo(sp, "minecraft:entity.experience_orb.pickup", 0.8f, 0.9f + (cur % buoys) * 0.06f);
                level.sendParticles(ParticleTypes.SPLASH, b.x, b.y, b.z, 20, 0.6, 0.1, 0.6, 0.1);
                if (cur >= max) return "win";
                if (cur % buoys == 0) TrialFx.soundTo(sp, "minecraft:block.bell.use", 0.7f, 1.2f);
            }
            return null;
        }

        @Override
        public double points(boolean win) {
            return win ? 1.0 + 0.35 * lvl : 0.6 * cur / Math.max(1.0, max);
        }
    }
}
