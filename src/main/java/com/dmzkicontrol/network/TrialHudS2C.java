package com.dmzkicontrol.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Servidor -> Cliente: HUD dos treinos da historia (5.3). {@code state}: NONE, RUNNING, WIN, FAIL. Rodando: nivel,
 * objetivo (cur/max/extra, fase), medidor (0..1000 ou -1) e o relogio. No fim: motivo e TP ganho.
 */
public record TrialHudS2C(int state, String id, int level, int phase, int cur, int max, int extra, int meter,
                          int ticksLeft, int total, String reason, long tp) {
    public static final int NONE = 0, RUNNING = 1, WIN = 2, FAIL = 3;

    public static void encode(TrialHudS2C m, FriendlyByteBuf buf) {
        buf.writeByte(m.state);
        buf.writeUtf(m.id, 64);
        buf.writeByte(m.level);
        buf.writeByte(m.phase);
        buf.writeVarInt(m.cur);
        buf.writeVarInt(m.max);
        buf.writeVarInt(m.extra);
        buf.writeVarInt(m.meter + 1);
        buf.writeVarInt(Math.max(0, m.ticksLeft));
        buf.writeVarInt(Math.max(0, m.total));
        buf.writeUtf(m.reason, 64);
        buf.writeVarLong(Math.max(0, m.tp));
    }

    public static TrialHudS2C decode(FriendlyByteBuf buf) {
        return new TrialHudS2C(buf.readByte(), buf.readUtf(64), buf.readByte(), buf.readByte(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt() - 1, buf.readVarInt(), buf.readVarInt(), buf.readUtf(64), buf.readVarLong());
    }

    public static void handle(TrialHudS2C m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.dmzkicontrol.client.trial.TrialHud.onPacket(m)));
        ctx.get().setPacketHandled(true);
    }
}
