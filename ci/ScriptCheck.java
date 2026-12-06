import com.dmzkicontrol.encounter.EncScript;
import com.dmzkicontrol.encounter.EncScript.Beat;
import com.dmzkicontrol.encounter.EncScript.Cue;
import com.dmzkicontrol.encounter.EncScript.Ev;
import com.dmzkicontrol.encounter.EncScript.Phase;
import com.dmzkicontrol.encounter.EncScript.Shot;
import com.dmzkicontrol.encounter.EncScripts;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/**
 * Checagem dos roteiros das lutas (roda no GitHub Actions, fora do Minecraft).
 * Erro (derruba o build): efeito sem tratamento no EncFx, animacao que nao existe, ancora de camera invalida,
 * chefe desintegrado ou sumido numa batida que nao mata.
 * Aviso: pose ou efeito passando do fim da batida, texto na tela.
 *
 * Uso: ScriptCheck <raiz do repo> <jar do DMZ> [jar do Sparking]
 */
public class ScriptCheck {
    static final Set<String> FX = new HashSet<>();
    static final List<String> FX_PREFIX = List.of("prop:");
    /** Chaves dos arquivos de animacao: as nossas (sem o "dmzkicontrol.cs.") e as do DMZ/Sparking (nome inteiro). */
    static final Set<String> OURS = new HashSet<>(), DMZ = new HashSet<>();
    static final Set<String> ANCHORS = Set.of("boss", "group", "me", "mid", "arena", "p0", "p1", "p2", "p3");
    /** Nomes que o servidor ou o BossMoves tratam sem arquivo de animacao. */
    static final Set<String> BOSS_SPECIAL = Set.of("reset", "charge_on", "charge_off");
    static String dmzClasses = "";
    static boolean sparking;

    static final Map<String, Integer> errors = new TreeMap<>(), warns = new TreeMap<>();
    static final Map<String, String> sample = new HashMap<>();

    static void err(String kind, String where) { add(errors, "ERRO  " + kind, where); }
    static void warn(String kind, String where) { add(warns, "aviso " + kind, where); }
    static void add(Map<String, Integer> m, String k, String where) {
        m.merge(k, 1, Integer::sum);
        sample.merge(k, where, (a, b) -> a.split("\n").length < 6 ? a + "\n        " + b : a);
    }

    public static void main(String[] a) throws Exception {
        Path root = Paths.get(a[0]);
        readFx(root.resolve("src/main/java/com/dmzkicontrol/client/encounter/EncFx.java"));
        readAnims(Files.readString(root.resolve("src/main/resources/assets/dmzkicontrol/animations/cutscene.animation.json")), true);
        readJar(Paths.get(a[1]), true);
        if (a.length > 2 && Files.exists(Paths.get(a[2]))) {
            readJar(Paths.get(a[2]), false);
            sparking = true;
        }
        System.out.println("efeitos conhecidos: " + FX.size() + ", animacoes nossas: " + OURS.size() + ", do DMZ" + (sparking ? "/Sparking" : "") + ": " + DMZ.size());

        int scripts = 0, beats = 0;
        for (EncScript s : EncScripts.all().values()) {
            scripts++;
            for (int pi = 0; pi < s.phases.size(); pi++) {
                Phase p = s.phases.get(pi);
                for (int bi = 0; bi < p.beats.size(); bi++) {
                    Beat b = p.beats.get(bi);
                    String w = s.id + " fase " + pi + " batida " + bi;
                    beats += beat(b, w, b.killAtEnd);
                }
            }
        }
        System.out.println("roteiros: " + scripts + ", batidas: " + beats);
        for (var e : errors.entrySet()) System.out.println(e.getKey() + " (" + e.getValue() + "x)\n        " + sample.get(e.getKey()));
        for (var e : warns.entrySet()) System.out.println(e.getKey() + " (" + e.getValue() + "x)\n        " + sample.get(e.getKey()));
        int n = errors.values().stream().mapToInt(i -> i).sum();
        System.out.println(n == 0 ? "ROTEIROS OK" : "ROTEIROS COM " + n + " ERRO(S)");
        if (n > 0) System.exit(1);
    }

    /** Confere uma batida (e as de vitoria/derrota); devolve quantas conferiu. */
    static int beat(Beat b, String w, boolean kills) {
        if (b.idle != null) anim(b.idle.startsWith("dmzkicontrol.cs.") ? b.idle.substring(16) : b.idle, w + " (idle)", false);
        for (Shot sh : b.shots) {
            if (!ANCHORS.contains(sh.from())) err("ancora de camera invalida '" + sh.from() + "'", w);
            if (!ANCHORS.contains(sh.at())) err("ancora de camera invalida '" + sh.at() + "'", w);
        }
        for (Ev e : b.evs) ev(e, e.t, b, w, kills);
        for (Cue c : b.cues) {
            int at = c.t + c.win;
            for (List<Ev> l : List.of(c.hit, c.miss, c.sync, c.partial)) for (Ev e : l) ev(e, at + e.t, b, w + " deixa " + c.index, kills);
            for (Ev e : c.tell) ev(e, c.t + e.t, b, w + " aviso " + c.index, kills);
        }
        int n = 1;
        if (b.win != null) n += beat(b.win, w + " vitoria", b.killOnWin || b.win.killAtEnd);
        if (b.lose != null) n += beat(b.lose, w + " derrota", b.lose.killAtEnd);
        return n;
    }

