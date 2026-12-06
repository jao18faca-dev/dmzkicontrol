package com.dmzkicontrol.control;

import com.dmzkicontrol.config.KiControlConfig;
import com.dragonminez.common.config.FormConfig;
import com.dragonminez.common.stats.StatsData;

import java.util.Map;

/**
 * Poder de luta mostrado pela forma, como no anime: o DMZ sobe o numero so o tanto que a forma sobe os status (SSJ
 * x1,5 ou parecido); aqui, so na tela, esse aumento sai e entra o da tabela (SSJ x50 do poder base). Os status e as
 * contas do jogo nao mudam.
 */
public final class FormPower {
    private FormPower() {}

    /** Fator a aplicar no poder de luta que o DMZ calculou (1 sem forma, ou forma fora da tabela). */
    public static double displayFactor(StatsData d) {
        try {
            KiControlConfig cfg = KiControlConfig.get();
            if (!cfg.formBattlePower || d == null) return 1.0;
            Map<String, Double> table = cfg.formBattlePowerMultipliers;
            if (table == null || table.isEmpty()) return 1.0;
            var c = d.getCharacter();
            double k = 1.0;
            if (c.hasActiveForm() && c.getActiveForm() != null)
                k *= swap(table, c.getActiveFormGroup(), c.getActiveForm(), c.getActiveFormData());
            if (c.hasActiveStackForm() && c.getActiveStackForm() != null)
                k *= swap(table, c.getActiveStackFormGroup(), c.getActiveStackForm(), c.getActiveStackFormData());
            return Double.isFinite(k) && k > 0 ? k : 1.0;
        } catch (Throwable t) {
            return 1.0;
        }
    }

    /** Tira o aumento da forma no DMZ (media dos multiplicadores de status dela) e poe o do anime. */
    private static double swap(Map<String, Double> table, String group, String form, FormConfig.FormData data) {
        Double canon = table.get(key(group, form));
        if (canon == null) canon = table.get(key(null, form));
        if (canon == null || canon <= 0) return 1.0;
        double dmz = statAverage(data);
        return canon / Math.max(1e-3, dmz);
    }

    private static String key(String group, String form) {
        String f = form.toLowerCase(java.util.Locale.ROOT);
        return group == null ? f : group.toLowerCase(java.util.Locale.ROOT) + "." + f;
    }

    private static double statAverage(FormConfig.FormData f) {
        if (f == null) return 1.0;
        double sum = 0;
        int n = 0;
        for (Double v : new Double[]{f.getStrMultiplier(), f.getSkpMultiplier(), f.getDefMultiplier(), f.getVitMultiplier(),
                f.getPwrMultiplier(), f.getEneMultiplier()}) {
            if (v == null || v <= 0) continue;
            sum += v;
            n++;
        }
        return n == 0 ? 1.0 : sum / n;
    }
}
