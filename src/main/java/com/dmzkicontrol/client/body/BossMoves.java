package com.dmzkicontrol.client.body;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationProcessor;
import software.bernie.geckolib.core.state.BoneSnapshot;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * O chefe soca, chuta e apanha com os mesmos golpes de captura de movimento (mc_*) e reacoes feitas a mao (rx_*)
 * do jogador. Os chefes do DMZ e do Sparking tem os mesmos ossos do boneco do jogador (root > waist > cabeca e
 * bracos; pernas no root), entao a animacao e lida do nosso arquivo e posta por cima da do DMZ, so enquanto dura.
 * Antes o ataque do chefe era um balanco de braco so.
 */
public final class BossMoves {
    private static final ResourceLocation FILE = new ResourceLocation("dmzkicontrol", "animations/cutscene.animation.json");
    /** Animacoes do jogador no DMZ e no Sparking (ki, golpes especiais, combate): o chefe tem os mesmos ossos. */
    private static final ResourceLocation[] PLAYER_FILES = {
            new ResourceLocation("dragonminez", "animations/entity/races/ki.animation.json"),
            new ResourceLocation("dragonminez", "animations/entity/races/skp.animation.json"),
            new ResourceLocation("dragonminez", "animations/entity/races/combat.animation.json"),
            new ResourceLocation("dragonminez", "animations/entity/races/movement.animation.json"),
            new ResourceLocation("dragonminez", "animations/entity/races/evs.animation.json"),
            new ResourceLocation("dmzsparking", "animations/entity/races/sparking.animation.json")};
    private static final String[] BONES = {"root", "waist", "head", "right_arm", "left_arm", "right_leg", "left_leg"};
    /** Cotovelo e joelho do chefe ficam retos no golpe (a animacao do DMZ podia deixar dobrados no meio do soco). */
    private static final String[] STRAIGHT = {"right_forearm", "left_forearm", "right_knee", "left_knee"};

    /** Golpes do chefe em rodizio (soco e chute) e so socos para quando ele atira ki. */
    private static final String[] STRIKES = {"mc_jab", "mc_cross", "mc_hook", "mc_roundhouse", "mc_jab2", "mc_hook_l", "mc_front_kick_l",
            "mc_cross2", "mc_uppercut2", "mc_roundhouse_l", "mc_roundhouse2", "mc_uppercut_l2"};
    private static final String[] THRUSTS = {"mc_cross", "mc_jab2", "mc_cross2", "mc_jab"};
    /** Tick do contato de cada golpe no chefe (o do jogador menos os 2 de transicao do GeckoLib). */
    private static final Map<String, Integer> CONTACT = Map.ofEntries(Map.entry("mc_jab", 2), Map.entry("mc_cross", 3),
            Map.entry("mc_hook", 2), Map.entry("mc_roundhouse", 5), Map.entry("mc_jab2", 2), Map.entry("mc_hook_l", 3),
            Map.entry("mc_front_kick_l", 6), Map.entry("mc_cross2", 3), Map.entry("mc_uppercut2", 4), Map.entry("mc_roundhouse_l", 5),
            Map.entry("mc_roundhouse2", 5), Map.entry("mc_uppercut_l2", 3),
            // golpes do anime (tools/animation/signature_moves.py)
            Map.entry("bx_stomp", 8), Map.entry("bx_swat", 7), Map.entry("bx_roar", 4), Map.entry("bx_mouth_beam", 6),
            Map.entry("bx_finger_beam", 2), Map.entry("bx_palm", 3), Map.entry("bx_two_fingers", 5), Map.entry("bx_double_arms", 3),
            Map.entry("bx_tail_whip", 6), Map.entry("bx_blade", 4), Map.entry("bx_spit", 3), Map.entry("bx_hero_pose", 2),
            Map.entry("bx_finger_stop", 1), Map.entry("bx_glare", 2));
    /** Ossos da cauda (Freeza, Cell, Beerus, Oozaru) e a boca do Oozaru (boca1 em cima, boca2 embaixo). */
    private static final String[] TAIL = {"tail1bio", "tail2bio", "tail3bio", "tail4bio", "tail5bio", "tail6bio",
            "tail1", "tail2", "tail3", "tail4", "tail5", "tail6", "tail7", "tail8", "tail9"};
    private static final Map<Integer, com.dmzkicontrol.encounter.BossStyle> STYLE = new HashMap<>();

