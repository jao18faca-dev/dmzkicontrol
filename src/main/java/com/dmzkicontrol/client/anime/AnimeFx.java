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
    private static double openUntil = -1, openFrom = -1;
    private static int openA = -1, openB = -1;

    public static void openFreeze(Entity a, Entity b, int ticks) {
        openFreeze(a, b, ticks, 0);
    }

    /** Congela depois de {@code delay} ticks (o golpe tocado no clique encosta um pouco depois). */
    public static void openFreeze(Entity a, Entity b, int ticks, int delay) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        openFrom = mc.level.getGameTime() + delay;
        openUntil = openFrom + ticks;
        openA = a == null ? -1 : a.getId();
        openB = b == null ? -1 : b.getId();
    }

    private static boolean openStop(Entity e, float partial) {
        if (openUntil < 0 || (e.getId() != openA && e.getId() != openB)) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        double t = mc.level.getGameTime() + partial;
        return t >= openFrom && t < openUntil;
    }

    /** Quem leva o golpe: amassa e estica (forca 0..1.5). */
    public static void jolt(Entity e, float strength) {
        jolt(e, strength, null);
    }

    /** Idem, tombando para longe de quem bateu. */
    public static void jolt(Entity e, float strength, Entity from) {
        Minecraft mc = Minecraft.getInstance();
        if (e == null || mc.level == null) return;
        double dx = 0, dz = 0;
        if (from != null && from != e) {
            dx = e.getX() - from.getX();
            dz = e.getZ() - from.getZ();
            double l = Math.sqrt(dx * dx + dz * dz);
            if (l > 1e-4) {
                dx /= l;
                dz /= l;
            } else dx = dz = 0;
        }
        JOLT.put(e.getId(), new double[]{mc.level.getGameTime(), Mth.clamp(strength, 0.1f, 1.5f), dx, dz});
    }

    /** Curva do amassa-e-estica: sobe em 2 ticks, rebate e assenta em ~12. NaN = acabou. */
    private static double joltK(double[] j, double now) {
        double age = now - j[0];
        if (age > 12 || age < 0) return Double.NaN;
        double k = age < 2 ? age / 2.0 : Math.cos((age - 2) * 0.75) * Math.exp(-(age - 2) * 0.32);
        return k * j[1];
    }

    private static final java.util.Set<Integer> PUSHED = new java.util.HashSet<>();

    /**
     * Mobs comuns (modelo do Minecraft, sem ossos do GeckoLib): o corpo inteiro amassa e tomba para tras no
     * golpe, pelo PoseStack. Os bonecos do DMZ fazem isso pelos ossos.
     */
    public static void renderPre(net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
        if (event.isCanceled() || JOLT.isEmpty()) return;
        Entity e = event.getEntity();
        if (event.getRenderer() instanceof software.bernie.geckolib.renderer.GeoRenderer<?>) return;
        if (e instanceof net.minecraft.world.entity.player.Player) return; // jogador do DMZ: pelos ossos
        double[] j = JOLT.get(e.getId());
        if (j == null) return;
        double k = joltK(j, e.level().getGameTime() + event.getPartialTick());
        if (Double.isNaN(k)) return;
        var ps = event.getPoseStack();
        ps.pushPose();
        PUSHED.add(e.getId());
        float h = e.getBbHeight();
        // tomba para longe de quem bateu (pivo nos pes)
        if (j.length > 3 && (j[2] != 0 || j[3] != 0)) {
            float ang = (float) Math.toRadians(20 * k);
            ps.mulPose(new org.joml.Quaternionf().rotateAxis(ang, (float) j[3], 0f, (float) -j[2]));
        }
        ps.translate(0, h * 0.5, 0);
        ps.scale((float) (1 + 0.16 * k), (float) (1 - 0.14 * k), (float) (1 + 0.16 * k));
        ps.translate(0, -h * 0.5, 0);
    }

    public static void renderPost(net.minecraftforge.client.event.RenderLivingEvent.Post<?, ?> event) {
        if (PUSHED.remove(event.getEntity().getId())) event.getPoseStack().popPose();
    }

    public static void clear() {
        FROZEN.clear();
        JOLT.clear();
    }

    /** Tira golpes vencidos (os mobs comuns nao passam pelos ossos, entao a limpeza fica aqui). */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            JOLT.clear();
            return;
        }
        long now = mc.level.getGameTime();
        JOLT.values().removeIf(j -> now - j[0] > 14);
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
        // amassa no impacto (2 ticks), estica passando do ponto e assenta com rebote
        double k = joltK(j, e.level().getGameTime() + partial);
        if (Double.isNaN(k)) return;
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
