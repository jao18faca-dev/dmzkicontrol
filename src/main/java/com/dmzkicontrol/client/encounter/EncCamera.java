package com.dmzkicontrol.client.encounter;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.encounter.EncScript.Beat;
import com.dmzkicontrol.encounter.EncScript.Shot;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;

import java.lang.reflect.Method;

/**
 * Camera da luta: cada cena tem enquadramentos (de onde, para onde, zoom) presos aos personagens, com transicao
 * suave ou corte seco (blend 0 e angulo bem diferente), e o alvo nos tercos da tela. Afasta sozinha quando tem mais jogadores na cena, cresce com chefes grandes e treme nos impactos.
 */
public final class EncCamera {
    private static Method setPosition;
    private static boolean reflectionFailed;
    private static float lastFov = 1f;
    private static Vec3 lastEye, lastAt;
    private static Vec3 carryEye, carryAt;
    private static float carryFov = 1f;
    private static int beatKey = Integer.MIN_VALUE;
    private static EncClient.State carryState;
    /** Decisao de corte seco do enquadramento atual (tomada uma vez por troca). */
    private static int cutKey = Integer.MIN_VALUE;
    private static boolean cutShot;
    /** Camera suavizada (tira o tremido de seguir corpos que pulam e o pulo da colisao com parede). */
    private static Vec3 smEye, smAt;

    /** Para onde a camera da cena esta olhando agora (null fora das cenas): os pilares no caminho somem. */
    public static Vec3 target() {
        return EncClient.state() == null ? null : smAt;
    }
    private static double clipLen = -1;
    private static long lastNanos;
    /** Este quadro e um corte seco: a suavizacao nao arrasta a camera do plano anterior. */
    private static boolean freshCut;

    private EncCamera() {}

    /** Posicao de uma ancora no mundo. */
    private static Vec3 anchor(EncClient.State s, String name, float partial) {
        Minecraft mc = Minecraft.getInstance();
        switch (name) {
            case "boss" -> {
                Entity b = s.boss();
                return b != null ? b.getPosition(partial) : s.world(0, s.phase.lift, 0);
            }
            case "me" -> {
                if (mc.player != null) return mc.player.getPosition(partial);
                return group(s, partial);
            }
            case "mid" -> {
                Vec3 g = group(s, partial);
                Entity b = s.boss();
                Vec3 bp = b != null ? b.getPosition(partial) : s.world(0, s.phase.lift, 0);
                return g.add(bp).scale(0.5);
            }
            case "arena" -> {
                // ponto parado no meio da arena (entre o lugar do chefe e o do grupo): plano que nao segue ninguem
                return s.world(0, s.phase.lift, s.phase.distance * 0.5);
            }
            case "p0", "p1", "p2", "p3" -> {
                int r = name.charAt(1) - '0';
                Entity p = s.player(Math.min(r, s.n() - 1));
                if (p != null) return p.getPosition(partial);
                return group(s, partial);
            }
            default -> {
                return group(s, partial);
            }
        }
    }

    public static Vec3 group(EncClient.State s, float partial) {
        Vec3 c = Vec3.ZERO;
        int k = 0;
        for (int i = 0; i < s.n(); i++) {
            Entity p = s.player(i);
            if (p == null) continue;
            c = c.add(p.getPosition(partial));
            k++;
        }
        return k == 0 ? s.world(0, s.phase.lift, s.phase.distance) : c.scale(1.0 / k);
    }

    /** Escala do deslocamento: grupo maior = camera mais longe; chefe grande = enquadramento maior. */
    private static double scale(EncClient.State s, String name) {
        if (name.equals("boss")) return bossScale(s);
        if (name.equals("group") || name.equals("mid")) {
            // grupo espalhado (dupla de lado, 3-4 jogadores): a camera recua ate caber todo mundo
            double k = 1.0 + 0.16 * (s.n() - 1);
            return Math.max(k, 1.0 + groupSpread(s) * 0.3);
        }
        return 1.0;
    }

    /**
     * Tamanho do chefe em relacao ao jogador (1,9 de altura): altura e largura reais da caixa. Chefe menor que o
     * jogador (Cell Jr., Kid Boo) tambem encolhe o enquadramento: o close mirava acima da cabeca dele.
     */
    static double bossScale(EncClient.State s) {
        Entity b = s.boss();
        if (b == null) return Math.max(0.6, EncClient.bossHeight() / 1.9);
        return Mth.clamp(Math.max(b.getBbHeight() / 1.9, b.getBbWidth() / 1.0), 0.6, 8.0);
    }

