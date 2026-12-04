package com.dmzkicontrol.client;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.network.AgeS2C;
import com.dmzkicontrol.story.StoryAge;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Lado do cliente da idade (4.34): poe a escala no personagem de cada jogador visivel e guarda a propria idade. */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientAge {
    private ClientAge() {}

    private static final Map<UUID, Float> SCALE = new HashMap<>();
    private static final Map<UUID, Integer> AGE = new HashMap<>();

    public static void update(AgeS2C m) {
        SCALE.put(m.player(), m.scale());
        AGE.put(m.player(), m.age());
    }

    /** Idade do jogador local (-1 = sem idade). */
    public static int mine() {
        Player p = Minecraft.getInstance().player;
        return p == null ? -1 : AGE.getOrDefault(p.getUUID(), -1);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || SCALE.isEmpty()) return;
        for (Player p : mc.level.players()) {
            Float s = SCALE.get(p.getUUID());
            if (s != null) StoryAge.applyLocal(p, s);
        }
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut e) {
        SCALE.clear();
        AGE.clear();
    }

    private static Method uiWidth;

    /** Largura da tela de menu do DMZ ({@code ScaledScreen.getUiWidth}), ou a largura da janela. */
    public static int uiWidth(Object screen) {
        try {
            if (uiWidth == null) {
                for (Class<?> c = screen.getClass(); c != null && uiWidth == null; c = c.getSuperclass()) {
                    try {
                        uiWidth = c.getDeclaredMethod("getUiWidth");
                        uiWidth.setAccessible(true);
                    } catch (NoSuchMethodException ignored) {
                    }
                }
            }
            if (uiWidth != null) return (Integer) uiWidth.invoke(screen);
        } catch (Throwable ignored) {
        }
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }
}