    /** Quadros: por osso, {tempo (s), x, y, z} em graus como no arquivo; e o passo do root (pixels). */
    private record Clip(float length, Map<String, float[][]> rot, float[][] rootPos,
                        Map<String, float[][]> pos, Map<String, float[][]> scale) {}

    private static final class Play {
        final String name;
        final Clip clip;
        final double start;
        /** Quando entrou de fato (o golpe adiantado comeca no meio, mas ainda mistura em 2 ticks). */
        final double born;
        /** Reacao (rx_): entra em 1 tick, a pancada estala; golpe entra em 2. */
        final boolean snap;
        double paused, last = -1;
        /** Segura o ultimo quadro ate esta idade (ticks): carga do Kamehameha, raio no choque de feixes. */
        double hold;

        Play(String name, Clip clip, double start, boolean snap) {
            this.name = name;
            this.clip = clip;
            this.start = start;
            this.hold = clip.length() * 20.0;
            this.born = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() + Minecraft.getInstance().getFrameTime() : start;
            this.snap = snap;
        }
    }

    private static final Map<String, Clip> CLIPS = new HashMap<>();
    private static final Map<Integer, Play> PLAYS = new HashMap<>();
    /** Ultimo ataque de cada chefe (o balanco que o servidor manda depois nao repete o golpe). */
    private static final Map<Integer, Long> LAST_ATTACK = new HashMap<>();
    private static final String[] LIGHT = {"rx_head_right", "rx_gut", "rx_big_hit", "rx_head_left", "rx_ribs_right", "rx_chin",
            "rx_head_left", "rx_uppercut_face", "rx_ribs_left"};
    private static boolean loaded;
    private static int turn, reactTurn;

    private BossMoves() {}

    /** Ataque do chefe: um golpe do rodizio (so soco quando sai uma rajada de ki junto). */
    public static void attack(Entity boss, boolean ranged) {
        if (boss == null) return;
        com.dmzkicontrol.encounter.BossStyle st = style(boss);
        // ao atirar ki cada chefe tem o gesto dele (dedo do Freeza, boca do Oozaru, olhar do Jiren...)
        String[] set = ranged ? (st.shot != null ? new String[]{st.shot} : THRUSTS) : st.melee;
        LAST_ATTACK.put(boss.getId(), boss.level().getGameTime());
        String name = set[turn++ % set.length];
        // o tiro sai na hora do evento: o gesto comeca adiantado para o dedo/boca ja estar no lugar em ~2 ticks
        Integer c = CONTACT.get(name);
        int skip = ranged && st.shot != null && c != null ? Math.max(0, c - 2) : 0;
        if (play(boss, name, skip)) whoosh(boss);
    }

    /** Estilo do chefe pelo tipo da entidade (cache por id). */
    private static com.dmzkicontrol.encounter.BossStyle style(Entity e) {
        return STYLE.computeIfAbsent(e.getId(), id -> com.dmzkicontrol.encounter.BossStyle.of(
                net.minecraft.world.entity.EntityType.getKey(e.getType()).toString()));
    }

