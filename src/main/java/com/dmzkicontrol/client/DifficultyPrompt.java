package com.dmzkicontrol.client;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dragonminez.common.quest.PlayerQuestData;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/**
 * Com o DMZ Sparking, enquanto a dificuldade da historia nao e escolhida o mundo fica "aguardando a resposta": o
 * personagem fica preso e a camera gira sem parar (visto em 03/12/2026 em dois mundos novos). Assim que a historia
 * comeca (alguma missao de saga aceita ou feita) e a dificuldade ainda falta, a tela de dificuldade do Sparking abre
 * sozinha. Fechou sem escolher: abre de novo depois de um tempo.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DifficultyPrompt {
    private DifficultyPrompt() {}

    private static final int AGAIN_TICKS = 45 * 20;
    private static long nextAt;
    private static Boolean sparking;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            nextAt = 0;
            return;
        }
        if (mc.screen != null || mc.isPaused() || mc.player.tickCount % 20 != 0) return;
        if (sparking == null) sparking = ModList.get() != null && ModList.get().isLoaded("dmzsparking");
        if (!sparking || !KiControlConfig.get().story.promptStoryDifficulty) return;
        if (com.dmzkicontrol.client.encounter.EncClient.active()) return;
        long now = mc.level.getGameTime();
        if (now < nextAt) return;
        if (!waiting(mc)) return;
        nextAt = now + AGAIN_TICKS;
        try {
            Class.forName("com.yami.dmzsparking.client.menu.DifficultyScreen").getMethod("open", Screen.class).invoke(null, (Screen) null);
        } catch (Throwable t) {
            KiControlMod.LOGGER.warn("[Historia] nao consegui abrir a tela de dificuldade do Sparking: {}", t.toString());
            sparking = false;
        }
    }

    /** Personagem criado, historia ligada e ja comecada, dificuldade ainda nao escolhida. */
    private static boolean waiting(Minecraft mc) {
        try {
            StatsData data = StatsProvider.get(StatsCapability.INSTANCE, mc.player).resolve().orElse(null);
            if (data == null || data.getStatus() == null || !data.getStatus().isHasCreatedCharacter()) return false;
            try {
                var gameplay = com.dragonminez.common.config.ConfigManager.getServerConfig().getGameplay();
                if (Boolean.FALSE.equals(gameplay.getStoryModeEnabled())) return false;
            } catch (Throwable ignored) {
            }
            PlayerQuestData q = data.getPlayerQuestData();
            if (q == null || q.isDifficultyChosen()) return false;
            return !q.getCompletedQuestIds().isEmpty() || !q.getAcceptedQuestIds().isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }
}
