package com.dmzkicontrol.client.anime;

import com.dmzkicontrol.client.encounter.EncClient;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Fundo de anime: nas arrancadas e nos golpes fortes o cenario some atras de um fundo liso com linhas de
 * velocidade correndo na direcao da camera (o "tunel" das trocas rapidas do anime). Desenhado depois do
 * terreno e antes dos personagens, entao os lutadores continuam por cima.
 */
public final class AnimeBackdrop {
    private static double pulseUntil = -1;
    private static float level;

    private AnimeBackdrop() {}

    /** Acende o fundo por {@code ticks} (golpe forte). */
    public static void pulse(int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        pulseUntil = Math.max(pulseUntil, mc.level.getGameTime() + ticks);
    }

    private static double lastPulse = -1000;

    /** Fundo so no golpe que fecha a sequencia, e no maximo um a cada {@code gap} ticks (antes vinha em quase todo golpe). */
    public static void pulseRare(int ticks, int gap) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        if (now - lastPulse < gap && now >= lastPulse) return;
        lastPulse = now;
        pulse(ticks);
    }

    public static void clear() {
        lastPulse = -1000;
        pulseUntil = -1;
        level = 0;
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        EncClient.State s = EncClient.state();
        if (mc.level == null) {
            level = 0;
            return;
        }
        double t = mc.level.getGameTime() + event.getPartialTick();
        boolean scene = s != null && s.participant();
        // fora das cenas so o piscar da finalizacao
        boolean rush = scene && s.beat() != null && "enc.dmzkicontrol.cap.rush".equals(s.beat().caption);
        float want = t < pulseUntil ? 1f : rush ? 0.8f : 0f;
        level += (want - level) * (want > level ? 0.35f : 0.12f);
        if (level < 0.02f) return;

        // a direcao de verdade da camera: os vetores prontos do Camera ficam com o olhar do jogador quando a
        // camera da luta muda os angulos (o fundo saia torto, cobrindo so metade da tela)
        Camera cam = event.getCamera();
        org.joml.Quaternionf rot = new org.joml.Quaternionf().rotationYXZ(-cam.getYRot() * Mth.DEG_TO_RAD, cam.getXRot() * Mth.DEG_TO_RAD, 0f);
        Vec3 f = vec(rot.transform(new org.joml.Vector3f(0, 0, 1)));
        Vec3 u = vec(rot.transform(new org.joml.Vector3f(0, 1, 0)));
        Vec3 r = vec(rot.transform(new org.joml.Vector3f(-1, 0, 0)));
        Matrix4f m = event.getPoseStack().last().pose();

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        // fundo liso: azul fundo em cima, mais claro embaixo
        double d = 60, w = d * 2.6;
        float a = 0.9f * level;
        Vec3 c = f.scale(d);
        vtx(bb, m, c.add(r.scale(-w)).add(u.scale(w)), 0x0A1430, a);
        vtx(bb, m, c.add(r.scale(w)).add(u.scale(w)), 0x0A1430, a);
        vtx(bb, m, c.add(r.scale(w)).add(u.scale(-w)), 0x3A5AA8, a);
        vtx(bb, m, c.add(r.scale(-w)).add(u.scale(-w)), 0x3A5AA8, a);

        // linhas de velocidade vindo na direcao da camera
        RandomSource rand = RandomSource.create(1234);
        for (int i = 0; i < 90; i++) {
            double ang = rand.nextDouble() * Math.PI * 2;
            double rad = 4 + rand.nextDouble() * 18;
            double len = 3 + rand.nextDouble() * 9;
            double speed = 1.6 + rand.nextDouble() * 2.2;
            double thick = 0.05 + rand.nextDouble() * 0.12;
            double z = 54 - ((t * speed + rand.nextDouble() * 60) % 58);
            float fade = (float) Mth.clamp((z - 1) / 4.0, 0, 1) * (float) Mth.clamp((56 - z) / 10.0, 0, 1);
            float la = (0.35f + rand.nextFloat() * 0.5f) * level * fade;
            if (la < 0.02f) continue;
            Vec3 radial = r.scale(Math.cos(ang)).add(u.scale(Math.sin(ang)));
            Vec3 side = r.scale(-Math.sin(ang)).add(u.scale(Math.cos(ang))).scale(thick);
            Vec3 p0 = f.scale(z).add(radial.scale(rad));
            Vec3 p1 = p0.add(f.scale(len));
            int col = rand.nextFloat() < 0.75f ? 0xFFFFFF : 0x9FD8FF;
            vtx(bb, m, p0.subtract(side), col, la);
            vtx(bb, m, p0.add(side), col, la);
            vtx(bb, m, p1.add(side), col, 0);
            vtx(bb, m, p1.subtract(side), col, 0);
        }
        BufferUploader.drawWithShader(bb.end());

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static Vec3 vec(org.joml.Vector3f v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    private static void vtx(BufferBuilder bb, Matrix4f m, Vec3 p, int rgb, float alpha) {
        bb.vertex(m, (float) p.x, (float) p.y, (float) p.z)
                .color(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, alpha).endVertex();
    }
}
