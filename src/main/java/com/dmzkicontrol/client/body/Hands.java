package com.dmzkicontrol.client.body;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationProcessor;

import java.util.HashMap;
import java.util.Map;

/**
 * Posicao real das maos (osso do antebraco do GeckoLib) durante as lutas: a carga do Kamehameha e a saida do feixe
 * ficam presas na mao, mesmo com o corpo girando no golpe. O modelo e compartilhado entre os bonecos, entao a
 * posicao e lida logo depois de cada um ser desenhado. Sem osso (outro modelo, renderizador diferente) volta null
 * e quem chama usa a conta aproximada.
 */
public final class Hands {
    private static final String[][] BONES = {{"right_forearm", "right_arm"}, {"left_forearm", "left_arm"}};
    /** Do cotovelo ate a mao, no espaco do osso (blocos; o antebraco do jogador tem 6 px). */
    private static final Vector3f TIP = new Vector3f(0f, -0.36f, 0f);
    /** entidade -> {ossos rastreados [direita, esquerda]}. */
    private static final Map<Integer, GeoBone[]> TRACKED = new HashMap<>();
    /** entidade -> {direita, esquerda, tick em que foi lida}. */
    private static final Map<Integer, Object[]> SEEN = new HashMap<>();

    private Hands() {}

    /** Depois das animacoes do boneco: liga o calculo de matriz nos antebracos (so durante as lutas). */
    public static void track(Entity e, AnimationProcessor<?> p) {
        if (e == null || p == null || !com.dmzkicontrol.client.encounter.EncClient.active()) return;
        GeoBone[] out = new GeoBone[2];
        for (int s = 0; s < 2; s++) {
            for (String n : BONES[s]) {
                CoreGeoBone b = p.getBone(n);
                if (b instanceof GeoBone g) {
                    g.setTrackingMatrices(true);
                    out[s] = g;
                    break;
                }
            }
        }
        TRACKED.put(e.getId(), out);
    }

    /** Logo depois do desenho do boneco: guarda onde as maos ficaram. */
    public static void capture(Entity e) {
        if (e == null || TRACKED.isEmpty()) return;
        GeoBone[] b = TRACKED.get(e.getId());
        if (b == null) return;
        Vec3[] at = new Vec3[2];
        for (int s = 0; s < 2; s++) {
            if (b[s] == null) continue;
            Vector3f v = b[s].getWorldSpaceMatrix().transformPosition(new Vector3f(TIP));
            if (!Float.isFinite(v.x) || (v.x == 0 && v.y == 0 && v.z == 0)) continue;
            Vec3 w = new Vec3(v.x, v.y, v.z);
            // matriz velha (o osso nao foi desenhado agora) fica longe do corpo: ignora
            if (w.distanceToSqr(e.position()) > Math.pow(e.getBbHeight() * 1.5 + 2, 2)) continue;
            at[s] = w;
        }
        SEEN.put(e.getId(), new Object[]{at[0], at[1], e.level().getGameTime()});
    }

    /** Ponto entre as duas maos (ou a que existir); null se nao foi visto nos ultimos 3 ticks. */
    public static Vec3 between(Entity e) {
        Object[] s = e == null ? null : SEEN.get(e.getId());
        if (s == null || e.level().getGameTime() - (long) s[2] > 3) return null;
        Vec3 r = (Vec3) s[0], l = (Vec3) s[1];
        if (r != null && l != null) return r.add(l).scale(0.5);
        return r != null ? r : l;
    }

    public static Vec3 hand(Entity e, boolean right) {
        Object[] s = e == null ? null : SEEN.get(e.getId());
        if (s == null || e.level().getGameTime() - (long) s[2] > 3) return null;
        return (Vec3) s[right ? 0 : 1];
    }

    public static void clear() {
        for (GeoBone[] b : TRACKED.values()) for (GeoBone g : b) if (g != null) g.setTrackingMatrices(false);
        TRACKED.clear();
        SEEN.clear();
    }
}
