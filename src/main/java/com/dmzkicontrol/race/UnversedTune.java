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
import java.util.stream.Stream;

/**
 * Classe Unversed (4.40): no DMZ ela escala pior que todas as outras no que cada uma faz (Forca x0,9 contra x1,4 do
 * Guerreiro, Poder x0,85 contra x1,9 do Espiritualista) e precisava de ~55% mais atributos para o mesmo chefe. Aqui ela
 * fica com ~80% do especialista em cada atributo, o justo para quem faz tudo. So troca o que ainda esta no padrao do
 * DMZ (o que o dono mudou fica), em todas as racas.
 */
final class UnversedTune {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** atributo -> {padrao do DMZ, novo}. */
    private static final Map<String, double[]> TUNE = new LinkedHashMap<>();

    static {
        TUNE.put("STR_scaling", new double[]{0.9, 1.15});
        TUNE.put("SKP_scaling", new double[]{0.9, 1.2});
        TUNE.put("STM_scaling", new double[]{1.35, 1.4});
        TUNE.put("DEF_scaling", new double[]{0.22, 0.24});
        TUNE.put("DEF_scaling_max", new double[]{0.88, 0.96});
        TUNE.put("VIT_scaling", new double[]{1.9, 2.0});
        TUNE.put("VIT_scaling_max", new double[]{7.6, 8.0});
        TUNE.put("PWR_scaling", new double[]{0.85, 1.5});
        TUNE.put("ENE_scaling", new double[]{1.75, 2.0});
    }

    private UnversedTune() {}

    static boolean run(Path dmz) {
        KiControlConfig.Story c = KiControlConfig.get().story;
        if (c == null || !c.unversedRebalance) return false;
        Path races = dmz.resolve("races");
        if (!Files.isDirectory(races)) return false;
        boolean changed = false;
        try (Stream<Path> dirs = Files.list(races)) {
            for (Path dir : (Iterable<Path>) dirs::iterator) {
                Path file = dir.resolve("stats.json");
                if (!Files.isRegularFile(file)) continue;
                try {
                    JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8).replace("﻿", "")).getAsJsonObject();
                    JsonObject classes = root.has("classes") && root.get("classes").isJsonObject() ? root.getAsJsonObject("classes") : null;
                    JsonObject un = classes != null && classes.has("unversed") && classes.get("unversed").isJsonObject() ? classes.getAsJsonObject("unversed") : null;
                    JsonObject sc = un != null && un.has("statScaling") && un.get("statScaling").isJsonObject() ? un.getAsJsonObject("statScaling") : null;
                    if (sc == null) continue;
                    boolean dirty = false;
                    for (Map.Entry<String, double[]> e : TUNE.entrySet()) {
                        if (!sc.has(e.getKey())) continue;
                        double v = sc.get(e.getKey()).getAsDouble();
                        if (Math.abs(v - e.getValue()[0]) < 1e-6) {
                            sc.addProperty(e.getKey(), e.getValue()[1]);
                            dirty = true;
                        }
                    }
                    if (dirty) {
                        Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
                        changed = true;
                        KiControlMod.LOGGER.info("Classe Unversed reequilibrada em {}", file);
                    }
                } catch (Exception ex) {
                    KiControlMod.LOGGER.warn("Nao consegui ajustar o Unversed em {}: {}", file, ex.toString());
                }
            }
        } catch (Exception ex) {
            KiControlMod.LOGGER.warn("Nao consegui ler as racas para ajustar o Unversed: {}", ex.toString());
        }
        return changed;
    }
}
