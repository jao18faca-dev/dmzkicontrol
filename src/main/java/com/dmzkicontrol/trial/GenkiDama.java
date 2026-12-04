package com.dmzkicontrol.trial;

import com.dmzkicontrol.network.TrainBlastS2C;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Genki Dama (planeta do Senhor Kaio): a energia vem das plantas e dos bichos em volta. Uma fonte acende (arvore,
 * grama, flor ou animal); olhe para ela com as maos erguidas (agachado), parado, e a energia corre ate a esfera em cima
 * da cabeca. Andar espalha a energia. Cheia, aparece o alvo: solte o agachar mirando nele e a Genki Dama sai.
 */
final class GenkiDama extends Trial {
    GenkiDama() {
        super("genki_dama", "master_kaiosama", 5, false);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        private static final int BALL = 9101;
        double energy, drawnHere;
        Vec3 source;
        int sourceEntity = -1;
        long sourceUntil;
        Vec3 target;
        long thrownAt = -1;
        boolean hit;
        Vec3 stand;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            max = 100;
            noDash = true;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            limit(now, (95 - lvl * 8) * 20);
            stand = sp.position();
            meter = 0;
            TrialFx.sound(level, sp.position(), "dragonminez:ki_spiritbomb_charge", 0.7f, 0.9f);
        }

        private Vec3 head(ServerPlayer sp) {
            return sp.position().add(0, sp.getBbHeight() + 1.6 + energy / 100.0 * 1.6, 0);
        }