    /** Maior distancia horizontal de um jogador ao centro do grupo. */
    private static double groupSpread(EncClient.State s) {
        if (s.n() < 2) return 0;
        Vec3 c = group(s, 1f);
        double m = 0;
        for (int i = 0; i < s.n(); i++) {
            Entity p = s.player(i);
            if (p == null) continue;
            double dx = p.getX() - c.x, dz = p.getZ() - c.z;
            m = Math.max(m, Math.sqrt(dx * dx + dz * dz));
        }
        return m;
    }

    private static Vec3 eye(EncClient.State s, Shot sh, float partial) {
        double k = scale(s, sh.from());
        double ox = sh.off()[0], oy = sh.off()[1], oz = sh.off()[2];
        // por cima do ombro: na altura do ombro, de lado e um pouco atras - nunca em cima da cabeca, onde
        // o modelo do DMZ e oco (a crista do Cell vista por dentro)
        boolean looksPast = !sh.at().equals(sh.from());
        String f = sh.from();
        // (cabelo comprido como o do Raditz cai pelas costas: por tras do chefe a camera fica bem de lado)
        if (looksPast && f.equals("boss") && oz < 0) {
            ox = ox == 0 ? 2.2 : Math.copySign(Math.max(Math.abs(ox), 2.2), ox);
            oy = Math.min(oy, 1.4);
            oz = Math.min(oz, -2.8);
        } else if (looksPast && ((f.equals("me") || f.startsWith("p")) && f.length() <= 2 || f.equals("group") && s.n() == 1) && oz > 0) {
            // (grupo de um so e o proprio jogador: o mesmo ombro, senao o cabelo dele tapava a lente)
            ox = ox == 0 ? 1.4 : Math.copySign(Math.max(Math.abs(ox), 1.4), ox);
            oy = Math.min(oy, 1.5);
            oz = Math.max(oz, 2.2);
        }
        // rosto do jogador: a pele do Minecraft e de poucos pixels, de perto demais vira um borrao
        if (!looksPast && (f.equals("me") || (f.startsWith("p") && f.length() == 2))) {
            // de tres quartos, nunca bem de frente: as maos do Kamehameha e da guarda ficam na frente do rosto
            if (Math.abs(ox) < 0.9) ox = ox < 0 ? -0.9 : 0.9;
            double hz = Math.sqrt(ox * ox + oz * oz);
            if (hz < 1.8) {
                if (hz < 1e-3) { oz = -1.8; } else { ox *= 1.8 / hz; oz *= 1.8 / hz; }
            }
        }
        return anchor(s, f, partial).add(s.dir(ox * k, oy * (k < 1 ? k : Math.max(1, k * 0.8)), oz * k));
    }

