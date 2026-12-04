package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Acertar o Whis (Dragon Ball Super, no planeta do Bills): o Goku e o Vegeta tentam encostar nele e ele desvia com
 * passos curtos, sem esforco, e de vez em quando devolve um toque de cajado. Um golpe que encoste vence. O Whis fica
 * parado (NoAI) durante o treino e volta ao lugar no fim. Sem voar.
 * <p>O mesmo treino serve ao Mr. Popo no Templo de Kami (o Goku nao consegue acertar nele antes do 23o Torneio),
 * com outro mestre e sem o toque de cajado.
 */
final class WhisHit extends Trial {
    /** Distancia em que ele reage, ticks de reacao, passo maximo, chance de toque por desvio (por nivel). */
    private static final double[] REACT = {2.8, 3.2, 3.6, 4.0, 4.4};
    private static final int[] WAIT = {14, 10, 7, 5, 3};
    private static final double[] STEP = {3.0, 3.5, 4.0, 4.5, 5.0};
    private static final double[] TAP = {0.0, 0.15, 0.25, 0.35, 0.45};

    private final String refuseKey;
    private final boolean taps;

    WhisHit() {
        this("whis_hit", "master_whis", "need_whis", true);
    }

    WhisHit(String id, String master, String refuseKey, boolean taps) {
        super(id, master, 5, false);
        this.refuseKey = refuseKey;
        this.taps = taps;
    }

    static WhisHit popo() {
        return new WhisHit("popo_hit", "master_popo", "need_popo", false);
    }

    @Override
    public String refuse(ServerPlayer sp, @Nullable Entity master, boolean command) {
        return master == null ? refuseKey : null;
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master, taps);
    }

    private static final class R extends Run {
        Vec3 home;
        boolean hadNoAi;
        long ready;
        int dodges;
        final boolean taps;

        R(Trial t, ServerPlayer sp, int lvl, Entity master, boolean taps) {
            super(t, sp, lvl, master, null);
            this.taps = taps;
            max = 1;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            home = master.position();
            hadNoAi = master instanceof Mob m && m.isNoAi();
            if (master instanceof Mob m) m.setNoAi(true);
            limit(now, (70 - 5 * lvl) * 20);
            ready = now + 20;
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            extra = dodges;
            if (cur >= 1) return "win";
            if (master == null || !master.isAlive() || master.level() != level) return "stopped";
            if (sp.position().distanceTo(home) > 24) return "left_area";
            Vec3 look = sp.position().subtract(master.position());
            master.setYRot((float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90f);
            master.setYHeadRot(master.getYRot());
            int i = Mth.clamp(lvl - 1, 0, 4);
            if (now < ready || sp.position().distanceTo(master.position()) > REACT[i]) return null;
            // desvia para o lado, para longe do jogador, sem sair de perto de casa
            Vec3 away = master.position().subtract(sp.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-4) away = new Vec3(1, 0, 0);
            away = away.normalize();
            Vec3 side = new Vec3(-away.z, 0, away.x).scale(sp.getRandom().nextBoolean() ? 1 : -1);
            Vec3 best = null;
            for (int n = 0; n < 10 && best == null; n++) {
                double s = 1.5 + sp.getRandom().nextDouble() * (STEP[i] - 1.5);
                Vec3 c = master.position().add(side.scale(s)).add(away.scale(s * 0.6 * sp.getRandom().nextDouble()));
                if (c.distanceTo(home) > 9) c = home.add(c.subtract(home).normalize().scale(8));
                Vec3 g = ground(c);
                if (g != null && g.distanceTo(sp.position()) > 2.2) best = g;
                side = side.scale(-1);
            }
            if (best == null) return null;
            Vec3 from = master.position();
            level.sendParticles(ParticleTypes.END_ROD, from.x, from.y + 1, from.z, 6, 0.2, 0.5, 0.2, 0.01);
            master.moveTo(best.x, best.y, best.z, master.getYRot(), 0f);
            master.setDeltaMovement(Vec3.ZERO);
            TrialFx.sound(level, best, "minecraft:entity.phantom.flap", 0.5f, 1.8f);
            dodges++;
            ready = now + WAIT[i];
            if (taps && sp.getRandom().nextDouble() < TAP[i]) {
                // toque de cajado: empurra sem machucar
                Vec3 push = sp.position().subtract(best).multiply(1, 0, 1).normalize().scale(0.9);
                sp.push(push.x, 0.25, push.z);
                sp.hurtMarked = true;
                TrialFx.sound(level, sp.position(), "minecraft:block.amethyst_block.hit", 0.8f, 1.6f);
            }
            return null;
        }

        /** Chao livre perto do ponto (ate 2 acima ou abaixo). */
        private Vec3 ground(Vec3 c) {
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            int x = Mth.floor(c.x), z = Mth.floor(c.z), y0 = Mth.floor(home.y);
            for (int dy = 0; dy <= 4; dy++) {
                int y = y0 + (dy % 2 == 0 ? dy / 2 : -(dy + 1) / 2);
                if (!level.getBlockState(m.set(x, y - 1, z)).isFaceSturdy(level, m, net.minecraft.core.Direction.UP)) continue;
                if (!level.getBlockState(m.set(x, y, z)).getCollisionShape(level, m).isEmpty()) continue;
                if (!level.getBlockState(m.set(x, y + 1, z)).getCollisionShape(level, m).isEmpty()) continue;
                return new Vec3(x + 0.5, y, z + 0.5);
            }
            return null;
        }

        @Override
        public boolean onAttack(ServerPlayer sp, Entity target) {
            if (target != master) return false;
            if (sp.distanceTo(target) <= 4.0) cur = 1;
            return true;
        }

        @Override
        public double points(boolean win) {
            return win ? 3.0 + 0.8 * lvl : 0.05 * dodges;
        }

        @Override
        public void cleanup(ServerPlayer sp, boolean win) {
            if (master == null) return;
            master.setDeltaMovement(Vec3.ZERO);
            master.moveTo(home.x, home.y, home.z, master.getYRot(), 0f);
            if (master instanceof Mob m) m.setNoAi(hadNoAi);
        }
    }
}
