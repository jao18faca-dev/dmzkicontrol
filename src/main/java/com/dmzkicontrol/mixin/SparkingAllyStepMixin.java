package com.dmzkicontrol.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.UUID;

/**
 * DMZ Sparking: na historia, Piccolo, Gohan, Kuririn e os outros chegam voando e lutam junto ({@code AllyFight.step},
 * chamado pelas cenas Saiyajin, Freeza e Super). Pedido do dono: quem vem so para ajudar na luta nao aparece enquanto
 * ela acontece; volta quando acaba (para o fim da cena). NPCs de missao nao passam por aqui.
 */
@Pseudo
@Mixin(targets = "com.yami.dmzsparking.story.AllyFight", remap = false)
public abstract class SparkingAllyStepMixin {
    @Inject(method = "step", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void dmzkicontrol$noHelpers(Entity ally, UUID player, List<LivingEntity> foes, CallbackInfoReturnable<Boolean> cir) {
        try {
            if (com.dmzkicontrol.story.SparkingHelpers.step(ally, foes)) cir.setReturnValue(false);
        } catch (Throwable ignored) {
        }
    }
}
