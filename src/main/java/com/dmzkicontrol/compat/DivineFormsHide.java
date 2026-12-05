package com.dmzkicontrol.compat;

import com.dmzkicontrol.config.KiControlConfig;
import com.dragonminez.common.config.FormConfig;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Arvore de formas (5.14.1): o Sinal e o Completo do Instinto e o Ultra Ego que viraram formas normais (5.12.0) ficam
 * no stack trancados ({@code unlockOnSkillLevel} 99, {@code race.DivineFormsInstaller.LOCKED}) e apareciam la de novo,
 * duplicados. Aqui eles saem da arvore do DMZ ({@code mixin.client.DmzFormTreeMixin}) e da do Sparking
 * ({@code mixin.client.SparkingFormTreeMixin}); grupo do stack que fica vazio some.
 */
public final class DivineFormsHide {
    /** Mesmo valor de {@code DivineFormsInstaller.LOCKED}. */
    private static final int LOCKED = 99;

    private DivineFormsHide() {}

    private static boolean on() {
        try {
            KiControlConfig.DivineForms d = KiControlConfig.get().divineForms;
            return d != null && d.normalForms;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hidden(Object o) {
        if (!(o instanceof FormConfig.FormData f)) return false;
        try {
            Integer l = f.getUnlockOnSkillLevel();
            return l != null && l == LOCKED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Formas que continuam na arvore. */
    public static <T> Collection<T> visible(Collection<T> forms) {
        if (forms == null || !on()) return forms;
        List<T> out = new ArrayList<>(forms.size());
        for (T f : forms) if (!hidden(f)) out.add(f);
        return out;
    }

    /** Tira as trancadas das listas por grupo (e o grupo que fica vazio). */
    public static void filter(Map<String, ? extends List<?>> groups) {
        if (groups == null || !on()) return;
        try {
            for (Iterator<? extends Map.Entry<String, ? extends List<?>>> it = groups.entrySet().iterator(); it.hasNext(); ) {
                List<?> l = it.next().getValue();
                if (l == null) continue;
                boolean any = false;
                for (Object o : l) if (hidden(o)) { any = true; break; }
                if (!any) continue;
                l.removeIf(DivineFormsHide::hidden);
                if (l.isEmpty()) it.remove();
            }
        } catch (Throwable ignored) {
            // lista sem remover: fica como o mod deixou
        }
    }
}
