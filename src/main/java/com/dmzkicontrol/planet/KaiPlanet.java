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

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (inZone(event.getEntity().level(), event.getEntity().position(), 10)) event.setCanceled(true);
    }
}