    /** Golpe escolhido pelo roteiro (casa o contato com a defesa ou o choque do jogador). "dmz" = fica o do DMZ. */
    public static void attack(Entity boss, String strike) {
        if (boss == null) return;
        LAST_ATTACK.put(boss.getId(), boss.level().getGameTime());
        if ("dmz".equals(strike)) return;
        // "nome@N": segura o ultimo quadro ate N ticks (o Cell inchado, a pose da Explosao Final)
        int hold = -1;
        int at = strike.indexOf('@');
        if (at > 0) {
            try {
                hold = Integer.parseInt(strike.substring(at + 1));
            } catch (NumberFormatException ignored) {
            }
            strike = strike.substring(0, at);
        }
        // "inN": golpe do rodizio que encosta em N ticks (a deixa do roteiro: o golpe chega quando o jogador defende)
        com.dmzkicontrol.encounter.BossStyle st = style(boss);
        int lead = -1;
        if (strike.startsWith("in")) {
            try {
                lead = Integer.parseInt(strike.substring(2));
            } catch (NumberFormatException ignored) {
                lead = 3;
            }
            strike = strikeIn(st.melee, lead);
        } else if (st.giant && strike.startsWith("mc_")) {
            // gigante nao soca: o golpe pedido vira a varrida ou a pisada, encostando na mesma hora
            Integer c = CONTACT.get(strike);
            lead = c != null ? c : 3;
            strike = strikeIn(st.melee, lead);
        }
        // golpe com preparo mais longo que a deixa: comeca adiantado, o contato cai no tick pedido
        Integer c = CONTACT.get(strike);
        int skip = lead >= 0 && c != null ? Math.max(0, c - lead) : 0;
        if (!play(boss, strike, skip)) attack(boss, false);
        else if (hold > 0) {
            Play pl = PLAYS.get(boss.getId());
            if (pl != null) pl.hold = Math.max(pl.hold, hold);
        } else whoosh(boss);
    }

    /**
     * Do repertorio do chefe, um golpe que encosta em "lead" ticks: vale contato ate 1 antes ou ate 4 depois
     * (esse comeca adiantado, pulando parte do preparo). Rodizio entre os que servem, para nao repetir o jab;
     * sem nenhum, o mais perto.
     */
    private static String strikeIn(String[] set, int lead) {
        String best = set[turn % set.length];
        int bestD = Integer.MAX_VALUE;
        for (int k = 0; k < set.length; k++) {
            String s = set[(turn + k) % set.length];
            Integer c = CONTACT.get(s);
            if (c == null) continue;
            if (c - lead >= -1 && c - lead <= 4) {
                turn += k + 1;
                return s;
            }
            if (Math.abs(c - lead) < bestD) {
                bestD = Math.abs(c - lead);
                best = s;
            }
        }
        turn++;
        return best;
    }

    /** Vento do golpe saindo (nosso, sintetizado): o soco nao chega mudo ate o impacto (chefe e jogador). */
    public static void whoosh(Entity boss) {
        try {
            net.minecraft.sounds.SoundEvent ev = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(new ResourceLocation("dmzkicontrol", "enc.dash"));
            boss.level().playLocalSound(boss.getX(), boss.getY() + boss.getBbHeight() * 0.6, boss.getZ(), ev,
                    net.minecraft.sounds.SoundSource.HOSTILE, 0.35f, 1.6f + (turn % 3) * 0.1f, false);
        } catch (Throwable ignored) {
        }
    }

    /** Apanhou no combate aberto: reacao do rodizio (ou a pancada forte no golpe final). */
    public static void react(Entity e, boolean heavy) {
        play(e, heavy ? "rx_stagger" : LIGHT[reactTurn++ % LIGHT.length]);
    }

    /** Reacao do DMZ ("hurt_left", "hurt_right", "hurt_top"...) trocada pela nossa, mais viva. */
    public static boolean hurt(Entity boss, String dmzAnim) {
        String rx = switch (dmzAnim) {
            case "hurt_left" -> "rx_head_left";
            case "hurt_right" -> "rx_head_right";
            case "hurt_top" -> (reactTurn++ & 1) == 0 ? "rx_chin" : "rx_uppercut_face";
            case "hurt_top2" -> "rx_gut";
            // defesa do chefe nas trocas: bracos cruzados e o corpo escorrega para tras
            case "block" -> "rx_block_push";
            default -> null;
        };
        if (rx == null) return false;
        return play(boss, rx);
    }

    public static boolean enabled() {
        try {
            return com.dmzkicontrol.config.KiControlConfig.get().encounters.bossMocap;
        } catch (Throwable t) {
            return true;
        }
    }

    public static boolean play(Entity boss, String name) {
        return play(boss, name, 0);
    }

    /** Carga do ataque de ki do chefe (Kamehameha do Cell, Galick Gun do Vegeta, Death Ball do Freeza...). */
    public static boolean cast(Entity boss, int ticks) {
        return kiMove(boss, 0, ticks);
    }

    /** Disparo do ataque de ki do chefe, segurando a pose enquanto o raio dura. */
    public static boolean fire(Entity boss, int ticks) {
        return kiMove(boss, 1, ticks);
    }

