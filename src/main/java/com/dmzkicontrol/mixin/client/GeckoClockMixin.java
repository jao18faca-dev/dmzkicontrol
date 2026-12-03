package com.dmzkicontrol.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Troca o tempo que o GeckoLib passa para os controladores de animacao pelo relogio de cada lutador
 * ({@link com.dmzkicontrol.client.anime.AnimClock}): no congelamento do impacto a animacao para e segue do
 * mesmo quadro, sem pular.
 */
@Mixin(value = software.bernie.geckolib.model.GeoModel.class, remap = false)
public abstract class GeckoClockMixin {
    @Redirect(method = "handleAnimations", remap = false, require = 0,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lsoftware/bernie/geckolib/core/animation/AnimationProcessor;tickAnimation(Lsoftware/bernie/geckolib/core/animatable/GeoAnimatable;Lsoftware/bernie/geckolib/core/animatable/model/CoreGeoModel;Lsoftware/bernie/geckolib/core/animation/AnimatableManager;DLsoftware/bernie/geckolib/core/animation/AnimationState;Z)V"))
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void dmzkicontrol$clock(software.bernie.geckolib.core.animation.AnimationProcessor processor,
                                    software.bernie.geckolib.core.animatable.GeoAnimatable animatable,
                                    software.bernie.geckolib.core.animatable.model.CoreGeoModel model,
                                    software.bernie.geckolib.core.animation.AnimatableManager manager,
                                    double time,
                                    software.bernie.geckolib.core.animation.AnimationState state,
                                    boolean crash) {
        double t = time;
        try {
            t = com.dmzkicontrol.client.anime.AnimClock.adjust(animatable, time);
        } catch (Throwable ignored) {
        }
        processor.tickAnimation(animatable, model, manager, t, state, crash);
    }
}
