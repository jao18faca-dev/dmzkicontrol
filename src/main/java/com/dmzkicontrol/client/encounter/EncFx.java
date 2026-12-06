package com.dmzkicontrol.client.encounter;

import com.dmzkicontrol.client.AuraFx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Efeitos no mundo das lutas: Kienzan, Raio da Morte, rajadas de ki, Kamehameha e o cabo de guerra de energia,
 * explosoes, ondas de choque, crateras, imagens residuais do zanzoken, aura da transformacao, linhas de velocidade.
 * Tudo desenhado com brilho (aditivo) e preso aos personagens, entao funciona no chao, voando e de qualquer angulo.
 */
public final class EncFx {
    private static final class Fx {
        final String kind;
        final int src, dst;
        final Vec3 srcSnap, dstSnap;
        final double start;
        int dur;
        /** Tempo de voo de um projetil ate o alvo (o resto do efeito e ele passando direto). */
        final int travel;
        /** Ponto onde o projetil trava a mira (pouco antes de chegar): quem desvia sai da frente e ele passa. */
        Vec3 aim;
        /** Fim da rajada na chegada: 0 passa reto (desvio), 1 rebatida (sai de lado e para cima), 2 explodiu no alvo. */
        int fate;
        /** Rajada que so aparece depois de alguns ticks (o braco do chefe esticando) e chega na mesma hora. */
        int delay;
        final float size;
        final long seed;

        Fx(String kind, Entity src, Entity dst, int dur, float size, double start) {
            this.kind = kind;
            this.src = src == null ? -1 : src.getId();
            this.dst = dst == null ? -1 : dst.getId();
            this.srcSnap = src == null ? null : src.position();
            this.dstSnap = dst == null ? null : dst.position();
            this.start = start;
            this.travel = Math.max(1, dur);
            // a rajada continua voando depois do ponto de chegada (passa por quem desviou)
            this.dur = kind.equals("kiblast") || kind.equals("ki_rain") ? this.travel + 10 : this.travel;
            this.size = size;
            this.seed = (long) (start * 31) ^ (this.src * 7919L) ^ (this.dst * 104729L);
        }
    }

    private static final List<Fx> FX = new ArrayList<>();

    private EncFx() {}

    public static void clear() {
        FX.clear();
    }

    private static final java.util.Set<String> HELD_BEAMS = java.util.Set.of("clash", "hakai_clash", "genki_clash", "fist_clash",
            "dmz_beam", "kame_charge", "charge", "boss_charge", "aura_burst", "light_feed", "supernova_hold", "makanko");

