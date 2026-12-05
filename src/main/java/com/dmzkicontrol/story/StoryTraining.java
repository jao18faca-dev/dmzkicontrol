package com.dmzkicontrol.story;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dragonminez.common.events.DMZEvent;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

/**
 * Curva de treino da historia (4.39): cada prazo e uma janela de treino do anime (o ano com o Senhor Kaio, a nave a
 * caminho de Namekusei, os 3 anos antes dos Androides, os 10 dias antes dos Jogos do Cell, os 7 anos antes do Boo).
 * No anime o Goku sempre chega no proximo inimigo com o salto que aquele treino deu - chega em Namekusei pronto para
 * as Forcas Especiais Ginyu. Aqui, no comeco do prazo, o jogo calcula o nivel que a proxima parte da historia pede
 * (nivel de agora x crescimento da janela, medido na forca dos chefes do proprio jogo) e quanto TP isso custa. Enquanto
 * o prazo corre, quem treina e esta atras do ritmo ganha o TP multiplicado (ate o teto da janela); quem ja esta no
 * ritmo ganha normal. Quem nao treina nao ganha nada de graca.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StoryTraining {
    private static final String TAG = "dmzkicontrol_train";

    private StoryTraining() {}

    private static KiControlConfig.Story cfg() {
        return KiControlConfig.get().story;
    }

    private static double from(Map<String, Double> m, String id, double def) {
        Double v = m == null ? null : m.get(id);
        return v == null || v <= 0 ? def : v;
    }

    private static CompoundTag data(Player p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(TAG);
    }

    private static void save(Player p, CompoundTag tag) {
        CompoundTag keep = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        keep.put(TAG, tag);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
    }

    private static StatsData stats(Player p) {
        return StatsProvider.get(StatsCapability.INSTANCE, p).resolve().orElse(null);
    }

    /** TP para subir os atributos de {@code a} ate {@code b} pontos no total (custo do DMZ ponto a ponto). */
    private static long tpBetween(StatsData d, int a, int b) {
        if (b <= a) return 0;
        int span = b - a;
        int step = Math.max(1, span / 4000);
        long sum = 0;
        for (int s = a; s < b; s += step) {
            int c = d.getSingleStatCost(s);
            if (c <= 0 || c >= 1_000_000_000) return -1; // compra manual desligada: sem curva
            sum += (long) c * Math.min(step, b - s);
        }
        return sum;
    }

    /**
     * TP que o jogador juntou de verdade desde o comeco do prazo: saldo de agora menos o do comeco, mais o gasto em
     * atributos desde entao. Antes somava o que passava pelo evento de TP, e TP que outro mod reduzia ou cancelava
     * depois contava igual (o "treino completo" chegava sem o jogador ter o TP).
     */
    private static long real(ServerPlayer sp, CompoundTag t) {
        StatsData d = stats(sp);
        if (d == null) return t.getLong("earned");
        double tp = d.getResources().getTrainingPointsExact();
        if (!t.contains("tp0")) {
            // prazo comecado antes da 5.14.4: conta so o gasto em atributos daqui para frente
            t.putDouble("tp0", tp);
        }
        int from = t.getInt("from"), now = d.getTpCostTotalStats();
        long spent = Math.max(0, tpBetween(d, from, now));
        return Math.max(0, Math.round(tp - t.getDouble("tp0")) + spent);
    }

    /** Comeco de um prazo: guarda o nivel de agora, o nivel da chegada e o TP que falta. */
    static void begin(ServerPlayer sp, StoryDeadlines.Window w) {
        if (!cfg().trainingCurve || sp == null || w == null) return;
        StatsData d = stats(sp);
        if (d == null) return;
        int l0 = Math.max(1, d.getTpCostTotalStats());
        double growth = from(cfg().trainingGrowth, w.id(), 1.5);
        int target = (int) Math.ceil(l0 * growth);
        long need = tpBetween(d, l0, target);
        if (need <= 0) return;
        CompoundTag t = new CompoundTag();
        t.putString("id", w.id());
        t.putInt("from", l0);
        t.putInt("target", target);
        t.putLong("need", need);
        t.putLong("earned", 0);
        t.putDouble("tp0", d.getResources().getTrainingPointsExact());
        save(sp, t);
        sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.train.start", target, l0).withStyle(ChatFormatting.AQUA));
        KiControlMod.LOGGER.info("[Treino] {}: prazo {} - nivel {} -> {} ({} TP).", sp.getGameProfile().getName(), w.id(), l0, target, need);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onTpGain(DMZEvent.TPGainEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer sp)) return;
        int gain = e.getTpGain();
        if (gain <= 0) return;
        long out = boost(sp, gain);
        if (out != gain) e.setTpGain((int) Math.min(Integer.MAX_VALUE, out));
    }

    /**
     * TP ganho agora com a curva do prazo: multiplicado se o jogador esta atras do ritmo e contado no que ele ja
     * juntou. Vale para o TP do DMZ (evento) e para os treinos do add-on ({@code TrainingKit.reward}).
     */
    public static long boost(ServerPlayer sp, long gain) {
        if (gain <= 0 || !cfg().trainingCurve) return gain;
        StoryDeadlines.Window w = StoryDeadlines.active(sp);
        if (w == null) return gain;
        CompoundTag t = data(sp);
        if (!w.id().equals(t.getString("id"))) {
            // prazo que ja corria antes desta versao
            begin(sp, w);
            t = data(sp);
            if (!w.id().equals(t.getString("id"))) return gain;
        }
        long need = t.getLong("need");
        long earned = real(sp, t);
        double f = Math.max(0.05, StoryDeadlines.progress(sp));
        double want = f * need;
        double m = 1.0;
        if (earned < want) {
            double cap = from(cfg().trainingBoostCap, w.id(), 4.0);
            m = Math.max(1.0, Math.min(cap, want / Math.max(earned + gain, need * 0.01)));
        }
        long out = Math.min(Integer.MAX_VALUE, Math.round(gain * m));
        earned += out;
        t.putLong("earned", earned);
        if (earned < need && t.getBoolean("reached")) t.putBoolean("reached", false);
        if (earned >= need && !t.getBoolean("reached")) {
            t.putBoolean("reached", true);
            sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.train.reached", t.getInt("target")).withStyle(ChatFormatting.GREEN));
        }
        save(sp, t);
        return out;
    }
}
