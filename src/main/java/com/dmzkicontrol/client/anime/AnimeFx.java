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
 * Truques de anime nos lutadores:
 * <ul>
 * <li><b>Hitstop</b>: no impacto o quadro para - o relogio da animacao de quem bateu e de quem apanhou fica
 * parado ({@link AnimClock}) e depois segue do mesmo quadro, sem pular.</li>
 * <li><b>Tranco</b>: quem leva o golpe tomba seco para longe de quem bateu e a cabeca vira com o golpe; volta
 * firme, sem quicar nem amassar (corpo rigido, nada de massinha).</li>
 * </ul>
 */
public final class AnimeFx {
    /** entidade -> {tick em que o tranco comeca, forca, dx, dz}. */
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

    /** Este boneco esta parado no congelamento do impacto agora. */
    public static boolean stopped(Entity e, float partial) {
        if (e == null) return false;
        return (fighter(e) && EncHud.hitstop(partial)) || openStop(e, partial);
    }

    /** Quem leva o golpe: tranco seco (forca 0..1.5). */
    public static void jolt(Entity e, float strength) {
        jolt(e, strength, null, 0);
    }

    public static void jolt(Entity e, float strength, Entity from) {
        jolt(e, strength, from, 0);
    }

    /** Idem, tombando para longe de quem bateu, comecando depois de {@code delay} ticks (fim do congelamento). */
    public static void jolt(Entity e, float strength, Entity from, int delay) {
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
        JOLT.put(e.getId(), new double[]{mc.level.getGameTime() + Math.max(0, delay), Mth.clamp(strength, 0.1f, 1.5f), dx, dz});
    }

    /**
     * Curva do tranco: chega no maximo em 1,5 tick (o golpe empurra) e volta assentando, sem passar do ponto
     * nem quicar. NaN = acabou.
     */
    private static double joltK(double[] j, double now) {
        double age = now - j[0];
        if (age > 14 || age < 0) return Double.NaN;
        double k = age < 1.5 ? Math.sin(age / 1.5 * Math.PI * 0.5) : Math.exp(-(age - 1.5) * 0.38);
        return k * j[1];
    }

    /** Mob comum (modelo do Minecraft): tomba pelo PoseStack. */
    public static void renderPre(net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
        if (event.isCanceled()) return;
        push(event.getEntity(), event.getPoseStack(), event.getPartialTick(), 1);
    }

    public static void renderPost(net.minecraftforge.client.event.RenderLivingEvent.Post<?, ?> event) {
        pop(event.getEntity(), event.getPoseStack(), 1);
    }

    /** Bonecos do GeckoLib (jogadores e chefes do DMZ, mobs de outros mods): o mesmo, antes dos ossos girarem. */
    public static void geoPre(software.bernie.geckolib.event.GeoRenderEvent.Entity.Pre event) {
        if (event.isCanceled()) return;
        push(event.getEntity(), event.getPoseStack(), event.getPartialTick(), 2);
    }

    public static void geoPost(software.bernie.geckolib.event.GeoRenderEvent.Entity.Post event) {
        pop(event.getEntity(), event.getPoseStack(), 2);
    }

    /** entidade -> qual evento empilhou (um so por desenho, mesmo que os dois eventos venham). */
    private static final Map<Integer, Integer> PUSHED = new HashMap<>();

    private static void push(Entity e, com.mojang.blaze3d.vertex.PoseStack ps, float partial, int kind) {
        if (e == null || JOLT.isEmpty() || PUSHED.containsKey(e.getId())) return;
        double[] j = JOLT.get(e.getId());
        if (j == null || (j[2] == 0 && j[3] == 0)) return;
        // o proprio corpo visto de dentro (primeira pessoa) nao tomba
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player && mc.options.getCameraType().isFirstPerson()) return;
        double k = joltK(j, e.level().getGameTime() + partial);
        if (Double.isNaN(k)) return;
        ps.pushPose();
        PUSHED.put(e.getId(), kind);
        // tomba para longe de quem bateu, com o pivo na cintura (o corpo inteiro, rigido)
        float h = e.getBbHeight();
        float ang = (float) Math.toRadians(13 * k);
        ps.translate(0, h * 0.45, 0);
        ps.mulPose(new org.joml.Quaternionf().rotateAxis(ang, (float) j[3], 0f, (float) -j[2]));
        ps.translate(0, -h * 0.45, 0);
    }

    private static void pop(Entity e, com.mojang.blaze3d.vertex.PoseStack ps, int kind) {
        if (e == null) return;
        Integer k = PUSHED.get(e.getId());
        if (k != null && k == kind) {
            PUSHED.remove(e.getId());
            ps.popPose();
        }
    }

    public static void clear() {
        JOLT.clear();
        PUSHED.clear();
    }

    /** Tira golpes vencidos (os mobs comuns nao passam pelos ossos, entao a limpeza fica aqui). */
    public static void tick() {
        AnimClock.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            JOLT.clear();
            return;
        }
        long now = mc.level.getGameTime();
        JOLT.values().removeIf(j -> now - j[0] > 16);
    }

    private static boolean fighter(Entity e) {
        EncClient.State s = EncClient.state();
        if (s == null || e == null || s.players == null) return false;
        if (e.getId() == s.bossId) return true;
        for (int id : s.players) if (id == e.getId()) return true;
        return false;
    }

    /** Chamado a cada quadro, depois das animacoes, para jogadores e chefes do DMZ. */
    public static void apply(Entity e, AnimationProcessor<?> processor, float partial) {
        if (e == null || processor == null || JOLT.isEmpty()) return;
        double[] j = JOLT.get(e.getId());
        if (j == null) return;
        double k = joltK(j, e.level().getGameTime() + partial);
        if (Double.isNaN(k)) return;
        // a cabeca vira com o golpe (X do GeckoLib e invertido: positivo = para tras) e volta firme
        CoreGeoBone head = processor.getBone("head");
        if (head != null) head.setRotX(head.getRotX() + (float) Math.toRadians(14 * k));
    }
}
