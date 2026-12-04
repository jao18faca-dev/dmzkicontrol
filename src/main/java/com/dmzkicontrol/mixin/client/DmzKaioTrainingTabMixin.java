package com.dmzkicontrol.mixin.client;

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
 * Aba "Treinar" do Senhor Kaio no dialogo do DMZ: alem do Clone de Sombra, os treinos dele no planeta - pegar o
 * Bubbles e acertar o Gregory. O botao fecha o dialogo e chama /dmzkaio, que confere tudo no servidor.
 * (No DMZ 2.2.1 a lista da aba sai de {@code NpcDialogueContent.lambda$training$14}.)
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.gui.dialogue.NpcDialogueContent", remap = false)
public abstract class DmzKaioTrainingTabMixin {
    @Shadow(remap = false)
    @Final
    private String npcId;

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(method = "lambda$training$14", at = @At("RETURN"), remap = false, require = 0)
    private void dmzkicontrol$kaioTrainings(CallbackInfoReturnable<List> cir) {
        if (!"kingkai".equals(npcId)) return;
        List list = cir.getReturnValue();
        if (list == null) return;
        try {
            list.add(com.dragonminez.client.gui.dialogue.DialogueOption.of("dmzkicontrol_bubbles",
                    Component.translatable("gui.dmzkicontrol.kaio.bubbles"), () -> com.dmzkicontrol.client.KaioTab.run("bubbles")));
            list.add(com.dragonminez.client.gui.dialogue.DialogueOption.of("dmzkicontrol_gregory",
                    Component.translatable("gui.dmzkicontrol.kaio.gregory"), () -> com.dmzkicontrol.client.KaioTab.run("gregory")));
        } catch (Throwable ignored) {
        }
    }
}
