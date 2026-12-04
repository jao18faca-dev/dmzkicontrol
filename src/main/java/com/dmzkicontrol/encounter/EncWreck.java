package com.dmzkicontrol.encounter;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Destruicao nas lutas cinematograficas: quem atravessa parede, morro ou o piso da arena arremessado (ou voando
 * rapido) quebra os blocos de verdade, e o golpe mais forte (impacto 3) abre uma cratera debaixo de quem apanhou.
 * Nada cai como item e nada se espalha (sem atualizar os vizinhos: areia nao cai, agua nao escorre). Uns segundos
 * depois da luta tudo volta como estava (config {@code encounters.destructionRestore}).
 */
final class EncWreck {
    private record Saved(BlockPos pos, BlockState state) {}

    private static final class Wreck {
        final ServerLevel level;
        final List<Saved> saved = new ArrayList<>();
        final java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        final Map<UUID, Vec3> last = new HashMap<>();
        long restoreAt = -1, giveUpAt = -1;

        Wreck(ServerLevel level) {
            this.level = level;
        }
    }

    /** Por cena (id da Run). */
    private static final Map<Integer, Wreck> RUNS = new HashMap<>();
    /** Esperando para voltar ao normal. */
    private static final List<Wreck> RESTORE = new ArrayList<>();

    private EncWreck() {}

    private static KiControlConfig.Encounters cfg() {
        return KiControlConfig.get().encounters;
    }

    private static Wreck of(EncounterDirector.Run run) {
        return RUNS.computeIfAbsent(run.id, k -> new Wreck(run.level));
    }

    /** A cada tick da cena: quem andou rapido demais por dentro de bloco quebra o caminho. */
    static void tick(EncounterDirector.Run run) {
        if (!cfg().destruction) return;
        Wreck w = of(run);
        sweep(w, run.boss);
        for (ServerPlayer p : run.players) sweep(w, p);
    }