    private static boolean kiMove(Entity boss, int which, int ticks) {
        if (boss == null) return false;
        String[][] k = com.dmzkicontrol.encounter.BossStyle.ki(net.minecraft.world.entity.EntityType.getKey(boss.getType()).toString());
        if (k == null) return false;
        for (String name : k[which]) {
            if (clip(name) == null) continue;
            if (!play(boss, name, 0)) return false;
            Play pl = PLAYS.get(boss.getId());
            if (pl != null) pl.hold = Math.max(pl.hold, ticks);
            LAST_ATTACK.put(boss.getId(), boss.level().getGameTime());
            return true;
        }
        return false;
    }

    private static boolean play(Entity boss, String name, int skip) {
        Minecraft mc = Minecraft.getInstance();
        if (boss == null || mc.level == null || !enabled()) return false;
        Clip c = clip(name);
        if (c == null) return false;
        double now = mc.level.getGameTime() + mc.getFrameTime();
        // quem nao e chefe do DMZ nunca chega no apply: limpa os antigos
        PLAYS.values().removeIf(p -> now - p.start > Math.max(200, p.hold + 20) || now < p.start - 40);
        PLAYS.put(boss.getId(), new Play(name, c, now - Math.min(skip, 8), name.startsWith("rx_")));
        return true;
    }

    private static boolean sceneBoss(Entity e) {
        if (!com.dmzkicontrol.client.encounter.EncClient.active()) return false;
        com.dmzkicontrol.client.encounter.EncClient.State s = com.dmzkicontrol.client.encounter.EncClient.state();
        return s != null && s.boss() == e;
    }

    public static void clear() {
        PLAYS.clear();
        LAST_ATTACK.clear();
        STYLE.clear();
    }

