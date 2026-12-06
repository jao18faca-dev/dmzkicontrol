package com.dmzkicontrol.client.encounter;

import com.dmzkicontrol.client.ArmAnimDriver;
import com.dmzkicontrol.encounter.EncScript;
import com.dmzkicontrol.encounter.EncScript.Beat;
import com.dmzkicontrol.encounter.EncScript.Cue;
import com.dmzkicontrol.encounter.EncScript.Ev;
import com.dmzkicontrol.encounter.EncScript.Key;
import com.dmzkicontrol.encounter.EncScript.Kind;
import com.dmzkicontrol.encounter.EncScript.Move;
import com.dmzkicontrol.encounter.EncScript.Phase;
import com.dmzkicontrol.encounter.EncScripts;
import com.dmzkicontrol.encounter.EncounterDirector;
import com.dmzkicontrol.network.EncEventS2C;
import com.dmzkicontrol.network.EncInputC2S;
import com.dmzkicontrol.network.EncMashC2S;
import com.dmzkicontrol.network.EncStateS2C;
import com.dmzkicontrol.network.KiControlNetwork;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Cliente das lutas cinematograficas: segue o roteiro no mesmo relogio do servidor, toca poses, sons e efeitos,
 * move o proprio personagem pela arena, le as teclas e julga o proprio tempo de reacao.
 */
public final class EncClient {
    public static final class State {
        public int id;
        public EncScript script;
        public Phase phase;
        public int phaseIdx;
        public int beatIdx;
        public int variant;
        public long start;
        public Vec3 origin;
        public double fx, fz;
        public int bossId;
        public int[] players;
        public int myRole = -1;
        /** So assiste com a camera de quem esta em myRole (parceiro de fusao montado em quem luta): sem teclas. */
        public boolean watching;
        int lastFired = Integer.MIN_VALUE;
        long phaseStart;
        // deixas
        public final Map<Integer, byte[]> results = new HashMap<>();
        public final Map<Integer, Byte> syncs = new HashMap<>();
        public final Map<Integer, Byte> mine = new HashMap<>();
        public final Map<Integer, Long> mineAt = new HashMap<>();
        public final Map<Integer, Long> resultAt = new HashMap<>();
        // cabo de guerra / janela
        public float progress = 0.5f, progressShown = 0.5f;
        public byte[] mashRecent = new byte[0];
        public int mashResult = -1;
        public byte[] charged = new byte[4];
        /**
         * Lugar de cada jogador pelo roteiro. Cada cliente move todos: o proprio corpo pelo movimento e os colegas
         * direto na marca (a posicao que chega pela rede vem atrasada e aos trancos, e a dupla nao parecia junta).
         */
        Body[] bodies = new Body[0];

        Body body(int role) {
            return role >= 0 && role < bodies.length ? bodies[role] : null;
        }

        Body me() {
            return body(myRole);
        }

        public int n() {
            return players.length;
        }

        public Beat beat() {
            Beat b = phase.beats.get(Math.min(beatIdx, phase.beats.size() - 1));
            if (variant == 1 && b.win != null) return b.win;
            if (variant == 2 && b.lose != null) return b.lose;
            return b;
        }

        public double time(float partial) {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? 0 : mc.level.getGameTime() - start + partial;
        }

        public double phaseTime(float partial) {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? 0 : mc.level.getGameTime() - phaseStart + partial;
        }

        public Vec3 world(double x, double y, double z) {
            return origin.add(fz * x + fx * z, y, -fx * x + fz * z);
        }

        public Vec3 local(Vec3 w) {
            Vec3 d = w.subtract(origin);
            return new Vec3(d.x * fz - d.z * fx, d.y, d.x * fx + d.z * fz);
        }

        /** Vetor da arena (sem origem) em coordenadas do mundo. */
        public Vec3 dir(double x, double y, double z) {
            return new Vec3(fz * x + fx * z, y, -fx * x + fz * z);
        }

        private long lastSearch;
        private boolean warned;

