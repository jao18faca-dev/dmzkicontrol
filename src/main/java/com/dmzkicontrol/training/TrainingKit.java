package com.dmzkicontrol.training;

import com.dragonminez.common.config.TpSource;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.registries.ForgeRegistries;

/** O que os treinos dividem: recompensa em TP do DMZ, titulos, sons e o que fica salvo no jogador. */
public final class TrainingKit {
    private static final String TAG = "dmzkicontrol";

    private TrainingKit() {}

    /** TP pelo custo de 1 ponto de atributo no nivel do jogador (cresce junto com ele), vezes {@code points}. */
    public static long reward(ServerPlayer sp, double points) {
        if (points <= 0) return 0;
        StatsData d = StatsProvider.get(StatsCapability.INSTANCE, sp).resolve().orElse(null);
        if (d == null) return 0;
        double cost;
        try {
            cost = d.getSingleStatCost(d.getTpCostTotalStats());
        } catch (Throwable t) {
            cost = 50;
        }
        if (cost <= 0 || cost == Integer.MAX_VALUE) cost = 50;
        double tp = cost * points;
        try {
            tp *= d.getTpSourceMultiplier(TpSource.TRAINING);
        } catch (Throwable ignored) {
        }
        long amount = Math.max(1, Math.round(tp));
        // curva de treino da historia: o treino do prazo (drones na nave, Bubbles no planeta do Kaio...) conta e rende junto
        amount = com.dmzkicontrol.story.StoryGains.scale(amount);
        amount = com.dmzkicontrol.story.StoryTraining.boost(sp, amount);
        d.getResources().addTrainingPoints((float) amount);
        // o TP novo aparece na hora no menu do DMZ (sem esperar a proxima sincronia)
        try {
            com.dragonminez.common.network.NetworkHandler.sendToTrackingEntityAndSelf(new com.dragonminez.common.network.S2C.ProgressionSyncS2C(sp), sp);
        } catch (Throwable ignored) {
        }
        return amount;
    }

    public static int getInt(ServerPlayer sp, String key) {
        return sp.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(TAG).getInt(key);
    }

    public static void putInt(ServerPlayer sp, String key, int value) {
        CompoundTag t = sp.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag mine = t.getCompound(TAG);
        mine.putInt(key, value);
        t.put(TAG, mine);
        sp.getPersistentData().put(Player.PERSISTED_NBT_TAG, t);
    }

    public static void title(ServerPlayer sp, Component main, Component sub) {
        sp.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
        sp.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        sp.connection.send(new ClientboundSetTitleTextPacket(main));
    }

    public static void sound(ServerLevel level, BlockPos at, String id, float vol, float pitch) {
        SoundEvent ev = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(id));
        if (ev != null) level.playSound(null, at, ev, SoundSource.PLAYERS, vol, pitch);
    }

    /** E este mestre do DMZ? (id da entidade, ex.: "master_piccolo"). */
    public static boolean isMaster(Entity e, String name) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return id != null && "dragonminez".equals(id.getNamespace()) && name.equals(id.getPath());
    }
}
