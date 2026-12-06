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
 * tabela. As habilidades de treino (corrida, salto, voo, sentir o ki, meditacao, controle e protecao de ki...) sobem
 * nos treinos e nas lutas grandes ate o nivel maximo no fim do Kid Boo (5.11.0). Confere a cada 2 s, entao quem ja
 * passou dessas missoes recebe ao entrar, e a dupla recebe junto. Nunca baixa um nivel comprado. Desliga com
 * {@code story.sagaSkills}.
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

    private static final java.util.List<Grant> LIST = new java.util.ArrayList<>();

    private static void one(String where, String skill, int level, String alt) {
        String[] p = where.split(":");
        String saga = switch (p[0]) {
            case "c" -> "classic_saga";
            case "s" -> "saiyan_saga";
            case "f" -> "frieza_saga";
            case "a" -> "android_saga";
            default -> "buu_saga";
        };
        LIST.add(new Grant(saga, Integer.parseInt(p[1]), skill, level, alt));
    }

    /** Nivel 1, 2, 3... nas missoes dadas, em ordem ("c:46" = Classico 46, "s" Saiyajin, "f" Freeza, "a" Androides, "b" Boo). */
    private static void ladder(String skill, String... wheres) {
        for (int i = 0; i < wheres.length; i++) one(wheres[i], skill, i + 1, null);
    }

    static {
        // Goku copia o Kamehameha do Mestre Kame (o Controle de Ki do DMZ e o que libera as tecnicas)
        one("c:6", "kamehameha", 1, null);
        one("c:6", "kicontrol", 1, null);
        // 22o Torneio: Zanzoken contra o Tenshinhan
        one("c:31", "afterimage", 1, null);
        // Poder oculto, nos 13 niveis do DMZ: Agua Ultra Divina do Karin (c:40), treino do Kami (c:46), Senhor Kaio
        // (s:10), Grande Patriarca (f:18 = 05b), Super Saiyajin contra o Freeza (f:15), treino de 3 anos (a:4), Sala
        // do Tempo (a:12), Gohan SSJ2 contra os Cell Jr. (a:14), SSJ3 (b:18), nivel 10 no fim da b:23 porque a b:24 do
        // DMZ (Espada Z) pede 10 para comecar; o 11, que o DMZ nao vende (custo -1), e o ritual do Velho Kaioshin
        // (b:40 = 24b, Gohan Supremo); Vegetto (b:41 = 28b) e o fim do Kid Boo (b:34) fecham no 13
        ladder("potentialunlock", "c:40", "c:46", "s:10", "f:18", "f:15", "a:4", "a:12", "a:14", "b:18", "b:23",
                "b:40", "b:41", "b:34");
        one("c:40", "potentialunlock", 1, "trial:karin_ultra");
        // Senhor Kaio: Kaioken depois de acertar o Gregory, Genki Dama depois do treino dela; quem nao fez os treinos
        // recebe quando o Goku chega com as sementes do Karin. Kaioken x3/x4 e o golpe do Kaioken contra o Vegeta;
        // x10/x20 contra o Freeza
        one("s:10", "kaioken", 1, "gregory");
        one("s:10", "spiritbomb", 1, "trial:genki_dama");
        one("s:11", "kaioken", 3, null);
        one("s:11", "kaioken_attack", 1, null);
        one("f:14", "kaioken", 5, null);
        // Yardrat (volta na frente do Rei Cold); leva o Cell ao Kaio; foge do Kid Boo de planeta em planeta
        one("a:2", "instant_transmission", 1, null);
        one("a:15", "instant_transmission", 3, null);
        one("b:18", "instant_transmission", 5, null);
        one("b:30", "instant_transmission", 7, null);
        one("b:34", "instant_transmission", 10, null);
        // Genki Dama gigante contra o Kid Boo; Danca da Fusao
        one("b:34", "spiritbomb_super", 1, null);
        one("b:39", "fusion", 1, null);

        // Treinos: casco do Mestre Kame, Templo de Kami, Senhor Kaio (10x), nave (100x), 3 anos de preparo, Sala do
        // Espirito e do Tempo, 7 anos depois do Cell, outro mundo (Super Saiyajin 3), Kid Boo
        ladder("sprint", "c:7", "c:30", "c:46", "s:10", "f:1", "a:4", "a:12", "b:1", "b:18", "b:34");
        ladder("jump", "c:7", "c:30", "c:46", "s:10", "f:1", "a:4", "a:12", "b:1", "b:18", "b:34");
        ladder("meditation", "c:46", "s:10", "f:1", "f:18", "a:4", "a:12", "a:22", "b:1", "b:18", "b:34");
        // Sentir o ki: Kami, Kaio, caca do Cui, Grande Patriarca, Cell aparece, Sala do Tempo, nave do Babidi, Boo
        // desperta, Mundo Sagrado, Kid Boo
        ladder("kisense", "c:46", "s:10", "f:2", "f:18", "a:10", "a:12", "b:10", "b:14", "b:29", "b:34");
        // Voo: Kami; contra o Vegeta (ou o treino de voo do Gohan); nave; Freeza 100%; preparo; Sala do Tempo; Jogos
        // do Cell; 7 anos depois; outro mundo; ensinando a Videl
        one("c:46", "fly", 1, null);
        one("s:11", "fly", 2, "trial:learn_to_fly");
        one("f:1", "fly", 3, null);
        one("f:15", "fly", 4, null);
        one("a:4", "fly", 5, null);
        one("a:12", "fly", 6, null);
        one("a:20", "fly", 7, null);
        one("b:1", "fly", 8, null);
        one("b:18", "fly", 9, null);
        one("b:36", "fly", 10, null);
        ladder("kimanipulation", "s:10", "f:1", "f:18", "a:4", "a:12", "a:22", "b:1", "b:13", "b:18", "b:34");
        ladder("kiboost", "f:1", "a:4", "b:1", "b:18");
        // Lutas grandes: aguentar o Nappa, o Vegeta, as Forcas Ginyu, o Freeza, os Androides, o Cell, o Dabura, o Boo
        ladder("kiprotection", "s:9", "s:12", "f:10", "f:15", "a:8", "a:15", "b:1", "b:16", "b:18", "b:34");
        ladder("ki_infusion", "s:11", "f:6", "f:14", "a:5", "a:13", "a:20", "b:13", "b:18", "b:28", "b:34");
        ladder("defense_penetration", "s:12", "f:12", "f:15", "a:1", "a:11", "a:15", "b:13", "b:20", "b:27", "b:34");
        // Regeneracao do Freeza, do Cell e do Boo
        ladder("healing_reduction", "f:15", "a:9", "a:11", "a:13", "a:15", "b:14", "b:16", "b:20", "b:26", "b:34");
    }

    private static final Grant[] TABLE = LIST.toArray(new Grant[0]);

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
     * Loja do mestre (5.11.0, pedido do dono): o proximo nivel desta habilidade vem por uma missao que ainda nao foi
     * completa? Entao nao vende e diz em que missao se aprende. Niveis acima do que a historia da continuam a venda.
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
            int next = d.getSkills().getSkillLevel(skill) + 1;
            Grant need = null;
            for (Grant g : TABLE) {
                if (!g.skill.equals(skill) || g.level < next || done(sp, q, g)) continue;
                if (need == null || g.level < need.level) need = g;
            }
            if (need == null) return false;
            String shortSaga = need.saga.endsWith("_saga") ? need.saga.substring(0, need.saga.length() - 5) : need.saga;
            sp.displayClientMessage(Component.translatable("story.dmzkicontrol.skill_locked",
                    Component.translatable("story.dmzkicontrol.skill." + skill, need.level),
                    Component.translatable("dmz.quest." + shortSaga + need.quest + ".name"),
                    Component.translatable("dmz.saga." + need.saga)).withStyle(ChatFormatting.GOLD), false);
            return true;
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
