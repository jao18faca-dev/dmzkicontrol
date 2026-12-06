package com.dmzkicontrol.client;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.compat.UltraCompat;
import com.dmzkicontrol.config.KiControlClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Com o DMZ Ultra: na primeira vez que entra num mundo, pergunta qual HUD usar; ao entrar, reaplica a escolha;
 * /dmzhud abre a escolha de novo.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class UltraHudClient {
    /** Ticks ate abrir a pergunta (deixa o mundo terminar de carregar e as telas de entrada fecharem). */
    private static int askIn = -1;
    private static boolean openNext;

    private UltraHudClient() {}

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        com.dmzkicontrol.client.hud.FightHud.reset();
        if (!UltraCompat.present()) return;
        KiControlClientConfig.UltraHud mode = UltraHud.mode();
        if (mode == KiControlClientConfig.UltraHud.ASK) askIn = 60;
        UltraHud.apply(mode);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (openNext) {
            openNext = false;
            mc.setScreen(new HudChoiceScreen(null));
            return;
        }
        if (askIn < 0 || mc.player == null) return;
        if (mc.screen != null) return; // espera as outras telas (carregamento, tutorial) fecharem
        if (--askIn > 0) return;
        askIn = -1;
        if (UltraHud.mode() == KiControlClientConfig.UltraHud.ASK && UltraHud.available()) mc.setScreen(new HudChoiceScreen(null));
    }

    @SubscribeEvent
    public static void onClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dmzhud").then(Commands.literal("luta").executes(ctx -> {
            boolean on = com.dmzkicontrol.client.hud.FightHud.toggle();
            ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable(on ? "gui.dmzkicontrol.fight_hud.on" : "gui.dmzkicontrol.fight_hud.off"), false);
            return 1;
        })).executes(ctx -> {
            if (!UltraHud.available()) {
                ctx.getSource().sendFailure(net.minecraft.network.chat.Component.translatable("gui.dmzkicontrol.hud_choice.no_ultra"));
                return 0;
            }
            openNext = true; // o chat ainda esta fechando: abre no proximo tick
            return 1;
        }));
        // teste do corpo com partes: afunda a barriga do chefe mais proximo por 4 s
        event.getDispatcher().register(Commands.literal("dmzbarriga").executes(ctx -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return 0;
            net.minecraft.world.entity.Entity best = null;
            for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof com.dragonminez.common.init.entities.sagas.DBSagasEntity)) continue;
                if (best == null || e.distanceToSqr(mc.player) < best.distanceToSqr(mc.player)) best = e;
            }
            if (best == null) return 0;
            com.dmzkicontrol.client.body.BodyDent.hit(best, 1.0f, 80);
            return 1;
        }));
        event.getDispatcher().register(Commands.literal("dmzdemo").executes(ctx -> {
            boolean on = com.dmzkicontrol.client.encounter.EncClient.toggleDemo();
            ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable(on ? "enc.dmzkicontrol.demo_on" : "enc.dmzkicontrol.demo_off"), false);
            return 1;
        }));
    }
}
