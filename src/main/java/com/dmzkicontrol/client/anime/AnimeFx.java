package com.dmzkicontrol.client.anime;

import com.dmzkicontrol.client.encounter.EncClient;
import com.dmzkicontrol.client.encounter.EncHud;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationProcessor;

import java.util.HashMap;
import java.util.Map;

/**
 * Truques de anime aplicados direto nos ossos dos lutadores, depois das animacoes do DMZ:
 * <ul>
 * <li><b>Hitstop de verdade</b>: no impacto o quadro inteiro congela - os corpos param na pose do contato
 * (nao so a camera), 2 a 6 ticks conforme a forca, e depois seguem.</li>
 * <li><b>Amassa e estica</b>: quem leva o golpe achata e alarga no impacto, volta esticando com um rebote, e a
 * cabeca chicoteia para tras.</li>
 * </ul>
 */
public final class AnimeFx {
    /** entidade -> pose congelada (nome do osso -> rx, ry, rz, px, py, pz, sx, sy, sz). */
    private static final Map<Integer, Map<String, float[]>> FROZEN = new HashMap<>();
    /** entidade -> {tick do golpe, forca}. */
    private static final Map<Integer, double[]> JOLT = new HashMap<>();

    private AnimeFx() {}

    /** Hitstop no combate normal: quem bateu e quem apanhou, ate este tempo (tick + parcial). */
    private static double openUntil = -1;
    private static int openA = -1, openB = -1;

    public static void openFreeze(Entity a, Entity b, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        openUntil = mc.level.getGameTime() + ticks;
        openA = a == null ? -1 : a.getId();
        openB = b == null ? -1 : b.getId();
    }

    private static boolean openStop(Entity e, float partial) {
        if (openUntil < 0 || (e.getId() != openA && e.getId() != openB)) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getGameTime() + partial < openUntil;
    }

    /** Quem leva o golpe: amassa e estica (forca 0..1.5). */
    public static void jolt(Entity e, float strength) {
        Minecraft mc = Minecraft.getInstance();
        if (e == null || mc.level == null) return;
        JOLT.put(e.getId(), new double[]{mc.level.getGameTime(), Mth.clamp(strength, 0.1f, 1.5f)});
    }

    public static void clear() {
        FROZEN.clear();
        JOLT.clear();
    }

    private static boolean fighter(Entity e) {
        EncClient.State s = EncClient.state();
        if (s == null || !s.participant() || e == null) return false;
        if (e.getId() == s.bossId) return true;
        for (int id : s.players) if (id == e.getId()) return true;
        return false;
    }

    /** Chamado a cada quadro, depois das animacoes, para jogadores e chefes do DMZ. */
    public static void apply(Entity e, AnimationProcessor<?> processor, float partial) {
        if (e == null || processor == null) return;
        joltBones(e, processor, partial);
        freeze(e, processor, partial);
    }

    private static void freeze(Entity e, AnimationProcessor<?> processor, float partial) {
        boolean stop = (fighter(e) && EncHud.hitstop(partial)) || openStop(e, partial);
        if (!stop) {
            if (!FROZEN.isEmpty()) FROZEN.remove(e.getId());
            return;
        }
        Map<String, float[]> snap = FROZEN.get(e.getId());
        if (snap == null) {
            // primeiro quadro do impacto: guarda a pose exata do contato
            snap = new HashMap<>();
            for (CoreGeoBone b : processor.getRegisteredBones()) {
                snap.put(b.getName(), new float[]{b.getRotX(), b.getRotY(), b.getRotZ(), b.getPosX(), b.getPosY(), b.getPosZ(),
                        b.getScaleX(), b.getScaleY(), b.getScaleZ()});
            }
            FROZEN.put(e.getId(), snap);
            return;
        }
        for (CoreGeoBone b : processor.getRegisteredBones()) {
            float[] v = snap.get(b.getName());
            if (v == null) continue;
            b.setRotX(v[0]);
            b.setRotY(v[1]);
            b.setRotZ(v[2]);
            b.setPosX(v[3]);
            b.setPosY(v[4]);
            b.setPosZ(v[5]);
            b.setScaleX(v[6]);
            b.setScaleY(v[7]);
            b.setScaleZ(v[8]);
        }
    }

    private static void joltBones(Entity e, AnimationProcessor<?> processor, float partial) {
        if (JOLT.isEmpty()) return;
        double[] j = JOLT.get(e.getId());
        if (j == null) return;
        double age = e.level().getGameTime() + partial - j[0];
        if (age > 12) {
            JOLT.remove(e.getId());
            return;
        }
        // amassa no impacto (2 ticks), estica passando do ponto e assenta com rebote
        double k;
        if (age < 2) k = age / 2.0;
        else k = Math.cos((age - 2) * 0.75) * Math.exp(-(age - 2) * 0.32);
        k *= j[1];
        CoreGeoBone body = processor.getBone("body");
        CoreGeoBone waist = processor.getBone("waist");
        CoreGeoBone head = processor.getBone("head");
        CoreGeoBone torso = body != null ? body : waist;
        if (torso != null) {
            torso.setScaleX(torso.getScaleX() * (float) (1 + 0.14 * k));
            torso.setScaleZ(torso.getScaleZ() * (float) (1 + 0.14 * k));
            torso.setScaleY(torso.getScaleY() * (float) (1 - 0.12 * k));
        }
        // cabeca chicoteia para tras (X do GeckoLib e invertido: positivo = para tras)
        if (head != null) head.setRotX(head.getRotX() + (float) Math.toRadians(16 * k));
    }
}
