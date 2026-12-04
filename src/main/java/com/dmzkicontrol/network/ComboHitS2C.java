package com.dmzkicontrol.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Servidor -> Cliente: um golpe corpo a corpo que entrou no combate normal (fora das cenas). O cliente toca o
 * golpe da sequencia em quem bateu, amassa quem apanhou, congela o quadro um instante e conta o combo.
 * kind: 0 = golpe, 1 = finalizacao (arremesso), 2 = choque de golpes, 3 = arremessado quicou na parede ou no chao.
 */
public record ComboHitS2C(int attacker, int victim, int index, int kind) {
    public static final int HIT = 0, FINISHER = 1, CLASH = 2, BOUNCE = 3;

    public static void encode(ComboHitS2C m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.attacker);
        buf.writeVarInt(m.victim);
        buf.writeVarInt(m.index);
        buf.writeByte(m.kind);
    }

    public static ComboHitS2C decode(FriendlyByteBuf buf) {
        return new ComboHitS2C(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readByte());
    }

    public static void handle(ComboHitS2C m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.dmzkicontrol.client.combat.OpenCombat.onHit(m)));
        ctx.get().setPacketHandled(true);
    }
}
