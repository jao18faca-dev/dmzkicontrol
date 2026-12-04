package com.dmzkicontrol.story;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dragonminez.common.network.NetworkHandler;
import com.dragonminez.common.network.S2C.ProgressionSyncS2C;
import com.dragonminez.common.quest.PlayerQuestData;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Habilidades ganhas pela historia, como no Dragon Ball, sem comprar no mestre: ao completar a missao em que o Goku
 * aprende (Mestre Kame, Kami, Senhor Kaio, Grande Patriarca, Yardrat, Danca da Fusao) a habilidade sobe ate o nivel da
 * tabela. Confere a cada 2 s, entao quem ja passou dessas missoes recebe ao entrar, e a dupla recebe junto.
 * Nunca baixa um nivel comprado. Desliga com {@code story.sagaSkills}.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SagaSkills {
    private SagaSkills() {}

    private record Grant(String saga, int quest, String skill, int level) {}

    private static final Grant[] TABLE = {
            // Mestre Kame: entrega de leite e casco pesado
            new Grant("classic_saga", 7, "sprint", 1), new Grant("classic_saga", 7, "jump", 1),
            new Grant("classic_saga", 30, "sprint", 2), new Grant("classic_saga", 30, "jump", 2),
            // 22o Torneio: Zanzoken contra o Tenshinhan
            new Grant("classic_saga", 31, "afterimage", 1),
            // Kami no Templo: voar, sentir e controlar o ki, meditar
            new Grant("classic_saga", 46, "fly", 1), new Grant("classic_saga", 46, "kisense", 1),
            new Grant("classic_saga", 46, "kicontrol", 1), new Grant("classic_saga", 46, "meditation", 1),
            // Senhor Kaio: Kaioken e Genki Dama (o Goku chega com as sementes do Karin)
            new Grant("saiyan_saga", 10, "kaioken", 1), new Grant("saiyan_saga", 10, "spiritbomb", 1),
            new Grant("saiyan_saga", 10, "kisense", 2),
            // Kaioken x3 contra o Vegeta
            new Grant("saiyan_saga", 12, "kaioken", 2),
            // Grande Patriarca desperta o poder oculto
            new Grant("frieza_saga", 18, "potentialunlock", 1),
            // Kaioken x20 contra o Freeza
            new Grant("frieza_saga", 14, "kaioken", 3),
            // Yardrat: volta com o Teletransporte (chega na frente do Rei Cold)
            new Grant("android_saga", 2, "instant_transmission", 1),
            // Aulas de voo da Videl
            new Grant("buu_saga", 36, "fly", 2),
            // Danca da Fusao
            new Grant("buu_saga", 39, "fusion", 1),
    };

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer sp) || sp.tickCount % 40 != 7) return;
        if (!KiControlConfig.get().story.sagaSkills) return;
        try {
            StatsData d = StatsProvider.get(StatsCapability.INSTANCE, sp).resolve().orElse(null);
            PlayerQuestData q = d == null ? null : d.getPlayerQuestData();
            if (q == null || d.getSkills() == null) return;
            boolean changed = false;
            for (Grant g : TABLE) {
                if (!q.isQuestCompleted(PlayerQuestData.sagaQuestKey(g.saga, g.quest))) continue;
                if (d.getSkills().getSkillLevel(g.skill) >= g.level) continue;
                d.grantSkillLevel(g.skill, g.level);
                changed = true;
                sp.displayClientMessage(Component.translatable("story.dmzkicontrol.skill." + g.skill, g.level)
                        .withStyle(ChatFormatting.AQUA), false);
            }
            if (changed) NetworkHandler.sendToTrackingEntityAndSelf(new ProgressionSyncS2C(sp), sp);
        } catch (Throwable ignored) {
        }
    }
}
