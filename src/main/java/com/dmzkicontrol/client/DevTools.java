package com.dmzkicontrol.client;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.client.encounter.EncClient;
import com.dmzkicontrol.encounter.EncScript;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

import java.io.File;

/**
 * Ferramentas so do cliente de teste (runClient). No jar do jogador nada disto e registrado.
 * /dmzpose <anim> [ticks]        -> toca uma animacao no proprio jogador (nossa sem prefixo, do DMZ com o nome inteiro)
 * /dmzpose chefe <anim>          -> toca no chefe mais perto (mc_, rx_, bx_, sx_, ki., skp., combat., base., evs.)
 * /dmzlento <fator>              -> animacoes mais lentas (0.25 = 4x); 1 volta ao normal
 * /dmzprints <N>                 -> print da cena a cada N ticks em screenshots/cena (0 desliga)
 * O contato de cada golpe do chefe contra a tecla mais perto sai no log ([Contato]).
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DevTools {
    private static int printEvery;
    private static long lastPrint;

    private DevTools() {}

    public static boolean dev() {
        return !FMLEnvironment.production;
    }

    @SubscribeEvent
    public static void onClientCommands(RegisterClientCommandsEvent event) {
        if (!dev()) return;
        var d = event.getDispatcher();
        d.register(Commands.literal("dmzpose")
                .then(Commands.literal("chefe").then(Commands.argument("anim", StringArgumentType.greedyString()).executes(c -> {
                    Entity b = nearestBoss();
                    String a = StringArgumentType.getString(c, "anim");
                    boolean ok = b != null && com.dmzkicontrol.client.body.BossMoves.play(b, a);
                    c.getSource().sendSystemMessage(Component.literal(ok ? "Chefe: " + a : "Sem chefe perto ou animacao desconhecida: " + a));
                    return ok ? 1 : 0;
                })))
                .then(Commands.argument("anim", StringArgumentType.word())
                        .executes(c -> pose(StringArgumentType.getString(c, "anim"), 60))
                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 2000))
                                .executes(c -> pose(StringArgumentType.getString(c, "anim"), IntegerArgumentType.getInteger(c, "ticks"))))));
        d.register(Commands.literal("dmzlento").then(Commands.argument("fator", DoubleArgumentType.doubleArg(0.02, 1.0)).executes(c -> {
            com.dmzkicontrol.client.anime.AnimClock.slow(DoubleArgumentType.getDouble(c, "fator"));
            c.getSource().sendSystemMessage(Component.literal("Animacoes a " + com.dmzkicontrol.client.anime.AnimClock.slow() + "x"));
            return 1;
        })));
        d.register(Commands.literal("dmzprints").then(Commands.argument("ticks", IntegerArgumentType.integer(0, 200)).executes(c -> {
            printEvery = IntegerArgumentType.getInteger(c, "ticks");
            c.getSource().sendSystemMessage(Component.literal(printEvery == 0 ? "Prints desligados" : "Print a cada " + printEvery + " ticks durante a cena"));
            return 1;
        })));
    }

    private static int pose(String anim, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0;
        ArmAnimDriver.play(mc.player, anim.contains(".") ? anim : "dmzkicontrol.cs." + anim, ticks);
        return 1;
    }

    private static Entity nearestBoss() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        Entity best = null;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof com.dragonminez.common.init.entities.sagas.DBSagasEntity)) continue;
            if (best == null || e.distanceToSqr(mc.player) < best.distanceToSqr(mc.player)) best = e;
        }
        return best;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || printEvery <= 0 || !dev()) return;
        Minecraft mc = Minecraft.getInstance();
        EncClient.State s = EncClient.state();
        if (mc.level == null || s == null || s.script == null) return;
        long now = mc.level.getGameTime();
        if (now - lastPrint < printEvery) return;
        lastPrint = now;
        String name = String.format("%s_f%d_b%d%s_t%03d.png", s.script.id, s.phaseIdx + 1, s.beatIdx + 1,
                s.variant == 1 ? "v" : s.variant == 2 ? "d" : "", (int) (now - s.start));
        try {
            new File(mc.gameDirectory, "screenshots/cena").mkdirs();
            Screenshot.grab(mc.gameDirectory, "cena/" + name, mc.getMainRenderTarget(), m -> {});
        } catch (Throwable t) {
            KiControlMod.LOGGER.warn("[Prints] falhou: {}", t.toString());
        }
    }

    /** Golpe do chefe saiu: loga o tick do contato contra a tecla mais perto da batida. */
    public static void contact(Entity boss) {
        if (!dev() || boss == null || boss.level() == null) return;
        EncClient.State s = EncClient.state();
        Object[] c = com.dmzkicontrol.client.body.BossMoves.contactNow(boss);
        if (s == null || s.script == null || c == null) return;
        double at = (double) c[1] - s.start;
        int key = Integer.MIN_VALUE;
        EncScript.Beat b = s.beat();
        if (b != null) for (EncScript.Cue q : b.cues) if (key == Integer.MIN_VALUE || Math.abs(q.t - at) < Math.abs(key - at)) key = q.t;
        KiControlMod.LOGGER.info("[Contato] {} f{} b{} {}: contato t={} tecla t={} diferenca={}", s.script.id, s.phaseIdx + 1, s.beatIdx + 1, c[0],
                Double.isNaN(at) ? "?" : String.format("%.1f", at), key == Integer.MIN_VALUE ? "-" : key,
                Double.isNaN(at) || key == Integer.MIN_VALUE ? "?" : String.format("%+.1f", at - key));
    }
}