        public Entity boss() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return null;
            Entity e = mc.level.getEntity(bossId);
            if (e != null) return e;
            // o id nao bateu (outro mod trocou/escondeu a entidade): procura o chefe pelo tipo perto da arena
            long now = mc.level.getGameTime();
            if (now - lastSearch < 10) return null;
            lastSearch = now;
            var type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(script.bossType));
            Entity best = null;
            if (type != null && origin != null) {
                for (Entity c : mc.level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(origin, origin).inflate(64), x -> x.getType() == type)) {
                    if (best == null || c.distanceToSqr(origin) < best.distanceToSqr(origin)) best = c;
                }
            }
            if (best != null) {
                com.dmzkicontrol.KiControlMod.LOGGER.info("[Lutas] chefe {} achado pelo tipo (id {} -> {}).", script.bossType, bossId, best.getId());
                bossId = best.getId();
            } else if (!warned) {
                warned = true;
                com.dmzkicontrol.KiControlMod.LOGGER.warn("[Lutas] o cliente nao recebeu o chefe {} (id {}) perto de {}.", script.bossType, bossId, origin);
            }
            return best;
        }

        public Entity player(int role) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || role < 0 || role >= players.length) return null;
            return mc.level.getEntity(players[role]);
        }

        public boolean participant() {
            return myRole >= 0;
        }
    }

    /** Lugar de um jogador na arena pelo roteiro. */
    static final class Body {
        final int role;
        Vec3 anchor;
        float speed = 0.22f;
        int hopSide = 1;
        /** Ultimo tick em que o roteiro mexeu neste lugar (parado ha muito tempo: o corpo flutua sozinho). */
        long lastMoveAt;
        /** Giro pela perna: inicio (tick), duracao, voltas, raio e angulo inicial. */
        long swingStart = -1;
        int swingDur;
        double swingTurns, swingR, swingAng0;
        /** Posicao simulada (mundo) de um colega. */
        Vec3 pos;

        // --- voo de nocaute (FLING): contador proprio que NAO avanca no hitstop ---
        long flingStart = -1;
        int flingTick;
        int flingDur;
        Vec3 flingFrom;
        Vec3 flingTo;
        double flingArc;
        boolean flingGround;

        // --- derrapagem (slide) ---
        long slideStart = -1;
        int slideTick;
        int slideDur;
        Vec3 slideFrom;
        Vec3 slideDir;

        // --- giro com contador proprio ---
        int swingTick;

        Body(int role) {
            this.role = role;
        }
    }

    private static State S;
    private static CameraType previousCamera;
    private static int previousSlot = -1;
    private static final List<Object[]> SCHEDULED = new ArrayList<>();
    // teclas
    private static final boolean[] WAS = new boolean[6];
    private static int mashBuffer;
    private static int chargeBuffer;
    /** Modo demonstracao (/dmzdemo): a luta se joga sozinha, sem as teclas na tela. Bom para gravar video. */
    private static boolean demo;

    private EncClient() {}

    public static boolean demo() {
        return demo;
    }

    public static boolean toggleDemo() {
        demo = !demo;
        return demo;
    }

    public static State state() {
        return S;
    }

    /** Este cliente esta dentro de uma cena (camera, HUD e controles da luta). */
    public static boolean active() {
        return S != null && S.participant();
    }

    // ------------------------------------------------------------------ pacotes

    public static void onState(EncStateS2C m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        // o roteiro e a janela seguem o servidor (a config deste PC pode ter outro ritmo)
        if (!m.end()) com.dmzkicontrol.encounter.EncScripts.useServer(m.tempo(), m.window());
        if (m.end()) {
            if (S != null && S.id == m.id()) stop();
            return;
        }
        EncScript script = EncScripts.byId(m.script());
        if (script == null || m.phase() < 0 || m.phase() >= script.phases.size()) return;
        boolean fresh = S == null || S.id != m.id();
        if (fresh) {
            // cena nova comeca limpa (nocaute, inchaco, objeto na mao, sumido, escuridao, pose presa)
            stop();
            S = new State();
            EncTransformCine.reset();
            S.id = m.id();
            S.script = script;
            S.phaseIdx = m.phase();
            S.phase = script.phases.get(m.phase());
            S.phaseStart = m.start();
            SCHEDULED.clear();
            EncFx.clear();
            EncRocks.clear();
        }
        boolean newPhase = !fresh && S.phaseIdx != m.phase();
        if (newPhase) {
            // fase encadeada (mesma cena): troca o arranjo da arena sem cortar nada
            S.phaseIdx = m.phase();
            S.phase = script.phases.get(m.phase());
            SCHEDULED.clear();
        }
        S.beatIdx = m.beat();
        S.variant = m.variant();
        S.start = m.start();
        S.origin = new Vec3(m.ox(), m.oy(), m.oz());
        S.fx = m.fx();
        S.fz = m.fz();
        S.bossId = m.bossId();
        S.players = m.players();
        S.lastFired = -1;
        S.results.clear();
        S.syncs.clear();
        S.mine.clear();
        S.mineAt.clear();
        S.resultAt.clear();
        {
            Beat nb = m.beat() >= 0 && m.beat() < S.phase.beats.size() ? S.phase.beats.get(m.beat()) : null;
            float sp = nb != null && nb.kind == Kind.MASH && m.variant() == 0 ? nb.startProgress : 0.5f;
            S.progress = S.progressShown = sp;
        }
        S.mashResult = -1;
        S.charged = new byte[4];
        int me = -1;
        for (int i = 0; i < S.players.length; i++) if (S.players[i] == mc.player.getId()) me = i;
        S.watching = false;
        // fusao do DMZ: o parceiro vira espectador montado em quem luta e assiste a cena pela camera dele
        if (me < 0 && mc.player.isSpectator() && mc.player.getVehicle() != null) {
            for (int i = 0; i < S.players.length; i++) if (S.players[i] == mc.player.getVehicle().getId()) me = i;
            S.watching = me >= 0;
        }
        S.myRole = me;
        long gt = mc.level.getGameTime();
        if (fresh || newPhase || S.bodies.length != S.n()) {
            Body[] old = S.bodies;
            S.bodies = new Body[S.n()];
            for (int i = 0; i < S.n(); i++) {
                Body b = new Body(i);
                b.anchor = new Vec3(EncScript.laneX(i, S.n()), S.phase.lift, S.phase.distance);
                b.hopSide = i % 2 == 0 ? 1 : -1;
                // mesma pessoa no mesmo papel: continua de onde o corpo estava
                if (!fresh && i < old.length) {
                    b.hopSide = old[i].hopSide;
                    b.pos = old[i].pos;
                }
                S.bodies[i] = b;
            }
        }
        for (Body b : S.bodies) b.lastMoveAt = gt;
        if (newPhase && me >= 0) {
            if (S.phase.title != null) EncHud.onPhaseStart(S);
        }
        if (fresh && me >= 0) {
            if (previousCamera == null) previousCamera = mc.options.getCameraType();
            // a espada/item na mao atravessava os closes: na cena a mao fica vazia (volta depois)
            if (previousSlot < 0 && !mc.player.getMainHandItem().isEmpty()) {
                var inv = mc.player.getInventory();
                for (int i = 0; i < 9; i++) {
                    if (inv.getItem(i).isEmpty()) {
                        previousSlot = inv.selected;
                        inv.selected = i;
                        break;
                    }
                }
            }
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            EncHud.onPhaseStart(S);
        }
    }

    public static void onEvent(EncEventS2C m) {
        if (S == null || S.id != m.id()) return;
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level == null ? 0 : mc.level.getGameTime();
        switch (m.type()) {
            case EncEventS2C.CUE -> {
                if (m.beat() != S.beatIdx || S.variant != 0) return;
                Beat beat = S.beat();
                if (m.a() < 0 || m.a() >= beat.cues.size()) return;
                Cue c = beat.cues.get(m.a());
                byte[] res = m.data();
                S.results.put(c.index, res);
                S.syncs.put(c.index, m.b());
                S.resultAt.put(c.index, now);
                for (int r = 0; r < res.length; r++) {
                    if (res[r] == EncounterDirector.RES_NONE) continue;
                    boolean hit = res[r] >= EncounterDirector.RES_HIT;
                    boolean predicted = r == S.myRole && hit && S.mine.getOrDefault(c.index, (byte) 0) >= EncounterDirector.RES_HIT;
                    for (Ev ev : hit ? c.hit : c.miss) {
                        if (predicted && ev.who == EncScript.SELF) continue;
                        SCHEDULED.add(new Object[]{now + ev.t, ev, r});
                    }
                }
                if (m.b() == 2) for (Ev ev : c.sync) SCHEDULED.add(new Object[]{now + ev.t, ev, -1});
                if (m.b() == 1) for (Ev ev : c.partial) SCHEDULED.add(new Object[]{now + ev.t, ev, -1});
                EncHud.onCueResult(S, c, res, m.b());
            }
            case EncEventS2C.MASH -> {
                S.progress = m.f();
                S.mashRecent = m.data();
            }
            case EncEventS2C.MASH_END -> {
                S.progress = m.f();
                S.mashResult = m.a();
                EncFx.endHeld();
                // a disputa acabou: pose longa (carga, raio, segurar) solta; a batida seguinte poe a dela
                for (int i = 0; i < S.n(); i++) ArmAnimDriver.stop(S.player(i), 4);
                com.dmzkicontrol.client.body.BossMoves.release(S.boss());
            }
            case EncEventS2C.CHARGED -> {
                if (m.a() >= 0 && m.a() < 4) S.charged[m.a()] = m.b();
                Entity p = S.player(m.a());
                if (p != null) {
                    EncFx.spawn(m.b() == 1 ? "aura_burst" : "power_burst", p, null, 30, 1f);
                    if (m.b() == 1) EncTransformCine.onTransformed(S, m.a());
                    playAt(p, m.b() == 1 ? "dragonminez:transform_on" : "dragonminez:aura_start", 1f, 1f);
                }
                EncHud.onCharged(S, m.a(), m.b());
            }
            default -> {}
        }
    }

    public static void stop() {
        Minecraft mc = Minecraft.getInstance();
        // o chefe pode ter sumido dentro do Kamehameha (so no desenho); se ainda existir, volta a aparecer
        if (S != null && mc.level != null) {
            Entity bb = mc.level.getEntity(S.bossId);
            if (bb != null && bb.isAlive()) bb.setInvisible(false);
        }
        if (S != null && S.participant() && previousCamera != null) mc.options.setCameraType(previousCamera);
        previousCamera = null;
        if (previousSlot >= 0 && mc.player != null) mc.player.getInventory().selected = previousSlot;
        previousSlot = -1;
        if (S != null) {
            for (int i = 0; i < S.n(); i++) ArmAnimDriver.stop(S.player(i), -1);
            for (Body bd : S.bodies) {
                bd.flingStart = -1;
                bd.swingStart = -1;
                bd.slideStart = -1;
            }
        }
        S = null;
        SCHEDULED.clear();
        EncTransformCine.reset();
        EncBeams.clear();
        EncProps.clear();
        EncTech.clear();
        com.dmzkicontrol.client.body.Hands.clear();
        com.dmzkicontrol.client.body.BodyDent.clear();
        com.dmzkicontrol.client.body.Maim.clear();
        com.dmzkicontrol.client.body.BossPose.clear();
        com.dmzkicontrol.client.body.BossMoves.clear();
        com.dmzkicontrol.client.anime.AnimeFx.clear();
        com.dmzkicontrol.client.anime.AnimeBackdrop.clear();
        EncSpirit.clear();
        EncFx.clear();
        EncRocks.clear();
        EncHud.reset();
    }

    // ------------------------------------------------------------------ tick

    /** Inicio do tick (antes do jogo tratar as teclas): le e "come" os apertos de ataque. */
    public static void clientTickStart() {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || mc.player == null || mc.level == null) return;
        if (mc.screen != null) {
            while (mc.options.keyAttack.consumeClick()) { /* nada */ }
            return;
        }
        int attacks = 0;
        while (mc.options.keyAttack.consumeClick()) attacks++;
        while (mc.options.keyUse.consumeClick()) { /* nao usa itens no meio da cena */ }
        // toques do espaco desde o ultimo tick (o pulo do Minecraft usa so o isDown: a contagem fica para nos)
        int jumps = 0;
        while (mc.options.keyJump.consumeClick()) jumps++;
        KeyMapping[] keys = {mc.options.keyLeft, mc.options.keyRight, mc.options.keyUp, mc.options.keyDown, mc.options.keyJump, mc.options.keyAttack};
        Key[] map = {Key.LEFT, Key.RIGHT, Key.UP, Key.DOWN, Key.JUMP, Key.ATTACK};
        List<Key> pressed = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            boolean down = keys[i].isDown();
            if (down && !WAS[i]) pressed.add(map[i]);
            WAS[i] = down;
        }
        for (int i = 0; i < attacks; i++) pressed.add(Key.ATTACK);

        Beat beat = S.beat();
        if (S.variant == 0 && beat.kind == Kind.PROMPT) {
            for (Key k : pressed) press(k);
        } else if (S.variant == 0 && beat.kind == Kind.MASH) {
            // o espaco conta cada toque (o isDown por tick perdia os toques rapidos: so ~10 por segundo)
            boolean edge = pressed.contains(Key.JUMP);
            mashBuffer += Math.max(jumps, edge ? 1 : 0);
            for (Key k : pressed) if (k == Key.ATTACK) mashBuffer++;
            if (!pressed.isEmpty() || jumps > 0) EncHud.onMash();
        } else if (S.variant == 0 && beat.kind == Kind.CHARGE) {
            KeyMapping ki = dmzKey("key.dragonminez.ki_charge");
            if ((ki != null && ki.isDown()) || mc.options.keyAttack.isDown()) chargeBuffer++;
        }
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (S == null) return;
        if (mc.level == null || mc.player == null) {
            stop();
            return;
        }
        if (mc.isPaused()) return;
        long now = mc.level.getGameTime();
        int t = (int) (now - S.start);
        Beat beat = S.beat();
        // eventos do roteiro e avisos das deixas
        for (int tt = Math.max(S.lastFired + 1, 0); tt <= t; tt++) {
            for (Ev ev : beat.evs) if (ev.t == tt) fire(ev, -1);
            if (beat.kind == Kind.PROMPT && S.variant == 0) {
                for (Cue c : beat.cues) {
                    // sentir o ki: um estalo do lado por onde o chefe vai aparecer (so quem responde ouve)
                    if (c.sense && tt == c.t - senseHint() && c.involves(S.myRole, S.n())) senseSound(c);
                    // tecla aparecendo: um estalo curto (so a primeira de uma cadeia; sentir o ki ja tem o dele)
                    if (!demo && !c.sense && tt == c.t - c.lead && (c.chain < 0 || c.chainPos == 0)
                            && c.active(S.n()) && c.involves(S.myRole, S.n()) && !S.watching && mc.player != null)
                        keySound(mc, need(c));
                    for (Ev ev : c.tell) {
                        if (c.t + ev.t != tt) continue;
                        int r = c.role(S.n());
                        if (r == Cue.NONE) continue;
                        if (r >= 0) fire(ev, r);
                        else for (int i = 0; i < S.n(); i++) fire(ev, i);
                    }
                }
            }
        }
        S.lastFired = Math.max(S.lastFired, t);
        EncTransformCine.tick(S);
        EncBeams.tick();
        EncSpirit.tick(S);
        Iterator<Object[]> it = SCHEDULED.iterator();
        List<Object[]> due = new ArrayList<>();
        while (it.hasNext()) {
            Object[] s = it.next();
            if ((long) s[0] <= now) {
                due.add(s);
                it.remove();
            }
        }
        for (Object[] s : due) fire((Ev) s[1], (int) s[2]);

        if (S.participant() && !S.watching) {
            // deixa perdida: avisa o servidor logo (nao espera a folga)
            if (S.variant == 0 && beat.kind == Kind.PROMPT) {
                for (Cue c : beat.cues) {
                    if (!c.involves(S.myRole, S.n()) || S.mine.containsKey(c.index) || chainBroken(c)) continue;
                    if (demo && t >= c.t - 2) answer(c, EncounterDirector.RES_PERFECT, -2f, now);
                    else if (t > c.t + window(c)) answer(c, EncounterDirector.RES_MISS, t - c.t, now);
                }
            }
            if (demo && S.variant == 0) {
                // cabo de guerra apertado ate o fim: perde terreno nas investidas e vira no final
                if (beat.kind == Kind.MASH) {
                    // segura o cabo de guerra perto do meio e so vira no fim (assim o video mostra a disputa toda)
                    double u = Mth.clamp(t / (double) beat.len, 0, 1);
                    if (S.progress < 0.38 + 0.7 * u * u * u) mashBuffer++;
                }
                if (beat.kind == Kind.CHARGE) chargeBuffer++;
            }
            if (t % 2 == 0 && mashBuffer > 0 && beat.kind == Kind.MASH) {
                KiControlNetwork.CHANNEL.sendToServer(new EncMashC2S(S.id, S.beatIdx, mashBuffer));
                mashBuffer = 0;
            }
            if (t % 4 == 0 && chargeBuffer > 0 && beat.kind == Kind.CHARGE) {
                KiControlNetwork.CHANNEL.sendToServer(new EncMashC2S(S.id, S.beatIdx, chargeBuffer));
                chargeBuffer = 0;
            }
        }
        placeOthers(mc);
        S.progressShown += (S.progress - S.progressShown) * 0.35f;
        EncFx.tick(S);
        EncProps.tick();
        EncRocks.tick(S);
        EncHud.tick(S);
    }

    // ------------------------------------------------------------------ teclas e julgamento

    public static int window(Cue c) {
        return Math.max(2, Math.round(c.win * (float) com.dmzkicontrol.encounter.EncScripts.windowScale()));
    }

    /** Tecla que esta deixa pede para este jogador (DODGE vira esquerda/direita conforme a faixa). */
    public static Key need(Cue c) {
        if (c.sense) return EncScript.senseKey(S.id, S.phaseIdx, S.beatIdx, c.index);
        if (c.chain >= 0) return EncScript.chainKey(S.id, S.phaseIdx, S.beatIdx, c.chainFirst, c.chainPos);
        if (c.key != Key.DODGE) return c.key;
        Body me = S.me();
        double x = me == null || me.anchor == null ? 0 : me.anchor.x;
        if (x > 0.3) return Key.LEFT;
        if (x < -0.3) return Key.RIGHT;
        return me == null || me.hopSide > 0 ? Key.LEFT : Key.RIGHT;
    }

    /** Tecla de uma deixa como os colegas veem (a esquiva aparece como esquerda). */
    public static Key shownKey(Cue c) {
        if (c.sense) return EncScript.senseKey(S.id, S.phaseIdx, S.beatIdx, c.index);
        if (c.chain >= 0) return EncScript.chainKey(S.id, S.phaseIdx, S.beatIdx, c.chainFirst, c.chainPos);
        return c.key == Key.DODGE ? Key.LEFT : c.key;
    }

    /** Esta deixa e de uma cadeia que este jogador ja quebrou (errou uma antes dela). */
    public static boolean chainBroken(Cue c) {
        if (c.chain < 0 || S == null) return false;
        for (Cue d : S.beat().cues) {
            if (d.chain != c.chain || d.chainPos >= c.chainPos) continue;
            Byte r = S.mine.get(d.index);
            if (r != null && r < EncounterDirector.RES_HIT) return true;
        }
        return false;
    }

    private static void press(Key k) {
        if (S == null || S.watching) return;
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level.getGameTime();
        double t = now - S.start + 0.5;
        Cue best = null;
        for (Cue c : S.beat().cues) {
            if (!c.involves(S.myRole, S.n()) || S.mine.containsKey(c.index) || chainBroken(c)) continue;
            int w = window(c);
            if (t < c.t - w - 3 || t > c.t + w) continue;
            if (best == null || c.t < best.t) best = c;
        }
        if (best == null) return;
        int w = window(best);
        double dt = t - best.t;
        byte res;
        // um pouco cedo (ate 3 ticks antes da janela) ainda vale: o olho reage a rajada chegando
        if (k != need(best)) res = EncounterDirector.RES_MISS;
        else if (dt < -w) res = EncounterDirector.RES_HIT;
        else res = Math.abs(dt) <= Math.max(1.0, w * 0.4) ? EncounterDirector.RES_PERFECT : EncounterDirector.RES_HIT;
        answer(best, res, (float) dt, now);
    }

    private static void answer(Cue c, byte res, float dt, long now) {
        S.mine.put(c.index, res);
        S.mineAt.put(c.index, now);
        KiControlNetwork.CHANNEL.sendToServer(new EncInputC2S(S.id, S.beatIdx, c.index, res, dt));
        EncHud.onLocalAnswer(S, c, res);
        if (res >= EncounterDirector.RES_HIT) {
            // previsao: o proprio personagem reage na hora
            for (Ev ev : c.hit) {
                if (ev.who != EncScript.SELF) continue;
                if (ev.t == 0) fire(ev, S.myRole);
                else SCHEDULED.add(new Object[]{now + ev.t, ev, S.myRole});
            }
            if (!demo) {
                var p = Minecraft.getInstance().player;
                // o tom sobe com os acertos seguidos (ate 8)
                float up = 0.05f * Math.min(8, EncHud.streak());
                if (res == EncounterDirector.RES_PERFECT) {
                    p.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.4f, Math.min(2f, 1.5f + up));
                    p.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 0.7f, 1.5f + up);
                } else {
                    p.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.3f, 1.2f + up);
                }
            }
        } else {
            var p = Minecraft.getInstance().player;
            p.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.6f);
            p.playSound(SoundEvents.SHIELD_BLOCK, 0.3f, 0.6f);
        }
    }

    // ------------------------------------------------------------------ eventos

    private static void fire(Ev ev, int self) {
        if (S == null) return;
        int n = S.n();
        if (n < ev.minN || n > ev.maxN) return;
        List<Integer> tg = targets(ev.who, self, n);
        if (tg.isEmpty()) return;
        boolean once = ev.who == EncScript.ALL || ev.who == EncScript.OTHERS;
        boolean mine = tg.contains(S.myRole);
        // sem falas nem onomatopeias na tela: so a acao (e as teclas)
        if (S.participant() && ev.impact > 0) EncHud.impact(ev.impact);
        if (S.participant() && ev.impact >= 3) com.dmzkicontrol.client.anime.AnimeBackdrop.pulseRare(10, 100);
        if (S.participant() && ev.shake > 0) EncHud.shake(ev.shake);
        boolean soundDone = false;
        for (int role : tg) {
            Entity e = role < 0 ? S.boss() : S.player(role);
            if (ev.pose != null && e instanceof AbstractClientPlayer acp) {
                // Kamehameha do roteiro vira a tecnica de onda do jogador (Galick Gun, Masenko, Final Flash...)
                String pose = EncTech.pose(acp, ev.pose);
                if ("dodge".equals(pose)) {
                    Body bd = S.body(role);
                    double x = bd != null && bd.anchor != null ? bd.anchor.x : S.local(acp.position()).x;
                    pose = x > 0.3 || (Math.abs(x) <= 0.3 && role % 2 == 0) ? "base.dodge_left" : "base.dodge_right";
                }
                // nome com ponto = animacao do proprio DMZ (base., combat., ki., skp., evs.); senao, pose nossa
                ArmAnimDriver.play(acp, pose.contains(".") ? pose : "dmzkicontrol.cs." + pose, ev.poseTicks);
                if (pose.startsWith("mc_") || pose.startsWith("sx_") || (pose.startsWith("dbz_") && !pose.endsWith("_loop") && !pose.endsWith("_guard")))
                    com.dmzkicontrol.client.body.BossMoves.whoosh(acp);
            }
            if (ev.snd != null && e != null && !(once && soundDone)) {
                playAt(e, role >= 0 ? EncTech.sound(e, ev.snd) : ev.snd, ev.vol, ev.pitch);
                soundDone = true;
            }
            if (ev.fx != null) {
                if (ev.fxTo == Integer.MIN_VALUE) EncFx.spawn(ev.fx, e, null, ev.fxDur, ev.fxSize);
                else {
                    // rajada do chefe com "attack": o direto de mocap estica o braco em ~2 ticks; a esfera sai dali
                    // e chega na mesma hora (o tempo das teclas nao muda)
                    int delay = role < 0 && "kiblast".equals(ev.fx) && "attack".equals(ev.bossAnim) && ev.fxDur >= 6
                            && com.dmzkicontrol.client.body.BossMoves.enabled() ? 2 : 0;
                    // rajada do jogador junto com a pose: a pose leva 2 ticks de transicao ate o braco esticar
                    if (role >= 0 && "kiblast".equals(ev.fx) && ev.pose != null && ev.fxDur >= 6) delay = 2;
                    for (int d : targets(ev.fxTo, self, n)) EncFx.spawn(ev.fx, e, d < 0 ? S.boss() : S.player(d), ev.fxDur, ev.fxSize, delay);
                }
            }
            if (ev.move != null && role >= 0) moveBody(S.body(role), ev.move, self);
            // reacao do chefe na hora do contato, aqui mesmo (vinda do servidor ela chegava atrasada)
            // ataque do chefe: soco ou chute de verdade (mocap) no lugar do balanco de braco
            if (role < 0 && ev.bossAnim != null && ev.bossAnim.startsWith("attack") && e != null) {
                int c = ev.bossAnim.indexOf(':');
                if (c > 0) com.dmzkicontrol.client.body.BossMoves.attack(e, ev.bossAnim.substring(c + 1));
                else com.dmzkicontrol.client.body.BossMoves.attack(e, ev.fx != null);
                com.dmzkicontrol.client.DevTools.contact(e);
            }
            // ataque de ki do chefe com a animacao do ataque dele (Kamehameha do Cell, Galick Gun do Vegeta...):
            // carrega na carga e solta no disparo, segurando o braco esticado enquanto o raio dura
            if (role < 0 && e != null) {
                if ("charge_on".equals(ev.bossAnim) && chargeFx(ev.fx)) com.dmzkicontrol.client.body.BossMoves.cast(e, ev.fxDur);
                else if ("charge_off".equals(ev.bossAnim) || (ev.bossAnim == null && beamFx(ev.fx)))
                    com.dmzkicontrol.client.body.BossMoves.fire(e, Math.max(20, ev.fxDur));
            }
            if (role < 0 && ev.bossAnim != null && localBossAnim(ev.bossAnim) && e instanceof software.bernie.geckolib.animatable.GeoEntity geo
                    && !com.dmzkicontrol.client.body.BossMoves.hurt(e, ev.bossAnim, ev.impact)) {
                try {
                    geo.triggerAnim("hurt_controller", ev.bossAnim);
                } catch (Throwable ignored) {
                }
            }
            // tranco seco para longe de quem bateu, quando o congelamento do impacto solta
            int stop = S.participant() ? EncHud.stopTicks(ev.impact) : 0;
            if (role < 0 && ev.bossAnim != null && localBossAnim(ev.bossAnim)) {
                Entity from = S.player(self >= 0 ? self : Math.max(0, S.myRole));
                com.dmzkicontrol.client.anime.AnimeFx.jolt(e, ev.impact >= 2 ? 1.0f : 0.55f, from, stop);
            }
            if (role >= 0 && ev.hurt > 0) com.dmzkicontrol.client.anime.AnimeFx.jolt(e, Math.min(1.2f, 0.5f + ev.hurt * 4f), S.boss(), stop);
        }
        if (mine && ev.hurt > 0) EncHud.hurtFlash();
        // carga de ataque grande (de quem for): o cenario escurece na cor do ki
        if (S.participant() && ev.fx != null && ev.fxDur >= 20) {
            int col = switch (ev.fx) {
                case "kame_charge" -> 0x3FA0FF;
                case "makanko_charge" -> 0xFFE45A;
                case "hakai" -> 0xB04CFF;
                case "supernova", "supernova_hold" -> 0xFF7A20;
                case "boss_charge" -> 0xFF5A3C;
                case "charge" -> 0xFFC040;
                case "genki", "genki_clash" -> 0x8FD8FF;
                case "clash" -> 0xFFFFFF;
                default -> -1;
            };
            if (col >= 0) EncHud.mood(Math.min(ev.fxDur, 140), col);
        }
    }

    /** Carga de um ataque de ki (esfera ou raio) do chefe. */
    private static boolean chargeFx(String fx) {
        return fx != null && (fx.equals("boss_charge") || fx.equals("kame_charge") || fx.equals("hakai") || fx.equals("makanko_charge")
                || fx.equals("supernova"));
    }

    /** Raio ou esfera do chefe saindo (choque de feixes, Hakai, Genki Dama segurada). */
    private static boolean beamFx(String fx) {
        return fx != null && (fx.equals("clash") || fx.equals("hakai_clash") || fx.equals("genki_clash"));
    }

    /** Reacoes de golpe do chefe que cada cliente toca sozinho, no tempo dele (o servidor nao manda mais essas). */
    public static boolean localBossAnim(String anim) {
        return anim != null && !anim.startsWith("attack") && !anim.equals("reset") && !anim.startsWith("charge_");
    }

    private static List<Integer> targets(int who, int self, int n) {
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

    public static Component nameOf(int role) {
        if (S == null) return Component.empty();
        if (role < 0) {
            Entity b = S.boss();
            if (b != null) return b.getDisplayName();
            var type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(S.script.bossType));
            return type != null ? type.getDescription() : Component.literal("?");
        }
        Entity p = S.player(role);
        return p != null ? p.getDisplayName() : Component.literal("?");
    }

    private static void moveBody(Body bd, Move m, int self) {
        if (bd == null || bd.anchor == null) return;
        Minecraft mc = Minecraft.getInstance();
        int role = bd.role;
        Vec3 a = bd.anchor;
        switch (m.kind()) {
            case LANE -> a = new Vec3(EncScript.laneX(role, S.n()) + m.x(), S.phase.lift + m.y(), S.phase.distance + m.z());
            case MIRROR -> {
                if (Math.abs(a.x) > 0.3) a = new Vec3(-a.x, a.y, a.z);
                else {
                    a = new Vec3(bd.hopSide > 0 ? -2.4 : 2.4, a.y, a.z);
                }
                bd.hopSide = -bd.hopSide;
            }
            case HOP -> {
                double side = a.x > 0.3 ? -1 : a.x < -0.3 ? 1 : -bd.hopSide;
                a = a.add(side * m.x(), 0, 0);
            }
            case OFFSET -> a = a.add(m.x(), m.y(), m.z());
            case TO_ROLE -> {
                int ref = m.ref() == EncScript.SELF ? self : m.ref();
                // a marca do colega pelo roteiro (igual nos dois PCs), nao a posicao atrasada da rede
                Vec3 at = placeOf(ref);
                if (ref != role && at != null) a = S.local(at).add(m.x(), m.y(), m.z());
            }
            case ABS -> a = new Vec3(m.x(), m.y(), m.z());
            case LUNGE -> {
                Entity b = S.boss();
                Vec3 bl = b != null ? S.local(b.position()) : new Vec3(0, a.y, 0);
                Vec3 d = new Vec3(bl.x - a.x, 0, bl.z - a.z);
                if (d.lengthSqr() > 1e-4) a = a.add(d.normalize().scale(m.x()));
            }
            case SWING -> {
                Entity b = S.boss();
                Vec3 bl = b != null ? S.local(b.position()) : new Vec3(0, a.y, 0);
                bd.swingStart = mc.level == null ? -1 : mc.level.getGameTime();
                bd.swingTick = 0;
                bd.swingDur = Math.max(4, (int) m.z());
                bd.swingTurns = m.y();
                bd.swingR = reach(m.x(), b);
                bd.swingAng0 = Math.atan2(a.x - bl.x, a.z - bl.z);
            }
            case FLING -> {
                Vec3 fromWorld = placeOf(role);
                if (fromWorld == null) fromWorld = S.world(a.x, a.y, a.z);
                Vec3 fromLocal = S.local(fromWorld);
                Entity src = m.ref() == EncScript.BOSS ? S.boss() : (m.ref() >= 0 ? S.player(m.ref()) : null);
                Vec3 srcLocal = src != null ? S.local(src.position()) : new Vec3(0, fromLocal.y, 0);
                Vec3 dir = new Vec3(fromLocal.x - srcLocal.x, 0, fromLocal.z - srcLocal.z);
                if (dir.lengthSqr() < 0.04) dir = new Vec3(0, 0, 1);
                else dir = dir.normalize();
                Vec3 toH = fromLocal.add(dir.scale(m.x()));
                double drop = m.y();
                double toY;
                boolean onGround = false;
                if (drop < 0) {
                    toY = scanGround(S, toH.x, fromLocal.y, toH.z, Math.abs(drop) + 2);
                    onGround = toY > Double.NEGATIVE_INFINITY;
                    if (!onGround) toY = fromLocal.y + drop;
                } else {
                    toY = fromLocal.y + drop;
                }
                Vec3 toLocal = new Vec3(toH.x, toY, toH.z);
                bd.flingStart = mc.level == null ? -1 : mc.level.getGameTime();
                bd.flingTick = 0;
                bd.flingDur = Math.max(4, (int) m.z());
                bd.flingFrom = fromLocal;
                bd.flingTo = toLocal;
                bd.flingArc = 0.6 + Math.min(0.4, m.x() * 0.02);
                bd.flingGround = onGround;
                bd.swingStart = -1;
                a = toLocal;
            }
            case CLOSE -> {
                Entity b = S.boss();
                Vec3 bl = b != null ? S.local(b.position()) : new Vec3(0, S.phase.lift, 0);
                // x > 0: distancia exata do golpe (centro a centro), medida para o membro encostar no chefe
                double reach = m.x() > 0 ? reach(m.x(), b) : 0.8 + (b != null ? b.getBbWidth() * 0.5 : 0.3);
                // grupo grande no gigante: abre menos o leque (o arco ja e largo)
                double ang = Math.toRadians(((S.n() - 1) / 2.0 - role) * 40.0 / Math.max(1.0, bossScale(b) * 0.6));
                a = bl.add(Math.sin(ang) * reach, m.y() + torso(b), Math.cos(ang) * reach + m.z());
            }
            default -> {}
        }
        bd.anchor = a;
        bd.speed = m.speed();
        bd.lastMoveAt = mc.level == null ? 0 : mc.level.getGameTime();
    }

    /** Onde o jogador deste papel esta agora pela cena (o proprio corpo, ou a marca simulada do colega). */
    private static Vec3 placeOf(int role) {
        Body bd = S.body(role);
        if (bd == null) return null;
        Minecraft mc = Minecraft.getInstance();
        if (role == S.myRole && !S.watching && mc.player != null) return mc.player.position();
        if (bd.pos != null) return bd.pos;
        Entity e = S.player(role);
        return e == null ? null : e.position();
    }

    /**
     * Entre as teclas ninguem fica parado como estatua: depois de um tempo sem ordem do roteiro, o corpo
     * circula devagar em volta do lugar, sobe e desce no ar (guarda de luta). Perto do chefe o giro e menor.
     */
    private static Vec3 sway(Body bd, long now) {
        if (S.variant != 0) return Vec3.ZERO;
        var _k = S.beat().kind;
        if (_k != com.dmzkicontrol.encounter.EncScript.Kind.PROMPT && _k != com.dmzkicontrol.encounter.EncScript.Kind.CINE) return Vec3.ZERO;
        double k = Mth.clamp((now - bd.lastMoveAt - 14) / 20.0, 0, 1);
        if (k <= 0) return Vec3.ZERO;
        Entity b = S.boss();
        Vec3 bl = b != null ? S.local(b.position()) : new Vec3(0, S.phase.lift, 0);
        double dist = Math.hypot(bd.anchor.x - bl.x, bd.anchor.z - bl.z);
        double amp = k * Mth.clamp((dist - 1.2) / 2.5, 0.3, 1.0);
        double ph = now * 0.07 + bd.role * 1.7;
        double up = S.phase.lift > 0.5 ? Math.sin(ph * 1.6) * 0.25 : 0;
        return new Vec3(Math.sin(ph) * 0.9 * amp, up * k, (1 - Math.cos(ph * 0.5)) * 0.25 * amp);
    }

    /** Quanto este corpo anda neste tick, de "from" ate a marca do roteiro. */
    private static Vec3 step(Body bd, Vec3 from, long now) {
        if (EncHud.hitstop(0)) return Vec3.ZERO; // hitstop: o corpo para junto com o quadro
        if (bd.slideStart >= 0) {
            bd.slideTick++;
            if (bd.slideTick >= bd.slideDur) {
                bd.slideStart = -1;
            } else {
                double t = bd.slideTick / (double) bd.slideDur;
                double ease = 1 - (1 - t) * (1 - t);
                Vec3 at = bd.slideFrom.add(bd.slideDir.scale(1.5 * ease));
                if (bd.slideTick % 2 == 0) {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.level != null) {
                        Vec3 w = S.world(at.x, at.y, at.z);
                        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(w.x, w.y - 0.3, w.z);
                        var state = mc.level.getBlockState(pos);
                        if (!state.isAir()) {
                            mc.level.addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state),
                                    w.x + (Math.random() - 0.5) * 0.6, w.y + 0.1, w.z + (Math.random() - 0.5) * 0.6, 0, 0.1, 0);
                        }
                    }
                }
                return S.world(at.x, at.y, at.z).subtract(from);
            }
        }

        if (bd.flingStart >= 0) {
            if (bd.flingTick >= bd.flingDur) {
                bd.flingStart = -1;
            } else {
                bd.flingTick++;
                double u = bd.flingTick / (double) bd.flingDur;
                double K = 1.4;
                double s = (1 - Math.exp(-K * u)) / (1 - Math.exp(-K));
                double y = bd.flingGround
                        ? bd.flingFrom.y + (bd.flingTo.y - bd.flingFrom.y) * s * s
                        : bd.flingFrom.y + (bd.flingTo.y - bd.flingFrom.y) * s;
                y += bd.flingArc * 4 * s * (1 - s);
                Vec3 at = new Vec3(Mth.lerp(s, bd.flingFrom.x, bd.flingTo.x), y, Mth.lerp(s, bd.flingFrom.z, bd.flingTo.z));
                if (bd.flingTick >= bd.flingDur) {
                    onFlightLanding(bd, at);
                    bd.flingStart = -1;
                }
                return S.world(at.x, at.y, at.z).subtract(from);
            }
        }

        if (bd.swingStart >= 0) {
            bd.swingTick++;
            double u = Mth.clamp(bd.swingTick / (double) bd.swingDur, 0, 1);
            Entity b = S.boss();
            Vec3 bl = b != null ? S.local(b.position()) : new Vec3(0, S.phase.lift, 0);
            double hand = b != null ? b.getBbHeight() * 0.55 : 1.2;
            double ang = bd.swingAng0 + Math.PI * 2 * bd.swingTurns * (u * u);
            Vec3 at = new Vec3(bl.x + Math.sin(ang) * bd.swingR, bl.y + hand, bl.z + Math.cos(ang) * bd.swingR);
            bd.anchor = at;
            if (u >= 1) bd.swingStart = -1;
            return S.world(at.x, at.y, at.z).subtract(from);
        }
        Vec3 at = bd.anchor.add(sway(bd, now));
        Vec3 d = S.world(at.x, at.y, at.z).subtract(from);
        Vec3 v;
        if (bd.speed < 0) {
            double st = -bd.speed;
            v = d.length() <= st ? d : d.normalize().scale(st);
        } else {
            v = d.scale(Math.min(1f, bd.speed));
        }
        if (v.length() > 3.0) v = v.normalize().scale(3.0);
        return v;
    }

    private static void onFlightLanding(Body bd, Vec3 localAt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 w = S.world(localAt.x, localAt.y, localAt.z);
        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(w.x, w.y - 0.2, w.z);
        var state = mc.level.getBlockState(pos);
        if (!state.isAir()) {
            mc.level.playLocalSound(w.x, w.y, w.z, state.getSoundType().getBreakSound(), SoundSource.PLAYERS, 0.8f, 0.9f, false);
            for (int i = 0; i < 12; i++) {
                double ang = i * Math.PI * 2 / 12;
                double px = w.x + Math.cos(ang) * 1.5;
                double pz = w.z + Math.sin(ang) * 1.5;
                mc.level.addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state),
                        px, w.y + 0.2, pz, 0, 0.2, 0);
            }
        }
        for (int i = 0; i < 6; i++) {
            mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    w.x + (Math.random() - 0.5) * 2, w.y + 0.3 + Math.random() * 0.5, w.z + (Math.random() - 0.5) * 2,
                    0, 0.05 + Math.random() * 0.05, 0);
        }
        if (bd.flingGround) {
            Vec3 dirLocal = new Vec3(bd.flingTo.x - bd.flingFrom.x, 0, bd.flingTo.z - bd.flingFrom.z);
            if (dirLocal.lengthSqr() > 0.1) {
                dirLocal = dirLocal.normalize();
                bd.slideStart = 1L;
                bd.slideTick = 0;
                bd.slideDur = 5;
                bd.slideFrom = bd.flingTo;
                bd.slideDir = dirLocal;
                bd.anchor = bd.flingTo.add(dirLocal.scale(1.5));
            }
        }
    }

    /**
     * Tick do proprio jogador, logo antes do corpo andar (LivingTickEvent, depois de tudo do DMZ): o movimento
     * e so o do roteiro, sem colisao (parede ou pilar nao segura ninguem fora da marca), sem voo nem tecla.
     */
    public static void onLocalTick(LocalPlayer lp) {
        if (!active() || S.watching || lp.level() == null) return;
        Body bd = S.me();
        if (bd == null || bd.anchor == null || Minecraft.getInstance().isPaused()) return;
        lp.noPhysics = true;
        lp.setDeltaMovement(step(bd, lp.position(), lp.level().getGameTime()));
        lp.fallDistance = 0;
        lp.setSprinting(false);
        faceBoss(lp);
    }

    /** Colegas direto na marca do roteiro, todo tick (a rede so traz a posicao atrasada). */
    private static void placeOthers(Minecraft mc) {
        if (S.myRole < 0 || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        Entity b = S.boss();
        for (Body bd : S.bodies) {
            if (bd.role == S.myRole && !S.watching) continue;
            Entity e = S.player(bd.role);
            if (!(e instanceof AbstractClientPlayer p) || p == mc.player || bd.anchor == null) {
                bd.pos = null;
                continue;
            }
            if (bd.pos == null || bd.pos.distanceToSqr(p.position()) > 40 * 40) bd.pos = p.position();
            bd.pos = bd.pos.add(step(bd, bd.pos, now));
            p.setPos(bd.pos.x, bd.pos.y, bd.pos.z);
            p.setDeltaMovement(Vec3.ZERO);
            if (b != null) {
                Vec3 d = b.position().add(0, b.getBbHeight() * 0.7, 0).subtract(p.getEyePosition());
                float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
                float pitch = (float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
                p.setYRot(yaw);
                p.setXRot(pitch);
                p.yHeadRot = yaw;
                p.yBodyRot = yaw;
            }
        }
    }

    /** O personagem sempre encara o chefe (durante a cena o mouse nao gira o corpo). */
    /** Chefes maiores que o Cell (hitbox 0.8) ficam proporcionalmente mais longe. */
    /**
     * Distancia de golpe centro a centro: a medida do roteiro foi feita num chefe da largura do jogador (0,6);
     * no chefe mais largo soma a meia largura a mais (multiplicar mandava o soco no gigante para 12 blocos).
     */
    private static double reach(double x, Entity b) {
        return b == null ? x : x + Math.max(0, (b.getBbWidth() - 0.6) * 0.5);
    }

    /** No gigante o golpe sobe ate o tronco dele (o jogador batia no tornozelo). */
    private static double torso(Entity b) {
        if (b == null || b.getBbHeight() <= 3.2) return 0;
        return Math.min(b.getBbHeight() * 0.5 - 1.0, 6.0);
    }

    private static double bossScale(Entity b) {
        return b == null ? 1.0 : Math.max(1.0, b.getBbWidth() / 0.8);
    }

    private static double scanGround(State s, double x, double y, double z, double maxDrop) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return Double.NEGATIVE_INFINITY;
        Vec3 w = s.world(x, y, z);
        int bx = Mth.floor(w.x);
        int bz = Mth.floor(w.z);
        int startY = Mth.floor(w.y) + 2;
        int endY = Mth.floor(w.y - maxDrop - 2);
        for (int by = startY; by >= endY; by--) {
            if (by < mc.level.getMinBuildHeight()) break;
            net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(bx, by, bz);
            var shape = mc.level.getBlockState(pos).getCollisionShape(mc.level, pos);
            if (!shape.isEmpty()) return (by + 1.0) - s.origin.y;
        }
        return Double.NEGATIVE_INFINITY;
    }

    public static void faceBoss(LocalPlayer lp) {
        if (!active()) return;
        Entity b = S.boss();
        Vec3 target = b != null ? b.position().add(0, b.getBbHeight() * 0.7, 0) : S.world(0, 1.5, 0);
        Vec3 d = target.subtract(lp.getEyePosition());
        double h = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) (-Mth.atan2(d.y, h) * Mth.RAD_TO_DEG);
        lp.setYRot(yaw);
        lp.yRotO = yaw;
        lp.setXRot(pitch);
        lp.xRotO = pitch;
        lp.yHeadRot = yaw;
        lp.yBodyRot = yaw;
    }

    public static void renderTickLock() {
        Minecraft mc = Minecraft.getInstance();
        if (active() && mc.player != null) faceBoss(mc.player);
    }

    /** Quanto antes da deixa o lado do chefe se denuncia (estalo na borda da tela e no som). */
    public static final int SENSE_HINT = 10;

    /**
     * Aviso do Sentir o ki com o ping de quem joga: o chefe que reaparece vem do servidor e chega atrasado na tela,
     * entao o estalo vem antes (ate 6 ticks a mais).
     */
    public static int senseHint() {
        try {
            Minecraft mc = Minecraft.getInstance();
            var info = mc.getConnection() == null || mc.player == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
            return SENSE_HINT + (info == null ? 0 : Math.min(6, Math.max(0, info.getLatency()) / 50));
        } catch (Throwable t) {
            return SENSE_HINT;
        }
    }

    /**
     * Estalo da tecla aparecendo, um por tipo: golpe agudo e seco, desvio de lado mais grave, cima e baixo no meio,
     * salto com o bumbo (da para saber o que vem sem olhar).
     */
    private static void keySound(Minecraft mc, Key k) {
        if (mc.player == null) return;
        switch (k == null ? Key.ATTACK : k) {
            case ATTACK -> mc.player.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.4f, 1.8f);
            case LEFT, RIGHT, DODGE -> mc.player.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.4f, 1.15f);
            case UP, DOWN -> mc.player.playSound(SoundEvents.NOTE_BLOCK_SNARE.value(), 0.3f, 1.5f);
            case JUMP -> mc.player.playSound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.45f, 1.2f);
        }
    }

    private static void senseSound(Cue c) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        double[] o = EncScript.senseOffset(need(c));
        Vec3 p = mc.player.position().add(S.dir(o[0] * 1.6, o[1], o[2]));
        try {
            SoundEvent ev = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("dragonminez:zanzoken"));
            if (ev != null) mc.level.playLocalSound(p.x, p.y + 1, p.z, ev, SoundSource.PLAYERS, 0.9f, 1.6f, false);
        } catch (Exception ignored) {
        }
        mc.level.playLocalSound(p.x, p.y + 1, p.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.7f, false);
    }

    // ------------------------------------------------------------------ utilidades

    public static void playAt(Entity e, String id, float vol, float pitch) {
        try {
            SoundEvent ev = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(id));
            if (ev != null) e.level().playLocalSound(e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), ev, SoundSource.PLAYERS, vol, pitch, false);
            // camada nossa por cima do som do DMZ (soco com peso, estrondo, vento do zanzoken)
            String layer = layerFor(id);
            if (layer != null) {
                SoundEvent ours = SoundEvent.createVariableRangeEvent(new ResourceLocation("dmzkicontrol", layer));
                e.level().playLocalSound(e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), ours, SoundSource.PLAYERS,
                        Math.min(1.2f, vol), Mth.clamp(pitch, 0.8f, 1.2f), false);
            }
        } catch (Exception ignored) {
        }
    }

    private static String layerFor(String id) {
        if (id == null || !id.startsWith("dragonminez:")) return null;
        String p = id.substring(12);
        if (p.startsWith("critic_punch")) return "enc.heavy";
        if (p.startsWith("punch")) return "enc.hit";
        if (p.equals("zanzoken")) return "enc.vanish";
        if (p.equals("ki_explosion_impact")) return "enc.boom";
        return null;
    }

    private static final Map<String, KeyMapping> DMZ_KEYS = new HashMap<>();

    /** Tecla do DMZ pelo nome (ex.: "key.dragonminez.action_key"), para mostrar e ler. */
    public static KeyMapping dmzKey(String name) {
        return DMZ_KEYS.computeIfAbsent(name, k -> {
            for (KeyMapping km : Minecraft.getInstance().options.keyMappings) if (km.getName().equals(k)) return km;
            return null;
        });
    }

    public static Entity bossEntity() {
        return S == null ? null : S.boss();
    }

    public static float bossHeight() {
        Entity b = bossEntity();
        return b instanceof LivingEntity le ? le.getBbHeight() : 2f;
    }
}
