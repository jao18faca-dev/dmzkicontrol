package com.dmzkicontrol.client.planet;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.client.encounter.EncCamera;
import com.dmzkicontrol.client.encounter.EncClient;
import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.planet.KaiPlanet;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Andar em volta do planeta do Senhor Kaio, como o Goku correndo atras do Bubbles: a gravidade puxa para o
 * centro do planeta, e o corpo, a camera e a mira deitam junto com a curva - de lado, embaixo, onde for.
 * <p>O Minecraft so sabe colidir uma caixa em pe. Entao, enquanto a pessoa esta na curva, este cliente faz a
 * fisica dela: pega as teclas (o jogo recebe "nada apertado"), anda pela superficie com degraus de ate 1 bloco,
 * cai para o centro, pula para fora, e manda a posicao final ao servidor como sempre. O mouse gira o olhar em
 * volta do "para cima" do planeta. No topo, onde fica a casa, tudo continua normal.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PlanetClient {
    private static final Vec3 Y = new Vec3(0, 1, 0);
    /** Gravidade e pulo do Minecraft (por tick). */
    private static final double GRAVITY = 0.08, JUMP = 0.42;
    /** Velocidade de andar por unidade do atributo de velocidade (0.1 -> ~4.3 blocos/s, como no jogo). */
    private static final double WALK = 2.158;
    /** O que o jogo deixa na velocidade com nada apertado (so a gravidade dele, que a gente ignora). */
    private static final Vec3 VANILLA_LEFTOVER = new Vec3(0, -0.0784, 0);

    private static LocalPlayer owner;
    private static boolean active;
    private static Vec3 vel = Vec3.ZERO, look = new Vec3(0, 0, 1), lastUp, p0;
    private static Vec3 lastSetDelta = Vec3.ZERO;
    private static boolean ground, sprinting;
    private static double lastMx = Double.NaN, lastMy;
    /** Raio dos pes suavizado para a camera (os degraus da bola de blocos nao sacodem a tela). */
    private static double camR, camRO;

    /** Por jogador: {peso agora, peso no tick anterior, 1 = deitado na curva}. */
    private static final Map<Integer, float[]> W = new HashMap<>();
    /** Por jogador: para onde o corpo aponta (no mundo). */
    private static final Map<Integer, Vec3> BODY = new HashMap<>();
    /** Por jogador: posicao no tick anterior (passo das pernas dos outros jogadores). */
    private static final Map<Integer, Vec3> LAST_POS = new HashMap<>();
    /** Campos do boneco trocados durante o desenho (voltam no Post). */
    private static final Map<Integer, Object[]> SAVED = new HashMap<>();

    private PlanetClient() {}

    private static KiControlConfig.Planet cfg() {
        return KiControlConfig.get().planet;
    }

    // ------------------------------------------------------------------ quem esta na curva

    private static boolean flying(Player p) {
        if (p.getAbilities().flying || p.isFallFlying() || p.isPassenger() || p.isSpectator() || p.isSleeping()) return true;
        try {
            if (p instanceof com.dragonminez.client.animation.IPlayerAnimatable a && a.dragonminez$isFlying()) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** Deitado na curva? (com folga para nao ficar trocando na borda) */
    private static boolean wants(Player p, boolean was) {
        if (flying(p) || p.isInLava() || (!was && p.isInWater())) return false;
        Vec3 pos = p.position();
        if (!KaiPlanet.inZone(p.level(), pos, was ? 10 : 0)) return false;
        double t = KaiPlanet.tilt(pos), th = cfg().tiltDegrees;
        return was ? t > th - 2 : t > th + 2;
    }

    public static boolean active() {
        return active;
    }

    // ------------------------------------------------------------------ teclas: o jogo recebe "nada apertado"

    private static final class PlanetInput extends Input {
        final Input inner;
        float rawForward, rawLeft;
        boolean rawJump, rawShift;

        PlanetInput(Input inner) {
            this.inner = inner;
        }

        @Override
        public void tick(boolean sneaking, float factor) {
            inner.tick(sneaking, factor);
            rawForward = inner.forwardImpulse;
            rawLeft = inner.leftImpulse;
            rawJump = inner.jumping;
            rawShift = inner.shiftKeyDown;
            forwardImpulse = 0;
            leftImpulse = 0;
            up = down = left = right = false;
            jumping = false;
            shiftKeyDown = false;
        }
    }

    private static void activate(LocalPlayer lp) {
        active = true;
        vel = lp.getDeltaMovement();
        look = lp.getViewVector(1f);
        lastUp = KaiPlanet.up(lp.position());
        ground = false;
        sprinting = lp.isSprinting();
        lastSetDelta = vel;
        lastMx = Double.NaN;
        camR = camRO = lp.position().distanceTo(KaiPlanet.center());
        if (!(lp.input instanceof PlanetInput)) lp.input = new PlanetInput(lp.input);
    }

    private static void deactivate(LocalPlayer lp) {
        active = false;
        if (lp.input instanceof PlanetInput pi) lp.input = pi.inner;
        lp.setDeltaMovement(vel);
        applyAngles(lp);
        p0 = null;
    }

    private static void reset() {
        if (owner != null && owner.input instanceof PlanetInput pi) owner.input = pi.inner;
        owner = null;
        active = false;
        p0 = null;
        W.clear();
        BODY.clear();
        LAST_POS.clear();
        SAVED.clear();
    }

    // ------------------------------------------------------------------ fisica

    /** Comeco do tick do jogador local (depois do jogo zerar o noPhysics dele). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getEntity() instanceof LocalPlayer lp) || lp != mc.player) return;
        if (owner != lp) {
            reset();
            owner = lp;
        }
        boolean want = !EncClient.active() && wants(lp, active);
        if (want && !active) activate(lp);
        else if (!want && active) deactivate(lp);
        if (!active) return;
        // empurrao de fora desde o ultimo tick (golpe que joga longe, dash)
        Vec3 dm = lp.getDeltaMovement();
        Vec3 ext = dm.subtract(lastSetDelta);
        if (ext.lengthSqr() > 0.0025) vel = vel.add(ext);
        p0 = lp.position();
        lp.setDeltaMovement(Vec3.ZERO);
        lp.noPhysics = true; // a caixa em pe atravessa o chao aqui; quem colide e a fisica abaixo
        lp.fallDistance = 0;
    }

    /** Fim do tick do jogador local: desfaz o que o jogo moveu e anda pela curva. Vem antes do envio da posicao. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.CLIENT) return;
        if (!(event.player instanceof LocalPlayer lp) || lp != owner || !active || p0 == null) return;
        // impulso dado durante o tick (dash do DMZ etc.)
        Vec3 ext = lp.getDeltaMovement().subtract(VANILLA_LEFTOVER);
        if (ext.lengthSqr() > 0.0225) vel = vel.add(ext);
        lp.setPos(p0.x, p0.y, p0.z);
        step(lp);
    }

    private static void step(LocalPlayer lp) {
        Minecraft mc = Minecraft.getInstance();
        Level level = lp.level();
        Vec3 p = p0;
        Vec3 u = KaiPlanet.up(p);
        // andou pela curva: a velocidade e o olhar giram junto (quem corre em volta do planeta continua reto)
        if (lastUp != null) {
            vel = transport(vel, lastUp, u);
            look = transport(look, lastUp, u);
        }
        lastUp = u;
        PlanetInput in = lp.input instanceof PlanetInput pi ? pi : null;
        float fwd = in == null ? 0 : in.rawForward, side = in == null ? 0 : in.rawLeft;
        boolean jump = in != null && in.rawJump, sneak = in != null && in.rawShift;

        // correr: tecla de correr (ou ja correndo) andando para frente
        boolean canSprint = lp.getFoodData().getFoodLevel() > 6 || lp.getAbilities().mayfly;
        if (fwd > 0.8f && !sneak && canSprint && (mc.options.keySprint.isDown() || sprinting)) sprinting = true;
        if (fwd <= 0.8f || sneak || !canSprint) sprinting = false;
        lp.setSprinting(sprinting);
        double speed = lp.getAttributeValue(Attributes.MOVEMENT_SPEED);

        Vec3 fw = tangent(look, u);
        if (fw == null) fw = tangent(BODY.getOrDefault(lp.getId(), anyPerp(u)), u);
        if (fw == null) fw = anyPerp(u);
        Vec3 right = fw.cross(u).normalize();
        Vec3 wish = fw.scale(fwd).add(right.scale(-side));
        if (wish.lengthSqr() > 1) wish = wish.normalize();
        if (sneak) wish = wish.scale(0.3);

        double vr = vel.dot(u);
        Vec3 vt = vel.subtract(u.scale(vr));
        if (ground) {
            vt = vt.add(wish.scale(speed * WALK).subtract(vt).scale(0.5));
            if (jump) {
                vr = JUMP + lp.getJumpBoostPower();
                if (sprinting) vt = vt.add(fw.scale(0.2));
                ground = false;
            } else vr = 0;
        } else {
            vt = vt.add(wish.scale(speed * (sprinting ? 0.26 : 0.2))).scale(0.91);
            vr = (vr - GRAVITY) * 0.98;
        }

        // anda pela superficie (com degrau)
        Vec3 q = p;
        if (vt.lengthSqr() > 1e-8) {
            Vec3 moved = tryMove(lp, p, vt);
            if (moved == null) {
                // bateu: tenta escorregar pela parede (so a parte para frente, ou so a de lado)
                Vec3 a = fw.scale(vt.dot(fw)), b = right.scale(vt.dot(right));
                Vec3 ma = a.lengthSqr() > 1e-8 ? tryMove(lp, p, a) : null;
                Vec3 mb = ma == null && b.lengthSqr() > 1e-8 ? tryMove(lp, p, b) : null;
                if (ma != null) {
                    moved = ma;
                    vt = a;
                } else if (mb != null) {
                    moved = mb;
                    vt = b;
                } else {
                    vt = Vec3.ZERO;
                    sprinting = false;
                }
            }
            if (moved != null) q = moved;
        }

        // para fora (pulo) ou para o centro (queda / grudar no chao descendo degrau)
        Vec3 uq = KaiPlanet.up(q);
        if (vr > 0) {
            Vec3 q2 = q.add(uq.scale(vr));
            if (bodyFree(lp, q2)) q = q2;
            else vr = 0; // bateu a cabeca
            ground = false;
        } else {
            double drop = ground ? 1.05 : -vr;
            double floor = floorBelow(lp, q, uq, drop + 0.05);
            if (floor <= drop) {
                q = q.subtract(uq.scale(floor));
                vr = 0;
                ground = true;
            } else {
                if (!ground) q = q.add(uq.scale(vr));
                ground = false;
            }
        }

        lp.setPos(q.x, q.y, q.z);
        Vec3 un = KaiPlanet.up(q);
        vel = transport(vt, uq, un).add(un.scale(vr));
        lp.setOnGround(ground);
        lp.setDeltaMovement(vel);
        lastSetDelta = vel;
        lp.fallDistance = 0;
        applyAngles(lp);
        // pernas andando conforme a velocidade na superficie
        float target = (float) Math.min(1.0, vt.length() * 4.0);
        lp.walkAnimation.update(target, 0.4f);
        camRO = camR;
        double r = q.distanceTo(KaiPlanet.center());
        camR = Math.abs(r - camR) > 2 ? r : camR + (r - camR) * 0.5;
    }

    /** Move os pes e confere o corpo; se bater, tenta subir um degrau (meio bloco ou um bloco). */
    private static Vec3 tryMove(LocalPlayer lp, Vec3 p, Vec3 d) {
        Vec3 q = p.add(d);
        if (bodyFree(lp, q)) return q;
        if (!ground) return null;
        Vec3 up = KaiPlanet.up(q), upP = KaiPlanet.up(p);
        for (double h : new double[]{0.55, 1.05}) {
            Vec3 raised = q.add(up.scale(h));
            if (bodyFree(lp, p.add(upP.scale(h))) && bodyFree(lp, raised)) return raised;
        }
        return null;
    }

    /**
     * Distancia dos pes ate o chao, medida para o centro do planeta (negativa = o chao esta um pouco acima, ate
     * 0.6). Cinco raios (meio e as bordas do pe): fica em pe na beira como no jogo.
     */
    private static double floorBelow(LocalPlayer lp, Vec3 feet, Vec3 u, double max) {
        Vec3 a = anyPerp(u), b = u.cross(a);
        double r = lp.getBbWidth() * 0.5 * 0.85;
        Vec3[] offs = {Vec3.ZERO, a.scale(r), a.scale(-r), b.scale(r), b.scale(-r)};
        double best = Double.MAX_VALUE;
        for (Vec3 o : offs) {
            Vec3 from = feet.add(o).add(u.scale(0.6));
            Vec3 to = feet.add(o).subtract(u.scale(max));
            BlockHitResult hit = lp.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, lp));
            if (hit.getType() != HitResult.Type.BLOCK || hit.isInside()) continue;
            double dist = from.subtract(hit.getLocation()).dot(u) - 0.6;
            if (dist < best) best = dist;
        }
        return best;
    }

    /** O corpo (deitado na direcao do planeta) cabe aqui? Confere pontos do joelho ate a cabeca. */
    private static boolean bodyFree(LocalPlayer lp, Vec3 feet) {
        Vec3 u = KaiPlanet.up(feet);
        Vec3 a = anyPerp(u), b = u.cross(a);
        double top = Math.max(0.6, lp.getBbHeight() - 0.05), r = lp.getBbWidth() * 0.5 - 0.02, rd = r * 0.7;
        Vec3[] offs = {Vec3.ZERO, a.scale(r), a.scale(-r), b.scale(r), b.scale(-r),
                a.scale(rd).add(b.scale(rd)), a.scale(rd).subtract(b.scale(rd)), a.scale(-rd).add(b.scale(rd)), a.scale(-rd).subtract(b.scale(rd))};
        CollisionContext ctx = CollisionContext.of(lp);
        Level level = lp.level();
        // de 0.4 para cima: o que for mais baixo que isso o chao resolve (degrau automatico, como no jogo)
        for (double h : new double[]{0.4, top * 0.55, top * 0.8, top}) {
            Vec3 c = feet.add(u.scale(h));
            for (Vec3 o : offs) if (solidAt(level, c.add(o), ctx)) return false;
        }
        return true;
    }

    private static boolean solidAt(Level level, Vec3 p, CollisionContext ctx) {
        BlockPos bp = BlockPos.containing(p);
        BlockState st = level.getBlockState(bp);
        if (st.isAir()) return false;
        VoxelShape sh = st.getCollisionShape(level, bp, ctx);
        if (sh.isEmpty()) return false;
        double x = p.x - bp.getX(), y = p.y - bp.getY(), z = p.z - bp.getZ();
        for (AABB box : sh.toAabbs()) {
            if (x > box.minX && x < box.maxX && y > box.minY && y < box.maxY && z > box.minZ && z < box.maxZ) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ olhar (mouse)

    /** Cada quadro: o mouse gira o olhar em volta do "para cima" do planeta. */
    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer lp = mc.player;
        if (lp == null || lp != owner || !active) {
            lastMx = Double.NaN;
            return;
        }
        double x = mc.mouseHandler.xpos(), y = mc.mouseHandler.ypos();
        if (!Double.isNaN(lastMx) && mc.mouseHandler.isMouseGrabbed() && mc.screen == null && mc.isWindowActive()) {
            double s = mc.options.sensitivity().get() * 0.6 + 0.2;
            double k = s * s * s * 8.0 * 0.15;
            double yaw = (x - lastMx) * k;
            double pitch = (y - lastMy) * k * (mc.options.invertYMouse().get() ? -1 : 1);
            turn(lp, yaw, pitch);
        }
        lastMx = x;
        lastMy = y;
        applyAngles(lp);
    }

    private static void turn(LocalPlayer lp, double yawDeg, double pitchDeg) {
        Vec3 u = KaiPlanet.up(lp.position());
        look = rotate(look, u, -Math.toRadians(yawDeg)).normalize();
        Vec3 right = look.cross(u);
        if (right.lengthSqr() < 1e-8) return;
        Vec3 nl = rotate(look, right.normalize(), -Math.toRadians(pitchDeg)).normalize();
        // nao passa de olhar reto para cima/baixo
        if (Math.abs(nl.dot(u)) < Math.cos(Math.toRadians(3))) look = nl;
    }

    /** O jogo (e o servidor, e o DMZ) continuam vendo o olhar de verdade, no mundo. */
    private static void applyAngles(LocalPlayer lp) {
        float yaw = yawOf(look), pitch = pitchOf(look);
        lp.setYRot(yaw);
        lp.yRotO = yaw;
        lp.setXRot(pitch);
        lp.xRotO = pitch;
        lp.yHeadRot = yaw;
        lp.yHeadRotO = yaw;
    }

    // ------------------------------------------------------------------ camera e mira

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer lp = mc.player;
        if (lp == null || lp != owner || EncClient.active()) return;
        float pt = (float) event.getPartialTick();
        float w = weight(lp, pt);
        if (w <= 0.001f) return;
        Vec3 feet = lp.getPosition(pt);
        Vec3 c = KaiPlanet.center();
        Vec3 dir = KaiPlanet.up(feet);
        if (active) {
            // os pes sobem e descem nos degraus da bola; a camera vai pela altura suavizada
            double r = Mth.lerp(pt, camRO, camR);
            if (Math.abs(r - feet.distanceTo(c)) < 1.5) feet = c.add(dir.scale(r));
        }
        Vec3 up = slerp(Y, dir, w);
        Vec3 l = active ? look : lp.getViewVector(pt);
        Vec3 eye = feet.add(up.scale(lp.getEyeHeight()));
        CameraType ct = mc.options.getCameraType();
        Vec3 pos = eye, fwd = l;
        if (!ct.isFirstPerson()) {
            boolean front = ct.isMirrored();
            Vec3 right = l.cross(up);
            right = right.lengthSqr() < 1e-6 ? Vec3.ZERO : right.normalize();
            Vec3 want = eye.add(l.scale(front ? 4.0 : -4.0)).add(up.scale(0.3)).add(right.scale(front ? 0 : 0.7));
            BlockHitResult hit = lp.level().clip(new ClipContext(eye, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, lp));
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 d = want.subtract(eye);
                pos = eye.add(d.normalize().scale(Math.max(0.3, hit.getLocation().distanceTo(eye) - 0.2)));
            } else pos = want;
            if (front) fwd = l.scale(-1);
        }
        if (!EncCamera.movePosition(event.getCamera(), pos)) return;
        Vec3 camUp = up.subtract(fwd.scale(up.dot(fwd)));
        if (camUp.lengthSqr() < 1e-8) return;
        camUp = camUp.normalize();
        float yaw = yawOf(fwd), pitch = pitchOf(fwd);
        // o rolar que deixa o "para cima" do planeta para cima na tela
        Quaternionf q = new Quaternionf().rotationX((float) Math.toRadians(pitch)).mul(new Quaternionf().rotationY((float) Math.toRadians(yaw + 180)));
        Vector3f v = q.transform(new Vector3f((float) camUp.x, (float) camUp.y, (float) camUp.z));
        float roll = (float) Math.toDegrees(Math.atan2(v.x(), v.y()));
        event.setYaw(yaw);
        event.setPitch(pitch);
        event.setRoll(roll);
        if (active) repick(mc, lp, eye, l);
    }

    /** A mira sai do olho de verdade (deitado), nao de onde o jogo acha que fica a cabeca em pe. */
    private static void repick(Minecraft mc, LocalPlayer lp, Vec3 eye, Vec3 l) {
        if (mc.gameMode == null) return;
        double br = mc.gameMode.getPickRange();
        HitResult hr = lp.level().clip(new ClipContext(eye, eye.add(l.scale(br)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, lp));
        double max = hr.getType() != HitResult.Type.MISS ? hr.getLocation().distanceTo(eye) : br;
        double er = Math.min(max, mc.gameMode.hasFarPickRange() ? 6.0 : 3.0);
        Vec3 end = eye.add(l.scale(er));
        EntityHitResult ehr = ProjectileUtil.getEntityHitResult(lp, eye, end, new AABB(eye, end).inflate(1.0),
                e -> !e.isSpectator() && e.isPickable(), er * er);
        if (ehr != null) {
            mc.hitResult = ehr;
            mc.crosshairPickEntity = ehr.getEntity();
        } else {
            mc.hitResult = hr;
            mc.crosshairPickEntity = null;
        }
    }

    // ------------------------------------------------------------------ boneco deitado na curva

    private static float weight(Player p, float pt) {
        float[] w = W.get(p.getId());
        return w == null ? 0 : Mth.lerp(pt, w[1], w[0]);
    }

    /** Todo tick: quem esta na curva (os outros jogadores tambem), o peso da transicao e o passo das pernas. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (owner != null) reset();
            return;
        }
        if (mc.isPaused()) return;
        SAVED.clear(); // nada esta sendo desenhado agora; se algum Post faltou, nao trava o jogador
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (Player p : mc.level.players()) {
            int id = p.getId();
            seen.add(id);
            float[] w = W.computeIfAbsent(id, k -> new float[3]);
            boolean mode = p == mc.player ? active : wants(p, w[2] > 0.5f);
            w[2] = mode ? 1 : 0;
            w[1] = w[0];
            w[0] = Mth.approach(w[0], mode ? 1f : 0f, 0.2f);
            Vec3 pos = p.position();
            Vec3 last = LAST_POS.put(id, pos);
            if (p != mc.player && w[0] > 0.5f && last != null) {
                // o jogo mede o passo dos outros pelo chao do mundo; na curva mede pela superficie
                Vec3 u = KaiPlanet.up(pos), d = pos.subtract(last);
                double t = d.subtract(u.scale(d.dot(u))).length();
                p.walkAnimation.update((float) Math.min(1.0, t * 4.0), 0.4f);
            }
            if (w[0] <= 0 && w[1] <= 0) BODY.remove(id);
        }
        for (Iterator<Integer> it = W.keySet().iterator(); it.hasNext(); ) {
            int id = it.next();
            if (!seen.contains(id)) {
                it.remove();
                BODY.remove(id);
                LAST_POS.remove(id);
            }
        }
    }

    /** Antes do boneco do GeckoLib girar: deita o corpo na curva e passa cabeca e corpo para o "chao" do planeta. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onGeoPre(software.bernie.geckolib.event.GeoRenderEvent.Entity.Pre event) {
        if (event.isCanceled() || !(event.getEntity() instanceof Player p)) return;
        float pt = event.getPartialTick();
        float w = weight(p, pt);
        if (w <= 0.001f || SAVED.containsKey(p.getId())) return;
        Vec3 up = slerp(Y, KaiPlanet.up(p.getPosition(pt)), w);
        Quaternionf q = new Quaternionf().rotationTo(0f, 1f, 0f, (float) up.x, (float) up.y, (float) up.z);
        Quaternionf inv = new Quaternionf(q).conjugate();
        Vec3 l = p == owner && active ? look : p.getViewVector(pt);
        Vec3 body = bodyDir(p, l, up);
        Vec3 ll = toVec(inv.transform(toV3f(l)));
        Vec3 bl = toVec(inv.transform(toV3f(body)));
        SAVED.put(p.getId(), new Object[]{p.yBodyRot, p.yBodyRotO, p.yHeadRot, p.yHeadRotO, p.getXRot(), p.xRotO, p.getDeltaMovement()});
        float by = yawOf(bl), hy = yawOf(ll), hp = pitchOf(ll);
        p.yBodyRot = p.yBodyRotO = by;
        p.yHeadRot = p.yHeadRotO = hy;
        p.setXRot(hp);
        p.xRotO = hp;
        if (p == owner && active) p.setDeltaMovement(toVec(inv.transform(toV3f(vel))));
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        ps.mulPose(q);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGeoPost(software.bernie.geckolib.event.GeoRenderEvent.Entity.Post event) {
        if (!(event.getEntity() instanceof Player p)) return;
        Object[] s = SAVED.remove(p.getId());
        if (s == null) return;
        p.yBodyRot = (float) s[0];
        p.yBodyRotO = (float) s[1];
        p.yHeadRot = (float) s[2];
        p.yHeadRotO = (float) s[3];
        p.setXRot((float) s[4]);
        p.xRotO = (float) s[5];
        p.setDeltaMovement((Vec3) s[6]);
        event.getPoseStack().popPose();
    }

    /** O corpo segue o olhar na superficie, com folga de 50 graus parado (como no jogo). */
    private static Vec3 bodyDir(Player p, Vec3 l, Vec3 up) {
        Vec3 want = tangent(l, up);
        Vec3 cur = BODY.get(p.getId());
        if (cur != null) cur = tangent(cur, up);
        if (want == null) want = cur != null ? cur : anyPerp(up);
        boolean moving = p.walkAnimation.speed() > 0.1f;
        if (cur == null || moving) cur = want;
        else {
            double ang = Math.acos(Mth.clamp(cur.dot(want), -1, 1));
            double max = Math.toRadians(50);
            if (ang > max) {
                Vec3 axis = cur.cross(want);
                if (axis.lengthSqr() > 1e-8) cur = rotate(cur, axis.normalize(), ang - max).normalize();
            }
        }
        BODY.put(p.getId(), cur);
        return cur;
    }

    // ------------------------------------------------------------------ contas

    private static float yawOf(Vec3 v) {
        return (float) Math.toDegrees(Math.atan2(-v.x, v.z));
    }

    private static float pitchOf(Vec3 v) {
        return (float) Math.toDegrees(-Math.asin(Mth.clamp(v.y / Math.max(1e-9, v.length()), -1, 1)));
    }

    /** Parte de v que corre pela superficie (normalizada), ou null se v aponta reto para cima/baixo. */
    private static Vec3 tangent(Vec3 v, Vec3 u) {
        Vec3 t = v.subtract(u.scale(v.dot(u)));
        return t.lengthSqr() < 1e-6 ? null : t.normalize();
    }

    private static Vec3 anyPerp(Vec3 u) {
        Vec3 a = Math.abs(u.y) < 0.9 ? Y : new Vec3(1, 0, 0);
        return a.subtract(u.scale(a.dot(u))).normalize();
    }

    /** Gira v em volta de um eixo (unitario). */
    private static Vec3 rotate(Vec3 v, Vec3 k, double ang) {
        double c = Math.cos(ang), s = Math.sin(ang);
        return v.scale(c).add(k.cross(v).scale(s)).add(k.scale(k.dot(v) * (1 - c)));
    }

    /** Leva v junto quando o "para cima" muda de a para b (menor giro). */
    private static Vec3 transport(Vec3 v, Vec3 a, Vec3 b) {
        Vec3 axis = a.cross(b);
        double s = axis.length();
        if (s < 1e-9) return v;
        double ang = Math.atan2(s, a.dot(b));
        return rotate(v, axis.scale(1 / s), ang);
    }

    private static Vec3 slerp(Vec3 a, Vec3 b, float t) {
        if (t >= 1f) return b;
        if (t <= 0f) return a;
        Vec3 axis = a.cross(b);
        double s = axis.length();
        if (s < 1e-9) return a.dot(b) > 0 ? b : rotate(a, anyPerp(a), Math.PI * t);
        double ang = Math.atan2(s, a.dot(b));
        return rotate(a, axis.scale(1 / s), ang * t).normalize();
    }

    private static Vector3f toV3f(Vec3 v) {
        return new Vector3f((float) v.x, (float) v.y, (float) v.z);
    }

    private static Vec3 toVec(Vector3f v) {
        return new Vec3(v.x(), v.y(), v.z());
    }
}
