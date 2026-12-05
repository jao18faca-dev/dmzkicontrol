package com.dmzkicontrol.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Danca da Fusao (Metamoru) do DMZ: {@code FusionLogic.metamoruBlocker} so deixa fundir a mesma raca (unico
 * {@code String.equals} do metodo, na conta da raca). O Saiyajin e o Saiyajin do Futuro contam como a mesma raca;
 * o resto das regras (mesma forma, diferenca de poder, androide) continua do DMZ.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.server.util.FusionLogic", remap = false)
public abstract class FusionRaceMixin {
    @Redirect(method = "metamoruBlocker", at = @At(value = "INVOKE", target = "Ljava/lang/String;equals(Ljava/lang/Object;)Z"),
            remap = false, require = 0)
    private static boolean dmzkicontrol$saiyanFamily(String a, Object b) {
        if (a == null) return b == null;
        if (a.equals(b)) return true;
        try {
            return b instanceof String s && com.dmzkicontrol.race.FutureSaiyanPassives.sameFusionRace(a, s);
        } catch (Throwable t) {
            return false;
        }
    }
}
