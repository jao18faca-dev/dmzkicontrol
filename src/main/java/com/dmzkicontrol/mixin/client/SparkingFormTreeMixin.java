package com.dmzkicontrol.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

/** Arvore de formas do menu do Sparking: sem as formas do stack que viraram normais (ver {@code DivineFormsHide}). */
@Pseudo
@Mixin(targets = "com.yami.dmzsparking.client.menu.frame.SkillsForms", remap = false)
public abstract class SparkingFormTreeMixin {
    @Inject(method = "nodes", at = @At("HEAD"), remap = false, require = 0)
    private static void dmzkicontrol$hideLocked(Map<String, List<?>> groups, Map<String, String> types, List<String> stacks,
                                               CallbackInfoReturnable<List<?>> cir) {
        com.dmzkicontrol.compat.DivineFormsHide.filter(groups);
    }
}
