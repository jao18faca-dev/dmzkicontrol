package com.dmzkicontrol.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mistico no stack: o DMZ da a ele o valor da melhor forma do jogador + 1 (Ultra Ego x13,5 vira Mistico x14,5) e
 * depois multiplica pela forma ativa, entao Ultra Ego + Mistico dava x195. Por cima de uma forma, o Mistico passa a
 * somar o bonus proprio dele (multiplicador da forma Mistico - 1) ao que ja estiver valendo: Ultra Ego + Mistico fica
 * x14,5, igual ao Mistico no corpo base. Sem forma ativa nada muda. Desliga com {@code mysticStackAdds}.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.common.stats.StatsData", remap = false)
public abstract class MysticStackMixin {
    @Inject(method = "getStackFormMultiplier", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void dmzkicontrol$mysticAdds(String stat, CallbackInfoReturnable<Double> cir) {
        try {
            if (!com.dmzkicontrol.config.KiControlConfig.get().mysticStackAdds) return;
            var self = (com.dragonminez.common.stats.StatsData) (Object) this;
            var c = self.getCharacter();
            if (c == null || !c.hasActiveForm() || c.getActiveForm() == null || c.getActiveForm().isEmpty()) return;
            String group = c.getActiveStackFormGroup(), form = c.getActiveStackForm();
            if (group == null || form == null || !"ultimate".equalsIgnoreCase(group)) return;
            var cfg = com.dragonminez.common.config.ConfigManager.getStackFormGroup(group);
            var data = cfg == null ? null : cfg.getForm(form);
            if (data == null) return;
            double orig = cir.getReturnValue();
            double f = self.getFormMultiplier(stat);
            if (!(f > 1.0) || !(orig > 1.0)) return;
            double own = Math.max(1.0, base(data, stat));
            // o que o jogador teria com o Mistico no corpo base, ou a forma ativa + o bonus do Mistico
            double total = Math.max(orig, f + own - 1.0);
            // o DMZ junta forma, stack e efeitos multiplicando (padrao) ou somando os bonus
            Boolean mul = com.dragonminez.common.config.ConfigManager.getServerConfig().getGameplay().getMultiplicationInsteadOfAdditionForMultipliers();
            double stack = Boolean.FALSE.equals(mul) ? 1.0 + (total - f) : total / f;
            cir.setReturnValue(Math.max(1.0, stack));
        } catch (Throwable ignored) {
        }
    }

    private static double base(com.dragonminez.common.config.FormConfig.FormData d, String stat) {
        Double v = switch (stat == null ? "" : stat.toUpperCase(java.util.Locale.ROOT)) {
            case "STR" -> d.getStrMultiplier();
            case "SKP" -> d.getSkpMultiplier();
            case "STM" -> d.getStmMultiplier();
            case "DEF", "RES" -> d.getDefMultiplier();
            case "VIT" -> d.getVitMultiplier();
            case "PWR" -> d.getPwrMultiplier();
            case "ENE" -> d.getEneMultiplier();
            case "SPEED" -> d.getSpeedMultiplier();
            default -> null;
        };
        return v == null ? 1.0 : v;
    }
}
