package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Um treino ou momento da historia (5.3): quem ensina, quantos niveis tem e como cria a sessao ({@link Run}).
 * O motor comum ({@link Trials}) cuida do resto: botao no dialogo do mestre, HUD, regras, recompensa e comando.
 */
public abstract class Trial {
    public final String id;
    /** Quem ensina: caminho da entidade do DMZ ("master_roshi") ou null (so comando). */
    public final String master;
    public final int maxLevel;
    /** true = guarda o melhor tempo (corridas). */
    public final boolean timed;

    protected Trial(String id, String master, int maxLevel, boolean timed) {
        this.id = id;
        this.master = master;
        this.maxLevel = maxLevel;
        this.timed = timed;
    }

    public String nameKey() {
        return "trial.dmzkicontrol." + id + ".name";
    }

    /** null = pode comecar; senao a chave do motivo (trial.dmzkicontrol.refuse.*). */
    @Nullable
    public String refuse(ServerPlayer sp, @Nullable Entity master, boolean command) {
        return null;
    }

    /** Nivel que o jogador vai treinar agora (o seguinte ao ultimo vencido). */
    public int nextLevel(ServerPlayer sp) {
        return Math.min(maxLevel, Trials.cleared(sp, id) + 1);
    }

    /** Cria a sessao. Nao comeca nada ainda: o motor chama {@link Run#begin}. */
    public abstract Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device);

    /** Treinos antigos (Entrega de leite, Esquiva do Piccolo) comecam pelo codigo deles. */
    public boolean legacy() {
        return false;
    }

    public void startLegacy(ServerPlayer sp, @Nullable Entity master, @Nullable BlockPos device) {
    }
}
