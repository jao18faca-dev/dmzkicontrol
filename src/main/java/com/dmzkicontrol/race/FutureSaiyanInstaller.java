package com.dmzkicontrol.race;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Raca Saiyajin do Futuro (4.35), pedida pelo dono: Saiyajins de uma linha do tempo destruida, sem cauda (sem Oozaru
 * nem SSJ4). A base e o Saiyajin do proprio jogo: personagem, atributos e as formas Super Saiyajin (graus, SSJ1-3) e
 * Deus/Blue sao copiados da pasta do Saiyajin na hora de instalar, entao seguem o DMZ, o Sparking e a curadoria. Por
 * cima, um grupo so dela, o Poder do Futuro ({@code futureforms}), com 4 formas que mudam so atributos, aura e cor do
 * cabelo do DMZ. So cria o que falta: o que o dono mudar fica.
 */
final class FutureSaiyanInstaller {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    static final String GROUP = "futureforms";
    /** Grupos do Saiyajin que vem junto (sem Oozaru, Lendario, Rose, Besta e Marca Majin). */
    private static final String[] SAIYAN_GROUPS = {"ssgrades.json", "supersaiyan.json", "godforms.json"};
    /** Formas que precisam de cauda. */
    private static final Set<String> TAIL_FORMS = Set.of("supersaiyan4", "supersaiyan4fp", "supersaiyan4lb");
    /** Grupos de forma do Saiyajin que nao valem para esta raca (no character.json e nas habilidades). */
    private static final Set<String> NOT_OURS = Set.of("legendaryforms", "evildivineforms", "beastforms", "corruptedforms");

    private FutureSaiyanInstaller() {}

    static boolean install(Path dmz, KiControlConfig.FutureSaiyan cfg) {
        String key = cfg.raceKey == null || cfg.raceKey.isBlank() ? "futuresaiyan" : cfg.raceKey;
        Path saiyan = dmz.resolve("races").resolve("saiyan");
        Path dir = dmz.resolve("races").resolve(key);
        boolean changed = false;
        try {
            if (Files.isRegularFile(saiyan.resolve("character.json"))) {
                changed |= character(saiyan.resolve("character.json"), dir.resolve("character.json"), cfg);
                changed |= copy(saiyan.resolve("stats.json"), dir.resolve("stats.json"));
                for (String g : SAIYAN_GROUPS) changed |= saiyanForms(saiyan.resolve("forms").resolve(g), dir.resolve("forms").resolve(g));
                changed |= bundled(dir.resolve("forms").resolve(GROUP + ".json"));
            }
            if (Files.isDirectory(dir)) changed |= skills(dmz.resolve("skills.json"), key, cfg);
            if (Files.isDirectory(dir)) changed |= addNewForms(dmz, dir, cfg);
            if (Files.isDirectory(dir)) changed |= saiyanBody(dmz, dir);
            if (Files.isDirectory(dir)) changed |= RaceInstaller.ensureRaceAccess(key);
        } catch (Exception e) {
            KiControlMod.LOGGER.warn("Nao consegui instalar a raca Saiyajin do Futuro: {}", e.toString());
        }
        return changed;
    }

