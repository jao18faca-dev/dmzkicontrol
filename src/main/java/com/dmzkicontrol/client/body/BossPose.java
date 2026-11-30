package com.dmzkicontrol.client.body;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationProcessor;

import java.util.HashMap;
import java.util.Map;

/**
 * Poses do chefe que o DMZ nao tem, feitas direto nos ossos do modelo (depois das animacoes dele).
 * Por enquanto: segurar o jogador pela perna - o braco direito esticado na direcao do pe e o corpo inteiro
 * virando junto com o giro (na tela, sem esperar o servidor).
 */
public final class BossPose {
    /** chefe -> {tick do inicio, duracao, id do jogador seguro}. */
    private static final Map<Integer, long[]> GRAB = new HashMap<>();

    private BossPose() {}

    public static void grab(Entity boss, Entity target, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (boss == null || target == null || mc.level == null) return;
        GRAB.put(boss.getId(), new long[]{mc.level.getGameTime(), Math.max(4, ticks), target.getId()});
    }

    public static void clear() {
        GRAB.clear();
    }

    private static long[] active(Entity e) {
        long[] g = GRAB.get(e.getId());
        if (g == null) return null;
        if (e.level().getGameTime() > g[0] + g[1]) {
            GRAB.remove(e.getId());
            return null;
        }
        return g;
    }

    /** Braco direito esticado para baixo e para a frente, segurando (rotacao em radianos, X do GeckoLib invertido). */
    public static void apply(Entity e, AnimationProcessor<?> processor, float partial) {
        if (GRAB.isEmpty() || e == null) return;
        long[] g = active(e);
        if (g == null) return;
        double age = e.level().getGameTime() + partial - g[0];
        float in = (float) Mth.clamp(age / 3.0, 0, 1);
        float out = (float) Mth.clamp((g[1] - age) / 3.0, 0, 1);
        float k = Math.min(in, out);
        CoreGeoBone arm = processor.getBone("right_arm");
        CoreGeoBone fore = processor.getBone("right_forearm");
        CoreGeoBone body = processor.getBone("body");
        if (arm != null) {
            arm.setRotX(Mth.lerp(k, arm.getRotX(), (float) Math.toRadians(78)));
            arm.setRotY(Mth.lerp(k, arm.getRotY(), 0f));
            arm.setRotZ(Mth.lerp(k, arm.getRotZ(), (float) Math.toRadians(-8)));
        }
        if (fore != null) fore.setRotX(Mth.lerp(k, fore.getRotX(), 0f));
        // o corpo puxa para tras contra o peso de quem esta girando
        if (body != null) body.setRotX(Mth.lerp(k, body.getRotX(), (float) Math.toRadians(-8)));
    }

    /** Antes de desenhar: o chefe olha para o jogador seguro (o corpo gira junto com ele). */
    public static void face(Entity e, float partial) {
        if (GRAB.isEmpty() || !(e instanceof LivingEntity le)) return;
        long[] g = active(e);
        if (g == null) return;
        Entity t = e.level().getEntity((int) g[2]);
        if (t == null) return;
        Vec3 a = e.getPosition(partial), b = t.getPosition(partial);
        float yaw = (float) (Mth.atan2(b.z - a.z, b.x - a.x) * Mth.RAD_TO_DEG) - 90f;
        le.yBodyRot = le.yBodyRotO = yaw;
        le.yHeadRot = le.yHeadRotO = yaw;
        le.setYRot(yaw);
        le.yRotO = yaw;
    }
}
