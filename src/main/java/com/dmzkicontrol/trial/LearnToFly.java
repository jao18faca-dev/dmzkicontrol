package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Aprender a voar (saga Boo: o Gohan ensina a Videl antes do Torneio). Primeiro pairar parado a pouca altura (o
 * controle do ki), depois voar pelos aros no ar ate o ultimo. Precisa do voo do DMZ.
 */
final class LearnToFly extends Trial {
    LearnToFly() {
        super("learn_to_fly", "master_gohan", 5, true);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        final List<Vec3> rings = new ArrayList<>();
        int hover, need, next;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            noFly = false;
            airAllowed = true;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            need = (7 + lvl) * 20;
            RandomSource r = sp.getRandom();
            double heading = Math.toRadians(sp.getYRot() + 90);
            Vec3 p = sp.position();
            int n = 4 + lvl;
            for (int i = 0; i < n; i++) {
                heading += (r.nextDouble() - 0.5) * 2.0;
                double d = 13 + r.nextDouble() * 7 + lvl;
                double x = p.x + Math.cos(heading) * d, z = p.z + Math.sin(heading) * d;
                double y = TrialFx.ground(level, x, z) + 6 + r.nextDouble() * (6 + 2 * lvl);
                p = new Vec3(x, y, z);
                rings.add(p);
            }
            limit(now, (60 + 9 * n - 3 * lvl) * 20);
            max = need / 20;
            TrialFx.sound(level, sp.position(), "dragonminez:aura_start", 0.6f, 1.3f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            if (phase == 0) {
                double h = Trials.aboveGround(sp);
                boolean steady = !sp.onGround() && !sp.isInWater() && h >= 1 && h <= 5 && sp.getDeltaMovement().horizontalDistance() < 0.12;
                hover = steady ? hover + 1 : Math.max(0, hover - 3);
                cur = hover / 20;
                meter = hover * 1000 / need;
                if (steady && now % 5 == 0) level.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() - 0.2, sp.getZ(), 2, 0.3, 0, 0.3, 0.01);
                if (hover >= need) {
                    phase = 1;
                    meter = -1;
                    max = rings.size();
                    cur = 0;
                    TrialFx.soundTo(sp, "minecraft:block.beacon.power_select", 0.8f, 1.4f);
                }
                return null;
            }
            Vec3 ring = rings.get(next);
            Vec3 from = next == 0 ? sp.position() : rings.get(next - 1);
            Vec3 face = ring.subtract(from);
            if (now % 2 == 0) TrialFx.hoop(level, sp, ring, face, 2.2, TrialFx.GOLD, 26, now * 0.05);
            if (next + 1 < rings.size() && now % 6 == 0) TrialFx.hoop(level, sp, rings.get(next + 1), rings.get(next + 1).subtract(ring), 2.2, TrialFx.GREY, 14, 0);
            if (sp.getEyePosition().distanceTo(ring) < 2.4 || sp.position().add(0, 0.9, 0).distanceTo(ring) < 2.4) {
                next++;
                cur = next;
                TrialFx.soundTo(sp, "minecraft:entity.experience_orb.pickup", 0.9f, 0.9f + next * 0.07f);
                level.sendParticles(sp, ParticleTypes.FIREWORK, true, ring.x, ring.y, ring.z, 20, 0.8, 0.8, 0.8, 0.05);
                if (next >= rings.size()) return "win";
            }
            return null;
        }

        @Override
        public double points(boolean win) {
            return win ? 1.0 + 0.35 * lvl : phase == 1 ? 0.3 + 0.4 * next / Math.max(1.0, rings.size()) : 0.2 * hover / Math.max(1.0, need);
        }
    }
}
