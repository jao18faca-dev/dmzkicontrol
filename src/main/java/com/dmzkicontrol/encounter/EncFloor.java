package com.dmzkicontrol.encounter;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Chao reto para a luta cinematografica: as cenas foram feitas para um chao plano (faixas lado a lado, chefe na
 * frente, camera baixa), mas o terreno de verdade e torto e fica pior com a destruicao. No comeco da primeira cena
 * de um chefe, um disco em volta dele vira chao plano (morro e arvore saem, buraco e agua viram chao com o material
 * do chao debaixo do chefe). Tudo volta como era alguns segundos depois que o chefe morre (ou se o grupo vai embora
 * e ninguem luta com ele por 10 minutos). Nada vira item e nada se espalha (sem atualizar vizinhos).
 */
final class EncFloor {
    private record Saved(BlockPos pos, BlockState state) {}

    private static final class Floor {
        final ServerLevel level;
        final LivingEntity boss;
        final Vec3 center;
        final int y0;
        final List<Saved> saved = new ArrayList<>();
        long lastActive, restoreAt = -1;

        Floor(ServerLevel level, LivingEntity boss, Vec3 center, int y0) {
            this.level = level;
            this.boss = boss;
            this.center = center;
            this.y0 = y0;
        }
    }

    private static final Map<LivingEntity, Floor> FLOORS = new java.util.IdentityHashMap<>();
    private static final int IDLE_TICKS = 20 * 60 * 10;
    private static final int MAX_BLOCKS = 30000;

    private EncFloor() {}

    private static KiControlConfig.Encounters cfg() {
        return KiControlConfig.get().encounters;
    }

    /** Altura do chao (y do bloco onde se pisa) do arena ja aplainada deste chefe, ou null. */
    static Integer floorY(LivingEntity boss) {
        Floor f = FLOORS.get(boss);
        return f == null ? null : f.y0;
    }

