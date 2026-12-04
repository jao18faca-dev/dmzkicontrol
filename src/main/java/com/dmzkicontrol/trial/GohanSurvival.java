package com.dmzkicontrol.trial;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Sozinho na natureza (saga Saiyajin: o Piccolo larga o Gohan para sobreviver seis meses). Fique dentro da area,
 * com fome, sem voar, ate o tempo acabar. Os dinossauros e o tigre-dentes-de-sabre do DMZ vem cacar; as macas caem
 * das arvores de vez em quando. Ninguem morre de verdade: quem cai perde o treino.
 */
final class GohanSurvival extends Trial {
    private static final String[] HUNTERS = {"dino1", "sabertooth", "dino2"};

    GohanSurvival() {
        super("gohan_survival", "master_piccolo", 5, false);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        static final double AREA = 36;
        Vec3 center;
        long nextHunter, nextFruit;
        int hunted;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            timeoutWins = true;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            center = sp.position();
            limit(now, (150 + 30 * lvl) * 20);
            nextHunter = now + 200;
            nextFruit = now + 300;
            sp.getFoodData().setFoodLevel(Math.min(sp.getFoodData().getFoodLevel(), 8));
            sp.getFoodData().setSaturation(0);
            TrialFx.sound(level, center, "minecraft:entity.wolf.howl", 0.8f, 0.8f);
        }

        private int alive() {
            int n = 0;
            for (Entity e : props) if (e instanceof Mob && e.isAlive()) n++;
            return n;
        }

        private void spawnHunter(ServerPlayer sp) {
            RandomSource r = sp.getRandom();
            String id = HUNTERS[Math.min(HUNTERS.length - 1, r.nextInt(1 + Math.min(2, lvl / 2)))];
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("dragonminez", id));
            if (type == null) return;
            for (int i = 0; i < 12; i++) {
                double a = r.nextDouble() * Math.PI * 2;
                double x = sp.getX() + Math.cos(a) * 18, z = sp.getZ() + Math.sin(a) * 18;
                if (new Vec3(x, center.y, z).distanceTo(center) > AREA) continue;
                int y = TrialFx.ground(level, x, z);
                if (!level.getFluidState(BlockPos.containing(x, y - 1, z)).isEmpty()) continue;
                Entity e = type.create(level);
                if (e == null) return;
                e.moveTo(x, y, z, r.nextFloat() * 360f, 0f);
                if (e instanceof Mob m) {
                    m.setPersistenceRequired();
                    m.setTarget(sp);
                }
                level.addFreshEntity(e);
                prop(e);
                hunted++;
                TrialFx.sound(level, e.position(), "minecraft:entity.ravager.roar", 1.2f, 1.1f);
                return;
            }
        }

        /** Uma maca cai de uma arvore perto (o Gohan viveu de fruta). */
        private void dropFruit(ServerPlayer sp) {
            RandomSource r = sp.getRandom();
            for (int i = 0; i < 40; i++) {
                BlockPos p = BlockPos.containing(sp.getX() + r.nextInt(25) - 12, sp.getY() + r.nextInt(10), sp.getZ() + r.nextInt(25) - 12);
                if (!level.getBlockState(p).is(BlockTags.LEAVES) || !level.getBlockState(p.below()).isAir()) continue;
                ItemEntity it = new ItemEntity(level, p.getX() + 0.5, p.getY() - 0.2, p.getZ() + 0.5, new ItemStack(Items.APPLE));
                level.addFreshEntity(it);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
                return;
            }
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            cur = (int) (elapsed(now) / 20);
            max = limitTicks / 20;
            extra = hunted;
            double d = sp.position().multiply(1, 0, 1).distanceTo(center.multiply(1, 0, 1));
            if (d > AREA + 6) return "left_area";
            if (d > AREA - 6 && now % 4 == 0) {
                Vec3 out = sp.position().subtract(center).multiply(1, 0, 1).normalize();
                for (int i = -6; i <= 6; i++) {
                    double a = Math.atan2(out.z, out.x) + i * 0.06;
                    double x = center.x + Math.cos(a) * AREA, z = center.z + Math.sin(a) * AREA;
                    for (int h = 0; h < 3; h++) level.sendParticles(sp, TrialFx.RED, true, x, sp.getY() + h, z, 1, 0, 0, 0, 0);
                }
                if (d > AREA && now % 20 == 0) sp.displayClientMessage(Component.translatable("trial.dmzkicontrol.gohan_survival.border").withStyle(ChatFormatting.RED), true);
            }
            if (now >= nextHunter) {
                nextHunter = now + (40 - 4 * lvl) * 20L;
                if (alive() < 1 + lvl / 2) spawnHunter(sp);
            }
            for (Entity e : props) {
                if (e instanceof Mob m && m.isAlive() && m.getTarget() == null && now % 20 == 0) m.setTarget(sp);
            }
            if (now >= nextFruit) {
                nextFruit = now + 500;
                dropFruit(sp);
            }
            return null;
        }

        @Override
        public double points(boolean win) {
            return win ? 1.6 + 0.5 * lvl : 1.2 * cur / Math.max(1.0, max);
        }
    }
}
