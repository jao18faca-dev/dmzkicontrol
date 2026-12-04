package com.dmzkicontrol.trial;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Esconder o ki (saga de Namekusei: o Kuririn e o Gohan fogem dos rastreadores dos soldados do Freeza). Chegue ao
 * esconderijo marcado. De tempos em tempos o rastreador apita e um soldado passa varrendo: na hora da varredura
 * fique agachado (ki escondido) e sem correr. Ser visto 3 vezes acaba o treino.
 */
final class HideKi extends Trial {
    private static final ResourceLocation SOLDIER = new ResourceLocation("dragonminez", "saga_friezasoldier01");

    HideKi() {
        super("hide_ki", "master_krillin", 5, true);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        Vec3 goal, start;
        long nextScan, warnAt, scanEnd;
        boolean spotted;
        Entity soldier;
        Vec3 flyFrom, flyTo;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            noDash = true;
            max = lvl >= 4 ? 2 : 3;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            start = sp.position();
            double a = Math.toRadians(sp.getYRot() + 90);
            double d = 50 + 10 * lvl;
            double x = sp.getX() + Math.cos(a) * d, z = sp.getZ() + Math.sin(a) * d;
            goal = new Vec3(Math.floor(x) + 0.5, TrialFx.ground(level, x, z), Math.floor(z) + 0.5);
            limit(now, (int) ((d / 2.6 + 25) * 20));
            schedule(now);
        }

        private void schedule(long now) {
            warnAt = now + 90 + level.getRandom().nextInt(60) - 8 * lvl;
            nextScan = warnAt + 32 - 3 * lvl;
            scanEnd = nextScan + 40;
            spotted = false;
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            extra = (int) sp.position().multiply(1, 0, 1).distanceTo(goal.multiply(1, 0, 1));
            if (now % 4 == 0) {
                TrialFx.ring(level, sp, goal.add(0, 0.1, 0), 2.4, TrialFx.GREEN, 16, now * 0.05);
                TrialFx.pillar(level, sp, goal, 8, false);
            }
            if (extra < 3) return "win";
            if (now >= warnAt && now < nextScan) {
                // o rastreador apita cada vez mais rapido
                phase = 1;
                long left = nextScan - now;
                if (left % (left > 15 ? 8 : 4) == 0) TrialFx.soundTo(sp, "dragonminez:lockon", 0.9f, 1.4f + (15 - Math.min(15, left)) * 0.03f);
                if (soldier == null && now - warnAt < 2) spawnSoldier(sp);
                moveSoldier(now);
            } else if (now >= nextScan && now < scanEnd) {
                phase = 2;
                moveSoldier(now);
                double r = 3 + (now - nextScan) * 0.5;
                TrialFx.ring(level, sp, sp.position().add(0, 0.2, 0), Math.min(r, 14), TrialFx.RED, 24, now * 0.1);
                boolean hidden = sp.isShiftKeyDown() && !sp.isSprinting();
                if (!hidden && !spotted) {
                    spotted = true;
                    cur++;
                    TrialFx.soundTo(sp, "dragonminez:lockon", 1.2f, 0.6f);
                    TrialFx.sound(level, sp.position(), "minecraft:block.note_block.pling", 1f, 0.5f);
                    sp.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false, false));
                    level.sendParticles(ParticleTypes.FLASH, sp.getX(), sp.getY() + 1, sp.getZ(), 1, 0, 0, 0, 0);
                    sp.displayClientMessage(Component.translatable("trial.dmzkicontrol.hide_ki.spotted", cur, max).withStyle(ChatFormatting.RED), true);
                    if (cur >= max) return "spotted";
                }
            } else if (now >= scanEnd) {
                phase = 0;
                removeSoldier();
                schedule(now);
            } else {
                phase = 0;
            }
            return null;
        }

        private void spawnSoldier(ServerPlayer sp) {
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(SOLDIER);
            if (type == null) return;
            try {
                double a = sp.getRandom().nextDouble() * Math.PI * 2;
                Vec3 side = new Vec3(Math.cos(a), 0, Math.sin(a));
                flyFrom = sp.position().add(side.scale(-40)).add(0, 16, 0);
                flyTo = sp.position().add(side.scale(40)).add(0, 16, 0);
                Entity e = type.create(level);
                if (e == null) return;
                e.moveTo(flyFrom.x, flyFrom.y, flyFrom.z, (float) Math.toDegrees(Math.atan2(-side.x, side.z)), 0f);
                e.setNoGravity(true);
                e.setInvulnerable(true);
                e.setSilent(true);
                if (e instanceof Mob m) {
                    m.setNoAi(true);
                    m.setPersistenceRequired();
                }
                level.addFreshEntity(e);
                soldier = prop(e);
            } catch (Throwable t) {
                soldier = null;
            }
        }

        private void moveSoldier(long now) {
            if (soldier == null || flyFrom == null) return;
            double t = (now - warnAt) / (double) (scanEnd - warnAt);
            Vec3 p = flyFrom.lerp(flyTo, Math.min(1, t));
            soldier.teleportTo(p.x, p.y, p.z);
        }

        private void removeSoldier() {
            if (soldier != null) {
                soldier.discard();
                props.remove(soldier);
                soldier = null;
            }
        }

        @Override
        public double points(boolean win) {
            double done = start == null ? 0 : 1 - Math.min(1, extra / Math.max(1.0, start.distanceTo(goal)));
            return win ? 1.0 + 0.35 * lvl - 0.15 * cur : 0.5 * done;
        }
    }
}
