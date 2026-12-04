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

    /** {@code alt}: treino do add-on que tambem ensina ("gregory" ou "trial:<id>"), como no planeta do Kaio. */
    private record Grant(String saga, int quest, String skill, int level, String alt) {
        Grant(String saga, int quest, String skill, int level) {
            this(saga, quest, skill, level, null);
        }
    }

    private static final Grant[] TABLE = {
            // Goku copia o Kamehameha do Mestre Kame (o Controle de Ki do DMZ e o que libera as tecnicas)
            new Grant("classic_saga", 6, "kamehameha", 1), new Grant("classic_saga", 6, "kicontrol", 1),
            // Mestre Kame: entrega de leite e casco pesado
            new Grant("classic_saga", 7, "sprint", 1), new Grant("classic_saga", 7, "jump", 1),
            new Grant("classic_saga", 30, "sprint", 2), new Grant("classic_saga", 30, "jump", 2),
            // 22o Torneio: Zanzoken contra o Tenshinhan
            new Grant("classic_saga", 31, "afterimage", 1),
            // Agua Ultra Divina do Karin desperta o poder oculto antes da revanche com o Piccolo Daimaoh
            new Grant("classic_saga", 40, "potentialunlock", 1, "trial:karin_ultra"),
            // Kami no Templo: voar, sentir e controlar o ki, meditar
            new Grant("classic_saga", 46, "fly", 1), new Grant("classic_saga", 46, "kisense", 1),
            new Grant("classic_saga", 46, "meditation", 1),
            // Senhor Kaio: Kaioken depois de acertar o Gregory, Genki Dama depois do treino dela; quem nao fez os
            // treinos recebe quando o Goku chega com as sementes do Karin
            new Grant("saiyan_saga", 10, "kaioken", 1, "gregory"), new Grant("saiyan_saga", 10, "spiritbomb", 1, "trial:genki_dama"),
            new Grant("saiyan_saga", 10, "kisense", 2),
            // Kaioken x3 e x4 contra o Vegeta (niveis 2 e 3 do Kaioken do DMZ)
            new Grant("saiyan_saga", 11, "kaioken", 3),
            // Grande Patriarca desperta o poder oculto
            new Grant("frieza_saga", 18, "potentialunlock", 3),
            // Kaioken x10 e x20 contra o Freeza (niveis 4 e 5)
            new Grant("frieza_saga", 14, "kaioken", 5),
            // Yardrat: volta com o Teletransporte (chega na frente do Rei Cold)
            new Grant("android_saga", 2, "instant_transmission", 1),
            // Aulas de voo da Videl
            new Grant("buu_saga", 36, "fly", 2, "trial:learn_to_fly"),
            // Velho Kaioshin libera todo o potencial (Gohan Supremo). A missao 24 do DMZ (Espada Z) pede o nivel 10
            // para comecar, entao vem no fim da 23
            new Grant("buu_saga", 23, "potentialunlock", 10),
            // Genki Dama gigante contra o Kid Boo
            new Grant("buu_saga", 34, "spiritbomb_super", 1),
            // Danca da Fusao
            new Grant("buu_saga", 39, "fusion", 1),
    };

    private static final String[] ORDER = {"classic_saga", "saiyan_saga", "frieza_saga", "android_saga", "buu_saga"};

    /** Missao feita, ou ja pegou a primeira missao de uma saga depois dela (quem pula o Classico no Sparking). */
    private static boolean done(ServerPlayer sp, PlayerQuestData q, Grant g) {
        if (q.isQuestCompleted(PlayerQuestData.sagaQuestKey(g.saga, g.quest))) return true;
        if (g.alt != null) {
            try {
                if (g.alt.equals("gregory") && com.dmzkicontrol.kaio.GregoryTraining.levelDone(sp) >= 1) return true;
                if (g.alt.startsWith("trial:") && com.dmzkicontrol.trial.Trials.cleared(sp, g.alt.substring(6)) >= 1) return true;
            } catch (Throwable ignored) {
            }
        }
        boolean after = false;
        for (String saga : ORDER) {
            String first = PlayerQuestData.sagaQuestKey(saga, 1);
            if (after && (q.isQuestCompleted(first) || q.isQuestAccepted(first))) return true;
            if (saga.equals(g.saga)) after = true;
        }
        return false;
    }

    /**
     * Loja do mestre: esta habilidade ainda nao foi aprendida e vem por uma missao que ainda nao foi completa? Entao
     * nao vende e diz onde se aprende.
     */
    public static boolean blockPurchase(ServerPlayer sp, StatsData d, String skill) {
        try {
            KiControlConfig.Story c = KiControlConfig.get().story;
            if (!c.sagaSkills || !c.sagaSkillsOnlyStory || skill == null || d == null) return false;
            // o Controle de Ki libera todas as tecnicas do DMZ: nunca fica preso
            if (skill.equals("kicontrol")) return false;
            // sem o modo historia do DMZ a loja fica como era
            if (Boolean.FALSE.equals(com.dragonminez.common.config.ConfigManager.getServerConfig().getGameplay().getStoryModeEnabled())) return false;
            PlayerQuestData q = d.getPlayerQuestData();
            if (q == null) return false;
            // so a primeira compra (aprender) fica com a historia; subir de nivel continua no mestre
            if (d.getSkills().getSkillLevel(skill) > 0) return false;
            for (Grant g : TABLE) {
                if (!g.skill.equals(skill)) continue;
                if (done(sp, q, g)) continue;
                sp.displayClientMessage(Component.translatable("story.dmzkicontrol.skill_locked",
                        Component.translatable("story.dmzkicontrol.skillname." + skill),
                        Component.translatable("story.dmzkicontrol.skillwhere." + g.saga + "." + g.quest)).withStyle(ChatFormatting.GOLD), false);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer sp) || sp.tickCount % 40 != 7) return;
        if (!KiControlConfig.get().story.sagaSkills) return;
        try {
            StatsData d = StatsProvider.get(StatsCapability.INSTANCE, sp).resolve().orElse(null);
            PlayerQuestData q = d == null ? null : d.getPlayerQuestData();
            if (q == null || d.getSkills() == null) return;
            if (d.getStatus() == null || !d.getStatus().isHasCreatedCharacter()) return;
            java.util.List<Component> got = new java.util.ArrayList<>();
            for (Grant g : TABLE) {
                if (!done(sp, q, g)) continue;
                int lvl = g.level;
                // config do dono com menos niveis: para no maximo dela
                int max = d.getSkills().getMaxSkillLevel(g.skill);
                if (max > 0) lvl = Math.min(lvl, max);
                int before = d.getSkills().getSkillLevel(g.skill);
                if (before >= lvl) continue;
                d.grantSkillLevel(g.skill, lvl);
                // o DMZ limita ao maximo da config (habilidade que nao existe nela fica em 0): so avisa o que subiu
                int now = d.getSkills().getSkillLevel(g.skill);
                if (now <= before) continue;
                got.add(Component.translatable("story.dmzkicontrol.skill." + g.skill, now));
            }
            if (got.isEmpty()) return;
            NetworkHandler.sendToTrackingEntityAndSelf(new ProgressionSyncS2C(sp), sp);
            // uma linha so, mesmo quando chegam varias (mundo que ja tinha historia)
            net.minecraft.network.chat.MutableComponent list = Component.empty();
            for (int i = 0; i < got.size(); i++) {
                if (i > 0) list.append(", ");
                list.append(got.get(i));
            }
            sp.displayClientMessage(Component.translatable("story.dmzkicontrol.skill_many", list).withStyle(ChatFormatting.AQUA), false);
        } catch (Throwable ignored) {
        }
    }
}
