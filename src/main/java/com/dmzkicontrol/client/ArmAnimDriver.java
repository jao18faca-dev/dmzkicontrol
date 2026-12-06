package com.dmzkicontrol.client;

import com.dmzkicontrol.KiControlMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.HashMap;
import java.util.Map;

/**
 * Controlador de animacao proprio do add-on, colocado POR ULTIMO no modelo do jogador do DMZ.
 *
 * <p>O DMZ tem varios controladores (movimento, voo, pose, ki...) e o ultimo a mexer num osso vence.
 * As poses do Arco de Ki e do laser cerealiano rodam aqui, entao sempre aparecem, inclusive voando.
 * As animacoes so mexem nos bracos, entao a pose de voo/corpo do DMZ continua valendo no resto.
 */
public final class ArmAnimDriver {
    private static final String CONTROLLER = "dmzkicontrol_arms";
    public static final String BOW_CAST = "dmzkicontrol.kibow_cast";
    public static final String BOW_FIRE = "dmzkicontrol.kibow_fire";
    public static final String LASER = "dmzkicontrol.laser_fire";
    public static final String LASER_AIM = "dmzkicontrol.laser_aim";

    /** Variavel Molang usada nas animacoes da mira: inclinacao do corpo (graus) que o braco desconta. */
    public static final String BODY_PITCH = "variable.dmzk_body_pitch";

    /** Inclinacao do tronco nas animacoes de voo do DMZ (root + waist), para o braco apontar para frente. */
    @SuppressWarnings({"rawtypes"})
    private static double bodyPitch(AnimatableManager manager) {
        try {
            for (Object o : manager.getAnimationControllers().values()) {
                AnimationController c = (AnimationController) o;
                if (CONTROLLER.equals(c.getName()) || c.getCurrentAnimation() == null) continue;
                String name = c.getCurrentAnimation().animation().name();
                if (name == null) continue;
                if (name.contains("fly_fast")) return 75.0;
                if (name.contains("fly_front")) return 20.0;
                if (name.contains("flyback") || name.contains("fly_back")) return 10.0;
                if (name.contains("fly_left") || name.contains("fly_right")) return 15.0;
            }
        } catch (Throwable ignored) {
        }
        return 0.0;
    }

    /** entityId -> {animacao, tick final, numero do pedido}. */
    private static final Map<Integer, Object[]> REQUESTS = new HashMap<>();
    private static int serial;
    /** Poses de golpe (tocam uma vez e seguram o ultimo quadro); as outras ficam em loop. */
    /** Animacoes do DMZ que ficam em loop (o resto toca uma vez e segura). */
    private static final java.util.Set<String> DMZ_LOOPS = java.util.Set.of(
            "base.block", "base.fly_idle", "base.fly_fast", "base.flyback", "base.ki_charge", "ki.kameha_fire", "evs.rage_scream");
    private static final java.util.Set<String> ONE_SHOT = java.util.Set.of(
            "dmzkicontrol.cs.dodge_left", "dmzkicontrol.cs.dodge_right", "dmzkicontrol.cs.deflect", "dmzkicontrol.cs.hit_recoil",
            "dmzkicontrol.cs.combo_jab", "dmzkicontrol.cs.combo_hook", "dmzkicontrol.cs.combo_kick", "dmzkicontrol.cs.double_axe");
    private static boolean warned;

    private ArmAnimDriver() {}

    /** Toca uma animacao "de uma vez" (disparo) por {@code ticks}. */
    public static void play(AbstractClientPlayer p, String anim, int ticks) {
        if (p.level() == null) return;
        REQUESTS.put(p.getId(), new Object[]{anim, p.level().getGameTime() + ticks, ++serial});
        attach(p);
    }

    public static void clear() {
        REQUESTS.clear();
    }

    /** Solta a pose pedida deste jogador (volta a guarda/idle) se ainda faltarem mais de {@code minLeft} ticks. */
    public static void stop(Entity e, int minLeft) {
        if (e == null || e.level() == null) return;
        Object[] r = REQUESTS.get(e.getId());
        if (r != null && (long) r[1] - e.level().getGameTime() > minLeft) REQUESTS.remove(e.getId());
    }

    /** Numero do pedido em andamento (o mesmo golpe duas vezes seguidas recomeca a animacao). */
    private static int currentSerial(AbstractClientPlayer p) {
        Object[] req = REQUESTS.get(p.getId());
        return req == null ? 0 : (int) req[2];
    }

