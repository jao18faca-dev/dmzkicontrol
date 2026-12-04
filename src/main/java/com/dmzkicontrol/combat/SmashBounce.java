package com.dmzkicontrol.combat;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.network.ComboHitS2C;
import com.dmzkicontrol.network.KiControlNetwork;
import com.dragonminez.server.events.players.combat.MomentumImpactHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Parede e chao depois do golpe pesado (combate aberto). O impacto e o do proprio DMZ
 * ({@code MomentumImpactHandler}: atordoado, animacao de caido, poeira, pedras, cratera pela regra do mundo e o
 * quadro de impacto), que o DMZ so liga quando alguem bate voando com embalo; aqui ele tambem vale para o inimigo
 * arremessado pelo golpe pesado. O que e nosso: quando ele bate, a perseguicao (dash) fica liberada de novo e o
 * quadro congela um instante nele.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SmashBounce {
    private static final class Flight {
        UUID attacker;
        long start, until;
        Vec3 vel = Vec3.ZERO;
        boolean ground;
    }

    private static final Map<Integer, Flight> FLYING = new HashMap<>();
    /** O DMZ esquece o impacto 1,2 s depois de registrado: acompanhamos o mesmo tempo. */
    private static final int TRACK_TICKS = 24;
    private static final double WALL_SPEED = 0.55;

    private SmashBounce() {}

    /** Chamado pelo golpe pesado ({@link CombatFlow}): registra o impacto no DMZ e acompanha o voo. */
    static void track(ServerPlayer sp, LivingEntity victim, long now, Vec3 look) {
        if (victim instanceof Player || !KiControlConfig.get().combat.impactFeel) return; // o voo do jogador e do cliente dele
        boolean ground = look.y < -0.35;
        try {
            MomentumImpactHandler.registerCollisionImpact(victim,
                    ground ? MomentumImpactHandler.CollisionImpactType.GROUND : MomentumImpactHandler.CollisionImpactType.WALL,
                    0.9f, look.normalize());
        } catch (Throwable t) {
            return; // DMZ diferente: fica so o arremesso de antes
        }
        Flight f = new Flight();
        f.attacker = sp.getUUID();
        f.start = now;
        f.until = now + TRACK_TICKS;
        f.vel = victim.getDeltaMovement();
        f.ground = ground;
        // quem sumiu no meio do voo (morto, descarregado, removido) nao passa mais pelo tick: limpa aqui
        FLYING.values().removeIf(x -> now > x.until + 20);
        FLYING.put(victim.getId(), f);
    }

    /** Antes do movimento do tick: o choque do tick anterior ja marcou a colisao (a mesma conta do DMZ). */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (FLYING.isEmpty()) return;
        LivingEntity v = event.getEntity();
        if (v.level().isClientSide()) return;
        Flight f = FLYING.get(v.getId());
        if (f == null) return;
        long now = v.level().getGameTime();
        if (!v.isAlive() || now > f.until) {
            FLYING.remove(v.getId());
            return;
        }
        Vec3 before = f.vel;
        f.vel = v.getDeltaMovement();
        if (now <= f.start + 1) return;
        boolean hit = f.ground
                ? v.onGround() && before.y < -0.3
                : v.horizontalCollision && before.horizontalDistance() > WALL_SPEED;
        if (!hit) return;
        FLYING.remove(v.getId());
        ServerLevel level = (ServerLevel) v.level();
        ServerPlayer sp = level.getServer().getPlayerList().getPlayer(f.attacker);
        int atkId = sp != null ? sp.getId() : v.getId();
        KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> v), new ComboHitS2C(atkId, v.getId(), 0, ComboHitS2C.BOUNCE));
        if (sp != null && sp.level() == level && sp.distanceTo(v) < 40) CombatFlow.reopenChase(sp, v, now + 20);
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        FLYING.clear();
    }
}
