package com.dmzkicontrol.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * DMZ Sparking: a viagem de capsula entre Terra, Namekusei e o planeta Vegeta passa pelo espaco dele
 * ({@code PodTakeover.takesOver}). Com o Dragon Block Noea o espaco e o do Noea: o Sparking nao assume a capsula, que
 * volta a viajar direto pelo menu do DMZ; subindo acima da altura 500 o Noea leva ao Espaco Profundo dele.
 */
@Pseudo
@Mixin(targets = "com.yami.dmzsparking.travel.PodTakeover", remap = false)
public abstract class SparkingPodTakeoverMixin {
    @Inject(method = "takesOver", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void dmzkicontrol$noeaSpace(String from, String to, CallbackInfoReturnable<Boolean> cir) {
        try {
            if (com.dmzkicontrol.compat.NoeaSpace.active()) cir.setReturnValue(false);
        } catch (Throwable ignored) {
        }
    }
}
