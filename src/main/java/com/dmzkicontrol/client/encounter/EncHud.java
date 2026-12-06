package com.dmzkicontrol.client.encounter;

import com.dmzkicontrol.client.DmzStyle;
import com.dmzkicontrol.client.scene.SceneOverlay;
import com.dmzkicontrol.encounter.EncScript;
import com.dmzkicontrol.encounter.EncScript.Beat;
import com.dmzkicontrol.encounter.EncScript.Cue;
import com.dmzkicontrol.encounter.EncScript.Key;
import com.dmzkicontrol.encounter.EncScript.Kind;
import com.dmzkicontrol.encounter.EncounterDirector;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tela da luta: faixas de cinema, titulo da fase, falas, deixas de botao com o anel que fecha, carimbos de acerto,
 * painel do grupo (1 a 4), cabo de guerra, janela de transformacao, onomatopeias e os impact frames
 * (tela invertida, quadro preto com linhas de impacto, clarao) mais o tremor da camera.
 */
public final class EncHud implements IGuiOverlay {
    public static final EncHud INSTANCE = new EncHud();
    /** Cor de cada jogador (laranja, azul, verde, roxo). */
    public static final int[] ROLE_COLORS = {0xFF9A2E, 0x3FA9FF, 0x58E07A, 0xC77DFF};
    private static final int GOLD = 0xFFD54A, RED = 0xFF4A4A, GREEN = 0x6CFF8A, BOSS_TEXT = 0xE88BFF;

    private record Line(Component text, boolean boss, Component name, double at) {}

    private record Sfx(String txt, float x, float y, float tilt, double at, int color) {}

    private record Stamp(Component text, int color, double at, float x, float y, float scale) {}

    private static final List<Line> LINES = new ArrayList<>();
    private static final List<Sfx> SFX = new ArrayList<>();
    private static final List<Stamp> STAMPS = new ArrayList<>();

    /** Estouro na tecla respondida: anel que abre, raios e (no erro) a tecla tremendo. */
    private record Pop(float x, float y, float scale, byte res, double at, int seed) {}

    private static final List<Pop> POPS = new ArrayList<>();
    /** Onde cada deixa foi desenhada no ultimo quadro (x, y, escala): o estouro sai dali. */
    private static final Map<Integer, float[]> CUE_POS = new HashMap<>();
    /** Acertos seguidos na luta inteira (passa pelas fases); erro zera. */
    private static int streak, streakFight = -1;
    private static double streakAt = -100, breakAt = -100;
    private static int brokenAt;
    private static int impactLevel;
    /** Quando foi o ultimo quadro de impacto completo (invertido/preto). */
    private static double bigFrameAt = -1000;
    private static double impactAt = -100;
    private static float shakeAmp;
    private static double shakeAt;
    private static double punchAt = -100;
    private static double hurtAt = -100;
    private static double phaseAt = -100;
    private static double mashPulse = -100;
    private static final Random R = new Random();

    private EncHud() {}

    private static double now(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime() + partial;
    }

    // ------------------------------------------------------------------ gatilhos

    public static void reset() {
        moodFrom = moodUntil = -1;
        darkFrom = darkUntil = -1;
        whiteFrom = whiteUntil = -1;
        LINES.clear();
        SFX.clear();
        STAMPS.clear();
        POPS.clear();
        CUE_POS.clear();
        impactLevel = 0;
        bigFrameAt = -1000;
        shownHp = -1;
        trailHp = -1;
        shakeAmp = 0;
    }

    public static void onPhaseStart(EncClient.State s) {
        reset();
        phaseAt = now(0);
    }

    public static void subtitle(EncClient.State s, String key, boolean boss, Component name) {
        // sem falas na tela (pedido do jogador): a cena conta tudo com camera, pose e efeito
        if (true) return;
        LINES.add(new Line(Component.translatable(key), boss, name, now(0)));
        while (LINES.size() > 2) LINES.remove(0);
    }

    public static void sfx(String txt) {
        // sem onomatopeias escritas (nem japonesas, nem traduzidas)
        if (true) return;
        float[][] spots = {{0.24f, 0.30f}, {0.74f, 0.26f}, {0.30f, 0.62f}, {0.70f, 0.58f}, {0.5f, 0.22f}};
        float[] p = spots[R.nextInt(spots.length)];
        SFX.add(new Sfx(txt, p[0], p[1], (R.nextFloat() - 0.5f) * 24f, now(0), R.nextBoolean() ? 0xFFFFFF : 0xFFE27A));
        while (SFX.size() > 4) SFX.remove(0);
    }

    public static void impact(int level) {
        if (level >= impactLevel || now(0) - impactAt > 6) {
            impactLevel = level;
            impactAt = now(0);
        }
        punchAt = now(0);
        shake(level * 1.4f);
    }

    public static void shake(float amp) {
        double since = now(0) - shakeAt;
        // o que ainda sobra do tremor (mesma queda quadratica do shakeOffset): um tremor fraco no meio de um forte
        // nao pode fazer a tela voltar a tremer mais
        double u = Math.max(0, 1 - since / 12.0);
        float left = shakeAmp * (float) (u * u);
        shakeAmp = Math.max(left, amp);
        shakeAt = now(0);
    }

    private static double moodFrom = -1, moodUntil = -1;
    private static int moodColor = 0xFFC040;

    /**
     * Carga de um ataque grande (Kamehameha, Galick Gun, Death Ball, Makankosappo): como no anime, o cenario
     * escurece e a borda da tela brilha na cor do ki enquanto dura.
     */
    public static void mood(int ticks, int color) {
        double n = now(0);
        if (n > moodUntil) moodFrom = n;
        moodUntil = Math.max(moodUntil, n + ticks);
        moodColor = color;
    }

    private static double darkFrom = -1, darkUntil = -1;

    /** O lugar fica escuro (o planeta do Yakon): so quem brilha aparece. */
    public static void dark(int ticks) {
        darkFrom = now(0);
        darkUntil = darkFrom + ticks;
    }

    private static double whiteFrom = -1, whiteUntil = -1;

    /** Clarao que cobre a tela inteira (a Explosao Final, o Cell explodindo): sobe em 4 ticks e some devagar. */
    public static void white(int ticks) {
        whiteFrom = now(0);
        whiteUntil = whiteFrom + ticks;
    }

    public static void hurtFlash() {
        hurtAt = now(0);
    }

    public static void onMash() {
        mashPulse = now(0);
    }