    /** O que este jogador deve mostrar agora (null = nada, o DMZ cuida dos bracos). */
    private static String current(AbstractClientPlayer p) {
        Object[] req = REQUESTS.get(p.getId());
        if (req != null) {
            long now = p.level().getGameTime();
            if (now <= (long) req[1]) return (String) req[0];
            REQUESTS.remove(p.getId());
        }
        if (KiBowRenderer.isCharging(p)) return BOW_CAST;
        // dentro de uma luta, entre um golpe e outro fica na guarda (antes voltava de estalo para a pose do DMZ
        // e dava um "tranco" no boneco entre os golpes)
        if (inEncounter(p)) {
            // descanso da batida (voando contra o inimigo = inclinado com o punho armado), senao a guarda
            try {
                String idle = com.dmzkicontrol.client.encounter.EncClient.state().beat().idle;
                // pose de voo so enquanto ele esta mesmo voando para a frente; parado no ar volta a guarda
                if (idle != null && p.getDeltaMovement().horizontalDistanceSqr() > 0.04) return idle;
            } catch (Throwable ignored) {
            }
            return ENC_IDLE;
        }
        return null;
    }

    private static final String ENC_IDLE = "dmzkicontrol.cs.dbz_guard";

    /** Desaceleracao da batida atual da luta (cada tipo de batida tem o seu ritmo). */
    private static double beatTempo() {
        try {
            var b = com.dmzkicontrol.client.encounter.EncClient.state().beat();
            return b == null ? 1.0 : Math.max(1.0, b.tempo);
        } catch (Throwable t) {
            return 1.0;
        }
    }

