package com.dmzkicontrol.client.hud;

import com.dmzkicontrol.KiControlMod;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Ponto do mundo na tela da HUD (coordenadas da GUI ja escaladas): guarda as matrizes do quadro desenhado (com o
 * balanco e o tremor da camera) e projeta. Atras da camera volta null.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class WorldScreen {
    private static final Matrix4f VIEW = new Matrix4f(), PROJ = new Matrix4f();
    private static Vec3 cam = Vec3.ZERO;
    private static boolean ready;

    private WorldScreen() {}

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        VIEW.set(event.getPoseStack().last().pose());
        PROJ.set(event.getProjectionMatrix());
        cam = event.getCamera().getPosition();
        ready = true;
    }

    /** {x, y} na tela da GUI, ou null (atras da camera, ou antes do primeiro quadro). */
    public static float[] project(Vec3 p) {
        if (!ready || p == null) return null;
        Vector4f v = new Vector4f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z), 1f);
        VIEW.transform(v);
        PROJ.transform(v);
        if (v.w <= 0.05f) return null;
        float nx = v.x / v.w, ny = v.y / v.w;
        var win = Minecraft.getInstance().getWindow();
        return new float[]{(nx * 0.5f + 0.5f) * win.getGuiScaledWidth(), (1f - (ny * 0.5f + 0.5f)) * win.getGuiScaledHeight()};
    }
}
