package com.dmzkicontrol.compat;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/**
 * O espaco e o do Dragon Block Noea (4.45). Com o DMZ Sparking junto, os dois levavam ao espaco: o Sparking pela
 * capsula (veja {@code SparkingPodTakeoverMixin}) e por quem voa acima da altura 700 ({@code SpaceFreeConfig.RISE});
 * o Noea por quem passa da altura 500 na Terra. Aqui o caminho do Sparking sai e fica so o do Noea.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NoeaSpace {
    private NoeaSpace() {}

    public static boolean active() {
        try {
            KiControlConfig.Integrations c = KiControlConfig.get().integrations;
            return (c == null || c.noeaSpace) && ModList.get().isLoaded("noeabosses") && ModList.get().isLoaded("dmzsparking");
        } catch (Throwable t) {
            return false;
        }
    }

    /** Desliga a subida ao espaco do Sparking (quem flutua acima da altura 700). */
    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (!active()) return;
        try {
            Class<?> cfg = Class.forName("com.yami.dmzsparking.space.free.SpaceFreeConfig");
            java.lang.reflect.Field f = cfg.getDeclaredField("RISE");
            f.setAccessible(true);
            Object v = f.get(null);
            if (v instanceof net.minecraftforge.common.ForgeConfigSpec.BooleanValue b && b.get()) {
                b.set(false);
                KiControlMod.LOGGER.info("[Espaco] subida ao espaco do DMZ Sparking desligada: o espaco e o do Dragon Block Noea.");
            }
        } catch (Throwable t) {
            KiControlMod.LOGGER.warn("[Espaco] nao consegui desligar a subida ao espaco do Sparking: {}", t.toString());
        }
    }
}
