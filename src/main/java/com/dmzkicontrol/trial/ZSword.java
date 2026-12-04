package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * A Espada Z (saga Boo, no Mundo Sagrado dos Kaioshins): arrancar a espada da pedra (golpes seguidos no cabo: a forca
 * cai se parar), treinar cortando as pedras atiradas, e no fim o bloco de Katchin - a espada quebra nele, como no anime.
 * A espada e o item do proprio DMZ, so de enfeite (nao vai para o inventario).
 */
final class ZSword extends Trial {
    private static final ResourceLocation SWORD = new ResourceLocation("dragonminez", "z_sword");
    private static final BlockState ROCK = Blocks.STONE.defaultBlockState();
    private static final BlockState KATCHIN = Blocks.NETHERITE_BLOCK.defaultBlockState();

    ZSword() {
        super("z_sword", "master_oldkai", 5, false);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class Rock {
        Entity look, box;
        Vec3 from, to;
        long launched;
        int dur;
        boolean katchin;
    }

    private static final class R extends Run {
        Vec3 stone, hilt, thrower;
        Entity sword, hiltBox;
        double force;
        long pulledAt = -1, nextRock;
        Rock rock;
        int cut, hits, thrown, rocks;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            noDash = false;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            double a = Math.toRadians(sp.getYRot() + 90);
            Vec3 fwd = new Vec3(Math.cos(a), 0, Math.sin(a));
            double x = sp.getX() + fwd.x * 3.5, z = sp.getZ() + fwd.z * 3.5;
            stone = new Vec3(x, TrialFx.ground(level, x, z), z);
            thrower = sp.position().add(fwd.scale(16)).add(0, 3, 0);
            prop(TrialFx.block(level, stone, ROCK, 1.4f));
            Item item = ForgeRegistries.ITEMS.getValue(SWORD);
            ItemStack stack = new ItemStack(item == null || item == Items.AIR ? Items.IRON_SWORD : item);
            Quaternionf rot = new Quaternionf().rotationY((float) Math.toRadians(-sp.getYRot())).rotateZ((float) Math.toRadians(-135));
            hilt = stone.add(0, 2.1, 0);
            sword = prop(TrialFx.item(level, hilt, stack, 1.8f, rot));
            hiltBox = prop(TrialFx.hitbox(level, stone.add(0, 1.4, 0), 0.9f, 1.4f));
            rocks = 4 + lvl;
            max = rocks;
            limit(now, (100 - 5 * lvl) * 20);
            meter = 0;
            TrialFx.sound(level, stone, "minecraft:block.beacon.activate", 0.8f, 0.6f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            if (phase == 3) return "win";
            if (phase == 0) {
                force = Math.max(0, force - (5 + lvl));
                meter = (int) force;
                cur = 0;
                if (now % 6 == 0) level.sendParticles(sp, ParticleTypes.END_ROD, true, hilt.x, hilt.y, hilt.z, 1, 0.1, 0.3, 0.1, 0.01);
                return null;
            }
            if (phase == 1 && pulledAt >= 0 && now - pulledAt <= 12) {
                // a espada sai da pedra e sobe
                double t = (now - pulledAt) / 12.0;
                if (sword != null) sword.teleportTo(hilt.x, hilt.y + t * 1.8, hilt.z);
                if (now - pulledAt == 12 && sword != null) {
                    level.sendParticles(ParticleTypes.FLASH, hilt.x, hilt.y + 1.8, hilt.z, 1, 0, 0, 0, 0);
                    sword.discard();
                    sword = null;
                    nextRock = now + 20;
                }
                return null;
            }
            cur = cut;
            extra = hits;
            meter = -1;
            if (rock == null && now >= nextRock) {
                phase = thrown >= rocks ? 2 : 1;
                launch(sp, now, thrown >= rocks);
            }
            if (rock != null) {
                double t = (now - rock.launched) / (double) rock.dur;
                Vec3 p = rock.from.lerp(rock.to, Math.min(1, t)).add(0, Math.sin(Math.PI * Math.min(1, t)) * 4, 0);
                if (rock.look != null) rock.look.teleportTo(p.x, p.y - 0.4, p.z);
                if (rock.box != null) rock.box.teleportTo(p.x, p.y - 0.45, p.z);
                if (now % 2 == 0) level.sendParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                if (t >= 1) {
                    Vec3 body = sp.position().add(0, 0.9, 0);
                    if (p.distanceTo(body) < 1.8) {
                        hits++;
                        sp.hurt(sp.damageSources().magic(), rock.katchin ? 4f : 3f);
                        Vec3 push = body.subtract(rock.from).multiply(1, 0, 1).normalize().scale(0.7);
                        sp.setDeltaMovement(push.x, 0.3, push.z);
                        sp.hurtMarked = true;
                        TrialFx.sound(level, p, "minecraft:entity.player.attack.knockback", 1f, 0.7f);
                    }
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, rock.katchin ? KATCHIN : ROCK), p.x, p.y, p.z, 20, 0.4, 0.4, 0.4, 0.1);
                    clearRock(now);
                    if (hits > 3) return "hit";
                }
            }
            return null;
        }

