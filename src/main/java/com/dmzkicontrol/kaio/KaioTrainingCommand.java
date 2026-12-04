package com.dmzkicontrol.kaio;

import com.dmzkicontrol.KiControlMod;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Comparator;
import java.util.List;

/**
 * /dmzkaio bubbles | gregory: os treinos do Senhor Kaio. E o que os botoes da aba "Treinar" dele chamam; serve tambem
 * para testar. Jogador comum precisa estar perto do Senhor Kaio; op pode chamar o Gregory em qualquer lugar (teste,
 * sem pedir o Bubbles antes nem esperar o descanso).
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class KaioTrainingCommand {
    private static final ResourceLocation KING_KAI = new ResourceLocation("dragonminez", "master_kaiosama");

    private KaioTrainingCommand() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dmzkaio")
                .then(Commands.literal("bubbles").executes(c -> {
                    if (!(c.getSource().getEntity() instanceof ServerPlayer sp)) return 0;
                    Entity kai = kingKai(sp, 24);
                    if (kai == null) return far(sp);
                    List<BubblesEntity> list = sp.serverLevel().getEntitiesOfClass(BubblesEntity.class, kai.getBoundingBox().inflate(48));
                    BubblesEntity b = list.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(sp))).orElse(null);
                    if (b == null) {
                        sp.displayClientMessage(Component.translatable("training.dmzkicontrol.kaio.no_bubbles").withStyle(ChatFormatting.GOLD), false);
                        return 0;
                    }
                    BubblesTraining.tryStart(sp, b);
                    return 1;
                }))
                .then(Commands.literal("gregory").executes(c -> {
                    if (!(c.getSource().getEntity() instanceof ServerPlayer sp)) return 0;
                    boolean op = c.getSource().hasPermission(2);
                    Entity kai = kingKai(sp, op ? 64 : 24);
                    if (kai == null && !op) return far(sp);
                    Vec3 home = kai != null ? kai.position() : sp.position();
                    GregoryTraining.tryStart(sp, home, op);
                    return 1;
                })));
    }

    private static int far(ServerPlayer sp) {
        sp.displayClientMessage(Component.translatable("training.dmzkicontrol.kaio.far").withStyle(ChatFormatting.GOLD), false);
        return 0;
    }

    private static Entity kingKai(ServerPlayer sp, double range) {
        return sp.serverLevel().getEntities((Entity) null, sp.getBoundingBox().inflate(range),
                        e -> KING_KAI.equals(ForgeRegistries.ENTITY_TYPES.getKey(e.getType())))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(sp))).orElse(null);
    }
}
