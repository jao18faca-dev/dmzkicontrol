package com.dmzkicontrol.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collection;
import java.util.Map;

/**
 * Arvore de formas do DMZ ({@code SkillsMenuScreen.buildFormsTree}): as formas do stack vem do unico
 * {@code Map.values()} do metodo; as que viraram normais saem (ver {@code DivineFormsHide}).
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.gui.character.SkillsMenuScreen", remap = false)
public abstract class DmzFormTreeMixin {
    @Redirect(method = "buildFormsTree", at = @At(value = "INVOKE", target = "Ljava/util/Map;values()Ljava/util/Collection;"),
            remap = false, require = 0)
    private Collection<?> dmzkicontrol$visibleStack(Map<?, ?> forms) {
        return com.dmzkicontrol.compat.DivineFormsHide.visible(forms.values());
    }
}
