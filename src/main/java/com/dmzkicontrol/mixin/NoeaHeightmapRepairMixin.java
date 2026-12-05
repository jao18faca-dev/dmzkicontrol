package com.dmzkicontrol.mixin;

import com.dmzkicontrol.compat.NoeaHeightmapDeadlock;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Ver {@link NoeaHeightmapDeadlock}: o {@code setUnsaved} do {@code completed} sai do lock e vai para o tick do servidor. */
@Pseudo
@Mixin(targets = "com.butterjaffa.noeabosses.OtherworldHeightmapRepair", remap = false)
public abstract class NoeaHeightmapRepairMixin {
    @Redirect(method = "completed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;m_8092_(Z)V", remap = false), remap = false, require = 0)
    private static void dmzkicontrol$unsavedLater(LevelChunk chunk, boolean unsaved) {
        NoeaHeightmapDeadlock.later(chunk);
    }
}
