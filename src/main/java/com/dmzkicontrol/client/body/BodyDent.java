package com.dmzkicontrol.client.body;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationProcessor;

import java.util.HashMap;
import java.util.Map;

/**
 * Corpo que afunda com o golpe: o modelo do chefe tem a barriga separada do peito (osso "belly", no pacote de
 * corpos do add-on). Num soco no estomago a barriga entra, o corpo alarga dos lados, treme segurando e volta
 * com um pequeno rebote. So no cliente, so a imagem.
 */
public final class BodyDent {
    /** entidade -> {tick do golpe, forca 0..1, duracao em ticks}. */
    private static final Map<Integer, double[]> DENTS = new HashMap<>();

    private BodyDent() {}

    public static void hit(Entity e, float strength, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (e == null || mc.level == null) return;
        DENTS.put(e.getId(), new double[]{mc.level.getGameTime(), Math.max(0.1, Math.min(1.5, strength)), Math.max(8, ticks)});
    }

    public static void clear() {
        DENTS.clear();
    }

    /** Chamado depois das animacoes do DMZ, a cada quadro: aplica a deformacao na barriga. */
    public static void apply(Entity e, AnimationProcessor<?> processor, float partial) {
        if (DENTS.isEmpty() || e == null) return;
        double[] d = DENTS.get(e.getId());
        CoreGeoBone belly = processor.getBone("belly");
        if (belly == null) return;
        if (d == null) {
            belly.setPosZ(0);
            belly.setScaleX(1);
            belly.setScaleY(1);
            return;
        }
        double age = e.level().getGameTime() + partial - d[0];
        double dur = d[2];
        if (age > dur + 1) {
            DENTS.remove(e.getId());
            belly.setPosZ(0);
            belly.setScaleX(1);
            belly.setScaleY(1);
            return;
        }
        double k;
        if (age < 2) k = age / 2.0;                                    // entra de estalo
        else if (age < dur * 0.6) k = 1 + 0.06 * Math.sin(age * 2.6);  // segura tremendo
        else {
            double u = (age - dur * 0.6) / (dur * 0.4);               // volta com rebote
            k = (1 - u) * (1 - u) - 0.18 * Math.sin(u * Math.PI) * (1 - u);
        }
        k *= d[1];
        // frente do modelo e -z: afundar = empurrar para +z; alarga dos lados e achata um pouco
        belly.setPosZ((float) (2.6 * k));
        belly.setScaleX((float) (1 + 0.14 * k));
        belly.setScaleY((float) (1 - 0.08 * k));
    }
}