        private void launch(ServerPlayer sp, long now, boolean katchin) {
            rock = new Rock();
            rock.katchin = katchin;
            rock.from = thrower.add((sp.getRandom().nextDouble() - 0.5) * 6, sp.getRandom().nextDouble() * 2, 0);
            rock.to = sp.position().add(0, 1.0, 0);
            rock.launched = now;
            rock.dur = katchin ? 40 : 30 - 2 * lvl;
            float size = katchin ? 1.1f : 0.8f;
            rock.look = prop(TrialFx.block(level, rock.from, katchin ? KATCHIN : ROCK, size));
            rock.box = prop(TrialFx.hitbox(level, rock.from, size + 0.5f, size + 0.4f));
            if (!katchin) thrown++;
            TrialFx.sound(level, rock.from, "dragonminez:evasion2", 1f, katchin ? 0.5f : 0.8f);
        }

        private void clearRock(long now) {
            if (rock == null) return;
            if (rock.look != null) rock.look.discard();
            if (rock.box != null) rock.box.discard();
            rock = null;
            nextRock = now + Math.max(8, 20 - 2 * lvl);
        }

        @Override
        public boolean onAttack(ServerPlayer sp, Entity target) {
            long now = level.getGameTime();
            if (phase == 0 && target == hiltBox) {
                force = Math.min(1000, force + 48 - 4 * lvl);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ROCK), stone.x, stone.y + 1.4, stone.z, 6, 0.4, 0.1, 0.4, 0.1);
                TrialFx.sound(level, hilt, "minecraft:block.stone.hit", 1f, 0.6f + (float) force / 1600f);
                if (sword != null) sword.teleportTo(hilt.x + (sp.getRandom().nextDouble() - 0.5) * 0.08, hilt.y + force / 4000.0, hilt.z);
                if (force >= 1000) {
                    phase = 1;
                    pulledAt = now;
                    if (hiltBox != null) hiltBox.discard();
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ROCK), stone.x, stone.y + 1.4, stone.z, 40, 0.6, 0.3, 0.6, 0.2);
                    TrialFx.sound(level, hilt, "dragonminez:sword_out", 1.2f, 0.8f);
                }
                return true;
            }
            if (rock != null && (target == rock.box || target == rock.look)) {
                Vec3 p = rock.box != null ? rock.box.position() : rock.look.position();
                if (rock.katchin) {
                    // a Espada Z quebra no Katchin
                    level.sendParticles(ParticleTypes.CRIT, p.x, p.y + 0.5, p.z, 40, 0.5, 0.5, 0.5, 0.4);
                    level.sendParticles(ParticleTypes.FLASH, p.x, p.y + 0.5, p.z, 1, 0, 0, 0, 0);
                    TrialFx.sound(level, p, "minecraft:block.anvil.land", 1.2f, 1.3f);
                    TrialFx.sound(level, p, "minecraft:entity.item.break", 1.2f, 0.7f);
                    clearRock(now);
                    phase = 3;
                    return true;
                }
                cut++;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ROCK), p.x, p.y + 0.4, p.z, 24, 0.4, 0.4, 0.4, 0.15);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y + 0.4, p.z, 1, 0, 0, 0, 0);
                TrialFx.sound(level, p, "dragonminez:sword_slash", 1f, 1f);
                clearRock(now);
                return true;
            }
            return false;
        }

        @Override
        public boolean onInteract(ServerPlayer sp, Entity target) {
            return onAttack(sp, target);
        }

        @Override
        public double points(boolean win) {
            return win ? 1.2 + 0.4 * lvl : phase >= 1 ? 0.3 + 0.05 * cut : force / 1000.0 * 0.2;
        }
    }
}
