package com.dmzkicontrol.planet;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * O planeta do Senhor Kaio e uma bola de verdade (raio 71) no Outro Mundo do DragonMineZ. Aqui fica a conta de
 * "onde e para cima" em cada ponto do planeta, usada pelos dois lados.
 * <p>O jogador anda pela curva no cliente (ver PlanetClient). O servidor so precisa nao atrapalhar: enquanto
 * alguem esta de lado ou de cabeca para baixo no planeta, a caixa de colisao em pe do Minecraft atravessa o chao,
 * entao o servidor nao confere colisao nem sufocamento dessa pessoa ali, e ninguem toma dano de queda no planeta.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class KaiPlanet {
    private KaiPlanet() {}

    private static KiControlConfig.Planet cfg() {
        return KiControlConfig.get().planet;
    }

    public static Vec3 center() {
        KiControlConfig.Planet c = cfg();
        return new Vec3(c.centerX, c.centerY, c.centerZ);
    }

    /** Esta no alcance da gravidade do planeta (entre um pouco abaixo do chao e {@code reach} acima). */
    public static boolean inZone(Level level, Vec3 pos, double extraReach) {
        KiControlConfig.Planet c = cfg();
        if (!c.kaiPlanetGravity || level == null) return false;
        if (!level.dimension().location().toString().equals(c.dimension)) return false;
        double r = pos.distanceTo(center());
        return r > c.radius - 6 && r < c.radius + c.reach + extraReach;
    }

    /** "Para cima" neste ponto: do centro do planeta para fora. */
    public static Vec3 up(Vec3 pos) {
        Vec3 d = pos.subtract(center());
        double l = d.length();
        return l < 1e-6 ? new Vec3(0, 1, 0) : d.scale(1 / l);
    }

    /** Graus entre o "para cima" do planeta e o para cima do mundo (0 no topo, 180 embaixo). */
    public static double tilt(Vec3 pos) {
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, up(pos).y))));
    }

    /** Lado do servidor: a pessoa pode estar deitada na curva (folga de 10 graus para o cliente decidir). */
    public static boolean serverRelaxed(Entity e) {
        return inZone(e.level(), e.position(), 10) && tilt(e.position()) > cfg().tiltDegrees - 10;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.isSpectator()) return;
        if (!serverRelaxed(sp)) return;
        // de lado no planeta a caixa em pe entra no chao: sem conferir colisao nem sufocar
        sp.noPhysics = true;
        sp.fallDistance = 0;
    }

    private static double registered;

    /**
     * Como no anime, o planeta tem 10 vezes a gravidade da Terra: zona no GravityDeviceManager do DMZ (a mesma das
     * salas de gravidade), cobrindo o planeta e a casa. Reposta a cada 5 s (o DMZ limpa as zonas ao reiniciar).
     */
    @SubscribeEvent
    public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        net.minecraft.server.MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 100 != 13) return;
        KiControlConfig.Planet c = cfg();
        net.minecraft.server.level.ServerLevel lvl = server.getLevel(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.DIMENSION, new net.minecraft.resources.ResourceLocation(c.dimension)));
        if (lvl == null) return;
        net.minecraft.core.BlockPos key = net.minecraft.core.BlockPos.containing(center());
        try {
            if (c.dmzGravity <= 1.0001) {
                if (registered > 0) com.dragonminez.server.util.GravityDeviceManager.unregister(lvl, key);
                registered = 0;
                return;
            }
            double r = c.radius + c.reach;
            com.dragonminez.server.util.GravityDeviceManager.register(lvl, key, new net.minecraft.world.phys.AABB(key).inflate(r), c.dmzGravity);
            registered = c.dmzGravity;
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (inZone(event.getEntity().level(), event.getEntity().position(), 10)) event.setCanceled(true);
    }
}
