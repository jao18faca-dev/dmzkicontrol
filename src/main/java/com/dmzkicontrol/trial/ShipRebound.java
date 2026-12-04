package com.dmzkicontrol.trial;

import com.dmzkicontrol.network.TrainBlastS2C;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * As rajadas que ricocheteiam (o Goku na nave a caminho de Namekusei, a 100x a gravidade): voce mesmo solta esferas
 * de ki que batem nas paredes da sala redonda e voltam; desvie de todas ate o tempo acabar. Comeca no menu do
 * Goku (aba Treinar); no aparelho de gravidade ligado o TP rende mais.
 */
final class ShipRebound extends Trial {
    ShipRebound() {
        super("ship_rebound", "master_goku", 5, false);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, device);
    }

    private static final class Ball {
        final int id;
        Vec3 p, v;
        long relaunch = -1;
        boolean live;

        Ball(int id) {
            this.id = id;
        }
    }

    private static final class R extends Run {
        static final double ROOM = 6.5;
        Vec3 center;
        double floor;
        final Ball[] balls;
        long nextLaunch;
        int launched, hits;
        double speed;

        R(Trial t, ServerPlayer sp, int lvl, BlockPos device) {
            super(t, sp, lvl, null, device);
            timeoutWins = true;
            balls = new Ball[2 + lvl];
            for (int i = 0; i < balls.length; i++) balls[i] = new Ball(9200 + i);
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            floor = sp.getY();
            center = sp.position().add(0, 2.2, 0);
            speed = 0.42 + 0.07 * lvl;
            limit(now, (25 + 7 * lvl) * 20);
            nextLaunch = now + 30;
            max = 4 - lvl / 2;
            TrialFx.sound(level, center, "dragonminez:ki_charge_loop", 0.6f, 1.1f);
        }

        private void launch(ServerPlayer sp, Ball b, long now) {
            RandomSource r = sp.getRandom();
            Vec3 hand = sp.position().add(0, 1.2, 0).add(sp.getLookAngle().multiply(1, 0, 1).normalize().scale(1.5));
            double a = r.nextDouble() * Math.PI * 2;
            Vec3 dir = new Vec3(Math.cos(a), 0.15 + r.nextDouble() * 0.45, Math.sin(a)).normalize();
            b.p = hand;
            b.v = dir.scale(speed);
            b.live = true;
            b.relaunch = -1;
            TrialFx.blast(sp, TrainBlastS2C.FIRE, b.id, b.p, dir, (float) speed, 0.45f, now, TrialFx.PAL_BLUE);
            TrialFx.sound(level, hand, "dragonminez:kiblast_shoot", 0.7f, 1.2f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            cur = hits;
            extra = launched;
            if (launched < balls.length && now >= nextLaunch) {
                launch(sp, balls[launched++], now);
                nextLaunch = now + 40 - 3 * lvl;
            }
            Vec3 body = sp.position().add(0, sp.getBbHeight() * 0.55, 0);
            for (Ball b : balls) {
                if (!b.live) {
                    if (b.relaunch >= 0 && now >= b.relaunch) launch(sp, b, now);
                    continue;
                }
                Vec3 was = b.p;
                b.p = b.p.add(b.v);
                boolean bounced = false;
                Vec3 off = b.p.subtract(center);
                if (off.length() > ROOM) {
                    Vec3 n = off.normalize();
                    b.v = b.v.subtract(n.scale(2 * b.v.dot(n)));
                    b.p = center.add(n.scale(ROOM - 0.05));
                    bounced = true;
                }
                if (b.p.y < floor + 0.35) {
                    b.v = new Vec3(b.v.x, Math.abs(b.v.y), b.v.z);
                    b.p = new Vec3(b.p.x, floor + 0.35, b.p.z);
                    bounced = true;
                }
                if (bounced) {
                    TrialFx.blast(sp, TrainBlastS2C.FIRE, b.id, b.p, b.v.normalize(), (float) speed, 0.45f, now, TrialFx.PAL_BLUE);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.p.x, b.p.y, b.p.z, 5, 0.1, 0.1, 0.1, 0.1);
                    TrialFx.sound(level, b.p, "dragonminez:ki_sparks", 0.4f, 1.4f);
                }
                if (closest(was, b.p, body) < 0.85) {
                    hits++;
                    b.live = false;
                    b.relaunch = now + 25;
                    TrialFx.blastPop(sp, b.id, b.p, true, now);
                    TrialFx.sound(level, b.p, "dragonminez:ki_explosion_impact", 0.8f, 1.3f);
                    sp.hurt(sp.damageSources().magic(), 2f);
                    Vec3 push = body.subtract(b.p).multiply(1, 0, 1).normalize().scale(0.6);
                    sp.setDeltaMovement(push.x, 0.25, push.z);
                    sp.hurtMarked = true;
                    if (hits > max) return "hit";
                }
            }
            return null;
        }

        /** Distancia do ponto {@code c} ao trecho a-b (o caminho da esfera neste tick). */
        private static double closest(Vec3 a, Vec3 b, Vec3 c) {
            Vec3 ab = b.subtract(a);
            double len2 = ab.lengthSqr();
            double t = len2 < 1e-6 ? 0 : Math.max(0, Math.min(1, c.subtract(a).dot(ab) / len2));
            return a.add(ab.scale(t)).distanceTo(c);
        }

        @Override
        public void cleanup(ServerPlayer sp, boolean win) {
            TrialFx.blastClear(sp);
        }

        @Override
        public double points(boolean win) {
            return win ? 1.2 + 0.4 * lvl : 0.8 * elapsed(level.getGameTime()) / Math.max(1.0, limitTicks);
        }
    }
}
