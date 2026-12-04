package com.dmzkicontrol.mixin;

import com.dmzkicontrol.story.AgeScaled;
import com.dragonminez.common.config.FormConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;

/**
 * Idade do jogador na historia (4.34): crianca no comeco do Dragon Ball, adulto depois do treino com o Kami. A escala
 * do modelo do DMZ (desenho, caixa de colisao, altura dos olhos) sai toda daqui; formas gigantes (Oozaru, SSJ4)
 * continuam do tamanho de adulto, como o Sparking faz no GT.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.common.stats.character.Character", remap = false)
public abstract class CharacterAgeMixin implements AgeScaled {
    @Unique
    private float dmzkicontrol$age = 1f;

    @Override
    public float dmzkicontrol$ageScale() {
        return dmzkicontrol$age <= 0f ? 1f : dmzkicontrol$age;
    }

    @Override
    public void dmzkicontrol$setAgeScale(float scale) {
        dmzkicontrol$age = scale;
    }

    @Inject(method = "getModelScalingFor", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void dmzkicontrol$ageSize(FormConfig.FormData form, FormConfig.FormData stack, CallbackInfoReturnable<Float[]> cir) {
        try {
            float k = dmzkicontrol$ageScale();
            if (k >= 0.999f) return;
            if (dmzkicontrol$adult(form) || dmzkicontrol$adult(stack)) return;
            Float[] in = cir.getReturnValue();
            if (in == null) return;
            Float[] out = in.clone();
            for (int i = 0; i < out.length; i++) if (out[i] != null) out[i] = out[i] * k;
            cir.setReturnValue(out);
        } catch (Throwable ignored) {
        }
    }

    @Unique
    private static boolean dmzkicontrol$adult(FormConfig.FormData f) {
        if (f == null) return false;
        return dmzkicontrol$giant(f.getName()) || dmzkicontrol$giant(f.getCustomModel());
    }

    @Unique
    private static boolean dmzkicontrol$giant(String s) {
        if (s == null) return false;
        String t = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return t.contains("oozaru") || t.contains("ozaru") || t.contains("ssj4") || t.contains("supersaiyan4");
    }
}
