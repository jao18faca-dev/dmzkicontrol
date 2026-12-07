package com.dmzkicontrol.encounter;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.control.AuraSealManager;
import com.dmzkicontrol.encounter.EncScript.Beat;
import com.dmzkicontrol.encounter.EncScript.Cue;
import com.dmzkicontrol.encounter.EncScript.Ev;
import com.dmzkicontrol.encounter.EncScript.Kind;
import com.dmzkicontrol.encounter.EncScript.Mode;
import com.dmzkicontrol.encounter.EncScript.Move;
import com.dmzkicontrol.encounter.EncScript.MoveKind;
import com.dmzkicontrol.encounter.EncScript.Phase;
import com.dmzkicontrol.network.EncEventS2C;
import com.dmzkicontrol.network.EncStateS2C;
import com.dmzkicontrol.network.KiControlNetwork;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Character;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Servidor das lutas cinematograficas. Quando a vida de um chefe com roteiro cai abaixo de uma fase, a luta
 * "congela" (chefe sem IA e invulneravel, jogadores invulneraveis e flutuando) e o roteiro roda: cenas, deixas de
 * botao (cada cliente julga o proprio tempo e manda o resultado), cabo de guerra e janela de transformacao.
 * Acertos tiram vida do chefe; erros tiram vida de quem errou (nunca mata). No fim tudo volta ao normal e a luta
 * segue de onde estava.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EncounterDirector {
    private static final String DONE = "dmzk_enc_done";
    private static final String LAST = "dmzk_enc_last";
    private static final String LOCK = "dmzk_enc_lock";
    private static final String PLAYER_LOCK = "dmzk_enc_nograv";
    /** Folga para o pacote do cliente chegar depois do fim da janela. */
    private static final int GRACE = 8;
    /** Diferenca maxima (ticks) entre os acertos para valer o golpe combinado. */
    private static final float SYNC_TICKS = 4.5f;

    public static final byte RES_NONE = 0, RES_MISS = 1, RES_HIT = 2, RES_PERFECT = 3;

    private static final Map<Integer, Run> RUNS = new HashMap<>();
    private static final List<Runnable> PENDING = new ArrayList<>();
    /** Cenas agendadas pelo comando de teste: {nivel, tick, acao}. */
    private static final List<Object[]> DELAYED = new ArrayList<>();
    /** Chefes do comando de teste esperando a cena comecar: ninguem bate neles nesse meio-tempo. */
    private static final java.util.Set<LivingEntity> PROTECT = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** Chefes invocados pelo /dmzluta: somem quando a cena acaba. */
    private static final java.util.Set<LivingEntity> TEST_SPAWNED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** Por que um chefe de teste saiu do mundo antes da cena (para avisar o jogador e o log). */
    private static final Map<LivingEntity, String> LEFT = new java.util.WeakHashMap<>();
    private static int nextId = 1;

    private EncounterDirector() {}

    // ------------------------------------------------------------------ estado de uma luta

    static final class Run {
        final int id;
        final EncScript script;
        int phaseIdx;
        Phase phase;
        /** fase em que a cena comecou (o gatilho de vida) - as encadeadas vem depois dela */
        final int firstPhase;
        /** golpe final vencido: o chefe e derrotado quando a cena acaba */
        boolean killPending;
        /** finalizacao perdida: a cena acaba e pode voltar depois */
        boolean lost;
        final ServerLevel level;
        final LivingEntity boss;
        final List<ServerPlayer> players;
        final FakePlayer testPartner;
        final Vec3 origin;
        final double fx, fz;
        int beatIdx;
        int variant;
        long beatStart;
        // chefe
        Vec3 bossTarget;
        float bossSpeed = 0.3f;
        /** Ultimo tick em que o roteiro mexeu no chefe (parado ha muito tempo: ele circula sozinho). */
        long lastBossMove;
        float shove;
        /** empurrao: alvo, ticks parado la, atraso (o chefe so voa depois do congelamento do impacto) */
        float shoveGoal;
        int shoveHold, shoveDelay;
        /** O chefe fica parado no ponto do contato ate este tick (congelamento do impacto). */
        long holdUntil;
        // deixas
        byte[][] res;
        float[][] off;
        boolean[] resolved;
        /** Cadeias cortadas nesta batida: papel * 10000 + id da cadeia. */
        final java.util.Set<Integer> broken = new java.util.HashSet<>();
        // cabo de guerra / janela
        float progress = 0.5f;
        int[] mash;
        /** Toques que ainda cabem por jogador (18 por segundo no maximo, com folga de 4 para o atraso da rede). */
        float[] mashBudget;
        boolean mashDone;
        String[] formAtStart;
        int[] charge;
        byte[] charged;
        long allDoneAt = -1;
        float[] mult;
        final List<Object[]> scheduled = new ArrayList<>();
        /** Respostas recebidas por jogador (acertos, erros) e deixas que fecharam sem resposta dele. */
        final java.util.Map<String, int[]> answers = new java.util.LinkedHashMap<>();

        Run(int id, EncScript script, int phaseIdx, ServerLevel level, LivingEntity boss, List<ServerPlayer> players,
            FakePlayer testPartner, Vec3 origin, double fx, double fz) {
            this.id = id;
            this.script = script;
            this.phaseIdx = phaseIdx;
            this.firstPhase = phaseIdx;
            this.phase = script.phases.get(phaseIdx);
            this.level = level;
            this.boss = boss;
            this.players = players;
            this.testPartner = testPartner;
            this.origin = origin;
            this.fx = fx;
            this.fz = fz;
            this.mult = new float[players.size()];
            Arrays.fill(mult, 1f);
            this.bossTarget = new Vec3(0, phase.lift, 0);
        }

        int n() {
            return players.size();
        }

        /** Alguem da cena e uma fusao (Danca ou Potara do DMZ/Noea): o parceiro assiste montado nele. */
        boolean fused;

        /** Grupo desta cena para as batidas de {@link Beat#groups}. */
        int group() {
            if (fused) return EncScript.FUSED;
            int n = n();
            return n <= 1 ? EncScript.SOLO : n == 2 ? EncScript.DUO : EncScript.GROUP;
        }

        Beat beat() {
            Beat b = phase.beats.get(beatIdx);
            if (variant == 1 && b.win != null) return b.win;
            if (variant == 2 && b.lose != null) return b.lose;
            return b;
        }

        Vec3 world(double x, double y, double z) {
            // x = direita de quem olha o chefe = (fz, 0, -fx)
            return origin.add(fz * x + fx * z, y, -fx * x + fz * z);
        }

        Vec3 local(Vec3 w) {
            Vec3 d = w.subtract(origin);
            return new Vec3(d.x * fz - d.z * fx, d.y, d.x * fx + d.z * fz);
        }

        int roleOf(ServerPlayer sp) {
            for (int i = 0; i < players.size(); i++) if (players.get(i).getUUID().equals(sp.getUUID())) return i;
            return -1;
        }
    }

    public static boolean isLocked(LivingEntity e) {
        for (Run r : RUNS.values()) {
            if (r.boss == e) return true;
            for (ServerPlayer p : r.players) if (p == e) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ gatilho

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        // a luta cinematografica nunca pode derrubar o jogo: qualquer erro aqui so desliga a cena
        try {
            tryStart(event);
        } catch (Throwable t) {
            if (!triggerFailed) KiControlMod.LOGGER.error("[Lutas] erro ao checar o gatilho da cena; ignorando.", t);
            triggerFailed = true;
        }
    }

    private static boolean triggerFailed;

    private static void tryStart(LivingDamageEvent event) {
        KiControlConfig.Encounters cfg = KiControlConfig.get().encounters;
        if (!cfg.enabled || event.isCanceled()) return;
        LivingEntity boss = event.getEntity();
        if (boss.level().isClientSide || boss instanceof Player) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) return;
        var key = ForgeRegistries.ENTITY_TYPES.getKey(boss.getType());
        if (key == null) return;
        EncScript script = EncScripts.forBoss(key.toString(), boss.level().dimension().location().toString());
        if (script == null || cfg.disabled.contains(script.id)) return;
        // com a historia do DMZ Sparking, a morte do Kuririn ja e contada pela cena dele (abertura da missao 15);
        // a nossa ("A Furia", no Freeza forma final) ficaria dobrada. /dmzluta freeza continua testando.
        if (cfg.yieldToSparkingStory && script.id.equals("frieza_base") && com.dmzkicontrol.compat.AddonCompat.sparkingStory()) return;
        if (isLocked(boss) || isLocked(attacker)) return;
        float max = boss.getMaxHealth();
        if (max <= 0) return;
        CompoundTag pd = boss.getPersistentData();
        int done = pd.getInt(DONE);
        long now = boss.level().getGameTime();
        if (now - pd.getLong(LAST) < (long) (cfg.cooldownSeconds * 20) && pd.contains(LAST)) return;
        float after = boss.getHealth() - event.getAmount();
        if (after <= 0) {
            // golpe que mataria de uma vez (jogador forte demais): segura o chefe logo abaixo da proxima cena que
            // ainda nao tocou, para a luta cinematografica acontecer mesmo assim
            float keep = -1;
            for (int i = 0; i < script.phases.size(); i++) {
                EncScript.Phase ph = script.phases.get(i);
                if ((done & (1 << i)) != 0 || ph.chained) continue;
                keep = Math.max(1f, max * ph.at * 0.9f);
                break;
            }
            if (keep < 0 || keep >= boss.getHealth()) return;
            event.setAmount(boss.getHealth() - keep);
            after = keep;
        }
        float frac = after / max;
        int pick = -1;
        for (int i = 0; i < script.phases.size(); i++) {
            if ((done & (1 << i)) != 0 || script.phases.get(i).chained) continue;
            if (frac < script.phases.get(i).at) { pick = i; break; }
        }
        if (pick < 0) return;
        // fases que ficaram para tras (dano grande de uma vez) nao voltam; as encadeadas vao junto
        for (int i = 0; i <= pick; i++) done |= 1 << i;
        for (int i = pick + 1; i < script.phases.size() && script.phases.get(i).chained; i++) done |= 1 << i;
        pd.putInt(DONE, done);
        final int phase = pick;
        PENDING.add(() -> start(script, phase, boss, attacker));
    }

    private static void start(EncScript script, int phaseIdx, LivingEntity boss, ServerPlayer attacker) {
        start(script, phaseIdx, boss, attacker, false);
    }

    private static void start(EncScript script, int phaseIdx, LivingEntity boss, ServerPlayer attacker, boolean testDuo) {
        PROTECT.remove(boss);
        if (!(boss.level() instanceof ServerLevel level)) return;
        if (boss.isRemoved() || level.getEntity(boss.getId()) != boss) {
            String why = LEFT.getOrDefault(boss, "outro mod tirou ele");
            KiControlMod.LOGGER.warn("[Lutas] {}: o chefe saiu do mundo antes da cena ({}); cena cancelada.", script.id, why);
            attacker.sendSystemMessage(net.minecraft.network.chat.Component.literal("O chefe sumiu do mundo antes da cena (" + why + "). A cena nao comecou."));
            return;
        }
        if (!boss.isAlive() || !attacker.isAlive()) return;
        if (attacker.level() != level || isLocked(boss) || isLocked(attacker)) return;
        KiControlConfig.Encounters cfg = KiControlConfig.get().encounters;
        List<ServerPlayer> ps = new ArrayList<>();
        ps.add(attacker);
        FakePlayer testPartner = null;
        if (testDuo) {
            testPartner = createTestPartner(level, attacker);
            ps.add(testPartner);
        } else {
            List<ServerPlayer> near = new ArrayList<>();
            for (ServerPlayer p : level.players()) {
                if (p == attacker || !p.isAlive() || p.isSpectator() || isLocked(p)) continue;
                if (p.distanceTo(boss) <= cfg.joinRadius) near.add(p);
            }
            near.sort((a, b) -> Double.compare(a.distanceToSqr(boss), b.distanceToSqr(boss)));
            for (ServerPlayer p : near) if (ps.size() < cfg.maxPlayers) ps.add(p);
        }

        // arena: origem no chao embaixo do chefe, eixo do chefe para quem bateu
        Vec3 bp = boss.position();
        BlockPos.MutableBlockPos m = BlockPos.containing(bp).mutable();
        int floor = (int) Math.floor(bp.y);
        for (int i = 0; i < 24; i++) {
            m.setY(floor - i);
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) { floor = floor - i + 1; break; }
        }
        Vec3 origin = new Vec3(bp.x, Math.min(bp.y, floor), bp.z);
        Vec3 to = attacker.position().subtract(bp);
        double len = Math.sqrt(to.x * to.x + to.z * to.z);
        double fx, fz;
        if (len < 0.5) {
            float yaw = boss.getYRot() * Mth.DEG_TO_RAD;
            fx = -Mth.sin(yaw);
            fz = Mth.cos(yaw);
        } else {
            fx = to.x / len;
            fz = to.z / len;
        }
        Run run = new Run(nextId++, script, phaseIdx, level, boss, ps, testPartner, origin, fx, fz);
        for (ServerPlayer p : ps) if (isFusion(p)) run.fused = true;

        // trava o chefe (e guarda como estava, para o caso do servidor cair no meio)
        CompoundTag lock = new CompoundTag();
        lock.putBoolean("ai", boss instanceof Mob mob && mob.isNoAi());
        lock.putBoolean("inv", boss.isInvulnerable());
        lock.putBoolean("ng", boss.isNoGravity());
        boss.getPersistentData().put(LOCK, lock);
        if (boss instanceof Mob mob) {
            // o DMZ Sparking apaga bicho nao persistente na Arena do Cell e no Torneio (ArenaPeace)
            mob.setPersistenceRequired();
            mob.setNoAi(true);
            mob.setTarget(null);
        }
        boss.setInvulnerable(true);
        boss.setNoGravity(true);
        boss.setDeltaMovement(Vec3.ZERO);
        if (testPartner != null) level.addNewPlayer(testPartner);
        for (ServerPlayer p : ps) {
            p.getPersistentData().putBoolean(PLAYER_LOCK, p.isNoGravity());
            p.setNoGravity(true);
            EncLock.begin(p);
            p.fallDistance = 0;
        }
        RUNS.put(run.id, run);
        // chao reto para a cena (volta ao normal quando o chefe cai)
        try {
            EncFloor.prepare(run);
        } catch (Throwable t) {
            KiControlMod.LOGGER.warn("[Lutas] nao deu para aplainar a arena ({}).", t.toString());
        }
        KiControlMod.LOGGER.info("[Lutas] {} fase {} com {} jogador(es). Chefe id {} em {} (vivo={}, rastreado={}).", script.id, phaseIdx + 1, ps.size(),
                boss.getId(), boss.blockPosition(), boss.isAlive(), boss.level().getEntity(boss.getId()) == boss);
        // levanta o chefe de um nocaute que tenha sobrado de outra cena
        bossAnim(run, "reset");
        int first = Math.max(0, Math.min(DEBUG_BEAT, run.phase.beats.size() - 1));
        DEBUG_BEAT = 0;
        beginBeat(run, first, 0);
    }

    // ------------------------------------------------------------------ comando de teste

    /** /dmzluta: usa o chefe mais perto (32 blocos) ou invoca um na frente do jogador, e comeca a fase. */
    public static String debugStart(ServerPlayer sp, EncScript script, int phase) {
        return debugStart(sp, script, phase, false);
    }

    /** Teste (/dmzcena): a proxima cena comeca nesta batida da fase. */
    private static int DEBUG_BEAT;

    public static String debugStart(ServerPlayer sp, EncScript script, int phase, int beat) {
        String err = debugStart(sp, script, phase, false);
        if (err == null) DEBUG_BEAT = beat;
        return err;
    }

    public static String debugDuoStart(ServerPlayer sp, EncScript script, int phase, int beat) {
        String err = debugStart(sp, script, phase, false, true);
        if (err == null) DEBUG_BEAT = beat;
        return err;
    }

    private static String debugStart(ServerPlayer sp, EncScript script, int phase, boolean travelled) {
        return debugStart(sp, script, phase, travelled, false);
    }

    private static String debugStart(ServerPlayer sp, EncScript script, int phase, boolean travelled, boolean testDuo) {
        if (isLocked(sp)) return "Voce ja esta numa cena (use /dmzluta parar).";
        var type = ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation(script.bossType));
        if (type == null) return "Chefe nao encontrado no DragonMineZ: " + script.bossType;
        // a luta no lugar certo: Arena do Cell, nave do Freeza, cratera do pouso, nave do Babidi...
        String stage = com.dmzkicontrol.story.StoryStages.stageKeyFor(script.bossType);
        if (!travelled && stage != null && KiControlConfig.get().story.battleStages
                && !com.dmzkicontrol.story.StoryStages.atStageFor(sp, script.bossType)
                && com.dmzkicontrol.story.StoryStages.sendTo(sp, stage, false)) {
            ServerLevel there = sp.serverLevel();
            DELAYED.add(new Object[]{there, there.getGameTime() + 40, (Runnable) () -> {
                if (!sp.isAlive() || sp.hasDisconnected()) return;
                String err = debugStart(sp, script, phase, true, testDuo);
                if (err != null) sp.sendSystemMessage(net.minecraft.network.chat.Component.literal(err));
            }});
            return null;
        }
        ServerLevel level = sp.serverLevel();
        LivingEntity boss = null;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(32), x -> x.getType() == type && x.isAlive())) {
            if (boss == null || sp.distanceToSqr(e) < sp.distanceToSqr(boss)) boss = e;
        }
        if (boss != null && isLocked(boss)) return "Esse chefe ja esta numa cena.";
        if (boss == null) {
            boss = spawnTestBoss(level, type, sp);
            if (boss == null) return "O chefe nao conseguiu entrar no mundo aqui (outro mod ou estrutura do DMZ barrou). Tente num lugar aberto, longe de estruturas. Detalhes no latest.log ([Lutas]).";
            TEST_SPAWNED.add(boss);
        }
        // no teste, o chat diz onde o chefe esta (sem contorno brilhando: atrapalhava a cena)
        sp.sendSystemMessage(net.minecraft.network.chat.Component.literal(String.format("%s em %.0f, %.0f, %.0f (%.0f blocos)",
                boss.getDisplayName().getString(), boss.getX(), boss.getY(), boss.getZ(), boss.distanceTo(sp))));
        final LivingEntity b = boss;
        b.getPersistentData().remove(LAST);
        PROTECT.add(b);
        // espera meio segundo: o chefe recem-criado chega aos clientes antes da cena
        DELAYED.add(new Object[]{level, level.getGameTime() + 10, (Runnable) () -> start(script, phase, b, sp, testDuo)});
        return null;
    }

    private static FakePlayer createTestPartner(ServerLevel level, ServerPlayer attacker) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "DMZ_QTE_Bot");
        FakePlayer bot = FakePlayerFactory.get(level, profile);
        Vec3 look = attacker.getLookAngle();
        Vec3 side = new Vec3(look.z, 0, -look.x);
        if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
        else side = side.normalize();
        bot.setPos(attacker.getX() + side.x * 1.5, attacker.getY(), attacker.getZ() + side.z * 1.5);
        bot.setYRot(attacker.getYRot());
        bot.setXRot(attacker.getXRot());
        bot.setCustomName(net.minecraft.network.chat.Component.literal("Parceiro de teste"));
        bot.setCustomNameVisible(true);
        return bot;
    }

    /**
     * Invoca o chefe de teste e confere se ele entrou mesmo no mundo (outros mods podem barrar a entrada,
     * por exemplo em cima de estruturas). Tenta alguns lugares ao redor antes de desistir.
     */
    private static LivingEntity spawnTestBoss(ServerLevel level, net.minecraft.world.entity.EntityType<?> type, ServerPlayer sp) {
        Vec3 look = sp.getLookAngle();
        Vec3 h = new Vec3(look.x, 0, look.z);
        if (h.lengthSqr() < 1e-4) h = new Vec3(0, 0, 1);
        h = h.normalize();
        Vec3 side = new Vec3(-h.z, 0, h.x);
        Vec3[] tries = {h.scale(6), h.scale(14), side.scale(12), side.scale(-12), h.scale(-10), h.scale(28)};
        for (Vec3 off : tries) {
            Vec3 at = sp.position().add(off);
            // em cima do chao de verdade (nunca dentro de morro ou embaixo da terra)
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
            BlockPos pos = BlockPos.containing(at.x, Math.max(top, (int) Math.floor(sp.getY())), at.z);
            net.minecraft.world.entity.Entity spawned;
            FORCING = type;
            try {
                spawned = type.spawn(level, pos, net.minecraft.world.entity.MobSpawnType.COMMAND);
            } finally {
                FORCING = null;
            }
            if (spawned instanceof LivingEntity le && !le.isRemoved() && level.getEntity(le.getId()) == le) {
                if (le instanceof Mob mob) mob.setPersistenceRequired();
                LEFT.remove(le);
                return le;
            }
            KiControlMod.LOGGER.warn("[Lutas] /dmzluta: o chefe {} nao entrou no mundo em {} ({}); tentando outro lugar.", type, pos,
                    spawned == null ? "nada criado" : spawned.isRemoved() ? "removido: " + spawned.getRemovalReason() : "entrada barrada por outro mod");
            if (spawned != null && !spawned.isRemoved()) spawned.discard();
        }
        return null;
    }

    /** Tipo do chefe de teste sendo invocado agora (a entrada dele no mundo nao pode ser barrada). */
    private static net.minecraft.world.entity.EntityType<?> FORCING;

    /**
     * O chefe do /dmzluta e so um teste pedido pelo jogador: se outro mod barrar a entrada dele (protecao de area
     * de estrutura, chefe "unico" da historia...), a gente deixa entrar assim mesmo.
     */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST, receiveCanceled = true)
    public static void onTestJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (FORCING == null || !event.isCanceled() || event.getEntity().getType() != FORCING) return;
        event.setCanceled(false);
        KiControlMod.LOGGER.info("[Lutas] /dmzluta: outro mod barrou a entrada do chefe de teste; liberada.");
    }

    /** Mesma coisa no "finalizeSpawn": o DMZ cancela monstro perto de mestre (Arena do Cell tem gente em volta). */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onTestFinalize(net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn event) {
        if (FORCING == null || event.getEntity().getType() != FORCING || !event.isSpawnCancelled()) return;
        event.setSpawnCancelled(false);
        KiControlMod.LOGGER.info("[Lutas] /dmzluta: outro mod cancelou o chefe de teste no finalizeSpawn; liberado.");
    }

    /** Registra quem tirou um chefe de teste ou de cena do mundo (motivo e pilha), para achar o mod responsavel. */
    @SubscribeEvent
    public static void onLeave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof LivingEntity le)) return;
        boolean watched = TEST_SPAWNED.contains(le) || PROTECT.contains(le);
        if (!watched) for (Run r : RUNS.values()) if (r.boss == le) watched = true;
        if (!watched || le.isDeadOrDying()) return;
        String why = String.valueOf(le.getRemovalReason());
        LEFT.put(le, why);
        if (le.getRemovalReason() != net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK
                && le.getRemovalReason() != net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_WITH_PLAYER) {
            KiControlMod.LOGGER.warn("[Lutas] o chefe {} (id {}) saiu do mundo ({}) - quem tirou:", le.getType(), le.getId(), why, new Throwable("pilha"));
        }
    }

    /** /dmzluta parar */
    public static int stopAll() {
        int n = RUNS.size();
        for (Run r : new ArrayList<>(RUNS.values())) finish(r, true);
        DELAYED.clear();
        return n;
    }

    // ------------------------------------------------------------------ andamento

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!DELAYED.isEmpty()) {
            Iterator<Object[]> dit = DELAYED.iterator();
            List<Runnable> now = new ArrayList<>();
            while (dit.hasNext()) {
                Object[] d = dit.next();
                if (((ServerLevel) d[0]).getGameTime() >= (long) d[1]) {
                    now.add((Runnable) d[2]);
                    dit.remove();
                }
            }
            PENDING.addAll(now);
        }
        if (!PENDING.isEmpty()) {
            List<Runnable> copy = new ArrayList<>(PENDING);
            PENDING.clear();
            for (Runnable r : copy) {
                try {
                    r.run();
                } catch (Throwable t) {
                    KiControlMod.LOGGER.error("[Lutas] falha ao comecar a cena", t);
                }
            }
        }
        EncWreck.tickRestore();
        EncFloor.tick();
        if (RUNS.isEmpty()) return;
        for (Run run : new ArrayList<>(RUNS.values())) {
            try {
                tick(run);
            } catch (Throwable t) {
                KiControlMod.LOGGER.error("[Lutas] erro na cena {}; encerrando.", run.script.id, t);
                finish(run, true);
            }
        }
    }

    private static void tick(Run run) {
        if (!run.boss.isAlive() || run.boss.isRemoved() || run.boss.level() != run.level) {
            finish(run, true);
            return;
        }
        if (dropGone(run)) return;
        long now = run.level.getGameTime();
        int t = (int) (now - run.beatStart);
        Beat beat = run.beat();
        tickTestPartner(run, beat, t);

        // eventos do roteiro neste tick (a parte que e do servidor: chefe, dano)
        for (Ev ev : beat.evs) {
            int at = ev.who == EncScript.BOSS && (ev.move != null || ev.shove > 0) ? Math.max(0, ev.t - 3) : ev.t;
            if (at == t) apply(run, ev, -1);
        }
        if (beat.kind == Kind.PROMPT) {
            for (Cue c : beat.cues) {
                for (Ev ev : c.tell) {
                    if (c.t + ev.t != t) continue;
                    for (int role : involved(run, c)) apply(run, ev, role);
                }
            }
        }
        Iterator<Object[]> it = run.scheduled.iterator();
        List<Object[]> due = new ArrayList<>();
        while (it.hasNext()) {
            Object[] s = it.next();
            if ((long) s[0] <= now) {
                due.add(s);
                it.remove();
            }
        }
        for (Object[] s : due) apply(run, (Ev) s[1], (int) s[2]);

        moveBoss(run);
        EncWreck.tick(run);
        for (ServerPlayer p : run.players) {
            p.fallDistance = 0;
            p.setNoGravity(true);
        }

        boolean over = t >= beat.len;
        switch (beat.kind) {
            case PROMPT -> {
                boolean all = true;
                for (Cue c : beat.cues) {
                    if (run.resolved[c.index]) continue;
                    // deixa de um papel que nao esta na cena (combo em equipe com menos jogadores): nao existe
                    if (!c.active(run.n())) { run.resolved[c.index] = true; continue; }
                    if (ready(run, c, t)) resolve(run, beat, c, now);
                    else all = false;
                }
                over = over && all;
            }
            case MASH -> {
                if (!run.mashDone) {
                    tickMash(run, beat, t, now);
                    over = false;
                }
            }
            case CHARGE -> {
                tickCharge(run, now);
                boolean allDone = true;
                for (byte b : run.charged) if (b == 0) allDone = false;
                if (allDone && run.allDoneAt < 0) run.allDoneAt = now;
                // quem se transformou ganha a cena de transformacao (cerca de 2,7 s): a janela espera ela acabar
                boolean transformed = false;
                for (byte b : run.charged) if (b == 1) transformed = true;
                if (run.allDoneAt >= 0 && now - run.allDoneAt > (transformed ? 56 : 30)) over = true;
            }
            case CINE -> {
                if (over && beat.killAtEnd) run.killPending = true;
            }
            default -> {}
        }
        if (over) advance(run);
    }

    /**
     * Tira da cena quem morreu, saiu ou mudou de dimensao. Os papeis seguintes descem uma posicao, entao as
     * tabelas por papel (forca, resultados) sao refeitas e a batida atual recomeca com o grupo novo.
     * @return true se a cena acabou (ninguem sobrou)
     */
    private static boolean dropGone(Run run) {
        List<Integer> gone = new ArrayList<>();
        for (int i = 0; i < run.players.size(); i++) {
            ServerPlayer p = run.players.get(i);
            if (!p.isAlive() || p.hasDisconnected() || p.level() != run.level) gone.add(i);
        }
        if (gone.isEmpty()) return false;
        float[] mult = new float[run.players.size() - gone.size()];
        List<ServerPlayer> keep = new ArrayList<>();
        for (int i = 0, j = 0; i < run.players.size(); i++) {
            ServerPlayer p = run.players.get(i);
            if (gone.contains(i)) {
                // quem so trocou de dimensao continua vivo: devolve a gravidade (os desconectados voltam no login)
                if (!p.hasDisconnected()) restorePlayer(p);
                // avisa o cliente dele que a cena acabou
                if (!p.hasDisconnected()) KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), stateMsg(run, true));
                continue;
            }
            keep.add(p);
            mult[j++] = run.mult[i];
        }
        run.players.clear();
        run.players.addAll(keep);
        if (run.players.isEmpty()) {
            finish(run, true);
            return true;
        }
        run.mult = mult;
        run.scheduled.clear();
        KiControlMod.LOGGER.info("[Lutas] {}: {} jogador(es) sairam da cena; segue com {}.", run.script.id, gone.size(), run.players.size());
        beginBeat(run, run.beatIdx, run.variant);
        return true;
    }

    private static void advance(Run run) {
        if (run.variant == 0 && run.beat().kind == Kind.MASH && run.mashDone) {
            // a variante (vitoria/derrota) ja foi aberta em resolveMash
            return;
        }
        // derrota num cabo de guerra que precisava ser vencido: a cena acaba aqui
        if (run.variant == 2 && run.phase.beats.get(run.beatIdx).endOnLose) {
            run.lost = true;
            finish(run, false);
            return;
        }
        int next = run.beatIdx + 1;
        if (next >= run.phase.beats.size()) {
            endPhase(run);
            return;
        }
        beginBeat(run, next, 0);
    }

    /** Fim de uma fase: segue direto para a proxima se ela for encadeada (mesma cena), senao encerra. */
    private static void endPhase(Run run) {
        int next = run.phaseIdx + 1;
        if (!run.lost && next < run.script.phases.size() && run.script.phases.get(next).chained) {
            run.phaseIdx = next;
            run.phase = run.script.phases.get(next);
            run.bossTarget = new Vec3(0, run.phase.lift, 0);
            KiControlMod.LOGGER.info("[Lutas] {} segue para a fase {} (encadeada).", run.script.id, next + 1);
            bossAnim(run, "reset");
            beginBeat(run, 0, 0);
            return;
        }
        finish(run, false);
    }

    private static boolean plays(Run run, Beat b) {
        return b.groups == 0 || (b.groups & run.group()) != 0;
    }

    private static boolean isFusion(ServerPlayer p) {
        try {
            var st = com.dragonminez.common.stats.StatsProvider.get(com.dragonminez.common.stats.StatsCapability.INSTANCE, p)
                    .resolve().map(com.dragonminez.common.stats.StatsData::getStatus).orElse(null);
            return st != null && st.isFused() && st.isFusionLeader();
        } catch (Throwable t) {
            return false;
        }
    }

    private static void beginBeat(Run run, int idx, int variant) {
        if (variant == 0) {
            // batidas so da dupla, do grupo ou da fusao: quem nao e daquele grupo pula
            while (idx < run.phase.beats.size() && !plays(run, run.phase.beats.get(idx))) idx++;
            if (idx >= run.phase.beats.size()) {
                endPhase(run);
                return;
            }
        }
        run.beatIdx = idx;
        run.variant = variant;
        // comeca no proximo tick: o pacote chega antes e o t = 0 roda nos dois lados
        run.beatStart = run.level.getGameTime() + 1;
        run.lastBossMove = run.beatStart;
        Beat b = run.beat();
        int n = run.n();
        run.res = new byte[b.cues.size()][n];
        run.off = new float[b.cues.size()][n];
        run.resolved = new boolean[b.cues.size()];
        run.broken.clear();
        run.mash = new int[n];
        run.mashBudget = null;
        run.progress = b.kind == Kind.MASH ? b.startProgress : 0.5f;
        run.mashDone = false;
        run.charge = new int[n];
        run.charged = new byte[n];
        run.allDoneAt = -1;
        if (b.kind == Kind.CHARGE) {
            run.formAtStart = new String[n];
            for (int i = 0; i < n; i++) run.formAtStart[i] = formKey(run.players.get(i));
        }
        sendState(run, false);
    }

    private static void finish(Run run, boolean aborted) {
        try {
            finishRun(run, aborted);
        } finally {
            if (run.testPartner != null)
                run.level.removePlayerImmediately(run.testPartner, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }

    private static void finishRun(Run run, boolean aborted) {
        RUNS.remove(run.id);
        EncWreck.finish(run);
        EncFloor.touched(run);
        LivingEntity boss = run.boss;
        CompoundTag lock = boss.getPersistentData().getCompound(LOCK);
        restoreBoss(boss, lock);
        bossAnim(run, "charge_off");
        if (!run.killPending || aborted) bossAnim(run, "reset");
        boss.getPersistentData().putLong(LAST, run.level.getGameTime());
        for (ServerPlayer p : run.players) restorePlayer(p);
        sendState(run, true);
        if (!aborted && run.killPending) killBoss(run);
        if (aborted || run.lost) {
            // a finalizacao nao terminou: as fases desta cena podem tocar de novo depois do intervalo
            CompoundTag pd = boss.getPersistentData();
            int done = pd.getInt(DONE);
            for (int i = run.firstPhase; i < run.script.phases.size(); i++) {
                if (i > run.firstPhase && !run.script.phases.get(i).chained) break;
                done &= ~(1 << i);
            }
            pd.putInt(DONE, done);
        }
        if (TEST_SPAWNED.remove(boss) && boss.isAlive()) {
            // chefe do /dmzluta: some num zanzoken quando a cena acaba (nao fica solto pelo mundo)
            run.level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, boss.getX(), boss.getY() + 1, boss.getZ(), 30, 0.4, 0.8, 0.4, 0.02);
            run.level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, net.minecraft.sounds.SoundSource.HOSTILE, 0.6f, 1.4f);
            boss.discard();
        } else if (boss instanceof Mob mob && !run.players.isEmpty()) mob.setTarget(run.players.get(0));
        KiControlMod.LOGGER.info("[Lutas] {} fase {} {}.", run.script.id, run.phaseIdx + 1, aborted ? "interrompida" : "concluida");
        if (run.players.size() > 1 || !run.answers.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (var en : run.answers.entrySet()) sb.append(en.getKey()).append(": ").append(en.getValue()[0]).append(" acertos, ")
                    .append(en.getValue()[1]).append(" erros, ").append(en.getValue()[2]).append(" sem resposta; ");
            KiControlMod.LOGGER.info("[Lutas] teclas por jogador - {}", sb);
        }
        if (!aborted) summary(run);
    }

    /**
     * Resumo da fase no chat, depois que a cena acabou (nada de texto no meio dela): acertos, perfeitos, erros e
     * deixas sem resposta de cada jogador, e se o cabo de guerra foi vencido.
     */
    private static void summary(Run run) {
        if (run.answers.isEmpty()) return;
        try {
            var title = net.minecraft.network.chat.Component.translatable(run.script.phases.get(run.phaseIdx).title);
            var head = net.minecraft.network.chat.Component.translatable("enc.dmzkicontrol.summary.head", title,
                    net.minecraft.network.chat.Component.translatable(run.lost ? "enc.dmzkicontrol.summary.lost" : "enc.dmzkicontrol.summary.won"))
                    .withStyle(net.minecraft.ChatFormatting.GOLD);
            java.util.List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
            for (var en : run.answers.entrySet()) {
                int[] a = en.getValue();
                int total = a[0] + a[1] + a[2];
                int pct = total == 0 ? 0 : Math.round(100f * a[0] / total);
                lines.add(net.minecraft.network.chat.Component.translatable("enc.dmzkicontrol.summary.line", en.getKey(), a[0], a[3], a[1] + a[2], pct)
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            for (ServerPlayer p : run.players) {
                if (p == run.testPartner || p.hasDisconnected()) continue;
                p.sendSystemMessage(head);
                for (var l : lines) p.sendSystemMessage(l);
            }
        } catch (Throwable t) {
            KiControlMod.LOGGER.debug("[Lutas] resumo: {}", t.toString());
        }
    }

    /**
     * A Troca de Corpos do Ginyu termina num sapo de Namekusei: quando o Ginyu no corpo do Goku cai, o sapo-Ginyu do
     * DragonMineZ aparece no lugar (o da cena e o resto da luta).
     */
    @SubscribeEvent
    public static void onGinyuDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        LivingEntity boss = event.getEntity();
        if (!(boss.level() instanceof ServerLevel level)) return;
        var key = ForgeRegistries.ENTITY_TYPES.getKey(boss.getType());
        if (key == null || !key.toString().equals("dragonminez:saga_ginyu_goku")) return;
        try {
            var type = ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("dragonminez", "namek_frog_ginyu"));
            if (type == null) return;
            net.minecraft.world.entity.Entity frog = type.create(level);
            if (frog == null) return;
            frog.moveTo(boss.getX(), boss.getY(), boss.getZ(), boss.getYRot(), 0f);
            level.addFreshEntity(frog);
        } catch (Throwable t) {
            KiControlMod.LOGGER.debug("[Lutas] sapo do Ginyu: {}", t.toString());
        }
    }

    /** Golpe final vencido: o chefe cai de verdade, com o abate creditado ao grupo (as missoes do DMZ contam). */
    private static void killBoss(Run run) {
        LivingEntity boss = run.boss;
        if (!boss.isAlive()) return;
        ServerPlayer killer = null;
        for (ServerPlayer p : run.players) if (p.isAlive()) { killer = p; break; }
        var src = killer != null ? run.level.damageSources().playerAttack(killer) : run.level.damageSources().magic();
        try {
            boss.setInvulnerable(false);
            boss.setHealth(Math.min(boss.getHealth(), 1f));
            boss.hurt(src, Float.MAX_VALUE / 8f);
            if (boss.isAlive()) {
                boss.setHealth(0f);
                boss.die(src);
            }
            KiControlMod.LOGGER.info("[Lutas] {} derrotado no golpe final (por {}).", run.script.id, killer == null ? "ninguem" : killer.getGameProfile().getName());
        } catch (Throwable t) {
            KiControlMod.LOGGER.warn("[Lutas] nao consegui derrotar o chefe no golpe final: {}", t.toString());
        }
    }

    private static void restoreBoss(LivingEntity boss, CompoundTag lock) {
        if (boss instanceof Mob mob) mob.setNoAi(lock.getBoolean("ai"));
        boss.setInvulnerable(lock.getBoolean("inv"));
        boss.setNoGravity(lock.getBoolean("ng"));
        boss.getPersistentData().remove(LOCK);
    }

    private static void restorePlayer(ServerPlayer p) {
        CompoundTag pd = p.getPersistentData();
        p.setNoGravity(pd.getBoolean(PLAYER_LOCK));
        pd.remove(PLAYER_LOCK);
        EncLock.end(p);
        p.fallDistance = 0;
    }

    // ------------------------------------------------------------------ eventos (lado do servidor)

    private static List<Integer> involved(Run run, Cue c) {
        List<Integer> out = new ArrayList<>();
        int n = run.n();
        int r = c.role(n);
        if (r == Cue.NONE) return out;
        if (r >= 0) out.add(r);
        else for (int i = 0; i < n; i++) out.add(i);
        return out;
    }

    /** Alvos de um evento: -1 = chefe, 0..3 = papeis. */
    static List<Integer> targets(int who, int self, int n) {
        List<Integer> out = new ArrayList<>();
        switch (who) {
            case EncScript.BOSS -> out.add(-1);
            case EncScript.ALL -> { for (int i = 0; i < n; i++) out.add(i); }
            case EncScript.OTHERS -> { for (int i = 2; i < n; i++) out.add(i); }
            case EncScript.SELF -> { if (self >= 0 && self < n) out.add(self); }
            default -> { if (who >= 0 && who < n) out.add(who); }
        }
        return out;
    }

    private static void apply(Run run, Ev ev, int self) {
        int n = run.n();
        if (n < ev.minN || n > ev.maxN) return;
        List<Integer> tg = targets(ev.who, self, n);
        for (int role : tg) {
            if (role < 0) {
                // golpe com congelamento: o chefe fica no lugar do contato ate o quadro soltar, depois voa
                if (ev.impact > 0) run.holdUntil = Math.max(run.holdUntil, run.level.getGameTime() + EncScript.stopTicks(ev.impact));
                if (ev.impact >= 3) EncWreck.crater(run, run.boss);
                if (ev.move != null) bossMove(run, ev.move, self);
                if (ev.dmg > 0) damageBoss(run, ev.dmg);
                if (ev.bossAnim != null) bossAnim(run, ev.bossAnim);
                if (ev.shove > 0) {
                    run.shoveGoal = Math.max(run.shoveGoal, ev.shove);
                    run.shoveDelay = 1;
                    run.shoveHold = ev.shove >= 2f ? 12 : 1;
                }
            } else if (ev.hurt > 0) {
                if (ev.impact >= 3) EncWreck.crater(run, run.players.get(role));
                hurt(run, role, ev.hurt);
            }
        }
    }

    private static void bossMove(Run run, Move m, int self) {
        Vec3 cur = run.bossTarget;
        Vec3 target = switch (m.kind()) {
            case ABS -> new Vec3(m.x(), m.y(), m.z());
            case OFFSET -> cur.add(m.x(), m.y(), m.z());
            case TO_ROLE -> {
                int ref = m.ref() == EncScript.SELF ? self : m.ref();
                if (ref < 0 || ref >= run.n()) yield cur;
                yield run.local(run.players.get(ref).position()).add(m.x(), m.y(), m.z());
            }
            case SENSE -> {
                if (self < 0 || self >= run.n()) yield cur;
                double[] o = EncScript.senseOffset(EncScript.senseKey(run.id, run.phaseIdx, run.beatIdx, m.ref()));
                yield run.local(run.players.get(self).position()).add(o[0], o[1], o[2]);
            }
            default -> cur;
        };
        run.bossTarget = target;
        run.bossSpeed = m.speed();
        run.lastBossMove = run.level.getGameTime();
    }

    /** O chefe tambem nao fica parado entre as teclas: circula devagar, medindo o grupo. */
    private static Vec3 bossSway(Run run) {
        if (run.variant != 0 || run.beat().kind != EncScript.Kind.PROMPT || run.shove > 0 || run.shoveGoal > 0) return Vec3.ZERO;
        long now = run.level.getGameTime();
        double k = Mth.clamp((now - run.lastBossMove - 14) / 20.0, 0, 1);
        if (k <= 0) return Vec3.ZERO;
        double ph = now * 0.06 + run.id * 0.9;
        double up = run.phase.lift > 0.5 ? Math.sin(ph * 1.3) * 0.2 : 0;
        return new Vec3(Math.sin(ph) * 0.7 * k, up * k, -(1 - Math.cos(ph * 0.6)) * 0.2 * k);
    }

    private static void moveBoss(Run run) {
        LivingEntity boss = run.boss;
        // congelamento do impacto: parado no ponto do contato (o empurrao e o voo esperam)
        if (run.level.getGameTime() < run.holdUntil) {
            boss.setDeltaMovement(Vec3.ZERO);
            boss.moveTo(boss.getX(), boss.getY(), boss.getZ(), boss.getYRot(), 0f);
            return;
        }
        Vec3 sw = bossSway(run);
        Vec3 want = run.world(run.bossTarget.x + sw.x, run.bossTarget.y + sw.y, run.bossTarget.z - run.shove + sw.z);
        // empurrao/lancamento: voa ate o alvo, fica la um pouco e volta
        if (run.shoveDelay > 0) run.shoveDelay--;
        else if (run.shoveGoal > 0 || run.shove > 0) {
            run.shove += (run.shoveGoal - run.shove) * (run.shoveGoal >= 2f ? 0.45f : 0.7f);
            if (run.shoveHold > 0) run.shoveHold--;
            else run.shoveGoal *= run.shoveGoal >= 2f ? 0.82f : 0.45f;
            if (run.shoveGoal < 0.01f) run.shoveGoal = 0;
            if (run.shoveGoal == 0 && run.shove < 0.01f) run.shove = 0;
        }
        Vec3 pos = boss.position();
        Vec3 d = want.subtract(pos);
        Vec3 next;
        if (run.bossSpeed >= 1f || d.lengthSqr() < 0.0004) next = want;
        else if (run.bossSpeed < 0) next = d.length() <= -run.bossSpeed ? want : pos.add(d.normalize().scale(-run.bossSpeed));
        else next = pos.add(d.scale(run.bossSpeed));
        // olha para o grupo
        Vec3 c = Vec3.ZERO;
        for (ServerPlayer p : run.players) c = c.add(p.position());
        c = c.scale(1.0 / run.players.size());
        Vec3 look = c.subtract(next);
        float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90f;
        boss.setDeltaMovement(Vec3.ZERO);
        boss.moveTo(next.x, next.y, next.z, yaw, 0f);
        boss.setYHeadRot(yaw);
        boss.setYBodyRot(yaw);
    }

    /** Faz o chefe reagir com as animacoes do proprio DMZ (sincronizadas pelo GeckoLib para todos). */
    private static void bossAnim(Run run, String anim) {
        LivingEntity b = run.boss;
        try {
            // "attack:mc_cross" = golpe escolhido pelo roteiro (o cliente toca o golpe; o balanco serve a quem so assiste)
            switch (anim.startsWith("attack") ? "attack" : anim) {
                case "attack" -> b.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                case "reset" -> {
                    // levanta do chao: sai de "nocauteado" e volta a pose normal
                    if (b instanceof software.bernie.geckolib.animatable.GeoEntity geo) geo.stopTriggeredAnimation("hurt_controller", null);
                }
                case "charge_on", "charge_off" -> {
                    if (b instanceof com.dragonminez.common.init.entities.sagas.DBSagasEntity s) s.setKiCharge(anim.equals("charge_on"));
                }
                default -> {
                    // as reacoes de golpe tocam em cada cliente na hora do contato (EncClient); daqui sairiam atrasadas
                }
            }
        } catch (Throwable t) {
            // chefe de outro mod ou versao: segue sem a animacao
        }
    }

    private static void damageBoss(Run run, float pct) {
        LivingEntity boss = run.boss;
        float max = boss.getMaxHealth();
        float hp = boss.getHealth();
        float next = Math.max(max * 0.03f, hp - max * pct * (float) KiControlConfig.get().encounters.bossDamageMultiplier);
        if (next < hp) boss.setHealth(next);
    }

    private static void hurt(Run run, int role, float pct) {
        if (role < 0 || role >= run.n()) return;
        ServerPlayer p = run.players.get(role);
        if (p == run.testPartner || p.isCreative()) return;
        float max = p.getMaxHealth();
        float next = Math.max(1f, p.getHealth() - max * pct * (float) KiControlConfig.get().encounters.missDamageMultiplier);
        if (next < p.getHealth()) p.setHealth(next);
    }

    private static void schedule(Run run, long now, List<Ev> evs, int self) {
        for (Ev ev : evs) {
            // empurrao/deslocamento do chefe sai ~3 ticks antes: a posicao dele chega no cliente com atraso
            // (rede + suavizacao do movimento), assim ele voa na hora em que o punho encosta
            long t = now + ev.t;
            if (ev.who == EncScript.BOSS && (ev.move != null || ev.shove > 0)) t = Math.max(now, t - 3);
            run.scheduled.add(new Object[]{t, ev, self});
        }
    }

    // ------------------------------------------------------------------ deixas

    private static boolean ready(Run run, Cue c, int t) {
        // janela igual a do cliente + folga + o ping de quem responde (o aperto do amigo chega depois do dono)
        int win = Math.max(2, Math.round(c.win * (float) EncScripts.windowScale()));
        int lag = 0;
        for (int role : involved(run, c)) {
            if (role < run.n()) lag = Math.max(lag, Math.min(30, run.players.get(role).latency / 50 + 2));
        }
        if (t > c.t + win + GRACE + lag) return true;
        for (int role : involved(run, c)) if (run.res[c.index][role] == RES_NONE) return false;
        return true;
    }

    private static void resolve(Run run, Beat beat, Cue c, long now) {
        run.resolved[c.index] = true;
        List<Integer> roles = involved(run, c);
        byte[] res = run.res[c.index];
        int hits = 0;
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE, multSum = 0;
        for (int r : roles) {
            // cadeia cortada por um erro antes: as deixas seguintes dela nao acontecem
            if (c.chain >= 0 && run.broken.contains(r * 10000 + c.chain)) {
                res[r] = RES_NONE;
                continue;
            }
            if (res[r] == RES_NONE) {
                res[r] = RES_MISS;
                if (r < run.n()) run.answers.computeIfAbsent(run.players.get(r).getGameProfile().getName(), k -> new int[4])[2]++;
            }
            boolean hit = res[r] >= RES_HIT;
            if (!hit && c.chain >= 0) run.broken.add(r * 10000 + c.chain);
            if (hit) {
                hits++;
                lo = Math.min(lo, run.off[c.index][r]);
                hi = Math.max(hi, run.off[c.index][r]);
                multSum += run.mult[r];
                if (c.dmg > 0) damageBoss(run, c.dmg * run.mult[r]);
                schedule(run, now, c.hit, r);
            } else {
                if (c.hurt > 0) hurt(run, r, c.hurt);
                schedule(run, now, c.miss, r);
            }
        }
        byte sync = 0;
        if (c.mode == Mode.ALL && hits > 0) {
            float avg = multSum / hits;
            if (hits == roles.size() && hi - lo <= SYNC_TICKS) {
                sync = 2;
                if (c.syncDmg > 0) damageBoss(run, c.syncDmg * avg);
                schedule(run, now, c.sync, -1);
            } else {
                sync = 1;
                if (c.syncDmg > 0) damageBoss(run, c.syncDmg * 0.5f * avg * hits / roles.size());
                schedule(run, now, c.partial, -1);
            }
        }
        send(run, new EncEventS2C(run.id, run.beatIdx, EncEventS2C.CUE, c.index, sync, res.clone(), 0f));
    }

    /** Resultado de uma deixa vindo do cliente. */
    public static void onInput(ServerPlayer sp, int encId, int beat, int cue, byte result, float offset) {
        Run run = RUNS.get(encId);
        if (run == null || run.beatIdx != beat || run.variant != 0) return;
        Beat b = run.beat();
        if (b.kind != Kind.PROMPT || cue < 0 || cue >= b.cues.size() || run.resolved[cue]) return;
        int role = run.roleOf(sp);
        if (role < 0 || !b.cues.get(cue).involves(role, run.n())) return;
        if (run.res[cue][role] != RES_NONE) return;
        run.res[cue][role] = (byte) Mth.clamp(result, RES_MISS, RES_PERFECT);
        int[] ans = run.answers.computeIfAbsent(sp.getGameProfile().getName(), k -> new int[4]);
        ans[run.res[cue][role] >= RES_HIT ? 0 : 1]++;
        if (run.res[cue][role] >= RES_PERFECT) ans[3]++;
        run.off[cue][role] = offset;
    }

    // ------------------------------------------------------------------ cabo de guerra e janela

    public static void onMash(ServerPlayer sp, int encId, int beat, int presses) {
        Run run = RUNS.get(encId);
        if (run == null || run.beatIdx != beat || run.variant != 0) return;
        int role = run.roleOf(sp);
        if (role < 0) return;
        presses = Mth.clamp(presses, 0, 12);
        Kind k = run.beat().kind;
        if (k == Kind.MASH) run.mash[role] += presses;
        else if (k == Kind.CHARGE) run.charge[role] += presses;
    }

    private static void tickTestPartner(Run run, Beat beat, int t) {
        if (run.testPartner == null) return;
        int role = run.roleOf(run.testPartner);
        if (role < 0) return;
        switch (beat.kind) {
            case PROMPT -> {
                for (Cue cue : beat.cues) {
                    if (run.resolved[cue.index] || !cue.active(run.n()) || !cue.involves(role, run.n())
                            || t != cue.t || run.res[cue.index][role] != RES_NONE) continue;
                    if (cue.chain >= 0 && run.broken.contains(role * 10000 + cue.chain)) continue;
                    run.res[cue.index][role] = RES_PERFECT;
                    run.off[cue.index][role] = 0f;
                    int[] answers = run.answers.computeIfAbsent(run.testPartner.getGameProfile().getName(), k -> new int[4]);
                    answers[0]++;
                    answers[3]++;
                }
            }
            case MASH -> run.mash[role] = 12;
            case CHARGE -> run.charge[role] = Math.min(50, run.charge[role] + 1);
            default -> {}
        }
    }

    private static void tickMash(Run run, Beat beat, int t, long now) {
        int n = run.n();
        int total = 0;
        if (run.mashBudget == null || run.mashBudget.length != run.mash.length) {
            run.mashBudget = new float[run.mash.length];
            Arrays.fill(run.mashBudget, 4f);
        }
        for (int i = 0; i < n; i++) {
            // autoclicker nao ganha sozinho: acima de ~18 toques por segundo o resto nao conta
            run.mashBudget[i] = Math.min(4f, run.mashBudget[i] + 0.9f);
            int used = Math.min(run.mash[i], (int) run.mashBudget[i]);
            run.mashBudget[i] -= used;
            total += used;
        }
        float share = 0.5f + 0.5f * n;
        run.progress += total * beat.gain / share - beat.pushAt(t, run.progress);
        run.progress = Mth.clamp(run.progress, 0f, 1f);
        byte[] recent = new byte[n];
        for (int i = 0; i < n; i++) recent[i] = (byte) Math.min(127, run.mash[i]);
        Arrays.fill(run.mash, 0);
        if (t % 2 == 0) send(run, new EncEventS2C(run.id, run.beatIdx, EncEventS2C.MASH, 0, (byte) 0, recent, run.progress));
        boolean win = run.progress >= 1f;
        boolean lose = run.progress <= 0f;
        if (!win && !lose && t < beat.len) return;
        if (!win && !lose) win = run.progress >= 0.5f;
        run.mashDone = true;
        send(run, new EncEventS2C(run.id, run.beatIdx, EncEventS2C.MASH_END, win ? 1 : 0, (byte) 0, new byte[0], run.progress));
        float avg = 0;
        for (float m : run.mult) avg += m;
        avg /= n;
        if (win) {
            if (beat.dmgWin > 0) damageBoss(run, beat.dmgWin * avg);
            if (beat.killOnWin) run.killPending = true;
        } else if (beat.hurtLose > 0) {
            for (int i = 0; i < n; i++) hurt(run, i, beat.hurtLose);
        }
        Beat next = win ? beat.win : beat.lose;
        if (next != null) beginBeat(run, run.beatIdx, win ? 1 : 2);
        else {
            run.mashDone = false;
            if (!win && beat.endOnLose) {
                run.lost = true;
                finish(run, false);
                return;
            }
            int idx = run.beatIdx + 1;
            if (idx >= run.phase.beats.size()) endPhase(run);
            else beginBeat(run, idx, 0);
        }
    }

    private static void tickCharge(Run run, long now) {
        for (int i = 0; i < run.n(); i++) {
            if (run.charged[i] != 0) continue;
            ServerPlayer p = run.players.get(i);
            String form = formKey(p);
            if (!form.isEmpty() && !form.equals(run.formAtStart[i])) {
                run.charged[i] = 1;
                run.mult[i] = Math.max(run.mult[i], 1.5f);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 40, 0, false, true));
                send(run, new EncEventS2C(run.id, run.beatIdx, EncEventS2C.CHARGED, i, (byte) 1, new byte[0], 0f));
            } else if (run.charge[i] >= 50) {
                run.charged[i] = 2;
                run.mult[i] = Math.max(run.mult[i], 1.25f);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 25, 0, false, true));
                send(run, new EncEventS2C(run.id, run.beatIdx, EncEventS2C.CHARGED, i, (byte) 2, new byte[0], 0f));
            }
        }
    }

    private static String formKey(ServerPlayer p) {
        try {
            StatsData d = AuraSealManager.stats(p);
            if (d == null) return "";
            Character c = d.getCharacter();
            String a = c.hasActiveForm() ? c.getActiveFormGroup() + "." + c.getActiveForm() : "";
            String b = c.hasActiveStackForm() ? c.getActiveStackFormGroup() + "." + c.getActiveStackForm() : "";
            return a.isEmpty() && b.isEmpty() ? "" : a + "|" + b;
        } catch (Throwable t) {
            return "";
        }
    }

    // ------------------------------------------------------------------ rede

    private static void sendState(Run run, boolean end) {
        send(run, stateMsg(run, end));
    }

    private static EncStateS2C stateMsg(Run run, boolean end) {
        int[] ids = new int[run.players.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = run.players.get(i).getId();
        return new EncStateS2C(run.id, run.script.id, run.phaseIdx, run.beatIdx, run.variant, run.beatStart,
                run.origin.x, run.origin.y, run.origin.z, (float) run.fx, (float) run.fz, run.boss.getId(), ids, end,
                (float) EncScripts.tempo(), (float) EncScripts.windowScale());
    }

    private static void send(Run run, Object msg) {
        for (ServerPlayer p : run.level.players()) {
            if (p == run.testPartner) continue;
            if (p.distanceToSqr(run.boss) > 128 * 128 && run.roleOf(p) < 0) continue;
            KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
        }
    }

    // ------------------------------------------------------------------ protecoes

    /** Ninguem da cena toma dano de fora dela (nem o chefe). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent event) {
        if ((RUNS.isEmpty() && PROTECT.isEmpty()) || event.getEntity().level().isClientSide) return;
        if (isLocked(event.getEntity()) || PROTECT.contains(event.getEntity())) event.setCanceled(true);
    }

    /** Servidor caiu no meio da cena: o chefe nao fica congelado para sempre. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof LivingEntity le)) return;
        if (le instanceof Player) return;
        CompoundTag pd = le.getPersistentData();
        if (pd.contains(LOCK) && !isLocked(le)) restoreBoss(le, pd.getCompound(LOCK));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.getPersistentData().contains(PLAYER_LOCK)) restorePlayer(sp);
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        for (Run run : new ArrayList<>(RUNS.values())) finish(run, true);
        EncWreck.restoreAllNow();
        EncFloor.restoreAllNow();
        PENDING.clear();
    }
}
