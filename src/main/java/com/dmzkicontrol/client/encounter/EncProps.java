package com.dmzkicontrol.client.encounter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;

/**
 * O que a cena poe no corpo de alguem por um tempo: um objeto na mao (a espada do Trunks, que o Rei Cold pega) e o
 * corpo inchando (o Yakon cheio de luz). So desenho: o inventario e o tamanho de verdade nao mudam.
 */
public final class EncProps {
    private record Prop(ItemStack stack, double until) {}

    private record Swell(double from, int dur, float base, float size) {}

    private static final Map<Integer, Prop> HELD = new HashMap<>();
    private static final Map<Integer, Swell> SWELL = new HashMap<>();
    /** Entidades que empilharam o inchaco neste desenho (o Post desempilha). */
    private static final Map<Integer, Boolean> PUSHED = new HashMap<>();
    /** Quem sumiu (Teletransporte, o Boo em pedacos) e ate quando. */
    private static final Map<Integer, Double> HIDDEN = new HashMap<>();

    private EncProps() {}

    private static double now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime() + mc.getFrameTime();
    }

    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) for (Integer id : HIDDEN.keySet()) {
            Entity e = mc.level.getEntity(id);
            if (e != null) e.setInvisible(false);
        }
        HIDDEN.clear();
        HELD.clear();
        SWELL.clear();
        PUSHED.clear();
    }

    /** "prop:dragonminez:brave_sword" na mao de quem por {@code dur} ticks; "prop_end" tira. */
    static void hold(Entity e, String item, int dur) {
        if (e == null) return;
        Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(item));
        if (it == null) return;
        HELD.put(e.getId(), new Prop(new ItemStack(it), now() + dur));
    }

    static void drop(Entity e) {
        if (e != null) HELD.remove(e.getId());
    }

    /** O corpo cresce ate {@code size} vezes ao longo de {@code dur} ticks (comeca devagar, termina rapido). */
    static void swell(Entity e, int dur, float size) {
        // continua de onde o corpo esta (inchar mais, ou murchar de volta)
        if (e != null) SWELL.put(e.getId(), new Swell(now(), Math.max(1, dur), swellOf(e), size));
    }

    /** Some da tela por {@code dur} ticks (so no desenho deste cliente) e volta sozinho. */
    static void vanish(Entity e, int dur) {
        if (e == null) return;
        e.setInvisible(true);
        HIDDEN.put(e.getId(), now() + Math.max(1, dur));
    }

    static void appear(Entity e) {
        if (e == null || HIDDEN.remove(e.getId()) == null) return;
        e.setInvisible(false);
    }

    /** A cada tick: mantem quem sumiu invisivel (o servidor pode reenviar a marca) e devolve quem ja voltou. */
    public static void tick() {
        if (HIDDEN.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            HIDDEN.clear();
            return;
        }
        double n = now();
        HIDDEN.entrySet().removeIf(en -> {
            Entity e = mc.level.getEntity(en.getKey());
            if (e == null) return true;
            boolean over = n > en.getValue();
            e.setInvisible(!over);
            return over;
        });
    }

    private static ItemStack held(Entity e) {
        Prop p = HELD.get(e.getId());
        if (p == null) return ItemStack.EMPTY;
        if (now() > p.until) {
            HELD.remove(e.getId());
            return ItemStack.EMPTY;
        }
        return p.stack;
    }

    private static float swellOf(Entity e) {
        Swell s = SWELL.get(e.getId());
        if (s == null) return 1f;
        double u = (now() - s.from) / s.dur;
        if (u > 1 && s.size == 1f) {
            SWELL.remove(e.getId());
            return 1f;
        }
        u = Mth.clamp(u, 0, 1);
        // incha aos trancos, como alguem engolindo demais
        double k = u * u + 0.04 * Math.sin(u * 40) * (1 - u);
        return (float) (s.base + (s.size - s.base) * k);
    }

    // ------------------------------------------------------------------ jogador: objeto na mao direita

    /** Chamado pela camada do jogador (ossos ja na pose do DMZ): desenha o objeto como o Minecraft desenha um item na mao. */
    public static void renderPlayer(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                                    PlayerModel<AbstractClientPlayer> model) {
        if (HELD.isEmpty()) return;
        ItemStack stack = held(player);
        if (stack.isEmpty()) return;
        pose.pushPose();
        model.rightArm.translateAndRotate(pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90f));
        pose.mulPose(Axis.YP.rotationDegrees(180f));
        pose.translate(-1f / 16f, 0.125f, -0.625f);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer()
                .renderItem(player, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light);
        pose.popPose();
    }

    // ------------------------------------------------------------------ chefes do GeckoLib

    /** Antes de desenhar: liga o rastreio do antebraco (para achar a mao) e aplica o inchaco. */
    public static void geoPre(software.bernie.geckolib.event.GeoRenderEvent.Entity.Pre event) {
        Entity e = event.getEntity();
        if (e == null || event.isCanceled()) return;
        if (HELD.containsKey(e.getId())) {
            event.getModel().getBone("right_forearm").ifPresent(b -> b.setTrackingMatrices(true));
            event.getModel().getBone("right_arm").ifPresent(b -> b.setTrackingMatrices(true));
        }
        if (SWELL.isEmpty()) return;
        float k = swellOf(e);
        if (k == 1f) return;
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        ps.scale(k, k, k);
        PUSHED.put(e.getId(), true);
    }

    /** Depois de desenhar: tira o inchaco e desenha o objeto na mao do chefe. */
    public static void geoPost(software.bernie.geckolib.event.GeoRenderEvent.Entity.Post event) {
        Entity e = event.getEntity();
        if (e == null) return;
        PoseStack ps = event.getPoseStack();
        if (PUSHED.remove(e.getId()) != null) ps.popPose();
        if (HELD.isEmpty()) return;
        ItemStack stack = held(e);
        if (stack.isEmpty()) return;
        var bone = event.getModel().getBone("right_forearm").or(() -> event.getModel().getBone("right_arm")).orElse(null);
        if (bone == null || !bone.isTrackingMatrices()) return;
        boolean fore = bone.getName().equals("right_forearm");
        ps.pushPose();
        // matriz do osso relativa a onde o chefe foi desenhado (o PoseStack ja esta nesse ponto)
        ps.mulPoseMatrix(bone.getLocalSpaceMatrix());
        // ponta do antebraco (a mao), no espaco do osso: o braco pende para baixo
        ps.translate(bone.getPivotX() / 16f, (bone.getPivotY() - (fore ? 6.5f : 11f)) / 16f, bone.getPivotZ() / 16f);
        // para o jeito do Minecraft segurar (eixo y do braco para baixo, frente -z)
        ps.mulPose(Axis.XP.rotationDegrees(180f));
        ps.mulPose(Axis.XP.rotationDegrees(-90f));
        ps.mulPose(Axis.YP.rotationDegrees(180f));
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                event.getPackedLight(), net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, ps,
                event.getBufferSource(), e.level(), e.getId());
        ps.popPose();
    }
}
