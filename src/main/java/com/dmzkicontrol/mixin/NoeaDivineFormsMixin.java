package com.dmzkicontrol.mixin;

import com.dmzkicontrol.compat.DivineForms;
import com.dragonminez.common.stats.character.Character;
import com.dragonminez.common.stats.extras.FormMasteries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Dragon Block Noea com o Instinto Superior e o Ultra Ego como formas normais (5.12.0): o Instinto Verdadeiro do Noea
 * ({@code TrueUltraInstinct.unlocked}), o dominio do Ultra Ego na raiva ({@code UltraCombatEvents.onHurt}), o nivel no
 * choque de voo e a aura do Ultra Ego leem o stack. Aqui leem por {@link DivineForms} (so com o stack vazio a forma
 * normal aparece no lugar dele). So leitura.
 */
@Pseudo
@Mixin(targets = {
        "com.butterjaffa.noeabosses.TrueUltraInstinct",
        "com.butterjaffa.noeabosses.UltraCombatEvents",
        "com.butterjaffa.noeabosses.FlowClashTierPolicy",
        "com.butterjaffa.noeabosses.client.UltraEgoAuraEvents"
}, remap = false)
public abstract class NoeaDivineFormsMixin {
    @Redirect(method = "*", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/character/Character;getActiveStackFormGroup()Ljava/lang/String;"),
            remap = false, require = 0)
    private static String dmzkicontrol$group(Character c) {
        return DivineForms.group(c, true);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/character/Character;getActiveStackForm()Ljava/lang/String;"),
            remap = false, require = 0)
    private static String dmzkicontrol$form(Character c) {
        return DivineForms.form(c, true);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/character/Character;getStackFormMasteries()Lcom/dragonminez/common/stats/extras/FormMasteries;"),
            remap = false, require = 0)
    private static FormMasteries dmzkicontrol$masteries(Character c) {
        return DivineForms.mergedStack(c);
    }
}