    /** O jogador esta numa cena de luta (mesmo na janela de transformacao). */
    private static boolean encPose(AbstractClientPlayer p) {
        try {
            com.dmzkicontrol.client.encounter.EncClient.State s = com.dmzkicontrol.client.encounter.EncClient.state();
            if (s == null || s.players == null) return false;
            for (int id : s.players) if (id == p.getId()) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean inEncounter(AbstractClientPlayer p) {
        try {
            com.dmzkicontrol.client.encounter.EncClient.State s = com.dmzkicontrol.client.encounter.EncClient.state();
            if (s == null || s.players == null) return false;
            // na janela de transformacao o DMZ anima o corpo (carregar ki, transformar)
            var b = s.beat();
            if (b != null && b.kind == com.dmzkicontrol.encounter.EncScript.Kind.CHARGE) return false;
            for (int id : s.players) if (id == p.getId()) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** Garante o nosso controlador no gerenciador de animacoes do jogador (criado quando ele e renderizado). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void attach(Entity e) {
        if (!(e instanceof AbstractClientPlayer p) || !(((Object) p) instanceof GeoAnimatable geo)) return;
        try {
            AnimatableManager manager = geo.getAnimatableInstanceCache().getManagerForId(p.getId());
            if (manager == null) return;
            Map controllers = manager.getAnimationControllers();
            if (controllers.containsKey(CONTROLLER)) return;
            String[] last = {null};
            int[] lastSerial = {0};
            AnimationController controller = new AnimationController(geo, CONTROLLER, 3, state -> {
                String want = current(p);
                // o braco da mira segue o olhar; voando, desconta a inclinacao do corpo da animacao de voo do DMZ
                double pitch = want != null && want.startsWith("dmzkicontrol.laser") ? bodyPitch(manager) : 0.0;
                software.bernie.geckolib.core.molang.MolangParser.INSTANCE.setValue(BODY_PITCH, () -> pitch);
                if (want == null) {
                    last[0] = null;
                    return PlayState.STOP;
                }
                int ser = currentSerial(p);
                // nas lutas tudo roda mais devagar (mesmo fator do roteiro): o golpe acompanha o tempo da cena
                boolean dmzAnim = !want.startsWith("dmzkicontrol.");
                // golpes "dbz_" (feitos no Blockbench) entram como golpe; a guarda e a defesa ficam paradas
                boolean dbz = want.startsWith("dmzkicontrol.cs.dbz_");
                boolean dbzStrike = (dbz && !want.endsWith("_guard") && !want.endsWith("_block") && !want.endsWith("_loop"))
                        || want.startsWith("dmzkicontrol.cs.o_") || want.startsWith("dmzkicontrol.cs.mc_") || want.startsWith("dmzkicontrol.cs.sx_") || want.startsWith("dmzkicontrol.cs.rx_");
                boolean looping = DMZ_LOOPS.contains(want) || want.equals("dmzkicontrol.cs.dbz_guard") || (dbz && want.endsWith("_loop"))
                        || (want.startsWith("dmzkicontrol.cs.") && !dbz && !dbzStrike && !ONE_SHOT.contains(want));
                boolean strike = ONE_SHOT.contains(want) || dbzStrike || (dmzAnim && !looping);
                boolean snap = want.contains("dodge") || want.contains("recoil") || want.contains("deflect") || want.startsWith("dmzkicontrol.cs.rx_");
                if (!want.equals(last[0]) || (strike && ser != lastSerial[0])) {
                    lastSerial[0] = ser;
                    // velocidade decidida uma vez, no comeco da animacao: trocar no meio (a cada trecho da cena)
                    // fazia a animacao que estava tocando pular de quadro. Golpe, desvio e reacao no tempo
                    // certo (o contato bate com o som); so as poses de cena seguem o ritmo do roteiro.
                    double tempo = encPose(p) ? beatTempo() : 1.0;
                    state.getController().setAnimationSpeed(snap || strike ? 1.0 : 1.0 / tempo);
                    // reacao entra de estalo (o golpe empurra); golpe rapido; pose de cena mesclando devagar
                    state.getController().transitionLength(snap ? 1 : strike ? 2 : looping ? 4 : 3);
                    RawAnimation raw = looping ? RawAnimation.begin().thenLoop(want)
                            : strike ? RawAnimation.begin().thenPlayAndHold(want)
                            : want.contains("_fire") ? RawAnimation.begin().thenPlay(want) : RawAnimation.begin().thenPlayAndHold(want);
                    state.getController().setAnimation(raw);
                    state.getController().forceAnimationReset();
                    last[0] = want;
                }
                return PlayState.CONTINUE;
            });
            controllers.put(CONTROLLER, controller);
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                KiControlMod.LOGGER.warn("Nao consegui adicionar o controlador de animacao dos bracos ({}).", t.toString());
            }
        }
    }

    /** A cada tick: garante o controlador em quem esta perto e limpa pedidos vencidos. */
    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { REQUESTS.clear(); return; }
        SealAnimations.ensureInjected();
        for (AbstractClientPlayer p : mc.level.players()) attach(p);
        long now = mc.level.getGameTime();
        // congelamento do impacto: a animacao para junto (AnimClock), entao o pedido tambem nao corre; antes o
        // golpe de 8 ticks com 5 de congelamento sumia na metade e parecia que a animacao nem tinha saido
        for (Map.Entry<Integer, Object[]> en : REQUESTS.entrySet()) {
            Entity who = mc.level.getEntity(en.getKey());
            try {
                if (who != null && com.dmzkicontrol.client.anime.AnimeFx.stopped(who, 0f)) en.getValue()[1] = (long) en.getValue()[1] + 1;
            } catch (Throwable ignored) {
            }
        }
        REQUESTS.entrySet().removeIf(en -> now > (long) en.getValue()[1] + 1);
        hitReactions(mc, now);
    }

    /** Reacoes de quem apanha no combate aberto, em rodizio (cabeca, estomago, costelas, queixo). */
    private static final String[] HIT_RX = {"rx_head_right", "rx_gut", "rx_big_hit", "rx_head_left", "rx_ribs_right", "rx_chin",
            "rx_uppercut_face", "rx_ribs_left"};
    private static final int[] HIT_RX_TICKS = {12, 15, 14, 12, 14, 15, 14, 14};
    private static final Map<Integer, Long> LAST_HIT = new HashMap<>();
    private static int hitTurn;

    /**
     * Fora das cenas o jogador so piscava vermelho ao apanhar de um inimigo: agora o corpo reage ao golpe.
     * So quando ha um inimigo colado (queda, fogo e afins continuam sem reacao); nas lutas o roteiro cuida.
     */
    /**
     * Golpe do combate aberto em um jogador (de outro jogador ou de um inimigo, pelo pacote do servidor). Sem
     * isto, no jogador x jogador quem apanhava nao reagia (o hitReactions so olha inimigos por perto).
     */
    public static void react(AbstractClientPlayer p, boolean heavy) {
        Minecraft mc = Minecraft.getInstance();
        if (p == null || mc.level == null || com.dmzkicontrol.client.encounter.EncClient.active()) return;
        long now = mc.level.getGameTime();
        Long last = LAST_HIT.get(p.getId());
        if (!heavy && last != null && now - last < 4 && now >= last) return;
        LAST_HIT.put(p.getId(), now);
        if (heavy) {
            play(p, "dmzkicontrol.cs.rx_stagger", 19);
        } else {
            int i = hitTurn++ % HIT_RX.length;
            play(p, "dmzkicontrol.cs." + HIT_RX[i], HIT_RX_TICKS[i]);
        }
    }

    private static void hitReactions(Minecraft mc, long now) {
        if (com.dmzkicontrol.client.encounter.EncClient.active()) return;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.hurtDuration <= 0 || p.hurtTime < p.hurtDuration - 1) continue;
            Long last = LAST_HIT.get(p.getId());
            if (last != null && now - last < 4 && now >= last) continue;
            LAST_HIT.put(p.getId(), now);
            boolean foe = !mc.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(4.0)).isEmpty();
            if (!foe) continue;
            int i = hitTurn++ % HIT_RX.length;
            play(p, "dmzkicontrol.cs." + HIT_RX[i], HIT_RX_TICKS[i]);
        }
        if (LAST_HIT.size() > 64) LAST_HIT.clear();
    }
}