    public static void onLocalAnswer(EncClient.State s, Cue c, byte res) {
        Component txt = switch (res) {
            case EncounterDirector.RES_PERFECT -> Component.translatable("enc.dmzkicontrol.perfect");
            case EncounterDirector.RES_HIT -> Component.translatable("enc.dmzkicontrol.good");
            default -> Component.translatable("enc.dmzkicontrol.miss");
        };
        int col = res == EncounterDirector.RES_PERFECT ? GOLD : res == EncounterDirector.RES_HIT ? GREEN : RED;
        // pequeno, embaixo da tecla: nao cobre a luta
        STAMPS.add(new Stamp(txt, col, now(0), 0.5f, 0.78f, res == EncounterDirector.RES_PERFECT ? 1.35f : 1.1f));
        if (res == EncounterDirector.RES_PERFECT) punchAt = now(0);
        float[] at = CUE_POS.get(c.index);
        if (at != null) POPS.add(new Pop(at[0], at[1], at[2], res, now(0), R.nextInt(1000)));
        while (POPS.size() > 6) POPS.remove(0);
        if (streakFight != s.id) { streakFight = s.id; streak = 0; }
        if (res >= EncounterDirector.RES_HIT) {
            streak++;
            streakAt = now(0);
        } else {
            if (streak >= 3) { breakAt = now(0); brokenAt = streak; }
            streak = 0;
        }
    }

    public static void onCueResult(EncClient.State s, Cue c, byte[] res, byte sync) {
        if (c.mode == EncScript.Mode.ALL && s.n() > 1) {
            if (sync == 2) STAMPS.add(new Stamp(Component.translatable("enc.dmzkicontrol.sync", s.n()), GOLD, now(0), 0.5f, 0.36f, 2.6f));
            else if (sync == 1) STAMPS.add(new Stamp(Component.translatable("enc.dmzkicontrol.partial"), 0xFFA040, now(0), 0.5f, 0.36f, 1.8f));
        }
        while (STAMPS.size() > 5) STAMPS.remove(0);
    }

    public static void onCharged(EncClient.State s, int role, byte kind) {
        Component name = EncClient.nameOf(role);
        STAMPS.add(new Stamp(Component.translatable(kind == 1 ? "enc.dmzkicontrol.transformed" : "enc.dmzkicontrol.powered", name),
                kind == 1 ? GOLD : 0x8FE3FF, now(0), 0.5f, 0.30f + 0.06f * role, 1.5f));
        if (role == s.myRole) impact(2);
    }

    public static void tick(EncClient.State s) {
        double t = now(0);
        LINES.removeIf(l -> t - l.at > 80);
        SFX.removeIf(x -> t - x.at > 26);
        STAMPS.removeIf(x -> t - x.at > 22);
        POPS.removeIf(x -> t - x.at > 14);
    }

    /** Acertos seguidos agora (o som do acerto sobe com eles). */
    public static int streak() {
        return streak;
    }

    // ------------------------------------------------------------------ tremor / zoom

    public static float[] shakeOffset(float partial) {
        double since = now(partial) - shakeAt;
        // tranco forte no contato que some rapido (queda quadratica), em vez de um tremor que se arrasta
        double u = Math.max(0, 1 - since / 12.0);
        // teto de 2,2 graus: tremor maior que isso tirava o alvo da tela e enjoava; o giro (roll) e mais leve
        float k = Math.min(2.2f, shakeAmp * (float) (u * u) * 1.25f);
        if (k <= 0.01f) return new float[]{0, 0, 0};
        double t = now(partial);
        return new float[]{(float) (Math.sin(t * 9.7) * k), (float) (Math.cos(t * 8.3) * k * 0.8), (float) (Math.sin(t * 6.1) * k * 0.3)};
    }

    /** Congela a camera logo depois de um impacto (1,5 a 4 ticks, conforme a forca). */
    public static boolean hitstop(float partial) {
        double since = now(partial) - impactAt;
        // como no anime: tudo para no contato - leve 2 ticks, forte 4 (~0,2 s), finalizacao 6
        return impactLevel >= 1 && since >= 0 && since < stopTicks(impactLevel);
    }

    /** Quanto dura o congelamento de um impacto deste nivel (ticks). O servidor usa o mesmo numero. */
    public static int stopTicks(int level) {
        return com.dmzkicontrol.encounter.EncScript.stopTicks(level);
    }

    /** Tranco de inclinacao (camera "torta" estilo FighterZ) que volta sozinho depois do impacto. */
    public static float rollKick(float partial) {
        double since = now(partial) - punchAt;
        if (since < 0 || since > 10) return 0f;
        double u = since / 10.0;
        float side = ((int) punchAt & 1) == 0 ? 1f : -1f;
        return (float) (side * (2.0 + 2.0 * impactLevel) * Math.pow(1 - u, 2));
    }

    public static float fovPunch(float partial) {
        double since = now(partial) - punchAt;
        if (since < 0 || since > 8) return 1f;
        double u = since / 8.0;
        return (float) (1.0 - 0.10 * Math.sin(u * Math.PI) * (1 - u));
    }

