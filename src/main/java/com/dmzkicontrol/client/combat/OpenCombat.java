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

    /** Sequencia (nome, ticks): jab, direto, gancho, chute giratorio, soco no estomago. Comecam e acabam neutros. */
    private static final String[] STRING = {
            "dmzkicontrol.cs.o_jab", "dmzkicontrol.cs.o_cross", "dmzkicontrol.cs.o_hook",
            "dmzkicontrol.cs.o_kick", "dmzkicontrol.cs.o_body"};
    private static final int[] STRING_TICKS = {7, 8, 8, 10, 9};
    private static final String[] FINISH = {"dmzkicontrol.cs.o_hammer", "dmzkicontrol.cs.o_flying_kick", "dmzkicontrol.cs.o_uppercut"};
    private static final int[] FINISH_TICKS = {18, 16, 19};

    private static int combo;
    private static long comboAt = -100;
    private static int finishers;
    private static int comboVictim = -1;
    private static float comboStartHp;
    /** Sequencia do jogador local: anda no clique (nao espera o servidor), assim o golpe sai na hora. */
    private static int localStep;
    private static long localAt = -100;

    private OpenCombat() {}

    /** Botao de ataque fora das cenas: o golpe da vez sai na hora, acertando ou no vazio. */
    public static void onAttackKey(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack() || event.isCanceled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.player.isSpectator()) return;
        if (!com.dmzkicontrol.config.KiControlConfig.get().combat.impactFeel) return;
        // quebrando bloco o braco do Minecraft continua o de sempre
        if (mc.hitResult != null && mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        if (!mc.player.getMainHandItem().isEmpty() && !(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult)) return;
        long now = mc.level.getGameTime();
        if (now - localAt < 4) return; // deixa o golpe anterior encostar
        if (now - localAt > 30) localStep = 0;
        int i = localStep++ % STRING.length;
        localAt = now;
        ArmAnimDriver.play(mc.player, STRING[i], STRING_TICKS[i]);
        com.dmzkicontrol.client.body.BossMoves.whoosh(mc.player);
    }

    public static void onHit(ComboHitS2C m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity atk = mc.level.getEntity(m.attacker());
        Entity vic = mc.level.getEntity(m.victim());
        long now = mc.level.getGameTime();
        switch (m.kind()) {
            case ComboHitS2C.HIT -> {
                // o jogador local ja tocou o golpe no clique; os outros tocam aqui
                if (atk instanceof AbstractClientPlayer p && p != mc.player && m.index() > 0) {
                    int i = (m.index() - 1) % STRING.length;
                    ArmAnimDriver.play(p, STRING[i], STRING_TICKS[i]);
                }
                int d = atk == mc.player ? 1 : 0;
                if (vic instanceof AbstractClientPlayer vp) ArmAnimDriver.react(vp, false);
                else com.dmzkicontrol.client.body.BossMoves.react(vic, false);
                AnimeFx.jolt(vic, 0.6f, atk, d + 2);
                AnimeFx.openFreeze(atk, vic, 2, d);
            }
            case ComboHitS2C.FINISHER -> {
                int i = finishers++ % FINISH.length;
                if (atk instanceof AbstractClientPlayer p) ArmAnimDriver.play(p, FINISH[i], FINISH_TICKS[i]);
                if (atk == mc.player) {
                    localStep = 0;
                    localAt = now;
                    AnimeBackdrop.pulse(8);
                }
                if (vic instanceof AbstractClientPlayer vp) ArmAnimDriver.react(vp, true);
                else com.dmzkicontrol.client.body.BossMoves.react(vic, true);
                AnimeFx.jolt(vic, 1.4f, atk, 8);
                AnimeFx.openFreeze(atk, vic, 5, 3);
            }
            case ComboHitS2C.CLASH -> {
                AnimeFx.jolt(atk, 0.7f, vic, 4);
                AnimeFx.jolt(vic, 0.7f, atk, 4);
                AnimeFx.openFreeze(atk, vic, 4);
            }
            case ComboHitS2C.BOUNCE -> {
                // bateu na parede ou no chao: o impacto e a animacao sao do DMZ; aqui so congela ele um instante
                AnimeFx.openFreeze(vic, vic, 3);
            }
            default -> {
            }
        }
        if (atk == mc.player && m.kind() != ComboHitS2C.CLASH && m.index() > 0) {
            // dano da sequencia: vida do alvo quando ela comecou menos a de agora
            if (m.index() == 1 || vic == null || vic.getId() != comboVictim) {
                comboVictim = vic == null ? -1 : vic.getId();
                comboStartHp = vic instanceof net.minecraft.world.entity.LivingEntity le ? le.getHealth() : 0f;
            }
            combo = m.index();
            comboAt = now;
        }
        if (atk == mc.player) com.dmzkicontrol.client.hud.FightHud.partner(vic);
        else if (vic == mc.player) com.dmzkicontrol.client.hud.FightHud.partner(atk);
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
        if (com.dmzkicontrol.client.hud.FightHud.enabled()) {
            // HUD de luta: embaixo da moldura do jogador, o numero e o dano somado da sequencia
            float x = 14f, y = 78f;
            DmzStyle.text(g, Component.literal(String.valueOf(combo)), x, y, 2.2f * pop, 0f, 0xFFD34A, a);
            float nw = Minecraft.getInstance().font.width(String.valueOf(combo)) * 2.2f;
            DmzStyle.text(g, Component.translatable("combat.dmzkicontrol.hits"), x + nw + 4, y + 7, 0.9f, 0f, 0xFFFFFF, a * 0.9f);
            Entity v = mc.level.getEntity(comboVictim);
            float now = v instanceof net.minecraft.world.entity.LivingEntity le && le.isAlive() ? le.getHealth() : 0f;
            int dmg = Math.round(Math.max(0f, comboStartHp - now));
            if (dmg > 0) DmzStyle.text(g, Component.literal(String.valueOf(dmg)), x + 2, y + 21, 1.1f, 0f, 0xFFFFFF, a * 0.85f);
            return;
        }
        float x = w * 0.84f, y = h * 0.42f;
        DmzStyle.text(g, Component.literal(String.valueOf(combo)), x, y, 2.6f * pop, 0.5f, 0xFFD34A, a);
        DmzStyle.text(g, Component.translatable("combat.dmzkicontrol.hits"), x, y + 24, 1f, 0.5f, 0xFFFFFF, a * 0.85f);
    }
}
