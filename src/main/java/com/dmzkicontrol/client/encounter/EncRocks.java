package com.dmzkicontrol.client.encounter;

import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.encounter.BossStyle;
import com.dmzkicontrol.encounter.EncScript;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pilares de pedra na arena das lutas, atras do chefe e atras do grupo, onde os arremessos terminam: quem e jogado
 * contra um deles atravessa e ele se parte em pedacos. Tambem levanta pedra e poeira quando alguem e arremessado
 * por dentro de um morro ou parede de verdade. So efeito: nenhum bloco do mundo muda.
 */
public final class EncRocks {
    private EncRocks() {}

    /** Um bloco do pilar, relativo ao pe do pilar (ja girado). */
    private record Part(BlockState state, double x, double y, double z, float s) {}

    private static final class Spire {
        final Vec3 base;
        final double yaw, radius, height;
        final List<Part> parts = new ArrayList<>();
        boolean broken;

        Spire(Vec3 base, double yaw, double radius, double height) {
            this.base = base;
            this.yaw = yaw;
            this.radius = radius;
            this.height = height;
        }
    }

    private static final class Chunk {
        final BlockState state;
        final float s;
        final float ax, ay, az, spin;
        final double groundY;
        double x, y, z, px, py, pz, vx, vy, vz;
        float ang, pang;
        int age;
        final int life;

        Chunk(BlockState state, float s, Vec3 p, Vec3 v, double groundY, RandomSource r) {
            this.state = state;
            this.s = s;
            this.groundY = groundY;
            x = px = p.x;
            y = py = p.y;
            z = pz = p.z;
            vx = v.x;
            vy = v.y;
            vz = v.z;
            float a = r.nextFloat() * 6.283f, b = r.nextFloat() * 2 - 1;
            float c = (float) Math.sqrt(1 - b * b);
            ax = (float) Math.cos(a) * c;
            ay = b;
            az = (float) Math.sin(a) * c;
            spin = (0.25f + r.nextFloat() * 0.45f) * (r.nextBoolean() ? 1 : -1);
            life = 46 + r.nextInt(24);
        }
    }

    private static final List<Spire> SPIRES = new ArrayList<>();
    private static final List<Chunk> CHUNKS = new ArrayList<>();
    /** Ultima posicao (centro do corpo) de cada lutador e quando ele levantou poeira de um bloco de verdade. */
    private static final Map<Integer, Vec3> LAST = new HashMap<>();
    private static final Map<Integer, Long> DUST_AT = new HashMap<>();
    private static int builtFor = Integer.MIN_VALUE;

    public static void clear() {
        SPIRES.clear();
        CHUNKS.clear();
        LAST.clear();
        DUST_AT.clear();
        builtFor = Integer.MIN_VALUE;
    }

    private static boolean on() {
        return KiControlConfig.get().encounters.arenaRocks;
    }

    // ------------------------------------------------------------------ montagem

    private static void build(EncClient.State s, ClientLevel level) {
        builtFor = s.id;
        SPIRES.clear();
        CHUNKS.clear();
        LAST.clear();
        RandomSource r = RandomSource.create(31L * s.id + s.script.id.hashCode());
        double dist = s.phase.distance;
        // atras do grupo: um pilar atras de cada raia, onde o arremesso do jogador termina (2,2 a 7 blocos)
        for (int i = 0; i < s.n(); i++) {
            double x = EncScript.laneX(i, s.n()) + (r.nextDouble() - 0.5) * 0.6;
            spire(s, level, r, x, dist + 3.0 + r.nextDouble() * 0.8);
        }
        spire(s, level, r, (r.nextBoolean() ? 1 : -1) * (3.2 + r.nextDouble()), dist + 5.5 + r.nextDouble());
        // atras do chefe (o gigante ja ocupa esse espaco)
        if (!BossStyle.of(s.script.bossType).giant) {
            spire(s, level, r, (r.nextDouble() - 0.5) * 0.8, -3.6 - r.nextDouble() * 0.6);
            spire(s, level, r, -2.4 - r.nextDouble(), -6.5 - r.nextDouble());
            spire(s, level, r, 2.4 + r.nextDouble(), -7.0 - r.nextDouble());
        }
    }

