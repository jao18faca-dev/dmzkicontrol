package com.dmzkicontrol.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** Servidor -> Cliente: idade de um jogador na historia e a escala do corpo (4.34). */
public record AgeS2C(UUID player, int age, float scale) {

    public static void encode(AgeS2C m, FriendlyByteBuf buf) {
        buf.writeUUID(m.player);
        buf.writeVarInt(m.age);
        buf.writeFloat(m.scale);
    }

    public static AgeS2C decode(FriendlyByteBuf buf) {
        return new AgeS2C(buf.readUUID(), buf.readVarInt(), buf.readFloat());
    }

    public static void handle(AgeS2C m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.dmzkicontrol.client.ClientAge.update(m)));
        ctx.get().setPacketHandled(true);
    }
}