    /** Depois das animacoes do DMZ: poe o golpe nos ossos, misturando na entrada e na saida. */
    public static void apply(Entity e, AnimationProcessor<?> processor, float partial) {
        if (e == null) return;
        // fora das cenas tambem: quando o chefe/inimigo do DMZ balanca o braco para bater, sai um golpe de verdade
        // (na cena quem escolhe o golpe e o roteiro: o balanco do servidor podia chegar antes e soltar um soco num gesto)
        if (e instanceof net.minecraft.world.entity.LivingEntity le && le.swinging && le.swingTime <= 1 && !sceneBoss(e)) {
            Long last = LAST_ATTACK.get(e.getId());
            // o dano do Minecraft sai no mesmo tick do balanco: so golpes rapidos (contato em 1 a 3 ticks), nada de chute
            if (last == null || e.level().getGameTime() - last > 8 || e.level().getGameTime() < last) attack(e, "in2");
        }
        if (PLAYS.isEmpty()) return;
        Play pl = PLAYS.get(e.getId());
        if (pl == null) return;
        double raw = e.level().getGameTime() + partial;
        // congelamento do impacto: o golpe para junto com o quadro
        boolean stop;
        try {
            stop = com.dmzkicontrol.client.anime.AnimeFx.stopped(e, partial);
        } catch (Throwable t) {
            stop = false;
        }
        if (pl.last >= 0 && stop) pl.paused += Math.max(0, raw - pl.last);
        pl.last = raw;
        double age = raw - pl.start - pl.paused;
        double clipLen = pl.clip.length() * 20.0;
        double total = Math.max(clipLen, pl.hold);
        if (age >= total || age < -40) {
            PLAYS.remove(e.getId());
            return;
        }
        if (age < 0) age = 0;
        double in = Math.max(0, Math.min(age, raw - pl.born));
        float k = (float) Math.min(Mth.clamp(in / (pl.snap ? 1.0 : 2.0), 0, 1), Mth.clamp((total - age) / 3.0, 0, 1));
        // depois do fim do clipe segura o ultimo quadro (o braco do Kamehameha continua esticado no raio)
        double t = Math.min(age, clipLen) / 20.0;
        for (String name : BONES) {
            CoreGeoBone b = processor.getBone(name);
            float[][] keys = pl.clip.rot().get(name);
            if (b == null || keys == null) continue;
            float[] v = sample(keys, t);
            BoneSnapshot init = b.getInitialSnapshot();
            // mesma conversao do GeckoLib: graus para radianos, X e Y invertidos
            float rx = init.getRotX() + (float) Math.toRadians(-v[0]);
            float ry = init.getRotY() + (float) Math.toRadians(-v[1]);
            float rz = init.getRotZ() + (float) Math.toRadians(v[2]);
            b.setRotX(Mth.lerp(k, b.getRotX(), rx));
            b.setRotY(Mth.lerp(k, b.getRotY(), ry));
            b.setRotZ(Mth.lerp(k, b.getRotZ(), rz));
        }
        // o passo do golpe (o corpo vai junto com o soco): posicao do root, sem conversao, como o GeckoLib faz
        float[][] rp = pl.clip.rootPos();
        CoreGeoBone root = processor.getBone("root");
        if (rp != null && root != null) {
            float[] v = sample(rp, t);
            // o arquivo e do boneco do jogador (cintura a 12 px): no gigante o passo e o giro crescem junto
            CoreGeoBone waist = processor.getBone("waist");
            float sc = waist != null ? Mth.clamp(waist.getPivotY() / 12f, 1f, 5f) : 1f;
            v = new float[]{v[0] * sc, v[1] * sc, v[2] * sc};
            BoneSnapshot init = root.getInitialSnapshot();
            root.setPosX(Mth.lerp(k, root.getPosX(), init.getOffsetX() + v[0]));
            root.setPosY(Mth.lerp(k, root.getPosY(), init.getOffsetY() + v[1]));
            root.setPosZ(Mth.lerp(k, root.getPosZ(), init.getOffsetZ() + v[2]));
            root.markPositionAsChanged();
        }
        // o corpo vai inchando aos poucos (cerca de 3 s), nao de uma vez
        if (pl.name.startsWith("base.")) whole(processor, pl.clip, t, k * (float) Mth.clamp(age / 60.0, 0, 1));
        tail(processor, pl.name, t, clipLen / 20.0, k);
        jaw(processor, pl.name, t, clipLen / 20.0, k);
        for (String name : STRAIGHT) {
            CoreGeoBone b = processor.getBone(name);
            if (b == null) continue;
            BoneSnapshot init = b.getInitialSnapshot();
            b.setRotX(Mth.lerp(k, b.getRotX(), init.getRotX()));
            b.setRotY(Mth.lerp(k, b.getRotY(), init.getRotY()));
            b.setRotZ(Mth.lerp(k, b.getRotZ(), init.getRotZ()));
        }
    }

    /**
     * Chicote da cauda: uma onda que corre da base para a ponta enquanto o corpo gira (cada gomo atrasado do
     * anterior), levantada no meio. Nos outros golpes a cauda so acompanha um pouco. Soma por cima do DMZ.
     */
    private static void tail(AnimationProcessor<?> processor, String clip, double t, double len, float k) {
        boolean whip = "bx_tail_whip".equals(clip);
        int i = 0;
        for (String name : TAIL) {
            CoreGeoBone b = processor.getBone(name);
            if (b == null) continue;
            double u = Mth.clamp((t - 0.025 * i) / Math.max(0.1, len - 0.1), 0, 1);
            float y, x;
            if (whip) {
                y = (float) (28 * Math.sin(2 * Math.PI * u));
                x = (float) (14 * Math.sin(Math.PI * u));
            } else {
                y = (float) (8 * Math.sin(2 * Math.PI * u));
                x = (float) (5 * Math.sin(Math.PI * u));
            }
            // a partir da pose inicial (somar no valor atual acumularia de um quadro para o outro)
            BoneSnapshot init = b.getInitialSnapshot();
            b.setRotX(Mth.lerp(k, b.getRotX(), init.getRotX() + (float) Math.toRadians(-x)));
            b.setRotY(Mth.lerp(k, b.getRotY(), init.getRotY() + (float) Math.toRadians(-y)));
            i++;
        }
    }

