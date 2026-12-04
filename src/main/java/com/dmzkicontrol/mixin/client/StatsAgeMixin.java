package com.dmzkicontrol.mixin.client;

import com.dmzkicontrol.client.ClientAge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Idade do jogador na tela de status do DMZ, entre o nome (y 19) e a raca (y 46). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.gui.character.CharacterStatsScreen", remap = false)
public abstract class StatsAgeMixin {
    @Inject(method = "renderPlayerInfo", at = @At("TAIL"), remap = false, require = 0)
    private void dmzkicontrol$age(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, int offY, CallbackInfo ci) {
        try {
            int age = ClientAge.mine();
            if (age <= 0) return;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            int cx = ClientAge.uiWidth(this) / 2;
            com.dragonminez.client.util.TextUtil.drawCenteredStringWithBorder(g, mc.font,
                    net.minecraft.network.chat.Component.translatable("gui.dmzkicontrol.age", age), cx, 32 + offY, 0xD8D8D8, 0);
        } catch (Throwable ignored) {
        }
    }
}
