package com.dmzkicontrol.compat;

import com.dmzkicontrol.KiControlMod;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Travamento no Outro Mundo com o Noea + C2ME (achado em 05/12/2026 no Caminho da Serpente). O
 * {@code OtherworldHeightmapRepair.completed} do Noea e {@code static synchronized} e chama {@code setUnsaved(true)}
 * na thread do C2ME que carrega o chunk; o C2ME, no {@code setUnsaved}, trava o mapa de autosave. Ao mesmo tempo o
 * servidor salva um chunk segurando esse mapa e chama {@code normalSaveResult} do Noea, que espera o mesmo
 * {@code synchronized}: um espera o outro para sempre. O {@code mixin.NoeaHeightmapRepairMixin} tira o
 * {@code setUnsaved} de dentro do lock e ele roda aqui, no comeco do tick do servidor.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NoeaHeightmapDeadlock {
    private static final Queue<LevelChunk> PENDING = new ConcurrentLinkedQueue<>();

    private NoeaHeightmapDeadlock() {}

    public static void later(LevelChunk chunk) {
        if (chunk != null) PENDING.add(chunk);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        LevelChunk c;
        while ((c = PENDING.poll()) != null) {
            try {
                c.setUnsaved(true);
            } catch (Throwable ignored) {
            }
        }
    }
}
