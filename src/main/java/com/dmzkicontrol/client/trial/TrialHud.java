package com.dmzkicontrol.client.trial;

import com.dmzkicontrol.client.DmzStyle;
import com.dmzkicontrol.network.TrialHudS2C;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * HUD dos treinos da historia (5.3), no estilo do HUD do DMZ: nome e nivel, relogio, objetivo, barra do tempo e o
 * medidor do treino (energia, forca, consciencia...). No fim, "CONSEGUIU!" ou "FALHOU" e o TP ganho. Sem falas.
 */
public final class TrialHud {
    private static final int GOLD = 0xFFC94A, WHITE = 0xFFFFFF, RED = 0xFF5A4A, GREEN = 0x7CFF6B, CYAN = 0x6FD8FF, GREY = 0xB8B8B8;
    private static TrialHudS2C cur;
    private static int ticksLeft;
    private static int resultTicks;

    private TrialHud() {}

    public static void onPacket(TrialHudS2C m) {
        cur = m;
        ticksLeft = m.ticksLeft();
        resultTicks = m.state() == TrialHudS2C.WIN || m.state() == TrialHudS2C.FAIL ? 80 : 0;
        if (m.state() == TrialHudS2C.NONE) cur = null;
    }

    public static boolean active() {
        return cur != null && cur.state() == TrialHudS2C.RUNNING;
    }

    public static void clientTick() {
        if (cur == null) return;
        if (cur.state() == TrialHudS2C.RUNNING && ticksLeft > 0) ticksLeft--;
        if (resultTicks > 0 && --resultTicks == 0) cur = null;
    }

    public static void reset() {
        cur = null;
        resultTicks = 0;
    }

    private static Component goal(TrialHudS2C m) {
        String base = "trial.dmzkicontrol." + m.id() + ".goal";
        String key = m.phase() > 0 && I18n.exists(base + m.phase()) ? base + m.phase() : base;
        return Component.translatable(key, m.cur(), m.max(), m.extra());
    }

    public static final IGuiOverlay OVERLAY = (gui, g, partial, w, h) -> {
        TrialHudS2C m = cur;
        if (m == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        float cx = w / 2f;
        float y = 12f;
        DmzStyle.text(g, Component.translatable("trial.dmzkicontrol.hud.title", Component.translatable("trial.dmzkicontrol." + m.id() + ".name"), m.level()),
                cx, y, 1.0f, 0.5f, GOLD, 1f);
        if (m.state() == TrialHudS2C.RUNNING) {
            y += 12f;
            int col = WHITE;
            if (m.total() > 0) {
                int secs = (ticksLeft + 19) / 20;
                float urgent = secs <= 10 ? 0.5f + 0.5f * Mth.sin((mc.player.tickCount + partial) * 0.6f) : 0f;
                col = DmzStyle.mix(WHITE, RED, secs <= 10 ? 0.6f + 0.4f * urgent : 0f);
                DmzStyle.text(g, Component.literal(String.format("%d:%02d", secs / 60, secs % 60)), cx, y, 2.0f + urgent * 0.15f, 0.5f, col, 1f);
                y += 20f;
            }
            DmzStyle.text(g, goal(m), cx, y, 0.9f, 0.5f, WHITE, 0.95f);
            y += 12f;
            int bw = 140, bx = (int) cx - bw / 2;
            if (m.total() > 0) {
                float frac = Mth.clamp(ticksLeft / (float) m.total(), 0f, 1f);
                g.fill(bx - 1, (int) y - 1, bx + bw + 1, (int) y + 4, 0xAA000000);
                g.fill(bx, (int) y, bx + Math.round(bw * frac), (int) y + 3, DmzStyle.argb(1f, col == WHITE ? GOLD : col));
                y += 7f;
            }
            if (m.meter() >= 0) {
                float frac = Mth.clamp(m.meter() / 1000f, 0f, 1f);
                int mc2 = frac < 0.25f ? RED : CYAN;
                g.fill(bx - 1, (int) y - 1, bx + bw + 1, (int) y + 6, 0xAA000000);
                g.fill(bx, (int) y, bx + Math.round(bw * frac), (int) y + 5, DmzStyle.argb(1f, mc2));
                String mk = "trial.dmzkicontrol." + m.id() + ".meter";
                if (I18n.exists(mk)) DmzStyle.text(g, Component.translatable(mk), bx - 4, y - 1, 0.7f, 1f, GREY, 0.9f);
            }
        } else {
            boolean win = m.state() == TrialHudS2C.WIN;
            float t = resultTicks / 80f;
            float pop = 1f + 0.3f * Math.max(0f, (t - 0.85f) / 0.15f);
            float alpha = Math.min(1f, t * 3f);
            DmzStyle.text(g, Component.translatable(win ? "trial.dmzkicontrol.win" : "trial.dmzkicontrol.fail"), cx, h * 0.28f, 2.6f * pop, 0.5f, win ? GREEN : RED, alpha);
            if (!win) DmzStyle.text(g, Component.translatable("trial.dmzkicontrol.fail." + m.reason()), cx, h * 0.28f + 26f, 1f, 0.5f, WHITE, alpha);
            if (m.tp() > 0) DmzStyle.text(g, Component.translatable("trial.dmzkicontrol.hud.tp", m.tp()), cx, h * 0.28f + (win ? 26f : 38f), 1.1f, 0.5f, GOLD, alpha);
        }
    };
}
