package com.dmzkicontrol.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Corpo de crianca no modelo do jogador do DMZ (veja {@link DmzChildBodyMixin}). O metodo do DMZ que le o peito e
 * um lambda estatico, entao o redirect tambem precisa ser estatico (na 4.34 nao era, e o mixin nao aplicava).
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.model.DMZPlayerModel", remap = false)
public abstract class DmzChildModelMixin {
    @Redirect(method = "lambda$applyBoobScale$5",
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;getBoobScale()F", remap = false),
            remap = false, require = 0)
    private static float dmzkicontrol$childChest(com.dragonminez.common.stats.character.Character c) {
        return com.dmzkicontrol.client.body.ChildBody.chest(c);
    }
}
