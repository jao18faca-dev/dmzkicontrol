package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A Sala do Espirito e do Tempo (saga do Cell): o branco sem fim, com o calor e o frio extremos se alternando. Va ate
 * o marco longe da porta e volte. No calor a fome aperta; no frio o corpo congela se voce parar de correr (o
 * congelamento do proprio Minecraft). Comeca no Mr. Popo, o guardiao da Sala; dentro dela o TP rende 50% a mais.
 */
final class TimeChamberWalk extends Trial {
    private static final ResourceLocation CHAMBER = new ResourceLocation("dragonminez", "time_chamber");
    private static final int CYCLE = 400, HOT = 160, COLD_FROM = 200, COLD_TO = 360;

    TimeChamberWalk() {
        super("time_chamber", "master_popo", 5, true);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        Vec3 home, far;
        boolean inside;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            home = sp.position();
            double a = Math.toRadians(sp.getYRot() + 90);
            double d = 90 + 15 * lvl;
            double x = home.x + Math.cos(a) * d, z = home.z + Math.sin(a) * d;
            far = new Vec3(Math.floor(x) + 0.5, TrialFx.ground(level, x, z), Math.floor(z) + 0.5);
            limit(now, (int) ((2 * d / (4.2 + 0.2 * lvl) + 30) * 20));
            inside = CHAMBER.equals(level.dimension().location());
            TrialFx.sound(level, home, "minecraft:block.beacon.activate", 0.7f, 0.8f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            Vec3 target = phase == 0 ? far : home;
            Vec3 p = sp.position();
            extra = (int) p.multiply(1, 0, 1).distanceTo(target.multiply(1, 0, 1));
            if (now % 3 == 0) {
                TrialFx.ring(level, sp, target.add(0, 0.1, 0), 2.4, TrialFx.GOLD, 16, now * 0.05);
                TrialFx.pillar(level, sp, target, 18, true);
            }
            if (extra < 3) {
                if (phase == 1) return "win";
                phase = 1;
                TrialFx.soundTo(sp, "minecraft:block.bell.use", 0.8f, 1.1f);
            }
            // calor e frio extremos, um depois do outro
            int t = (int) ((now - startTick) % CYCLE);
            if (t < HOT) {
                meter = -1;
                if (t % 20 == 0) sp.causeFoodExhaustion(1.6f + 0.3f * lvl);
                if (t % 4 == 0) level.sendParticles(sp, ParticleTypes.SMALL_FLAME, true, p.x, p.y + 0.2, p.z, 3, 1.5, 0.1, 1.5, 0.01);
                if (t == 0) TrialFx.soundTo(sp, "minecraft:block.fire.ambient", 1f, 0.7f);
            } else if (t >= COLD_FROM && t < COLD_TO) {
                int frozen = sp.getTicksFrozen();
                // o Minecraft tira 2 por tick fora da neve: parado congela, correndo esquenta
                sp.setTicksFrozen(Math.min(sp.getTicksRequiredToFreeze() + 40, Math.max(0, frozen + (sp.isSprinting() ? 1 : 5 + lvl / 2))));
                meter = Math.min(1000, sp.getTicksFrozen() * 1000 / Math.max(1, sp.getTicksRequiredToFreeze()));
                if (t % 4 == 0) level.sendParticles(sp, ParticleTypes.SNOWFLAKE, true, p.x, p.y + 1.5, p.z, 4, 2, 1, 2, 0.02);
                if (t == COLD_FROM) TrialFx.soundTo(sp, "minecraft:entity.player.hurt_freeze", 0.8f, 0.8f);
            } else {
                meter = -1;
            }
            return null;
        }

        @Override
        public void cleanup(ServerPlayer sp, boolean win) {
            sp.setTicksFrozen(0);
        }

        @Override
        public double points(boolean win) {
            double pts = win ? 1.3 + 0.45 * lvl : phase == 1 ? 0.5 : 0.1;
            return inside ? pts * 1.5 : pts;
        }
    }
}
