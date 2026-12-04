package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * O peixe gigante (o primeiro capitulo de Dragon Ball: o Goku pesca o almoco no rio). O peixe e o do proprio DMZ.
 * Entre na agua, agarre o peixe (golpe ou clique nele) e segure: ele se debate e puxa; aperte agachar para nao soltar.
 * Leve-o para a terra firme e fique la segurando. Se ele escapar, da para agarrar de novo enquanto houver tempo.
 */
final class GokuFish extends Trial {
    private static final ResourceLocation FISH = new ResourceLocation("dragonminez", "giant_fish");

    GokuFish() {
        super("goku_fish", "master_goku", 5, true);
    }

    @Override
    public String refuse(ServerPlayer sp, @Nullable Entity master, boolean command) {
        if (!ForgeRegistries.ENTITY_TYPES.containsKey(FISH)) return "no_fish";
        Vec3 c = master != null ? master.position() : sp.position();
        return RoshiLake.findLake(sp.serverLevel(), c, 3) == null ? "no_lake" : null;
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        Entity fish;
        boolean held;
        double grip;
        long nextYank;
        int landTicks, escapes;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            max = 40;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            Vec3 c = master != null ? master.position() : sp.position();
            Vec3 w = RoshiLake.findLake(level, c, 3);
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(FISH);
            fish = type == null ? null : type.create(level);
            if (fish == null || w == null) throw new IllegalStateException("sem peixe");
            fish.moveTo(w.x, w.y - 1.6, w.z, sp.getRandom().nextFloat() * 360f, 0f);
            if (fish instanceof Mob m) m.setPersistenceRequired();
            level.addFreshEntity(fish);
            prop(fish);
            limit(now, (95 - 8 * lvl) * 20);
            TrialFx.sound(level, w, "minecraft:entity.generic.splash", 1.2f, 0.7f);
        }

        private void grab(ServerPlayer sp) {
            if (held) return;
            held = true;
            grip = 600;
            nextYank = level.getGameTime() + 20;
            if (fish instanceof Mob m) m.setNoAi(true);
            phase = 1;
            TrialFx.sound(level, fish.position(), "dragonminez:block1", 1f, 0.8f);
            level.sendParticles(ParticleTypes.SPLASH, fish.getX(), fish.getY() + 0.5, fish.getZ(), 30, 0.8, 0.3, 0.8, 0.2);
        }

        private void release(ServerPlayer sp) {
            held = false;
            phase = 0;
            escapes++;
            if (fish instanceof Mob m) m.setNoAi(false);
            Vec3 away = fish.position().subtract(sp.position()).multiply(1, 0, 1).normalize().scale(1.2).add(0, 0.3, 0);
            fish.setDeltaMovement(away);
            TrialFx.sound(level, fish.position(), "minecraft:entity.generic.splash", 1.2f, 0.9f);
        }

        @Override
        public void onSneakPress(ServerPlayer sp, long now) {
            if (held) grip = Math.min(1000, grip + 70 - 5 * lvl);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            if (fish == null || !fish.isAlive()) return "fish_escaped";
            extra = escapes;
            if (!held) {
                meter = -1;
                cur = 0;
                if (now % 10 == 0) level.sendParticles(sp, ParticleTypes.BUBBLE, true, fish.getX(), fish.getY() + 0.5, fish.getZ(), 4, 0.5, 0.3, 0.5, 0.05);
                if (fish.distanceTo(sp) > 40) return "fish_escaped";
                return null;
            }
            // segurando: o peixe fica na frente e se debate
            Vec3 look = sp.getLookAngle().multiply(1, 0, 1).normalize();
            Vec3 at = sp.position().add(look.scale(1.6)).add(0, 0.4, 0);
            fish.teleportTo(at.x, at.y, at.z);
            fish.setYRot(sp.getYRot() + 90f + (float) Math.sin(now * 0.9) * 25f);
            grip -= 4 + 1.2 * lvl;
            if (now >= nextYank) {
                nextYank = now + 10 + sp.getRandom().nextInt(16) - lvl;
                grip -= 50 + 12 * lvl;
                double a = sp.getRandom().nextDouble() * Math.PI * 2;
                double f = 0.35 + 0.08 * lvl;
                sp.setDeltaMovement(sp.getDeltaMovement().add(Math.cos(a) * f, 0.18, Math.sin(a) * f));
                sp.hurtMarked = true;
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.5, at.z, 16, 0.6, 0.3, 0.6, 0.2);
                TrialFx.sound(level, at, "minecraft:entity.fish.flop", 1.4f, 0.6f);
            }
            meter = (int) Math.max(0, grip);
            if (grip <= 0) {
                release(sp);
                return null;
            }
            boolean dry = sp.onGround() && !sp.isInWater() && level.getFluidState(sp.blockPosition().below()).isEmpty();
            landTicks = dry ? landTicks + 1 : 0;
            cur = landTicks;
            if (landTicks >= max) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 0.6, at.z, 20, 0.8, 0.5, 0.8, 0);
                TrialFx.sound(level, at, "minecraft:entity.player.burp", 1f, 0.9f);
                return "win";
            }
            return null;
        }

        @Override
        public boolean onAttack(ServerPlayer sp, Entity target) {
            if (target != fish) return false;
            grab(sp);
            return true;
        }

        @Override
        public boolean onInteract(ServerPlayer sp, Entity target) {
            return onAttack(sp, target);
        }

        @Override
        public double points(boolean win) {
            return win ? 0.9 + 0.3 * lvl - 0.1 * Math.min(3, escapes) : held ? 0.3 : 0.1;
        }
    }
}
