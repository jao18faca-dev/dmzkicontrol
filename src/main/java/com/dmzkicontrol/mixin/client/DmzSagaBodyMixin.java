package com.dmzkicontrol.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Depois das animacoes dos chefes do DMZ, deforma a barriga (osso "belly") quando o golpe pede. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.init.entities.model.sagas.DBSagaModel", remap = false)
public abstract class DmzSagaBodyMixin {
    @Inject(method = "setCustomAnimations", at = @At("TAIL"), remap = false, require = 0)
    @SuppressWarnings({"rawtypes"})
    private void dmzkicontrol$bodyDent(com.dragonminez.common.init.entities.sagas.DBSagasEntity animatable, long instanceId, software.bernie.geckolib.core.animation.AnimationState state, CallbackInfo ci) {
        try {
            if (animatable != null) {
                net.minecraft.world.entity.Entity e = animatable;
                Object self = this;
                com.dmzkicontrol.client.body.BodyDent.apply(e, ((software.bernie.geckolib.model.GeoModel) self).getAnimationProcessor(), state.getPartialTick());
                com.dmzkicontrol.client.body.BossPose.apply(e, ((software.bernie.geckolib.model.GeoModel) self).getAnimationProcessor(), state.getPartialTick());
                com.dmzkicontrol.client.body.BossMoves.apply(e, ((software.bernie.geckolib.model.GeoModel) self).getAnimationProcessor(), state.getPartialTick());
                com.dmzkicontrol.client.anime.AnimeFx.apply(e, ((software.bernie.geckolib.model.GeoModel) self).getAnimationProcessor(), state.getPartialTick());
                com.dmzkicontrol.client.body.Maim.apply(e, ((software.bernie.geckolib.model.GeoModel) self).getAnimationProcessor());
                com.dmzkicontrol.client.body.Hands.track(e, ((software.bernie.geckolib.model.GeoModel) self).getAnimationProcessor());
            }
        } catch (Throwable ignored) {
        }
    }
}