    // ------------------------------------------------------------------ desenho

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partial, int w, int h) {
        EncClient.State s = EncClient.state();
        if (s == null || !s.participant()) return;
        double now = now(partial);
        double t = s.time(partial);
        Beat beat = s.beat();

        // escurecer / vinheta da janela de transformacao
        if (beat.kind == Kind.CHARGE && s.variant == 0) {
            float k = (float) Math.min(1, Math.min(t / 10.0, (beat.len - t) / 10.0));
            g.fill(0, 0, w, h, DmzStyle.argb(0.22f * k, 0x000010));
            SceneOverlay.vignette(g, w, h, 0xFFC040, 0.55f * k);
        }
        // carga de ataque grande: cenario escuro e borda na cor do ki
        if (moodUntil > now) {
            float k = (float) Math.min(1, Math.min((now - moodFrom) / 8.0, (moodUntil - now) / 8.0));
            if (k > 0) {
                g.fill(0, 0, w, h, DmzStyle.argb(0.30f * k, 0x05040C));
                SceneOverlay.vignette(g, w, h, moodColor, 0.45f * k);
            }
        }
        if (darkUntil > now) {
            float k = (float) Math.min(1, Math.min((now - darkFrom) / 10.0, (darkUntil - now) / 10.0));
            if (k > 0) {
                g.fill(0, 0, w, h, DmzStyle.argb(0.62f * k, 0x020208));
                SceneOverlay.vignette(g, w, h, 0x000000, 0.8f * k);
            }
        }
        if (whiteUntil > now) {
            double u = now - whiteFrom, left = whiteUntil - now;
            float k = (float) Math.min(1, Math.min(u / 4.0, left / Math.max(1, (whiteUntil - whiteFrom) * 0.6)));
            if (k > 0) g.fill(0, 0, w, h, DmzStyle.argb(0.96f * k, 0xFFFBEF));
        }
        // dano tomado: borda vermelha
        double hs = now - hurtAt;
        if (hs >= 0 && hs < 12) SceneOverlay.vignette(g, w, h, 0xFF0000, (float) (0.9 * (1 - hs / 12.0)));

        // faixas de cinema
        float bars = (float) Math.min(1, s.phaseTime(partial) / 8.0);
        int barH = Math.round(h * 0.10f * bars);
        g.fill(0, 0, w, barH, 0xFF000000);
        g.fill(0, h - barH, w, h, 0xFF000000);

        if (com.dmzkicontrol.client.hud.FightHud.enabled() && s.boss() instanceof net.minecraft.world.entity.LivingEntity lb) {
            // HUD de luta: as duas molduras logo abaixo da faixa de cinema, com as marcas das fases na vida do chefe
            java.util.List<Float> mk = new java.util.ArrayList<>();
            for (var ph : s.script.phases) if (!ph.chained && ph.at > 0 && ph.at < 1) mk.add(ph.at);
            float[] marks = new float[mk.size()];
            for (int i = 0; i < marks.length; i++) marks[i] = mk.get(i);
            com.dmzkicontrol.client.hud.FightHud.draw(g, partial, w, barH + 4, lb, marks);
        } else bossBar(g, s, partial, w, barH);

        // titulo da fase
        double ps = now - phaseAt;
        if (ps >= 0 && ps < 70 && s.phase.title != null) {
            float a = (float) Math.min(1, Math.min(ps / 6.0, (70 - ps) / 10.0));
            float slide = (float) Math.max(0, 1 - ps / 8.0) * 40f;
            // o titulo cabe na tela (antes ia a 3x e cortava em janela pequena)
            Component title = Component.translatable(s.phase.title);
            float ts = Math.min(2.0f, w * 0.7f / Math.max(1, Minecraft.getInstance().font.width(title)));
            DmzStyle.text(g, title, w / 2f - slide, h * 0.40f, ts, 0.5f, GOLD, a);
            // "fase X de N" so quando as fases sao cenas separadas (a finalizacao encadeada e uma cena so)
            boolean chain = false;
            for (var ph : s.script.phases) if (ph.chained) chain = true;
            if (!chain) DmzStyle.text(g, Component.translatable("enc.dmzkicontrol.phase", s.phaseIdx + 1, s.script.phases.size()),
                    w / 2f + slide, h * 0.40f + 10 * ts + 6, 0.85f, 0.5f, 0xFFFFFF, a * 0.85f);
        }
        // legenda da cena (o que fazer)
        if (beat.caption != null && barH > 6 && !EncClient.demo()) {
            float a = (float) Math.min(1, t / 6.0);
            DmzStyle.text(g, Component.translatable(beat.caption), w / 2f, barH / 2f - 4, 1.1f, 0.5f, GOLD, a);
        }

        if (!EncClient.demo()) switch (beat.kind) {
            case PROMPT -> { if (s.variant == 0) prompts(g, s, beat, t, w, h); }
            case MASH -> { if (s.variant == 0) mash(g, s, beat, t, w, h); }
            case CHARGE -> { if (s.variant == 0) charge(g, s, beat, t, w, h); }
            default -> {}
        }
        if (!EncClient.demo()) {
            for (Pop p : POPS) pop(g, p, now);
            streakMeter(g, s, now, w, h);
        }
        if (s.n() > 1) party(g, s, beat, t, w, barH);

        // falas
        float ly = h - barH / 2f - 4;
        for (int i = LINES.size() - 1; i >= 0; i--) {
            Line l = LINES.get(i);
            double age = now - l.at;
            float a = (float) Math.min(1, Math.min(age / 4.0, (80 - age) / 12.0));
            Component c = l.boss ? Component.empty().append(l.name).append(": ").append(l.text) : l.text;
            DmzStyle.text(g, c, w / 2f, ly, l.boss ? 1.1f : 1.4f, 0.5f, l.boss ? BOSS_TEXT : 0xFFFFFF, a);
            ly -= 14;
        }
        // onomatopeias
        for (Sfx x : SFX) SceneOverlay.big(g, x.txt, w * x.x, h * x.y, 3.2f, x.tilt, (float) (now - x.at), 26, x.color);
        // carimbos
        if (!EncClient.demo()) for (Stamp st : STAMPS) {
            double age = now - st.at;
            float pop = (float) (1 + 0.6 * Math.max(0, 1 - age / 4.0));
            float a = (float) Math.min(1, (22 - age) / 8.0);
            DmzStyle.text(g, st.text, w * st.x, h * st.y - (float) age * 0.6f, st.scale * pop, 0.5f, st.color, a);
        }
        impactFrames(g, now, w, h);
    }

    // ------------------------------------------------------------------ barra de vida do chefe

    private static float shownHp = -1, trailHp = -1;
    private static double trailAt;

    /**
     * Vida do chefe em destaque, logo abaixo da faixa de cinema: nome, barra grossa com a parte perdida
     * descendo devagar em vermelho, e marcas nos pontos em que a luta muda de fase.
     */
    private static void bossBar(GuiGraphics g, EncClient.State s, float partial, int w, int barH) {
        net.minecraft.world.entity.Entity e = s.boss();
        if (!(e instanceof net.minecraft.world.entity.LivingEntity boss) || boss.getMaxHealth() <= 0) return;
        float hp = Mth.clamp(boss.getHealth() / boss.getMaxHealth(), 0, 1);
        double now = now(partial);
        if (shownHp < 0) { shownHp = hp; trailHp = hp; }
        if (hp < shownHp - 1e-4) trailAt = now;
        shownHp += (hp - shownHp) * 0.5f;
        // o pedaco perdido espera um instante e desce
        if (now - trailAt > 12) trailHp += (shownHp - trailHp) * 0.12f;
        if (trailHp < shownHp) trailHp = shownHp;

        float bw = Math.min(w * 0.52f, 420f), bh = 9f;
        float x0 = (w - bw) / 2f, y0 = barH + 16f;
        // nome
        DmzStyle.text(g, boss.getDisplayName(), x0, y0 - 11, 1.15f, 0f, 0xFFFFFF, 1f);
        DmzStyle.text(g, Component.literal(Math.round(hp * 100) + "%"), x0 + bw, y0 - 11, 1.0f, 1f, GOLD, 1f);
        int ix0 = Math.round(x0), iy0 = Math.round(y0), ix1 = Math.round(x0 + bw), iy1 = Math.round(y0 + bh);
        // moldura e fundo
        g.fill(ix0 - 2, iy0 - 2, ix1 + 2, iy1 + 2, 0xE0000000);
        g.fill(ix0 - 1, iy0 - 1, ix1 + 1, iy1 + 1, 0xFF8C6A1E);
        g.fill(ix0, iy0, ix1, iy1, 0xFF1A0E0E);
        // perdido agora (vermelho) e vida (amarelo para laranja, como no anime)
        int xt = ix0 + Math.round(bw * trailHp), xh = ix0 + Math.round(bw * shownHp);
        g.fill(xh, iy0, xt, iy1, 0xFFE03A2E);
        int top = hp > 0.5f ? 0xFFFFE15A : hp > 0.2f ? 0xFFFFA43A : 0xFFFF5A3A;
        int bot = hp > 0.5f ? 0xFFE0A21E : hp > 0.2f ? 0xFFD8661A : 0xFFB8261A;
        g.fillGradient(ix0, iy0, xh, iy1, top, bot);
        g.fill(ix0, iy0, xh, iy0 + 2, 0x66FFFFFF);
        // marcas das fases (onde a luta vira cena de novo)
        for (var ph : s.script.phases) {
            if (ph.chained || ph.at <= 0 || ph.at >= 1) continue;
            int mx = ix0 + Math.round(bw * ph.at);
            g.fill(mx - 1, iy0 - 3, mx + 1, iy1 + 3, 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------------ deixas

    private static void prompts(GuiGraphics g, EncClient.State s, Beat beat, double t, int w, int h) {
        int slot = 0;
        for (Cue c : beat.cues) {
            if (!c.active(s.n())) continue;
            int win = EncClient.window(c);
            if (t < c.t - c.lead || t > c.t + win + 8) continue;
            boolean mine = c.involves(s.myRole, s.n());
            Byte answered = s.mine.get(c.index);
            if (mine && c.sense) {
                // sentir o ki: o estalo na borda do lado por onde ele vem, com a tecla ali mesmo
                Key side = EncClient.need(c);
                if (answered == null) senseEdge(g, side, t - (c.t - EncClient.senseHint()), w, h);
                if (t < c.t - EncClient.senseHint()) continue;
                if (answered != null && now(0) - s.mineAt.get(c.index) > 10) continue;
                float cx = side == Key.LEFT ? w * 0.12f : side == Key.RIGHT ? w * 0.88f : w * 0.5f;
                float cy = side == Key.UP ? h * 0.2f : h * 0.5f;
                drawCue(g, c, side, t, win, cx, cy, 0.9f, answered, ROLE_COLORS[s.myRole % 4]);
                continue;
            }
            if (mine && c.chain >= 0) {
                // combo em cadeia: as teclas todas em fila; a quebrada some
                if (EncClient.chainBroken(c)) continue;
                if (answered != null && now(0) - s.mineAt.get(c.index) > 10) continue;
                int len = 0;
                for (Cue d : beat.cues) if (d.chain == c.chain) len++;
                float cx = w / 2f + (c.chainPos - (len - 1) / 2f) * 50f, cy = h * 0.70f;
                boolean next = answered == null;
                for (Cue d : beat.cues) {
                    if (d.chain == c.chain && d.chainPos < c.chainPos && !s.mine.containsKey(d.index)) next = false;
                }
                drawCue(g, c, EncClient.need(c), t, win, cx, cy, next ? 1f : 0.8f, answered, ROLE_COLORS[s.myRole % 4]);
                continue;
            }
            if (mine) {
                if (answered != null && now(0) - s.mineAt.get(c.index) > 10) continue;
                float cx = w / 2f + slot * 60f, cy = h * 0.68f;
                // HUD de luta: a tecla vai para o anel no ponto do choque (entre voce e o chefe), deitado no chao
                float[] at = slot == 0 ? clashRing(g, s, c, t, win, answered, w, h) : null;
                if (at != null) {
                    cx = at[0];
                    cy = at[1];
                }
                drawCue(g, c, EncClient.need(c), t, win, cx, cy, 1f, answered, ROLE_COLORS[s.myRole % 4]);
                slot++;
            } else if (c.mode == EncScript.Mode.TURN) {
                // vez do colega: mostra pequeno, do lado dele
                int r = c.role(s.n());
                Byte res = s.results.containsKey(c.index) ? s.results.get(c.index)[r] : null;
                if (res != null && now(0) - s.resultAt.get(c.index) > 6) continue;
                float side = EncScript.laneX(r, s.n()) >= EncScript.laneX(s.myRole, s.n()) ? 1 : -1;
                float cx = w / 2f + side * w * 0.22f, cy = h * 0.64f;
                if (c.sense) continue;
                // cadeia do colega: so a tecla da vez (todas juntas ficariam umas em cima das outras)
                if (c.chain >= 0 && t < c.t - 12) continue;
                drawCue(g, c, EncClient.shownKey(c), t, win, cx, cy, 0.65f, res, ROLE_COLORS[r % 4]);
                DmzStyle.text(g, Component.translatable("enc.dmzkicontrol.turn_of", EncClient.nameOf(r)), cx, cy + 26, 0.8f, 0.5f, ROLE_COLORS[r % 4], 0.9f);
            }
        }
    }

    /**
     * Anel do QTE no chao do ponto do choque (60% do caminho ate o chefe, na altura dos pes): uma elipse deitada que
     * fecha conforme o instante chega, do branco para o dourado, e a tecla flutuando em cima. Volta onde a tecla
     * fica, ou null (anel desligado, chefe fora da tela): ai ela fica no meio, como antes.
     */
    private static float[] clashRing(GuiGraphics g, EncClient.State s, Cue c, double t, int win, Byte answered, int w, int h) {
        if (!com.dmzkicontrol.client.hud.FightHud.ringEnabled()) return null;
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.world.entity.Entity me = mc.player, boss = s.boss();
        if (me == null || boss == null) return null;
        float partial = mc.getFrameTime();
        net.minecraft.world.phys.Vec3 a = me.getPosition(partial), b = boss.getPosition(partial);
        net.minecraft.world.phys.Vec3 p = a.lerp(b, 0.6);
        double gy = Math.min(a.y, b.y) + 0.05;
        net.minecraft.world.phys.Vec3 ground = new net.minecraft.world.phys.Vec3(p.x, gy, p.z);
        float[] o = com.dmzkicontrol.client.hud.WorldScreen.project(ground);
        float[] ex = com.dmzkicontrol.client.hud.WorldScreen.project(ground.add(1.1, 0, 0));
        float[] ez = com.dmzkicontrol.client.hud.WorldScreen.project(ground.add(0, 0, 1.1));
        if (o == null || ex == null || ez == null) return null;
        if (o[0] < w * 0.08f || o[0] > w * 0.92f || o[1] < h * 0.15f || o[1] > h * 0.88f) return null;
        // eixos da elipse: o maior entre os dois vetores projetados vira o raio de lado, o menor o de profundidade
        float ax = ex[0] - o[0], ay = ex[1] - o[1], bx = ez[0] - o[0], by = ez[1] - o[1];
        float la = (float) Math.hypot(ax, ay), lb = (float) Math.hypot(bx, by);
        float rx = Mth.clamp(Math.max(la, lb), 18f, 70f);
        float ry = Mth.clamp(Math.abs(ax * by - ay * bx) / Math.max(1f, Math.max(la, lb)), 5f, rx);
        float ang = (float) (la >= lb ? Math.atan2(ay, ax) : Math.atan2(by, bx));
        double dt = c.t - t;
        float k = (float) Mth.clamp(dt / Math.max(1, c.lead), 0, 1);
        float appear = (float) Mth.clamp((t - (c.t - c.lead)) / 4.0, 0, 1);
        float fade = answered == null ? 1f : (float) Mth.clamp(1 - (now(0) - s.mineAt.getOrDefault(c.index, (long) now(0))) / 8.0, 0, 1);
        float al = appear * fade;
        boolean inWin = Math.abs(dt) <= win;
        int role = ROLE_COLORS[s.myRole % 4];
        // alvo parado e o anel que fecha (comeca 2,4x maior)
        com.dmzkicontrol.client.hud.FightHud.ellipse(g, o[0], o[1], rx, ry, ang, 2.5f, DmzStyle.argb(0.75f * al, GOLD), DmzStyle.argb(0.35f * al, role));
        float grow = 1 + 1.4f * k;
        int c0 = inWin ? GOLD : lerpColor(0xFFFFFF, 0xFFE9A0, 1 - k);
        com.dmzkicontrol.client.hud.FightHud.ellipse(g, o[0], o[1], rx * grow, ry * grow, ang, inWin ? 4f : 2.2f,
                DmzStyle.argb((inWin ? 1f : 0.7f) * al, c0), DmzStyle.argb(0.4f * al, role));
        if (answered != null && answered >= EncounterDirector.RES_HIT)
            com.dmzkicontrol.client.hud.FightHud.ellipse(g, o[0], o[1], rx * (1.2f + (1 - fade)), ry * (1.2f + (1 - fade)), ang, 3f,
                    DmzStyle.argb(0.8f * fade, answered >= EncounterDirector.RES_PERFECT ? GOLD : GREEN), DmzStyle.argb(0.3f * fade, 0xFFFFFF));
        // a tecla fica em cima do anel
        return new float[]{o[0], o[1] - ry - 26f};
    }

    /**
     * Estalo de ki na borda da tela: uma faixa de luz que pisca e cresce do lado por onde o chefe vai aparecer
     * (esquerda, direita ou em cima), mais forte no instante de apertar.
     */
    private static void senseEdge(GuiGraphics g, Key side, double age, int w, int h) {
        if (age < 0 || age > EncClient.senseHint() + 10) return;
        float k = (float) Mth.clamp(age / EncClient.senseHint(), 0, 1);
        float flick = (float) (0.75 + 0.25 * Math.sin(age * 3.1));
        float a = (0.25f + 0.6f * k) * flick * (float) Mth.clamp((EncClient.senseHint() + 10 - age) / 4.0, 0, 1);
        int depth = Math.round((side == Key.UP ? h : w) * (0.05f + 0.07f * k));
        int strips = 10;
        for (int i = 0; i < strips; i++) {
            float al = a * (1 - i / (float) strips);
            int c = DmzStyle.argb(al * al, 0xCFEFFF);
            int d0 = depth * i / strips, d1 = depth * (i + 1) / strips;
            switch (side) {
                case LEFT -> g.fill(d0, 0, d1, h, c);
                case RIGHT -> g.fill(w - d1, 0, w - d0, h, c);
                default -> g.fill(0, d0, w, d1, c);
            }
        }
        // risco claro no meio da borda, como o brilho do ki chegando
        int c = DmzStyle.argb(Math.min(1f, a * 1.3f), 0xFFFFFF);
        switch (side) {
            case LEFT -> g.fill(0, h / 2 - (int) (h * 0.18f * k), 3, h / 2 + (int) (h * 0.18f * k), c);
            case RIGHT -> g.fill(w - 3, h / 2 - (int) (h * 0.18f * k), w, h / 2 + (int) (h * 0.18f * k), c);
            default -> g.fill(w / 2 - (int) (w * 0.18f * k), 0, w / 2 + (int) (w * 0.18f * k), 3, c);
        }
    }

    private static void drawCue(GuiGraphics g, Cue c, Key key, double t, int win, float cx, float cy, float scale, Byte answered, int roleColor) {
        double dt = c.t - t;
        boolean inWin = Math.abs(dt) <= win;
        float base = 17f * scale;
        double born = t - (c.t - c.lead);
        float appear = (float) Mth.clamp(born / 4.0, 0, 1);
        // entra estalando: cresce um pouco alem e assenta, subindo de leve
        float pu = (float) Mth.clamp(born / 6.0, 0, 1);
        float popIn = 0.6f + 0.4f * pu + 0.12f * (float) Math.sin(pu * Math.PI);
        cy += (1 - appear) * 6;
        double age = 0;
        float fade = 1f;
        if (answered != null) {
            Long at = EncClient.state() == null ? null : EncClient.state().mineAt.get(c.index);
            age = at == null ? 0 : now(0) - at;
            fade = (float) Mth.clamp(1 - (age - 4) / 6.0, 0, 1);
            if (answered >= EncounterDirector.RES_HIT) popIn = (float) (1 + (answered >= EncounterDirector.RES_PERFECT ? 0.35 : 0.2) * Math.max(0, 1 - age / 5.0));
            else cx += (float) (Math.sin(age * 4.2) * 4 * Math.max(0, 1 - age / 8.0)) * scale;
        }
        float k1 = appear * fade;
        float b = base * popIn;
        CUE_POS.put(c.index, new float[]{cx, cy, scale});
        if (answered == null) {
            // alvo parado (onde o anel tem que chegar) e o anel que fecha, do branco para o dourado
            float k = (float) Mth.clamp(dt / c.lead, 0, 1);
            float near = 1 - k;
            ring(g, cx, cy, base * 1.18f, 1.2f * scale, DmzStyle.argb((0.25f + 0.45f * near) * appear, GOLD));
            float rr = base * (1.18f + 2.0f * k);
            int ringCol = DmzStyle.argb((inWin ? 0.95f : 0.55f + 0.3f * near) * appear, inWin ? GOLD : lerpColor(0xFFFFFF, 0xFFE9A0, near));
            ring(g, cx, cy, rr, (inWin ? 3.2f : 1.6f + 1.2f * near) * scale, ringCol);
            if (c.mode == EncScript.Mode.ALL) ring(g, cx, cy, rr + 5 * scale, 1.2f * scale, DmzStyle.argb(0.5f * appear, GOLD));
            // depois do instante certo: o que sobra da janela some num arco vermelho
            if (dt < 0 && -dt <= win) {
                float left = (float) (1 + dt / win);
                arc(g, cx, cy, base * 1.42f, 2.4f * scale, -90f, 360f * left, DmzStyle.argb(0.85f * appear, 0xFF7A3A));
            }
        }
        // tecla
        int fill = answered == null ? 0x1A1A2A : answered >= EncounterDirector.RES_PERFECT ? 0x5A4A14 : answered >= EncounterDirector.RES_HIT ? 0x2B5A2B : 0x5A1E1E;
        int rim = answered == null ? roleColor : answered >= EncounterDirector.RES_PERFECT ? GOLD : answered >= EncounterDirector.RES_HIT ? GREEN : RED;
        disc(g, cx, cy, b + 2 * scale, DmzStyle.argb(0.85f * k1, rim));
        disc(g, cx, cy, b, DmzStyle.argb(0.92f * k1, fill));
        if (inWin && answered == null) disc(g, cx, cy, b * 0.85f, DmzStyle.argb(0.25f * k1 * (float) (0.6 + 0.4 * Math.sin(t * 2.5)), GOLD));
        // brilho de cima (tecla com volume)
        disc(g, cx - b * 0.25f, cy - b * 0.3f, b * 0.35f, DmzStyle.argb(0.10f * k1, 0xFFFFFF));
        DmzStyle.text(g, Component.literal(glyph(key, c)), cx, cy - 5 * scale * 1.4f * popIn, 1.7f * scale * popIn, 0.5f, 0xFFFFFF, k1);
        DmzStyle.text(g, keyName(key), cx, cy + b + 5, 1.15f * scale, 0.5f, 0xFFFFFF, k1);
        if (c.mode == EncScript.Mode.ALL && scale >= 1f) {
            DmzStyle.text(g, Component.translatable("enc.dmzkicontrol.together"), cx, cy - base * 3.4f, 1.0f, 0.5f, GOLD, k1);
        }
    }

    /** Estouro na tecla: acerto abre um anel e solta raios (perfeito dourado, duplo); erro racha em vermelho. */
    private static void pop(GuiGraphics g, Pop p, double now) {
        double age = now - p.at;
        if (age < 0 || age > 14) return;
        float u = (float) (age / 14.0);
        float base = 17f * p.scale;
        boolean perfect = p.res >= EncounterDirector.RES_PERFECT, hit = p.res >= EncounterDirector.RES_HIT;
        int col = perfect ? GOLD : hit ? GREEN : RED;
        float a = (1 - u) * (1 - u);
        if (hit) {
            float ease = 1 - (1 - u) * (1 - u) * (1 - u);
            ring(g, p.x, p.y, base * (1.1f + 1.6f * ease), (perfect ? 4f : 2.6f) * (1 - u) * p.scale + 0.5f, DmzStyle.argb(0.9f * a, col));
            if (perfect) ring(g, p.x, p.y, base * (1.0f + 2.6f * ease), 1.5f * p.scale, DmzStyle.argb(0.6f * a, 0xFFFFFF));
            int rays = perfect ? 12 : 7;
            Random r = new Random(p.seed);
            for (int i = 0; i < rays; i++) {
                double ang = (i + r.nextFloat() * 0.6) * Math.PI * 2 / rays;
                float r0 = base * (1.2f + 1.4f * ease), r1 = r0 + base * (perfect ? 0.9f : 0.6f) * (1 - u);
                ray(g, p.x, p.y, (float) ang, r0, r1, (perfect ? 2.2f : 1.6f) * p.scale, DmzStyle.argb(a, i % 2 == 0 ? col : 0xFFFFFF));
            }
            if (perfect && age < 2) disc(g, p.x, p.y, base * 1.5f, DmzStyle.argb(0.45f * (float) (1 - age / 2), 0xFFFFFF));
        } else {
            // racha: tres riscos tortos saindo da tecla
            Random r = new Random(p.seed);
            for (int i = 0; i < 4; i++) {
                double ang = r.nextFloat() * Math.PI * 2;
                float len = base * (1.1f + 0.9f * Math.min(1, u * 4));
                ray(g, p.x, p.y, (float) ang, base * 0.6f, len, 1.6f * p.scale, DmzStyle.argb(0.9f * a, RED));
            }
        }
    }

    /** Acertos seguidos: numero do lado das teclas que cresce e muda de cor; ao errar cai e some. */
    private static void streakMeter(GuiGraphics g, EncClient.State s, double now, int w, int h) {
        float x = w * 0.5f + 118f, y = h * 0.66f;
        if (streak >= 3 && streakFight == s.id) {
            double age = now - streakAt;
            float pop = (float) (1 + 0.45 * Math.max(0, 1 - age / 5.0));
            int col = streak >= 15 ? 0x8FE3FF : streak >= 8 ? GOLD : 0xFFFFFF;
            if (streak >= 15) disc(g, x, y + 6, 20f * pop, DmzStyle.argb(0.18f + 0.08f * (float) Math.sin(now * 0.6), 0x8FE3FF));
            else if (streak >= 8) disc(g, x, y + 6, 17f * pop, DmzStyle.argb(0.16f, GOLD));
            DmzStyle.text(g, Component.literal("x" + streak), x, y, 2.0f * pop, 0.5f, col, 1f);
            DmzStyle.text(g, Component.translatable("enc.dmzkicontrol.streak"), x, y + 20, 0.8f, 0.5f, col, 0.85f);
        }
        double ba = now - breakAt;
        if (ba >= 0 && ba < 16) {
            float a = (float) (1 - ba / 16.0);
            DmzStyle.text(g, Component.literal("x" + brokenAt), x + (float) Math.sin(ba * 3) * 2, y + (float) (ba * ba * 0.25), 2.0f, 0.5f, RED, a);
        }
    }

    private static int lerpColor(int a, int b, float k) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - k) + ((b >> 16) & 0xFF) * k);
        int gg = Math.round(((a >> 8) & 0xFF) * (1 - k) + ((b >> 8) & 0xFF) * k);
        int bb = Math.round((a & 0xFF) * (1 - k) + (b & 0xFF) * k);
        return (r << 16) | (gg << 8) | bb;
    }

    /**
     * Desenho dentro da tecla: o da acao quando a deixa e uma tecnica (dois dedos do Teletransporte, o alvo do
     * Sentir o ki); senao a seta ou o golpe.
     */
    private static String glyph(Key k, Cue c) {
        if (c != null && c.sense) return "◎";
        EncClient.State s = EncClient.state();
        String cap = s == null || s.beat() == null ? null : s.beat().caption;
        if (cap != null && cap.endsWith(".teleport")) return "✌";
        return glyph(k);
    }

    private static String glyph(Key k) {
        return switch (k) {
            case LEFT, DODGE -> "←";
            case RIGHT -> "→";
            case UP -> "↑";
            case DOWN -> "↓";
            case JUMP -> "⇑";
            case ATTACK -> "✦";
        };
    }

    public static Component keyName(Key k) {
        Minecraft mc = Minecraft.getInstance();
        KeyMapping km = switch (k) {
            case LEFT, DODGE -> mc.options.keyLeft;
            case RIGHT -> mc.options.keyRight;
            case UP -> mc.options.keyUp;
            case DOWN -> mc.options.keyDown;
            case JUMP -> mc.options.keyJump;
            case ATTACK -> mc.options.keyAttack;
        };
        return km.getTranslatedKeyMessage();
    }

    // ------------------------------------------------------------------ painel do grupo

    private static void party(GuiGraphics g, EncClient.State s, Beat beat, double t, int w, int barH) {
        float x = 8, y = barH + 8 + (com.dmzkicontrol.client.hud.FightHud.enabled() ? 74 : 0);
        for (int r = 0; r < s.n(); r++) {
            int col = ROLE_COLORS[r % 4];
            g.fill((int) x, (int) y + 1, (int) x + 4, (int) y + 9, 0xFF000000 | col);
            Component name = EncClient.nameOf(r);
            String status = "";
            int stCol = 0xAAAAAA;
            if (beat.kind == Kind.PROMPT) {
                Cue last = null;
                for (Cue c : beat.cues) if (c.involves(r, s.n()) && c.t - c.lead <= t) last = c;
                if (last != null) {
                    byte[] res = s.results.get(last.index);
                    Byte mine = r == s.myRole ? s.mine.get(last.index) : null;
                    byte v = res != null ? res[r] : (mine != null ? mine.byteValue() : (byte) 0);
                    if (v == 0) { status = "…"; stCol = 0xCCCCCC; }
                    else if (v >= EncounterDirector.RES_PERFECT) { status = "★"; stCol = GOLD; }
                    else if (v >= EncounterDirector.RES_HIT) { status = "✔"; stCol = GREEN; }
                    else { status = "✖"; stCol = RED; }
                }
            } else if (beat.kind == Kind.CHARGE) {
                byte c = s.charged[r];
                status = c == 1 ? "⚡" : c == 2 ? "▲" : "…";
                stCol = c == 1 ? GOLD : c == 2 ? 0x8FE3FF : 0xCCCCCC;
            } else if (beat.kind == Kind.MASH && r < s.mashRecent.length) {
                int k = Math.min(8, s.mashRecent[r]);
                g.fill((int) x + 70, (int) y + 3, (int) x + 70 + k * 5, (int) y + 7, 0xFF000000 | col);
            }
            DmzStyle.text(g, name, x + 8, y, 0.85f, 0f, r == s.myRole ? 0xFFFFFF : 0xCFCFCF, 0.95f);
            if (!status.isEmpty()) DmzStyle.text(g, Component.literal(status), x + 64, y, 0.95f, 0.5f, stCol, 1f);
            y += 12;
        }
    }

    // ------------------------------------------------------------------ cabo de guerra

    private static void mash(GuiGraphics g, EncClient.State s, Beat beat, double t, int w, int h) {
        float bw = w * 0.6f, bh = 12f;
        float x0 = (w - bw) / 2f, y0 = h * 0.76f;
        float p = Mth.clamp(s.progressShown, 0f, 1f);
        float split = x0 + bw * p;
        g.fill((int) x0 - 2, (int) y0 - 2, (int) (x0 + bw) + 2, (int) (y0 + bh) + 2, 0xC0000000);
        int playerCol = 0x4FB8FF, bossCol = s.script.id.startsWith("frieza") ? 0xD24BFF : 0x46FFD0;
        g.fill((int) x0, (int) y0, (int) split, (int) (y0 + bh), 0xFF000000 | playerCol);
        g.fill((int) split, (int) y0, (int) (x0 + bw), (int) (y0 + bh), 0xFF000000 | bossCol);
        // brilho correndo
        float shine = (float) ((t * 6) % bw);
        g.fill((int) (x0 + Math.min(shine, split - x0)), (int) y0, (int) (x0 + Math.min(shine + 10, split - x0)), (int) (y0 + bh), 0x60FFFFFF);
        float jit = (float) Math.sin(t * 3.1) * 1.5f;
        disc(g, split + jit, y0 + bh / 2f, 9f + (float) Math.sin(t * 1.7) * 1.5f, 0xEEFFFFFF);
        disc(g, split + jit, y0 + bh / 2f, 14f, 0x55FFFFFF);
        double pulse = now(0) - mashPulse;
        float k = pulse >= 0 && pulse < 4 ? 1.15f : 1f;
        if (s.mashResult < 0) {
            Component msg = Component.translatable("enc.dmzkicontrol.mash_hint", keyName(Key.ATTACK), keyName(Key.JUMP));
            DmzStyle.text(g, msg, w / 2f, y0 - 18, 1.1f * k, 0.5f, 0xFFFFFF, 0.8f + 0.2f * (float) Math.sin(t * 1.4));
            for (int[] su : beat.surges) {
                if (t >= su[0] && t < su[1]) DmzStyle.text(g, Component.translatable("enc.dmzkicontrol.surge"), w / 2f, y0 + bh + 8, 1.0f, 0.5f, RED, 1f);
            }
        } else {
            DmzStyle.text(g, Component.translatable(s.mashResult == 1 ? "enc.dmzkicontrol.clash_win" : "enc.dmzkicontrol.clash_lose"),
                    w / 2f, y0 - 22, 2.0f, 0.5f, s.mashResult == 1 ? GOLD : RED, 1f);
        }
    }

    // ------------------------------------------------------------------ janela de transformacao

    private static void charge(GuiGraphics g, EncClient.State s, Beat beat, double t, int w, int h) {
        // so as duas teclas, pequenas, embaixo (o nome da janela ja esta na faixa de cima)
        float a = (float) Math.min(1, t / 8.0);
        KeyMapping action = EncClient.dmzKey("key.dragonminez.action_key");
        KeyMapping ki = EncClient.dmzKey("key.dragonminez.ki_charge");
        Component act = action != null ? action.getTranslatedKeyMessage() : Component.literal("G");
        Component kiName = ki != null ? ki.getTranslatedKeyMessage() : keyName(Key.ATTACK);
        float y = h * 0.80f;
        if (s.charged[s.myRole] == 0) {
            // raio da transformacao e a chama da carga na frente do nome
            chip(g, act, Component.literal("⚡ ").append(Component.translatable("enc.dmzkicontrol.window_transform")), w / 2f - 70, y, a, GOLD);
            chip(g, kiName, Component.literal("✷ ").append(Component.translatable("enc.dmzkicontrol.window_charge")), w / 2f + 70, y, a, 0xBFE8FF);
        }
        float left = (float) Mth.clamp(1 - t / beat.len, 0, 1);
        float bw = w * 0.22f;
        float x0 = (w - bw) / 2f, y0 = y + 22;
        g.fill((int) x0, (int) y0, (int) (x0 + bw), (int) y0 + 2, DmzStyle.argb(0.5f * a, 0x000000));
        g.fill((int) x0, (int) y0, (int) (x0 + bw * left), (int) y0 + 2, DmzStyle.argb(a, GOLD));
    }

    /** Uma tecla num quadradinho com o que ela faz do lado. */
    private static void chip(GuiGraphics g, Component key, Component what, float cx, float cy, float a, int col) {
        var font = Minecraft.getInstance().font;
        int kw = Math.max(14, font.width(key) + 8);
        int tw = font.width(what);
        float x = cx - (kw + 6 + tw) / 2f;
        g.fill((int) x, (int) cy - 8, (int) x + kw, (int) cy + 8, DmzStyle.argb(0.75f * a, 0x101018));
        g.fill((int) x, (int) cy + 7, (int) x + kw, (int) cy + 8, DmzStyle.argb(a, col));
        DmzStyle.text(g, key, x + kw / 2f, cy - 4, 1f, 0.5f, 0xFFFFFF, a);
        DmzStyle.text(g, what, x + kw + 6, cy - 4, 1f, 0f, col, a);
    }

    // ------------------------------------------------------------------ impact frames

    /**
     * Tela limpa: golpe leve so treme e congela (o estouro fica no lugar do golpe); golpe forte da um clarao curto
     * e linhas de foco; o quadro invertido/preto do anime fica para o golpe que fecha a sequencia, no maximo um a
     * cada 4 segundos (antes piscava a tela inteira a cada soco).
     */
    private static void impactFrames(GuiGraphics g, double now, int w, int h) {
        double since = now - impactAt;
        if (impactLevel <= 0 || since < 0 || since > 12) return;
        int seed = (int) impactAt;
        int level = impactLevel;
        if (level >= 3) {
            // o quadro invertido e raro: no maximo um a cada 6 s (o resto vira golpe forte comum)
            if (bigFrameAt != impactAt && impactAt - bigFrameAt < 120) level = 2;
            else bigFrameAt = impactAt;
        }
        switch (level) {
            case 1 -> {
            }
            case 2 -> {
                if (since < 1.5) g.fill(0, 0, w, h, DmzStyle.argb((float) (0.16 * (1 - since / 1.5)), 0xFFFFFF));
                if (since < 6) SceneOverlay.focusLines(g, w, h, (float) (0.5 * (1 - since / 6.0)), seed, 0xFFFFFF);
            }
            default -> {
                // um instante invertido e um clarao que some (antes: invertido, preto e vermelho, invertido de novo)
                if (since < 1.0) invert(g, w, h);
                else if (since < 7) g.fill(0, 0, w, h, DmzStyle.argb((float) (0.35 * (1 - (since - 1.0) / 6.0)), 0xFFFFFF));
                if (since > 1.0 && since < 12) SceneOverlay.focusLines(g, w, h, (float) (0.85 * (1 - (since - 1.0) / 11.0)), seed + 7, 0xFFFFFF);
            }
        }
    }

    /** Inverte as cores da tela inteira (o "impact frame" de anime). */
    private static void invert(GuiGraphics g, int w, int h) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ZERO,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        b.vertex(m, 0, h, 0).color(1f, 1f, 1f, 1f).endVertex();
        b.vertex(m, w, h, 0).color(1f, 1f, 1f, 1f).endVertex();
        b.vertex(m, w, 0, 0).color(1f, 1f, 1f, 1f).endVertex();
        b.vertex(m, 0, 0, 0).color(1f, 1f, 1f, 1f).endVertex();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
    }

    // ------------------------------------------------------------------ formas

    static void disc(GuiGraphics g, float cx, float cy, float r, int argb) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        Matrix4f m = g.pose().last().pose();
        float a = ((argb >>> 24) & 0xFF) / 255f, rr = ((argb >> 16) & 0xFF) / 255f, gg = ((argb >> 8) & 0xFF) / 255f, bb = (argb & 0xFF) / 255f;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        b.vertex(m, cx, cy, 0).color(rr, gg, bb, a).endVertex();
        int seg = 32;
        for (int i = seg; i >= 0; i--) {
            double ang = i * Math.PI * 2 / seg;
            b.vertex(m, cx + (float) Math.cos(ang) * r, cy + (float) Math.sin(ang) * r, 0).color(rr, gg, bb, a).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    static void ring(GuiGraphics g, float cx, float cy, float r, float thick, int argb) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        Matrix4f m = g.pose().last().pose();
        float a = ((argb >>> 24) & 0xFF) / 255f, rr = ((argb >> 16) & 0xFF) / 255f, gg = ((argb >> 8) & 0xFF) / 255f, bb = (argb & 0xFF) / 255f;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        int seg = 48;
        for (int i = 0; i <= seg; i++) {
            double ang = i * Math.PI * 2 / seg;
            float c = (float) Math.cos(ang), sn = (float) Math.sin(ang);
            b.vertex(m, cx + c * (r + thick / 2), cy + sn * (r + thick / 2), 0).color(rr, gg, bb, a).endVertex();
            b.vertex(m, cx + c * (r - thick / 2), cy + sn * (r - thick / 2), 0).color(rr, gg, bb, a).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    /** Pedaco de anel: de `from` graus (0 = direita, -90 = em cima), `sweep` graus no sentido do relogio. */
    static void arc(GuiGraphics g, float cx, float cy, float r, float thick, float from, float sweep, int argb) {
        if (sweep <= 0.5f) return;
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        Matrix4f m = g.pose().last().pose();
        float a = ((argb >>> 24) & 0xFF) / 255f, rr = ((argb >> 16) & 0xFF) / 255f, gg = ((argb >> 8) & 0xFF) / 255f, bb = (argb & 0xFF) / 255f;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        int seg = Math.max(2, Math.round(48 * sweep / 360f));
        for (int i = 0; i <= seg; i++) {
            double ang = Math.toRadians(from + sweep * i / seg);
            float c = (float) Math.cos(ang), sn = (float) Math.sin(ang);
            b.vertex(m, cx + c * (r + thick / 2), cy + sn * (r + thick / 2), 0).color(rr, gg, bb, a).endVertex();
            b.vertex(m, cx + c * (r - thick / 2), cy + sn * (r - thick / 2), 0).color(rr, gg, bb, a).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    /** Risco reto saindo do centro, de r0 a r1, afinando na ponta. */
    static void ray(GuiGraphics g, float cx, float cy, float ang, float r0, float r1, float thick, int argb) {
        if (r1 <= r0) return;
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        Matrix4f m = g.pose().last().pose();
        float a = ((argb >>> 24) & 0xFF) / 255f, rr = ((argb >> 16) & 0xFF) / 255f, gg = ((argb >> 8) & 0xFF) / 255f, bb = (argb & 0xFF) / 255f;
        float c = (float) Math.cos(ang), sn = (float) Math.sin(ang), px = -sn * thick / 2, py = c * thick / 2;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        b.vertex(m, cx + c * r0 + px, cy + sn * r0 + py, 0).color(rr, gg, bb, a).endVertex();
        b.vertex(m, cx + c * r0 - px, cy + sn * r0 - py, 0).color(rr, gg, bb, a).endVertex();
        b.vertex(m, cx + c * r1, cy + sn * r1, 0).color(rr, gg, bb, 0f).endVertex();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }
}
