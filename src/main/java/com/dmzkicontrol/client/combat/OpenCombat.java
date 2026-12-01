package com.dmzkicontrol.client.combat;

import com.dmzkicontrol.client.ArmAnimDriver;
import com.dmzkicontrol.client.DmzStyle;
import com.dmzkicontrol.client.anime.AnimeBackdrop;
import com.dmzkicontrol.client.anime.AnimeFx;
import com.dmzkicontrol.network.ComboHitS2C;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * Combate normal (fora das cenas) com cara de luta de anime: cada golpe que entra toca um golpe diferente da
 * sequencia (jab, gancho, soco, chute, soco no estomago) em quem bateu, o alvo amassa e o quadro congela um
 * instante; a finalizacao congela mais, estica o alvo e pisca o fundo de anime. O choque de golpes empurra os
 * dois. No canto, o contador do combo.
 */
public final class OpenCombat implements IGuiOverlay {
    public static final OpenCombat OVERLAY = new OpenCombat();

    private static final String[] STRING = {
            "dmzkicontrol.cs.combo_jab", "dmzkicontrol.cs.combo_hook", "dmzkicontrol.cs.dbz_dash_punch",
            "dmzkicontrol.cs.combo_kick", "dmzkicontrol.cs.dbz_gut_punch"};
    private static final String[] FINISH = {"dmzkicontrol.cs.dbz_hammer", "dmzkicontrol.cs.dbz_flying_kick", "dmzkicontrol.cs.double_axe"};

    private static int combo;
    private static long comboAt = -100;
    private static int finishers;

    private OpenCombat() {}

    public static void onHit(ComboHitS2C m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity atk = mc.level.getEntity(m.attacker());
        Entity vic = mc.level.getEntity(m.victim());
        long now = mc.level.getGameTime();
        switch (m.kind()) {
            case ComboHitS2C.HIT -> {
                if (atk instanceof AbstractClientPlayer p && m.index() > 0) ArmAnimDriver.play(p, STRING[(m.index() - 1) % STRING.length], 8);
                AnimeFx.jolt(vic, 0.45f);
                AnimeFx.openFreeze(atk, vic, 2);
            }
            case ComboHitS2C.FINISHER -> {
                if (atk instanceof AbstractClientPlayer p) ArmAnimDriver.play(p, FINISH[finishers++ % FINISH.length], 12);
                AnimeFx.jolt(vic, 1.25f);
                AnimeFx.openFreeze(atk, vic, 5);
                if (atk == mc.player) AnimeBackdrop.pulse(7);
            }
            case ComboHitS2C.CLASH -> {
                AnimeFx.jolt(atk, 0.7f);
                AnimeFx.jolt(vic, 0.7f);
                AnimeFx.openFreeze(atk, vic, 4);
            }
            default -> {
            }
        }
        if (atk == mc.player && m.kind() != ComboHitS2C.CLASH && m.index() > 0) {
            combo = m.index();
            comboAt = now;
        }
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partial, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || combo < 2 || mc.options.hideGui) return;
        double age = mc.level.getGameTime() + partial - comboAt;
        if (age > 40) return;
        float a = (float) Mth.clamp((40 - age) / 10.0, 0, 1);
        // numero grande que "salta" a cada golpe, embaixo dele a palavra pequena
        float pop = (float) (1 + 0.35 * Math.max(0, 1 - age / 4.0));
        float x = w * 0.84f, y = h * 0.42f;
        DmzStyle.text(g, Component.literal(String.valueOf(combo)), x, y, 2.6f * pop, 0.5f, 0xFFD34A, a);
        DmzStyle.text(g, Component.translatable("combat.dmzkicontrol.hits"), x, y + 24, 1f, 0.5f, 0xFFFFFF, a * 0.85f);
    }
}