    static void ev(Ev e, int t, Beat b, String w, boolean kills) {
        String at = w + " t=" + t;
        if (e.fx != null) {
            if (!fxKnown(e.fx)) err("efeito sem case no EncFx '" + e.fx + "'", at);
            if (e.who == EncScript.BOSS && e.fx.equals("disintegrate") && !kills && !returns(b, t))
                err("'disintegrate' no chefe numa batida que nao mata e sem 'vanish'/'appear' depois (o chefe some de vez)", at);
            if (e.who == EncScript.BOSS && e.fx.equals("vanish") && !kills && t + e.fxDur > b.len)
                warn("chefe sumido alem do fim da batida", at);
            if (t + e.fxDur > b.len + 2 && !e.fx.equals("vanish") && !e.fx.equals("darkness") && !e.fx.equals("whiteout"))
                warn("efeito passa do fim da batida", at + " " + e.fx + " ate " + (t + e.fxDur) + " de " + b.len);
        }
        if (e.pose != null && !e.pose.equals("dodge")) {
            anim(e.pose, at, false);
            if (t + e.poseTicks > b.len + 2) warn("pose passa do fim da batida", at + " " + e.pose + " ate " + (t + e.poseTicks) + " de " + b.len);
        }
        if (e.bossAnim != null) boss(e.bossAnim, at);
    }

    /** O chefe volta a aparecer na mesma batida (vanish com prazo ou appear depois do tempo t). */
    static boolean returns(Beat b, int t) {
        for (Ev e : b.evs)
            if (e.who == EncScript.BOSS && e.t >= t && e.fx != null && (e.fx.equals("appear") || (e.fx.equals("vanish") && e.t + e.fxDur <= b.len)))
                return true;
        return false;
    }

    static void boss(String anim, String at) {
        if (BOSS_SPECIAL.contains(anim) || anim.equals("attack")) return;
        if (anim.startsWith("attack:")) {
            String n = anim.substring(7);
            int k = n.indexOf('@');
            if (k > 0) {
                try {
                    Integer.parseInt(n.substring(k + 1));
                } catch (NumberFormatException x) {
                    err("segurar com '@' sem numero", at + " " + anim);
                }
                n = n.substring(0, k);
            }
            if (n.equals("dmz") || n.matches("in\\d+")) return;
            anim(n, at, true);
            return;
        }
        // reacao local: o BossMoves troca as do DMZ pelas nossas; o resto dispara no controlador do DMZ
        if (Set.of("hurt_left", "hurt_right", "hurt_top", "hurt_top2", "block").contains(anim)) return;
        if (!dmzClasses.contains(anim)) err("animacao de chefe que o DMZ nao tem '" + anim + "'", at);
    }

    static void anim(String name, String at, boolean boss) {
        if (name.contains(".")) {
            if (DMZ.contains(name)) return;
            if (!sparking) warn("animacao fora do DMZ (Sparking nao conferido)", at + " " + name);
            else err("animacao que nao existe '" + name + "'", at);
            return;
        }
        if (!OURS.contains(name)) err("animacao que nao existe no cutscene.animation.json '" + name + "'", at);
        else if (boss && !(name.startsWith("mc_") || name.startsWith("rx_") || name.startsWith("bx_") || name.startsWith("sx_")))
            err("o BossMoves nao toca este prefixo no chefe '" + name + "'", at);
    }

    static boolean fxKnown(String fx) {
        if (FX.contains(fx)) return true;
        for (String p : FX_PREFIX) if (fx.startsWith(p)) return true;
        return false;
    }

    static void readFx(Path src) throws Exception {
        Matcher q = Pattern.compile("\"([a-z0-9_]+)\"").matcher("");
        for (String line : Files.readAllLines(src)) {
            String l = line.trim();
            boolean label = l.startsWith("case \"");
            boolean early = l.startsWith("if (kind.equals(\"");
            if (!label && !early) continue;
            String part = label ? l.substring(0, l.indexOf("->") > 0 ? l.indexOf("->") : l.length()) : l.substring(0, l.indexOf(')'));
            q.reset(part);
            while (q.find()) FX.add(q.group(1));
        }
    }

    static void readAnims(String json, boolean ours) {
        JsonObject anims = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("animations");
        for (String k : anims.keySet()) {
            if (ours) {
                if (k.startsWith("dmzkicontrol.cs.")) OURS.add(k.substring(16));
            } else DMZ.add(k);
        }
    }

    static void readJar(Path jar, boolean dmz) throws Exception {
        StringBuilder cls = new StringBuilder();
        try (ZipInputStream z = new ZipInputStream(Files.newInputStream(jar))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String n = e.getName();
                if (n.contains("/animations/entity/races/") && n.endsWith(".animation.json"))
                    readAnims(new String(z.readAllBytes(), StandardCharsets.UTF_8), false);
                else if (dmz && n.startsWith("com/dragonminez/") && n.endsWith(".class"))
                    cls.append(new String(z.readAllBytes(), StandardCharsets.ISO_8859_1));
            }
        }
        if (dmz) dmzClasses = cls.toString();
    }
}
