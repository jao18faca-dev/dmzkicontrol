package com.dmzkicontrol.trial;

import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Transformado o tempo todo (saga do Cell: o Goku e o Gohan vivem como Super Saiyajin para a forma nao pesar mais).
 * Comece ja transformado (qualquer forma do DMZ) e nao destransforme ate o tempo acabar - pode treinar, lutar, andar.
 * Na Sala do Espirito e do Tempo o TP rende 50% a mais. Vencer da dominio na forma em que esta (5.13.0, pedido do
 * dono): +2 no nivel 1, +1 a cada nivel (+6 no 5), x1,5 na Sala do Tempo, pela conta do DMZ ({@code gainMastery}: bonus
 * da raca, teto da forma, forma somada no dominio dela).
 */
final class FullPower extends Trial {
    private static final ResourceLocation CHAMBER = new ResourceLocation("dragonminez", "time_chamber");

    FullPower() {
        super("full_power", "master_goku", 5, false);
    }

    static boolean transformed(ServerPlayer sp) {
        StatsData d = StatsProvider.get(StatsCapability.INSTANCE, sp).resolve().orElse(null);
        if (d == null) return false;
        try {
            return d.getCharacter().hasActiveForm();
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public String refuse(ServerPlayer sp, @Nullable Entity master, boolean command) {
        return transformed(sp) ? null : "need_form";
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        boolean chamber;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            timeoutWins = true;
            noFly = false;
            noTeleport = false;
            keepDimension = false;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            limit(now, (60 + 60 * lvl) * 20);
            TrialFx.sound(level, sp.position(), "dragonminez:aura_start", 0.8f, 1.0f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            cur = (int) (elapsed(now) / 20);
            max = limitTicks / 20;
            chamber = CHAMBER.equals(sp.level().dimension().location());
            extra = chamber ? 1 : 0;
            if (now % 20 == 0 && !transformed(sp)) return "lost_form";
            if (now % 40 == 0) sp.serverLevel().sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1, sp.getZ(), 3, 0.4, 0.6, 0.4, 0.02);
            return null;
        }

        /** Dominio ganho ao vencer este nivel. */
        double mastery() {
            double m = 2 + (lvl - 1);
            return chamber ? m * 1.5 : m;
        }

        @Override
        public void cleanup(ServerPlayer sp, boolean win) {
            if (!win) return;
            StatsData d = StatsProvider.get(StatsCapability.INSTANCE, sp).resolve().orElse(null);
            if (d == null) return;
            try {
                com.dragonminez.common.stats.character.Character c = d.getCharacter();
                if (!c.hasActiveForm()) return;
                double add = mastery();
                c.gainMastery(c.getActiveFormGroup(), c.getActiveForm(), add);
                String sg = c.getActiveStackFormGroup(), sf = c.getActiveStackForm();
                if (sg != null && !sg.isEmpty() && sf != null && !sf.isEmpty()) c.gainMastery(sg, sf, add);
                com.dragonminez.common.network.NetworkHandler.sendToTrackingEntityAndSelf(new com.dragonminez.common.network.S2C.StatsSyncS2C(sp), sp);
                sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("trial.dmzkicontrol.full_power.mastery",
                        String.format(java.util.Locale.ROOT, "%.1f", add).replace(".0", "")).withStyle(net.minecraft.ChatFormatting.AQUA), false);
            } catch (Throwable ignored) {
            }
        }

        @Override
        public double points(boolean win) {
            double p = win ? 1.4 + 0.6 * lvl : 1.0 * elapsed(level.getGameTime()) / Math.max(1.0, limitTicks);
            return chamber ? p * 1.5 : p;
        }
    }
}
