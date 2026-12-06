package com.dmzkicontrol.client.anime;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/**
 * Relogio de animacao de cada lutador (GeckoLib). No congelamento do impacto o tempo da animacao dele para de
 * andar e, quando solta, segue do mesmo quadro. Antes a pose era fotografada e o relogio continuava: ao soltar,
 * o golpe e a reacao pulavam para a frente (o "travado" entre os golpes).
 *
 * <p>Vale para todos os controladores do boneco (os do DMZ, o nosso e a reacao do chefe), porque o tempo e
 * trocado antes de chegar neles (mixin no GeoModel).
 */
public final class AnimClock {
    /** entidade -> {ultimo tempo cru, tempo parado acumulado}. */
    private static final Map<Integer, double[]> CLOCKS = new HashMap<>();

    /** Teste (/dmzlento): fator do tempo das animacoes (1 = normal). So o desenho fica lento; o jogo nao. */
    private static double slow = 1.0;

    private AnimClock() {}

    public static double slow() {
        return slow;
    }

    public static void slow(double k) {
        slow = Math.max(0.02, Math.min(1.0, k));
    }

    /** Tempo que os controladores do GeckoLib devem ver para este boneco agora. */
    public static double adjust(Object animatable, double raw) {
        if (!(animatable instanceof Entity e)) return raw;
        boolean stop;
        try {
            stop = AnimeFx.stopped(e, Minecraft.getInstance().getFrameTime());
        } catch (Throwable t) {
            stop = false;
        }
        double[] c = CLOCKS.get(e.getId());
        if (c == null) {
            if (!stop && slow >= 1.0) return raw;
            c = new double[]{raw, 0};
            CLOCKS.put(e.getId(), c);
        }
        double dt = raw - c[0];
        // o tempo do GeckoLib e por modelo: saltos grandes (outro boneco saiu da tela) nao contam como pausa
        if (dt < 0 || dt > 10) dt = 0;
        if (stop) c[1] += dt;
        else if (slow < 1.0) c[1] += dt * (1 - slow);
        c[0] = raw;
        return raw - c[1];
    }

    /** Tira relogios de quem saiu do mundo. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            CLOCKS.clear();
            return;
        }
        if (CLOCKS.isEmpty() || mc.level.getGameTime() % 100 != 0) return;
        CLOCKS.keySet().removeIf(id -> mc.level.getEntity(id) == null);
    }
}