        /** Escolhe uma fonte de energia viva perto: bicho primeiro, depois planta; sem nada, o proprio chao. */
        private void pickSource(ServerPlayer sp, long now) {
            RandomSource r = sp.getRandom();
            sourceEntity = -1;
            source = null;
            if (r.nextFloat() < 0.4f) {
                for (Entity e : level.getEntities(sp, sp.getBoundingBox().inflate(20), e -> e instanceof LivingEntity && !(e instanceof Player) && e.isAlive())) {
                    if (e.distanceTo(sp) > 5 && r.nextFloat() < 0.5f) {
                        sourceEntity = e.getId();
                        source = e.position().add(0, e.getBbHeight() * 0.6, 0);
                        break;
                    }
                }
            }
            for (int tries = 0; source == null && tries < 60; tries++) {
                double a = r.nextDouble() * Math.PI * 2, d = 7 + r.nextDouble() * 12;
                int x = Mth.floor(sp.getX() + Math.cos(a) * d), z = Mth.floor(sp.getZ() + Math.sin(a) * d);
                for (int dy = 6; dy >= -6; dy--) {
                    BlockPos p = BlockPos.containing(x, sp.getY() + dy, z);
                    BlockState s = level.getBlockState(p);
                    if (s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.CROPS)
                            || s.is(net.minecraft.world.level.block.Blocks.GRASS) || s.is(net.minecraft.world.level.block.Blocks.TALL_GRASS)) {
                        source = Vec3.atCenterOf(p);
                        break;
                    }
                }
            }
            if (source == null) {
                double a = r.nextDouble() * Math.PI * 2;
                double x = sp.getX() + Math.cos(a) * 10, z = sp.getZ() + Math.sin(a) * 10;
                source = new Vec3(x, TrialFx.ground(level, x, z) + 0.6, z);
            }
            sourceUntil = now + 110 - lvl * 8;
            drawnHere = 0;
            TrialFx.sound(level, source, "minecraft:block.amethyst_block.chime", 1f, 1.4f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            cur = (int) energy;
            meter = (int) (energy * 10);
            if (thrownAt >= 0) {
                // a esfera voa ate o alvo
                long age = now - thrownAt;
                if (age >= 22) {
                    if (hit) {
                        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, target.x, target.y, target.z, 2, 1, 1, 1, 0);
                        level.sendParticles(ParticleTypes.END_ROD, target.x, target.y, target.z, 80, 3, 3, 3, 0.4);
                        TrialFx.sound(level, target, "dragonminez:ki_explosion_impact", 2f, 0.7f);
                        TrialFx.blastPop(sp, BALL, target, true, now);
                        return "win";
                    }
                    TrialFx.blastPop(sp, BALL, target, false, now);
                    return "missed";
                }
                return null;
            }
            Vec3 ball = head(sp);
            if (now % 10 == 0) {
                TrialFx.blast(sp, TrainBlastS2C.CHARGE, BALL, ball, Vec3.ZERO, 0, 0.35f + (float) (energy / 100.0) * 2.4f, now, TrialFx.PAL_GENKI);
            }
            if (energy >= 100) {
                // cheia: o alvo aparece; soltar o agachar mirando nele lanca a Genki Dama
                phase = 1;
                if (target == null) {
                    double a = Math.toRadians(sp.getYRot() + 90);
                    double x = sp.getX() + Math.cos(a) * 26, z = sp.getZ() + Math.sin(a) * 26;
                    target = new Vec3(x, TrialFx.ground(level, x, z) + 1, z);
                    TrialFx.sound(level, ball, "dragonminez:ki_spiritbomb_charge", 1f, 1.2f);
                }
                if (now % 3 == 0) {
                    TrialFx.ring(level, sp, target, 3.0, TrialFx.RED, 20, now * 0.08);
                    TrialFx.pillar(level, sp, target, 8, true);
                }
                if (!sp.isShiftKeyDown()) {
                    Vec3 look = sp.getLookAngle();
                    Vec3 to = target.subtract(ball).normalize();
                    hit = look.dot(to) > Math.cos(Math.toRadians(18));
                    Vec3 aim = hit ? to : look;
                    thrownAt = now;
                    double dist = hit ? target.distanceTo(ball) : 30;
                    if (!hit) target = ball.add(aim.scale(dist));
                    TrialFx.blast(sp, TrainBlastS2C.FIRE, BALL, ball, aim, (float) (dist / 22.0), 2.8f, now, TrialFx.PAL_GENKI);
                    TrialFx.sound(level, ball, "dragonminez:ki_spiritbomb_fire", 1.5f, 1f);
                }
                return null;
            }
            // juntando energia
            if (source == null || now > sourceUntil) pickSource(sp, now);
            if (sourceEntity >= 0) {
                Entity e = level.getEntity(sourceEntity);
                if (e != null && e.isAlive()) source = e.position().add(0, e.getBbHeight() * 0.6, 0);
            }
            if (now % 4 == 0) level.sendParticles(sp, ParticleTypes.GLOW, true, source.x, source.y, source.z, 4, 0.4, 0.4, 0.4, 0.01);
            double moved = sp.getDeltaMovement().horizontalDistance();
            boolean still = moved < 0.06 && sp.onGround();
            Vec3 eye = sp.getEyePosition();
            boolean looking = sp.getLookAngle().dot(source.subtract(eye).normalize()) > Math.cos(Math.toRadians(14));
            if (!still) {
                energy = Math.max(0, energy - (0.25 + 0.05 * lvl));
                if (now % 6 == 0) level.sendParticles(ParticleTypes.END_ROD, ball.x, ball.y, ball.z, 3, 0.5, 0.5, 0.5, 0.05);
            } else if (sp.isShiftKeyDown() && looking) {
                double gain = 0.55 - 0.05 * lvl;
                energy = Math.min(100, energy + gain);
                drawnHere += gain;
                // a energia corre da fonte ate a esfera
                double f = (now % 10) / 10.0;
                for (int i = 0; i < 3; i++) {
                    Vec3 q = source.lerp(ball, (f + i / 3.0) % 1.0);
                    level.sendParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0);
                }
                if (now % 20 == 0) TrialFx.sound(level, ball, "minecraft:block.beacon.ambient", 0.5f, 1.6f);
                // a fonte da o que tem (um quarto da esfera) e apaga; outra acende em outro lugar
                if (drawnHere >= 24) sourceUntil = Math.min(sourceUntil, now + 4);
                else sourceUntil = Math.max(sourceUntil, now + 6);
            }
            return null;
        }

        @Override
        public void cleanup(ServerPlayer sp, boolean win) {
            // a explosao da Genki Dama que acertou termina sozinha no cliente
            if (!(thrownAt >= 0 && hit)) TrialFx.blastPop(sp, BALL, head(sp), false, level.getGameTime());
        }

        @Override
        public double points(boolean win) {
            return win ? 1.2 + 0.4 * lvl : energy / 100.0 * 0.6;
        }
    }
}
