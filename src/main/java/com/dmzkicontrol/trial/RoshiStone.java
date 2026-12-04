package com.dmzkicontrol.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A pedra do Mestre Kame (Dragon Ball, o teste do Goku e do Kuririn para virarem alunos): ele joga uma pedra longe;
 * ache e traga de volta antes do tempo. Nada de seta: so a pedra brilhando de leve quando voce chega perto e o
 * medidor de "quente" no HUD. Sem voar.
 */
final class RoshiStone extends Trial {
    private static final BlockState STONE = Blocks.COBBLESTONE.defaultBlockState();

    RoshiStone() {
        super("roshi_stone", "master_roshi", 5, true);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    private static final class R extends Run {
        Vec3 home, from, land;
        long thrown;
        Entity stone, box;
        boolean carrying;
        double startDist;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
            noDash = false;
            max = 2;
        }

        private Vec3 home() {
            return master != null && master.isAlive() ? master.position() : home;
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            home = master != null ? master.position() : sp.position();
            from = home.add(0, 1.6, 0);
            RandomSource r = sp.getRandom();
            double baseA = Math.toRadians(sp.getYRot() + 90);
            for (int i = 0; i < 40 && land == null; i++) {
                double a = baseA + (r.nextDouble() - 0.5) * 2.4, d = 30 + lvl * 8 + r.nextDouble() * 14;
                double x = home.x + Math.cos(a) * d, z = home.z + Math.sin(a) * d;
                int y = TrialFx.ground(level, x, z);
                BlockPos below = BlockPos.containing(x, y - 1, z);
                if (!level.getFluidState(below).isEmpty() || !level.getFluidState(below.above()).isEmpty()) continue;
                land = new Vec3(Math.floor(x) + 0.5, y, Math.floor(z) + 0.5);
            }
            if (land == null) land = home.add(25, 0, 0);
            startDist = land.distanceTo(home);
            thrown = now;
            stone = prop(TrialFx.block(level, from, STONE, 0.45f));
            limit(now, (int) ((startDist * 2 / (3.2 + 0.3 * lvl) + 40 - lvl * 3) * 20));
            TrialFx.sound(level, from, "dragonminez:evasion1", 1f, 0.7f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            long fly = now - thrown;
            if (fly <= 30) {
                // a pedra voa em arco ate onde cai
                double t = fly / 30.0;
                Vec3 p = from.lerp(land, t).add(0, Math.sin(Math.PI * t) * (8 + startDist * 0.25), 0);
                if (stone != null) stone.teleportTo(p.x, p.y, p.z);
                level.sendParticles(ParticleTypes.CLOUD, p.x, p.y + 0.2, p.z, 1, 0, 0, 0, 0);
                if (fly == 30) {
                    if (stone != null) stone.teleportTo(land.x, land.y, land.z);
                    box = prop(TrialFx.hitbox(level, land, 0.9f, 0.7f));
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, STONE), land.x, land.y + 0.2, land.z, 20, 0.4, 0.1, 0.4, 0.1);
                    TrialFx.sound(level, land, "minecraft:block.stone.place", 1.5f, 0.7f);
                }
                return null;
            }
            if (!carrying) {
                double d = sp.position().distanceTo(land);
                // "quente": 0 longe, 1000 em cima
                meter = (int) Mth.clamp(1000 * (1 - d / Math.max(10, startDist)), 0, 1000);
                cur = 0;
                if (d < 14 && now % 30 == 0) level.sendParticles(sp, ParticleTypes.WAX_ON, true, land.x, land.y + 0.5, land.z, 3, 0.2, 0.2, 0.2, 0.5);
                if (d < 2.2) pick(sp);
                return null;
            }
            // levando de volta
            cur = 1;
            Vec3 h = home();
            meter = -1;
            if (stone != null) stone.teleportTo(sp.getX(), sp.getY() + sp.getBbHeight() + 0.15, sp.getZ());
            if (now % 4 == 0) {
                TrialFx.ring(level, sp, h.add(0, 0.1, 0), 2.2, TrialFx.GOLD, 14, now * 0.06);
                TrialFx.pillar(level, sp, h, 10, true);
            }
            if (sp.position().distanceTo(h) < 3.2) {
                cur = 2;
                TrialFx.sound(level, h, "minecraft:block.stone.place", 1f, 1f);
                return "win";
            }
            return null;
        }

        private void pick(ServerPlayer sp) {
            if (carrying) return;
            carrying = true;
            phase = 1;
            if (box != null) box.discard();
            TrialFx.sound(level, land, "minecraft:entity.item.pickup", 1f, 0.8f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, land.x, land.y + 0.5, land.z, 10, 0.4, 0.3, 0.4, 0);
        }

        @Override
        public boolean onAttack(ServerPlayer sp, Entity target) {
            if (box != null && target == box) {
                pick(sp);
                return true;
            }
            return false;
        }

        @Override
        public boolean onInteract(ServerPlayer sp, Entity target) {
            return onAttack(sp, target);
        }

        @Override
        public double points(boolean win) {
            return win ? 0.9 + 0.3 * lvl : carrying ? 0.4 : 0;
        }
    }
}
