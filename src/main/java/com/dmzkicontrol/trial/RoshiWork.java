package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Trabalho na obra (treino do Mestre Kame): carregar tijolos da pilha ate a obra, um monte de cada vez, com o peso
 * nas costas. Cada entrega levanta um pedaco da parede (so de enfeite: some no fim). Sem voar.
 */
final class RoshiWork extends Trial {
    private static final BlockState BRICKS = Blocks.BRICKS.defaultBlockState();

    RoshiWork() {
        super("roshi_work", "master_roshi", 5, true);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        Vec3 pile, site, along;
        Entity pileBox, load;
        boolean carrying;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            noDash = true;
        }

        private Vec3 onGround(double x, double z) {
            return new Vec3(Math.floor(x) + 0.5, TrialFx.ground(level, x, z), Math.floor(z) + 0.5);
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            Vec3 c = master != null ? master.position() : sp.position();
            double a = Math.toRadians(sp.getYRot() + 90);
            Vec3 fwd = new Vec3(Math.cos(a), 0, Math.sin(a));
            along = new Vec3(-fwd.z, 0, fwd.x);
            pile = onGround(c.x + along.x * 3, c.z + along.z * 3);
            double d = 18 + 3 * lvl;
            site = onGround(c.x + fwd.x * d, c.z + fwd.z * d);
            max = 4 + lvl;
            for (int i = 0; i < 3; i++) prop(TrialFx.block(level, pile.add((i - 1) * 0.55, 0, 0), BRICKS, 0.5f));
            prop(TrialFx.block(level, pile.add(0, 0.5, 0), BRICKS, 0.5f));
            pileBox = prop(TrialFx.hitbox(level, pile, 1.6f, 1.0f));
            double trip = pile.distanceTo(site);
            limit(now, (int) ((max * (2 * trip / (3.4 + 0.2 * lvl) + 2.5) + 10) * 20));
            TrialFx.sound(level, pile, "minecraft:block.stone.place", 1f, 0.8f);
        }

        private void pickUp(ServerPlayer sp) {
            if (carrying) return;
            carrying = true;
            load = prop(TrialFx.block(level, sp.position().add(0, sp.getBbHeight() + 0.1, 0), BRICKS, 0.6f));
            TrialFx.sound(level, pile, "minecraft:block.stone.break", 1f, 0.9f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            if (carrying) {
                if (load != null) load.teleportTo(sp.getX(), sp.getY() + sp.getBbHeight() + 0.1, sp.getZ());
                if (now % 20 == 0) sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, Math.min(2, (lvl - 1) / 2), false, false, false));
                if (now % 3 == 0) {
                    TrialFx.ring(level, sp, site.add(0, 0.1, 0), 2.0, TrialFx.GOLD, 14, now * 0.06);
                    TrialFx.pillar(level, sp, site, 10, true);
                }
                if (sp.position().distanceTo(site) < 2.6) {
                    carrying = false;
                    if (load != null) load.discard();
                    // a parede da obra sobe um pedaco
                    int row = cur / 4, col = cur % 4;
                    Vec3 at = site.add(along.scale((col - 1.5) * 0.9)).add(0, row * 0.9, 0);
                    prop(TrialFx.block(level, at, BRICKS, 0.9f));
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, BRICKS), at.x, at.y + 0.5, at.z, 12, 0.3, 0.3, 0.3, 0.1);
                    TrialFx.sound(level, at, "minecraft:block.stone.place", 1f, 1f);
                    cur++;
                    if (cur >= max) return "win";
                }
            } else {
                if (now % 3 == 0) {
                    TrialFx.ring(level, sp, pile.add(0, 0.1, 0), 1.6, TrialFx.EARTH, 12, now * 0.06);
                    TrialFx.pillar(level, sp, pile, 6, false);
                }
                if (sp.position().distanceTo(pile) < 1.8) pickUp(sp);
            }
            return null;
        }

        @Override
        public boolean onAttack(ServerPlayer sp, Entity target) {
            if (target == pileBox) {
                pickUp(sp);
                return true;
            }
            return false;
        }

        @Override
        public boolean onInteract(ServerPlayer sp, Entity target) {
            return onAttack(sp, target);
        }

        @Override
        public void cleanup(ServerPlayer sp, boolean win) {
            sp.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }

        @Override
        public double points(boolean win) {
            return win ? 0.9 + 0.3 * lvl : 0.5 * cur / Math.max(1.0, max);
        }
    }
}
