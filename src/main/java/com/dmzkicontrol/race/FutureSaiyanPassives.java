package com.dmzkicontrol.race;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dragonminez.common.init.MainDamageTypes;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Passivas do Saiyajin do Futuro (5.9.0), so nas tecnicas de golpe do DMZ (Ataque Kaioken, Punho do Dragao...,
 * dano {@code MainDamageTypes.STRIKE_ATTACK}). Ficam por cima da passiva da classe e do Zenkai, que continuam:
 * <ul>
 *     <li>Treinado na Guerra: +{@code strikeBonus} sempre;</li>
 *     <li>Forca do Desespero: ate +{@code lowHpStrikeBonus}, crescendo de 75% a 25% da vida;</li>
 *     <li>Golpes em Sequencia: cada tecnica de golpe que acerta da uma carga (no maximo uma por segundo, ate
 *     {@code chainMaxStacks}, somem {@code chainSeconds} depois da ultima) e cada carga da +{@code chainBonusPerStack}.</li>
 * </ul>
 * No padrao: +8% sempre, +21% em sequencia com vida cheia, +39% no maximo (sequencia cheia e vida baixa). A raca nao
 * tem cauda (sem Oozaru, SSJ4, Lendario e Besta), entao o bonus fica nos golpes, o estilo do Trunks do Futuro.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FutureSaiyanPassives {
    private static final class Chain {
        int stacks, burst;
        long until, lastGain = Long.MIN_VALUE;
    }

    private static final Map<UUID, Chain> CHAINS = new HashMap<>();
    /** Tecnica com varios acertos seguidos (rajada de socos) conta uma carga so. */
    private static final int GAIN_GAP = 20;

    private FutureSaiyanPassives() {}

    static boolean isFuture(ServerPlayer sp, KiControlConfig.FutureSaiyan cfg) {
        StatsData d = StatsProvider.get(StatsCapability.INSTANCE, sp).resolve().orElse(null);
        if (d == null) return false;
        try {
            String key = cfg.raceKey == null || cfg.raceKey.isBlank() ? "futuresaiyan" : cfg.raceKey;
            return key.equalsIgnoreCase(d.getCharacter().getRaceName());
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Danca da Fusao (5.9.0, pedido do dono): Saiyajin e Saiyajin do Futuro se fundem como se fossem a mesma raca
     * (como Goten e Trunks). Chamado pelo {@code FusionRaceMixin}.
     */
    public static boolean sameFusionRace(String a, String b) {
        KiControlConfig.FutureSaiyan cfg = KiControlConfig.get().futureSaiyan;
        if (cfg == null || !cfg.fuseWithSaiyan) return false;
        String key = cfg.raceKey == null || cfg.raceKey.isBlank() ? "futuresaiyan" : cfg.raceKey;
        boolean aS = "saiyan".equalsIgnoreCase(a) || key.equalsIgnoreCase(a);
        boolean bS = "saiyan".equalsIgnoreCase(b) || key.equalsIgnoreCase(b);
        return aS && bS;
    }

    /** Multiplicador do dano de tecnica de golpe agora (vida e cargas atuais). */
    static double multiplier(ServerPlayer sp, KiControlConfig.FutureSaiyan cfg, int stacks) {
        double m = 1 + Math.max(0, cfg.strikeBonus);
        float max = sp.getMaxHealth();
        double hp = max > 0 ? sp.getHealth() / max : 1;
        double low = Mth.clamp((0.75 - hp) / 0.5, 0, 1);
        m *= 1 + Math.max(0, cfg.lowHpStrikeBonus) * low;
        m *= 1 + Math.max(0, cfg.chainBonusPerStack) * stacks;
        return m;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        DamageSource src = event.getSource();
        if (!(src.getEntity() instanceof ServerPlayer sp) || event.getEntity() == sp) return;
        KiControlConfig.FutureSaiyan cfg = KiControlConfig.get().futureSaiyan;
        if (cfg == null || !cfg.passives) return;
        boolean strike;
        try {
            strike = MainDamageTypes.isStrikeAttackDamage(src);
        } catch (Throwable t) {
            return; // DMZ diferente
        }
        if (!strike || !isFuture(sp, cfg)) return;
        long now = sp.serverLevel().getGameTime();
        Chain c = CHAINS.computeIfAbsent(sp.getUUID(), k -> new Chain());
        if (now > c.until) c.stacks = 0;
        // os acertos da mesma tecnica usam as cargas de antes dela; a carga nova vale para as proximas
        if (now - c.lastGain >= GAIN_GAP) {
            c.lastGain = now;
            c.burst = c.stacks;
            c.stacks = Math.min(Math.max(0, cfg.chainMaxStacks), c.stacks + 1);
        }
        event.setAmount((float) (event.getAmount() * multiplier(sp, cfg, c.burst)));
        c.until = now + Math.max(1, cfg.chainSeconds) * 20L;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CHAINS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        CHAINS.clear();
    }
}
