package com.dmzkicontrol.encounter;

import com.dmzkicontrol.encounter.EncScript.Beat;
import com.dmzkicontrol.encounter.EncScript.Cue;
import com.dmzkicontrol.encounter.EncScript.Key;
import com.dmzkicontrol.encounter.EncScript.Kind;
import com.dmzkicontrol.encounter.EncScript.Mode;
import com.dmzkicontrol.encounter.EncScript.MoveKind;
import com.dmzkicontrol.encounter.EncScript.Phase;

import java.util.List;

import static com.dmzkicontrol.encounter.EncScript.ALL;
import static com.dmzkicontrol.encounter.EncScript.BOSS;
import static com.dmzkicontrol.encounter.EncScript.DUO;
import static com.dmzkicontrol.encounter.EncScript.FUSED;
import static com.dmzkicontrol.encounter.EncScript.SELF;
import static com.dmzkicontrol.encounter.EncScripts.ZANZOKEN;
import static com.dmzkicontrol.encounter.EncScripts.d;

/**
 * Lances de dupla e de fusao em todas as lutas (4.37). So tocam para quem e daquele grupo
 * ({@link Beat#groups}); sozinho ou com 3-4 a luta continua igual.
 * <ul>
 *   <li>Dupla (2 jogadores), no comeco da luta e no comeco da ultima fase: um de cada lado do chefe e o chute
 *   duplo ao mesmo tempo; um segura o chefe por tras enquanto o outro carrega o Kamehameha; contra gigantes, os
 *   dois raios juntos.</li>
 *   <li>Fusao (Danca ou Potara do DMZ/Noea, o parceiro assiste montado): a fusao aparece de todos os lados mais
 *   rapido do que o chefe enxerga e termina com o Kamehameha a queima-roupa.</li>
 * </ul>
 */
final class EncDuo {
    private EncDuo() {}

    private static String cap(String id) {
        return "enc.dmzkicontrol.cap." + id;
    }

    static void weave(EncScript s) {
        if (s.phases.isEmpty()) return;
        BossStyle st = BossStyle.of(s.bossType);
        boolean giant = st != null && st.giant;
        int pick = Math.floorMod(s.id.hashCode(), 2);
        Phase first = s.phases.get(0);
        Phase last = first;
        for (Phase ph : s.phases) if (!ph.story) last = ph;

        insert(first, Math.min(1, first.beats.size()), p -> {
            if (giant) doubleBeam(p, 7.0);
            else if (pick == 0) pincer(p);
            else holdAndBlast(p);
        });
        if (last != first) {
            boolean holds = holds(last);
            insert(last, 0, p -> {
                if (giant) doubleBeam(p, 7.0);
                else if (pick == 0 && holds) pincer(p);
                else if (pick == 0) holdAndBlast(p);
                else doubleBeam(p, 1.6);
            });
        }
        insert(last, last == first ? Math.min(1, last.beats.size()) : 0, p -> fusionRush(p, giant));
    }

    /** A fase ja tem alguem segurando o chefe por tras (ex.: Makankosappo do Raditz). */
    private static boolean holds(Phase p) {
        for (Beat b : p.beats) for (EncScript.Ev e : b.evs) if ("clench".equals(e.pose)) return true;
        return false;
    }

    /** Monta as batidas numa fase de rascunho (com a mesma arena) e poe na fase de verdade, na posicao {@code at}. */
    private static void insert(Phase into, int at, java.util.function.Consumer<Phase> build) {
        Phase tmp = new Phase(into.at, null);
        tmp.distance = into.distance;
        tmp.lift = into.lift;
        build.accept(tmp);
        List<Beat> beats = tmp.beats;
        into.beats.addAll(Math.min(at, into.beats.size()), beats);
    }

    // ------------------------------------------------------------------ dupla

