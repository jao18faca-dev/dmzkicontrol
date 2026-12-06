package com.dmzkicontrol.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Poder de luta do jogador na tela: o DragonMineZ soma os atributos e o numero fica pequeno perto dos chefes da
 * historia. Aqui so o que aparece na tela e multiplicado (menu, HUD, rastreador) - o servidor continua usando o
 * numero original nas contas de esquiva e de luta, entao o equilibrio do jogo nao muda.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.common.stats.StatsData", remap = false)
public abstract class BattlePowerDisplayMixin {
    @Inject(method = "getBattlePowerExact", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void dmzkicontrol$displayScale(CallbackInfoReturnable<Double> cir) {
        try {
            if (!"Render thread".equals(Thread.currentThread().getName())) return;
            double m = com.dmzkicontrol.config.KiControlConfig.get().playerBattlePowerMultiplier;
            if (m <= 0) m = 1.0;
            double v = cir.getReturnValue();
            if (v >= Float.MAX_VALUE) return;
            v *= com.dmzkicontrol.control.FormPower.displayFactor((com.dragonminez.common.stats.StatsData) (Object) this);
            cir.setReturnValue(Math.min((double) Float.MAX_VALUE, v * m));
        } catch (Throwable ignored) {
        }
    }
}