    /** Comeco de uma cena: aplaina em volta do chefe (so na primeira cena dele; as outras reaproveitam). */
    static void prepare(EncounterDirector.Run run) {
        if (!cfg().flatArena) return;
        LivingEntity boss = run.boss;
        ServerLevel level = run.level;
        long now = level.getGameTime();
        Floor old = FLOORS.get(boss);
        if (old != null && old.level == level && old.center.distanceTo(run.origin) < 6) {
            old.lastActive = now;
            old.restoreAt = -1;
            return;
        }
        if (old != null) restore(old, true);
        // no planeta do Kaio o chao e uma bola: nada de disco reto
        if (com.dmzkicontrol.planet.KaiPlanet.inZone(level, run.origin, 30)) return;
        double maxDist = 0;
        boolean flying = true;
        for (EncScript.Phase ph : run.script.phases) {
            maxDist = Math.max(maxDist, ph.distance);
            if (ph.lift < 2.5) flying = false;
        }
        if (flying) return; // luta toda no ar: o chao nao aparece
        boolean giant = BossStyle.of(run.script.bossType).giant;
        int r = (int) Math.round(Math.max(12, Math.min(cfg().flatArenaRadius, maxDist + (giant ? 9 : 6))));
        int clear = giant ? 20 : 12;
        int y0 = (int) Math.floor(run.origin.y);
        Floor f = new Floor(level, boss, run.origin, y0);
        f.lastActive = now;
        BlockState top = floorMaterial(level, BlockPos.containing(run.origin.x, y0 - 1, run.origin.z));
        BlockState fill = top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.MYCELIUM) || top.is(Blocks.PODZOL) ? Blocks.DIRT.defaultBlockState() : top;
        BlockState air = Blocks.AIR.defaultBlockState();
        int cx = (int) Math.floor(run.origin.x), cz = (int) Math.floor(run.origin.z);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        outer:
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r + 0.5) continue;
                int x = cx + dx, z = cz + dz;
                if (!level.isLoaded(m.set(x, y0, z))) continue;
                // por cima: limpa o que tapa a arena (morro, arvore, casa, agua)
                for (int y = y0; y < y0 + clear; y++) {
                    m.set(x, y, z);
                    BlockState s = level.getBlockState(m);
                    if (s.isAir() || !movable(level, m, s)) continue;
                    if (!put(f, m, s, air)) break outer;
                }
                // piso: o material do chao debaixo do chefe
                m.set(x, y0 - 1, z);
                BlockState s = level.getBlockState(m);
                if (s != top && movable(level, m, s) && !someoneIn(level, m)) {
                    if (!put(f, m, s, top)) break outer;
                }
                // buraco embaixo do piso: preenche um pouco (fica um chao, nao uma tampa fina)
                for (int y = y0 - 2; y >= y0 - 4; y--) {
                    m.set(x, y, z);
                    BlockState b = level.getBlockState(m);
                    if (!(b.isAir() || !b.getFluidState().isEmpty()) || !movable(level, m, b) || someoneIn(level, m)) break;
                    if (!put(f, m, b, fill)) break outer;
                }
            }
        }
        if (f.saved.isEmpty()) return;
        FLOORS.put(boss, f);
        KiControlMod.LOGGER.info("[Lutas] {}: chao reto de raio {} ({} blocos trocados, volta quando o chefe cair).", run.script.id, r, f.saved.size());
    }

    private static boolean put(Floor f, BlockPos.MutableBlockPos m, BlockState was, BlockState now) {
        if (f.saved.size() >= MAX_BLOCKS) return false;
        BlockPos p = m.immutable();
        f.saved.add(new Saved(p, was));
        f.level.setBlock(p, now, Block.UPDATE_CLIENTS);
        return true;
    }

    /** Pode trocar este bloco (nada com conteudo, nada indestrutivel, nada de duas partes). */
    private static boolean movable(ServerLevel level, BlockPos p, BlockState s) {
        if (s.hasBlockEntity()) return false;
        if (s.getDestroySpeed(level, p) < 0) return false;
        return !s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)
                && !s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART);
    }

    private static boolean someoneIn(ServerLevel level, BlockPos p) {
        return !level.getEntitiesOfClass(LivingEntity.class, new AABB(p), LivingEntity::isAlive).isEmpty();
    }

    /** O chao debaixo do chefe (se for estranho: grama). */
    private static BlockState floorMaterial(ServerLevel level, BlockPos p) {
        for (int i = 0; i < 4; i++) {
            BlockState s = level.getBlockState(p.below(i));
            if (!s.isAir() && s.getFluidState().isEmpty() && !s.hasBlockEntity() && s.isCollisionShapeFullBlock(level, p.below(i))
                    && s.getDestroySpeed(level, p.below(i)) >= 0) {
                if (s.is(Blocks.FARMLAND) || s.is(Blocks.DIRT_PATH)) return Blocks.GRASS_BLOCK.defaultBlockState();
                return s;
            }
        }
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    /** Cena com este chefe acabou: marca a hora (o relogio de "ninguem luta mais" comeca aqui). */
    static void touched(EncounterDirector.Run run) {
        Floor f = FLOORS.get(run.boss);
        if (f != null) f.lastActive = run.level.getGameTime();
    }

    /** A cada tick do servidor: chefe morto ou esquecido = o terreno volta. */
    static void tick() {
        if (FLOORS.isEmpty()) return;
        Iterator<Floor> it = FLOORS.values().iterator();
        while (it.hasNext()) {
            Floor f = it.next();
            long now = f.level.getGameTime();
            if (now % 20 != 0) continue;
            if (EncounterDirector.isLocked(f.boss)) {
                f.lastActive = now;
                continue;
            }
            boolean gone = !f.boss.isAlive() || f.boss.isRemoved();
            boolean idle = now - f.lastActive > IDLE_TICKS;
            if (f.restoreAt < 0 && (gone || idle)) {
                // espera a destruicao da ultima cena voltar primeiro (senao ela devolveria pedacos do chao reto)
                f.restoreAt = now + (Math.max(0, cfg().destructionRestoreSeconds) + 3) * 20L;
            }
            if (f.restoreAt >= 0 && now >= f.restoreAt) {
                if (restore(f, now - f.restoreAt > 20L * 60)) it.remove();
            }
        }
    }

    /** Devolve o terreno. True = acabou (ou desistiu de quem ficou parado dentro). */
    private static boolean restore(Floor f, boolean force) {
        List<Saved> left = new ArrayList<>();
        // de cima para baixo ao contrario da colocacao (piso por ultimo)
        for (int i = f.saved.size() - 1; i >= 0; i--) {
            Saved sv = f.saved.get(i);
            if (!f.level.isLoaded(sv.pos)) {
                left.add(sv);
                continue;
            }
            // bloco solido voltando onde tem alguem: espera ele sair (nunca prende ninguem)
            if (!force && !sv.state.getCollisionShape(f.level, sv.pos).isEmpty() && someoneIn(f.level, sv.pos)) {
                left.add(sv);
                continue;
            }
            f.level.setBlock(sv.pos, sv.state, Block.UPDATE_CLIENTS);
        }
        f.saved.clear();
        if (left.isEmpty() || force) return true;
        f.saved.addAll(left);
        return false;
    }

    /** Servidor fechando: devolve tudo agora. */
    static void restoreAllNow() {
        for (Floor f : FLOORS.values()) restore(f, true);
        FLOORS.clear();
    }
}