    /** Um de cada lado do chefe e o chute girando dos dois ao mesmo tempo (o chefe fica no meio). */
    static void pincer(Phase p) {
        double lift = p.lift;
        Beat q = p.beat(Kind.PROMPT, 96).caption(cap("duo_pincer")).groups(DUO);
        q.shot(0, 0, "mid", 4.4, 1.2, 0.8, "boss", 0, 1.4, 0, 0.95f, 3f)
                .shot(40, 0, "boss", 0.3, 3.4, -2.8, "boss", 0, 1.2, 0, 0.95f, -4f)
                .shot(60, 0, "boss", 0.2, 1.0, 3.6, "boss", 0, 1.5, 0, 0.8f, 6f);
        Cue l = q.cue(24, Mode.EACH, Key.LEFT, 5).only(0).lead(14).hurt(0.03f);
        l.onHit(0, SELF).fx("afterimage", 8).move(MoveKind.ABS, 1.8, lift + 0.2, 0.1, 1f).pose("dbz_guard", 24).snd(ZANZOKEN, 0.9f, 1.1f);
        l.onMiss(0, SELF).pose("hit_recoil", 10).impact(1);
        Cue r = q.cue(24, Mode.EACH, Key.RIGHT, 5).only(1).lead(14).hurt(0.03f);
        r.onHit(0, SELF).fx("afterimage", 8).move(MoveKind.ABS, -1.8, lift + 0.2, 0.1, 1f).pose("dbz_guard", 24).snd(ZANZOKEN, 0.9f, 0.95f);
        r.onMiss(0, SELF).pose("hit_recoil", 10).impact(1);
        q.ev(34, BOSS).boss("hurt_left");
        q.ev(42, BOSS).boss("hurt_right");
        Cue k = q.cue(54, Mode.ALL, Key.ATTACK, 6).lead(18).syncDmg(0.06f).hurt(0.05f);
        k.onHit(0, SELF).pose("sx_spin_heel", 14).fx("afterimage", 8).snd(ZANZOKEN, 0.7f, 1.2f);
        k.onSync(7, BOSS).fx("impact_star", 14).size(2.2f).impact(3).shake(4.5f).boss("hurt_top2").snd(d("critic_punch2"), 1.2f, 0.7f);
        k.onSync(9, BOSS).fx("shockwave", 16).size(1.6f);
        k.onPartial(7, BOSS).fx("impact_star", 10).size(1.3f).impact(2).shake(2.5f).boss("hurt_left").shove(1f).snd(d("critic_punch1"));
        k.onMiss(0, BOSS).boss("attack:in2");
        k.onMiss(2, SELF).pose("base.flyback", 14).impact(2).move(MoveKind.OFFSET, 0, 0.6, 3, 0.4f);
        q.ev(80, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 14);
        q.ev(80, BOSS).boss("reset").move(MoveKind.ABS, 0, lift, 0, 0.3f);
    }

    /** O 1o segura o chefe por tras; o 2o carrega o Kamehameha e solta quando o 1o escapa no ultimo instante. */
    static void holdAndBlast(Phase p) {
        double lift = p.lift;
        Beat b = p.beat(Kind.CINE, 60).groups(DUO);
        b.shot(0, 0, "group", 1.4, 1.2, 3.2, "group", 0, 1.4, 0, 0.85f, 3f)
                .shot(22, 0, "boss", 0.4, 1.5, -2.2, "boss", 0, 1.4, 0, 0.75f, -4f)
                .shot(40, 8, "mid", 6, 1.6, 1.5, "boss", 0, 1.4, 0, 1.0f, 5f);
        b.ev(0, 0).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.9f).move(MoveKind.ABS, 0, lift, -1.0, 1f).pose("clench", 60);
        b.ev(6, 0).impact(2).shake(2f).snd(d("block3"));
        b.ev(8, BOSS).boss("hurt_down");
        b.ev(10, 1).pose("ki.kameha_cast", 50).fx("kame_charge", 50).size(0.9f).snd(d("ki_kame_charge"), 1f, 1.1f);
        b.ev(30, BOSS).boss("attack:dmz").shake(1f);

