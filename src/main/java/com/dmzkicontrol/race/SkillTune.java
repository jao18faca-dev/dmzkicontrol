package com.dmzkicontrol.race;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Habilidades fracas do DMZ (pedido do dono): so troca o que ainda esta no padrao do DMZ 2.2.1 (o que o dono mudou
 * fica). Desliga com {@code story.skillRebalance}.
 * <ul>
 *     <li>{@code combat.json}: Protecao de Ki 2,5% -> 4,5% por nivel (45% no 10) gastando 10% do dano em ki (era 15%);
 *     Infusao de Ki 2,5% -> 5% por nivel gastando 1,5% a 4% do ki maximo por golpe (era 2,5% a 7,5%: no nivel 10 o soco
 *     custava 7,5% do ki para +25%).</li>
 *     <li>{@code techniques.json}: tecnicas de golpe que davam bem menos dano por segundo de recarga que as outras
 *     (a media fica em ~0,75 de dano base a cada 100 ticks) sobem para perto da media.</li>
 * </ul>
 * Penetracao de Defesa e Reducao de Cura ficam no codigo do DMZ: {@code mixin.SkillBalanceMixin}.
 */
final class SkillTune {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** combat.json: chave -> {padrao do DMZ, novo}. */
    private static final Map<String, double[]> COMBAT = new LinkedHashMap<>();
    /** techniques.json StrikeAttacks: tecnica -> {damageMultiplier novo, cooldownTicks padrao, cooldownTicks novo}. */
    private static final Map<String, double[]> STRIKES = new LinkedHashMap<>();

    static {
        COMBAT.put("kiProtectionMitigationPerLevel", new double[]{0.025, 0.045});
        COMBAT.put("kiProtectionCostRatio", new double[]{0.15, 0.10});
        COMBAT.put("kiInfusionDamagePerLevel", new double[]{0.025, 0.05});
        COMBAT.put("kiInfusionBaseCostPct", new double[]{2.5, 1.5});
        COMBAT.put("kiInfusionMaxCostPct", new double[]{7.5, 4.0});
        // dano base do DMZ / recarga: 2,6/600, 1,5/260, 2,6/410, 2,4/380, 2,0/300, 1,75/260, 2,2/330, 2,6/380
        STRIKES.put("meteor_burst", new double[]{1.2, 600, 420});
        STRIKES.put("gum_punch", new double[]{1.3, 260, 260});
        STRIKES.put("darkness_eye_beam", new double[]{1.2, 410, 410});
        STRIKES.put("android_combo", new double[]{1.2, 380, 380});
        STRIKES.put("super_god_fist", new double[]{1.15, 300, 300});
        STRIKES.put("blue_hurricane", new double[]{1.15, 260, 260});
        STRIKES.put("spirit_breaking_cannon", new double[]{1.15, 330, 330});
        STRIKES.put("dimensional_sword_attack", new double[]{1.1, 380, 380});
    }

    private SkillTune() {}

    private static boolean same(JsonObject o, String key, double v) {
        return o.has(key) && o.get(key).isJsonPrimitive() && Math.abs(o.get(key).getAsDouble() - v) < 1e-6;
    }

    static boolean run(Path dmz) {
        KiControlConfig.Story c = KiControlConfig.get().story;
        if (c == null || !c.skillRebalance) return false;
        boolean changed = false;
        Path combat = dmz.resolve("combat.json");
        if (Files.isRegularFile(combat)) {
            try {
                JsonObject root = JsonParser.parseString(Files.readString(combat, StandardCharsets.UTF_8).replace("﻿", "")).getAsJsonObject();
                boolean dirty = false;
                for (Map.Entry<String, double[]> e : COMBAT.entrySet()) {
                    if (!same(root, e.getKey(), e.getValue()[0])) continue;
                    root.addProperty(e.getKey(), e.getValue()[1]);
                    dirty = true;
                }
                if (dirty) {
                    Files.writeString(combat, GSON.toJson(root), StandardCharsets.UTF_8);
                    changed = true;
                    KiControlMod.LOGGER.info("Protecao e Infusao de Ki melhoradas em {}", combat);
                }
            } catch (Exception ex) {
                KiControlMod.LOGGER.warn("Nao consegui ajustar {}: {}", combat, ex.toString());
            }
        }
        Path tech = dmz.resolve("techniques.json");
        if (Files.isRegularFile(tech)) {
            try {
                JsonObject root = JsonParser.parseString(Files.readString(tech, StandardCharsets.UTF_8).replace("﻿", "")).getAsJsonObject();
                JsonObject strikes = root.has("StrikeAttacks") && root.get("StrikeAttacks").isJsonObject() ? root.getAsJsonObject("StrikeAttacks") : null;
                boolean dirty = false;
                if (strikes != null) {
                    for (Map.Entry<String, double[]> e : STRIKES.entrySet()) {
                        JsonObject t = strikes.has(e.getKey()) && strikes.get(e.getKey()).isJsonObject() ? strikes.getAsJsonObject(e.getKey()) : null;
                        if (t == null) continue;
                        double[] v = e.getValue();
                        if (same(t, "damageMultiplier", 1.0)) {
                            t.addProperty("damageMultiplier", v[0]);
                            dirty = true;
                        }
                        if (v[1] != v[2] && same(t, "cooldownTicks", v[1])) {
                            t.addProperty("cooldownTicks", (int) v[2]);
                            dirty = true;
                        }
                    }
                }
                if (dirty) {
                    Files.writeString(tech, GSON.toJson(root), StandardCharsets.UTF_8);
                    changed = true;
                    KiControlMod.LOGGER.info("Tecnicas de golpe fracas melhoradas em {}", tech);
                }
            } catch (Exception ex) {
                KiControlMod.LOGGER.warn("Nao consegui ajustar {}: {}", tech, ex.toString());
            }
        }
        return changed;
    }
}
