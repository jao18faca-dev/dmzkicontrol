package com.dmzkicontrol.mixin;

import com.dmzkicontrol.registry.DiscKeys;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Discos do add-on sempre no minigame de ritmo. Com {@code requireDiscInInventory} (padrao do DMZ) a lista do
 * {@code RythmGameScreen} so mostra disco no inventario ou musica aprendida, e o {@code MinigameSessionManager.start}
 * recusa ("no_disc") pelo mesmo teste; os nossos discos nao caem de nenhum bicho, entao contam como aprendidos. So a
 * leitura muda: nada e salvo no personagem.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.common.stats.character.Character", remap = false)
public abstract class RhythmDiscMixin {
    @Inject(method = "isSongLearned", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void dmzkicontrol$ourDiscLearned(String key, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && DiscKeys.ours(key)) cir.setReturnValue(true);
    }

    @Inject(method = "getLearnedSongs", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void dmzkicontrol$ourDiscsListed(CallbackInfoReturnable<Set<String>> cir) {
        Set<String> base = cir.getReturnValue();
        if (DiscKeys.ALL.isEmpty() || base != null && base.containsAll(DiscKeys.ALL)) return;
        Set<String> all = new LinkedHashSet<>();
        if (base != null) all.addAll(base);
        all.addAll(DiscKeys.ALL);
        cir.setReturnValue(Collections.unmodifiableSet(all));
    }
}