    /** Pilar de pedra com o pe no chao debaixo do ponto (x, z) da arena; nada se o chao estiver longe ou tapado. */
    private static void spire(EncClient.State s, ClientLevel level, RandomSource r, double ax, double az) {
        Vec3 w = s.world(ax, 0, az);
        BlockPos.MutableBlockPos m = BlockPos.containing(w.x, s.origin.y + 4, w.z).mutable();
        BlockState ground = null;
        for (int i = 0; i < 18; i++) {
            BlockState st = level.getBlockState(m);
            if (!st.isAir() && st.getFluidState().isEmpty() && !st.getCollisionShape(level, m).isEmpty()) {
                ground = st;
                break;
            }
            if (!st.getFluidState().isEmpty()) return;
            m.move(0, -1, 0);
        }
        if (ground == null) return;
        int gy = m.getY() + 1;
        // o espaco do pilar tem que estar livre (nada de pedra dentro de casa ou de arvore)
        for (int dy = 0; dy < 3; dy++) {
            BlockPos p = BlockPos.containing(w.x, gy + dy, w.z);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return;
        }
        BlockState body = material(ground);
        BlockState cap = ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.PODZOL) ? ground : body;
        int wide = r.nextInt(3) == 0 ? 1 : 2;
        int h = 4 + r.nextInt(4) + (wide == 2 ? 1 : 0);
        Spire sp = new Spire(new Vec3(w.x, gy, w.z), r.nextDouble() * 360, wide == 2 ? 1.0 : 0.55, h);
        double jx = 0, jz = 0;
        for (int y = 0; y < h; y++) {
            boolean top = y == h - 1;
            BlockState st = top ? cap : (body.is(Blocks.STONE) && r.nextInt(4) == 0 ? Blocks.ANDESITE.defaultBlockState() : body);
            jx += (r.nextDouble() - 0.5) * 0.16;
            jz += (r.nextDouble() - 0.5) * 0.16;
            if (wide == 2 && y < h * 0.6) {
                for (int i = 0; i < 4; i++) {
                    double ox = (i % 2) - 0.5, oz = (i / 2) - 0.5;
                    if (y == (int) (h * 0.6) - 1 && i == 3) continue;
                    sp.parts.add(new Part(st, ox + jx, y + 0.5, oz + jz, 1f));
                }
            } else {
                float sc = wide == 2 ? 1.1f - 0.12f * (float) (y - h * 0.6) : 1f - 0.1f * y / h;
                sp.parts.add(new Part(st, jx, y + 0.5, jz, Math.max(0.6f, sc)));
            }
        }
        SPIRES.add(sp);
    }

    private static BlockState material(BlockState ground) {
        Block b = ground.getBlock();
        if (b == Blocks.SAND || b == Blocks.SANDSTONE) return Blocks.SANDSTONE.defaultBlockState();
        if (b == Blocks.RED_SAND || b == Blocks.RED_SANDSTONE) return Blocks.RED_SANDSTONE.defaultBlockState();
        if (b == Blocks.NETHERRACK || b == Blocks.END_STONE || b == Blocks.DEEPSLATE || b == Blocks.BLACKSTONE) return ground.getBlock().defaultBlockState();
        String path = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(b) == null ? "" : net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(b).getPath();
        if (path.endsWith("terracotta") && !path.contains("glazed")) return ground.getBlock().defaultBlockState();
        return Blocks.STONE.defaultBlockState();
    }

    // ------------------------------------------------------------------ tick

    public static void tick(EncClient.State s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || s == null || s.origin == null || s.phase == null) return;
        if (!on()) {
            if (!SPIRES.isEmpty() || !CHUNKS.isEmpty()) clear();
            return;
        }
        ClientLevel level = mc.level;
        if (builtFor != s.id) build(s, level);
        long now = level.getGameTime();
        List<Entity> fighters = new ArrayList<>();
        Entity boss = s.boss();
        if (boss != null && !BossStyle.of(s.script.bossType).giant) fighters.add(boss);
        for (int id : s.players) {
            Entity e = level.getEntity(id);
            if (e != null) fighters.add(e);
        }
        for (Entity e : fighters) {
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
            Vec3 prev = LAST.put(e.getId(), c);
            if (prev == null) continue;
            Vec3 d = c.subtract(prev);
            double len = d.length();
            // devagar nao quebra nada; salto de mais de 4,5 blocos e zanzoken (sumiu e apareceu)
            if (len < 0.4 || len > 4.5) continue;
            Vec3 dir = d.scale(1 / len);
            double half = e.getBbWidth() * 0.5;
            for (Spire sp : SPIRES) {
                if (sp.broken) continue;
                int steps = (int) Math.ceil(len / 0.25);
                for (int k = 0; k <= steps; k++) {
                    Vec3 p = prev.add(d.scale(k / (double) steps));
                    double hx = p.x - sp.base.x, hz = p.z - sp.base.z;
                    if (hx * hx + hz * hz > (sp.radius + half) * (sp.radius + half)) continue;
                    if (p.y - e.getBbHeight() * 0.5 > sp.base.y + sp.height || p.y + e.getBbHeight() * 0.5 < sp.base.y) continue;
                    shatter(level, sp, p, dir, len);
                    break;
                }
            }
            terrainDust(level, e, c, dir, now);
        }
        // pedacos caindo
        for (int i = CHUNKS.size() - 1; i >= 0; i--) {
            Chunk ch = CHUNKS.get(i);
            ch.px = ch.x;
            ch.py = ch.y;
            ch.pz = ch.z;
            ch.pang = ch.ang;
            ch.vy -= 0.055;
            ch.vx *= 0.97;
            ch.vz *= 0.97;
            ch.x += ch.vx;
            ch.y += ch.vy;
            ch.z += ch.vz;
            double floor = ch.groundY + ch.s * 0.5;
            if (ch.y < floor) {
                ch.y = floor;
                if (ch.vy < -0.18 && level.random.nextInt(3) == 0)
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ch.state), ch.x, ch.y, ch.z, 0, 0.1, 0);
                ch.vy = Math.abs(ch.vy) > 0.12 ? -ch.vy * 0.3 : 0;
                ch.vx *= 0.6;
                ch.vz *= 0.6;
            }
            float spin = Math.abs(ch.vx) + Math.abs(ch.vy) + Math.abs(ch.vz) > 0.04 ? ch.spin : ch.spin * 0.1f;
            ch.ang += spin;
            if (++ch.age > ch.life) CHUNKS.remove(i);
        }
    }

    /** Uma onda (o soco no estomago do Cell, a Explosao Final) derruba todos os pilares de pe, de dentro para fora. */
    public static void blast(Vec3 center, double power) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || center == null) return;
        for (Spire sp : SPIRES) {
            if (sp.broken) continue;
            Vec3 d = new Vec3(sp.base.x - center.x, 0, sp.base.z - center.z);
            Vec3 dir = d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize();
            shatter(level, sp, new Vec3(sp.base.x, sp.base.y + 1.2, sp.base.z), dir, power);
        }
    }

    private static void shatter(ClientLevel level, Spire sp, Vec3 at, Vec3 dir, double speed) {
        sp.broken = true;
        RandomSource r = level.random;
        double cy = Math.cos(Math.toRadians(sp.yaw)), sy = Math.sin(Math.toRadians(sp.yaw));
        double push = Math.min(1.1, 0.35 + speed * 0.4);
        for (Part p : sp.parts) {
            Vec3 w = sp.base.add(p.x() * cy - p.z() * sy, p.y(), p.x() * sy + p.z() * cy);
            // os blocos perto do corpo voam mais; os do alto caem quase em pe
            double near = Math.max(0, 1 - Math.abs(w.y - at.y) / 2.5);
            Vec3 out = w.subtract(at.x, w.y, at.z);
            out = out.lengthSqr() < 1e-4 ? dir : out.normalize();
            int pieces = p.s() >= 0.9f ? 2 : 1;
            for (int k = 0; k < pieces; k++) {
                float s = p.s() * (pieces == 2 ? 0.55f + r.nextFloat() * 0.2f : 0.8f);
                Vec3 v = dir.scale(push * (0.4 + near) * (0.6 + r.nextDouble() * 0.6))
                        .add(out.scale(0.08 + r.nextDouble() * 0.12))
                        .add(0, 0.08 + near * 0.25 * r.nextDouble(), 0);
                Vec3 jit = new Vec3(r.nextGaussian() * 0.15, r.nextGaussian() * 0.15, r.nextGaussian() * 0.15);
                CHUNKS.add(new Chunk(p.state(), s, w.add(jit), v, sp.base.y, r));
            }
            BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, p.state());
            for (int k = 0; k < 6; k++)
                level.addParticle(dust, w.x + r.nextGaussian() * 0.3, w.y + r.nextGaussian() * 0.3, w.z + r.nextGaussian() * 0.3,
                        dir.x * 0.4 + r.nextGaussian() * 0.15, 0.1 + r.nextDouble() * 0.2, dir.z * 0.4 + r.nextGaussian() * 0.15);
        }
        for (int k = 0; k < 14; k++)
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x + r.nextGaussian() * 0.6, sp.base.y + r.nextDouble() * sp.height, at.z + r.nextGaussian() * 0.6,
                    dir.x * 0.05, 0.02, dir.z * 0.05);
        BlockState st = sp.parts.get(0).state();
        level.playLocalSound(at.x, at.y, at.z, st.getSoundType().getBreakSound(), SoundSource.PLAYERS, 1.6f, 0.6f, false);
        level.playLocalSound(at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.45f, 1.5f, false);
        EncHud.shake(1.6f);
    }

    /** Arremessado por dentro de um morro ou parede de verdade: pedra e poeira saem pelo caminho (o bloco fica). */
    private static void terrainDust(ClientLevel level, Entity e, Vec3 c, Vec3 dir, long now) {
        BlockPos p = BlockPos.containing(c);
        BlockState st = level.getBlockState(p);
        if (st.isAir() || st.getCollisionShape(level, p).isEmpty()) return;
        RandomSource r = level.random;
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, st);
        for (int k = 0; k < 10; k++)
            level.addParticle(dust, c.x + r.nextGaussian() * 0.4, c.y + r.nextGaussian() * 0.5, c.z + r.nextGaussian() * 0.4,
                    dir.x * 0.5 + r.nextGaussian() * 0.15, 0.15 + r.nextDouble() * 0.2, dir.z * 0.5 + r.nextGaussian() * 0.15);
        Long last = DUST_AT.get(e.getId());
        if (last == null || now - last >= 5) {
            DUST_AT.put(e.getId(), now);
            level.playLocalSound(c.x, c.y, c.z, st.getSoundType().getBreakSound(), SoundSource.PLAYERS, 1.1f, 0.7f, false);
            for (int k = 0; k < 3; k++) {
                Vec3 v = dir.scale(0.25 + r.nextDouble() * 0.3).add(r.nextGaussian() * 0.1, 0.2 + r.nextDouble() * 0.2, r.nextGaussian() * 0.1);
                CHUNKS.add(new Chunk(st, 0.3f + r.nextFloat() * 0.2f, c, v, groundBelow(level, c), r));
            }
        }
    }

    private static double groundBelow(ClientLevel level, Vec3 c) {
        BlockPos.MutableBlockPos m = BlockPos.containing(c).mutable();
        // de dentro do bloco: sobe ate o ar primeiro, depois procura o chao
        for (int i = 0; i < 6 && !level.getBlockState(m).getCollisionShape(level, m).isEmpty(); i++) m.move(0, 1, 0);
        for (int i = 0; i < 24; i++) {
            m.move(0, -1, 0);
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) return m.getY() + 1.0;
        }
        return c.y - 24;
    }

    // ------------------------------------------------------------------ desenho

    /** O pilar corta a linha da camera ate o alvo (no plano do chao, e alto o bastante naquele ponto)? */
    private static boolean blocks(Spire sp, Vec3 cam, Vec3 at) {
        double dx = at.x - cam.x, dz = at.z - cam.z;
        double len2 = dx * dx + dz * dz;
        if (len2 < 1e-4) return false;
        double u = ((sp.base.x - cam.x) * dx + (sp.base.z - cam.z) * dz) / len2;
        if (u <= 0 || u >= 1) return false;
        double px = cam.x + dx * u - sp.base.x, pz = cam.z + dz * u - sp.base.z;
        double r = sp.radius + 0.9;
        if (px * px + pz * pz > r * r) return false;
        double y = cam.y + (at.y - cam.y) * u;
        return y < sp.base.y + sp.height + 0.5;
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (SPIRES.isEmpty() && CHUNKS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || EncClient.state() == null || !on()) return;
        float partial = event.getPartialTick();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        var dispatcher = mc.getBlockRenderer();
        Vec3 target = EncCamera.target();
        for (Spire sp : SPIRES) {
            if (sp.broken) continue;
            // camera encostada no pilar (plano por tras do grupo ou do chefe): some para nao tapar a cena
            double hx = cam.x - sp.base.x, hz = cam.z - sp.base.z;
            if (hx * hx + hz * hz < (sp.radius + 2.6) * (sp.radius + 2.6) && cam.y < sp.base.y + sp.height + 1.5) continue;
            // pilar entre a camera e quem ela olha: some (o chefe inchando atras dele, o plano aberto da arena)
            if (target != null && blocks(sp, cam, target)) continue;
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(sp.base.x, sp.base.y + 0.5, sp.base.z));
            ps.pushPose();
            ps.translate(sp.base.x - cam.x, sp.base.y - cam.y, sp.base.z - cam.z);
            ps.mulPose(Axis.YP.rotationDegrees((float) -sp.yaw));
            for (Part p : sp.parts) {
                ps.pushPose();
                ps.translate(p.x(), p.y(), p.z());
                ps.scale(p.s(), p.s(), p.s());
                ps.translate(-0.5, -0.5, -0.5);
                dispatcher.renderSingleBlock(p.state(), ps, bs, light, OverlayTexture.NO_OVERLAY);
                ps.popPose();
            }
            ps.popPose();
        }
        for (Chunk ch : CHUNKS) {
            double x = ch.px + (ch.x - ch.px) * partial, y = ch.py + (ch.y - ch.py) * partial, z = ch.pz + (ch.z - ch.pz) * partial;
            float ang = ch.pang + (ch.ang - ch.pang) * partial;
            float s = ch.s * (ch.age > ch.life - 10 ? Math.max(0f, (ch.life - ch.age - partial) / 10f) : 1f);
            if (s <= 0.01f) continue;
            // pedaco colado na camera tapa a cena inteira: some
            double cx = x - cam.x, cy = y - cam.y, cz = z - cam.z;
            if (cx * cx + cy * cy + cz * cz < (s + 1.2) * (s + 1.2)) continue;
            ps.pushPose();
            ps.translate(x - cam.x, y - cam.y, z - cam.z);
            ps.mulPose(new Quaternionf().rotateAxis(ang, ch.ax, ch.ay, ch.az));
            ps.scale(s, s, s);
            ps.translate(-0.5, -0.5, -0.5);
            dispatcher.renderSingleBlock(ch.state, ps, bs, LevelRenderer.getLightColor(mc.level, BlockPos.containing(x, y + 0.3, z)), OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
        bs.endBatch();
    }
}
