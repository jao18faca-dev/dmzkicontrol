package com.dmzkicontrol.client;

import net.minecraft.client.Minecraft;

/** Botoes da aba "Treinar" do Senhor Kaio (mixin no dialogo do DMZ): fecha o dialogo e pede o treino ao servidor. */
public final class KaioTab {
    private KaioTab() {}

    public static void run(String training) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.setScreen(null);
        mc.player.connection.sendCommand("dmzkaio " + training);
    }
}