        Beat m = p.beat(Kind.MASH, 160).caption(cap("duo_hold")).tug(0.011f, 0.045f).start(0.45f).surge(50, 80).surge(108, 138).groups(DUO);
        m.shot(0, 0, "mid", 6, 1.2, 1.2, "mid", 0, 1.5, 0, 1.0f, 4f)
                .shot(60, 20, "boss", -0.8, 1.6, 2.4, "boss", 0, 1.6, 0, 0.8f, -5f)
                .shot(116, 16, "group", 1.0, 0.8, 3.0, "group", 0, 1.6, 0, 0.8f, 6f);
        m.ev(0, 0).pose("clench", 160);
        m.ev(0, 1).pose("ki.kameha_cast", 160).fx("kame_charge", 160).size(1f);
        m.ev(50, BOSS).boss("attack:dmz").shake(2f);
        m.ev(108, BOSS).boss("attack:dmz").shake(2.6f);
        Beat win = m.onWin(70, 0.07f);
        win.shot(0, 0, "mid", 5.5, 1.4, 1.0, "mid", 0, 1.5, 0, 1.0f, 5f)
                .shot(26, 10, "boss", 2.0, 1.0, -3.4, "boss", 0, 1.4, 0, 0.95f);
        win.ev(0, 0).pose("dodge", 10).fx("afterimage", 8).move(MoveKind.OFFSET, 2.6, 0.6, 0.6, 1f).snd(ZANZOKEN, 1f, 1.2f);
        win.ev(2, 1).pose("ki.kameha_fire", 30).fx("dmz_beam", 30, BOSS).size(1.4f).impact(3).shake(4f).snd(d("ki_kame_fire"), 1.2f, 0.9f);
        win.ev(5, BOSS).fx("impact_star", 14).size(2f).boss("knocked_out").shove(2f).snd(d("ki_explosion_impact"), 1.2f, 0.7f);
        win.ev(50, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 18);
        win.ev(50, BOSS).boss("reset").move(MoveKind.ABS, 0, lift, 0, 0.2f);
        Beat lose = m.onLose(50, 0.10f);
        lose.shot(0, 0, "group", 3, 2, 6, "group", 0, 1.2, 0, 1.1f);
        lose.ev(0, BOSS).fx("aura_burst", 16).impact(2).shake(3f).boss("attack:dmz");
        lose.ev(0, ALL).pose("base.flyback", 26).move(MoveKind.OFFSET, 0, 1, 5, 0.35f).snd(d("knockback_character"));
        lose.ev(30, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 16);
        lose.ev(30, BOSS).boss("reset").move(MoveKind.ABS, 0, lift, 0, 0.2f);
    }

    /** Os dois raios juntos contra o golpe do chefe (os gigantes, que nao da para segurar). */
    static void doubleBeam(Phase p, double faceH) {
        int from = p.beats.size();
        EncSagaScripts.beamDuel(p, EncSagaScripts.Style.KAME, 150, 0.010f, false, 0.07f, faceH);
        for (int i = from; i < p.beats.size(); i++) p.beats.get(i).groups(DUO);
        if (p.beats.size() > from + 1) p.beats.get(from + 1).caption(cap("duo_beam"));
    }

    // ------------------------------------------------------------------ fusao

    /** A fusao aparece dos quatro lados mais rapido do que o chefe enxerga e solta o Kamehameha colado nele. */
    static void fusionRush(Phase p, boolean giant) {
        double lift = p.lift;
        // gigante: os golpes vao no peito e na cabeca dele, mais longe do centro
        double wide = giant ? 2.0 : 1.0, up = giant ? 3.2 : 0.0;
        Beat b = p.beat(Kind.CINE, 40).groups(FUSED);
        b.shot(0, 0, "p0", 0.4, 1.6, 2.2, "p0", 0, 1.5, 0, 0.6f, 4f)
                .shot(22, 6, "boss", 1.0, 1.4, 2.6, "boss", 0, 1.5, 0, 0.8f, -4f);
        b.ev(0, 0).fx("aura_burst", 20).size(1.4f).impact(2).shake(2.5f).pose("evs.rage_scream", 16).snd(d("aura_start"), 1.1f, 0.9f);
        b.ev(4, 0).fx("rage", 30);
        b.ev(22, BOSS).boss("hurt_down").shake(1f);

        Beat q = p.beat(Kind.PROMPT, 126).caption(cap("fused_rush")).groups(FUSED);
        q.shot(0, 0, "boss", 2.6, 1.4, 2.2, "boss", 0, 1.4, 0, 0.9f, 4f)
                .shot(46, 0, "boss", -2.6, 2.4, 1.2, "boss", 0, 1.6, 0, 0.9f, -5f)
                .shot(84, 0, "mid", 4.6, 1.2, 0.8, "boss", 0, 1.4, 0, 0.95f, 3f);
        // {tempo, x, y, z, tecla, golpe, contato, reacao}
        Object[][] hits = {
                {20, 1.7, 0.2, 0.2, Key.RIGHT, "sx_spin_heel", 7, "hurt_right"},
                {38, -1.7, 0.2, 0.2, Key.LEFT, "sx_spin_backfist", 7, "hurt_left"},
                {56, 0.0, 2.4, 0.4, Key.UP, "sx_axe_kick", 8, "hurt_top"},
                {74, 0.4, 0.2, -1.7, Key.DOWN, "dbz_flying_kick", 5, "hurt_top2"},
        };
        for (Object[] h : hits) {
            int t = (int) h[0];
            Cue c = q.cue(t, Mode.EACH, (Key) h[4], 5).lead(12).dmg(0.012f).hurt(0.03f);
            c.tell(-8, SELF).fx("afterimage", 8).move(MoveKind.ABS, (double) h[1] * wide, lift + up + (double) h[2] * (giant ? 1.8 : 1.0), (double) h[3] * wide, 1f).snd(ZANZOKEN, 0.9f, 1.2f);
            c.onHit(0, SELF).pose((String) h[5], 14);
            c.onHit((int) h[6], BOSS).fx("impact_star", 10).size(1.6f).impact(2).shake(2.2f).boss((String) h[7]).snd(d("critic_punch1"), 1f, 1.1f);
            c.onMiss(0, BOSS).boss("attack:in2");
            c.onMiss(2, SELF).pose("base.flyback", 12).impact(1).move(MoveKind.OFFSET, 0, 0.4, 2, 0.4f);
        }
        Cue k = q.cue(102, Mode.EACH, Key.ATTACK, 6).lead(16).dmg(0.04f).hurt(0.04f);
        k.tell(-16, SELF).move(MoveKind.ABS, 0, lift + 0.2 + up, 1.6 * wide + (giant ? 1.5 : 0), 1f).fx("afterimage", 8).pose("ki.kameha_cast", 16).snd(ZANZOKEN, 0.8f, 1f);
        k.tell(-14, SELF).fx("kame_charge", 14).size(1.1f).snd(d("ki_kame_charge"), 1f, 1.2f);
        k.onHit(0, SELF).pose("ki.kameha_fire", 22).fx("dmz_beam", 22, BOSS).size(1.6f).impact(3).shake(4.5f).snd(d("ki_kame_fire"), 1.2f, 0.8f);
        k.onHit(3, BOSS).boss("knocked_out").fx("impact_star", 16).size(2.4f).shove(3f).snd(d("ki_explosion_impact"), 1.3f, 0.7f);
        k.onMiss(0, BOSS).fx("aura_burst", 12).boss("attack:dmz");
        k.onMiss(2, SELF).pose("base.flyback", 16).impact(2).move(MoveKind.OFFSET, 0, 0.8, 4, 0.35f);
        q.ev(118, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("dbz_guard", 14);
        q.ev(118, BOSS).boss("reset").move(MoveKind.ABS, 0, lift, 0, 0.2f);
    }
}
