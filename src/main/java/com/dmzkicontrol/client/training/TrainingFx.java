package com.dmzkicontrol.client.training;

import com.dmzkicontrol.client.encounter.EncBeams;
import com.dmzkicontrol.client.encounter.EncClient;
import com.dmzkicontrol.network.TrainBlastS2C;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * As rajadas dos treinos na tela, com o visual de ki do proprio DMZ: carregando na mao, voando, o estouro, e o
 * Makankosappo (carga na testa e o raio). O servidor manda onde e quando; aqui so desenha.
 */
public final class TrainingFx {
    private static final int[] PICCOLO = {0xFFFFF0, 0xFFE070, 0xFFA000};
    private static final int[] MAKANKO = {0xFFFFE8, 0xFFE04A, 0xB040FF};
    /** Genki Dama (5.3): branca e azul clara. */
    private static final int[] GENKI = {0xFFFFFF, 0xBFEFFF, 0x4FB8FF};
    /** Rajada azul do Goku (treinos da nave, 5.3). */
    private static final int[] BLUE = {0xF4FDFF, 0x8FD8FF, 0x2F7BFF};

    /** {@code extra} das rajadas CHARGE/FIRE escolhe a cor (0 = amarela, a do Piccolo). */
    private static int[] pal(TrainBlastS2C m) {
        if (m == null) return PICCOLO;
        return switch (m.extra()) {
            case 1 -> GENKI;
            case 2 -> BLUE;
            default -> PICCOLO;
        };
    }

    private static final class B {
        TrainBlastS2C charge, fire;
        long popAt = -1;
        Vec3 popPos;
        boolean popHit;
    }

    private static final Map<Integer, B> BLASTS = new HashMap<>();
    private static TrainBlastS2C beamCharge, beamFire;

    private TrainingFx() {}

    public static void onPacket(TrainBlastS2C m) {
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level == null ? 0 : mc.level.getGameTime();
        switch (m.kind()) {
            case TrainBlastS2C.CHARGE -> BLASTS.computeIfAbsent(m.id(), k -> new B()).charge = m;
            case TrainBlastS2C.FIRE -> BLASTS.computeIfAbsent(m.id(), k -> new B()).fire = m;
            case TrainBlastS2C.POP -> {
                B b = BLASTS.get(m.id());
                if (b == null) return;
                if (m.extra() == 0) {
                    BLASTS.remove(m.id());
                    return;
                }
                b.popAt = now;
                b.popPos = new Vec3(m.x(), m.y(), m.z());
                b.popHit = true;
            }
            case TrainBlastS2C.BEAM_CHARGE -> {
                beamCharge = m;
                beamFire = null;
            }
            case TrainBlastS2C.BEAM_FIRE -> {
                beamFire = m;
                beamCharge = null;
            }
            case TrainBlastS2C.CLEAR -> {
                BLASTS.clear();
                beamCharge = null;
                beamFire = null;
            }
            default -> {
            }
        }
    }

    /** Fora das lutas de cena o relogio dos bonecos de ki do DMZ nao anda sozinho: anda aqui. */
    public static void tick() {
        if (BLASTS.isEmpty() && beamCharge == null && beamFire == null) return;
        if (EncClient.state() == null) EncBeams.tick();
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        if (BLASTS.isEmpty() && beamCharge == null && beamFire == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            BLASTS.clear();
            beamCharge = null;
            beamFire = null;
            return;
        }
        double t = mc.level.getGameTime() + event.getPartialTick();
        for (Iterator<Map.Entry<Integer, B>> it = BLASTS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, B> en = it.next();
            B b = en.getValue();
            String key = "tr" + (en.getKey() % 32);
            if (b.popAt >= 0) {
                double age = t - b.popAt;
                if (age > 14) {
                    it.remove();
                    continue;
                }
                EncBeams.proj(key, EncBeams.EXPLOSION, b.popPos, new Vec3(0, 0, 1), 1.6f, pal(b.fire != null ? b.fire : b.charge), 0, (int) age);
                continue;
            }
            if (b.fire != null) {
                double age = t - b.fire.tick();
                Vec3 dir = new Vec3(b.fire.dx(), b.fire.dy(), b.fire.dz());
                Vec3 p = new Vec3(b.fire.x(), b.fire.y(), b.fire.z()).add(dir.scale(b.fire.speed() * Math.max(0, age)));
                if (b.fire.speed() * age > 52) {
                    it.remove();
                    continue;
                }
                EncBeams.proj(key, EncBeams.BLAST, p, dir, b.fire.size(), pal(b.fire), 0, (int) Math.max(0, age));
            } else if (b.charge != null) {
                // carregando na mao: cresce ate a hora de sair
                double left = b.charge.tick() - t;
                if (left < -40) {
                    it.remove();
                    continue;
                }
                float k = (float) Mth.clamp(1 - left / 14.0, 0.15, 1);
                Vec3 p = new Vec3(b.charge.x(), b.charge.y(), b.charge.z());
                EncBeams.proj(key, EncBeams.BLAST, p, new Vec3(0, 0, 1), b.charge.size() * k, pal(b.charge), 0, (int) (t % 1000));
            }
        }
        if (beamCharge != null) {
            double left = beamCharge.tick() - t;
            if (left < -10) beamCharge = null;
            else {
                // a carga na testa (segue a cabeca de quem atira), pulsando cada vez mais rapido
                Entity caster = mc.level.getEntity(beamCharge.extra());
                Vec3 p = caster != null ? caster.getPosition(event.getPartialTick()).add(0, caster.getBbHeight() * 0.92, 0)
                        : new Vec3(beamCharge.x(), beamCharge.y(), beamCharge.z());
                double pulse = 0.85 + 0.15 * Math.sin(t * (0.4 + 1.2 * Mth.clamp(1 - left / 50.0, 0, 1)));
                float size = (float) (beamCharge.size() * Mth.clamp(1 - left / 60.0, 0.2, 1) * pulse);
                EncBeams.proj("trmk", EncBeams.BLAST, p, new Vec3(0, 0, 1), size, MAKANKO, 0, (int) (t % 1000));
            }
        }
        if (beamFire != null) {
            double age = t - beamFire.tick();
            if (age > beamFire.extra()) beamFire = null;
            else {
                Vec3 dir = new Vec3(beamFire.dx(), beamFire.dy(), beamFire.dz());
                float len = (float) Math.min(44, 6 + age * 9);
                EncBeams.proj("trmkl", EncBeams.LASER, new Vec3(beamFire.x(), beamFire.y(), beamFire.z()), dir, beamFire.size(), MAKANKO, len, (int) age);
            }
        }
    }
}