    /** Boca do Oozaru abrindo no raio e no rugido (boca2 desce, boca1 sobe). */
    private static void jaw(AnimationProcessor<?> processor, String clip, double t, double len, float k) {
        if (!"bx_mouth_beam".equals(clip) && !"bx_roar".equals(clip)) return;
        CoreGeoBone lo = processor.getBone("boca2"), up = processor.getBone("boca1");
        if (lo == null && up == null) return;
        float o = (float) (Mth.clamp(t / 0.15, 0, 1) * Mth.clamp((len - 0.25 - t) / 0.15, 0, 1));
        if (lo != null) lo.setRotX(Mth.lerp(k, lo.getRotX(), lo.getInitialSnapshot().getRotX() + (float) Math.toRadians(-30 * o)));
        if (up != null) up.setRotX(Mth.lerp(k, up.getRotX(), up.getInitialSnapshot().getRotX() + (float) Math.toRadians(10 * o)));
    }

    private static float[] sample(float[][] keys, double t) {
        if (t <= keys[0][0]) return new float[]{keys[0][1], keys[0][2], keys[0][3]};
        for (int i = 1; i < keys.length; i++) {
            if (keys[i][0] >= t) {
                float[] a = keys[i - 1], b = keys[i];
                float u = (float) ((t - a[0]) / Math.max(1e-4, b[0] - a[0]));
                return new float[]{Mth.lerp(u, a[1], b[1]), Mth.lerp(u, a[2], b[2]), Mth.lerp(u, a[3], b[3])};
            }
        }
        float[] l = keys[keys.length - 1];
        return new float[]{l[1], l[2], l[3]};
    }

    /** Animacao de corpo do DMZ (o Cell virando balao): posicao e escala de cada osso, como o GeckoLib faria. */
    private static void whole(AnimationProcessor<?> processor, Clip clip, double t, float k) {
        for (Map.Entry<String, float[][]> en : clip.pos().entrySet()) {
            if (en.getKey().equals("root")) continue;
            CoreGeoBone b = processor.getBone(en.getKey());
            if (b == null) continue;
            float[] v = sample(en.getValue(), t);
            BoneSnapshot init = b.getInitialSnapshot();
            b.setPosX(Mth.lerp(k, b.getPosX(), init.getOffsetX() + v[0]));
            b.setPosY(Mth.lerp(k, b.getPosY(), init.getOffsetY() + v[1]));
            b.setPosZ(Mth.lerp(k, b.getPosZ(), init.getOffsetZ() + v[2]));
            b.markPositionAsChanged();
        }
        for (Map.Entry<String, float[][]> en : clip.scale().entrySet()) {
            CoreGeoBone b = processor.getBone(en.getKey());
            if (b == null) continue;
            float[] v = sample(en.getValue(), t);
            BoneSnapshot init = b.getInitialSnapshot();
            b.setScaleX(Mth.lerp(k, b.getScaleX(), init.getScaleX() * v[0]));
            b.setScaleY(Mth.lerp(k, b.getScaleY(), init.getScaleY() * v[1]));
            b.setScaleZ(Mth.lerp(k, b.getScaleZ(), init.getScaleZ() * v[2]));
            b.markScaleAsChanged();
        }
    }

    private static Clip clip(String name) {
        if (!loaded) load();
        return CLIPS.get(name);
    }

    /** Le as rotacoes dos nossos golpes (mc_, rx_, bx_, sx_) e das animacoes de ki e golpe do DMZ e do Sparking. */
    private static void load() {
        loaded = true;
        readFile(FILE, true);
        for (ResourceLocation f : PLAYER_FILES) readFile(f, false);
    }

