package com.dmzkicontrol.mixin;

import com.dmzkicontrol.compat.DivineForms;
import com.dragonminez.common.stats.StatsData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dragon Block Noea: {@code AbsorbedForms.stackGroup/stackId/stackMastery} e por onde o Noea le o stack (Instinto
 * Verdadeiro, raiva e desvio do Ultra Ego, escala divina, chuva do Instinto, rotulos). Com o stack vazio e o Instinto
 * ou o Ultra Ego normais ativos (5.12.0), responde como se fossem os somados de antes. Forma absorvida (Majin) fica
 * como o Noea guardou.
 */
@Pseudo
@Mixin(targets = "com.butterjaffa.noeabosses.AbsorbedForms", remap = false)
public abstract class NoeaAbsorbedFormsMixin {
    @Inject(method = "stackGroup", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void dmzkicontrol$group(StatsData d, CallbackInfoReturnable<String> cir) {
        if (d == null || !same(cir.getReturnValue(), d.getCharacter().getActiveStackFormGroup())) return;
        cir.setReturnValue(DivineForms.group(d.getCharacter(), true));
    }

    @Inject(method = "stackId", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void dmzkicontrol$id(StatsData d, CallbackInfoReturnable<String> cir) {
        if (d == null || !same(cir.getReturnValue(), d.getCharacter().getActiveStackForm())) return;
        cir.setReturnValue(DivineForms.form(d.getCharacter(), true));
    }

    @Inject(method = "stackMastery", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void dmzkicontrol$mastery(StatsData d, String group, String form, CallbackInfoReturnable<Double> cir) {
        Double v = cir.getReturnValue();
        cir.setReturnValue(DivineForms.mastery(d, group, form, v == null ? 0.0 : v));
    }

    /** O valor veio do proprio stack do jogador (nao de uma forma absorvida). */
    private static boolean same(String a, String b) {
        return (a == null || a.isEmpty()) ? (b == null || b.isEmpty()) : a.equals(b);
    }
}
