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
    /**
     * Golpes de mocap com cotovelo e joelho (so chefes de saga tem esses ossos): o membro ate a junta (canal _e) e a
     * dobra. Sem o osso da junta no modelo, fica o membro inteiro (ombro ate a mao), como no jogador.
     */
    private static final String[][] JOINTS = {{"right_arm", "right_arm_e", "right_forearm"}, {"left_arm", "left_arm_e", "left_forearm"},
            {"right_leg", "right_leg_e", "right_knee"}, {"left_leg", "left_leg_e", "left_knee"}};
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
            Map.entry("bx_finger_stop", 1), Map.entry("bx_glare", 2), Map.entry("bx_hammer", 8));
    /** Ossos da cauda (Freeza, Cell, Beerus, Oozaru) e a boca do Oozaru (boca1 em cima, boca2 embaixo). */
    private static final String[] TAIL = {"tail1bio", "tail2bio", "tail3bio", "tail4bio", "tail5bio", "tail6bio",
            "tail1", "tail2", "tail3", "tail4", "tail5", "tail6", "tail7", "tail8", "tail9", "cola"};
    /** Animacao pedida que nao existe: avisa uma vez no log (antes caia calada num soco do rodizio). */
    private static final java.util.Set<String> MISSING = new java.util.HashSet<>();
    private static final Map<Integer, com.dmzkicontrol.encounter.BossStyle> STYLE = new HashMap<>();

    /** Quadros: por osso, {tempo (s), x, y, z} em graus como no arquivo; e o passo do root (pixels). */
    private record Clip(float length, boolean loop, Map<String, Track> rot, Track rootPos,
                        Map<String, Track> pos, Map<String, Track> scale) {}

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
    private static final String[] HEAVY = {"rx_fold", "rx_slammed", "rx_big_hit"};
    private static final String[] MEDIUM = {"rx_gut", "rx_stagger", "rx_ribs_right", "rx_chin", "rx_ribs_left"};
    private static final String[] LIGHT = {"rx_head_right", "rx_gut", "rx_big_hit", "rx_head_left", "rx_ribs_right", "rx_chin",
            "rx_head_left", "rx_uppercut_face", "rx_ribs_left"};
    /** Ultimo golpe de cada chefe: o rodizio nao repete o mesmo duas vezes seguidas. */
    private static final Map<Integer, String> LAST_STRIKE = new HashMap<>();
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
        if (set.length > 1 && name.equals(LAST_STRIKE.get(boss.getId()))) name = set[turn++ % set.length];
        LAST_STRIKE.put(boss.getId(), name);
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
            strike = strikeIn(st.melee, lead, LAST_STRIKE.get(boss.getId()));
        } else if (st.giant && strike.startsWith("mc_")) {
            // gigante nao soca: o golpe pedido vira a varrida ou a pisada, encostando na mesma hora
            Integer c = CONTACT.get(strike);
            lead = c != null ? c : 3;
            strike = strikeIn(st.melee, lead, LAST_STRIKE.get(boss.getId()));
        }
        // golpe com preparo mais longo que a deixa: comeca adiantado, o contato cai no tick pedido
        Integer c = CONTACT.get(strike);
        int skip = lead >= 0 && c != null ? Math.max(0, c - lead) : 0;
        LAST_STRIKE.put(boss.getId(), strike);
        if (clip(strike) == null && MISSING.add(strike))
            com.dmzkicontrol.KiControlMod.LOGGER.warn("[Lutas] animacao de chefe '{}' nao existe; vai um golpe do rodizio no lugar.", strike);
        if (!play(boss, strike, skip)) attack(boss, false);
        else if (hold > 0) {
            Play pl = PLAYS.get(boss.getId());
            if (pl != null) pl.hold = Math.max(pl.hold, hold);
        } else whoosh(boss);
    }

    /**
     * Do repertorio do chefe, um golpe que encosta em "lead" ticks: vale contato ate 1 antes ou ate 4 depois
     * (esse comeca adiantado, pulando parte do preparo). Rodizio entre os que servem, sem repetir o ultimo golpe
     * do chefe se houver outro; sem nenhum, o mais perto.
     */
    private static String strikeIn(String[] set, int lead, String last) {
        String best = set[turn % set.length];
        int bestD = Integer.MAX_VALUE;
        String again = null;
        for (int k = 0; k < set.length; k++) {
            String s = set[(turn + k) % set.length];
            Integer c = CONTACT.get(s);
            if (c == null) continue;
            if (s.equals(last) && set.length > 1) {
                if (c - lead >= -1 && c - lead <= 4) again = s;
                continue;
            }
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
        // so o ultimo servia: repete em vez de errar o tempo
        return again != null ? again : best;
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
        play(e, heavy ? HEAVY[reactTurn++ % HEAVY.length] : LIGHT[reactTurn++ % LIGHT.length]);
    }

    /**
     * Reacao do DMZ ("hurt_left", "hurt_right", "hurt_top", "hurt_down"...) trocada pela nossa, pelo peso do golpe
     * (nivel do impacto da deixa): leve vira a cabeca, medio dobra ou cambaleia, forte dobra inteiro, afunda ou voa.
     */
    public static boolean hurt(Entity boss, String dmzAnim, int impact) {
        boolean heavy = impact >= 3;
        String rx = switch (dmzAnim) {
            case "hurt_left" -> heavy ? "rx_big_hit" : "rx_head_left";
            case "hurt_right" -> heavy ? "rx_big_hit" : "rx_head_right";
            case "hurt_top" -> heavy ? "rx_launched" : (reactTurn++ & 1) == 0 ? "rx_chin" : "rx_uppercut_face";
            case "hurt_top2" -> heavy ? "rx_fold" : "rx_gut";
            // o hurt_down do DMZ (corpo largado de lado) trocado pela pancada do tamanho certo
            case "hurt_down" -> heavy ? HEAVY[reactTurn++ % HEAVY.length]
                    : impact == 2 ? MEDIUM[reactTurn++ % MEDIUM.length] : LIGHT[reactTurn++ % LIGHT.length];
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

    /** Fim do cabo de guerra: a pose de ki segurada (raio, carga) acaba agora em vez de esperar o prazo. */
    public static void release(Entity boss) {
        Play pl = boss == null ? null : PLAYS.get(boss.getId());
        if (pl != null && pl.hold > pl.clip.length() * 20.0) PLAYS.remove(boss.getId());
    }

    /** A animacao existe (nossa mc_/rx_/bx_/sx_ ou do DMZ/Sparking ki./skp./combat./base./evs.). */
    public static boolean has(String name) {
        return name != null && clip(name) != null;
    }

    /** Teste: golpe tocando agora no chefe e o tick (do mundo) em que ele encosta, ou null. */
    public static Object[] contactNow(Entity boss) {
        Play pl = boss == null ? null : PLAYS.get(boss.getId());
        if (pl == null) return null;
        Integer c = CONTACT.get(pl.name);
        return new Object[]{pl.name, c == null ? Double.NaN : pl.start + c};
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
        // gigante (Oozaru, Cell Max): ruge na carga e abre a boca no disparo
        if (k == null) k = new String[][]{{"bx_roar"}, {"bx_mouth_beam"}};
        java.util.List<String> names = new java.util.ArrayList<>(java.util.Arrays.asList(k[which]));
        // nenhuma da lista existe (mod ausente): a esfera comum do DMZ
        names.add(which == 0 ? "ki.large_ball_cast" : "ki.large_ball_fire");
        for (String name : names) {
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
        LAST_STRIKE.clear();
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
        else if (pl.last >= 0) pl.paused += Math.max(0, raw - pl.last) * (1 - com.dmzkicontrol.client.anime.AnimClock.slow());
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
        // depois do fim do clipe segura o ultimo quadro (o braco do Kamehameha continua esticado no raio);
        // clipe em laco (carga, voo parado) repete enquanto a pose e segurada
        // (pose parada so com formula, como o Cell inchando: o tempo corre livre para a formula balancar)
        double t = (pl.clip.loop() && clipLen < 2 ? age : pl.clip.loop() ? age % clipLen : Math.min(age, clipLen)) / 20.0;
        java.util.Set<String> bent = new java.util.HashSet<>();
        for (String[] j : JOINTS) {
            if (processor.getBone(j[2]) == null || !pl.clip.rot().containsKey(j[1]) || !pl.clip.rot().containsKey(j[2])) continue;
            bent.add(j[0]);
            bent.add(j[2]);
            rotate(processor.getBone(j[0]), pl.clip.rot().get(j[1]), t, k);
            rotate(processor.getBone(j[2]), pl.clip.rot().get(j[2]), t, k);
        }
        for (String name : BONES) {
            if (bent.contains(name)) continue;
            rotate(processor.getBone(name), pl.clip.rot().get(name), t, k);
        }
        // o passo do golpe (o corpo vai junto com o soco): posicao do root, sem conversao, como o GeckoLib faz
        Track rp = pl.clip.rootPos();
        CoreGeoBone root = processor.getBone("root");
        if (rp != null && root != null) {
            float[] v = rp.sample(t);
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
        // posicao e escala dos outros ossos (inclinar o corpo, encolher, inchar); no gigante o passo cresce junto.
        // o corpo do DMZ (base.) vai inchando aos poucos (cerca de 3 s), nao de uma vez
        CoreGeoBone wst = processor.getBone("waist");
        float giant = wst != null ? Mth.clamp(wst.getPivotY() / 12f, 1f, 5f) : 1f;
        whole(processor, pl.clip, t, pl.name.startsWith("base.") ? k * (float) Mth.clamp(age / 60.0, 0, 1) : k, giant);
        wings(processor, t, clipLen / 20.0, k);
        tail(processor, pl.name, t, clipLen / 20.0, k);
        jaw(processor, pl.name, t, clipLen / 20.0, k);
        for (String name : STRAIGHT) {
            CoreGeoBone b = processor.getBone(name);
            if (b == null || bent.contains(name)) continue;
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

    /** Rotacao do canal no osso, como o GeckoLib faz (graus para radianos, X e Y invertidos), misturando por k. */
    private static void rotate(CoreGeoBone b, Track keys, double t, float k) {
        if (b == null || keys == null) return;
        float[] v = keys.sample(t);
        BoneSnapshot init = b.getInitialSnapshot();
        b.setRotX(Mth.lerp(k, b.getRotX(), init.getRotX() + (float) Math.toRadians(-v[0])));
        b.setRotY(Mth.lerp(k, b.getRotY(), init.getRotY() + (float) Math.toRadians(-v[1])));
        b.setRotZ(Mth.lerp(k, b.getRotZ(), init.getRotZ() + (float) Math.toRadians(v[2])));
    }

    /** Asas do Cell (alas): abrem um pouco no meio do golpe e voltam. */
    private static void wings(AnimationProcessor<?> processor, double t, double len, float k) {
        CoreGeoBone b = processor.getBone("alas");
        if (b == null || len <= 0) return;
        float o = (float) Math.sin(Math.PI * Mth.clamp(t / len, 0, 1));
        b.setRotX(Mth.lerp(k, b.getRotX(), b.getInitialSnapshot().getRotX() + (float) Math.toRadians(-12 * o)));
    }

    /** Animacao de corpo do DMZ (o Cell virando balao): posicao e escala de cada osso, como o GeckoLib faria. */
    private static void whole(AnimationProcessor<?> processor, Clip clip, double t, float k, float giant) {
        for (Map.Entry<String, Track> en : clip.pos().entrySet()) {
            if (en.getKey().equals("root")) continue;
            CoreGeoBone b = processor.getBone(en.getKey());
            if (b == null) continue;
            float[] v = en.getValue().sample(t);
            v = new float[]{v[0] * giant, v[1] * giant, v[2] * giant};
            BoneSnapshot init = b.getInitialSnapshot();
            b.setPosX(Mth.lerp(k, b.getPosX(), init.getOffsetX() + v[0]));
            b.setPosY(Mth.lerp(k, b.getPosY(), init.getOffsetY() + v[1]));
            b.setPosZ(Mth.lerp(k, b.getPosZ(), init.getOffsetZ() + v[2]));
            b.markPositionAsChanged();
        }
        for (Map.Entry<String, Track> en : clip.scale().entrySet()) {
            CoreGeoBone b = processor.getBone(en.getKey());
            if (b == null) continue;
            float[] v = en.getValue().sample(t);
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
        Map<String, Track> rot = new HashMap<>();
        JsonObject bones = o.getAsJsonObject("bones");
        java.util.List<String> wanted = new java.util.ArrayList<>(java.util.Arrays.asList(BONES));
        for (String[] j : JOINTS) {
            wanted.add(j[1]);
            wanted.add(j[2]);
        }
        for (String bone : wanted) {
            if (!bones.has(bone) || !bones.get(bone).isJsonObject()) continue;
            JsonObject bo = bones.getAsJsonObject(bone);
            Track k = bo.has("rotation") ? Track.read(bo.get("rotation")) : null;
            if (k != null) rot.put(bone, k);
        }
        Track rootPos = null;
        if (bones.has("root") && bones.get("root").isJsonObject() && bones.getAsJsonObject("root").has("position"))
            rootPos = Track.read(bones.getAsJsonObject("root").get("position"));
        // posicao e escala de todos os ossos (o Cell inchando, o corpo baixando no golpe de ki)
        Map<String, Track> pos = new HashMap<>(), scale = new HashMap<>();
        float last = 0;
        for (Map.Entry<String, JsonElement> be : bones.entrySet()) {
            if (!be.getValue().isJsonObject()) continue;
            JsonObject bo = be.getValue().getAsJsonObject();
            if (bo.has("position")) {
                Track k = Track.read(bo.get("position"));
                if (k != null) pos.put(be.getKey(), k);
            }
            if (bo.has("scale")) {
                Track k = Track.read(bo.get("scale"));
                if (k != null) scale.put(be.getKey(), k);
            }
        }
        for (Track tr : rot.values()) last = Math.max(last, tr.last());
        for (Track tr : pos.values()) last = Math.max(last, tr.last());
        for (Track tr : scale.values()) last = Math.max(last, tr.last());
        // sem animation_length, o fim e o ultimo quadro (antes virava meio segundo)
        float len = o.has("animation_length") ? o.get("animation_length").getAsFloat() : Math.max(0.05f, last);
        boolean loop = o.has("loop") && o.get("loop").isJsonPrimitive() && "true".equals(o.get("loop").getAsString());
        return new Clip(len, loop, rot, rootPos, pos, scale);
    }
}