    private static void sweep(Wreck w, LivingEntity e) {
        if (e == null || !e.isAlive() || e.level() != w.level) return;
        Vec3 cur = e.position();
        Vec3 prev = w.last.put(e.getUUID(), cur);
        if (prev == null) return;
        double d = cur.distanceTo(prev);
        // devagar (andando, balancando) nao quebra; muito longe num tick e zanzoken/teleporte
        if (d < 0.45 || d > 6.0) return;
        int steps = Math.max(1, (int) Math.ceil(d / 0.5));
        AABB bb = e.getBoundingBox();
        // um pouco menor: encostar no chao andando nao quebra o piso
        AABB core = new AABB(bb.minX + 0.08, bb.minY + 0.2, bb.minZ + 0.08, bb.maxX - 0.08, bb.maxY - 0.05, bb.maxZ - 0.08);
        boolean any = false;
        for (int i = 1; i <= steps; i++) {
            Vec3 off = prev.add(cur.subtract(prev).scale(i / (double) steps)).subtract(cur);
            AABB box = core.move(off);
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                if (smash(w, p.immutable(), true)) any = true;
            }
        }
        if (any) w.level.playSound(null, cur.x, cur.y, cur.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, net.minecraft.sounds.SoundSource.HOSTILE, 0.5f, 1.4f);
    }

    /** Golpe mais forte: cratera debaixo de quem apanhou, se ele estiver no chao ou perto dele. */
    static void crater(EncounterDirector.Run run, LivingEntity e) {
        if (!cfg().destruction || e == null || e.level() != run.level) return;
        Wreck w = of(run);
        BlockPos feet = BlockPos.containing(e.getX(), e.getY() - 0.2, e.getZ());
        BlockPos.MutableBlockPos m = feet.mutable();
        int ground = Integer.MIN_VALUE;
        for (int i = 0; i < 3; i++) {
            m.setY(feet.getY() - i);
            if (!run.level.getBlockState(m).getCollisionShape(run.level, m).isEmpty()) {
                ground = m.getY();
                break;
            }
        }
        if (ground == Integer.MIN_VALUE) return;
        double r = 2.2;
        boolean any = false;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -2; dy <= 0; dy++) {
                    // tigela: mais funda no meio
                    double dist = Math.sqrt(dx * dx + dz * dz + (dy * 1.6) * (dy * 1.6));
                    if (dist > r) continue;
                    if (smash(w, new BlockPos(feet.getX() + dx, ground + dy, feet.getZ() + dz), dx == 0 && dz == 0)) any = true;
                }
            }
        }
        if (any) {
            run.level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, e.getX(), ground + 1, e.getZ(), 3, 1.2, 0.2, 1.2, 0);
            run.level.playSound(null, e.getX(), ground + 1, e.getZ(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, net.minecraft.sounds.SoundSource.HOSTILE, 1.4f, 0.7f);
        }
    }

    /** Quebra um bloco (guarda como era). */
    private static boolean smash(Wreck w, BlockPos pos, boolean particles) {
        if (w.saved.size() >= Math.max(0, cfg().destructionMaxBlocks) || w.seen.contains(pos)) return false;
        ServerLevel level = w.level;
        if (!level.isLoaded(pos)) return false;
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity()) return false;
        if (s.getDestroySpeed(level, pos) < 0) return false; // bedrock, barreira, portal
        if (s.getCollisionShape(level, pos).isEmpty()) return false;
        // blocos de duas partes (porta, cama, planta alta) ficam: quebrar so metade estraga a volta
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || s.hasProperty(BlockStateProperties.BED_PART)) return false;
        w.seen.add(pos);
        w.saved.add(new Saved(pos, s));
        if (particles || w.saved.size() % 2 == 0) level.levelEvent(2001, pos, Block.getId(s));
        // sem atualizar os vizinhos (areia e cascalho nao caem, agua nao escorre)
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    /** Fim da cena: daqui a pouco o lugar volta como estava. */
    static void finish(EncounterDirector.Run run) {
        Wreck w = RUNS.remove(run.id);
        if (w == null || w.saved.isEmpty() || !cfg().destructionRestore) return;
        long now = w.level.getGameTime();
        w.restoreAt = now + Math.max(0, cfg().destructionRestoreSeconds) * 20L;
        w.giveUpAt = w.restoreAt + 20L * 60;
        RESTORE.add(w);
    }

    /** A cada tick do servidor. */
    static void tickRestore() {
        if (RESTORE.isEmpty()) return;
        Iterator<Wreck> it = RESTORE.iterator();
        while (it.hasNext()) {
            Wreck w = it.next();
            long now = w.level.getGameTime();
            if (now < w.restoreAt || now % 5 != 0) continue;
            if (restore(w, now >= w.giveUpAt)) it.remove();
        }
    }

    /** Devolve os blocos (de cima para baixo nao importa: sem atualizar vizinhos). True = acabou. */
    private static boolean restore(Wreck w, boolean giveUp) {
        List<Saved> left = new ArrayList<>();
        for (int i = w.saved.size() - 1; i >= 0; i--) {
            Saved sv = w.saved.get(i);
            if (!w.level.isLoaded(sv.pos)) {
                left.add(sv);
                continue;
            }
            // alguem construiu ali depois: nao mexe
            if (!w.level.getBlockState(sv.pos).isAir()) continue;
            // tem alguem dentro do buraco: espera sair (nunca prende ninguem dentro de um bloco)
            if (!w.level.getEntitiesOfClass(Entity.class, new AABB(sv.pos), x -> x instanceof LivingEntity && x.isAlive()).isEmpty()) {
                left.add(sv);
                continue;
            }
            w.level.setBlock(sv.pos, sv.state, Block.UPDATE_CLIENTS);
        }
        w.saved.clear();
        if (left.isEmpty()) return true;
        if (giveUp) {
            KiControlMod.LOGGER.info("[Lutas] {} bloco(s) quebrado(s) na luta ficaram assim (alguem ficou no lugar).", left.size());
            return true;
        }
        w.saved.addAll(left);
        return false;
    }

    /** Servidor fechando: devolve tudo agora (o que ainda esta carregado). */
    static void restoreAllNow() {
        for (Wreck w : RUNS.values()) if (cfg().destructionRestore) RESTORE.add(w);
        RUNS.clear();
        for (Wreck w : RESTORE) {
            for (int i = w.saved.size() - 1; i >= 0; i--) {
                Saved sv = w.saved.get(i);
                if (w.level.isLoaded(sv.pos) && w.level.getBlockState(sv.pos).isAir()) w.level.setBlock(sv.pos, sv.state, Block.UPDATE_CLIENTS);
            }
        }
        RESTORE.clear();
    }
}