    private static void readFile(ResourceLocation file, boolean ours) {
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(file);
            if (res.isEmpty()) return;
            JsonObject anims;
            try (Reader r = res.get().openAsReader()) {
                anims = JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("animations");
            }
            for (Map.Entry<String, JsonElement> a : anims.entrySet()) {
                String full = a.getKey();
                String name;
                if (ours) {
                    if (!full.startsWith("dmzkicontrol.cs.mc_") && !full.startsWith("dmzkicontrol.cs.rx_")
                            && !full.startsWith("dmzkicontrol.cs.bx_") && !full.startsWith("dmzkicontrol.cs.sx_")) continue;
                    name = full.substring("dmzkicontrol.cs.".length());
                } else {
                    if (!full.startsWith("ki.") && !full.startsWith("skp.") && !full.startsWith("combat.")
                            && !full.startsWith("base.") && !full.startsWith("evs.")) continue;
                    name = full;
                }
                try {
                    CLIPS.put(name, parse(a.getValue().getAsJsonObject()));
                } catch (Throwable ignored) {
                    // uma animacao com formato estranho nao derruba as outras
                }
            }
        } catch (Throwable t) {
            // arquivo diferente do esperado (ou mod ausente): o chefe segue com o que ja tem
        }
    }

    private static Clip parse(JsonObject o) {
        float len = o.has("animation_length") ? o.get("animation_length").getAsFloat() : 0.5f;
        Map<String, float[][]> rot = new HashMap<>();
        JsonObject bones = o.getAsJsonObject("bones");
        for (String bone : BONES) {
            if (!bones.has(bone)) continue;
            JsonObject bo = bones.getAsJsonObject(bone);
            if (!bo.has("rotation") || !bo.get("rotation").isJsonObject()) continue;
            float[][] keys = keys(bo.getAsJsonObject("rotation"));
            if (keys != null) rot.put(bone, keys);
        }
        float[][] rootPos = null;
        if (bones.has("root") && bones.getAsJsonObject("root").has("position") && bones.getAsJsonObject("root").get("position").isJsonObject())
            rootPos = keys(bones.getAsJsonObject("root").getAsJsonObject("position"));
        // posicao e escala de todos os ossos (so usadas nas animacoes de corpo do DMZ, "base.": o Cell inchando)
        Map<String, float[][]> pos = new HashMap<>(), scale = new HashMap<>();
        for (Map.Entry<String, JsonElement> be : bones.entrySet()) {
            if (!be.getValue().isJsonObject()) continue;
            JsonObject bo = be.getValue().getAsJsonObject();
            if (bo.has("position") && bo.get("position").isJsonObject()) {
                float[][] k = keys(bo.getAsJsonObject("position"));
                if (k != null) pos.put(be.getKey(), k);
            }
            if (bo.has("scale") && bo.get("scale").isJsonObject()) {
                float[][] k = keys(bo.getAsJsonObject("scale"));
                if (k != null) scale.put(be.getKey(), k);
            }
        }
        return new Clip(len, rot, rootPos, pos, scale);
    }

    private static float[][] keys(JsonObject frames) {
        List<float[]> keys = new ArrayList<>();
        // pose parada (sem quadros): {"vector": [x, y, z]}
        JsonArray still = vec(frames);
        if (still != null && still.size() >= 3)
            return new float[][]{{0f, num(still.get(0)), num(still.get(1)), num(still.get(2))}};
        for (Map.Entry<String, JsonElement> k : frames.entrySet()) {
            JsonElement v = k.getValue();
            JsonArray arr = vec(v);
            if (arr == null && v.isJsonObject() && v.getAsJsonObject().has("post")) arr = vec(v.getAsJsonObject().get("post"));
            if (arr == null || arr.size() < 3) continue;
            float time;
            try {
                time = Float.parseFloat(k.getKey());
            } catch (NumberFormatException ex) {
                continue;
            }
            keys.add(new float[]{time, num(arr.get(0)), num(arr.get(1)), num(arr.get(2))});
        }
        if (keys.isEmpty()) return null;
        keys.sort((p, q) -> Float.compare(p[0], q[0]));
        return keys.toArray(new float[0][]);
    }

    private static JsonArray vec(JsonElement v) {
        if (v.isJsonArray()) return v.getAsJsonArray();
        if (v.isJsonObject() && v.getAsJsonObject().has("vector") && v.getAsJsonObject().get("vector").isJsonArray())
            return v.getAsJsonObject().getAsJsonArray("vector");
        return null;
    }

    /** Numero do quadro; nas formulas do Blockbench ("42+math.sin(query.anim_time*600)*1.2") fica a parte fixa. */
    private static float num(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) return e.getAsFloat();
        String s = e.getAsString().trim();
        int i = 0;
        if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
        while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
        try {
            return i == 0 ? 0f : Float.parseFloat(s.substring(0, i));
        } catch (NumberFormatException ex) {
            return 0f;
        }
    }
}
