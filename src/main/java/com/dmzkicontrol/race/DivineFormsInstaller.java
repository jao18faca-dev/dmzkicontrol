package com.dmzkicontrol.race;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.compat.DivineForms;
import com.dmzkicontrol.config.KiControlConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Instinto Superior e Ultra Ego como formas normais (5.12.0, pedido do dono: "estao atras do mistico"; "faz o instinto
 * superior ser uma forma normal ate o masterizado, ai o verdadeiro e stack"; "o ultra ego nao e stack").
 * <ul>
 *     <li>Saiyajin e Saiyajin do Futuro ganham os grupos {@code instinctforms} (Pressagio, Completo; formType
 *     {@code ultrainstinct}, mesma habilidade do DMZ) e {@code egoforms} (Pressagio, Ultra Ego; formType
 *     {@code ultraego}), com o visual das formas somadas e multiplicadores acima do Blue Evolution: no corpo base
 *     ficam bem acima do Mistico (x2), e o Mistico ainda soma por cima.</li>
 *     <li>No stack ({@code forms/ultrainstinct.json}, {@code forms/ultraego.json}) Pressagio/Completo/Ego ficam
 *     trancados ({@code unlockOnSkillLevel} 99) em vez de apagados: o Noea e o Sparking poem de volta forma que falta.
 *     O Instinto Verdadeiro fica no stack e passa a pedir o dominio do Completo normal.</li>
 * </ul>
 * Grupos novos com nomes proprios: o {@code InstinctEgoStack} do Sparking so mexe nos nomes antigos dele
 * ({@code ultrainstinctform}/{@code ultraegoform}). Os grupos sao criados uma vez (estado {@code divineForms.<raca>} em
 * {@code config/dmzkicontrol_state.json}): se o dono apagar, nao voltam. Desligar {@code divineForms.normalForms}
 * destranca o stack de novo.
 */
final class DivineFormsInstaller {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    /** Trancado: nenhum jogador chega neste nivel da habilidade. */
    static final int LOCKED = 99;

    /** Forma normal: str/skp/pwr, def, velocidade, ataque, gasto de ki, nivel da habilidade. */
    private record Tune(double mul, double def, double speed, double attack, double drain, int level) {}

    private static final Tune UI_SIGN = new Tune(7.4, 6.0, 1.35, 1.25, 0.30, 1);
    private static final Tune UI_MASTERED = new Tune(8.6, 7.2, 1.5, 1.4, 0.36, 2);
    private static final Tune UE_SIGN = new Tune(7.8, 5.4, 1.25, 1.2, 0.32, 1);
    private static final Tune UE_MASTERED = new Tune(9.0, 6.2, 1.35, 1.32, 0.40, 2);

    private DivineFormsInstaller() {}

    static boolean run(Path dmz) {
        KiControlConfig cfg = KiControlConfig.get();
        boolean on = cfg.divineForms == null || cfg.divineForms.normalForms;
        boolean changed = false;
        try {
            Path ui = dmz.resolve("forms").resolve("ultrainstinct.json");
            Path ue = dmz.resolve("forms").resolve("ultraego.json");
            if (on) {
                String future = cfg.futureSaiyan == null || cfg.futureSaiyan.raceKey == null || cfg.futureSaiyan.raceKey.isBlank()
                        ? "futuresaiyan" : cfg.futureSaiyan.raceKey;
                for (String race : new String[]{"saiyan", future}) changed |= groups(dmz, race, ui, ue);
            }
            changed |= stack(ui, on, true);
            changed |= stack(ue, on, false);
        } catch (Exception e) {
            KiControlMod.LOGGER.warn("[Formas] Instinto/Ultra Ego como formas normais: {}", e.toString());
        }
        return changed;
    }

    private static JsonObject read(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8).replace("﻿", "")).getAsJsonObject();
    }

    private static void write(Path p, JsonObject o) throws Exception {
        Files.createDirectories(p.getParent());
        Files.writeString(p, GSON.toJson(o), StandardCharsets.UTF_8);
        KiControlMod.LOGGER.info("[Formas] escrito {}", p);
    }

    /** Cria {@code instinctforms.json} e {@code egoforms.json} da raca, uma vez. */
    private static boolean groups(Path dmz, String race, Path ui, Path ue) throws Exception {
        Path dir = dmz.resolve("races").resolve(race);
        if (!Files.isRegularFile(dir.resolve("character.json"))) return false;
        Path stateFile = dmz.getParent().resolve("dmzkicontrol_state.json");
        JsonObject state = Files.exists(stateFile) ? read(stateFile) : new JsonObject();
        JsonObject done = state.has("divineForms") && state.get("divineForms").isJsonObject() ? state.getAsJsonObject("divineForms") : new JsonObject();
        if (done.has(race)) return false;
        boolean changed = false;
        Path uiFile = dir.resolve("forms").resolve(DivineForms.UI_RACE + ".json");
        Path ueFile = dir.resolve("forms").resolve(DivineForms.UE_RACE + ".json");
        if (!Files.exists(uiFile) && Files.isRegularFile(ui)) {
            JsonObject g = group(read(ui), DivineForms.UI_RACE, DivineForms.UI, UI_SIGN, UI_MASTERED);
            if (g != null) { write(uiFile, g); changed = true; }
        }
        if (!Files.exists(ueFile) && Files.isRegularFile(ue)) {
            JsonObject g = group(read(ue), DivineForms.UE_RACE, DivineForms.UE, UE_SIGN, UE_MASTERED);
            if (g != null) { write(ueFile, g); changed = true; }
        }
        if (!Files.exists(uiFile) || !Files.exists(ueFile)) return changed; // tenta de novo quando o stack existir
        done.addProperty(race, true);
        state.add("divineForms", done);
        Files.writeString(stateFile, GSON.toJson(state), StandardCharsets.UTF_8);
        return changed;
    }

    /** Grupo da raca a partir do arquivo do stack: so o Pressagio e o Completo, com os multiplicadores novos. */
    private static JsonObject group(JsonObject stack, String name, String type, Tune sign, Tune mastered) {
        if (!stack.has("forms") || !stack.get("forms").isJsonObject()) return null;
        JsonObject forms = stack.getAsJsonObject("forms");
        if (!forms.has("sign") || !forms.has("mastered")) return null;
        JsonObject out = new JsonObject();
        JsonElement v = stack.get("configVersion");
        if (v != null) out.add("configVersion", v.deepCopy());
        out.addProperty("groupName", name);
        out.addProperty("formType", type);
        JsonObject f = new JsonObject();
        f.add("sign", form(forms.getAsJsonObject("sign").deepCopy(), sign, "", 0));
        f.add("mastered", form(forms.getAsJsonObject("mastered").deepCopy(), mastered, name + ".sign", 25));
        out.add("forms", f);
        return out;
    }

    private static JsonObject form(JsonObject o, Tune t, String requisite, double unlockOnMastery) {
        o.addProperty("unlockOnSkillLevel", t.level);
        o.addProperty("strMultiplier", t.mul);
        o.addProperty("skpMultiplier", t.mul);
        o.addProperty("pwrMultiplier", t.mul);
        o.addProperty("defMultiplier", t.def);
        o.addProperty("speedMultiplier", t.speed);
        o.addProperty("attackSpeed", t.attack);
        o.addProperty("energyDrain", t.drain);
        o.addProperty("formRequisite", requisite);
        o.addProperty("unlockOnMastery", unlockOnMastery);
        o.addProperty("stackOnMastery", 0.0);
        o.addProperty("formStackable", true);
        return o;
    }

    /**
     * Stack: tranca (ou destranca, com a opcao desligada) o Pressagio/Completo/Ego e aponta o requisito do Verdadeiro.
     * Roda a cada partida: o Noea e o Sparking reescrevem estes arquivos.
     */
    private static boolean stack(Path file, boolean on, boolean instinct) throws Exception {
        if (!Files.isRegularFile(file)) return false;
        JsonObject root = read(file);
        if (!root.has("forms") || !root.get("forms").isJsonObject()) return false;
        JsonObject forms = root.getAsJsonObject("forms");
        boolean changed = false;
        int[] levels = {1, 2};
        String[] names = {"sign", "mastered"};
        for (int i = 0; i < names.length; i++) {
            if (!forms.has(names[i]) || !forms.get(names[i]).isJsonObject()) continue;
            JsonObject f = forms.getAsJsonObject(names[i]);
            int cur = f.has("unlockOnSkillLevel") ? f.get("unlockOnSkillLevel").getAsInt() : levels[i];
            if (on && cur != LOCKED) { f.addProperty("unlockOnSkillLevel", LOCKED); changed = true; }
            if (!on && cur == LOCKED) { f.addProperty("unlockOnSkillLevel", levels[i]); changed = true; }
        }
        if (instinct && forms.has("true") && forms.get("true").isJsonObject()) {
            JsonObject t = forms.getAsJsonObject("true");
            String req = t.has("formRequisite") ? t.get("formRequisite").getAsString() : "";
            String normal = DivineForms.UI_RACE + ".mastered", old = DivineForms.UI + ".mastered";
            if (on && (req.isEmpty() || req.equalsIgnoreCase(old))) { t.addProperty("formRequisite", normal); changed = true; }
            if (!on && req.equalsIgnoreCase(normal)) { t.addProperty("formRequisite", old); changed = true; }
        }
        if (changed) write(file, root);
        return changed;
    }
}
