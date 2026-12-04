package com.dmzkicontrol.mixin.client;

import com.dmzkicontrol.client.trial.TrialTab;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Treinos da historia (5.3) no dialogo dos mestres do DMZ: na aba "Treinar" (Mestre Kame, Piccolo, Goku, Gohan,
 * Kuririn, Velho Kaioshin, Senhor Kaio) e, para quem nao tem essa aba (Karin, Senhor Enma, Mr. Popo), direto na lista principal.
 * O botao fecha o dialogo e chama /dmztreino, que confere tudo no servidor.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.gui.dialogue.NpcDialogueContent", remap = false)
public abstract class DmzTrialTabMixin {
    @Shadow(remap = false)
    @Final
    private String npcId;

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(method = "lambda$training$14", at = @At("RETURN"), remap = false, require = 0)
    private void dmzkicontrol$trialTab(CallbackInfoReturnable<List> cir) {
        dmzkicontrol$addTrials(cir.getReturnValue(), TrialTab.tab(npcId));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(method = "rootOptions", at = @At("RETURN"), remap = false, require = 0)
    private void dmzkicontrol$trialRoot(CallbackInfoReturnable<List> cir) {
        dmzkicontrol$addTrials(cir.getReturnValue(), TrialTab.root(npcId));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void dmzkicontrol$addTrials(List list, String[] ids) {
        if (list == null || ids == null) return;
        try {
            for (String id : ids) {
                list.add(com.dragonminez.client.gui.dialogue.DialogueOption.of("dmzkicontrol_" + id,
                        Component.translatable("trial.dmzkicontrol." + id + ".name"), () -> TrialTab.run(id)));
            }
        } catch (Throwable ignored) {
        }
    }
}