    /**
     * Fim do cabo de guerra: o choque de raios, as cargas e as auras postos para a disputa inteira acabam agora
     * (antes o Kamehameha seguia na tela ate completar o tempo maximo, por cima da cena seguinte).
     */
    public static void endHeld() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double now = mc.level.getGameTime();
        for (Fx f : FX) {
            if (!HELD_BEAMS.contains(f.kind)) continue;
            int left = (int) Math.ceil(f.start + f.dur - now);
            if (left > 4) f.dur = (int) Math.ceil(now - f.start) + 4;
        }
    }

    public static void spawn(String kind, Entity src, Entity dst, int dur, float size) {
        spawn(kind, src, dst, dur, size, 0);
    }

    public static void spawn(String kind, Entity src, Entity dst, int dur, float size, int delay) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        // a esfera grande acabou (segurada ou estourou): some na hora, sem cobrir a cena seguinte
        if (kind.equals("ball_end")) {
            FX.removeIf(x -> x.kind.startsWith("hakai") || x.kind.equals("supernova") || x.kind.equals("supernova_hold"));
            return;
        }
        // estados da cena (nada desenhado aqui): objeto na mao, corpo inchando, escuridao
        if (kind.startsWith("prop:")) { EncProps.hold(src, kind.substring(5), dur); return; }
        if (kind.equals("prop_end")) { EncProps.drop(src); return; }
        if (kind.equals("swell")) { EncProps.swell(src, dur, size); return; }
        if (kind.equals("darkness")) { EncHud.dark(dur); return; }
        if (kind.equals("whiteout")) { EncHud.white(dur); return; }
        if (kind.equals("rocks_blast")) { if (src != null) EncRocks.blast(src.position(), size); return; }
        if (kind.equals("vanish")) { EncProps.vanish(src, dur); return; }
        if (kind.equals("appear")) { EncProps.appear(src); return; }
        // efeitos das tecnicas do proprio DMZ (corte, estouro, onda, grito), chamados direto no cliente
        if (kind.startsWith("dmz_") && !kind.equals("dmz_beam") && dmzVfx(kind, src, dur, size)) return;
        Fx f = new Fx(kind, src, dst, dur, size, mc.level.getGameTime());
        f.delay = Math.max(0, Math.min(delay, f.travel - 3));
        if (src != null) settleBlasts(kind, src.getId(), f.start);
        FX.add(f);
        onStart(mc.level, f);
    }

    /**
     * Rebatida ou explosao em quem uma rajada esta para atingir: a rajada para de atravessar o corpo. Com a
     * faisca da defesa ela ricocheteia; com explosao/golpe ela some ali. Vale para todas as lutas.
     */
    private static void settleBlasts(String kind, int on, double now) {
        int fate = kind.equals("deflect_spark") ? 1
                : kind.equals("burst") || kind.equals("impact_star") || kind.equals("explosion") ? 2 : 0;
        if (fate == 0) return;
        for (Fx b : FX) {
            if (b.dst != on || b.fate != 0 || !b.kind.equals("kiblast")) continue;
            double age = now - b.start;
            if (age >= b.travel - 4 && age <= b.travel + 2) b.fate = fate;
        }
    }

    // ------------------------------------------------------------------ posicoes

    /**
     * Caminho de uma rajada: segue o alvo ate 70% do voo e entao trava a mira. Quem desvia na hora sai da
     * frente e a rajada passa reto por onde ele estava (antes ela perseguia o jogador e explodia nele mesmo
     * depois do desvio).
     */
    /** Onde a chuva de rajadas cai: segue o alvo ate a metade da queda e depois trava (quem desvia sai da frente). */
    private static Vec3 rainTarget(Fx f, float partial, double progress) {
        Vec3 live = chest(f.dst, f.dstSnap, partial);
        if (f.aim == null && (progress >= 0.5 || live == null)) f.aim = live;
        return f.aim != null ? f.aim : live;
    }

    private static Vec3[] blastPath(Fx f, Vec3 srcChest, double age, float partial) {
        if (age < f.delay) return null;
        Vec3 live = chest(f.dst, f.dstSnap, partial);
        double kk = (age - f.delay) / Math.max(1, f.travel - f.delay);
        if (f.aim == null && (kk >= 0.7 || live == null)) f.aim = live;
        Vec3 to = f.aim != null ? f.aim : live;
        if (to == null) return null;
        Vec3 from = srcChest.add(forward(f.src).scale(0.8));
        Vec3 dir = to.subtract(from);
        if (dir.lengthSqr() < 1e-6) dir = forward(f.src);
        if (kk > 1 && f.fate == 2) return null;
        if (kk > 1 && f.fate == 1) {
            // ricochete: sai para o lado (sorteado pela rajada) e para cima, rapido
            Vec3 n = dir.normalize();
            Vec3 side = new Vec3(-n.z, 0, n.x).scale((f.seed & 1) == 0 ? 1 : -1);
            Vec3 out = side.scale(0.8).add(0, 0.7, 0).subtract(n.scale(0.25)).normalize();
            return new Vec3[]{to.add(out.scale((kk - 1) * dir.length() * 1.3)), out};
        }
        Vec3 p = kk <= 1 ? from.lerp(to, kk) : to.add(dir.normalize().scale((kk - 1) * dir.length()));
        return new Vec3[]{p, dir};
    }

    /**
     * Onde explode a rajada que o jogador desviou: longe atras e do lado de onde ele estava, no caminho que ela
     * seguiu. Antes explodia 3.5 blocos atras dele, e vista do ombro do chefe a explosao ficava bem em cima do
     * jogador - parecia que tinha acertado.
     */
    private static Vec3 missPoint(Fx f, float partial) {
        if (f.aim != null) return f.aim;
        Vec3 c = chest(f.src, f.srcSnap, partial);
        if (c == null) return null;
        EncClient.State s = EncClient.state();
        if (s == null || s.origin == null) {
            f.aim = c.add(forward(f.src).scale(-11));
            return f.aim;
        }
        Vec3 l = s.local(c);
        // o desvio troca de lado: a rajada passou do outro lado
        double side = l.x > 0.3 ? -1 : 1;
        f.aim = s.world(l.x + side * 4.5, l.y - 0.4, l.z + 11);
        return f.aim;
    }

    private static Entity ent(int id) {
        Minecraft mc = Minecraft.getInstance();
        return id < 0 || mc.level == null ? null : mc.level.getEntity(id);
    }

    private static Vec3 feet(int id, Vec3 snap, float partial) {
        Entity e = ent(id);
        return e != null ? e.getPosition(partial) : snap;
    }

    private static Vec3 chest(int id, Vec3 snap, float partial) {
        Entity e = ent(id);
        if (e == null) return snap == null ? null : snap.add(0, 1.1, 0);
        return e.getPosition(partial).add(0, e.getBbHeight() * 0.62, 0);
    }

    /** Testa de quem dispara (o Makankosappo sai dos dedos na testa). */
    private static Vec3 head(int id, Vec3 snap, float partial) {
        Vec3 f = feet(id, snap, partial);
        if (f == null) return null;
        return f.add(0, height(id) * 0.9, 0).add(forward(id).scale(0.35));
    }

    private static double height(int id) {
        Entity e = ent(id);
        return e == null ? 1.8 : e.getBbHeight();
    }

    /** Direcao "para frente" de um personagem na arena (jogador olha o chefe; chefe olha o grupo). */
    private static Vec3 forward(int id) {
        EncClient.State s = EncClient.state();
        if (s == null) return new Vec3(0, 0, 1);
        return id == s.bossId ? s.dir(0, 0, 1) : s.dir(0, 0, -1);
    }

    private static Vec3 groupChest(float partial) {
        EncClient.State s = EncClient.state();
        if (s == null) return Vec3.ZERO;
        return EncCamera.group(s, partial).add(0, 1.1, 0);
    }

    // ------------------------------------------------------------------ particulas

    private static void onStart(ClientLevel level, Fx f) {
        RandomSource r = RandomSource.create(f.seed);
        Vec3 c = chest(f.src, f.srcSnap, 0);
        if (c == null) return;
        switch (f.kind) {
            case "gut_dent" -> com.dmzkicontrol.client.body.BodyDent.hit(ent(f.src), f.size, f.dur);
            case "grab" -> com.dmzkicontrol.client.body.BossPose.grab(ent(f.src), ent(f.dst), f.dur);
            case "lose_hand_r", "lose_hand_l" -> {
                // a mao arrancada (o Androide 19 sem os absorvedores): o antebraco some e solta faisca e oleo
                boolean right = f.kind.endsWith("_r");
                Entity be = ent(f.src);
                Vec3 h = be == null ? null : com.dmzkicontrol.client.body.Hands.hand(be, right);
                Vec3 at = h != null ? h : c;
                com.dmzkicontrol.client.body.Maim.cut(be, right ? "right_forearm" : "left_forearm");
                for (int i = 0; i < 14; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, r.nextGaussian() * 0.35, r.nextGaussian() * 0.35 + 0.1, r.nextGaussian() * 0.35);
                for (int i = 0; i < 6; i++) level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, r.nextGaussian() * 0.05, 0.04, r.nextGaussian() * 0.05);
            }
            case "afterimage" -> {
                // zanzoken limpo: so as faixas desenhadas e duas faiscas; nuvem e clarao do Minecraft sujavam a tela
                for (int i = 0; i < 2; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, r.nextGaussian() * 0.2, r.nextGaussian() * 0.2, r.nextGaussian() * 0.2);
            }
            case "burst" -> {
                level.addParticle(f.size > 1 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, c.x, c.y, c.z, 0, 0, 0);
                for (int i = 0; i < 6; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, r.nextGaussian() * 0.5, r.nextGaussian() * 0.5, r.nextGaussian() * 0.5);
            }
            case "spirit" -> {
                EncClient.State st = EncClient.state();
                if (st != null) {
                    int role = 0;
                    for (int i = 0; i < st.n(); i++) if (st.players[i] == f.src) role = i;
                    EncSpirit.show(st, role, f.dur);
                }
                level.addParticle(ParticleTypes.FLASH, c.x, c.y, c.z, 0, 0, 0);
                for (int i = 0; i < 24; i++) level.addParticle(ParticleTypes.END_ROD, c.x + r.nextGaussian() * 0.6, c.y + r.nextGaussian(), c.z + r.nextGaussian() * 0.6, 0, 0.03, 0);
            }
            case "genki_win", "hakai_win" -> {
                level.addParticle(ParticleTypes.FLASH, c.x, c.y, c.z, 0, 0, 0);
                level.addParticle(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 0, 0, 0);
                for (int i = 0; i < 40; i++) level.addParticle(ParticleTypes.END_ROD, c.x, c.y, c.z, r.nextGaussian() * 0.7, r.nextGaussian() * 0.7, r.nextGaussian() * 0.7);
            }
            case "disintegrate" -> {
                for (int i = 0; i < 40; i++) level.addParticle(ParticleTypes.END_ROD, c.x, c.y, c.z, r.nextGaussian() * 0.5, r.nextGaussian() * 0.5, r.nextGaussian() * 0.5);
            }
            case "impact_star" -> {
                // o estouro e desenhado (estrela, onda e faiscas); aqui so umas lascas que voam
                for (int i = 0; i < 5; i++) level.addParticle(ParticleTypes.CRIT, c.x, c.y, c.z, r.nextGaussian() * 0.7, r.nextGaussian() * 0.7, r.nextGaussian() * 0.7);
            }
            case "hit_spark", "deflect_spark" -> {
                for (int i = 0; i < 4; i++) level.addParticle(ParticleTypes.CRIT, c.x, c.y, c.z, r.nextGaussian() * 0.5, r.nextGaussian() * 0.5, r.nextGaussian() * 0.5);
            }
            case "cut" -> {
                for (int i = 0; i < 10; i++) level.addParticle(ParticleTypes.CRIT, c.x, c.y, c.z, r.nextGaussian() * 0.4, r.nextGaussian() * 0.4, r.nextGaussian() * 0.4);
            }
            case "crater" -> crater(level, feet(f.src, f.srcSnap, 0), f.size, r);
            case "aura_burst", "power_burst" -> {
                level.addParticle(ParticleTypes.FLASH, c.x, c.y, c.z, 0, 0, 0);
                for (int i = 0; i < 40; i++) level.addParticle(ParticleTypes.END_ROD, c.x, c.y - 0.6, c.z, r.nextGaussian() * 0.35, r.nextDouble() * 0.6, r.nextGaussian() * 0.35);
                crater(level, feet(f.src, f.srcSnap, 0), 0.6f, r);
            }
            case "blast_behind" -> {
                Vec3 p = missPoint(f, 0);
                if (p != null) level.addParticle(ParticleTypes.EXPLOSION, p.x, p.y, p.z, 0, 0, 0);
            }
            default -> {}
        }
    }

    private static void crater(ClientLevel level, Vec3 at, float size, RandomSource r) {
        if (at == null) return;
        BlockPos.MutableBlockPos m = BlockPos.containing(at).mutable();
        BlockState ground = null;
        for (int i = 0; i < 8 && ground == null; i++) {
            BlockState st = level.getBlockState(m);
            if (!st.isAir()) ground = st;
            else m.move(0, -1, 0);
        }
        double gy = m.getY() + 1.0;
        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, at.x, gy, at.z, 0, 0, 0);
        ParticleOptions dust = ground != null ? new BlockParticleOption(ParticleTypes.BLOCK, ground) : ParticleTypes.CLOUD;
        int n = (int) (60 * size);
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, sp = 0.3 + r.nextDouble() * 0.6 * size;
            level.addParticle(dust, at.x, gy + 0.1, at.z, Math.cos(a) * sp, 0.2 + r.nextDouble() * 0.6, Math.sin(a) * sp);
        }
        for (int i = 0; i < n / 2; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x + Math.cos(a) * 2 * size, gy, at.z + Math.sin(a) * 2 * size, 0, 0.03, 0);
        }
    }

    public static void tick(EncClient.State s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ClientLevel level = mc.level;
        double now = level.getGameTime();
        FX.removeIf(f -> now - f.start > f.dur + 30);
        RandomSource r = level.random;
        for (Fx f : FX) {
            double age = now - f.start;
            if (age > f.dur) continue;
            Vec3 c = chest(f.src, f.srcSnap, 0);
            if (c == null) continue;
            switch (f.kind) {
                case "rage" -> {
                    if (r.nextInt(2) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, c.x + r.nextGaussian() * 0.5, c.y + r.nextGaussian() * 0.7, c.z + r.nextGaussian() * 0.5, 0, 0.1, 0);
                    Vec3 ft = feet(f.src, f.srcSnap, 0);
                    level.addParticle(ParticleTypes.CLOUD, ft.x + r.nextGaussian(), ft.y, ft.z + r.nextGaussian(), 0, 0.05, 0);
                }
                case "charge" -> {
                    Vec3 ft = feet(f.src, f.srcSnap, 0);
                    level.addParticle(ParticleTypes.END_ROD, ft.x + r.nextGaussian() * 0.5, ft.y + r.nextDouble() * 0.5, ft.z + r.nextGaussian() * 0.5, 0, 0.15 + r.nextDouble() * 0.1, 0);
                    if (age % 4 == 0) level.addParticle(ParticleTypes.CLOUD, ft.x + r.nextGaussian() * 1.5, ft.y, ft.z + r.nextGaussian() * 1.5, 0, 0.02, 0);
                }
                case "kame_charge", "boss_charge" -> {
                    if (r.nextInt(3) == 0) {
                        Vec3 p = ballPos(f, 0);
                        double a = r.nextDouble() * Math.PI * 2, b = r.nextDouble() * Math.PI;
                        Vec3 o = new Vec3(Math.sin(b) * Math.cos(a), Math.cos(b), Math.sin(b) * Math.sin(a)).scale(1.2);
                        level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.x + o.x, p.y + o.y, p.z + o.z, -o.x * 0.15, -o.y * 0.15, -o.z * 0.15);
                    }
                }
                case "clash" -> {
                    Vec3 p = clashPoint(s, 0);
                    // Makankosappo: a espiral girando em volta do raio fino
                    for (int i = 0; i < s.n(); i++) {
                        Entity pe = s.player(i);
                        if (pe != null && EncTech.of(pe).spiral()) spiral(level, hands(pe, p, 0), p, age, EncTech.of(pe).col()[2]);
                    }
                    if (r.nextInt(2) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, r.nextGaussian() * 0.6, r.nextGaussian() * 0.6, r.nextGaussian() * 0.6);
                    if (age % 9 == 0) level.addParticle(ParticleTypes.FLASH, p.x, p.y, p.z, 0, 0, 0);
                    if (age % 3 == 0) level.addParticle(ParticleTypes.CLOUD, p.x, p.y - 2.5, p.z, r.nextGaussian() * 0.3, 0.1, r.nextGaussian() * 0.3);
                }
                case "beam_win" -> {
                    Vec3 b = chest(f.src, f.srcSnap, 0);
                    if (age % 5 == 0) level.addParticle(ParticleTypes.EXPLOSION, b.x + r.nextGaussian(), b.y + r.nextGaussian(), b.z + r.nextGaussian(), 0, 0, 0);
                }
                case "beam_lose" -> {
                    if (age % 5 == 0) {
                        Vec3 g = groupChest(0);
                        level.addParticle(ParticleTypes.EXPLOSION, g.x + r.nextGaussian() * 2, g.y + r.nextGaussian(), g.z + r.nextGaussian() * 2, 0, 0, 0);
                    }
                }
                case "genki", "genki_clash" -> {
                    if (r.nextInt(2) == 0) {
                        Vec3 p = genkiPos(f, s, 0, age / f.dur);
                        double rad = genkiRad(f, age / f.dur);
                        Vec3 o = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(rad * 1.05);
                        level.addParticle(ParticleTypes.END_ROD, p.x + o.x, p.y + o.y, p.z + o.z, o.x * 0.03, o.y * 0.03, o.z * 0.03);
                    }
                    if (f.kind.equals("genki_clash") && age % 4 == 0) {
                        Vec3 p = genkiPos(f, s, 0, 0);
                        level.addParticle(ParticleTypes.CLOUD, p.x + r.nextGaussian() * 2, p.y - 3, p.z + r.nextGaussian() * 2, 0, -0.05, 0);
                    }
                }
                case "hakai", "hakai_clash" -> {
                    if (r.nextInt(2) == 0) {
                        Vec3 p = hakaiPos(f, s, 0, age / f.dur);
                        double rad = hakaiRad(f, age / f.dur);
                        Vec3 o = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(rad);
                        if (deathBall(s))
                            level.addParticle(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.75f, 0.05f, 0.15f), 2.2f),
                                    p.x + o.x, p.y + o.y, p.z + o.z, o.x * 0.03, o.y * 0.03, o.z * 0.03);
                        else level.addParticle(ParticleTypes.FLAME, p.x + o.x, p.y + o.y, p.z + o.z, o.x * 0.02, o.y * 0.02, o.z * 0.02);
                    }
                }
                case "fist_clash" -> {
                    Vec3 p = clashPoint(s, 0);
                    if (age % 9 == 0) level.addParticle(ParticleTypes.FLASH, p.x, p.y, p.z, 0, 0, 0);
                    if (r.nextInt(2) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, r.nextGaussian() * 0.8, r.nextGaussian() * 0.8, r.nextGaussian() * 0.8);
                    if (age % 3 == 0) level.addParticle(ParticleTypes.CLOUD, p.x + r.nextGaussian() * 3, p.y - 3, p.z + r.nextGaussian() * 3, r.nextGaussian() * 0.4, 0.05, r.nextGaussian() * 0.4);
                }
                case "sky_explosion" -> {
                    if (age % 6 == 0) {
                        Vec3 p = skyPoint(f, 0);
                        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, p.x + r.nextGaussian() * 3, p.y + r.nextGaussian() * 2, p.z + r.nextGaussian() * 3, 0, 0, 0);
                    }
                }
                default -> {}
            }
        }
    }

    // ------------------------------------------------------------------ desenho

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || FX.isEmpty()) return;
        EncClient.State s = EncClient.state();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || s == null) return;
        float partial = event.getPartialTick();
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        Matrix4f m = ps.last().pose();
        Vector3f[] cb = com.dmzkicontrol.client.encounter.EncCamera.basis(camera);
        Vector3f lv = cb[0], uv = cb[1];
        Vec3 L = new Vec3(lv.x(), lv.y(), lv.z()), U = new Vec3(uv.x(), uv.y(), uv.z());
        double now = mc.level.getGameTime() + partial;
        // partes escuras (o rasgo na dimensao) primeiro, com mistura normal: brilho aditivo nao desenha preto
        boolean dark = false;
        for (Fx f : FX) if (f.kind.equals("rift")) dark = true;
        if (dark) {
            R rd = new R(bs.getBuffer(RenderType.debugQuads()), m, cam, L, U);
            for (Fx f : FX) if (f.kind.equals("rift")) riftDark(rd, f, s, now);
            bs.endBatch(RenderType.debugQuads());
        }
        VertexConsumer vc = bs.getBuffer(RenderType.lightning());
        R r = new R(vc, m, cam, L, U);
        for (Fx f : FX) {
            double age = now - f.start;
            if (age < 0 || age > f.dur + 2) continue;
            double u = Mth.clamp(age / f.dur, 0, 1);
            float fade = (float) Math.min(1, Math.min(age / 2.0, (f.dur + 2 - age) / 4.0));
            Vec3 c = chest(f.src, f.srcSnap, partial);
            if (c == null) continue;
            float sz = f.size;
            // ataques de ki que o proprio DMZ desenha (bola, disco, laser, explosao): aqui nao desenha de novo
            if (EncBeams.projOk() && DMZ_DRAWN.contains(f.kind)) continue;
            switch (f.kind) {
                case "kienzan_charge" -> {
                    Vec3 p = feet(f.src, f.srcSnap, partial).add(0, height(f.src) * 1.12 + 0.5 * sz, 0);
                    double rad = 0.9 * sz * Math.min(1, u * 2.5);
                    kienzan(r, p, rad, now, fade);
                }
                case "kienzan", "kienzan_low" -> {
                    Vec3 from = feet(f.src, f.srcSnap, partial).add(0, height(f.src) * 1.12, 0);
                    Vec3 to = f.kind.equals("kienzan_low") ? feet(f.dst, f.dstSnap, partial).add(0, 0.35, 0) : chest(f.dst, f.dstSnap, partial);
                    if (to == null) continue;
                    double k = age / f.dur;
                    Vec3 dir = to.subtract(from);
                    Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize();
                    Vec3 p = k <= 1 ? from.lerp(to, k).add(side.scale(Math.sin(k * Math.PI) * 1.6)) : to.add(dir.normalize().scale((k - 1) * 14));
                    kienzan(r, p, 0.7 * sz, now, (float) Math.min(1, (f.dur * 1.4 - age) / 4.0));
                }
                case "kienzan_return" -> {
                    Vec3 from = groupChest(partial).add(0, 1.2, 0), to = c;
                    kienzan(r, from.lerp(to, u), 0.8 * sz, now, fade);
                }
                case "deathbeam" -> {
                    Vec3 to = chest(f.dst, f.dstSnap, partial);
                    if (to == null) continue;
                    Vec3 from = c.add(forward(f.src).scale(0.6));
                    float a = fade * (float) (0.8 + 0.2 * Math.sin(now * 3));
                    beam(r, from, to, 0.09 * sz, new float[]{1f, 0.35f, 0.9f}, a * 0.7f);
                    beam(r, from, to, 0.035 * sz, new float[]{1f, 0.9f, 1f}, a);
                    glow(r, from, 0.25, new float[]{1f, 0.4f, 0.95f}, a);
                }
                case "makanko", "boss_laser" -> {
                    Vec3 to = chest(f.dst, f.dstSnap, partial);
                    if (to == null) continue;
                    Vec3 from = f.kind.equals("makanko") ? head(f.src, f.srcSnap, partial) : c.add(forward(f.src).scale(0.6));
                    int[] col = f.kind.equals("makanko") ? EncBeams.MAKANKO : bossBeam(s);
                    float[] cc = {((col[1] >> 16) & 255) / 255f, ((col[1] >> 8) & 255) / 255f, (col[1] & 255) / 255f};
                    float a = fade * (float) (0.8 + 0.2 * Math.sin(now * 3));
                    beam(r, from, to, 0.11 * sz, cc, a * 0.7f);
                    beam(r, from, to, 0.04 * sz, new float[]{1f, 1f, 0.9f}, a);
                }
                case "makanko_charge" -> glow(r, head(f.src, f.srcSnap, partial), (0.12 + 0.25 * u) * sz, new float[]{1f, 0.85f, 0.3f}, fade);
                case "finger_glow" -> glow(r, c.add(forward(f.src).scale(0.6)), 0.12 + 0.05 * Math.sin(now * 2), new float[]{1f, 0.4f, 0.9f}, fade);
                case "kiblast" -> {
                    Vec3[] bp = blastPath(f, c, age, partial);
                    if (bp == null) continue;
                    Vec3 p = bp[0], dir = bp[1];
                    float a = (float) Math.min(1, (f.dur * 1.4 - age) / 3.0);
                    float[] kc = f.src == s.bossId ? bossColor(s) : rgb(EncTech.blast(ent(f.src)).col()[1]);
                    glow(r, p, 0.45 * sz, kc, a);
                    glow(r, p, 0.22 * sz, new float[]{1f, 1f, 0.9f}, a);
                    streak(r, p, p.subtract(dir.normalize().scale(1.8)), 0.25 * sz, kc, a * 0.6f, 0f);
                }
                case "ki_rain" -> {
                    // chuva de rajadas caindo do ceu em cima do alvo (Ataque de Extincao Humana)
                    Vec3 to = rainTarget(f, partial, age / f.travel);
                    if (to == null) continue;
                    RandomSource rr = RandomSource.create(f.seed);
                    float[] kc = bossColor(s);
                    for (int i = 0; i < 5; i++) {
                        double ut = age / f.travel, delay = i * 0.12, k = (ut - delay) / 0.6;
                        if (k < 0 || k > 1.6) continue;
                        Vec3 off = new Vec3((rr.nextDouble() - 0.5) * 2.4, 0, (rr.nextDouble() - 0.5) * 2.4);
                        Vec3 from = to.add(off.scale(3)).add(0, 14, 0), hit = to.add(off);
                        Vec3 p = k <= 1 ? from.lerp(hit, k) : hit.add(hit.subtract(from).normalize().scale((k - 1) * 9));
                        float a = (float) Math.min(1, (1.6 - k) * 4);
                        glow(r, p, 0.42 * sz, kc, a);
                        glow(r, p, 0.2 * sz, new float[]{1f, 0.95f, 1f}, a);
                        streak(r, p, p.add(from.subtract(hit).normalize().scale(2.4)), 0.22 * sz, kc, a * 0.6f, 0f);
                    }
                }
                case "burst" -> {
                    double rad = (0.5 + 1.6 * easeOut(u)) * sz;
                    glow(r, c, rad, new float[]{1f, 0.9f, 0.6f}, fade * (float) (1 - u));
                    glow(r, c, rad * 0.5, new float[]{1f, 1f, 1f}, fade * (float) (1 - u));
                }
                case "blast_behind" -> {
                    Vec3 p = missPoint(f, partial);
                    if (p == null) continue;
                    double rad = (0.4 + 1.4 * easeOut(u)) * sz;
                    glow(r, p, rad, new float[]{1f, 0.8f, 0.4f}, (float) (1 - u));
                }
                case "spirit" -> {
                    Entity sp = EncSpirit.puppet();
                    if (sp != null) {
                        Vec3 sc = sp.getPosition(partial).add(0, sp.getBbHeight() * 0.55, 0);
                        float pulse = (float) (0.8 + 0.2 * Math.sin(now * 0.9));
                        glow(r, sc, 1.5 * pulse, new float[]{1f, 0.85f, 0.35f}, fade * 0.45f);
                        glow(r, sc, 0.8, new float[]{1f, 1f, 0.85f}, fade * 0.35f);
                    }
                }
                case "disintegrate" -> {
                    // o chefe some dentro do feixe: brilho que cresce e, no fim, o corpo apaga
                    glow(r, c, (1.2 + 4 * easeOut(u)) * sz, new float[]{0.85f, 0.95f, 1f}, fade * 0.8f);
                    glow(r, c, (0.6 + 2 * easeOut(u)) * sz, new float[]{1f, 1f, 1f}, fade);
                    Entity be = Minecraft.getInstance().level.getEntity(f.src);
                    // some ate o fim da cena (EncProps devolve no fim, na interrupcao ou se a cena nao matar)
                    if (be != null && u > 0.55 && !be.isInvisible()) EncProps.vanish(be, 4000);
                }
                case "impact_star" -> {
                    // estouro de anime: clarao branco no contato, estrela que abre rapido e some, onda virada para
                    // a camera e faiscas retas saindo do ponto do golpe
                    double pop = u < 0.2 ? 0.55 + 0.75 * easeOut(u / 0.2) : 1.3 - 0.2 * (u - 0.2);
                    float a = (float) (u < 0.35 ? 1 : Math.max(0, 1 - (u - 0.35) / 0.45));
                    Vec3 p = c.add(forward(f.src).scale(0.45));
                    if (age < 2.5) glow(r, p, (0.9 + 0.5 * age) * sz, new float[]{1f, 1f, 1f}, (float) (1 - age / 2.5));
                    spiky(r, p, 0.95 * pop * sz, new float[]{1f, 0.35f, 0.12f}, a * 0.85f, f.seed, 11);
                    spiky(r, p, 0.6 * pop * sz, new float[]{1f, 0.85f, 0.35f}, a, f.seed + 7, 9);
                    glow(r, p, 0.3 * pop * sz, new float[]{1f, 1f, 0.95f}, a);
                    ring(r, p, (0.4 + 1.9 * easeOut(Math.min(1, u * 1.6))) * sz, 0.07 * sz, new float[]{1f, 0.95f, 0.85f}, (float) Math.max(0, 1 - u * 1.6), r.cam.subtract(p));
                    sparks(r, p, sz, u, f.seed);
                }
                case "hit_spark", "deflect_spark" -> {
                    float[] col = f.kind.equals("hit_spark") ? new float[]{1f, 0.95f, 0.7f} : new float[]{1f, 0.5f, 0.95f};
                    star(r, c.add(forward(f.src).scale(f.kind.equals("hit_spark") ? 0.3 : 0.5)), 0.9 * (0.5 + u), col, (float) (1 - u), f.seed);
                    if (f.kind.equals("deflect_spark")) {
                        Vec3 out = c.add(0, 25, 0).add(forward(f.src).scale(-6));
                        beam(r, c, c.lerp(out, Math.min(1, u * 2)), 0.05, new float[]{1f, 0.4f, 0.9f}, (float) (1 - u));
                    }
                }
                case "cut" -> {
                    Vec3 a0 = c.add(L.scale(0.7)).add(U.scale(0.5)), a1 = c.subtract(L.scale(0.7)).subtract(U.scale(0.5));
                    streak(r, a0, a1, 0.05, new float[]{1f, 0.2f, 0.2f}, (float) (1 - u), (float) (1 - u));
                }
                case "afterimage" -> {
                    Vec3 base = f.srcSnap;
                    double h = height(f.src);
                    for (int i = 0; i < 9; i++) {
                        double y = base.y + h * (i + 0.5) / 9.0;
                        Vec3 a0 = new Vec3(base.x, y, base.z).add(L.scale(0.35)), a1 = new Vec3(base.x, y, base.z).subtract(L.scale(0.35));
                        streak(r, a0, a1, 0.06, new float[]{0.85f, 0.9f, 1f}, (float) (1 - u) * 0.8f, (float) (1 - u) * 0.8f);
                    }
                }
                case "telekinesis" -> {
                    Vec3 hand = c.add(0, 0.6, 0).add(forward(f.src).scale(0.5));
                    glow(r, hand, 0.3 + 0.08 * Math.sin(now * 2.2), new float[]{0.8f, 0.3f, 1f}, fade);
                    ring(r, hand, 0.5 + 0.4 * ((now * 0.15) % 1), 0.06, new float[]{0.8f, 0.4f, 1f}, fade * 0.8f, forward(f.src));
                }
                case "sky_explosion" -> {
                    Vec3 p = skyPoint(f, partial);
                    double rad = (2 + 9 * easeOut(Math.min(1, u * 1.6))) * sz;
                    glow(r, p, rad, new float[]{1f, 0.85f, 0.5f}, fade * (float) (1 - u * 0.7));
                    glow(r, p, rad * 0.55, new float[]{1f, 1f, 0.95f}, fade * (float) (1 - u));
                    ring(r, p, rad * 1.3, rad * 0.12, new float[]{1f, 0.9f, 0.7f}, fade * (float) (1 - u), new Vec3(0, 1, 0));
                }
                case "rage" -> {
                    // furia: chamas da aura balancando e faiscas eletricas rente ao corpo
                    Vec3 ft = feet(f.src, f.srcSnap, partial).subtract(r.cam);
                    double h = height(f.src);
                    float[] col = auraOf(f.src, new float[]{1f, 0.85f, 0.3f});
                    // a aura do proprio DMZ no lutador
                    com.dmzkicontrol.client.DmzAura.hold(Minecraft.getInstance().level.getEntity(f.src), 3);
                }
                case "charge" -> {
                    // carregando ki: aura calma subindo e um anel leve no chao
                    Vec3 ft = feet(f.src, f.srcSnap, partial);
                    double h = height(f.src);
                    float[] col = auraOf(f.src, new float[]{0.85f, 0.93f, 1f});
                    com.dmzkicontrol.client.DmzAura.hold(Minecraft.getInstance().level.getEntity(f.src), 3);
                    double rr = (now * 0.06) % 1;
                    ring(r, ft.add(0, 0.05, 0), 0.8 + 1.6 * rr, 0.05, col, fade * 0.45f * (float) (1 - rr), new Vec3(0, 1, 0));
                }
                case "kame_charge", "boss_charge" -> {
                    Vec3 p = ballPos(f, partial);
                    double grow = Math.min(1, u * 1.8);
                    double rad = (0.18 + 0.32 * grow) * sz * (1 + 0.08 * Math.sin(now * 4));
                    float[] col = f.kind.equals("boss_charge") ? new float[]{0.95f, 0.3f, 0.6f} : chargeColor(f.src);
                    glow(r, p, rad * 2.2, col, fade * 0.6f);
                    glow(r, p, rad, new float[]{0.9f, 0.97f, 1f}, fade);
                }
                case "clash" -> clash(r, s, partial, now, fade);
                case "beam_win" -> {
                    Vec3 from = groupChest(partial);
                    Vec3 dir = c.subtract(from).normalize();
                    Vec3 to = c.add(dir.scale(30));
                    double w = 1.1 * (1 + 0.1 * Math.sin(now * 3));
                    if (!EncBeams.available()) {
                        beam(r, from, to, w, new float[]{0.35f, 0.75f, 1f}, fade * 0.6f);
                        beam(r, from, to, w * 0.45, new float[]{0.9f, 0.97f, 1f}, fade);
                    }
                    glow(r, c, 2.5 + 3 * easeOut(u), new float[]{0.7f, 0.9f, 1f}, fade * 0.6f);
                }
                case "beam_lose" -> {
                    Vec3 g = groupChest(partial);
                    Vec3 dir = g.subtract(c).normalize();
                    Vec3 to = g.add(dir.scale(25));
                    float[] col = bossColor(s);
                    if (!EncBeams.available()) {
                        beam(r, c, to, 1.4, col, fade * 0.6f);
                        beam(r, c, to, 0.6, new float[]{1f, 0.95f, 1f}, fade);
                    }
                }
                case "speedlines" -> speedlines(r, s, partial, now, fade);
                case "shockwave" -> {
                    double rad = 0.5 + 5 * easeOut(u);
                    ring(r, c, rad, 0.35, new float[]{1f, 1f, 1f}, (float) (1 - u), new Vec3(0, 1, 0));
                    ring(r, c, rad * 0.8, 0.2, new float[]{1f, 0.9f, 0.6f}, (float) (1 - u), s.dir(0, 0, 1));
                }
                case "crater" -> {
                    Vec3 ft = feet(f.src, f.srcSnap, partial);
                    double rad = (1 + 5 * easeOut(u)) * sz;
                    ring(r, ft.add(0, 0.1, 0), rad, 0.5 * sz, new float[]{1f, 0.9f, 0.7f}, (float) (1 - u), new Vec3(0, 1, 0));
                }
                case "aura_burst", "power_burst" -> {
                    // explosao de poder: luz subindo macia, a aura estourando grande e voltando ao tamanho normal,
                    // onda no chao e um clarao curto no peito
                    Vec3 ft = feet(f.src, f.srcSnap, partial);
                    double h = height(f.src);
                    float[] col = auraOf(f.src, f.kind.equals("aura_burst") ? new float[]{1f, 0.88f, 0.35f} : new float[]{0.6f, 0.85f, 1f});
                    float k = (float) (1 - u);
                    com.dmzkicontrol.client.DmzAura.hold(Minecraft.getInstance().level.getEntity(f.src), 3);
                    ring(r, ft.add(0, 0.08, 0), 0.5 + 5.5 * easeOut(u), 0.18 * (1 - u) + 0.04, col, k * 0.8f, new Vec3(0, 1, 0));
                    ring(r, ft.add(0, 0.08, 0), 0.3 + 4 * easeOut(u), 0.03, new float[]{1f, 1f, 1f}, k, new Vec3(0, 1, 0));
                    if (u < 0.3) glow(r, c, 0.8 + 2 * u, new float[]{1f, 1f, 1f}, (float) (1 - u / 0.3));
                }
                case "genki", "genki_clash", "genki_win" -> {
                    Vec3 p = genkiPos(f, s, partial, u);
                    double rad = genkiRad(f, u);
                    float a = f.kind.equals("genki_win") ? (float) (1 - Math.max(0, u - 0.55) / 0.45) * fade : fade;
                    // halo macio por fora (o corpo da esfera e o modelo do DMZ; sem ele, desenha a nossa)
                    if (!EncBeams.available()) {
                        glow(r, p, rad * 1.7, new float[]{0.55f, 0.9f, 1f}, a * 0.32f);
                        glow(r, p, rad, new float[]{0.75f, 0.97f, 1f}, a * 0.9f);
                        glow(r, p, rad * 0.6, new float[]{1f, 1f, 1f}, a);
                    }
                    if (f.kind.equals("genki")) {
                        // energia de todos os seres vindo de longe ate a esfera
                        RandomSource rr = RandomSource.create(f.seed);
                        for (int i = 0; i < 22; i++) {
                            double th = rr.nextDouble() * Math.PI * 2, ph = 0.2 + rr.nextDouble() * 1.1;
                            Vec3 dir = new Vec3(Math.cos(th) * Math.cos(ph), -Math.sin(ph) * 0.4 + 0.2, Math.sin(th) * Math.cos(ph)).normalize();
                            double k = (now * (0.05 + rr.nextDouble() * 0.03) + rr.nextDouble()) % 1.0;
                            Vec3 head = p.add(dir.scale(rad + (1 - k) * 16)), tail = head.add(dir.scale(2.2));
                            float al = (float) (Math.sin(Math.PI * k)) * a * 0.75f;
                            streak(r, head, tail, 0.07, new float[]{0.7f, 0.95f, 1f}, al, 0f);
                        }
                    } else if (f.kind.equals("genki_clash")) {
                        Entity b = s.boss();
                        if (b != null) {
                            // o Boo segurando a esfera com as maos, ki rosa estalando no contato
                            Vec3 hb = hands(b, p, partial);
                            glow(r, hb, 0.9 + 0.15 * Math.sin(now * 3), bossColor(s), a * 0.7f);
                            bolts(r, p.subtract(0, rad, 0), rad * 2, now, f.seed, new float[]{0.85f, 0.95f, 1f}, a * 0.7f);
                        }
                    } else if (u > 0.4) {
                        double k = (u - 0.4) / 0.6;
                        glow(r, p, rad * (1.2 + 2.5 * easeOut(k)), new float[]{1f, 1f, 1f}, a * (float) (1 - k));
                        ring(r, p, rad * (1.4 + 4 * easeOut(k)), 0.4, new float[]{0.7f, 0.95f, 1f}, a * (float) (1 - k), new Vec3(0, 1, 0));
                    }
                }
                case "hakai", "hakai_clash", "hakai_win" -> {
                    Vec3 p = hakaiPos(f, s, partial, u);
                    double rad = hakaiRad(f, u);
                    float a = f.kind.equals("hakai_win") ? (float) (1 - Math.max(0, u - 0.5) / 0.5) * fade : fade;
                    if (!EncBeams.available()) {
                        glow(r, p, rad * 1.8, new float[]{1f, 0.55f, 0.2f}, a * 0.35f);
                        glow(r, p, rad, new float[]{1f, 0.72f, 0.3f}, a * 0.9f);
                        glow(r, p, rad * 0.55, new float[]{1f, 0.97f, 0.85f}, a);
                    }
                    // estalos vermelhos correndo pela superficie (na Esfera da Morte sempre, carmim, por cima do shader)
                    if (deathBall(s) && !f.kind.equals("hakai_win"))
                        bolts(r, p.subtract(0, rad * 0.9, 0), rad * 1.9, now, f.seed, new float[]{0.85f, 0.08f, 0.2f}, a * 0.7f);
                    else if (!EncBeams.available()) bolts(r, p.subtract(0, rad * 0.9, 0), rad * 1.8, now, f.seed, new float[]{1f, 0.35f, 0.2f}, a * 0.8f);
                    if (f.kind.equals("hakai_win") && u > 0.35) {
                        double k = (u - 0.35) / 0.65;
                        glow(r, p, rad * (1.5 + 4 * easeOut(k)), new float[]{1f, 0.9f, 0.7f}, a * (float) (1 - k));
                        ring(r, p, rad * (1.6 + 6 * easeOut(k)), 0.6, new float[]{1f, 0.6f, 0.25f}, a * (float) (1 - k), new Vec3(0, 1, 0));
                    }
                }
                case "fist_clash" -> {
                    // choque de punhos entre deuses: ondas de choque em pulsos, raios roxos e dourados
                    Vec3 p = clashPoint(s, partial);
                    Vec3 axis = s.dir(0, 0, 1);
                    float flick = (float) (0.85 + 0.15 * Math.sin(now * 4.3));
                    glow(r, p, (1.2 + 0.25 * Math.sin(now * 2.1)) * sz, new float[]{1f, 0.95f, 0.85f}, fade * flick);
                    glow(r, p, 2.6 * sz, auraOf(s.player(0) == null ? -1 : s.player(0).getId(), new float[]{1f, 0.85f, 0.35f}), fade * 0.35f);
                    for (int i = 0; i < 3; i++) {
                        double k = ((now / 9.0) + i / 3.0) % 1.0;
                        ring(r, p, (0.6 + 7 * easeOut(k)) * sz, 0.35 * (1 - k) + 0.05, new float[]{1f, 1f, 1f}, fade * (float) (1 - k) * 0.8f, axis);
                    }
                    bolts(r, p.subtract(0, 1.6, 0), 3.2, now, f.seed, bossColor(s), fade * 0.8f);
                    bolts(r, p.subtract(0, 1.6, 0), 3.2, now + 1, f.seed + 3, new float[]{1f, 0.9f, 0.45f}, fade * 0.8f);
                }
                case "rift" -> riftGlow(r, f, s, now);
                case "gravity" -> {
                    // gravidade do planeta mudando (Babidi): riscos caindo pesados em volta do grupo
                    Vec3 g = EncCamera.group(s, partial);
                    RandomSource rr = RandomSource.create(f.seed);
                    for (int i = 0; i < 40; i++) {
                        double ang = rr.nextDouble() * Math.PI * 2, rad = 1.5 + rr.nextDouble() * 6;
                        double t = ((now * (0.05 + rr.nextDouble() * 0.04)) + rr.nextDouble()) % 1.0;
                        Vec3 top = g.add(Math.cos(ang) * rad, 7 - t * 9, Math.sin(ang) * rad);
                        streak(r, top, top.add(0, -1.6, 0), 0.04, new float[]{0.75f, 0.95f, 0.6f}, fade * 0.7f, 0f);
                    }
                }
                case "light_feed" -> {
                    // a luz do Super Saiyajin saindo de quem brilha e sendo engolida pela boca do chefe
                    Entity b = s.boss();
                    if (b == null) continue;
                    Vec3 mouth = b.getPosition(partial).add(0, b.getBbHeight() * 0.82, 0).add(s.dir(0, 0, 1).scale(b.getBbWidth() * 0.4));
                    for (int i = 0; i < s.n(); i++) {
                        Vec3 from = chest(s.player(i) == null ? -1 : s.player(i).getId(), null, partial);
                        if (from == null) continue;
                        Vec3 d = mouth.subtract(from);
                        for (int k = 0; k < 14; k++) {
                            double t = ((now * 0.09) + k / 14.0) % 1.0;
                            Vec3 side = new Vec3(-d.z, 0, d.x).normalize().scale(Math.sin(t * Math.PI * 3 + k) * 0.35 * (1 - t));
                            Vec3 q = from.add(d.scale(t)).add(side).add(0, Math.sin(t * Math.PI) * 0.6, 0);
                            glow(r, q, 0.22 * sz * (1 - 0.5 * t), new float[]{1f, 0.95f, 0.55f}, fade * 0.9f);
                        }
                        streak(r, from, mouth, 0.12 * sz, new float[]{1f, 0.9f, 0.5f}, fade * 0.35f, fade * 0.6f);
                    }
                    glow(r, mouth, 0.7 * sz, new float[]{1f, 1f, 0.8f}, fade * 0.8f);
                }
                case "supernova", "supernova_hold", "supernova_throw" -> {
                    // brilho em volta da Supernova (a esfera em si e a do DMZ, desenhada no outro passo)
                    Vec3 p = supernovaPos(f, s, partial, u);
                    double rad = supernovaRad(f, u);
                    float flick = (float) (0.8 + 0.2 * Math.sin(now * 1.9));
                    glow(r, p, rad * 2.1, new float[]{1f, 0.45f, 0.1f}, fade * 0.35f * flick);
                    bolts(r, p.subtract(0, rad * 0.9, 0), rad * 1.8, now, f.seed, new float[]{1f, 0.55f, 0.2f}, fade * 0.6f);
                    if (f.kind.equals("supernova_throw") && u > 0.7) {
                        double k = (u - 0.7) / 0.3;
                        glow(r, p, rad * (1.4 + 6 * easeOut(k)), new float[]{1f, 0.85f, 0.5f}, (float) (1 - k));
                        ring(r, p, rad * (1.6 + 9 * easeOut(k)), 0.8, new float[]{1f, 0.6f, 0.25f}, (float) (1 - k), new Vec3(0, 1, 0));
                    }
                }
                default -> {}
            }
        }
        bs.endBatch(RenderType.lightning());
    }

    // ------------------------------------------------------------------ rasgo na dimensao (grito do Super Boo)

    /** Quanto o rasgo esta aberto (0 a 1): racha fina, abre rapido, fica, e fecha no fim. */
    private static double riftOpen(Fx f, double now) {
        double u = Mth.clamp((now - f.start) / f.dur, 0, 1);
        double k = easeOut(Math.min(1, u / 0.3));
        if (u > 0.82) k *= Math.max(0, 1 - (u - 0.82) / 0.18);
        return k;
    }

    /** Contorno do rasgo no plano virado para o grupo, atras de onde o chefe estava. */
    private static Vec3[] riftShape(Fx f, EncClient.State s, double now, double k, double scale) {
        Vec3 c = s.world(0, s.phase.lift + 1.4, -3.4);
        Vec3 x = s.dir(1, 0, 0), y = new Vec3(0, 1, 0);
        RandomSource rr = RandomSource.create(f.seed);
        int n = 22;
        Vec3[] pts = new Vec3[n];
        double w = 1.35 * f.size * k * scale, h = 2.4 * f.size * (0.35 + 0.65 * k) * scale;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            // borda quebrada como vidro; treme um pouco com o grito
            double j = 0.72 + 0.5 * rr.nextDouble() + 0.04 * Math.sin(now * 1.7 + i * 2.3);
            double sx = Math.cos(a), sy = Math.sin(a);
            // mais fino no alto e embaixo (fenda), mais largo no meio
            pts[i] = c.add(x.scale(sx * w * j)).add(y.scale(sy * h * (0.9 + 0.2 * rr.nextDouble())));
        }
        return pts;
    }

    private static void riftDark(R r, Fx f, EncClient.State s, double now) {
        double age = now - f.start;
        if (age < 0 || age > f.dur + 2) return;
        double k = riftOpen(f, now);
        Vec3 c = s.world(0, s.phase.lift + 1.4, -3.4);
        float[] deep = {0.03f, 0.0f, 0.06f};
        Vec3[] pts = riftShape(f, s, now, k, 1);
        float a = (float) Math.min(1, age / 3.0) * 0.97f;
        if (k > 0.01) for (int i = 0; i < pts.length; i++) quad(r, c, c, pts[(i + 1) % pts.length], pts[i], deep, a, a, a, a);
        // rachaduras no branco da sala, saindo da borda em zigue-zague (crescem ate o rasgo abrir)
        RandomSource rr = RandomSource.create(f.seed + 11);
        Vec3 x = s.dir(1, 0, 0), y = new Vec3(0, 1, 0);
        double grow = Math.min(1, age / 18.0) * (k > 0.05 ? 1 : 0.6);
        double fade = (1 - Math.max(0, (age - f.dur * 0.82) / (f.dur * 0.18)));
        for (int i = 0; i < 9; i++) {
            double ang = (i + rr.nextDouble() * 0.7) * Math.PI * 2 / 9;
            Vec3 dir = x.scale(Math.cos(ang)).add(y.scale(Math.sin(ang) * 1.3));
            Vec3 p = c.add(dir.scale(Math.max(0.2, k) * 1.1 * f.size));
            double len = (1.6 + 2.8 * rr.nextDouble()) * f.size * grow;
            for (int seg = 0; seg < 4; seg++) {
                double turn = (rr.nextDouble() - 0.5) * 1.1;
                Vec3 d = x.scale(Math.cos(ang + turn)).add(y.scale(Math.sin(ang + turn) * 1.3)).normalize();
                Vec3 q = p.add(d.scale(len / 4));
                double wd = 0.07 * f.size * (1 - seg * 0.2);
                Vec3 side = d.cross(s.dir(0, 0, 1)).normalize().scale(wd);
                quad(r, p.add(side), p.subtract(side), q.subtract(side.scale(0.6)), q.add(side.scale(0.6)), deep, (float) (0.9 * fade), (float) (0.9 * fade), (float) (0.8 * fade), (float) (0.8 * fade));
                p = q;
            }
        }
        // ele entrou: some dentro do rasgo
        Entity be = s.boss();
        if (be != null && age > f.dur * 0.66) be.setInvisible(true);
    }

    private static void riftGlow(R r, Fx f, EncClient.State s, double now) {
        double age = now - f.start;
        if (age < 0 || age > f.dur + 2) return;
        double k = riftOpen(f, now);
        Vec3 c = s.world(0, s.phase.lift + 1.4, -3.4);
        // clarao no estalo da abertura
        if (age < 6) glow(r, c, (1.5 + age) * f.size, new float[]{1f, 1f, 1f}, (float) (1 - age / 6.0));
        if (k <= 0.01) return;
        Vec3[] in = riftShape(f, s, now, k, 1), out = riftShape(f, s, now, k, 1.18);
        float flick = (float) (0.75 + 0.25 * Math.sin(now * 2.7));
        float[] edge = {0.85f, 0.6f, 1f};
        for (int i = 0; i < in.length; i++) {
            int j = (i + 1) % in.length;
            quad(r, in[i], in[j], out[j], out[i], edge, flick, flick, 0f, 0f);
        }
        // fundo do rasgo: um brilho roxo bem fraco, como outra dimensao do outro lado
        glow(r, c, 0.9 * k * f.size, new float[]{0.45f, 0.15f, 0.7f}, (float) (0.35 * k));
    }

    /** Cor da aura de quem e jogador (a do DMZ, da forma atual); o resto usa a cor padrao do efeito. */
    private static float[] auraOf(int id, float[] fallback) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(id) instanceof net.minecraft.world.entity.player.Player p) {
            try {
                return com.dmzkicontrol.client.KiFx.rgb(com.dmzkicontrol.client.SealEffects.auraColor(p));
            } catch (Throwable ignored) {
            }
        }
        return fallback;
    }

    private static float[] bossColor(EncClient.State s) {
        int[] b = bossBeam(s);
        int c = b[1];
        return new float[]{((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f};
    }

    /** Cores do feixe do chefe (modelo do DMZ): Cell = Kamehameha; Freeza e Vegeta = roxo; Boo = rosa; Beerus = laranja. */
    private static final java.util.Set<String> DMZ_DRAWN = java.util.Set.of("kiblast", "ki_rain", "kienzan_charge", "kienzan",
            "kienzan_low", "kienzan_return", "deathbeam", "burst", "blast_behind", "sky_explosion", "makanko", "makanko_charge", "boss_laser");

    /** Cor do ki de cada chefe (rajadas, raios, carga e aura da cena). */
    static int[] bossBeam(EncClient.State s) {
        String id = s == null || s.script == null ? "" : s.script.id;
        if (id.startsWith("beerus")) return EncBeams.HAKAI;
        if (id.startsWith("broly") || id.startsWith("gas") || id.startsWith("cell_imperfect")) return EncBeams.GREEN;
        if (id.startsWith("jiren") || id.startsWith("dabura") || id.startsWith("gamma") || id.startsWith("cell_max")) return EncBeams.RED;
        if (id.startsWith("nappa") || id.startsWith("ozaru") || id.startsWith("a19") || id.startsWith("granolah") || id.startsWith("golden")) return EncBeams.GOLD;
        if (id.contains("buu") || id.startsWith("black") || id.startsWith("zamasu")) return EncBeams.PINK;
        if (id.startsWith("frieza") || id.startsWith("vegeta") || id.startsWith("raditz") || id.startsWith("ginyu")
                || id.startsWith("hit") || id.startsWith("moro")) return EncBeams.PURPLE;
        return EncBeams.KAME;
    }

    /** Esferas gigantes acima do chefe (Esfera da Morte, Power Impact, Gigantic Meteor): laranja, ou a cor dele. */
    static int[] bossBall(EncClient.State s) {
        String id = s == null || s.script == null ? "" : s.script.id;
        if (deathBall(s)) return EncBeams.DEATH_BALL;
        if (id.startsWith("beerus")) return EncBeams.HAKAI;
        return bossBeam(s);
    }

    /** A esfera grande e a Esfera da Morte do Freeza (nasce na ponta do dedo levantado, vermelha, com estalos carmim). */
    static boolean deathBall(EncClient.State s) {
        String id = s == null || s.script == null ? "" : s.script.id;
        return id.startsWith("frieza") || id.startsWith("golden");
    }

    /** Carga do jogador na cor da tecnica dele (borda); a do chefe na cor do chefe. */
    private static float[] chargeColor(int id) {
        EncClient.State s = EncClient.state();
        if (s != null && id == s.bossId) return bossColor(s);
        Entity e = ent(id);
        if (e instanceof net.minecraft.world.entity.player.Player) {
            int c = EncTech.of(e).col()[1];
            return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
        }
        return new float[]{0.35f, 0.7f, 1f};
    }

    /** Espiral do Makankosappo: duas linhas de faisca girando em volta do raio, andando para a frente. */
    private static void spiral(net.minecraft.client.multiplayer.ClientLevel level, Vec3 from, Vec3 to, double age, int rgb) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 0.5) return;
        Vec3 f = d.scale(1 / len);
        Vec3 up = Math.abs(f.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 a = f.cross(up).normalize(), b = f.cross(a).normalize();
        org.joml.Vector3f col = new org.joml.Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
        var dust = new net.minecraft.core.particles.DustParticleOptions(col, 0.7f);
        for (double x = 0; x < len; x += 0.35) {
            double ang = x * 2.4 - age * 0.9;
            for (int h = 0; h < 2; h++) {
                double t = ang + h * Math.PI;
                Vec3 q = from.add(f.scale(x)).add(a.scale(Math.cos(t) * 0.28)).add(b.scale(Math.sin(t) * 0.28));
                level.addParticle(dust, q.x, q.y, q.z, 0, 0, 0);
            }
        }
    }

    private static float[] rgb(int c) {
        return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
    }

    /** Quem esta empurrando no cabo de guerra agora: -1 (chefe) a 1 (grupo), suavizado. */
    private static double trendPr = -1, trendAt, trend;

    private static float clashTrend(float pr, double now) {
        if (trendPr < 0 || now - trendAt > 5 || now < trendAt) {
            trendPr = pr;
            trendAt = now;
            trend = 0;
            return 0;
        }
        double dt = now - trendAt;
        if (dt <= 0) return (float) trend;
        double v = (pr - trendPr) / dt * 25;
        trend += (Mth.clamp(v, -1, 1) - trend) * Math.min(1, dt / 4);
        trendPr = pr;
        trendAt = now;
        return (float) trend;
    }


    private static Vec3 ballPos(Fx f, float partial) {
        EncClient.State s = EncClient.state();
        Vec3 c = chest(f.src, f.srcSnap, partial);
        if (f.kind.equals("boss_charge")) return feet(f.src, f.srcSnap, partial).add(0, height(f.src) * 1.15 + 0.6, 0);
        if (s == null) return c;
        // maos em concha do lado do quadril (direita de quem segura): a mao de verdade, se der para ler
        boolean boss = f.src == s.bossId;
        Vec3 real = boss ? null : com.dmzkicontrol.client.body.Hands.between(ent(f.src));
        if (real != null) return real;
        Vec3 right = boss ? s.dir(-1, 0, 0) : s.dir(1, 0, 0);
        return c.add(0, -0.25, 0).add(right.scale(0.45)).add(forward(f.src).scale(-0.1));
    }

    /** Genki Dama: em cima do grupo (carregando), entre o grupo e o chefe (cabo de guerra) e dentro do chefe (vitoria). */
    private static Vec3 genkiPos(Fx f, EncClient.State s, float partial, double u) {
        Vec3 above = EncCamera.group(s, partial).add(0, 6.0 + 3.5 * f.size, 0).add(s.dir(0, 0, 0.6));
        Entity b = s.boss();
        Vec3 bc = b != null ? b.getPosition(partial).add(0, b.getBbHeight() * 0.7, 0) : s.world(0, s.phase.lift + 1.4, 0);
        Vec3 face = bc.add(s.dir(0, 0, 1).scale(3.0 * f.size + 0.4));
        switch (f.kind) {
            case "genki_clash" -> {
                double pr = Mth.clamp(s.progressShown, 0f, 1f);
                return above.lerp(face, 0.55 + 0.45 * pr);
            }
            case "genki_win" -> {
                return face.lerp(bc, easeOut(Math.min(1, u / 0.45)));
            }
            default -> {
                return above;
            }
        }
    }

    private static double genkiRad(Fx f, double u) {
        return switch (f.kind) {
            case "genki" -> (0.6 + 2.6 * easeOut(Math.min(1, u * 1.2))) * f.size;
            default -> 3.2 * f.size;
        };
    }

    static final int[] YELLOW_GOLD = {0xFFFDE8, 0xFFD54A, 0xFF9A00};

    /** Efeitos de tecnica do DMZ: corte de espada, estouro de impacto, onda de choque, grito de furia. */
    private static boolean dmzVfx(String kind, Entity src, int dur, float size) {
        Vec3 c = src == null ? null : src.position().add(0, src.getBbHeight() * 0.62, 0);
        if (c == null) return true;
        EncClient.State s = EncClient.state();
        Vec3 d = s == null ? new Vec3(0, 0, 1) : (s.bossId == src.getId() ? s.dir(0, 0, 1) : s.dir(0, 0, -1));
        try {
            switch (kind) {
                case "dmz_slash" -> com.dragonminez.client.render.effects.ClawSlashEffect.spawn(c.x, c.y, c.z, size, 0xEAF6FF, Math.max(6, dur), 3, true);
                case "dmz_impact" -> com.dragonminez.client.render.effects.ImpactBurstEffect.spawn(c.x, c.y, c.z, (float) d.x, (float) d.y, (float) d.z,
                        size, 0xFFFFFF, 0xFFC040, true, Math.max(6, dur));
                case "dmz_shockwave" -> com.dragonminez.client.render.effects.ShockwaveEffect.spawn(src.getX(), src.getY() + 0.1, src.getZ(), size, 0xFFFFFF, Math.max(8, dur));
                case "dmz_rage" -> com.dragonminez.client.render.effects.RageScreamEffect.start(src.getId(), Math.max(10, dur));
                default -> {
                    return false;
                }
            }
        } catch (Throwable t) {
            // DMZ diferente: fica sem o efeito dele
        }
        return true;
    }

    /** Supernova do Freeza: sol laranja, branco no centro. */
    static final int[] SUN = {0xFFFDE8, 0xFFB040, 0xFF4A10};

    private static double supernovaRad(Fx f, double u) {
        return f.kind.equals("supernova") ? (0.3 + 2.2 * easeOut(Math.min(1, u * 1.4))) * f.size : 2.5 * f.size;
    }

    /**
     * Supernova: cresce em cima do dedo do chefe; desce e fica em cima da mao de quem segura (mais baixa quando o
     * grupo esta perdendo); no fim sobe longe e estoura no ceu.
     */
    private static Vec3 supernovaPos(Fx f, EncClient.State s, float partial, double u) {
        Entity b = s.boss();
        Vec3 bf = b != null ? b.getPosition(partial) : s.world(0, s.phase.lift, 0);
        double h = b != null ? b.getBbHeight() : 2.0;
        Vec3 over = bf.add(0, h + 0.6 + supernovaRad(f, 1), 0);
        Vec3 g = EncCamera.group(s, partial);
        Vec3 held = g.add(0, 2.1 + 2.5 * f.size, 0);
        switch (f.kind) {
            case "supernova_hold" -> {
                double pr = Mth.clamp(s.progressShown, 0f, 1f);
                Vec3 at = held.subtract(0, (1 - pr) * 1.2, 0);
                return u < 0.12 ? over.lerp(at, easeOut(u / 0.12)) : at;
            }
            case "supernova_throw" -> {
                return held.lerp(held.add(s.dir(0, 26, -10)), easeOut(Math.min(1, u / 0.7)));
            }
            default -> {
                return over;
            }
        }
    }

    /** Esfera da Destruicao: em cima do Beerus, empurrada pelo grupo, e devolvida a ele na vitoria. */
    private static Vec3 hakaiPos(Fx f, EncClient.State s, float partial, double u) {
        Entity b = s.boss();
        Vec3 bf = b != null ? b.getPosition(partial) : s.world(0, s.phase.lift, 0);
        double h = b != null ? b.getBbHeight() : 2.0;
        Vec3 over = bf.add(0, h + 1.4 + hakaiRad(f, 1) , 0);
        switch (f.kind) {
            case "hakai_clash" -> {
                Vec3 g = groupChest(partial);
                double pr = Mth.clamp(s.progressShown, 0f, 1f);
                // perdendo, a esfera chega perto do grupo; ganhando, volta para o Beerus
                return g.lerp(over, 0.2 + 0.7 * pr);
            }
            case "hakai_win" -> {
                return over.lerp(bf.add(0, h * 0.6, 0), easeOut(Math.min(1, u / 0.35)));
            }
            default -> {
                // Esfera da Morte: fica apoiada na ponta do dedo levantado e cresce dali (a mao real, se vista)
                if (deathBall(s) && b != null) {
                    Vec3 hand = com.dmzkicontrol.client.body.Hands.hand(b, true);
                    if (hand != null && hand.y > bf.y + h * 0.7) return hand.add(0, hakaiRad(f, u) * 0.95, 0);
                }
                return over;
            }
        }
    }

    private static double hakaiRad(Fx f, double u) {
        return switch (f.kind) {
            case "hakai" -> (0.4 + 2.4 * easeOut(Math.min(1, u * 1.3))) * f.size;
            default -> 2.8 * f.size;
        };
    }

    private static Vec3 skyPoint(Fx f, float partial) {
        EncClient.State s = EncClient.state();
        Vec3 b = feet(f.src, f.srcSnap, partial);
        return s == null ? b.add(0, 14, 0) : b.add(s.dir(0, 14, 4));
    }

    /**
     * Pedidos dos Kamehamehas do DMZ para este quadro (chamado no estagio AFTER_ENTITIES, antes do desenho
     * dos outros efeitos): cabo de guerra, vitoria, derrota e disparos soltos.
     */
    public static void beamPass(float partial) {
        EncClient.State s = EncClient.state();
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.level == null || FX.isEmpty()) return;
        double now = mc.level.getGameTime() + partial;
        for (Fx f : FX) {
            double age = now - f.start;
            if (age < 0 || age > f.dur + 2) continue;
            float grow = (float) Mth.clamp(age / 5.0, 0, 1);
            float shrink = (float) Mth.clamp((f.dur + 2 - age) / 5.0, 0, 1);
            float k = grow * shrink;
            if (k <= 0.02f) continue;
            switch (f.kind) {
                case "clash" -> {
                    Vec3 p = clashPoint(s, partial);
                    float pr = Mth.clamp(s.progressShown, 0f, 1f);
                    // quem esta ganhando tem o feixe mais grosso; o tamanho do efeito (pai e filho) engrossa o do grupo.
                    // empurrando agora: o feixe do grupo incha e o do chefe treme; perdendo, o contrario
                    float w = clashTrend(pr, now);
                    float shake = (float) Math.sin(now * 7.3) * 0.08f;
                    float mine = (0.5f + 0.35f * pr) * f.size * k * (1f + 0.22f * Math.max(0, w) + (w < 0 ? shake * -w : 0));
                    float theirs = (0.9f - 0.35f * pr) * k * (1f + 0.22f * Math.max(0, -w) + (w > 0 ? shake * w : 0));
                    for (int i = 0; i < s.n(); i++) {
                        Entity e = s.player(i);
                        if (e == null) continue;
                        EncTech.Tech t = EncTech.of(e);
                        Vec3 from = hands(e, p, partial);
                        EncBeams.beam("p" + i, from, p, mine * t.thick() / (float) Math.sqrt(s.n()), t.col());
                    }
                    Entity b = s.boss();
                    if (b != null) EncBeams.beam("boss", hands(b, p, partial), p, theirs, bossBeam(s));
                }
                case "beam_win" -> {
                    Vec3 c = chest(f.src, f.srcSnap, partial);
                    if (c == null) continue;
                    for (int i = 0; i < s.n(); i++) {
                        Entity e = s.player(i);
                        if (e == null) continue;
                        Vec3 from = hands(e, c, partial);
                        Vec3 to = c.add(c.subtract(from).normalize().scale(30));
                        EncTech.Tech t = EncTech.of(e);
                        EncBeams.beam("p" + i, from, to, 0.95f * f.size * k * t.thick() / (float) Math.sqrt(s.n()), t.col());
                    }
                }
                case "beam_lose" -> {
                    Vec3 c = chest(f.src, f.srcSnap, partial);
                    if (c == null) continue;
                    Vec3 g = groupChest(partial);
                    Entity b = s.boss();
                    Vec3 from = b != null ? hands(b, g, partial) : c;
                    EncBeams.beam("boss", from, g.add(g.subtract(from).normalize().scale(25)), 1.1f * k, bossBeam(s));
                }
                case "genki", "genki_clash", "genki_win" -> {
                    double u = Mth.clamp(age / f.dur, 0, 1);
                    float a = f.kind.equals("genki_win") ? (float) Mth.clamp(1 - (u - 0.55) / 0.45, 0, 1) : 1f;
                    double rad = genkiRad(f, u) * (f.kind.equals("genki_win") ? 1 + 0.6 * Mth.clamp((u - 0.4) / 0.6, 0, 1) : 1);
                    if (a * k > 0.05f) EncBeams.ball("genki", genkiPos(f, s, partial, u), (float) (rad * a * k), EncBeams.GENKI_TYPE, EncBeams.GENKI);
                }
                case "supernova", "supernova_hold", "supernova_throw" -> {
                    double u = Mth.clamp(age / f.dur, 0, 1);
                    float a = f.kind.equals("supernova_throw") ? (float) Mth.clamp(1 - (u - 0.7) / 0.3, 0, 1) : 1f;
                    if (a * k > 0.05f) EncBeams.ball("supernova", supernovaPos(f, s, partial, u), (float) (supernovaRad(f, u) * a * k), EncBeams.LARGE_TYPE, SUN);
                }
                case "hakai", "hakai_clash", "hakai_win" -> {
                    double u = Mth.clamp(age / f.dur, 0, 1);
                    float a = f.kind.equals("hakai_win") ? (float) Mth.clamp(1 - (u - 0.5) / 0.5, 0, 1) : 1f;
                    Vec3 hp = hakaiPos(f, s, partial, u);
                    EncBeams.ball("hakai", hp, (float) (hakaiRad(f, u) * a * k), EncBeams.LARGE_TYPE, bossBall(s));
                    if (f.kind.equals("hakai_clash")) {
                        // o grupo segura a esfera com Kamehamehas
                        float pr = Mth.clamp(s.progressShown, 0f, 1f);
                        for (int i = 0; i < s.n(); i++) {
                            Entity e = s.player(i);
                            if (e == null) continue;
                            Vec3 from = hands(e, hp, partial);
                            Vec3 to = hp.add(from.subtract(hp).normalize().scale(hakaiRad(f, u) * 0.85));
                            EncTech.Tech t = EncTech.of(e);
                            EncBeams.beam("p" + i, from, to, (0.8f + 0.6f * pr) * k * t.thick() / (float) Math.sqrt(s.n()), t.col());
                        }
                    }
                }
                case "kiblast" -> {
                    Vec3 c = chest(f.src, f.srcSnap, partial);
                    if (c == null) continue;
                    Vec3[] bp = blastPath(f, c, age, partial);
                    if (bp == null) continue;
                    Vec3 p = bp[0], dir = bp[1];
                    // rajada do jogador com a cor e o tamanho da tecnica de esfera dele (Big Bang, Burning Attack...)
                    EncTech.Blast bl = f.src == s.bossId ? null : EncTech.blast(ent(f.src));
                    EncBeams.proj("kb" + f.seed, EncBeams.BLAST, p, dir, 0.55f * f.size * (bl == null ? 1f : bl.size()),
                            bl == null ? bossBeam(s) : bl.col(), 0, (int) age);
                }
                case "dragon_fist", "ozaru_fist" -> {
                    // o dragao (ou o punho) sai de quem bate e atravessa o alvo
                    Vec3 from = chest(f.src, f.srcSnap, partial), to = chest(f.dst, f.dstSnap, partial);
                    if (from == null || to == null) continue;
                    double uu = Mth.clamp(age / f.travel, 0, 1.3);
                    Vec3 dir = to.subtract(from);
                    Vec3 p = from.add(dir.scale(easeOut(Math.min(1, uu)))).add(dir.normalize().scale(Math.max(0, uu - 1) * 6));
                    EncBeams.proj((f.kind.equals("dragon_fist") ? "df" : "of") + f.seed, f.kind.equals("dragon_fist") ? EncBeams.DRAGON : EncBeams.OZARU_FIST,
                            p, dir, f.size, YELLOW_GOLD, 0, (int) age);
                }
                case "ki_rain" -> {
                    double u = Mth.clamp(age / f.dur, 0, 1);
                    Vec3 to = rainTarget(f, partial, age / f.travel);
                    if (to == null) continue;
                    RandomSource rr = RandomSource.create(f.seed);
                    for (int i = 0; i < 5; i++) {
                        double delay = i * 0.12, kk = (age / f.travel - delay) / 0.6;
                        Vec3 off = new Vec3((rr.nextDouble() - 0.5) * 2.4, 0, (rr.nextDouble() - 0.5) * 2.4);
                        if (kk < 0 || kk > 1.6) continue;
                        Vec3 from = to.add(off.scale(3)).add(0, 14, 0), hit = to.add(off);
                        Vec3 at = kk <= 1 ? from.lerp(hit, kk) : hit.add(hit.subtract(from).normalize().scale((kk - 1) * 9));
                        EncBeams.proj("kr" + f.seed + "_" + i, EncBeams.BLAST, at, hit.subtract(from), 0.5f * f.size, bossBeam(s), 0, (int) age);
                    }
                }
                case "kienzan_charge" -> {
                    double u = Mth.clamp(age / f.dur, 0, 1);
                    Vec3 p = feet(f.src, f.srcSnap, partial).add(0, height(f.src) * 1.12 + 0.5 * f.size, 0);
                    EncBeams.proj("kz" + f.seed, EncBeams.DISK, p, forward(f.src), (float) (0.9 * f.size * Math.min(1, u * 2.5)), EncBeams.DISK_COL, 0, (int) age);
                }
                case "kienzan", "kienzan_low" -> {
                    Vec3 from = feet(f.src, f.srcSnap, partial).add(0, height(f.src) * 1.12, 0);
                    Vec3 to = f.kind.equals("kienzan_low") ? feet(f.dst, f.dstSnap, partial).add(0, 0.35, 0) : chest(f.dst, f.dstSnap, partial);
                    if (to == null) continue;
                    double kk = age / f.dur;
                    Vec3 dir = to.subtract(from);
                    Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize();
                    Vec3 p = kk <= 1 ? from.lerp(to, kk).add(side.scale(Math.sin(kk * Math.PI) * 1.6)) : to.add(dir.normalize().scale((kk - 1) * 14));
                    EncBeams.proj("kz" + f.seed, EncBeams.DISK, p, dir, 0.7f * f.size, EncBeams.DISK_COL, 0, (int) age);
                }
                case "kienzan_return" -> {
                    double u = Mth.clamp(age / f.dur, 0, 1);
                    Vec3 c = chest(f.src, f.srcSnap, partial);
                    if (c == null) continue;
                    Vec3 from = groupChest(partial).add(0, 1.2, 0);
                    EncBeams.proj("kz" + f.seed, EncBeams.DISK, from.lerp(c, u), c.subtract(from), 0.8f * f.size, EncBeams.DISK_COL, 0, (int) age);
                }
                case "makanko_charge" -> {
                    double u = Mth.clamp(age / f.dur, 0, 1);
                    double pulse = 0.85 + 0.15 * Math.sin(age * (0.4 + 1.2 * u));
                    EncBeams.proj("mk" + f.seed, EncBeams.BLAST, head(f.src, f.srcSnap, partial), new Vec3(0, 0, 1), (float) (f.size * (0.2 + 0.8 * u) * pulse), EncBeams.MAKANKO, 0, (int) age);
                }
                case "makanko", "boss_laser" -> {
                    Vec3 to = chest(f.dst, f.dstSnap, partial);
                    if (to == null) continue;
                    boolean mk = f.kind.equals("makanko");
                    Vec3 c = chest(f.src, f.srcSnap, partial);
                    if (c == null) continue;
                    Vec3 from = mk ? head(f.src, f.srcSnap, partial) : c.add(forward(f.src).scale(0.6));
                    float full = (float) to.distanceTo(from) + 6f;
                    float len = (float) Math.min(full, 3 + age * 9);
                    EncBeams.proj((mk ? "mkl" : "bl") + f.seed, EncBeams.LASER, from, to.subtract(from), (mk ? 0.4f : 0.45f) * f.size,
                            mk ? EncBeams.MAKANKO : bossBeam(s), len, (int) age);
                }
                case "deathbeam" -> {
                    Vec3 c = chest(f.src, f.srcSnap, partial), to = chest(f.dst, f.dstSnap, partial);
                    if (c == null || to == null) continue;
                    Vec3 from = c.add(forward(f.src).scale(0.6));
                    EncBeams.proj("db" + f.seed, EncBeams.LASER, from, to.subtract(from), 0.35f * f.size, EncBeams.DEATH, (float) to.distanceTo(from), (int) age);
                }
                case "burst", "blast_behind", "sky_explosion" -> {
                    Vec3 c = chest(f.src, f.srcSnap, partial);
                    if (c == null) continue;
                    Vec3 p = f.kind.equals("sky_explosion") ? skyPoint(f, partial) : f.kind.equals("blast_behind") ? missPoint(f, partial) : c;
                    if (p == null) continue;
                    float big = f.kind.equals("sky_explosion") ? 4.5f : f.kind.equals("blast_behind") ? 1.2f : 1.8f;
                    int[] col = f.src == s.bossId && !f.kind.equals("sky_explosion") ? bossBeam(s) : new int[]{0xFFFFF0, 0xFFD27A, 0xFF8A00};
                    // a explosao do DMZ cresce em 25 ticks: encaixa no tempo do efeito
                    int ex = (int) Math.min(25, age * 25.0 / Math.max(1, f.dur));
                    EncBeams.proj("ex" + f.seed, EncBeams.EXPLOSION, p, null, big * f.size, col, 0, ex);
                }
                case "dmz_beam" -> {
                    // disparo solto: o feixe sai de quem atira e cresce ate o alvo
                    Entity src = mc.level.getEntity(f.src);
                    if (src == null) continue;
                    Vec3 target = f.dst >= 0 && mc.level.getEntity(f.dst) != null ? chest(f.dst, f.dstSnap, partial)
                            : (src == s.boss() ? groupChest(partial) : clashPoint(s, partial));
                    if (target == null) continue;
                    Vec3 from = hands(src, target, partial);
                    Vec3 to = from.lerp(target, Mth.clamp(age / 6.0, 0.05, 1.0));
                    EncBeams.beam("solo" + f.src, from, to, 0.7f * f.size * k, src == s.boss() ? bossBeam(s) : EncTech.of(src).col());
                }
                default -> {}
            }
        }
    }

    /** Ponto das maos de quem dispara (na altura do peito, um pouco a frente, virado para o alvo). */
    private static Vec3 hands(Entity e, Vec3 target, float partial) {
        // a mao de verdade (osso do antebraco), quando o boneco foi desenhado agora
        Vec3 real = com.dmzkicontrol.client.body.Hands.between(e);
        if (real != null) return real;
        Vec3 base = e.getPosition(partial).add(0, e.getBbHeight() * 0.6, 0);
        Vec3 d = target.subtract(base);
        Vec3 h = new Vec3(d.x, 0, d.z);
        if (h.lengthSqr() < 1e-4) return base;
        return base.add(h.normalize().scale(0.55 + e.getBbWidth() * 0.3));
    }

    private static Vec3 clashPoint(EncClient.State s, float partial) {
        Entity b = s.boss();
        Vec3 bc = b != null ? b.getPosition(partial).add(0, b.getBbHeight() * 0.62, 0) : s.world(0, s.phase.lift + 1.2, 0);
        Vec3 g = groupChest(partial);
        double k = 0.1 + 0.8 * Mth.clamp(s.progressShown, 0f, 1f);
        return g.lerp(bc, k);
    }

    private static void clash(R r, EncClient.State s, float partial, double now, float fade) {
        Vec3 p = clashPoint(s, partial);
        float flick = (float) (0.85 + 0.15 * Math.sin(now * 5));
        for (int i = 0; i < s.n(); i++) {
            Entity e = s.player(i);
            if (e == null) continue;
            Vec3 from = e.getPosition(partial).add(0, e.getBbHeight() * 0.62, 0).add(s.dir(0, 0, -0.6));
            if (EncBeams.available()) continue;
            beam(r, from, p, 0.42, new float[]{0.3f, 0.65f, 1f}, fade * 0.55f * flick);
            beam(r, from, p, 0.18, new float[]{0.9f, 0.97f, 1f}, fade * flick);
        }
        Entity b = s.boss();
        if (b != null) {
            Vec3 from = b.getPosition(partial).add(0, b.getBbHeight() * 0.62, 0).add(s.dir(0, 0, 0.7));
            float[] col = bossColor(s);
            if (!EncBeams.available()) {
                beam(r, from, p, 0.5, col, fade * 0.55f * flick);
                beam(r, from, p, 0.2, new float[]{1f, 0.95f, 1f}, fade * flick);
            }
        }
        double rad = 0.8 + 0.2 * Math.sin(now * 2.3) + 0.12 * (s.n() - 1);
        glow(r, p, rad * 1.8, new float[]{0.8f, 0.75f, 1f}, fade * 0.45f);
        glow(r, p, rad, new float[]{1f, 1f, 1f}, fade);
        bolts(r, p.subtract(0, rad, 0), rad * 2, now, 99, new float[]{0.95f, 0.9f, 1f}, fade * 0.8f);
    }

    private static void speedlines(R r, EncClient.State s, float partial, double now, float fade) {
        Vec3 g = EncCamera.group(s, partial);
        Vec3 back = s.dir(0, 0, 1);
        RandomSource rand = RandomSource.create(7);
        for (int i = 0; i < 46; i++) {
            double ox = (rand.nextDouble() - 0.5) * 12, oy = (rand.nextDouble() - 0.2) * 5;
            double phase = (rand.nextDouble() * 30 + now * 2.2) % 30 - 15;
            Vec3 a = g.add(s.dir(ox, oy, phase));
            streak(r, a, a.add(back.scale(2.5 + rand.nextDouble() * 2)), 0.03, new float[]{1f, 1f, 1f}, fade * 0.5f, 0f);
        }
    }

    // ------------------------------------------------------------------ primitivas

    private record R(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 L, Vec3 U) {}

    private static double easeOut(double u) {
        return 1 - (1 - u) * (1 - u);
    }

    private static void v(R r, Vec3 p, float[] c, float a) {
        r.vc.vertex(r.m, (float) (p.x - r.cam.x), (float) (p.y - r.cam.y), (float) (p.z - r.cam.z))
                .color(c[0], c[1], c[2], Mth.clamp(a, 0f, 1f)).endVertex();
    }

    private static void quad(R r, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float[] c, float a0, float a1, float a2, float a3) {
        v(r, p0, c, a0); v(r, p1, c, a1); v(r, p2, c, a2); v(r, p3, c, a3);
        v(r, p3, c, a3); v(r, p2, c, a2); v(r, p1, c, a1); v(r, p0, c, a0);
    }

    /** Bola de luz virada para a camera (centro forte, borda some). */
    private static void glow(R r, Vec3 c, double rad, float[] col, float a) {
        if (a <= 0.01) return;
        int seg = 20;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            Vec3 e0 = c.add(r.L.scale(Math.cos(a0) * rad)).add(r.U.scale(Math.sin(a0) * rad));
            Vec3 e1 = c.add(r.L.scale(Math.cos(a1) * rad)).add(r.U.scale(Math.sin(a1) * rad));
            quad(r, c, c, e1, e0, col, a, a, 0f, 0f);
        }
    }

    /** Anel num plano com a normal dada. */
    private static void ring(R r, Vec3 c, double rad, double w, float[] col, float a, Vec3 normal) {
        if (a <= 0.01) return;
        Vec3 n = normal.normalize();
        Vec3 t1 = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 bx = n.cross(t1).normalize(), by = n.cross(bx).normalize();
        int seg = 40;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            Vec3 d0 = bx.scale(Math.cos(a0)).add(by.scale(Math.sin(a0))), d1 = bx.scale(Math.cos(a1)).add(by.scale(Math.sin(a1)));
            Vec3 i0 = c.add(d0.scale(Math.max(0, rad - w))), i1 = c.add(d1.scale(Math.max(0, rad - w)));
            Vec3 m0 = c.add(d0.scale(rad)), m1 = c.add(d1.scale(rad));
            Vec3 o0 = c.add(d0.scale(rad + w)), o1 = c.add(d1.scale(rad + w));
            quad(r, i0, m0, m1, i1, col, 0f, a, a, 0f);
            quad(r, m0, o0, o1, m1, col, a, 0f, 0f, a);
        }
    }

    /** Feixe (cilindro com bordas suaves) de a ate b. */
    private static void beam(R r, Vec3 a, Vec3 b, double w, float[] col, float al) {
        if (al <= 0.01) return;
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1e-6) return;
        Vec3 n = d.normalize();
        Vec3 t1 = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 bx = n.cross(t1).normalize(), by = n.cross(bx).normalize();
        int seg = 14;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            Vec3 o0 = bx.scale(Math.cos(a0) * w).add(by.scale(Math.sin(a0) * w)), o1 = bx.scale(Math.cos(a1) * w).add(by.scale(Math.sin(a1) * w));
            quad(r, a.add(o0), a.add(o1), b.add(o1), b.add(o0), col, al * 0.55f, al * 0.55f, al * 0.55f, al * 0.55f);
        }
        glow(r, b, w * 1.6, col, al * 0.7f);
    }

    /** Fita virada para a camera. */
    private static void streak(R r, Vec3 a, Vec3 b, double w, float[] col, float a0, float a1) {
        Vec3 dir = b.subtract(a);
        Vec3 view = a.subtract(r.cam);
        Vec3 side = dir.cross(view);
        if (side.lengthSqr() < 1e-8) return;
        side = side.normalize().scale(w);
        quad(r, a.add(side), a.subtract(side), b.subtract(side), b.add(side), col, a0, a0, a1, a1);
    }

    /** Estrela cheia de pontas irregulares, virada para a camera. */
    private static void spiky(R r, Vec3 c, double rad, float[] col, float a, long seed, int spikes) {
        if (a <= 0.01) return;
        RandomSource rand = RandomSource.create(seed);
        int n = spikes * 2;
        double rot = rand.nextDouble() * Math.PI;
        Vec3[] pts = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double ang = rot + i * Math.PI * 2 / n + (rand.nextDouble() - 0.5) * 0.25;
            double rr = i % 2 == 0 ? rad * (0.7 + rand.nextDouble() * 0.6) : rad * 0.38;
            pts[i] = c.add(r.L.scale(Math.cos(ang) * rr)).add(r.U.scale(Math.sin(ang) * rr));
        }
        for (int i = 0; i < n; i++) quad(r, c, c, pts[(i + 1) % n], pts[i], col, a, a, a * 0.9f, a * 0.9f);
    }

    /** Faiscas retas que saem do ponto do golpe e encolhem (o "risco" de impacto do anime). */
    private static void sparks(R r, Vec3 c, double sz, double u, long seed) {
        if (u > 0.6) return;
        RandomSource rand = RandomSource.create(seed * 31 + 5);
        double k = u / 0.6;
        for (int i = 0; i < 8; i++) {
            double ang = i * Math.PI * 2 / 8 + (rand.nextDouble() - 0.5) * 0.6;
            Vec3 d = r.L.scale(Math.cos(ang)).add(r.U.scale(Math.sin(ang)));
            double len = (0.5 + rand.nextDouble() * 0.6) * sz;
            Vec3 a = c.add(d.scale((0.3 + 1.6 * easeOut(k)) * sz)), b = a.add(d.scale(len * (1 - k)));
            streak(r, a, b, 0.035 * sz, new float[]{1f, 0.95f, 0.8f}, (float) (1 - k), 0f);
        }
    }

    private static void star(R r, Vec3 c, double rad, float[] col, float a, long seed) {
        RandomSource rand = RandomSource.create(seed);
        for (int i = 0; i < 8; i++) {
            double ang = i * Math.PI / 4 + rand.nextDouble() * 0.3;
            Vec3 tip = c.add(r.L.scale(Math.cos(ang) * rad * (0.6 + rand.nextDouble() * 0.6))).add(r.U.scale(Math.sin(ang) * rad * (0.6 + rand.nextDouble() * 0.6)));
            streak(r, c, tip, 0.07, col, a, 0f);
        }
        glow(r, c, rad * 0.4, new float[]{1f, 1f, 1f}, a);
    }

    private static void pillar(R r, Vec3 base, double rad, double h, float[] col, float a) {
        int seg = 18;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            Vec3 b0 = base.add(Math.cos(a0) * rad, 0, Math.sin(a0) * rad), b1 = base.add(Math.cos(a1) * rad, 0, Math.sin(a1) * rad);
            quad(r, b0, b1, b1.add(0, h, 0), b0.add(0, h, 0), col, a, a, 0f, 0f);
        }
    }

    private static void bolts(R r, Vec3 feet, double h, double now, long seed, float[] col, float a) {
        RandomSource rand = RandomSource.create(seed + (long) (now / 2));
        for (int b = 0; b < 4; b++) {
            double ang = rand.nextDouble() * Math.PI * 2;
            Vec3 p = feet.add(Math.cos(ang) * 0.6, h * rand.nextDouble() * 0.4, Math.sin(ang) * 0.6);
            for (int k = 0; k < 5; k++) {
                Vec3 q = p.add(rand.nextGaussian() * 0.25, h * 0.18, rand.nextGaussian() * 0.25);
                streak(r, p, q, 0.035, col, a, a);
                p = q;
            }
        }
    }

    /** Disco cortante (Kienzan): anel serrilhado girando, quase horizontal. */
    private static void kienzan(R r, Vec3 c, double rad, double now, float a) {
        if (rad <= 0.02 || a <= 0.01) return;
        float[] gold = {1f, 0.9f, 0.35f}, white = {1f, 1f, 0.9f};
        double spin = now * 1.4;
        int teeth = 16;
        Vec3 bx = new Vec3(1, 0, 0), bz = new Vec3(0, 0.12, 1).normalize();
        for (int i = 0; i < teeth; i++) {
            double a0 = spin + i * Math.PI * 2 / teeth, a1 = spin + (i + 1) * Math.PI * 2 / teeth, am = (a0 + a1) / 2;
            Vec3 p0 = c.add(bx.scale(Math.cos(a0) * rad)).add(bz.scale(Math.sin(a0) * rad));
            Vec3 p1 = c.add(bx.scale(Math.cos(a1) * rad)).add(bz.scale(Math.sin(a1) * rad));
            Vec3 tip = c.add(bx.scale(Math.cos(am) * rad * 1.18)).add(bz.scale(Math.sin(am) * rad * 1.18));
            quad(r, c, p0, tip, p1, gold, a * 0.35f, a * 0.8f, a, a * 0.8f);
        }
        ring(r, c, rad * 0.95, rad * 0.08, white, a, bz.cross(bx));
    }
}
