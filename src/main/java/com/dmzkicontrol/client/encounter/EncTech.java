package com.dmzkicontrol.client.encounter;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

/**
 * Feixe de cada jogador nas lutas: a tecnica de onda que ele tem no DragonMineZ (a selecionada, senao a primeira
 * equipada, senao a primeira aprendida), com as cores dela, a pose do DMZ e o som. Kamehameha azul, Galick Gun
 * roxo, Masenko e Final Flash amarelos, Makankosappo fino com espiral; tecnica criada pelo jogador sai com as cores
 * que ele escolheu. Sem nenhuma, Kamehameha.
 */
public final class EncTech {
    /**
     * @param col     cores {nucleo, borda, contorno} como o EncBeams usa
     * @param thick   espessura relativa ao Kamehameha
     * @param anim    prefixo da animacao do DMZ ("ki.galick"): _cast e _fire
     * @param spiral  raio fino com espiral em volta (Makankosappo)
     * @param sound   prefixo do som do DMZ ("dragonminez:ki_kame"): _charge e _fire
     */
    public record Tech(String id, int[] col, float thick, String anim, boolean spiral, String sound) {}

    public static final Tech KAME = new Tech("kamehameha", EncBeams.KAME, 1f, "ki.kameha", false, "dragonminez:ki_kame");
    private static final Map<Integer, Tech> CACHE = new HashMap<>();
    /** Rajada de cada jogador: {cores} e tamanho, da tecnica de esfera dele (Big Bang, Burning Attack, Sokidan). */
    public record Blast(int[] col, float size) {}

    public static final Blast YELLOW = new Blast(EncBeams.YELLOW, 1f);
    private static final Map<Integer, Blast> BLASTS = new HashMap<>();

    public static Blast blast(Entity e) {
        if (!(e instanceof Player p)) return YELLOW;
        return BLASTS.computeIfAbsent(p.getId(), id -> readBlast(p));
    }

    private static Blast readBlast(Player p) {
        try {
            var opt = com.dragonminez.common.stats.StatsProvider.get(com.dragonminez.common.stats.StatsCapability.INSTANCE, p).resolve();
            if (opt.isEmpty()) return YELLOW;
            var t = opt.get().getTechniques();
            com.dragonminez.common.stats.techniques.KiAttackData pick = ball(t.getSelectedTechnique());
            if (pick == null) for (String id : t.getEquippedSlots()) {
                pick = id == null ? null : ball(t.getUnlockedTechniques().get(id));
                if (pick != null) break;
            }
            if (pick == null) return YELLOW;
            int[] col = {pick.getColorInterior() & 0xFFFFFF, pick.getColorExterior() & 0xFFFFFF, pick.getColorOutline() & 0xFFFFFF};
            if (col[0] == 0 && col[1] == 0 && col[2] == 0) return YELLOW;
            return new Blast(col, pick.getKiType().name().equals("MEDIUM_BALL") ? 1.4f : 1f);
        } catch (Throwable ex) {
            return YELLOW;
        }
    }

    private static com.dragonminez.common.stats.techniques.KiAttackData ball(Object d) {
        if (!(d instanceof com.dragonminez.common.stats.techniques.KiAttackData k) || k.getKiType() == null) return null;
        return switch (k.getKiType()) {
            case SMALL_BALL, MEDIUM_BALL -> k;
            default -> null;
        };
    }

    private EncTech() {}

    public static Tech of(Entity e) {
        if (!(e instanceof Player p)) return KAME;
        return CACHE.computeIfAbsent(p.getId(), id -> read(p));
    }

    public static void clear() {
        CACHE.clear();
        BLASTS.clear();
    }

    private static Tech read(Player p) {
        try {
            var opt = com.dragonminez.common.stats.StatsProvider.get(com.dragonminez.common.stats.StatsCapability.INSTANCE, p).resolve();
            if (opt.isEmpty()) return KAME;
            var t = opt.get().getTechniques();
            com.dragonminez.common.stats.techniques.KiAttackData pick = wave(t.getSelectedTechnique());
            if (pick == null) for (String id : t.getEquippedSlots()) {
                pick = id == null ? null : wave(t.getUnlockedTechniques().get(id));
                if (pick != null) break;
            }
            if (pick == null) for (var d : t.getUnlockedTechniques().values()) {
                pick = wave(d);
                if (pick != null) break;
            }
            return pick == null ? KAME : from(pick);
        } catch (Throwable ex) {
            return KAME;
        }
    }

    /** So tecnicas de feixe (onda, raio, laser) servem para o cabo de guerra. */
    private static com.dragonminez.common.stats.techniques.KiAttackData wave(Object d) {
        if (!(d instanceof com.dragonminez.common.stats.techniques.KiAttackData k) || k.getKiType() == null) return null;
        return switch (k.getKiType()) {
            case WAVE, BEAM, LASER -> k;
            default -> null;
        };
    }

    private static Tech from(com.dragonminez.common.stats.techniques.KiAttackData k) {
        String id = k.getId() == null ? "" : k.getId();
        String anim = k.getAnimation() == null || k.getAnimation().isEmpty() ? "ki.kameha" : k.getAnimation();
        int[] col = {k.getColorInterior() & 0xFFFFFF, k.getColorExterior() & 0xFFFFFF, k.getColorOutline() & 0xFFFFFF};
        // tecnica sem cor (tudo preto) fica com a do Kamehameha
        if (col[0] == 0 && col[1] == 0 && col[2] == 0) col = EncBeams.KAME;
        var type = k.getKiType().name();
        boolean spiral = type.equals("BEAM") || anim.contains("makkako");
        float thick = anim.contains("finalflash") ? 1.3f : anim.contains("masenko") ? 0.9f
                : spiral ? 0.4f : type.equals("LASER") ? 0.55f : 1f;
        // tamanho da tecnica no DMZ (nivel de tamanho) engrossa um pouco
        thick *= 1f + Math.min(5, Math.max(0, k.getSizeLevel())) * 0.05f;
        String sound = anim.contains("kameha") ? "dragonminez:ki_kame"
                : anim.contains("finalflash") ? "dragonminez:ki_finalflash"
                : anim.contains("burning") ? "dragonminez:ki_burning"
                : "dragonminez:ki_beam";
        return new Tech(id, col, thick, anim, spiral, sound);
    }

    /** Pose de Kamehameha do roteiro trocada pela da tecnica do jogador (se o DMZ tiver a mesma fase). */
    public static String pose(Entity e, String pose) {
        if (pose == null || !pose.startsWith("ki.kameha_")) return pose;
        Tech t = of(e);
        if (t == KAME || t.anim().equals("ki.kameha")) return pose;
        String alt = t.anim() + pose.substring("ki.kameha".length());
        return com.dmzkicontrol.client.body.BossMoves.has(alt) ? alt : pose;
    }

    /** Som do Kamehameha do roteiro trocado pelo da tecnica do jogador. */
    public static String sound(Entity e, String snd) {
        if (snd == null || !snd.startsWith("dragonminez:ki_kame_")) return snd;
        Tech t = of(e);
        if (t.sound().equals("dragonminez:ki_kame")) return snd;
        if (t.spiral() && snd.endsWith("_fire")) return "dragonminez:laserbeam";
        return t.sound() + snd.substring("dragonminez:ki_kame".length());
    }
}
