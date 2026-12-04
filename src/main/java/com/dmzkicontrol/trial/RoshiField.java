package com.dmzkicontrol.trial;

import com.dmzkicontrol.KiControlMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Arar o campo com as maos (treino do Mestre Kame): um pedaco de terra plana perto dele e marcado; cada bloco vira
 * terra arada depois de alguns socos de mao vazia. Com ferramenta nao vale. O campo volta a ser grama/terra 40
 * segundos depois do treino (nada fica estragado no mundo).
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RoshiField extends Trial {
    /** Campos para desfazer: tempo do mundo -> blocos originais. */
    private static final List<Restore> RESTORE = new ArrayList<>();

    private record Restore(ServerLevel level, long at, Map<BlockPos, BlockState> blocks) {}

    RoshiField() {
        super("roshi_field", "master_roshi", 5, true);
    }

    private static boolean soil(BlockState s) {
        return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.PODZOL) || s.is(Blocks.ROOTED_DIRT);
    }

    /** Procura um retangulo w x h de terra plana (com ar em cima) perto de {@code c}. */
    @Nullable
    static List<BlockPos> findField(ServerLevel level, Vec3 c, int w, int h) {
        BlockPos center = BlockPos.containing(c);
        for (int r = 3; r <= 26; r += 2) {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2 / 16;
                int x0 = center.getX() + (int) Math.round(Math.cos(a) * r) - w / 2;
                int z0 = center.getZ() + (int) Math.round(Math.sin(a) * r) - h / 2;
                int y = TrialFx.ground(level, x0, z0) - 1;
                List<BlockPos> out = new ArrayList<>();
                boolean ok = true;
                for (int dx = 0; dx < w && ok; dx++) {
                    for (int dz = 0; dz < h && ok; dz++) {
                        BlockPos p = new BlockPos(x0 + dx, y, z0 + dz);
                        if (!soil(level.getBlockState(p)) || !level.getBlockState(p.above()).isAir()) ok = false;
                        else out.add(p);
                    }
                }
                if (ok) return out;
            }
        }
        return null;
    }

    private static int width(int lvl) {
        return 4 + lvl / 2 + 1;
    }

    private static int height(int lvl) {
        return 3 + (lvl + 1) / 2;
    }

    @Override
    public String refuse(ServerPlayer sp, @Nullable Entity master, boolean command) {
        Vec3 c = master != null ? master.position() : sp.position();
        return findField(sp.serverLevel(), c, width(5), height(5)) == null && findField(sp.serverLevel(), c, 5, 4) == null ? "no_field" : null;
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return new R(this, sp, level, master);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RESTORE.isEmpty()) return;
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        long now = server.overworld().getGameTime();
        for (Iterator<Restore> it = RESTORE.iterator(); it.hasNext(); ) {
            Restore r = it.next();
            if (now < r.at) continue;
            it.remove();
            r.blocks.forEach((p, s) -> {
                if (r.level.getBlockState(p).is(Blocks.FARMLAND) || r.level.getBlockState(p).is(Blocks.DIRT)) r.level.setBlock(p, s, 2);
            });
        }
    }

    @SubscribeEvent
    public static void onStopping(net.minecraftforge.event.server.ServerStoppingEvent event) {
        for (Restore r : RESTORE) r.blocks.forEach((p, s) -> r.level.setBlock(p, s, 2));
        RESTORE.clear();
    }

    private static final class R extends Run {
        final Map<BlockPos, BlockState> original = new LinkedHashMap<>();
        final Map<BlockPos, Integer> hits = new HashMap<>();
        int need;

        R(Trial t, ServerPlayer sp, int lvl, Entity master) {
            super(t, sp, lvl, master, null);
        }

        @Override
        public void begin(ServerPlayer sp, long now) {
            Vec3 c = master != null ? master.position() : sp.position();
            List<BlockPos> f = findField(level, c, width(lvl), height(lvl));
            if (f == null) f = findField(level, c, 5, 4);
            for (BlockPos p : f) original.put(p, level.getBlockState(p));
            max = original.size();
            need = 2 + lvl / 2;
            limit(now, (int) ((max * (0.9 + need * 0.75) + 20 - lvl * 2) * 20));
            TrialFx.sound(level, c, "minecraft:item.hoe.till", 1f, 0.8f);
        }

        @Override
        public String tick(ServerPlayer sp, long now) {
            cur = 0;
            for (BlockPos p : original.keySet()) if (level.getBlockState(p).is(Blocks.FARMLAND)) cur++;
            if (cur >= max) return "win";
            if (now % 8 == 0) {
                for (BlockPos p : original.keySet()) {
                    if (level.getBlockState(p).is(Blocks.FARMLAND)) continue;
                    level.sendParticles(sp, TrialFx.EARTH, true, p.getX() + 0.5, p.getY() + 1.05, p.getZ() + 0.5, 1, 0.25, 0, 0.25, 0);
                }
            }
            return null;
        }

        @Override
        public boolean onLeftClickBlock(ServerPlayer sp, BlockPos pos, boolean press) {
            if (!original.containsKey(pos)) return false;
            if (!press || level.getBlockState(pos).is(Blocks.FARMLAND)) return true;
            if (!sp.getMainHandItem().isEmpty()) {
                sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("trial.dmzkicontrol.roshi_field.hands")
                        .withStyle(net.minecraft.ChatFormatting.RED), true);
                return true;
            }
            int n = hits.merge(pos, 1, Integer::sum);
            Vec3 c = Vec3.atCenterOf(pos).add(0, 0.5, 0);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos)), c.x, c.y, c.z, 8, 0.25, 0.05, 0.25, 0.1);
            if (n >= need) {
                level.setBlock(pos, Blocks.FARMLAND.defaultBlockState(), 2);
                TrialFx.sound(level, c, "minecraft:item.hoe.till", 1f, 0.9f + sp.getRandom().nextFloat() * 0.2f);
            } else {
                TrialFx.sound(level, c, "minecraft:block.rooted_dirt.hit", 1f, 0.8f);
            }
            return true;
        }

        @Override
        public void cleanup(ServerPlayer sp, boolean win) {
            RESTORE.add(new Restore(level, level.getGameTime() + 40 * 20, new LinkedHashMap<>(original)));
        }

        @Override
        public double points(boolean win) {
            return win ? 0.8 + 0.3 * lvl : 0.6 * cur / Math.max(1.0, max);
        }
    }
}
