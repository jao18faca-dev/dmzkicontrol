package com.dmzkicontrol.encounter;

import com.dmzkicontrol.KiControlMod;
import com.dragonminez.common.events.DMZEvent;
import com.dragonminez.common.network.NetworkHandler;
import com.dragonminez.common.network.S2C.ProgressionSyncS2C;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import com.dragonminez.common.stats.skills.Skill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Na luta cinematografica o corpo do jogador e so do roteiro: o voo do DMZ desliga (e volta no fim, se estava
 * ligado), o dash nao sai e o servidor nao confere colisao (o cliente leva o corpo pela marca da cena, e um
 * pilar ou parede no caminho fazia o servidor puxar de volta).
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID)
public final class EncLock {
    static final String FLY = "dmzk_enc_fly";

    private EncLock() {}

    /** Comeco da cena: guarda se voava e desliga o voo. */
    static void begin(ServerPlayer p) {
        Skill fly = fly(p);
        if (fly != null && fly.isActive()) p.getPersistentData().putBoolean(FLY, true);
        ground(p);
    }

    /** Fim da cena: o voo volta como estava (quem voava continua no ar). */
    static void end(ServerPlayer p) {
        if (!p.getPersistentData().getBoolean(FLY)) return;
        p.getPersistentData().remove(FLY);
        Skill fly = fly(p);
        if (fly == null || fly.getLevel() <= 0 || fly.isActive()) return;
        try {
            fly.setActive(true);
            if (!p.isCreative() && !p.isSpectator()) {
                p.getAbilities().mayfly = true;
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
            }
            NetworkHandler.sendToTrackingEntityAndSelf(new ProgressionSyncS2C(p), p);
        } catch (Throwable t) {
            KiControlMod.LOGGER.debug("[Lutas] voo nao voltou: {}", t.toString());
        }
    }

    private static Skill fly(ServerPlayer p) {
        try {
            StatsData d = StatsProvider.get(StatsCapability.INSTANCE, p).resolve().orElse(null);
            return d == null ? null : d.getSkills().getSkill("fly");
        } catch (Throwable t) {
            return null;
        }
    }

    /** Voo do DMZ desligado (o mesmo que o botao de voar faz). */
    private static void ground(ServerPlayer p) {
        boolean changed = false;
        Skill fly = fly(p);
        try {
            if (fly != null && fly.isActive()) {
                fly.setActive(false);
                changed = true;
            }
        } catch (Throwable ignored) {
        }
        if (!p.isCreative() && !p.isSpectator() && (p.getAbilities().flying || p.getAbilities().mayfly)) {
            p.getAbilities().flying = false;
            p.getAbilities().mayfly = false;
            p.onUpdateAbilities();
            changed = true;
        }
        if (changed) {
            try {
                NetworkHandler.sendToTrackingEntityAndSelf(new ProgressionSyncS2C(p), p);
            } catch (Throwable ignored) {
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.isSpectator()) return;
        if (!EncounterDirector.isLocked(sp)) return;
        sp.noPhysics = true;
        sp.fallDistance = 0;
        if (sp.tickCount % 5 == 0 || sp.getAbilities().flying) ground(sp);
    }

    @SubscribeEvent
    public static void onDash(DMZEvent.PlayerDashEvent event) {
        ServerPlayer sp = event.getPlayer();
        if (sp != null && event.isCancelable() && EncounterDirector.isLocked(sp)) event.setCanceled(true);
    }
}