    private static Vec3 look(EncClient.State s, Shot sh, float partial) {
        double k = sh.at().equals("boss") ? bossScale(s) : 1.0;
        return anchor(s, sh.at(), partial).add(s.dir(sh.atOff()[0], sh.atOff()[1] * k, sh.atOff()[2]));
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        EncClient.State s = EncClient.state();
        if (s == null || !s.participant()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Beat beat = s.beat();
        if (beat.shots.isEmpty()) return;
        float partial = (float) event.getPartialTick();
        double t = s.time(partial);
        int i = 0;
        while (i + 1 < beat.shots.size() && beat.shots.get(i + 1).t() <= t) i++;
        Shot cur = beat.shots.get(i);
        double curEnd = i + 1 < beat.shots.size() ? beat.shots.get(i + 1).t() : beat.len;
        Vec3[] fr = frame(s, cur, i, partial, (t - cur.t()) / Math.max(1, curEnd - cur.t()));
        Vec3 eye = fr[0], at = fr[1];
        // o chefe nunca sai de quadro (o roteiro mira num ponto fixo e ele anda nas trocas)
        at = keepBoss(s, cur, eye, at, partial);
        float fov = cur.fov(), roll = cur.roll();
        int key = s.phaseIdx * 10000 + s.beatIdx * 10 + s.variant;
        if (i > 0) {
            Shot prev = beat.shots.get(i - 1);
            // o enquadramento anterior continua de onde o movimento dele parou
            Vec3[] pf = frame(s, prev, i - 1, partial, 1.0);
            // corte seco como no anime quando o roteiro pede (blend 0) e o angulo muda de verdade; mudanca pequena
            // desliza, porque um corte para quase o mesmo lugar parece pulo de imagem
            int ck = key * 64 + i;
            if (ck != cutKey) {
                cutKey = ck;
                cutShot = cur.blend() == 0 && bigChange(pf[0], pf[1], eye, at) && cutAllowed(mc);
                if (cutShot) freshCut = true;
            }
            double u = cutShot ? 1 : Mth.clamp((t - cur.t()) / Math.max(cur.blend(), 8), 0, 1);
            u = u * u * u * (u * (u * 6 - 15) + 10);
            eye = pf[0].lerp(eye, u);
            at = pf[1].lerp(at, u);
            fov = Mth.lerp((float) u, prev.fov(), fov);
            roll = Mth.lerp((float) u, prev.roll(), roll);
        }
        // troca de batida desliza a partir de onde a camera estava, ou corta seco se o roteiro pede e o angulo muda
        if (s != carryState) {
            // cena nova: comeca do primeiro enquadramento, sem herdar a camera da luta anterior
            carryState = s;
            beatKey = key;
            carryEye = null;
            lastEye = null;
            cutKey = Integer.MIN_VALUE;
            smEye = null;
            clipLen = -1;
        }
        if (key != beatKey) {
            beatKey = key;
            carryEye = lastEye;
            carryAt = lastAt;
            carryFov = lastFov;
            if (carryEye != null && i == 0 && cur.blend() == 0 && bigChange(carryEye, carryAt, eye, at) && cutAllowed(mc)) {
                carryEye = null;
                freshCut = true;
            }
        }
        if (carryEye != null && t < 10) {
            double u = Mth.clamp(t / 10.0, 0, 1);
            u = u * u * u * (u * (u * 6 - 15) + 10);
            eye = carryEye.lerp(eye, u);
            at = carryAt.lerp(at, u);
            fov = Mth.lerp((float) u, carryFov, fov);
        }
        // plano de longe: o alvo nunca abaixo do chao (o olhar mirava a terra entre os morros)
        at = aboveTerrain(mc, eye, at);
        // (antes da suavizacao: a troca de angulo desliza em vez de pular)
        // morro ou paredao tapando o plano: procura outro angulo perto (lado ou mais alto) antes de encostar
        eye = clearLine(mc, s, key * 64 + i, eye, at);
        // suaviza: seguir corpos que dao zanzoken e saltos fazia a camera tremer; corte seco continua seco
        long nowN = System.nanoTime();
        double dt = lastNanos == 0 ? 0.05 : Mth.clamp((nowN - lastNanos) / 1e9, 0.0, 0.1);
        lastNanos = nowN;
        boolean snap = smEye == null || freshCut;
        freshCut = false;
        if (snap) {
            smEye = eye;
            smAt = at;
        } else {
            double a = 1 - Math.exp(-dt * 14.0);
            smEye = smEye.lerp(eye, a);
            smAt = smAt.lerp(at, a);
        }
        eye = smEye;
        at = smAt;
        // nunca dentro do corpo de ninguem (cabeca do Cell, braco do jogador)
        eye = outOfBodies(s, eye, at, partial);
        // ninguem (nem o cabelo dele) entre a camera e quem ela mostra
        eye = unblock(s, eye, at, partial);
        // nao atravessa paredes: encosta na hora quando bate e volta devagar quando libera (sem pulo)
        BlockHitResult hit = mc.level.clip(new ClipContext(at, eye, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        Vec3 dirC = eye.subtract(at);
        double full = dirC.length();
        double allowed = hit.getType() != HitResult.Type.MISS ? Math.max(0.4, hit.getLocation().distanceTo(at) - 0.25) : full;
        if (clipLen < 0 || snap || allowed < clipLen) clipLen = allowed;
        else clipLen += (allowed - clipLen) * (1 - Math.exp(-dt * 5.0));
        if (full > 1e-4 && clipLen < full - 1e-3) eye = at.add(dirC.scale(clipLen / full));
        eye = aboveGround(mc, eye);
        // cena de transformacao por cima da camera da luta (mistura na saida)
        Object[] cine = EncTransformCine.camera(s, partial);
        if (cine != null) {
            float mix = (float) cine[4];
            eye = eye.lerp((Vec3) cine[0], mix);
            at = at.lerp((Vec3) cine[1], mix);
            fov = Mth.lerp(mix, fov, (float) cine[2]);
            roll = Mth.lerp(mix, roll, (float) cine[3]);
            BlockHitResult h2 = mc.level.clip(new ClipContext(at, eye, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            if (h2.getType() != HitResult.Type.MISS) {
                Vec3 dir = eye.subtract(at);
                eye = at.add(dir.normalize().scale(Math.max(0.4, h2.getLocation().distanceTo(at) - 0.25)));
            }
        }
        // hitstop: nos impactos fortes a camera congela um instante (o golpe "pesa")
        if (EncHud.hitstop(partial) && lastEye != null) {
            eye = lastEye;
            at = lastAt;
        } else {
            lastEye = eye;
            lastAt = at;
        }
        roll += EncHud.rollKick(partial);
        if (!movePosition(event.getCamera(), eye)) return;
        Vec3 d = at.subtract(eye);
        double horiz = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Mth.atan2(d.z, d.x)) - 90f;
        float pitch = (float) -Math.toDegrees(Mth.atan2(d.y, horiz));
        float[] sh = EncHud.shakeOffset(partial);
        event.setYaw(yaw + sh[0]);
        event.setPitch(pitch + sh[1]);
        event.setRoll(roll + sh[2]);
        lastFov = fov;
    }

    /** Olho e alvo de um enquadramento, com o alvo fora do centro e o movimento lento da camera viva. */
    private static Vec3[] frame(EncClient.State s, Shot sh, int idx, float partial, double progress) {
        Vec3 e = eye(s, sh, partial);
        Vec3 at = thirds(s, sh, e, look(s, sh, partial), partial, idx);
        return new Vec3[]{drift(e, at, idx, progress), at};
    }

    /**
     * Regra dos tercos: o alvo sai do meio da tela para o lado oposto de quem esta em primeiro plano (o jogador
     * de um lado, o chefe do outro), em vez de tudo centralizado. Close de rosto e plano dos dois juntos ficam
     * no centro.
     */
    private static Vec3 thirds(EncClient.State s, Shot sh, Vec3 eye, Vec3 at, float partial, int idx) {
        if (sh.at().equals(sh.from()) || sh.at().equals("mid")) return at;
        Vec3 d = at.subtract(eye);
        double dist = d.length();
        if (dist < 2.5) return at;
        Vec3 right = new Vec3(-d.z, 0, d.x);
        if (right.lengthSqr() < 1e-6) return at;
        right = right.normalize();
        double k = anchor(s, sh.from(), partial).subtract(at).dot(right);
        double side = Math.abs(k) > 0.4 ? Math.signum(k) : (idx % 2 == 0 ? 1 : -1);
        return at.add(right.scale(side * Math.min(dist * 0.11, 1.6)));
    }

    /**
     * Gira o olhar so o necessario para o chefe ficar dentro da tela (com folga da borda). Close do rosto de alguem
     * (o olhar no proprio dono do plano) fica como esta.
     */
    private static Vec3 keepBoss(EncClient.State s, Shot sh, Vec3 eye, Vec3 at, float partial) {
        if (sh.at().equals("boss") || sh.at().equals(sh.from())) return at;
        Entity b = s.boss();
        if (b == null) return at;
        Vec3 bp = b.getPosition(partial).add(0, b.getBbHeight() * 0.55, 0);
        Vec3 d = at.subtract(eye), w = bp.subtract(eye);
        double dl = d.length(), wl = w.length();
        if (dl < 1e-3 || wl < 1e-3) return at;
        Vec3 dn = d.scale(1 / dl), wn = w.scale(1 / wl);
        double ang = Math.toDegrees(Math.acos(Mth.clamp(dn.dot(wn), -1, 1)));
        // meia largura da tela ~ 35 graus no fov normal; deixa 8 de folga, mais o tamanho do chefe na tela
        // (o centro dentro e o ombro fora parecia cortado)
        double half = Math.toDegrees(Math.atan2(Math.max(b.getBbWidth(), b.getBbHeight() * 0.5) * 0.5, wl));
        double limit = Math.max(6, 27 * Math.max(0.5, sh.fov()) - Math.min(15, half));
        if (ang <= limit || ang > 150) return at;
        double u = (ang - limit) / ang;
        Vec3 nd = dn.scale(1 - u).add(wn.scale(u)).normalize();
        return eye.add(nd.scale(dl));
    }

    /** Cortes secos recentes (tick do mundo): tres em 30 ticks cansa; o terceiro desliza rapido. */
    private static final java.util.ArrayDeque<Long> CUTS = new java.util.ArrayDeque<>();

    private static boolean cutAllowed(Minecraft mc) {
        long now = mc.level.getGameTime();
        while (!CUTS.isEmpty() && (now - CUTS.peekFirst() > 30 || now < CUTS.peekFirst())) CUTS.pollFirst();
        if (CUTS.size() >= 2) return false;
        CUTS.addLast(now);
        return true;
    }

    /** Alvo do olhar acima do chao: plano de mais de 10 blocos mira pelo menos 1,2 acima do terreno do alvo. */
    private static Vec3 aboveTerrain(Minecraft mc, Vec3 eye, Vec3 at) {
        if (eye.distanceTo(at) < 10) return at;
        int top = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mth.floor(at.x), Mth.floor(at.z));
        double min = top + 1.2;
        return at.y >= min || at.y < min - 6 ? at : new Vec3(at.x, min, at.z);
    }

    /** Desvio escolhido para o plano atual (graus em volta do alvo, blocos para cima); muda so se voltar a tapar. */
    private static int altKey = Integer.MIN_VALUE;
    private static double altYaw, altUp;
    private static final double[][] ALTS = {{0, 0}, {20, 0}, {-20, 0}, {0, 2.5}, {35, 1.5}, {-35, 1.5}, {0, 5}, {55, 3}, {-55, 3}, {0, 8}};

    private static Vec3 clearLine(Minecraft mc, EncClient.State s, int key, Vec3 eye, Vec3 at) {
        if (key != altKey) {
            altKey = key;
            altYaw = 0;
            altUp = 0;
        }
        double full = eye.distanceTo(at);
        if (full < 2.5) return eye;
        Vec3 cur = turn(eye, at, altYaw, altUp);
        if (free(mc, cur, at) >= full * 0.8 - 0.3) return cur;
        // procura o desvio mais perto do plano pedido que deixa a linha livre (ou a mais livre)
        double best = -1;
        double[] pick = {altYaw, altUp};
        for (double[] a : ALTS) {
            double f = free(mc, turn(eye, at, a[0], a[1]), at) / full;
            if (f >= 0.95) {
                pick = a;
                best = 1;
                break;
            }
            if (f > best + 0.15) {
                best = f;
                pick = a;
            }
        }
        altYaw = pick[0];
        altUp = pick[1];
        return turn(eye, at, altYaw, altUp);
    }

    private static Vec3 turn(Vec3 eye, Vec3 at, double yawDeg, double up) {
        if (yawDeg == 0 && up == 0) return eye;
        Vec3 d = eye.subtract(at);
        double a = Math.toRadians(yawDeg), c = Math.cos(a), sn = Math.sin(a);
        return at.add(new Vec3(d.x * c - d.z * sn, d.y + up, d.x * sn + d.z * c));
    }

    /** Distancia livre do alvo ate o olho (blocos de verdade). */
    private static double free(Minecraft mc, Vec3 eye, Vec3 at) {
        BlockHitResult h = mc.level.clip(new ClipContext(at, eye, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        return h.getType() == HitResult.Type.MISS ? eye.distanceTo(at) : h.getLocation().distanceTo(at);
    }

    /** Troca grande de enquadramento (angulo do olhar ou posicao da camera): vale um corte seco. */
    private static boolean bigChange(Vec3 e0, Vec3 a0, Vec3 e1, Vec3 a1) {
        Vec3 d0 = a0.subtract(e0), d1 = a1.subtract(e1);
        if (d0.lengthSqr() < 1e-6 || d1.lengthSqr() < 1e-6) return false;
        double cos = d0.normalize().dot(d1.normalize());
        return cos < Math.cos(Math.toRadians(35)) || e0.distanceTo(e1) > 3.5;
    }

    /**
     * Camera viva, como nas cenas do Sparking Zero: cada enquadramento nunca fica parado - aproxima devagar
     * (ate 12%) e gira alguns graus em volta do alvo durante o tempo dele, alternando o lado a cada troca.
     */
    private static Vec3 drift(Vec3 eye, Vec3 at, int shot, double progress) {
        double u = Mth.clamp(progress, 0, 1);
        u = u * u * (3 - 2 * u);
        Vec3 d = eye.subtract(at);
        double ang = Math.toRadians((shot % 2 == 0 ? 1 : -1) * 7.0 * u);
        double cos = Math.cos(ang), sin = Math.sin(ang);
        Vec3 r = new Vec3(d.x * cos - d.z * sin, d.y, d.x * sin + d.z * cos);
        return at.add(r.scale(1 - 0.12 * u));
    }

    /**
     * Tira a camera de dentro dos lutadores: se ela cai dentro do volume de alguem (com folga, porque o modelo do
     * DMZ e maior que a caixa de colisao), empurra para fora pelo lado, mantendo a altura. Vale para o enquadramento
     * por cima do ombro: a camera fica ao lado do ombro em vez de dentro da cabeca.
     */
    private static Vec3 outOfBodies(EncClient.State s, Vec3 eye, Vec3 at, float partial) {
        java.util.List<Entity> bodies = new java.util.ArrayList<>();
        for (int i = 0; i < s.n(); i++) if (s.player(i) != null) bodies.add(s.player(i));
        if (s.boss() != null) bodies.add(s.boss());
        for (int pass = 0; pass < 2; pass++) {
            boolean moved = false;
            for (Entity e : bodies) {
                Vec3 p = e.getPosition(partial);
                boolean boss = e == s.boss();
                // folga do cabelo: o do jogador Saiyajin e o do chefe passam bem da caixa de colisao
                double rad = boss ? Math.max(e.getBbWidth() * 0.5 + 1.4, e.getBbHeight() * 0.5) : e.getBbWidth() * 0.5 + 1.1;
                double top = p.y + e.getBbHeight() + (boss ? 1.0 : 0.8);
                if (eye.y < p.y - 0.2 || eye.y > top) continue;
                double dx = eye.x - p.x, dz = eye.z - p.z;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= rad) continue;
                if (d < 1e-3) {
                    // bem no meio: sai para o lado de quem olha
                    Vec3 f = at.subtract(eye);
                    dx = -f.z;
                    dz = f.x;
                    d = Math.sqrt(dx * dx + dz * dz);
                    if (d < 1e-3) { dx = 1; dz = 0; d = 1; }
                }
                eye = new Vec3(p.x + dx / d * rad, eye.y, p.z + dz / d * rad);
                moved = true;
            }
            if (!moved) break;
        }
        return eye;
    }

    /**
     * Tira da frente da camera quem esta entre ela e o alvo (o chefe de costas com o cabelo tapando a tela, o
     * jogador de costas): a camera anda de lado ate a cabeca e as costas dele sairem da linha do olhar. Quem e o
     * proprio alvo nao conta.
     */
    private static Vec3 unblock(EncClient.State s, Vec3 eye, Vec3 at, float partial) {
        java.util.List<Entity> bodies = new java.util.ArrayList<>();
        for (int i = 0; i < s.n(); i++) if (s.player(i) != null) bodies.add(s.player(i));
        if (s.boss() != null) bodies.add(s.boss());
        for (int pass = 0; pass < 3; pass++) {
            boolean moved = false;
            Vec3 seg = at.subtract(eye);
            double len = seg.length();
            if (len < 1e-3) return eye;
            Vec3 dir = seg.scale(1 / len);
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            if (side.lengthSqr() < 1e-6) return eye;
            side = side.normalize();
            for (Entity e : bodies) {
                Vec3 p = e.getPosition(partial);
                double h = e.getBbHeight();
                double ax = at.x - p.x, az = at.z - p.z;
                // e o alvo: o olhar termina nele
                if (ax * ax + az * az < 1.2 * 1.2 && at.y > p.y - 0.5 && at.y < p.y + h + 1.2) continue;
                boolean boss = e == s.boss();
                double r = boss ? Math.max(1.3, e.getBbWidth() * 0.5 + 0.9) : 0.95;
                for (double fy : new double[]{0.5, 0.85}) {
                    Vec3 q = p.add(0, h * fy, 0);
                    double tp = q.subtract(eye).dot(dir);
                    if (tp < 0 || tp > len * 0.7) continue;
                    Vec3 off = q.subtract(eye.add(dir.scale(tp)));
                    double d = off.length();
                    if (d >= r) continue;
                    double sign = off.dot(side) > 0 ? -1 : 1;
                    // quanto mais perto da camera, menos ela precisa andar
                    double k = Math.max(0.35, 1 - tp / len);
                    eye = eye.add(side.scale(sign * (r - d + 0.15) / k));
                    moved = true;
                    break;
                }
                if (moved) break;
            }
            if (!moved) break;
        }
        return eye;
    }

    /** Nunca dentro do chao (a camera de baixo para cima afundava na terra e a tela ficava preta). */
    private static Vec3 aboveGround(Minecraft mc, Vec3 eye) {
        net.minecraft.core.BlockPos.MutableBlockPos m = net.minecraft.core.BlockPos.containing(eye).mutable();
        double y = eye.y;
        for (int i = 0; i < 6; i++) {
            if (mc.level.getBlockState(m).getCollisionShape(mc.level, m).isEmpty()) break;
            m.move(0, 1, 0);
            y = m.getY() + 0.3;
        }
        return y == eye.y ? eye : new Vec3(eye.x, y, eye.z);
    }

    /**
     * A arena e so de quem luta: outros bichos e robos por perto somem durante a cena (nao entram na frente da
     * camera). Outros jogadores continuam aparecendo. E se a camera ainda assim ficar dentro de um lutador
     * (corpo deitado, golpe largo), ele some so naquele quadro em vez de tapar a tela por dentro.
     */
    public static void onRenderLiving(net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
        if (hide(event.getEntity())) event.setCanceled(true);
    }

    /** Mesma regra para quem e desenhado pelo GeckoLib (lutadores do DMZ, robos e bichos de outros mods). */
    public static void onGeoRender(software.bernie.geckolib.event.GeoRenderEvent.Entity.Pre event) {
        if (hide(event.getEntity())) event.setCanceled(true);
    }

    private static boolean hide(Entity e) {
        EncClient.State s = EncClient.state();
        if (s == null || !s.participant() || e == null) return false;
        boolean fighter = e.getId() == s.bossId;
        for (int id : s.players) if (id == e.getId()) fighter = true;
        if (!fighter) {
            if (!(e instanceof net.minecraft.world.entity.LivingEntity) || e instanceof net.minecraft.world.entity.player.Player) return false;
            return s.origin == null || e.position().distanceToSqr(s.origin) < 64 * 64;
        }
        // camera dentro do lutador ou do cabelo dele: some so naquele quadro (melhor que a tela preta)
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        net.minecraft.world.phys.AABB box = e.getBoundingBox();
        if (e.getId() == s.bossId) return box.inflate(0.5, 0.6, 0.5).contains(cam);
        return box.inflate(0.7, 0.7, 0.7).contains(cam);
    }

    public static void onFov(ViewportEvent.ComputeFov event) {
        if (!EncClient.active()) return;
        float punch = EncHud.fovPunch((float) event.getPartialTick());
        event.setFOV(event.getFOV() * Mth.clamp(lastFov * punch, 0.3f, 1.8f));
    }

    /**
     * Vetores esquerda e cima da camera de verdade. Quando um evento muda os angulos, o Forge so troca o yaw/pitch
     * do Camera e deixa os vetores prontos dele com o olhar antigo do jogador; efeitos virados para a tela com
     * esses vetores saiam de lado (achatados).
     */
    public static org.joml.Vector3f[] basis(Camera camera) {
        org.joml.Quaternionf q = new org.joml.Quaternionf().rotationYXZ(-camera.getYRot() * Mth.DEG_TO_RAD, camera.getXRot() * Mth.DEG_TO_RAD, 0f);
        return new org.joml.Vector3f[]{q.transform(new org.joml.Vector3f(1, 0, 0)), q.transform(new org.joml.Vector3f(0, 1, 0))};
    }

    /** Poe a camera neste ponto (o Forge so deixa mudar os angulos pelo evento). */
    public static boolean movePosition(Camera camera, Vec3 pos) {
        if (reflectionFailed) return false;
        try {
            if (setPosition == null) {
                for (Method m : Camera.class.getDeclaredMethods()) {
                    if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == Vec3.class && m.getReturnType() == void.class) {
                        m.setAccessible(true);
                        setPosition = m;
                        break;
                    }
                }
                if (setPosition == null) throw new NoSuchMethodException("Camera#setPosition(Vec3)");
            }
            setPosition.invoke(camera, pos);
            return true;
        } catch (Throwable t) {
            reflectionFailed = true;
            KiControlMod.LOGGER.warn("Lutas: camera nao pode ser movida ({}).", t.toString());
            return false;
        }
    }
}
