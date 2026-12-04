package com.dmzkicontrol.race;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.compat.UltraCompat;
import com.dmzkicontrol.config.KiControlConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Racas que o DMZ Ultra escreveu em config/dragonminez/races e que ficam la depois que o Ultra sai: o DMZ continua
 * mostrando todas na criacao de personagem, sem o mod que as faz funcionar. Sem o Ultra, as pastas vao para
 * {@code _removidos_evolution/races} (nada e apagado; com o Ultra de volta, ele escreve as dele de novo).
 */
final class UltraRaceCleanup {
    private static final String[] ULTRA_RACES = {"angel", "fullbringer", "makaijin", "seiunjin", "sekhari", "soulreaper", "taimujin"};

    private UltraRaceCleanup() {}

    static boolean run(Path dmz) {
        try {
            KiControlConfig.Ultra c = KiControlConfig.get().ultra;
            if (c != null && !c.removeLeftoverRaces) return false;
            if (UltraCompat.present()) return false;
        } catch (Throwable t) {
            return false;
        }
        Path races = dmz.resolve("races");
        Path out = dmz.resolve("_removidos_evolution").resolve("races");
        boolean moved = false;
        for (String r : ULTRA_RACES) {
            Path dir = races.resolve(r);
            if (!Files.isDirectory(dir)) continue;
            try {
                Files.createDirectories(out);
                Path to = out.resolve(r);
                if (Files.exists(to)) to = out.resolve(r + "-" + System.currentTimeMillis());
                Files.move(dir, to, StandardCopyOption.ATOMIC_MOVE);
                moved = true;
                KiControlMod.LOGGER.info("Raca '{}' do DMZ Ultra (o Ultra nao esta instalado) movida para {}", r, to);
            } catch (Exception e) {
                try {
                    Path to = out.resolve(r);
                    if (Files.exists(to)) to = out.resolve(r + "-" + System.currentTimeMillis());
                    Files.move(dir, to);
                    moved = true;
                } catch (Exception e2) {
                    KiControlMod.LOGGER.warn("Nao consegui tirar a raca '{}' do DMZ Ultra: {}", r, e2.toString());
                }
            }
        }
        return moved;
    }
}
