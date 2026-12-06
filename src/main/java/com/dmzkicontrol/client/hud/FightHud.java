package com.dmzkicontrol.client.hud;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.client.DmzStyle;
import com.dmzkicontrol.config.KiControlClientConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * HUD de luta (inspirada no arranjo das lutas 3D de Dragon Ball, com desenho proprio): o seu personagem numa moldura
 * redonda no canto esquerdo e o alvo no direito, cada um com o modelo de verdade dentro, vida inclinada em gomos com o
 * pedaco perdido descendo devagar, ki na cor da aura, stamina e o selo da forma. Os numeros vem do DragonMineZ.
 */
public final class FightHud implements IGuiOverlay {
    public static final FightHud INSTANCE = new FightHud();
    /** Barras do DMZ que a moldura substitui (o resto da HUD dele continua). */
    public static final Set<ResourceLocation> REPLACES = Set.of(new ResourceLocation("dragonminez", "xenoversehud"),
            new ResourceLocation("dragonminez", "alternativehud"), new ResourceLocation("dragonminez", "modernhud"),
            new ResourceLocation("dragonminez", "minecrafthud"));

    private static final int GOLD = 0xFFD34A;
    private static final int TRAIL = 0xE03A2E;
    private static final float R = 22f;
    /** Ultimo com quem trocou golpes (sem trava de mira): fica na moldura da direita por 8 s. */
    private static int partner = -1;
    private static long partnerAt = -1000;
    private static boolean portraitsOk = true;
    private static int shownTarget = -1;
    private static double targetSince, lostAt = -1;
    private static LivingEntity lastTarget;
    /** Vida mostrada por entidade: {mostrada, rastro vermelho, tick em que caiu}. */
    private static final Map<Integer, float[]> SHOWN = new HashMap<>();

    private FightHud() {}

