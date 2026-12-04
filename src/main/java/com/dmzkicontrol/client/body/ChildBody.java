package com.dmzkicontrol.client.body;

import com.dmzkicontrol.story.AgeScaled;

/** Corpo de crianca no desenho (4.34): peito reto enquanto o personagem e crianca na historia. */
public final class ChildBody {
    private ChildBody() {}

    public static float chest(com.dragonminez.common.stats.character.Character c) {
        float v = c.getBoobScale();
        try {
            if (((Object) c) instanceof AgeScaled a && a.dmzkicontrol$ageScale() < 0.999f) return 0f;
        } catch (Throwable ignored) {
        }
        return v;
    }
}
