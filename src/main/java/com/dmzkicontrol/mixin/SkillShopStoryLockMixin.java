package com.dmzkicontrol.mixin;

import com.dragonminez.common.network.C2S.UpdateSkillC2S;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Loja de habilidades do DMZ: os niveis que a historia da (story/SagaSkills) nao podem ser comprados antes da missao
 * em que o Goku aprende. Comprar e subir de nivel passam por {@code lambda$handle$0}.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.common.network.C2S.UpdateSkillC2S", remap = false)
public abstract class SkillShopStoryLockMixin {
    @Shadow(remap = false)
    @Final
    private String skillName;

    @Shadow(remap = false)
    @Final
    private UpdateSkillC2S.SkillAction action;

    @Inject(method = "lambda$handle$0", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void dmzkicontrol$storyLock(ServerPlayer sp, StatsData data, CallbackInfo ci) {
        if (action == UpdateSkillC2S.SkillAction.TOGGLE) return;
        if (com.dmzkicontrol.story.SagaSkills.blockPurchase(sp, data, skillName)) ci.cancel();
    }
}
