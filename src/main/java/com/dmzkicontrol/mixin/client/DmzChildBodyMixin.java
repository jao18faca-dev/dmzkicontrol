package com.dmzkicontrol.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Corpo de crianca (4.34): enquanto o jogador e crianca na historia, o modelo e a armadura do DMZ desenham o peito
 * reto. So no desenho - o valor salvo no personagem nao muda e volta sozinho quando ele cresce.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.layer.DMZCustomArmorLayer", remap = false)
public abstract class DmzChildBodyMixin {
    @Redirect(method = "resolveBoobScale",
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;getBoobScale()F", remap = false),
            remap = false, require = 0)
    private float dmzkicontrol$childChest(com.dragonminez.common.stats.character.Character c) {
        return com.dmzkicontrol.client.body.ChildBody.chest(c);
    }
}
