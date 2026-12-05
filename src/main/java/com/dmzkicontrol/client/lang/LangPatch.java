package com.dmzkicontrol.client.lang;

import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Nomes das formas no menu radial que vem errados de fora: as traducoes do DragonMineZ baixadas da internet
 * chamam o Sinal do Instinto Superior e o do Ultra Ego os dois de "Presságio", e algumas formas (como
 * "ultrainstinct.true") nem tem nome e aparecem como a chave crua. As traducoes do DMZ ficam acima de tudo, entao
 * a correcao entra por cima da lingua carregada, depois de cada recarga.
 */
public final class LangPatch {
    private static final String FORM = "race.dragonminez.stack.form.";
    /** Saiyajin do Futuro (4.35): o que a raca nao traduz por conta propria usa o texto do Saiyajin. */
    private static final String FUTURE = "race.dragonminez.futuresaiyan.";
    private static final String SAIYAN = "race.dragonminez.saiyan.";
    private static final Map<String, String> PT = new HashMap<>();
    private static final Map<String, String> EN = new HashMap<>();

    static {
        PT.put(FORM + "ultrainstinct.sign", "Instinto Presságio");
        PT.put(FORM + "ultrainstinct.mastered", "Instinto Completo");
        PT.put(FORM + "ultrainstinct.true", "Instinto Verdadeiro");
        PT.put(FORM + "ultraego.sign", "Ego Presságio");
        PT.put(FORM + "ultraego.mastered", "Ultra Ego");
        EN.put(FORM + "ultrainstinct.sign", "UI Sign");
        EN.put(FORM + "ultrainstinct.mastered", "Mastered UI");
        EN.put(FORM + "ultrainstinct.true", "True UI");
        EN.put(FORM + "ultraego.sign", "Ego Sign");
        EN.put(FORM + "ultraego.mastered", "Ultra Ego");
        // 5.12: Instinto e Ultra Ego como formas normais do Saiyajin e do Saiyajin do Futuro
        for (String race : new String[]{SAIYAN, FUTURE}) {
            PT.put(race + "group.instinctforms", "Instinto Superior");
            PT.put(race + "form.instinctforms.sign", "Instinto Presságio");
            PT.put(race + "form.instinctforms.mastered", "Instinto Completo");
            PT.put(race + "group.egoforms", "Ultra Ego");
            PT.put(race + "form.egoforms.sign", "Ego Presságio");
            PT.put(race + "form.egoforms.mastered", "Ultra Ego");
            EN.put(race + "group.instinctforms", "Ultra Instinct");
            EN.put(race + "form.instinctforms.sign", "UI Sign");
            EN.put(race + "form.instinctforms.mastered", "Mastered UI");
            EN.put(race + "group.egoforms", "Ultra Ego");
            EN.put(race + "form.egoforms.sign", "Ego Sign");
            EN.put(race + "form.egoforms.mastered", "Ultra Ego");
        }
    }

    private LangPatch() {}

    /** Poe a correcao por cima da lingua atual (se ainda nao estiver). */
    public static void apply() {
        Language cur = Language.getInstance();
        if (cur instanceof Patched) {
            // o I18n guarda a lingua dele a parte (o menu do Sparking pergunta por ela se a chave existe)
            if (!(i18n() instanceof Patched)) setI18n(cur);
            return;
        }
        String code = "en_us";
        try {
            code = Minecraft.getInstance().getLanguageManager().getSelected().toLowerCase(Locale.ROOT);
        } catch (Throwable ignored) {
        }
        Patched p = new Patched(cur, code.startsWith("pt") ? PT : EN);
        Language.inject(p);
        setI18n(p);
    }

    /** {@code I18n.language} (5.14.1): o {@code I18n.exists} do menu do Sparking lia a lingua sem a correcao e mostrava
     *  o grupo cru ("egoforms"). O campo e estatico e privado (nome ofuscado): achado pelo tipo. */
    private static java.lang.reflect.Field i18nField() {
        for (java.lang.reflect.Field f : net.minecraft.client.resources.language.I18n.class.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && Language.class.isAssignableFrom(f.getType())) {
                f.setAccessible(true);
                return f;
            }
        }
        return null;
    }

    private static Object i18n() {
        try {
            java.lang.reflect.Field f = i18nField();
            return f == null ? null : f.get(null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void setI18n(Language l) {
        try {
            java.lang.reflect.Field f = i18nField();
            if (f != null) f.set(null, l);
        } catch (Throwable ignored) {
        }
    }

    private static final class Patched extends Language {
        private final Language base;
        private final Map<String, String> fix;

        Patched(Language base, Map<String, String> fix) {
            this.base = base;
            this.fix = fix;
        }

        @Override
        public String getOrDefault(String key, String fallback) {
            String f = fix.get(key);
            if (f != null) return f;
            if (key.startsWith(FORM) && !base.has(key)) return pretty(key.substring(key.lastIndexOf('.') + 1));
            if (key.startsWith(FUTURE) && !base.has(key)) {
                String s = SAIYAN + key.substring(FUTURE.length());
                if (base.has(s)) return base.getOrDefault(s, fallback);
            }
            return base.getOrDefault(key, fallback);
        }

        @Override
        public boolean has(String key) {
            return fix.containsKey(key) || base.has(key) || key.startsWith(FORM)
                    || (key.startsWith(FUTURE) && base.has(SAIYAN + key.substring(FUTURE.length())));
        }

        @Override
        public boolean isDefaultRightToLeft() {
            return base.isDefaultRightToLeft();
        }

        @Override
        public FormattedCharSequence getVisualOrder(FormattedText text) {
            return base.getVisualOrder(text);
        }
    }

    /** "supersaiyanblue" -> "Supersaiyanblue"; "true" -> "True": melhor que a chave crua. */
    private static String pretty(String s) {
        if (s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1).replace('_', ' ');
    }
}
