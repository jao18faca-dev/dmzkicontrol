package com.dmzkicontrol.story;

import com.dmzkicontrol.config.KiControlConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.List;

/**
 * Ajudantes de luta do DMZ Sparking (veja {@code SparkingAllyStepMixin}): enquanto ha inimigo na luta, o ajudante fica
 * escondido (invisivel, sem IA, sem levar dano, sem nome) e nao luta; sem inimigo, volta como estava.
 */
public final class SparkingHelpers {
    private static final String TAG = "dmzkicontrol_helper_hidden";

    private SparkingHelpers() {}

    /** true = esconder e nao deixar lutar (o Sparking manda ele ficar parado no lugar). */
    public static boolean step(Entity ally, List<LivingEntity> foes) {
        if (!KiControlConfig.get().story.hideSparkingHelpers || ally == null) return false;
        if (foes != null && !foes.isEmpty()) {
            hide(ally);
            return true;
        }
        show(ally);
        return false;
    }

    private static void hide(Entity e) {
        CompoundTag pd = e.getPersistentData();
        if (!pd.contains(TAG)) {
            CompoundTag t = new CompoundTag();
            t.putBoolean("inv", e.isInvisible());
            t.putBoolean("god", e.isInvulnerable());
            t.putBoolean("silent", e.isSilent());
            t.putBoolean("name", e.isCustomNameVisible());
            t.putBoolean("ai", e instanceof Mob m && m.isNoAi());
            pd.put(TAG, t);
        }
        e.setInvisible(true);
        e.setInvulnerable(true);
        e.setSilent(true);
        e.setCustomNameVisible(false);
        if (e instanceof Mob m) {
            m.setNoAi(true);
            m.setTarget(null);
        }
        e.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    }

    private static void show(Entity e) {
        CompoundTag pd = e.getPersistentData();
        if (!pd.contains(TAG)) return;
        CompoundTag t = pd.getCompound(TAG);
        pd.remove(TAG);
        e.setInvisible(t.getBoolean("inv"));
        e.setInvulnerable(t.getBoolean("god"));
        e.setSilent(t.getBoolean("silent"));
        e.setCustomNameVisible(t.getBoolean("name"));
        if (e instanceof Mob m) m.setNoAi(t.getBoolean("ai"));
    }
}
