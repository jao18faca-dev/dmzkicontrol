package com.dmzkicontrol.client.body;

import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationProcessor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Pedaco arrancado do chefe na cena (as maos do Androide 19 que o Vegeta arranca): o osso some ate a cena acabar.
 * O modelo e compartilhado entre os bonecos, entao cada um que e desenhado tem os ossos escondidos ou mostrados de
 * novo (so os que ja foram escondidos alguma vez).
 */
public final class Maim {
    private static final Map<Integer, Set<String>> GONE = new HashMap<>();
    /** Ossos que ja foram escondidos em alguma cena (voltam a aparecer nos outros bonecos). */
    private static final Set<String> TOUCHED = new HashSet<>();

    private Maim() {}

    public static void cut(Entity e, String bone) {
        if (e == null) return;
        GONE.computeIfAbsent(e.getId(), k -> new HashSet<>()).add(bone);
        TOUCHED.add(bone);
    }

    public static void apply(Entity e, AnimationProcessor<?> p) {
        if (TOUCHED.isEmpty() || e == null || p == null) return;
        Set<String> gone = GONE.get(e.getId());
        for (String n : TOUCHED) {
            CoreGeoBone b = p.getBone(n);
            if (b != null) b.setHidden(gone != null && gone.contains(n));
        }
    }

    /** Fim da cena: tudo volta (os ossos sao mostrados no proximo desenho de cada boneco). */
    public static void clear() {
        GONE.clear();
    }
}
