package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Uma sessao de treino de um jogador. O motor ({@link Trials}) chama {@link #begin}, depois {@link #tick} a cada tick
 * do servidor, e no fim {@link #cleanup}. Os campos publicos sao o que aparece no HUD e as regras que o motor confere.
 */
public abstract class Run {
    public final Trial trial;
    public final UUID player;
    public ServerLevel level;
    public final int lvl;
    @Nullable
    public final Entity master;
    @Nullable
    public final BlockPos device;

    /** Tempo do mundo do comeco e do fim (0 = sem limite). */
    public long startTick, deadline;
    /** Tamanho do limite (para a barra do HUD). */
    public int limitTicks;
    /** Linha de objetivo no HUD: trial.dmzkicontrol.&lt;id&gt;.goal com (cur, max, extra). */
    public int cur, max, extra;
    /** Medidor extra (energia, forca, consciencia...): 0..1000; -1 = escondido. */
    public int meter = -1;
    /** Variante da linha de objetivo (goal, goal2, goal3...): fases do treino. */
    public int phase;

    // regras conferidas pelo motor
    public boolean noFly = true;
    public boolean noTeleport = true;
    public boolean noDash = false;
    public boolean safeFall = true;
    public boolean safeDeath = true;
    public boolean keepDimension = true;
    /** Tempo acabando = vitoria (aguentar ate o fim). */
    public boolean timeoutWins = false;
    /** O proprio treino cuida de quem cai (nao conta como voo). */
    public boolean airAllowed = false;

    // estado do motor
    Vec3 last;
    int airTicks, flyTicks;
    long ignoreMoveUntil;
    boolean sneaking;
    /** Blocos andados na horizontal no ultimo tick (o getDeltaMovement do jogador no servidor fica quase sempre zero). */
    public double moved;
    /** Entidades que o treino criou (somem no fim). */
    public final List<Entity> props = new ArrayList<>();

    protected Run(Trial trial, ServerPlayer sp, int lvl, @Nullable Entity master, @Nullable BlockPos device) {
        this.trial = trial;
        this.player = sp.getUUID();
        this.level = sp.serverLevel();
        this.lvl = lvl;
        this.master = master;
        this.device = device;
    }

    /** Comeco: posiciona, marca o limite ({@link #limit}), efeitos. */
    public abstract void begin(ServerPlayer sp, long now);

    /** null = continua; "win" = venceu; outro texto = motivo da falha (trial.dmzkicontrol.fail.&lt;motivo&gt;). */
    @Nullable
    public abstract String tick(ServerPlayer sp, long now);

    /** Recompensa em pontos de atributo (o {@code TrainingKit} converte em TP no nivel do jogador). */
    public abstract double points(boolean win);

    /** Sempre chamado no fim (vitoria, falha ou saida). As {@link #props} ja sao removidas pelo motor. */
    public void cleanup(ServerPlayer sp, boolean win) {
    }

    /** Marca para o recorde (ticks; quanto menor melhor). -1 = nao guarda. */
    public int record(long now) {
        return trial.timed ? (int) (now - startTick) : -1;
    }

    // ganchos: true = o treino usou o evento (o motor cancela o resto)
    public boolean onAttack(ServerPlayer sp, Entity target) {
        return false;
    }

    public boolean onInteract(ServerPlayer sp, Entity target) {
        return false;
    }

    /** {@code press}: o clique comecou agora (soltar e terminar de quebrar chegam com false e nao contam golpe). */
    public boolean onLeftClickBlock(ServerPlayer sp, BlockPos pos, boolean press) {
        return false;
    }

    public void onSneakPress(ServerPlayer sp, long now) {
    }

    public void onHurt(ServerPlayer sp, float amount) {
    }

    // ajudas

    protected void limit(long now, int ticks) {
        limitTicks = Math.max(1, ticks);
        deadline = now + limitTicks;
    }

    /** Teletransporte do proprio treino (nao conta como trapaca). */
    public void teleport(ServerPlayer sp, Vec3 to, float yaw, float pitch) {
        ignoreMoveUntil = level.getGameTime() + 3;
        sp.teleportTo(level, to.x, to.y, to.z, yaw, pitch);
        sp.fallDistance = 0;
        last = to;
    }

    protected <T extends Entity> T prop(T e) {
        if (e != null) {
            e.addTag(Trials.PROP_TAG);
            props.add(e);
        }
        return e;
    }

    protected long elapsed(long now) {
        return now - startTick;
    }
}
