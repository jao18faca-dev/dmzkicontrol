package com.dmzkicontrol.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Depois das animacoes do jogador do DMZ: hitstop e amassa-e-estica nas lutas (AnimeFx). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.model.DMZPlayerModel", remap = false)
public abstract class DmzPlayerModelAnimeMixin {
    @Inject(method = "setCustomAnimations(Lnet/minecraft/client/player/AbstractClientPlayer;JLsoftware/bernie/geckolib/core/animation/AnimationState;)V",
            at = @At("TAIL"), remap = false, require = 0)
    @SuppressWarnings({"rawtypes"})
    private void dmzkicontrol$anime(net.minecraft.client.player.AbstractClientPlayer player, long instanceId,
                                    software.bernie.geckolib.core.animation.AnimationState state, CallbackInfo ci) {
        try {
            Object self = this;
            com.dmzkicontrol.client.anime.AnimeFx.apply(player, ((software.bernie.geckolib.model.GeoModel) self).getAnimationProcessor(), state.getPartialTick());
            com.dmzkicontrol.client.body.Hands.track(player, ((software.bernie.geckolib.model.GeoModel) self).getAnimationProcessor());
        } catch (Throwable ignored) {
        }
    }
}
