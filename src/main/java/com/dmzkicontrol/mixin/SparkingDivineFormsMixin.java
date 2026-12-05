package com.dmzkicontrol.mixin;

import com.dmzkicontrol.compat.DivineForms;
import com.dragonminez.common.stats.character.Character;
import com.dragonminez.common.stats.extras.FormMasteries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * DMZ Sparking com o Instinto Superior e o Ultra Ego como formas normais (5.12.0): o desvio do Instinto, a raiva do
 * Ultra Ego, os treinos do Whis e do Beerus e a aura/os pontos de luz do Instinto so olham o stack. Aqui essas classes
 * leem o stack por {@link DivineForms}, que mostra a forma normal ({@code instinctforms}/{@code egoforms}) como a somada
 * de antes, e o dominio dela junto. So leitura: nenhuma destas chamadas troca a forma.
 */
@Pseudo
@Mixin(targets = {
        "com.yami.dmzsparking.divine.UltraInstinctEvasion",
        "com.yami.dmzsparking.divine.UltraEgoFuel",
        "com.yami.dmzsparking.form.InstinctTraining",
        "com.yami.dmzsparking.form.DestroyerCareer",
        "com.yami.dmzsparking.technique.LearningWays",
        "com.yami.dmzsparking.client.FormAuraShell",
        "com.yami.dmzsparking.client.FormLookOverlay",
        "com.yami.dmzsparking.client.UiLightPoints"
}, remap = false)
public abstract class SparkingDivineFormsMixin {
    @Redirect(method = "*", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/character/Character;getActiveStackFormGroup()Ljava/lang/String;"),
            remap = false, require = 0)
    private static String dmzkicontrol$group(Character c) {
        return DivineForms.group(c, false);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/character/Character;getActiveStackForm()Ljava/lang/String;"),
            remap = false, require = 0)
    private static String dmzkicontrol$form(Character c) {
        return DivineForms.form(c, false);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE",
            target = "Lcom/dragonminez/common/stats/character/Character;getStackFormMasteries()Lcom/dragonminez/common/stats/extras/FormMasteries;"),
            remap = false, require = 0)
    private static FormMasteries dmzkicontrol$masteries(Character c) {
        return DivineForms.mergedStack(c);
    }
}