    public static boolean enabled() {
        try {
            return KiControlClientConfig.INSTANCE.fightHud.get() && !Minecraft.getInstance().options.hideGui;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean ringEnabled() {
        try {
            return enabled() && KiControlClientConfig.INSTANCE.qteRing.get();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Liga ou desliga (/dmzhud luta) e reaplica a escolha do DMZ Ultra (a moldura dele sai quando esta entra). */
    public static boolean toggle() {
        boolean on = !KiControlClientConfig.INSTANCE.fightHud.get();
        KiControlClientConfig.INSTANCE.fightHud.set(on);
        KiControlClientConfig.SPEC.save();
        com.dmzkicontrol.client.UltraHud.apply(com.dmzkicontrol.client.UltraHud.mode());
        return on;
    }

    /** Trocou golpes com alguem (combate aberto): a moldura da direita mostra ele. */
    public static void partner(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (e == null || e == mc.player || mc.level == null) return;
        partner = e.getId();
        partnerAt = mc.level.getGameTime();
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partial, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled() || mc.player == null || mc.level == null || mc.player.isSpectator()) return;
        if (com.dmzkicontrol.client.encounter.EncClient.active()) return; // na cena quem desenha e o EncHud
        draw(g, partial, w, 6f, null, null);
    }

    /** As duas molduras a partir de "top"; alvo forcado (chefe da cena) e marcas de fase na vida dele. */
    public static void draw(GuiGraphics g, float partial, int w, float top, LivingEntity forced, float[] marks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        try {
            frame(g, mc.player, false, top, w, partial, null, 0f);
            LivingEntity t = forced != null ? forced : target();
            if (t != null && !t.isAlive()) t = null;
            double now = mc.level.getGameTime() + partial;
            // o alvo entra deslizando da borda e sai do mesmo jeito (o ultimo fica uns ticks saindo)
            if (t != null) {
                if (t.getId() != shownTarget) {
                    shownTarget = t.getId();
                    targetSince = now;
                }
                lastTarget = t;
                lostAt = -1;
            } else if (lastTarget != null) {
                if (lostAt < 0) lostAt = now;
                if (now - lostAt > 8 || mc.level.getEntity(lastTarget.getId()) == null) {
                    lastTarget = null;
                    shownTarget = -1;
                }
            }
            LivingEntity show = t != null ? t : lastTarget;
            if (show != null) {
                float in = (float) Mth.clamp((now - targetSince) / 6.0, 0, 1);
                float out = lostAt < 0 ? 0f : (float) Mth.clamp((now - lostAt) / 6.0, 0, 1);
                float slide = (1 - easeOut(in)) * 90f + out * out * 120f;
                frame(g, show, true, top, w, partial, marks, slide);
            }
        } catch (Throwable ex) {
            KiControlMod.LOGGER.debug("[HUD] moldura: {}", ex.toString());
        }
    }

    private static LivingEntity target() {
        Minecraft mc = Minecraft.getInstance();
        try {
            LivingEntity lock = com.dragonminez.client.events.LockOnEvent.getLockedTarget();
            if (lock != null && lock.isAlive()) return lock;
        } catch (Throwable ignored) {
        }
        if (partner >= 0 && mc.level.getGameTime() - partnerAt < 160 && mc.level.getEntity(partner) instanceof LivingEntity le) return le;
        return null;
    }

    // ------------------------------------------------------------------ moldura

    private static float easeOut(float u) {
        return 1 - (1 - u) * (1 - u) * (1 - u);
    }

    private static void frame(GuiGraphics g, LivingEntity e, boolean right, float top, int w, float partial, float[] marks, float slide) {
        Minecraft mc = Minecraft.getInstance();
        double now = mc.level.getGameTime() + partial;
        float[] hpRaw = health(e);
        float hp = Mth.clamp(hpRaw[0] / Math.max(1f, hpRaw[1]), 0f, 1f);
        // {mostrada, rastro, tick em que caiu, vida real anterior, ultimo quadro}
        float[] st = SHOWN.computeIfAbsent(e.getId(), k -> new float[]{hp, hp, -100, hp, (float) now});
        if (hp < st[3] - 1e-4f) st[2] = (float) now;
        st[3] = hp;
        // anda pelo tempo do jogo, nao pelo quadro (igual em 30 e em 144 FPS)
        float dt = (float) Mth.clamp(now - st[4], 0, 5);
        st[4] = (float) now;
        // apanhou: a moldura treme e o retrato pisca em vermelho
        double hurt = now - st[2];
        float shake = hurt >= 0 && hurt < 8 ? (float) (Math.sin(hurt * 2.6) * 3.0 * (1 - hurt / 8.0)) : 0f;
        g.pose().pushPose();
        g.pose().translate((right ? slide : -slide) + shake, 0, 0);
        float cx = right ? w - 8 - R : 8 + R, cy = top + R + 2;
        int aura = aura(e);
        // retrato
        disc(g, cx, cy, R + 3, DmzStyle.argb(0.92f, 0x0B0B14));
        disc(g, cx, cy, R, DmzStyle.argb(0.85f, DmzStyle.mix(0x15151F, aura, 0.25f)));
        boolean drew = portrait(g, e, cx, cy, right);
        // o recorte do modelo e quadrado: uma borda escura por cima (na frente do modelo) arredonda os cantos
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        if (drew) ring(g, cx, cy, R + 4.6f, 9.4f, DmzStyle.argb(1f, 0x0B0B14));
        if (hurt >= 0 && hurt < 6) disc(g, cx, cy, R, DmzStyle.argb(0.45f * (float) (1 - hurt / 6.0), 0xFF3A2A));
        ring(g, cx, cy, R + 1.5f, 3f, DmzStyle.argb(1f, aura));
        ring(g, cx, cy, R + 3.6f, 1f, DmzStyle.argb(0.6f, 0x000000));
        g.pose().popPose();

        // barras saindo do retrato para o meio da tela
        float len = Math.min(170f, w * 0.30f);
        float sx = right ? cx - R - 6 : cx + R + 6;
        float dir = right ? -1 : 1;
        st[0] += (hp - st[0]) * (float) (1 - Math.exp(-dt * 6));
        if (now - st[2] > 12) st[1] += (st[0] - st[1]) * (float) (1 - Math.exp(-dt * 0.35));
        if (st[1] < st[0]) st[1] = st[0];

        // nome cortado na largura da barra (nome comprido nao invade o meio da tela)
        String name = e.getDisplayName().getString();
        int maxW = Math.round((len - 10) / 0.9f);
        if (mc.font.width(name) > maxW) name = mc.font.plainSubstrByWidth(name, maxW - mc.font.width("...")) + "...";
        DmzStyle.text(g, Component.literal(name), right ? sx - 6 : sx + 6, top + 4, 0.9f, right ? 1f : 0f, 0xFFFFFF, 1f);
        float yH = top + 15;
        slant(g, sx, yH, len, 9f, 1f, dir, DmzStyle.argb(0.85f, 0x0E0E16), DmzStyle.argb(0.85f, 0x1C1C28));
        slant(g, sx, yH, len, 9f, st[1], dir, DmzStyle.argb(1f, TRAIL), DmzStyle.argb(1f, 0x9A1C14));
        int hc = healthColor(st[0]);
        slant(g, sx, yH, len, 9f, st[0], dir, DmzStyle.argb(1f, DmzStyle.mix(hc, 0xFFFFFF, 0.25f)), DmzStyle.argb(1f, hc));
        // vida baixa: a barra pulsa em vermelho
        if (st[0] < 0.25f) {
            float pulse = (float) (0.5 + 0.5 * Math.sin(now * 0.45));
            slant(g, sx, yH, len, 9f, st[0], dir, DmzStyle.argb(0.45f * pulse, 0xFF2020), DmzStyle.argb(0.25f * pulse, 0xFF2020));
        }
        // gomos: um a cada 10%
        for (int i = 1; i < 10; i++) gap(g, sx + dir * len * i / 10f, yH, 9f, dir, DmzStyle.argb(0.75f, 0x0B0B14));
        if (marks != null) for (float m : marks) gap(g, sx + dir * len * m, yH - 2, 13f, dir, DmzStyle.argb(1f, 0xFFFFFF));

        float[] ki = ki(e);
        if (ki != null) {
            float yK = yH + 12;
            slant(g, sx + dir * 4, yK, len * 0.86f, 5f, 1f, dir, DmzStyle.argb(0.8f, 0x0E0E16), DmzStyle.argb(0.8f, 0x1C1C28));
            slant(g, sx + dir * 4, yK, len * 0.86f, 5f, ki[0], dir, DmzStyle.argb(1f, DmzStyle.mix(aura, 0xFFFFFF, 0.45f)), DmzStyle.argb(1f, aura));
            // carregando ki: um brilho corre pela barra
            if (ki[2] > 0.5f && ki[0] > 0.1f) {
                float kl = len * 0.86f;
                float pos = (float) ((now * 0.05) % 1.0) * ki[0];
                float wdt = Math.min(0.1f, ki[0] - pos);
                if (wdt > 0.01f) slant(g, sx + dir * (4 + kl * pos), yK, kl, 5f, wdt, dir,
                        DmzStyle.argb(0.75f, 0xFFFFFF), DmzStyle.argb(0.3f, 0xFFFFFF));
            }
            float yS = yK + 7;
            slant(g, sx + dir * 7, yS, len * 0.62f, 2.5f, 1f, dir, DmzStyle.argb(0.7f, 0x0E0E16), DmzStyle.argb(0.7f, 0x0E0E16));
            slant(g, sx + dir * 7, yS, len * 0.62f, 2.5f, ki[1], dir, DmzStyle.argb(1f, 0xFFE9A0), DmzStyle.argb(1f, GOLD));
            power(g, e, right ? sx - 8 : sx + 8, yS + 5, right, now);
        }
        // selo da forma, embaixo do retrato
        Component form = form(e);
        if (form != null) {
            var font = mc.font;
            float fw = font.width(form) * 0.7f + 8;
            float fy = cy + R + 3;
            g.fill(Math.round(cx - fw / 2), Math.round(fy), Math.round(cx + fw / 2), Math.round(fy + 8), DmzStyle.argb(0.85f, 0x0B0B14));
            g.fill(Math.round(cx - fw / 2), Math.round(fy + 7), Math.round(cx + fw / 2), Math.round(fy + 8), DmzStyle.argb(1f, aura));
            DmzStyle.text(g, form, cx, fy + 1, 0.7f, 0.5f, GOLD, 1f);
        }
        g.pose().popPose();
    }

    /** Modelo de verdade dentro do circulo, do peito para cima, virado de tres quartos para o meio da tela. */
    private static boolean portrait(GuiGraphics g, LivingEntity e, float cx, float cy, boolean right) {
        if (!portraitsOk || e.isInvisible()) return false;
        try {
            if (!KiControlClientConfig.INSTANCE.fightPortraits.get()) return false;
        } catch (Throwable t) {
            return false;
        }
        float height = Math.max(0.4f, e.getBbHeight());
        float head = Math.max(0.42f, 0.30f * height);
        int scale = Math.max(2, Math.round(R * 1.15f / head));
        int fx = Math.round(cx), fy = Math.round(cy + e.getEyeHeight() * scale + R * 0.15f);
        float yb = e.yBodyRot, ybo = e.yBodyRotO, yr = e.getYRot(), xr = e.getXRot(), yh = e.yHeadRot, yho = e.yHeadRotO;
        float turn = right ? -28f : 28f;
        // o recorte nao segue a translacao da moldura (deslize e tremor): soma na mao
        Matrix4f cur = g.pose().last().pose();
        float tx = cur.m30(), ty = cur.m31();
        g.enableScissor(Math.round(cx - R + tx), Math.round(cy - R + ty), Math.round(cx + R + tx), Math.round(cy + R + ty));
        try {
            e.yBodyRot = 180f + turn;
            e.yBodyRotO = e.yBodyRot;
            e.setYRot(180f + turn);
            e.setXRot(0f);
            e.yHeadRot = e.getYRot();
            e.yHeadRotO = e.getYRot();
            Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
            Quaternionf camera = new Quaternionf().rotateX((float) Math.toRadians(-6));
            pose.mul(camera);
            InventoryScreen.renderEntityInInventory(g, fx, fy, scale, pose, camera, e);
            return true;
        } catch (Throwable ex) {
            // modelo que nao desenha fora do mundo: fica o circulo na cor da aura (sem tentar de novo)
            portraitsOk = false;
            KiControlMod.LOGGER.warn("[HUD] retrato desligado: {}", ex.toString());
            return false;
        } finally {
            e.yBodyRot = yb;
            e.yBodyRotO = ybo;
            e.setYRot(yr);
            e.setXRot(xr);
            e.yHeadRot = yh;
            e.yHeadRotO = yho;
            g.disableScissor();
        }
    }

    /** Poder de luta mostrado por entidade: {mostrado, alvo, tick do ultimo salto grande}. */
    private static final Map<Integer, double[]> POWER = new HashMap<>();

    /**
     * Poder de luta embaixo das barras (o mesmo numero do menu e do rastreador do DMZ, com a forma do anime): sobe ou
     * desce contando e, num salto grande (transformacao), brilha em dourado.
     */
    private static void power(GuiGraphics g, LivingEntity e, float x, float y, boolean right, double now) {
        var s = stats(e);
        if (s == null) return;
        double bp;
        try {
            bp = s.getBattlePowerExact();
        } catch (Throwable t) {
            return;
        }
        if (!Double.isFinite(bp) || bp <= 0 || bp >= Float.MAX_VALUE) return;
        double[] st = POWER.computeIfAbsent(e.getId(), k -> new double[]{bp, bp, -100});
        if (bp > st[1] * 3 || bp < st[1] / 3) st[2] = now;
        st[1] = bp;
        // conta em escala de log: o salto de 50 vezes leva o mesmo tempo que o de 2
        double a = Math.log(Math.max(1, st[0])), b = Math.log(bp);
        st[0] = Math.abs(b - a) < 1e-3 ? bp : Math.exp(a + (b - a) * Math.min(1, 0.04 + 0.06 * Math.min(4, Minecraft.getInstance().getDeltaFrameTime() * 3)));
        double since = now - st[2];
        float glow = since >= 0 && since < 30 ? (float) (1 - since / 30.0) : 0f;
        int col = DmzStyle.mix(0xFFE9A0, 0xFFFFFF, glow);
        float sc = 0.75f + 0.15f * glow;
        String num = format(Math.round(st[0]));
        DmzStyle.text(g, Component.literal(num), x, y, sc, right ? 1f : 0f, col, 1f);
    }

    private static String format(long v) {
        boolean pt = Minecraft.getInstance().getLanguageManager().getSelected().startsWith("pt");
        String s = String.format(Locale.ROOT, "%,d", v);
        return pt ? s.replace(',', '.') : s;
    }

    // ------------------------------------------------------------------ dados do DMZ

    /** {tick, estado} por jogador: o DMZ calcula o estado uma vez por tick, nao a cada barra. */
    private static final Map<Integer, Object[]> STATE = new HashMap<>();

    private static com.dragonminez.client.gui.hud.HudPlayerState state(LivingEntity e) {
        var s = stats(e);
        if (s == null) return null;
        long tick = e.level().getGameTime();
        Object[] c = STATE.get(e.getId());
        if (c != null && (long) c[0] == tick) return (com.dragonminez.client.gui.hud.HudPlayerState) c[1];
        try {
            var st = com.dragonminez.client.gui.hud.HudPlayerState.of((Player) e, s);
            STATE.put(e.getId(), new Object[]{tick, st});
            return st;
        } catch (Throwable t) {
            return null;
        }
    }

    private static com.dragonminez.common.stats.StatsData stats(LivingEntity e) {
        if (!(e instanceof Player p)) return null;
        try {
            return com.dragonminez.common.stats.StatsProvider.get(com.dragonminez.common.stats.StatsCapability.INSTANCE, p).resolve().orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    /** {vida, vida maxima}: a do DMZ no jogador (a mesma das barras dele), a do Minecraft no resto. */
    private static float[] health(LivingEntity e) {
        var st = state(e);
        if (st != null && st.maxHealth() > 0) return new float[]{st.health(), st.maxHealth()};
        return new float[]{e.getHealth(), e.getMaxHealth()};
    }

    /** {ki, stamina, carregando (1/0)} de 0 a 1 (so jogador). */
    private static float[] ki(LivingEntity e) {
        var st = state(e);
        if (st == null) return null;
        try {
            return new float[]{Mth.clamp(st.energy() / Math.max(1f, st.maxEnergy()), 0, 1), Mth.clamp(st.stamina() / Math.max(1f, st.maxStamina()), 0, 1),
                    st.chargingKi() ? 1f : 0f};
        } catch (Throwable t) {
            return null;
        }
    }

    private static int aura(LivingEntity e) {
        var st = state(e);
        if (st != null) return st.auraColor() & 0xFFFFFF;
        return e instanceof Player ? 0x6FC8FF : 0xFF8A3A;
    }

    private static int healthColor(float f) {
        try {
            return com.dragonminez.client.gui.hud.HudPlayerState.healthColor(f) & 0xFFFFFF;
        } catch (Throwable t) {
            return f > 0.5f ? 0x5ADC4A : f > 0.2f ? 0xFFC23A : 0xFF4A3A;
        }
    }

    /** Nome da forma ativa do DMZ (nada na forma base). */
    private static Component form(LivingEntity e) {
        var s = stats(e);
        if (s == null) return null;
        try {
            var c = s.getCharacter();
            // forma e a de pilha juntas: "SSJ · x20"
            Component base = null, stack = null;
            if (c.hasActiveForm() && c.getActiveForm() != null) {
                String race = c.getRaceName() == null ? "" : c.getRaceName().toLowerCase(Locale.ROOT);
                base = Component.translatable("race.dragonminez." + race + ".form." + c.getActiveFormGroup() + "." + c.getActiveForm());
            }
            if (c.hasActiveStackForm() && c.getActiveStackForm() != null)
                stack = Component.translatable("race.dragonminez.stack.form." + c.getActiveStackFormGroup() + "." + c.getActiveStackForm());
            if (base != null && stack != null) return Component.empty().append(base).append(" · ").append(stack);
            return base != null ? base : stack;
        } catch (Throwable t) {
            return null;
        }
    }

    // ------------------------------------------------------------------ formas

    /**
     * Barra inclinada (paralelogramo) que sai de x0 na direcao dir; f e quanto dela esta cheia. Em cima a cor
     * clara, embaixo a escura.
     */
    private static void slant(GuiGraphics g, float x0, float y, float len, float h, float f, float dir, int top, int bot) {
        if (f <= 0.001f) return;
        float sk = h * 0.6f;
        float x1 = x0 + dir * len * f;
        // a ponta de dentro (do lado do retrato) fica reta; a de fora inclina
        quad(g, x0, y, x1 + dir * sk, y, x1, y + h, x0, y + h, top, top, bot, bot);
    }

    /** Risco inclinado separando os gomos. */
    private static void gap(GuiGraphics g, float x, float y, float h, float dir, int col) {
        float sk = h * 0.6f;
        quad(g, x + dir * sk - 0.6f, y, x + dir * sk + 0.6f, y, x + 0.6f, y + h, x - 0.6f, y + h, col, col, col, col);
    }

    private static void quad(GuiGraphics g, float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy,
                             int ca, int cb, int cc, int cd) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        v(b, m, ax, ay, ca);
        v(b, m, dx, dy, cd);
        v(b, m, cx, cy, cc);
        v(b, m, bx, by, cb);
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    private static void v(BufferBuilder b, Matrix4f m, float x, float y, int argb) {
        b.vertex(m, x, y, 0).color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF).endVertex();
    }

    public static void disc(GuiGraphics g, float cx, float cy, float r, int argb) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        v(b, m, cx, cy, argb);
        for (int i = 32; i >= 0; i--) {
            double a = i * Math.PI * 2 / 32;
            v(b, m, cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, argb);
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    public static void ring(GuiGraphics g, float cx, float cy, float r, float thick, int argb) {
        ellipse(g, cx, cy, r, r, 0f, thick, argb, argb);
    }

    /**
     * Anel eliptico (rx, ry, girado ang radianos) com a cor mudando em volta, de c0 na frente a c1 atras: o anel do
     * QTE deitado no chao.
     */
    public static void ellipse(GuiGraphics g, float cx, float cy, float rx, float ry, float ang, float thick, int c0, int c1) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
        int seg = 56;
        for (int i = 0; i <= seg; i++) {
            double t = i * Math.PI * 2 / seg;
            float k = (float) (0.5 - 0.5 * Math.sin(t));
            int col = DmzStyle.mix(c0 & 0xFFFFFF, c1 & 0xFFFFFF, k) | (Math.round(((c0 >>> 24) * (1 - k) + (c1 >>> 24) * k)) << 24);
            for (int s = 0; s < 2; s++) {
                float rr = s == 0 ? 1 + thick / (2 * Math.max(1, ry)) : 1 - thick / (2 * Math.max(1, ry));
                float ex = (float) Math.cos(t) * rx * rr, ey = (float) Math.sin(t) * ry * rr;
                v(b, m, cx + ex * ca - ey * sa, cy + ex * sa + ey * ca, col);
            }
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    /** Fim da luta ou do mundo: some o alvo e a vida guardada. */
    public static void reset() {
        partner = -1;
        SHOWN.clear();
        shownTarget = -1;
        POWER.clear();
        STATE.clear();
        lastTarget = null;
        lostAt = -1;
    }
}
