package com.dmzkicontrol.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Servidor -> Cliente: uma rajada de treino (o servidor decide onde ela vai e se acertou; o cliente so desenha,
 * com o visual de ki do proprio DMZ). {@code tick} e o tempo do mundo em que ela sai.
 */
public record TrainBlastS2C(int kind, int id, double x, double y, double z, float dx, float dy, float dz,
                            float speed, float size, long tick, int extra) {
    public static final int CHARGE = 0, FIRE = 1, POP = 2, BEAM_CHARGE = 3, BEAM_FIRE = 4, CLEAR = 5;

    public static void encode(TrainBlastS2C m, FriendlyByteBuf buf) {
        buf.writeByte(m.kind);
        buf.writeVarInt(m.id);
        buf.writeDouble(m.x);
        buf.writeDouble(m.y);
        buf.writeDouble(m.z);
        buf.writeFloat(m.dx);
        buf.writeFloat(m.dy);
        buf.writeFloat(m.dz);
        buf.writeFloat(m.speed);
        buf.writeFloat(m.size);
        buf.writeLong(m.tick);
        buf.writeVarInt(m.extra);
    }

    public static TrainBlastS2C decode(FriendlyByteBuf buf) {
        return new TrainBlastS2C(buf.readByte(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readLong(), buf.readVarInt());
    }

    public static void handle(TrainBlastS2C m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.dmzkicontrol.client.training.TrainingFx.onPacket(m)));
        ctx.get().setPacketHandled(true);
    }
}
