package com.dmzkicontrol.combat;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.encounter.EncounterDirector;
import com.dmzkicontrol.network.CombatFxS2C;
import com.dmzkicontrol.network.ComboHitS2C;
import com.dmzkicontrol.network.KiControlNetwork;
import com.dragonminez.common.events.DMZEvent;
import com.dragonminez.common.init.entities.sagas.DBSagasEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Combate no ritmo do Sparking Zero / Xenoverse 2, por cima do combate do DragonMineZ:
 * <ul>
 * <li><b>Zanzoken</b>: dar dash logo antes do golpe chegar faz sumir e aparecer nas costas de quem atacou; o
 * proximo golpe nele tira mais.</li>
 * <li><b>Golpe pesado</b>: uma sequencia de golpes sem parar termina num soco que arremessa o inimigo longe.</li>
 * <li><b>Perseguicao</b>: dar dash enquanto ele voa = aparecer na frente dele e continuar o combo (de novo e de
 * novo, como o "Vanishing Assault").</li>
 * <li><b>Chefes</b>: os chefes da historia tambem somem as vezes e contra-atacam pelas costas.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CombatFlow {
    private static final class State {
        long lastDash = -100, lastVanish = -1000;
        int hits;
        long lastHit = -100;
        int lastVictim = -1;
        /** Perseguicao liberada ate este tick, contra este alvo. */
        long chaseUntil = -1;
        int chaseTarget = -1;
        int chains;
        /** Contador do combo na tela (zera depois de 2 s sem acertar ninguem). */
        int combo;
        long lastComboHit = -100;
        /** Proximo golpe com bonus contra este alvo, ate este tick. */
        long bonusUntil = -1;
        int bonusTarget = -1;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<Integer, Long> BOSS_VANISH = new HashMap<>();
    /** Ultimo golpe corpo a corpo de cada lutador: atacante -> {alvo, tick}. Serve para o choque de golpes. */
    private static final Map<Integer, long[]> LAST_MELEE = new HashMap<>();
    /** Par que acabou de se chocar -> tick (nao repetir o choque em seguida). */
    private static final Map<Long, Long> CLASHED = new HashMap<>();

    private CombatFlow() {}

    private static KiControlConfig.Combat cfg() {
        return KiControlConfig.get().combat;
    }

    private static State st(ServerPlayer sp) {
        return STATES.computeIfAbsent(sp.getUUID(), k -> new State());
    }

    // ------------------------------------------------------------ dash: esquiva e perseguicao

    @SubscribeEvent
    public static void onDash(DMZEvent.PlayerDashEvent event) {
        ServerPlayer sp = event.getPlayer();
        if (sp == null || EncounterDirector.isLocked(sp)) return;
        State s = st(sp);
        long now = sp.level().getGameTime();
        s.lastDash = now;
        if (!cfg().vanishingChase || now > s.chaseUntil) return;
        Entity e = sp.level().getEntity(s.chaseTarget);
        if (!(e instanceof LivingEntity target) || !target.isAlive() || target.distanceTo(sp) > 40) return;
        // aparece na frente do inimigo que esta voando, de frente para ele
        Vec3 v = target.getDeltaMovement();
        Vec3 dir = v.lengthSqr() > 1e-4 ? v.normalize() : sp.getLookAngle();
        Vec3 ahead = target.position().add(v.scale(3)).add(dir.scale(1.6));
        Vec3 from = sp.position();
        Vec3 spot = safeSpot(sp, new Vec3(ahead.x, Math.max(ahead.y, target.getY() - 0.2), ahead.z));
        if (spot == null) return; // so parede ou chao na frente dele: segue o dash normal
        sp.teleportTo(spot.x, spot.y, spot.z);
        face(sp, target);
        target.setDeltaMovement(target.getDeltaMovement().scale(0.15));
        target.hurtMarked = true;
        s.chaseUntil = -1;
        s.chains++;
        s.hits = Math.max(0, cfg().hitsForSmash - 3);
        s.lastHit = now;
        s.lastVictim = target.getId();
        s.bonusTarget = target.getId();
        s.bonusUntil = now + 30;
        afterimage((ServerLevel) sp.level(), from);
        play(sp, "dragonminez:zanzoken", 1f, 1.1f + 0.1f * Math.min(3, s.chains));
        fx(sp, CombatFxS2C.CHASE);
    }

    /** Contra-ataque do chefe depois de sumir: nao pode virar choque de golpes. */
    private static boolean countering;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttacked(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.isCanceled()) return;
        DamageSource src = event.getSource();
        Entity attacker = src.getEntity();
        if (!(attacker instanceof LivingEntity la) || attacker == victim) return;
        long now = victim.level().getGameTime();
        boolean melee = src.getDirectEntity() == attacker;

        // choque de golpes: os dois bateram ao mesmo tempo (o outro acertou este ha menos de 5 ticks)
        boolean feel = melee && !countering && cfg().impactFeel && (victim instanceof ServerPlayer || attacker instanceof ServerPlayer)
                && !locked(victim) && !locked(attacker);
        if (feel) {
            long[] other = LAST_MELEE.get(victim.getId());
            long pair = Math.min(victim.getId(), attacker.getId()) * 1_000_003L + Math.max(victim.getId(), attacker.getId());
            Long lastClash = CLASHED.get(pair);
            if (other != null && other[0] == attacker.getId() && now - other[1] <= 5 && (lastClash == null || now - lastClash > 30)) {
                event.setCanceled(true);
                LAST_MELEE.remove(victim.getId());
                CLASHED.put(pair, now);
                clash((ServerLevel) victim.level(), la, victim);
                return;
            }
        }

        // jogador com dash na hora certa: zanzoken
        if (victim instanceof ServerPlayer sp && cfg().vanishDodge && !EncounterDirector.isLocked(sp)) {
            State s = st(sp);
            if (now - s.lastDash <= cfg().vanishWindowTicks && now - s.lastVanish >= cfg().vanishCooldownSeconds * 20) {
                Vec3 back = safeSpot(sp, behind(la, 1.7, la.getY()));
                if (back != null) {
                    event.setCanceled(true);
                    s.lastVanish = now;
                    Vec3 from = sp.position();
                    sp.teleportTo(back.x, back.y, back.z);
                    face(sp, la);
                    s.bonusTarget = la.getId();
                    s.bonusUntil = now + 30;
                    afterimage((ServerLevel) sp.level(), from);
                    play(sp, "dragonminez:zanzoken", 1f, 1.0f);
                    fx(sp, CombatFxS2C.VANISH);
                    return;
                }
            }
        }

        // chefe da historia somindo de um golpe corpo a corpo e contra-atacando
        if (cfg().bossVanish && victim instanceof DBSagasEntity && attacker instanceof ServerPlayer sp && melee
                && !EncounterDirector.isLocked(sp)) {
            Long last = BOSS_VANISH.get(victim.getId());
            if ((last == null || now - last > 60) && victim.getRandom().nextDouble() < cfg().bossVanishChance) {
                Vec3 back = safeSpot(victim, behind(sp, 1.6, sp.getY()));
                if (back != null) {
                    event.setCanceled(true);
                    BOSS_VANISH.put(victim.getId(), now);
                    Vec3 from = victim.position();
                    victim.teleportTo(back.x, back.y, back.z);
                    face(victim, sp);
                    afterimage((ServerLevel) victim.level(), from);
                    play(victim, "dragonminez:zanzoken", 1f, 0.85f);
                    if (victim instanceof net.minecraft.world.entity.Mob mob) {
                        mob.setTarget(sp);
                        mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                        countering = true;
                        try {
                            mob.doHurtTarget(sp);
                        } finally {
                            countering = false;
                        }
                    }
                    fx(sp, CombatFxS2C.ENEMY_VANISH);
                    return;
                }
            }
        }

        // golpe que entrou: guarda para o choque (so agora, depois de saber que nao sumiu ninguem)
        if (feel) LAST_MELEE.put(attacker.getId(), new long[]{victim.getId(), now});
    }

    /** Ponto atras de quem olha (no chao dele), ou null se ali so tem bloco. */
    private static Vec3 behind(LivingEntity who, double dist, double y) {
        Vec3 look = who.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-4) look = Vec3.directionFromRotation(0, who.getYRot());
        Vec3 p = who.position().subtract(look.normalize().scale(dist));
        return new Vec3(p.x, y, p.z);
    }

    /** O mesmo lugar ou ate 2 blocos acima, onde o corpo cabe; null se nao couber (nao entra em parede). */
    private static Vec3 safeSpot(Entity e, Vec3 want) {
        for (int up = 0; up <= 2; up++) {
            Vec3 at = want.add(0, up, 0);
            if (e.level().noCollision(e, e.getBoundingBox().move(at.subtract(e.position())))) return at;
        }
        return null;
    }

    /** Limpa os registros de golpes velhos (ids de entidades que ja sumiram). */
    @SubscribeEvent
    public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || ++pruneClock % 200 != 0) return;
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        long now = server.overworld().getGameTime();
        LAST_MELEE.values().removeIf(v -> Math.abs(now - v[1]) > 100);
        CLASHED.values().removeIf(v -> Math.abs(now - v) > 200);
        BOSS_VANISH.values().removeIf(v -> Math.abs(now - v) > 200);
    }

    private static int pruneClock;

    // ------------------------------------------------------------ combo e golpe pesado

    @SubscribeEvent
    public static void onDealt(DMZEvent.DamageDealtEvent event) {
        if (!(event.getAttacker() instanceof ServerPlayer sp) || event.getVictim() == null) return;
        if (event.getSourceType() != DMZEvent.DamageSourceType.MELEE || event.isBlocked() || event.isParried()) return;
        if (EncounterDirector.isLocked(sp)) return;
        LivingEntity victim = event.getVictim();
        State s = st(sp);
        long now = sp.level().getGameTime();
        if (victim.getId() != s.lastVictim || now - s.lastHit > 30) {
            s.hits = 0;
            s.chains = 0;
        }
        s.lastVictim = victim.getId();
        s.lastHit = now;
        s.hits++;
        s.combo = (now - s.lastComboHit > 40) ? 1 : s.combo + 1;
        s.lastComboHit = now;
        boolean finisher = s.hits >= Math.max(2, cfg().hitsForSmash) && victim.isAlive();
        hitFx(sp, victim, s.combo, finisher ? ComboHitS2C.FINISHER : ComboHitS2C.HIT);
        if (!finisher) return;
        // golpe pesado: arremessa na direcao do olhar
        s.hits = 0;
        Vec3 look = sp.getLookAngle();
        double power = 1.6 + 0.25 * Math.min(3, s.chains);
        victim.setDeltaMovement(look.x * power, Math.max(0.35, look.y * power + 0.3), look.z * power);
        victim.hurtMarked = true;
        ServerLevel level = (ServerLevel) sp.level();
        Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.6);
        play(sp, "dragonminez:critic_punch2", 1.1f, 0.85f);
        s.chaseTarget = victim.getId();
        s.chaseUntil = now + 20;
        fx(sp, CombatFxS2C.SMASH);
        SmashBounce.track(sp, victim, now, look);
    }

    /** Inimigo quicou na parede ou no chao ({@link SmashBounce}): a perseguicao (dash) volta a valer contra ele. */
    static void reopenChase(ServerPlayer sp, LivingEntity target, long until) {
        State s = st(sp);
        s.chaseTarget = target.getId();
        s.chaseUntil = until;
        s.lastVictim = target.getId();
        s.lastHit = sp.level().getGameTime();
    }

    /** Inimigo acertou um jogador no corpo a corpo: o jogador sente o golpe (amassa e congela um instante). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerHit(LivingHurtEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer sp) || !cfg().impactFeel) return;
        Entity atk = event.getSource().getEntity();
        if (!(atk instanceof LivingEntity) || atk == sp || event.getSource().getDirectEntity() != atk || locked(sp)) return;
        if (atk instanceof ServerPlayer) return; // jogador x jogador ja manda pelo DamageDealt
        KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp), new ComboHitS2C(atk.getId(), sp.getId(), 0, ComboHitS2C.HIT));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer sp)) return;
        State s = STATES.get(sp.getUUID());
        if (s == null || s.bonusTarget != event.getEntity().getId() || sp.level().getGameTime() > s.bonusUntil) return;
        s.bonusUntil = -1;
        event.setAmount((float) (event.getAmount() * (1 + cfg().counterDamageBonus)));
        Vec3 c = event.getEntity().position().add(0, event.getEntity().getBbHeight() * 0.6, 0);
        ((ServerLevel) sp.level()).sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
    }

    // ------------------------------------------------------------ utilidades

    private static boolean locked(Entity e) {
        return e instanceof ServerPlayer p && EncounterDirector.isLocked(p);
    }

    private static void hitFx(ServerPlayer sp, LivingEntity victim, int combo, int kind) {
        if (!cfg().impactFeel) return;
        KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp), new ComboHitS2C(sp.getId(), victim.getId(), combo, kind));
    }

    /** Os dois punhos se encontram: ninguem toma o golpe, os dois sao empurrados e a onda de choque estoura. */
    private static void clash(ServerLevel level, LivingEntity a, LivingEntity b) {
        Vec3 d = b.position().subtract(a.position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) d = a.getLookAngle().multiply(1, 0, 1);
        d = d.normalize();
        a.setDeltaMovement(d.scale(-0.9).add(0, 0.15, 0));
        b.setDeltaMovement(d.scale(0.9).add(0, 0.15, 0));
        a.hurtMarked = true;
        b.hurtMarked = true;
        Vec3 c = a.position().add(b.position()).scale(0.5).add(0, Math.min(a.getBbHeight(), b.getBbHeight()) * 0.6, 0);
        level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 20, 0.2, 0.2, 0.2, 0.8);
        play(a, "dragonminez:critic_punch1", 1f, 1.25f);
        play(a, "dragonminez:block3", 0.8f, 0.8f);
        ServerPlayer sp = a instanceof ServerPlayer p ? p : b instanceof ServerPlayer p2 ? p2 : null;
        if (sp != null) KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp), new ComboHitS2C(a.getId(), b.getId(), 0, ComboHitS2C.CLASH));
    }

    private static void face(Entity e, Entity target) {
        Vec3 d = target.position().subtract(e.position());
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        e.setYRot(yaw);
        e.setYHeadRot(yaw);
        if (e instanceof LivingEntity le) le.setYBodyRot(yaw);
        if (e instanceof ServerPlayer sp) {
            float pitch = (float) (-Mth.atan2(d.y + target.getBbHeight() * 0.5 - sp.getEyeHeight(), Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
            sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), yaw, pitch);
        }
    }

    private static void afterimage(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 1, at.z, 10, 0.25, 0.5, 0.25, 0.01);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 6, 0.2, 0.5, 0.2, 0.02);
    }

    private static void play(Entity at, String id, float vol, float pitch) {
        SoundEvent ev = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(id));
        if (ev != null) at.level().playSound(null, at.blockPosition(), ev, SoundSource.PLAYERS, vol, pitch);
        String layer = id.endsWith("zanzoken") ? "enc.vanish" : id.contains("critic_punch") ? "enc.heavy" : null;
        if (layer != null) at.level().playSound(null, at.blockPosition(),
                SoundEvent.createVariableRangeEvent(new ResourceLocation(KiControlMod.MODID, layer)), SoundSource.PLAYERS, vol, pitch);
    }

    private static void fx(ServerPlayer sp, int kind) {
        if (!cfg().impactFeel) return;
        KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new CombatFxS2C(kind));
    }
}