    private static JsonObject read(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8).replace("﻿", "")).getAsJsonObject();
    }

    private static void write(Path p, JsonObject o) throws Exception {
        Files.createDirectories(p.getParent());
        Files.writeString(p, GSON.toJson(o), StandardCharsets.UTF_8);
        KiControlMod.LOGGER.info("Saiyajin do Futuro: instalado {}", p);
    }

    /** Personagem: o do Saiyajin sem cauda, aura azul-clara, e os precos do Poder do Futuro. */
    private static boolean character(Path from, Path to, KiControlConfig.FutureSaiyan cfg) throws Exception {
        if (Files.exists(to)) return false;
        JsonObject c = read(from);
        c.addProperty("hasSaiyanTail", false);
        // corpo do Saiyajin do DMZ (humansaiyan): raca nova sem modelo proprio cairia na skin do jogador
        c.addProperty("customModel", "saiyan");
        c.addProperty("defaultAuraColor", "#9FD8FF");
        JsonObject costs = c.has("formSkillsCosts") && c.get("formSkillsCosts").isJsonObject() ? c.getAsJsonObject("formSkillsCosts") : new JsonObject();
        for (String g : NOT_OURS) costs.remove(g);
        JsonObject fut = new JsonObject();
        fut.addProperty("buyFromMaster", false);
        fut.add("prices", prices(cfg));
        costs.add(GROUP, fut);
        c.add("formSkillsCosts", costs);
        write(to, c);
        return true;
    }

    /** Precos padrao de cada nivel (config antiga com menos niveis completa com estes). */
    private static final int[] DEFAULT_COSTS = {60000, 160000, 420000, 950000, 1600000, 2600000, 4000000, 6000000};

    private static int cost(KiControlConfig.FutureSaiyan cfg, int i) {
        if (cfg.formCosts != null && i < cfg.formCosts.size() && cfg.formCosts.get(i) != null) return cfg.formCosts.get(i);
        return i < DEFAULT_COSTS.length ? DEFAULT_COSTS[i] : DEFAULT_COSTS[DEFAULT_COSTS.length - 1] * 2;
    }

    private static JsonArray prices(KiControlConfig.FutureSaiyan cfg) {
        JsonArray a = new JsonArray();
        int n = Math.max(DEFAULT_COSTS.length, cfg.formCosts == null ? 0 : cfg.formCosts.size());
        for (int i = 0; i < n; i++) a.add(cost(cfg, i));
        return a;
    }

    /** Completa uma lista de precos ate {@code levels} niveis. true = mudou. */
    private static boolean extend(JsonArray prices, int levels, KiControlConfig.FutureSaiyan cfg) {
        boolean dirty = false;
        while (prices.size() < levels) {
            prices.add(cost(cfg, prices.size()));
            dirty = true;
        }
        return dirty;
    }

    /**
     * Formas novas do Poder do Futuro (4.36) em quem ja tinha o futureforms.json: acrescenta so as que faltam, no
     * nivel logo depois do ultimo, e completa os precos no character.json e no skills.json. Cada forma entra uma vez
     * so (config/dmzkicontrol_state.json): se o dono apagar, nao volta.
     */
    private static boolean addNewForms(Path dmz, Path dir, KiControlConfig.FutureSaiyan cfg) throws Exception {
        Path formsFile = dir.resolve("forms").resolve(GROUP + ".json");
        if (!Files.isRegularFile(formsFile)) return false;
        Path stateFile = dmz.getParent().resolve("dmzkicontrol_state.json");
        JsonObject state = Files.exists(stateFile) ? read(stateFile) : new JsonObject();
        JsonArray done = state.has("futureFormsAdded") && state.get("futureFormsAdded").isJsonArray() ? state.getAsJsonArray("futureFormsAdded") : new JsonArray();
        Set<String> doneSet = new java.util.HashSet<>();
        for (JsonElement e : done) doneSet.add(e.getAsString());
        JsonObject bundled;
        try (InputStream in = FutureSaiyanInstaller.class.getResourceAsStream("/dmzkicontrol_defaults/races/futuresaiyan/forms/" + GROUP + ".json")) {
            if (in == null) return false;
            bundled = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("forms");
        }
        JsonObject root = read(formsFile);
        JsonObject forms = root.getAsJsonObject("forms");
        boolean formsDirty = false, stateDirty = false;
        for (Map.Entry<String, JsonElement> e : bundled.entrySet()) {
            if (doneSet.contains(e.getKey())) continue;
            if (!forms.has(e.getKey())) {
                JsonObject f = e.getValue().getAsJsonObject().deepCopy();
                int max = 0;
                for (Map.Entry<String, JsonElement> o : forms.entrySet())
                    if (o.getValue().isJsonObject() && o.getValue().getAsJsonObject().has("unlockOnSkillLevel"))
                        max = Math.max(max, o.getValue().getAsJsonObject().get("unlockOnSkillLevel").getAsInt());
                f.addProperty("unlockOnSkillLevel", Math.max(f.get("unlockOnSkillLevel").getAsInt(), max + 1));
                forms.add(e.getKey(), f);
                formsDirty = true;
                KiControlMod.LOGGER.info("Saiyajin do Futuro: forma nova {} (nivel {})", e.getKey(), f.get("unlockOnSkillLevel").getAsInt());
            }
            done.add(e.getKey());
            doneSet.add(e.getKey());
            stateDirty = true;
        }
        if (formsDirty) Files.writeString(formsFile, GSON.toJson(root), StandardCharsets.UTF_8);
        if (stateDirty) {
            state.add("futureFormsAdded", done);
            Files.writeString(stateFile, GSON.toJson(state), StandardCharsets.UTF_8);
        }
        int levels = 0;
        for (Map.Entry<String, JsonElement> o : forms.entrySet())
            if (o.getValue().isJsonObject() && o.getValue().getAsJsonObject().has("unlockOnSkillLevel"))
                levels = Math.max(levels, o.getValue().getAsJsonObject().get("unlockOnSkillLevel").getAsInt());
        boolean other = false;
        Path charFile = dir.resolve("character.json");
        if (Files.isRegularFile(charFile)) {
            JsonObject ch = read(charFile);
            JsonObject costs = ch.has("formSkillsCosts") && ch.get("formSkillsCosts").isJsonObject() ? ch.getAsJsonObject("formSkillsCosts") : null;
            JsonObject g = costs != null && costs.has(GROUP) && costs.get(GROUP).isJsonObject() ? costs.getAsJsonObject(GROUP) : null;
            if (g != null && g.has("prices") && g.get("prices").isJsonArray() && extend(g.getAsJsonArray("prices"), levels, cfg)) {
                Files.writeString(charFile, GSON.toJson(ch), StandardCharsets.UTF_8);
                other = true;
            }
        }
        Path skillsFile = dmz.resolve("skills.json");
        if (Files.isRegularFile(skillsFile)) {
            JsonObject sk = read(skillsFile);
            JsonObject skills = sk.has("skills") && sk.get("skills").isJsonObject() ? sk.getAsJsonObject("skills") : null;
            JsonObject g = skills != null && skills.has(GROUP) && skills.get(GROUP).isJsonObject() ? skills.getAsJsonObject(GROUP) : null;
            if (g != null && g.has("costs") && g.get("costs").isJsonArray() && extend(g.getAsJsonArray("costs"), levels, cfg)) {
                Files.writeString(skillsFile, GSON.toJson(sk), StandardCharsets.UTF_8);
                other = true;
            }
        }
        return formsDirty || other;
    }

    /**
     * 5.9.0: quem ja tinha a raca ficava com "customModel" vazio, e o DMZ desenha raca que nao e dele com a skin do
     * jogador (tela "Tipo de corpo" so com a skin). Com "saiyan" o DMZ usa o modelo e os corpos do Saiyajin. Uma vez
     * so (config/dmzkicontrol_state.json): se o dono trocar depois, fica.
     */
    private static boolean saiyanBody(Path dmz, Path dir) throws Exception {
        Path charFile = dir.resolve("character.json");
        if (!Files.isRegularFile(charFile)) return false;
        Path stateFile = dmz.getParent().resolve("dmzkicontrol_state.json");
        JsonObject state = Files.exists(stateFile) ? read(stateFile) : new JsonObject();
        if (state.has("futureSaiyanBody")) return false;
        JsonObject ch = read(charFile);
        boolean changed = false;
        String model = ch.has("customModel") && ch.get("customModel").isJsonPrimitive() ? ch.get("customModel").getAsString() : "";
        if (model.isBlank()) {
            ch.addProperty("customModel", "saiyan");
            Files.writeString(charFile, GSON.toJson(ch), StandardCharsets.UTF_8);
            KiControlMod.LOGGER.info("Saiyajin do Futuro: corpo do Saiyajin do DMZ em {}", charFile);
            changed = true;
        }
        state.addProperty("futureSaiyanBody", true);
        Files.writeString(stateFile, GSON.toJson(state), StandardCharsets.UTF_8);
        return changed;
    }

    private static boolean copy(Path from, Path to) throws Exception {
        if (Files.exists(to) || !Files.isRegularFile(from)) return false;
        write(to, read(from));
        return true;
    }

    /** Grupo de formas do Saiyajin sem as formas que pedem cauda (e sem requisito apontando para elas). */
    private static boolean saiyanForms(Path from, Path to) throws Exception {
        if (Files.exists(to) || !Files.isRegularFile(from)) return false;
        JsonObject root = read(from);
        JsonObject forms = root.has("forms") && root.get("forms").isJsonObject() ? root.getAsJsonObject("forms") : new JsonObject();
        for (Iterator<Map.Entry<String, JsonElement>> it = forms.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, JsonElement> e = it.next();
            JsonObject f = e.getValue().isJsonObject() ? e.getValue().getAsJsonObject() : null;
            String hair = f != null && f.has("hairType") ? f.get("hairType").getAsString() : "";
            if (TAIL_FORMS.contains(e.getKey()) || "ssj4".equals(hair)) it.remove();
        }
        write(to, root);
        return true;
    }

    private static boolean bundled(Path to) throws Exception {
        if (Files.exists(to)) return false;
        String res = "/dmzkicontrol_defaults/races/futuresaiyan/forms/" + GROUP + ".json";
        try (InputStream in = FutureSaiyanInstaller.class.getResourceAsStream(res)) {
            if (in == null) {
                KiControlMod.LOGGER.error("Arquivo da raca nao encontrado no jar: {}", res);
                return false;
            }
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            String v = RaceInstaller.dmzConfigVersion();
            if (v != null) json = json.replace("\"configVersion\": \"2.2.0\"", "\"configVersion\": \"" + v + "\"");
            Files.createDirectories(to.getParent());
            Files.writeString(to, json, StandardCharsets.UTF_8);
            KiControlMod.LOGGER.info("Saiyajin do Futuro: instalado {}", to);
            return true;
        }
    }

    /**
     * skills.json do DMZ: o grupo novo na lista de formas compraveis, so para esta raca, e a raca nas habilidades
     * que o DMZ deixa so para o Saiyajin (Instinto Superior, Ultra Ego) - menos as formas que ela nao tem.
     */
    private static boolean skills(Path file, String key, KiControlConfig.FutureSaiyan cfg) throws Exception {
        if (!Files.isRegularFile(file)) return false;
        JsonObject root = read(file);
        boolean dirty = false;
        JsonArray formSkills = root.has("formSkills") && root.get("formSkills").isJsonArray() ? root.getAsJsonArray("formSkills") : null;
        if (formSkills != null) {
            boolean has = false;
            for (JsonElement e : formSkills) if (e.isJsonPrimitive() && GROUP.equals(e.getAsString())) has = true;
            if (!has) {
                formSkills.add(GROUP);
                dirty = true;
            }
        }
        JsonObject skills = root.has("skills") && root.get("skills").isJsonObject() ? root.getAsJsonObject("skills") : null;
        if (skills != null) {
            if (!skills.has(GROUP)) {
                JsonObject s = new JsonObject();
                s.add("costs", prices(cfg));
                JsonArray races = new JsonArray();
                races.add(key);
                s.add("allowedRaces", races);
                skills.add(GROUP, s);
                dirty = true;
            }
            for (Map.Entry<String, JsonElement> e : skills.entrySet()) {
                if (NOT_OURS.contains(e.getKey()) || !e.getValue().isJsonObject()) continue;
                JsonObject s = e.getValue().getAsJsonObject();
                if (!s.has("allowedRaces") || !s.get("allowedRaces").isJsonArray()) continue;
                JsonArray races = s.getAsJsonArray("allowedRaces");
                boolean saiyan = false, ours = false;
                for (JsonElement r : races) {
                    String n = r.getAsString();
                    if ("saiyan".equalsIgnoreCase(n)) saiyan = true;
                    if (key.equalsIgnoreCase(n)) ours = true;
                }
                if (saiyan && !ours) {
                    races.add(key);
                    dirty = true;
                }
            }
        }
        if (dirty) {
            Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
            KiControlMod.LOGGER.info("Saiyajin do Futuro: habilidades e grupo {} no {}", GROUP, file);
        }
        return dirty;
    }
}
