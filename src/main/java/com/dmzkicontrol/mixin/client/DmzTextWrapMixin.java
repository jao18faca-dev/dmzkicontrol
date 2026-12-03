package com.dmzkicontrol.mixin.client;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Quebra de linha dos nomes no menu radial do DragonMineZ: o original corta no meio da palavra quando ela nao cabe
 * ("Superfo / rmas", "Habilidad / es"). Aqui so quebra entre palavras; palavra comprida fica inteira na linha dela.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.util.TextUtil", remap = false)
public abstract class DmzTextWrapMixin {
    @Inject(method = "wrap(Lnet/minecraft/client/gui/Font;Ljava/lang/String;ILnet/minecraft/network/chat/Style;)Ljava/util/List;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void dmzkicontrol$wordWrap(Font font, String text, int width, Style style, CallbackInfoReturnable<List<String>> cir) {
        try {
            List<String> out = new ArrayList<>();
            if (text == null || text.isEmpty()) {
                out.add("");
                cir.setReturnValue(out);
                return;
            }
            for (String para : text.split("\n", -1)) {
                StringBuilder line = new StringBuilder();
                for (String word : para.trim().split("\\s+")) {
                    if (word.isEmpty()) continue;
                    String trial = line.length() == 0 ? word : line + " " + word;
                    if (line.length() == 0 || font.width(Component.literal(trial).withStyle(style)) <= width) {
                        line.setLength(0);
                        line.append(trial);
                    } else {
                        out.add(line.toString());
                        line.setLength(0);
                        line.append(word);
                    }
                }
                out.add(line.toString());
            }
            cir.setReturnValue(out);
        } catch (Throwable ignored) {
            // deixa o original cuidar
        }
    }
}
