package com.dmzkicontrol.mixin.client;

import com.dmzkicontrol.story.AgeScaled;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Corpo de crianca (4.34): enquanto o jogador e crianca na historia, o modelo e a armadura do DMZ desenham o peito
 * reto. So no desenho - o valor salvo no personagem nao muda e volta sozinho quando ele cresce.
 */
@Pseudo
@Mixin(targets = {"com.dragonminez.client.model.DMZPlayerModel", "com.dragonminez.client.render.layer.DMZCustomArmorLayer"}, remap = false)
public abstract class DmzChildBodyMixin {
    @Redirect(method = {"lambda$applyBoobScale$5", "resolveBoobScale"},
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;getBoobScale()F", remap = false),
            remap = false, require = 0)
    private float dmzkicontrol$childChest(com.dragonminez.common.stats.character.Character c) {
        float v = c.getBoobScale();
        try {
            if (((Object) c) instanceof AgeScaled a && a.dmzkicontrol$ageScale() < 0.999f) return 0f;
        } catch (Throwable ignored) {
        }
        return v;
    }
}
