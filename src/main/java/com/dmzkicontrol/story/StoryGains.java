package com.dmzkicontrol.story;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dragonminez.common.events.DMZEvent;
import com.dragonminez.common.quest.PlayerQuestData;
import com.dragonminez.common.quest.Quest;
import com.dragonminez.common.quest.QuestRegistry;
import com.dragonminez.common.quest.QuestReward;
import com.dragonminez.common.quest.rewards.AttributesReward;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Ganhos equilibrados com os chefes mais fortes (4.40). Os chefes da historia tem {@code bossHealthMultiplier} de vida e
 * {@code bossDamageMultiplier} de dano por cima da dificuldade do DMZ; para vencer, o jogador precisa de ~k vezes os
 * atributos, com k = raiz(vida x dano) (3 e 2 dao k = 2,45; medido com as formulas do DMZ: o Raditz do Dificil pede 418
 * de atributos, com 3x/2x pede 1039, razao 2,49). Entao TP e recompensas de atributo das missoes rendem k vezes:
 * a historia fica mais dificil de lutar, sem virar parede de grind. Com 1 e 1 nada muda.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StoryGains {
    private static final String TAG = "dmzkicontrol_gains";

    private StoryGains() {}

    private static KiControlConfig.Story cfg() {
        return KiControlConfig.get().story;
    }

    /** Quanto os ganhos rendem a mais (1 = normal). */
    public static double factor() {
        KiControlConfig.Story c = cfg();
        if (c == null || !c.balancedGains) return 1.0;
        return Math.sqrt(Math.max(1.0, c.bossHealthMultiplier) * Math.max(1.0, c.bossDamageMultiplier));
    }

    /** Fator do TP: k elevado a {@code balancedGainsTpPower}. */
    public static double tpFactor() {
        double k = factor();
        return k <= 1.0001 ? 1.0 : Math.pow(k, Math.max(0, cfg().balancedGainsTpPower));
    }

    /** Fator das recompensas de atributo: k elevado a {@code balancedGainsAttributePower}. */
    public static double attributeFactor() {
        double k = factor();
        return k <= 1.0001 ? 1.0 : Math.pow(k, Math.max(0, cfg().balancedGainsAttributePower));
    }

    /** TP do DMZ (golpes, abates, viagem, passivo...). Antes da curva de treino (LOW), que conta o valor ja multiplicado. */
    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onTpGain(DMZEvent.TPGainEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer)) return;
        double k = tpFactor();
        int gain = e.getTpGain();
        if (k <= 1.0001 || gain <= 0) return;
        e.setTpGain((int) Math.min(Integer.MAX_VALUE, Math.round(gain * k)));
    }

    /** TP dos treinos do add-on (drones, Bubbles, Piccolo, leite). */
    public static long scale(long tp) {
        double k = tpFactor();
        return k <= 1.0001 || tp <= 0 ? tp : Math.min(Integer.MAX_VALUE, Math.round(tp * k));
    }

    private static int attributes(Quest q) {
        int sum = 0;
        if (q == null || q.getRewards() == null) return 0;
        for (QuestReward r : q.getRewards()) if (r instanceof AttributesReward a) sum += a.getAmount();
        return sum;
    }

    /** Recompensa de atributos de missao: mais (k - 1) vezes, pelo mesmo caminho do DMZ. */
    @SubscribeEvent
    public static void onRewardClaim(DMZEvent.QuestRewardClaimEvent e) {
        ServerPlayer sp = e.getPlayer();
        double k = attributeFactor();
        if (sp == null || k <= 1.0001 || e.getQuest() == null || e.getQuest().getRewards() == null) return;
        int idx = e.getRewardIndex();
        if (idx < 0 || idx >= e.getQuest().getRewards().size()) return;
        if (!(e.getQuest().getRewards().get(idx) instanceof AttributesReward a)) return;
        int extra = (int) Math.round(a.getAmount() * (k - 1));
        if (extra <= 0) return;
        StatsData d = StatsProvider.get(StatsCapability.INSTANCE, sp).resolve().orElse(null);
        if (d != null) d.grantAttributeReward(extra);
    }

    /**
     * Mundo que ja tinha historia antes desta versao (ex.: Classico pulado no Dificil): uma vez so, os atributos extras
     * das missoes ja feitas. So depois de escolhida a dificuldade (antes disso o Sparking ainda nao pagou as do Classico).
     */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        double k = attributeFactor();
        CompoundTag keep = sp.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (keep.getBoolean(TAG)) return;
        StatsData d = StatsProvider.get(StatsCapability.INSTANCE, sp).resolve().orElse(null);
        if (d == null || d.getStatus() == null) return;
        PlayerQuestData q = d.getPlayerQuestData();
        if (q == null) return;
        // personagem novo, ou recompensas ainda esperando a dificuldade: o extra vem quando o DMZ pagar (onRewardClaim)
        boolean existing = d.getStatus().isHasCreatedCharacter() && q.isDifficultyChosen() && !q.getCompletedQuestIds().isEmpty();
        long sum = 0;
        if (existing && k > 1.0001) {
            for (String key : q.getCompletedQuestIds()) {
                try {
                    sum += attributes(QuestRegistry.getQuest(key));
                } catch (Throwable ignored) {
                }
            }
        }
        int extra = (int) Math.min(Integer.MAX_VALUE, Math.round(sum * (k - 1)));
        keep.putBoolean(TAG, true);
        sp.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
        if (extra > 0) {
            d.grantAttributeReward(extra);
            sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.gains.catchup", extra).withStyle(ChatFormatting.AQUA));
            KiControlMod.LOGGER.info("[Ganhos] {}: +{} atributos das missoes ja feitas (fator {}).", sp.getGameProfile().getName(), extra, String.format(java.util.Locale.ROOT, "%.2f", k));
        }
    }
}
