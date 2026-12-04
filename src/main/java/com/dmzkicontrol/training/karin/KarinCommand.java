package com.dmzkicontrol.training.karin;

import com.dmzkicontrol.KiControlMod;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /dmzkarin subida | agua (op, teste): leva para a Torre Karin mais perto e comeca o treino. /dmzkarin pegar: botao do Karin. */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class KarinCommand {
    private KarinCommand() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dmzkarin")
                .then(Commands.literal("subida").requires(s -> s.hasPermission(2))
                        .executes(c -> c.getSource().getEntity() instanceof ServerPlayer sp ? KarinTower.testClimb(sp) : 0))
                .then(Commands.literal("agua").requires(s -> s.hasPermission(2))
                        .executes(c -> c.getSource().getEntity() instanceof ServerPlayer sp ? KarinTower.testWater(sp) : 0))
                // botao "Pegar a Agua Sagrada" no dialogo do Karin: precisa estar perto dele, com as regras normais
                .then(Commands.literal("pegar")
                        .executes(c -> c.getSource().getEntity() instanceof ServerPlayer sp ? KarinTower.playerWater(sp) : 0)));
    }
}
