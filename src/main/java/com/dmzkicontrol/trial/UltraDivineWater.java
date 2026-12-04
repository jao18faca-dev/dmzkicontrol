package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * A Agua Ultra Divina (Dragon Ball, antes do Rei Piccolo): o Karin avisa que ela quase mata, e quase mata. Beba e
 * aguente acordado ate o veneno passar: a consciencia cai sem parar, com ondas de dor; aperte agachar varias vezes
 * para nao apagar. Ninguem morre (a vida para em 2 coracoes), mas quem desmaia perde o efeito.
 */
final class UltraDivineWater extends Trial {
    UltraDivineWater() {
        super("karin_ultra", "master_karin", 5, false);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        double mind = 700;
        long nextWave;
        int presses;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            timeoutWins = true;
            noDash = true;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            limit(now, (30 + 6 * lvl) * 20);
            nextWave = now + 60;
            TrialFx.sound(level, sp.position(), "minecraft:entity.generic.drink", 1f, 0.6f);
            sp.addEffect(new MobEffectInstance(MobEffects.CONFUSION, limitTicks + 40, 0, false, false, false));
        }

        @Override
        public void onSneakPress(ServerPlayer sp, long now) {
            presses++;
            mind = Math.min(1000, mind + 58 - 4 * lvl);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            long el = elapsed(now);
            double t = el / (double) limitTicks;
            // o veneno aperta no meio e solta no fim
            double strength = Math.sin(Math.PI * Math.min(1, t * 1.15));
            mind -= 2.2 + 0.45 * lvl + 3.2 * strength;
            if (now >= nextWave) {
                mind -= 90 + 25 * lvl;
                nextWave = now + 70 + sp.getRandom().nextInt(70) - lvl * 6;
                TrialFx.soundTo(sp, "minecraft:entity.player.hurt", 1f, 0.6f);
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, sp.getX(), sp.getY() + 1.2, sp.getZ(), 6, 0.3, 0.4, 0.3, 0.1);
                sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0, false, false, false));
            }
            if (el % 30 == 0 && sp.getHealth() > 4f) sp.hurt(sp.damageSources().magic(), 1f);
            if (el % 20 == 0) sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, false, false));
            int beat = mind < 250 ? 9 : mind < 500 ? 13 : 18;
            if (el % beat == 0) TrialFx.soundTo(sp, "minecraft:entity.warden.heartbeat", 1f, mind < 250 ? 1.3f : 1f);
            if (mind < 300 && el % 10 == 0) sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 25, 0, false, false, false));
            if (el % 6 == 0) level.sendParticles(ParticleTypes.SMOKE, sp.getX(), sp.getY() + 1.0, sp.getZ(), 2, 0.3, 0.5, 0.3, 0.01);
            meter = (int) Math.max(0, mind);
            cur = (int) (el / 20);
            max = limitTicks / 20;
            if (mind <= 0) {
                sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, false));
                return "fainted";
            }
            return null;
        }

        @Override
        public void cleanup(ServerPlayer sp, boolean win) {
            sp.removeEffect(MobEffects.CONFUSION);
            sp.removeEffect(MobEffects.DARKNESS);
            sp.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if (win) {
                sp.removeEffect(MobEffects.BLINDNESS);
                sp.setHealth(sp.getMaxHealth());
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, sp.getX(), sp.getY() + 1, sp.getZ(), 70, 0.6, 1, 0.6, 0.4);
                TrialFx.sound(level, sp.position(), "minecraft:item.totem.use", 0.8f, 1.1f);
            }
        }

        @Override
        public double points(boolean win) {
            return win ? 1.5 + 0.45 * lvl : 0.6 * cur / Math.max(1.0, max);
        }
    }
}
