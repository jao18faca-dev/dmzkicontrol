package com.dmzkicontrol.encounter;

import com.dmzkicontrol.encounter.EncScript.Beat;
import com.dmzkicontrol.encounter.EncScript.Cue;
import com.dmzkicontrol.encounter.EncScript.Key;
import com.dmzkicontrol.encounter.EncScript.Kind;
import com.dmzkicontrol.encounter.EncScript.Mode;
import com.dmzkicontrol.encounter.EncScript.MoveKind;
import com.dmzkicontrol.encounter.EncScript.Phase;

import static com.dmzkicontrol.encounter.EncScript.ALL;
import static com.dmzkicontrol.encounter.EncScript.BOSS;
import static com.dmzkicontrol.encounter.EncScript.OTHERS;
import static com.dmzkicontrol.encounter.EncScript.SELF;
import static com.dmzkicontrol.encounter.EncSagaScripts.eyes;
import static com.dmzkicontrol.encounter.EncSagaScripts.face;
import static com.dmzkicontrol.encounter.EncSagaScripts.together;
import static com.dmzkicontrol.encounter.EncScripts.PUNCH;
import static com.dmzkicontrol.encounter.EncScripts.ZANZOKEN;
import static com.dmzkicontrol.encounter.EncScripts.d;
import static com.dmzkicontrol.encounter.EncScripts.dodge;

/**
 * O fim de cada luta como foi no anime, no lugar do combo com martelo que era igual em todas: a cabecada do Gohan
 * no Raditz, as costas do Nappa, o Kaioken x4 no Vegeta, o punho do Oozaru, as poses do Ginyu, a cauda do Freeza,
 * a rajada do Gohan, o Taiyoken do Cell, a espada do Dabura, a barriga do Boo, a traicao do Freeza Dourado, o golpe
 * mortal do Hit, a foice do Black, o Zamasu imortal, o Eraser Blow do Broly, o Ultra Ego, o olho do Granolah, as
 * poses do Gamma e o Cell Max contido. Contatos: golpe do jogador = tick do clipe + 2; do chefe = tick do clipe.
 */
final class EncFinales {
    private EncFinales() {}

    private static String cap(String id) {
        return "enc.dmzkicontrol.cap." + id;
    }

    /** O chefe volta ao lugar depois da sequencia. */
    private static void recover(Phase p, int craterAt) {
        Beat a = p.beat(Kind.CINE, 32);
        a.shot(0, 0, "boss", 1.3, 0.6, -2.6, "boss", 0, 1.0, 0, 0.8f)
                .shot(16, 10, "group", 0, 2.2, 4, "boss", 0, 1.2, 0, 0.95f);
        if (craterAt >= 0) a.ev(craterAt, BOSS).fx("crater", 20).size(0.9f).shake(1f);
        a.ev(16, BOSS).boss("reset").move(MoveKind.ABS, 0, p.lift, 0, 0.12f);
        a.ev(16, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("dbz_guard", 14);
    }

    private static void miss(Cue c) {
        c.onMiss(0, BOSS).boss("attack:in2");
        c.onMiss(2, SELF).pose("base.flyback", 14).fx("impact_star", 7).impact(1).shake(1.5f)
                .move(MoveKind.OFFSET, 0, 0.6, 2.6, 0.45f).snd(d("critic_punch1"));
    }

    // ================================================================== Saga Saiyajin

    /** Raditz: ele joga o Goku longe com as costas da mao e o Gohan, com raiva, acerta a cabecada no peito. */
    static void raditzHeadbutt(Phase p) {
        Beat b = p.beat(Kind.CINE, 44);
        b.shot(0, 0, "mid", 4.6, 1.2, 1.0, "mid", 0, 1.4, 0, 0.95f, 4f);
        b.ev(4, ALL).move(MoveKind.CLOSE, 1.6, 0, 0, 0.8f);
        b.ev(6, BOSS).boss("attack:bx_swat");
        b.ev(13, 0).fx("impact_star", 8).size(1f).impact(2).shake(2f).snd(d("critic_punch1"));
        b.ev(14, 0).pose("base.flyback", 18).move(MoveKind.OFFSET, 0, 0.6, 3.4, 0.45f);
        eyes(b, 26, 6f);
        b.ev(26, ALL).fx("rage", 30).pose("evs.rage_scream", 16).shake(2f).snd(d("aura_start"), 1f, 1.1f);
        Beat q = p.beat(Kind.PROMPT, 72).caption(cap("rage"));
        q.shot(0, 0, "mid", 5.0, 0.6, 0.6, "mid", 0, 1.4, 0, 0.95f, 5f)
                .shot(34, 0, "boss", 1.6, 1.2, 2.0, "boss", 0, 1.3, 0, 0.75f, -6f);
        Cue c = together(q, 30, Key.ATTACK, 0.10f);
        c.onHit(0, SELF).pose("dbz_fly_dash_loop", 10).fx("afterimage", 8).move(MoveKind.CLOSE, 1.0, 0.3, 0, 1f).snd(ZANZOKEN, 0.9f, 0.8f);
        c.onSync(3, BOSS).fx("impact_star", 14).size(2.2f).impact(3).shake(4.5f).boss("hurt_top2")
                .move(MoveKind.ABS, 0, p.lift + 0.6, -4.5, 0.45f).snd(d("critic_punch2"), 1.2f, 0.7f);
        c.onSync(4, BOSS).fx("shockwave", 14).size(1.4f);
        c.onPartial(3, BOSS).fx("impact_star", 10).size(1.3f).impact(2).shake(2.5f).boss("hurt_top2").shove(1f).snd(d("critic_punch1"));
        miss(c);
        q.ev(52, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 14);
        recover(p, -1);
    }

    /**
     * Nappa x Goku com Kaioken: o Nappa nao consegue encostar (o Goku desvia quase sem sair do lugar), o Goku
     * lanca ele para cima, ele cai de costas, e a explosao vem do alto.
     */
    static void nappaKaioken(Phase p) {
        Beat b = p.beat(Kind.CINE, 30);
        eyes(b, 0, -5f);
        b.shot(14, 0, "group", 0.6, 1.0, 2.6, "boss", 0, 1.6, 0, 0.85f, 3f);
        b.ev(2, ALL).fx("rage", 28).shake(1.5f).snd(d("aura_start"), 1f, 1.3f);
        Beat q = p.beat(Kind.PROMPT, 150).caption(cap("dodge"));
        q.shot(0, 0, "mid", 4.2, 1.0, 0.6, "mid", 0, 1.5, 0, 0.95f, 4f)
                .shot(96, 0, "boss", 1.4, 0.0, 2.2, "boss", 0, 3.0, 0, 0.9f, -5f);
        int[] ts = {24, 46, 68};
        for (int i = 0; i < ts.length; i++) {
            Cue c = q.cue(ts[i], Mode.TURN, Key.DODGE, 4).lead(12).hurt(0.05f);
            c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.3, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 0.9f);
            c.tell(-3, BOSS).boss("attack:in3");
            // desvia de lado, curto: o golpe passa rente
            c.onHit(0, SELF).pose("dodge", 8).fx("afterimage", 8).move(MoveKind.OFFSET, i % 2 == 0 ? 0.9 : -0.9, 0, 0, 1f).snd(ZANZOKEN, 0.6f, 1.3f);
            c.onHit(10, SELF).move(MoveKind.OFFSET, i % 2 == 0 ? -0.9 : 0.9, 0, 0, 0.4f);
            c.onMiss(0, SELF).pose("base.flyback", 14).fx("impact_star", 8).impact(2).shake(2f).move(MoveKind.OFFSET, 0, 0.6, 3, 0.4f).snd(d("critic_punch1"));
            c.onMiss(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        }
        Cue up = together(q, 100, Key.JUMP, 0.05f);
        up.onHit(0, SELF).pose("dbz_rising_uppercut", 16).fx("afterimage", 8).move(MoveKind.CLOSE, 1.24, 0, 0, 1f);
        up.onSync(6, BOSS).fx("impact_star", 12).size(1.9f).impact(3).shake(3.5f).boss("hurt_top")
                .move(MoveKind.ABS, 0, p.lift + 6, 0.5, 0.35f).snd(d("critic_punch2"), 1f, 0.9f);
        up.onPartial(6, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_top").move(MoveKind.ABS, 0, p.lift + 3, 0.5, 0.35f);
        miss(up);
        // cai de costas no chao e a explosao vem do alto
        q.ev(122, BOSS).boss("knocked_out").move(MoveKind.ABS, 0, 0, 0.5, 0.55f);
        q.ev(128, BOSS).fx("crater", 34).size(1.6f).impact(2).shake(4f).snd(d("ki_explosion_impact"), 1.1f, 0.7f);
        q.ev(132, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 14);
        Beat e = p.beat(Kind.CINE, 40);
        e.shot(0, 0, "group", 0, 3.0, 6, "boss", 0, 0.6, 0, 1.05f);
        e.ev(6, BOSS).fx("sky_explosion", 30).size(1.6f).impact(2).shake(3.5f).snd(d("ki_explosion_impact"), 1.3f, 0.6f);
        e.ev(26, BOSS).boss("reset").move(MoveKind.ABS, 0, p.lift, 0, 0.12f);
    }

    /** Vegeta: ele cobre o grupo de rajadas, o grupo rebate todas e entra com o Kaioken x4 no estomago. */
    static void vegetaKaioken(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 130).caption(cap("deflect"));
        q.shot(0, 0, "boss", 0.8, 2.0, -1.6, "group", 0, 1.0, 0, 0.85f, 3f)
                .shot(70, 0, "group", 0.4, 1.0, 2.2, "group", 0, 1.5, 0, 0.75f, -4f)
                .shot(96, 0, "boss", 1.7, 0.5, 1.3, "boss", 0, 1.1, 0, 0.72f, 7f);
        int[] ts = {22, 38, 54};
        for (int i = 0; i < ts.length; i++) {
            Cue c = q.cue(ts[i], Mode.EACH, Key.ATTACK, 4).lead(14).hurt(0.03f);
            c.tell(-9, BOSS).fx("kiblast", 9, SELF).size(0.9f).snd(d("kiblast_shoot"), 0.9f, 0.9f + i * 0.08f).boss("attack");
            c.onHit(0, SELF).pose("combat.one_handed_uppercut_right", 9).fx("deflect_spark", 8).snd(d("parry"), 1f, 1f + i * 0.05f);
            c.onMiss(0, SELF).fx("burst", 10).size(0.7f).pose("hit_recoil", 10).impact(1).shake(2f).snd(d("ki_explosion_impact"), 0.8f, 1.1f);
        }
        q.ev(72, ALL).fx("rage", 34).pose("evs.rage_scream", 12).shake(2f).snd(d("aura_start"), 1f, 1.2f);
        Cue g = together(q, 100, Key.ATTACK, 0.10f);
        g.onHit(0, SELF).pose("dbz_gut_punch", 30).fx("afterimage", 8).move(MoveKind.CLOSE, 1.74, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1f);
        g.onSync(6, BOSS).fx("impact_star", 16).size(2.3f).impact(3).shake(4.5f).boss("hurt_down").snd(d("critic_punch2"), 1.3f, 0.6f);
        g.onSync(8, BOSS).fx("blast_behind", 16).size(1.2f);
        g.onSync(16, BOSS).move(MoveKind.ABS, 0, p.lift + 0.5, -5, 0.3f);
        g.onPartial(6, BOSS).fx("impact_star", 10).size(1.4f).impact(2).shake(2.5f).boss("hurt_down").snd(d("critic_punch1"));
        miss(g);
        // o Ataque Kaioken (tecnica do DMZ): aura vermelha e a sequencia inteira de golpes ate ele voar longe
        Beat k = p.beat(Kind.CINE, 60);
        k.shot(0, 0, "mid", 4.8, 1.0, 0.6, "mid", 0, 1.5, 0, 0.95f, 5f)
                .shot(30, 0, "boss", 1.6, 1.0, 1.6, "boss", 0, 1.3, 0, 0.75f, -6f);
        k.ev(0, ALL).fx("rage", 50).move(MoveKind.CLOSE, 1.6, 0, 0, 1f).pose("skp.kaioken_attack", 46).snd(d("aura_start"), 1f, 1.4f);
        for (int i = 0; i < 5; i++) {
            k.ev(8 + i * 7, BOSS).fx("dmz_impact", 8).size(1f + 0.15f * i).boss(com.dmzkicontrol.encounter.EncScripts.HURTS[i % 6])
                    .impact(i == 4 ? 3 : 1).shake(1.2f + 0.5f * i).snd(i == 4 ? d("critic_punch2") : d("critic_punch1"), 1f, 0.8f + i * 0.05f);
        }
        k.ev(40, BOSS).move(MoveKind.ABS, 0, p.lift + 1, -6, 0.5f).boss("knocked_out").fx("dmz_shockwave", 14).size(2.4f);
        recover(p, -1);
    }

    /** Oozaru: agarra um no punho e aperta; quem foi pego se solta, os outros atiram no rosto dele. */
    static void ozaruCrush(Phase p) {
        Beat b = p.beat(Kind.CINE, 34);
        b.shot(0, 0, "group", 0.4, 0.2, 4.2, "boss", 0, 3.4, 0, 1.15f, 4f)
                .shot(18, 0, "p0", 1.6, 1.2, 2.4, "p0", 0, 1.4, 0, 0.8f, -6f);
        b.ev(2, BOSS).boss("attack:bx_swat").snd(d("ki_explosion_charge"), 0.6f, 0.4f);
        b.ev(9, BOSS).fx("grab", 190, 0);
        b.ev(10, 0).pose("tremble", 180).impact(2).shake(2.5f).snd(d("block3"), 1f, 0.6f);
        Beat m = p.beat(Kind.MASH, 150).caption(cap("break_free")).tug(0.012f, 0.05f).start(0.42f).surge(50, 80).surge(100, 128);
        m.shot(0, 0, "p0", 1.6, 1.0, 1.8, "p0", 0, 1.4, 0, 0.75f, 6f)
                .shot(70, 16, "group", 0, 0.4, 5, "boss", 0, 3.4, 0, 1.1f, -4f);
        m.ev(0, 0).fx("charge", 150);
        m.ev(50, BOSS).boss("attack:bx_roar").shake(2f);
        m.ev(100, BOSS).boss("attack:bx_roar").shake(2.5f);
        m.ev(0, 1).pose("dbz_ki_volley_loop", 150).n(2, 4);
        m.ev(0, OTHERS).pose("dbz_ki_volley_loop", 150).n(3, 4);
        for (int k = 0; k < 5; k++) {
            m.ev(16 + k * 26, 1).fx("kiblast", 9, BOSS).size(0.9f).snd(d("kiblast_shoot"), 0.7f, 1.1f).n(2, 4);
            m.ev(25 + k * 26, BOSS).fx("burst", 8).size(0.8f).shake(0.6f).n(2, 4);
        }
        Beat win = m.onWin(44, 0.06f);
        win.shot(0, 0, "group", 0.6, 0.6, 4.6, "boss", 0, 3.0, 0, 1.1f, 5f);
        win.ev(0, 0).fx("aura_burst", 16).size(1.2f).impact(3).shake(3f).pose("evs.rage_scream", 12).snd(d("aura_start"), 1f, 1f);
        win.ev(2, BOSS).boss("hurt_top");
        win.ev(4, 0).move(MoveKind.LANE, 0, 0, 0, 0.35f);
        win.ev(26, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 16);
        Beat lose = m.onLose(44, 0.10f);
        lose.ev(0, 0).impact(3).shake(4f).snd(d("critic_punch2"), 1f, 0.5f);
        lose.ev(6, BOSS).boss("attack:bx_swat");
        lose.ev(13, 0).pose("base.flyback", 26).move(MoveKind.OFFSET, 0, -1, 6, 0.4f).snd(d("knockback_character"));
        lose.ev(30, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 14);
    }

    /** O rabo cortado: o gigante tomba para tras e o chao treme. */
    static void ozaruFall(Phase p) {
        Beat b = p.beat(Kind.CINE, 56);
        b.shot(0, 0, "group", 0, 0.3, 6, "boss", 0, 3.2, 0, 1.15f, 3f)
                .shot(30, 0, "mid", 14, 2.0, 2, "boss", 0, 1.2, 0, 1.1f);
        b.ev(0, BOSS).boss("attack:bx_roar").shake(2f).snd(d("ki_explosion_charge"), 1f, 0.3f);
        b.ev(24, BOSS).boss("knocked_out").move(MoveKind.ABS, 0, 0, -2.5, 0.2f);
        b.ev(34, BOSS).fx("crater", 50).size(3.0f).impact(3).shake(5f).snd(d("ki_explosion_impact"), 1.4f, 0.4f);
        b.ev(36, BOSS).fx("shockwave", 20).size(3.0f);
        b.ev(48, BOSS).boss("reset").move(MoveKind.ABS, 0, p.lift, 0, 0.12f);
    }

    // ================================================================== Namekusei

    /** Ginyu: as poses da Forca Ginyu; o grupo nao espera terminar. */
    static void ginyuPoses(Phase p) {
        Beat b = p.beat(Kind.CINE, 46);
        b.shot(0, 0, "boss", 0.2, 0.4, 3.4, "boss", 0, 1.6, 0, 0.9f, -6f)
                .shot(22, 0, "boss", -1.6, 2.6, 2.4, "boss", 0, 1.2, 0, 0.8f, 7f);
        b.ev(2, BOSS).boss("attack:bx_hero_pose").fx("aura_burst", 12).size(0.7f).snd(d("aura_start"), 0.8f, 1.4f);
        b.ev(22, BOSS).boss("attack:bx_double_arms").shake(0.6f);
        b.ev(24, ALL).pose("dbz_guard", 20);
        Beat q = p.beat(Kind.PROMPT, 90).caption(cap("counter"));
        q.shot(0, 0, "mid", 4.4, 1.2, 0.4, "mid", 0, 1.5, 0, 0.95f, 4f)
                .shot(46, 0, "boss", 2.0, 3.2, 1.6, "boss", 0, 0.6, 0, 1.0f, -7f);
        q.ev(8, BOSS).boss("attack:bx_hero_pose");
        Cue c = together(q, 22, Key.ATTACK, 0.07f);
        c.onHit(0, SELF).pose("sx_dropkick", 14).fx("afterimage", 8).move(MoveKind.CLOSE, 1.6, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1.2f);
        c.onSync(6, BOSS).fx("impact_star", 14).size(2f).impact(3).shake(4f).boss("hurt_top")
                .move(MoveKind.ABS, 0, p.lift + 2.5, -3, 0.4f).snd(d("critic_punch2"), 1.1f, 0.8f);
        c.onPartial(6, BOSS).fx("impact_star", 9).size(1.3f).impact(2).boss("hurt_top").shove(1f);
        miss(c);
        Cue d2 = together(q, 58, Key.DOWN, 0.05f);
        d2.onHit(0, SELF).pose("sx_axe_kick", 14).fx("afterimage", 8).move(MoveKind.CLOSE, 1.5, 1.2, 0, 1f).snd(ZANZOKEN, 0.8f, 1.3f);
        d2.onSync(8, BOSS).fx("impact_star", 14).size(1.9f).impact(3).shake(4.5f).boss("knocked_out")
                .move(MoveKind.ABS, 0, 0, -3, 0.6f).snd(d("ki_explosion_impact"), 1.1f, 0.8f);
        d2.onSync(14, BOSS).fx("crater", 34).size(1.5f);
        d2.onPartial(8, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_down");
        miss(d2);
        q.ev(78, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        recover(p, -1);
    }

    /**
     * Freeza 1a forma: aparece atras de um e prende pelo pescoco com a cauda; solto, o grupo devolve a joelhada no
     * peito e o tapa (o Goku no Freeza).
     */
    static void friezaTail(Phase p) {
        Beat b = p.beat(Kind.CINE, 30);
        b.shot(0, 0, "mid", 5, 1.3, 1.2, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(16, 0, "p0", 0.5, 1.7, -1.4, "p0", 0, 1.5, 0, 0.6f, -6f);
        b.ev(0, BOSS).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.9f).moveTo(0, 0, 0, -1.1, 1f);
        b.ev(8, BOSS).boss("attack:bx_tail_whip");
        b.ev(13, BOSS).fx("grab", 180, 0);
        b.ev(14, 0).pose("tremble", 170).impact(2).shake(1.8f).snd(d("block3"));
        Beat m = p.beat(Kind.MASH, 140).caption(cap("break_free")).tug(0.012f, 0.05f).start(0.42f).surge(46, 76);
        m.shot(0, 0, "p0", 1.4, 1.2, 1.4, "p0", 0, 1.5, 0, 0.7f, 6f)
                .shot(70, 16, "boss", -1.2, 2.0, -1.6, "p0", 0, 1.3, 0, 0.85f, -4f);
        m.ev(0, 0).fx("charge", 140);
        m.ev(0, 1).pose("dbz_ki_volley_loop", 140).n(2, 4);
        m.ev(0, OTHERS).pose("dbz_ki_volley_loop", 140).n(3, 4);
        for (int k = 0; k < 4; k++) {
            m.ev(18 + k * 30, 1).fx("kiblast", 8, BOSS).size(0.7f).snd(d("kiblast_shoot"), 0.7f, 1.2f).n(2, 4);
            m.ev(26 + k * 30, BOSS).fx("burst", 8).size(0.5f).shake(0.5f).boss("block").n(2, 4);
        }
        Beat win = m.onWin(30, 0.04f);
        win.ev(0, 0).fx("aura_burst", 14).impact(2).shake(2.5f).snd(d("aura_start"), 1f, 1.1f);
        win.ev(2, BOSS).boss("hurt_top").shove(0.8f);
        win.ev(6, ALL).move(MoveKind.LANE, 0, 0, 0, 0.35f).pose("dbz_guard", 16);
        Beat lose = m.onLose(40, 0.08f);
        lose.ev(0, BOSS).boss("attack:bx_tail_whip");
        lose.ev(6, 0).pose("base.flyback", 26).impact(2).shake(3f).move(MoveKind.OFFSET, 0, 1, 6, 0.4f).snd(d("knockback_character"));
        lose.ev(30, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 10);

        Beat q = p.beat(Kind.PROMPT, 86).caption(cap("counter"));
        q.shot(0, 0, "boss", 1.6, 0.6, 1.4, "boss", 0, 1.2, 0, 0.75f, 6f)
                .shot(44, 0, "boss", -1.4, 1.4, 1.6, "boss", 0, 1.5, 0, 0.7f, -5f);
        Cue knee = together(q, 22, Key.ATTACK, 0.04f);
        knee.onHit(0, SELF).pose("dbz_gut_punch", 20).fx("afterimage", 8).move(MoveKind.CLOSE, 1.74, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1f);
        knee.onSync(6, BOSS).fx("impact_star", 14).size(1.8f).impact(3).shake(3.5f).boss("hurt_down").snd(d("critic_punch2"), 1.1f, 0.8f);
        knee.onPartial(6, BOSS).fx("impact_star", 9).size(1.1f).impact(2).boss("hurt_down");
        miss(knee);
        // o tapa: mao aberta no rosto, a cabeca vira
        Cue slap = together(q, 52, Key.LEFT, 0.04f);
        slap.onHit(0, SELF).pose("mc_hook", 10).move(MoveKind.CLOSE, 1.30, 0, 0, 0.9f);
        slap.onSync(4, BOSS).fx("impact_star", 10).size(1.2f).impact(2).shake(2f).boss("hurt_right").snd(d("punch3"), 1.1f, 1.3f);
        slap.onPartial(4, BOSS).fx("impact_star", 7).size(0.8f).impact(1).boss("hurt_right");
        miss(slap);
        q.ev(72, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        recover(p, -1);
    }

    /**
     * Freeza 3a forma: a rajada sem parar do Gohan. Tudo explode em fumaca, e ele sai dela sem um arranhao.
     */
    static void gohanBarrage(Phase p) {
        Beat b = p.beat(Kind.CINE, 26);
        eyes(b, 0, 6f);
        b.shot(12, 0, "group", 1.2, 1.0, 3.0, "group", 0, 1.5, 0, 0.85f, -4f);
        b.ev(0, ALL).fx("rage", 26).pose("evs.rage_scream", 14).shake(2f).snd(d("aura_start"), 1f, 1.2f);
        Beat m = p.beat(Kind.MASH, 150).caption(cap("mash")).tug(0.011f, 0.04f).start(0.5f).surge(60, 90);
        m.shot(0, 0, "group", 1.0, 0.8, 3.2, "boss", 0, 1.4, 0, 0.9f, 4f)
                .shot(50, 16, "mid", 6, 1.4, 1, "mid", 0, 1.4, 0, 1.0f)
                .shot(100, 16, "boss", 1.4, 1.6, 2.4, "group", 0, 1.3, 0, 0.9f, -5f);
        m.ev(0, ALL).pose("dbz_ki_volley_loop", 150);
        for (int k = 0; k < 14; k++) {
            m.ev(4 + k * 10, ALL).fx("kiblast", 7, BOSS).size(0.75f).snd(d("kiblast_shoot"), 0.6f, 1.0f + (k % 3) * 0.1f);
            m.ev(11 + k * 10, BOSS).fx("burst", 8).size(0.7f + k * 0.04f).shake(0.5f);
        }
        m.ev(60, BOSS).boss("attack:bx_finger_beam").fx("deathbeam", 4, ALL).size(0.6f).snd(d("laserbeam"), 0.7f, 1.6f);
        Beat win = m.onWin(60, 0.06f);
        win.shot(0, 0, "group", 0, 2.2, 6, "boss", 0, 1.4, 0, 1.05f);
        win.ev(0, BOSS).fx("sky_explosion", 34).size(1.8f).impact(2).shake(3.5f).snd(d("ki_explosion_impact"), 1.2f, 0.7f);
        win.ev(0, ALL).pose("base.fly_idle", 30);
        // a fumaca abaixa: ele esta inteiro
        face(win, 36, 6, 1.6, -4f);
        win.ev(40, BOSS).boss("attack:bx_glare").shake(1f);
        win.ev(48, ALL).pose("dbz_guard", 12);
        Beat lose = m.onLose(44, 0.10f);
        lose.ev(0, BOSS).boss("attack:bx_finger_beam").fx("deathbeam", 4, ALL).size(0.8f).snd(d("laserbeam"), 1f, 1.4f);
        lose.ev(4, ALL).pose("base.flyback", 26).fx("burst", 10).impact(2).shake(3f).move(MoveKind.OFFSET, 0, 1, 5, 0.4f);
        lose.ev(30, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 12);
    }

    /**
     * Freeza 2a forma: depois das chifradas, o Kienzan do Kuririn corta a ponta da cauda dele (o Freeza ainda
     * chicoteia quem estiver perto enquanto o disco carrega) e ele explode de raiva.
     */
    static void friezaKienzanTail(Phase p) {
        Beat b = p.beat(Kind.CINE, 36);
        b.shot(0, 0, "group", 1.4, 1.2, 3, "group", 0, 1.4, 0, 0.85f);
        b.ev(0, ALL).pose("fist_up", 36).fx("kienzan_charge", 36).snd(d("ki_disk_charge"));
        Beat q = p.beat(Kind.PROMPT, 84).caption(cap("aim"));
        q.shot(0, 0, "group", 0.6, 2.2, 3.4, "boss", 0, 1.2, 0, 0.95f, 4f)
                .shot(46, 0, "boss", -2.6, 1.2, -2.8, "boss", 0, 1.2, 0, 1.0f, -5f);
        Cue t = q.cue(20, Mode.TURN, Key.UP, 4).lead(14).hurt(0.05f);
        t.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.8, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.9f, 1f);
        t.tell(-6, BOSS).boss("attack:bx_tail_whip");
        t.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.8f).fx("afterimage", 8).snd(ZANZOKEN);
        t.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        t.onMiss(0, SELF).pose("base.flyback", 14).fx("impact_star", 8).impact(2).shake(2f).move(MoveKind.OFFSET, 0, 0.6, 3, 0.4f).snd(d("critic_punch1"));
        t.onMiss(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        q.ev(34, BOSS).move(MoveKind.ABS, 0, p.lift, 0, 0.4f);
        Cue c = together(q, 50, Key.ATTACK, 0.10f);
        c.onHit(0, SELF).pose("combat.one_handed_uppercut_right", 10).fx("kienzan", 18, BOSS).snd(d("ki_disk_fire"));
        c.onSync(18, BOSS).fx("cut", 14).size(1.6f).impact(3).shake(4f).boss("hurt_top").snd(d("critic_punch2"), 1.2f, 0.7f);
        c.onPartial(18, BOSS).fx("cut", 10).size(1.0f).impact(2).boss("hurt_right");
        c.onMiss(0, SELF).pose("hit_recoil", 10);
        // a furia dele: o grito e a onda
        Beat r = p.beat(Kind.CINE, 40);
        face(r, 0, 0, 2.2, -5f);
        r.shot(18, 6, "group", 0.4, 1.6, 4, "boss", 0, 1.8, 0, 1.0f);
        r.ev(2, BOSS).boss("attack:bx_roar").fx("rage", 30).snd(d("aura_start"), 1f, 0.6f);
        r.ev(8, BOSS).fx("shockwave", 16).size(1.6f).shake(2.5f);
        r.ev(10, ALL).pose("base.block", 16).move(MoveKind.OFFSET, 0, 0.2, 1.2, 0.3f);
        r.ev(30, BOSS).boss("reset").move(MoveKind.ABS, 0, p.lift, 0, 0.15f);
        r.ev(30, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 10);
    }

    /**
     * Freeza forma final x Super Saiyajin: ele ataca com tudo e nao encosta (o grupo desvia quase parado), e a
     * resposta sao os tres mortais para tras com o chute na cabeca.
     */
    static void friezaSuperSaiyan(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 140).caption(cap("dodge"));
        q.shot(0, 0, "mid", 4.4, 1.2, 0.8, "mid", 0, 1.5, 0, 0.95f, 4f)
                .shot(80, 0, "mid", 5.4, 1.6, 0.6, "mid", 0, 1.8, 0, 1.0f, -3f)
                .shot(104, 0, "boss", 1.4, 1.6, 1.8, "boss", 0, 1.9, 0, 0.75f, -6f);
        Key[] ks = {Key.DODGE, Key.UP, Key.DODGE};
        for (int i = 0; i < ks.length; i++) {
            Cue c = q.cue(22 + i * 18, Mode.TURN, ks[i], 4).lead(12).hurt(0.05f);
            c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.5, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 1.1f);
            c.tell(-3, BOSS).boss("attack:in3");
            if (ks[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.4, 0, 0.9f).fx("afterimage", 8).snd(ZANZOKEN);
                c.onHit(10, SELF).move(MoveKind.OFFSET, 0, -1.4, 0, 0.4f);
            } else {
                c.onHit(0, SELF).pose("dodge", 8).fx("afterimage", 8).move(MoveKind.OFFSET, i == 0 ? 0.8 : -0.8, 0, 0, 1f).snd(ZANZOKEN, 0.6f, 1.3f);
                c.onHit(10, SELF).move(MoveKind.OFFSET, i == 0 ? -0.8 : 0.8, 0, 0, 0.4f);
            }
            c.onMiss(0, SELF).pose("base.flyback", 14).fx("impact_star", 8).impact(2).shake(2f).move(MoveKind.OFFSET, 0, 0.6, 3, 0.4f).snd(d("critic_punch1"));
            c.onMiss(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        }
        Cue k = together(q, 90, Key.ATTACK, 0.10f);
        k.onHit(0, SELF).pose("sx_flip_kick", 30).move(MoveKind.CLOSE, 1.5, 0, 0, 0.7f);
        k.onSync(20, BOSS).fx("impact_star", 16).size(2.2f).impact(3).shake(5f).boss("hurt_top")
                .move(MoveKind.ABS, 0, p.lift - 0.5, -5, 0.4f).snd(d("critic_punch2"), 1.3f, 0.7f);
        k.onSync(22, BOSS).fx("shockwave", 16).size(1.4f);
        k.onPartial(20, BOSS).fx("impact_star", 10).size(1.3f).impact(2).boss("hurt_top").shove(1f);
        miss(k);
        q.ev(126, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 10);
        recover(p, -1);
    }

    // ================================================================== Cell, Dabura, Boo

    /** Cell Imperfeito: o ferrao da cauda tres vezes, o contra-ataque, e ele foge com o Taiyoken. */
    static void cellSolarFlare(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 110).caption(cap("dodge"));
        q.shot(0, 0, "mid", 5.0, 1.2, 1.0, "mid", 0, 1.4, 0, 1.0f, 4f)
                .shot(64, 0, "boss", 1.8, 0.8, 1.6, "boss", 0, 1.3, 0, 0.8f, -5f);
        Key[] ks = {Key.UP, Key.DODGE, Key.UP};
        for (int i = 0; i < ks.length; i++) {
            Cue c = q.cue(22 + i * 20, Mode.TURN, ks[i], 4).lead(14).hurt(0.05f);
            c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.8, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 1f);
            c.tell(-6, BOSS).boss("attack:bx_tail_whip");
            if (ks[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.8f).fx("afterimage", 8).snd(ZANZOKEN);
                c.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            } else dodge(c, MoveKind.MIRROR);
            c.onMiss(0, SELF).pose("tremble", 14).fx("impact_star", 8).impact(2).shake(2f).snd(d("critic_punch1"));
        }
        Cue k = together(q, 86, Key.ATTACK, 0.08f);
        k.onHit(0, SELF).pose("sx_spin_heel", 14).fx("afterimage", 8).move(MoveKind.CLOSE, 1.5, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1.1f);
        k.onSync(7, BOSS).fx("impact_star", 14).size(1.9f).impact(3).shake(4f).boss("hurt_left")
                .move(MoveKind.ABS, 0, p.lift + 0.5, -4, 0.4f).snd(d("critic_punch2"), 1.1f, 0.8f);
        k.onPartial(7, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_left").shove(1f);
        miss(k);
        // Taiyoken: as maos na testa, o clarao, e ele some
        Beat f = p.beat(Kind.CINE, 50);
        face(f, 0, 0, 1.75, -4f);
        f.shot(20, 0, "group", 0.4, 1.0, 2.4, "group", 0, 1.5, 0, 0.75f, 3f);
        f.ev(4, BOSS).boss("attack:bx_double_arms");
        f.ev(8, BOSS).fx("aura_burst", 14).size(3f).impact(3).shake(1.5f).snd(d("ki_explosion_charge"), 1.2f, 1.8f);
        f.ev(10, ALL).pose("base.block", 26);
        f.ev(22, BOSS).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.7f).move(MoveKind.ABS, 0, p.lift + 10, -24, 1f);
        f.ev(40, BOSS).move(MoveKind.ABS, 0, p.lift, 0, 1f);
        f.ev(40, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 10);
    }

    /** Dabura: dois cortes da espada; no terceiro o grupo segura a lamina, quebra e devolve o chute. */
    static void daburaSword(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 120).caption(cap("dodge"));
        q.shot(0, 0, "mid", 4.6, 1.2, 0.8, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(60, 0, "boss", 1.4, 1.0, 1.6, "boss", 0, 1.4, 0, 0.75f, -5f);
        Key[] ks = {Key.DODGE, Key.UP};
        for (int i = 0; i < ks.length; i++) {
            Cue c = q.cue(22 + i * 22, Mode.TURN, ks[i], 4).lead(14).hurt(0.05f);
            c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.6, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 1f);
            c.tell(-4, BOSS).boss("attack:bx_blade");
            if (ks[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.8f).fx("afterimage", 8).snd(ZANZOKEN);
                c.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            } else dodge(c, MoveKind.MIRROR);
            c.onMiss(0, SELF).fx("cut", 10).size(0.8f).pose("hit_recoil", 12).impact(2).shake(2f).snd(d("critic_punch1"));
        }
        Cue c = together(q, 74, Key.ATTACK, 0.05f);
        // todos chegam perto da espada; ele corta em cima da deixa
        c.tell(-10, SELF).move(MoveKind.CLOSE, 1.7, 0, 0, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.6f, 1f);
        c.tell(-4, BOSS).boss("attack:bx_blade");
        c.onHit(0, SELF).pose("base.block", 12).fx("deflect_spark", 10).size(1f);
        c.onSync(0, BOSS).fx("cut", 14).size(1.2f).impact(3).shake(3f).snd(d("block3"), 1.2f, 0.7f);
        c.onHit(10, SELF).pose("sx_spin_heel", 14).move(MoveKind.CLOSE, 1.5, 0, 0, 0.8f);
        c.onSync(17, BOSS).fx("impact_star", 14).size(1.8f).impact(3).shake(3.5f).boss("hurt_left")
                .move(MoveKind.ABS, 0, p.lift + 0.5, -4, 0.4f).snd(d("critic_punch2"), 1.1f, 0.8f);
        c.onMiss(0, SELF).fx("cut", 12).size(1f).pose("base.flyback", 16).impact(2).shake(2.5f).move(MoveKind.OFFSET, 0, 0.6, 3, 0.4f).hurt(0.06f);
        q.ev(104, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        recover(p, -1);
    }

    /** Majin Boo: os socos afundam na barriga e voltam; o Kamehameha abre um buraco, e ele se refaz rindo. */
    static void buuRubber(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 130).caption(cap("combo"));
        q.shot(0, 0, "mid", 4.0, 1.0, 0.6, "mid", 0, 1.3, 0, 0.95f, 4f)
                .shot(74, 0, "group", 0.8, 1.0, 2.8, "boss", 0, 1.3, 0, 0.85f, -4f);
        for (int i = 0; i < 3; i++) {
            Cue c = q.cue(18 + i * 18, Mode.TURN, Key.ATTACK, 5).lead(12).dmg(0.01f).hurt(0.02f);
            c.onHit(0, SELF).pose(i == 1 ? "dbz_gut_punch" : "mc_cross", 12).move(MoveKind.CLOSE, i == 1 ? 1.74 : 1.34, 0, 0, 0.9f);
            int hit = i == 1 ? 6 : 5;
            c.onHit(hit, BOSS).fx("gut_dent", 12).size(0.8f).boss("hurt_top2").snd(PUNCH[i], 0.9f, 0.6f).impact(1);
            // a barriga devolve: quem bateu sai quicando para tras
            c.onHit(hit + 3, SELF).pose("base.flyback", 12).move(MoveKind.OFFSET, 0, 0.5, 2.4, 0.55f).snd(d("knockback_character"), 0.7f, 1.4f);
            c.onHit(hit + 13, SELF).move(MoveKind.LANE, 0, 0, 0, 0.35f);
            c.onMiss(0, BOSS).boss("attack:in2");
            c.onMiss(2, SELF).pose("hit_recoil", 10).impact(1).snd(d("block2"));
        }
        Cue k = together(q, 96, Key.ATTACK, 0.08f);
        k.onHit(0, SELF).pose("ki.kameha_fire", 14).fx("dmz_beam", 14, BOSS).size(1.1f).snd(d("ki_kame_fire"), 1f, 1f).impact(1).shake(1.5f);
        k.onSync(6, BOSS).fx("burst", 16).size(2.4f).impact(3).shake(4f).boss("knocked_out").snd(d("ki_explosion_impact"), 1.2f, 0.7f);
        k.onPartial(6, BOSS).fx("burst", 10).size(1.4f).impact(2).boss("hurt_down");
        k.onMiss(0, BOSS).boss("attack:bx_palm").fx("kiblast", 6, SELF).size(0.8f);
        k.onMiss(6, SELF).pose("hit_recoil", 12).fx("burst", 8).impact(1).shake(2f);
        Beat r = p.beat(Kind.CINE, 44);
        face(r, 0, 0, 1.4, 5f);
        r.shot(24, 8, "group", 0, 1.6, 4, "boss", 0, 1.3, 0, 0.95f);
        r.ev(4, BOSS).fx("charge", 26).size(1.3f).snd(d("ki_charge_loop"), 0.8f, 1.6f);
        r.ev(10, BOSS).boss("reset").move(MoveKind.ABS, 0, p.lift, 0, 0.15f);
        r.ev(24, BOSS).boss("attack:dmz").fx("aura_burst", 14).size(1f).shake(1.5f).snd(d("aura_start"), 0.8f, 1.5f);
        r.ev(30, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 14);
    }

    // ================================================================== Super

    /** Freeza Dourado: caido, ele finge que acabou e atira pelas costas; o grupo desvia e solta o Kamehameha na hora. */
    static void friezaBetrayal(Phase p) {
        Beat b = p.beat(Kind.CINE, 46);
        b.shot(0, 0, "group", 0, 2.4, 5, "boss", 0, 0.6, 0, 1.05f)
                .shot(24, 0, "boss", 1.0, 0.5, 1.6, "boss", 0, 0.6, 0, 0.7f, 6f);
        b.ev(0, BOSS).boss("knocked_out").move(MoveKind.ABS, 0, 0, -2, 0.4f);
        b.ev(6, BOSS).fx("crater", 24).size(1.2f).shake(1.5f);
        b.ev(10, ALL).pose("base.fly_idle", 36).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        b.ev(30, BOSS).fx("finger_glow", 14);
        Beat q = p.beat(Kind.PROMPT, 84).caption(cap("instinct"));
        q.shot(0, 0, "group", 0.4, 1.4, 3.6, "group", 0, 1.4, 0, 0.9f, 3f)
                .shot(34, 0, "mid", 5.0, 0.8, 1.0, "mid", 0, 1.2, 0, 1.0f, -4f);
        Cue c = q.cue(16, Mode.EACH, Key.DODGE, 4).lead(8).hurt(0.10f);
        c.tell(-4, BOSS).boss("attack:bx_finger_beam");
        c.tell(-2, BOSS).fx("deathbeam", 2, SELF).size(0.7f).snd(d("laserbeam"), 1f, 1.5f);
        dodge(c, MoveKind.HOP);
        c.onMiss(0, SELF).pose("tremble", 16).fx("impact_star", 8).impact(2).shake(2f).snd(d("critic_punch1"));
        Cue k = together(q, 44, Key.ATTACK, 0.10f);
        k.onHit(0, SELF).pose("ki.kameha_fire", 16).fx("dmz_beam", 16, BOSS).size(1.2f).snd(d("ki_kame_fire"), 1.1f, 1f).impact(2).shake(2f);
        k.onSync(6, BOSS).fx("burst", 18).size(2.2f).impact(3).shake(4.5f).boss("knocked_out").snd(d("ki_explosion_impact"), 1.3f, 0.7f);
        k.onPartial(6, BOSS).fx("burst", 10).size(1.3f).impact(2).boss("hurt_down");
        miss(k);
        q.ev(70, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        recover(p, -1);
    }

    /** Hit: o golpe mortal no peito, sem aviso; quem sente desvia, e o soco do grupo atravessa o salto no tempo. */
    static void hitDeathBlow(Phase p) {
        Beat b = p.beat(Kind.CINE, 30);
        face(b, 0, 0, 1.75, -4f);
        b.shot(16, 0, "group", 0.4, 1.4, 3.4, "group", 0, 1.4, 0, 0.9f, 3f);
        b.ev(4, BOSS).fx("finger_glow", 20);
        Beat q = p.beat(Kind.PROMPT, 86).caption(cap("instinct"));
        q.shot(0, 0, "group", 0.4, 1.6, 3.6, "group", 0, 1.4, 0, 0.9f, 3f)
                .shot(38, 0, "boss", 1.6, 0.6, 1.4, "boss", 0, 1.3, 0, 0.75f, 6f);
        Cue c = q.cue(20, Mode.TURN, Key.DODGE, 3).lead(6).hurt(0.12f);
        c.tell(-1, BOSS).moveTo(SELF, 0, 0, -1.1, 1f);
        c.tell(-1, BOSS).boss("attack:bx_finger_stop");
        dodge(c, MoveKind.HOP);
        c.onMiss(0, SELF).pose("tremble", 20).fx("impact_star", 10).size(1.2f).impact(3).shake(3f).snd(d("critic_punch2"), 1f, 0.6f);
        Cue k = together(q, 50, Key.ATTACK, 0.10f);
        k.onHit(0, SELF).pose("mc_cross", 12).fx("rage", 14).move(MoveKind.CLOSE, 1.34, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 0.9f);
        k.onSync(5, BOSS).fx("impact_star", 16).size(2.2f).impact(3).shake(4.5f).boss("hurt_top2")
                .move(MoveKind.ABS, 0, p.lift + 0.5, -5, 0.35f).snd(d("critic_punch2"), 1.3f, 0.6f);
        k.onSync(7, BOSS).fx("shockwave", 16).size(1.4f);
        k.onPartial(5, BOSS).fx("impact_star", 10).size(1.3f).impact(2).boss("hurt_top2").shove(1f);
        miss(k);
        q.ev(72, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        recover(p, -1);
    }

    /** Goku Black Rose: a foice de ki em tres cortes (pula, desvia, segura) e o calcanhar no fim. */
    static void blackScythe(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 124).caption(cap("dodge"));
        q.shot(0, 0, "mid", 5.0, 1.4, 1.0, "mid", 0, 1.5, 0, 1.0f, 4f)
                .shot(70, 0, "boss", 1.6, 1.0, 1.6, "boss", 0, 1.4, 0, 0.75f, -6f);
        Key[] ks = {Key.UP, Key.DODGE, Key.ATTACK};
        for (int i = 0; i < ks.length; i++) {
            Cue c = q.cue(22 + i * 20, Mode.TURN, ks[i], 4).lead(14).hurt(0.06f);
            c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.6, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 1.1f);
            c.tell(-4, BOSS).boss("attack:bx_blade");
            if (ks[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.8f).fx("afterimage", 8).snd(ZANZOKEN);
                c.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            } else if (ks[i] == Key.ATTACK) {
                c.onHit(0, SELF).pose("base.block", 12).fx("deflect_spark", 8).size(0.9f).snd(d("block2"), 1f, 1.2f).impact(1).move(MoveKind.OFFSET, 0, 0, 0.6, 0.5f);
            } else dodge(c, MoveKind.MIRROR);
            c.onMiss(0, SELF).fx("cut", 10).size(0.9f).pose("hit_recoil", 12).impact(2).shake(2f).snd(d("critic_punch1"));
        }
        Cue k = together(q, 92, Key.ATTACK, 0.08f);
        k.onHit(0, SELF).pose("sx_spin_heel", 14).fx("afterimage", 8).move(MoveKind.CLOSE, 1.5, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1.1f);
        k.onSync(7, BOSS).fx("impact_star", 14).size(1.9f).impact(3).shake(4f).boss("hurt_left")
                .move(MoveKind.ABS, 0, p.lift + 0.5, -4, 0.4f).snd(d("critic_punch2"), 1.1f, 0.8f);
        k.onPartial(7, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_left");
        miss(k);
        q.ev(110, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        recover(p, -1);
    }

    /** Zamasu Fundido: o golpe abre o corpo dele, e ele se refaz na frente de todos (o corpo imortal). */
    static void zamasuImmortal(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 80).caption(cap("counter"));
        q.shot(0, 0, "mid", 4.6, 1.2, 0.8, "mid", 0, 1.5, 0, 0.95f, 4f)
                .shot(36, 0, "boss", 1.6, 1.0, 1.6, "boss", 0, 1.4, 0, 0.75f, -6f);
        Cue c = together(q, 24, Key.ATTACK, 0.06f);
        c.onHit(0, SELF).pose("sx_dropkick", 14).fx("afterimage", 8).move(MoveKind.CLOSE, 1.6, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1.2f);
        c.onSync(6, BOSS).fx("impact_star", 14).size(2f).impact(3).shake(4f).boss("hurt_top2").snd(d("critic_punch2"), 1.1f, 0.8f);
        c.onSync(8, BOSS).fx("burst", 12).size(1.4f);
        c.onPartial(6, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_top2");
        miss(c);
        Cue c2 = together(q, 52, Key.JUMP, 0.04f);
        c2.onHit(0, SELF).pose("sx_axe_kick", 14).move(MoveKind.CLOSE, 1.5, 1.2, 0, 1f).fx("afterimage", 8);
        c2.onSync(8, BOSS).fx("impact_star", 14).size(1.8f).impact(3).shake(4f).boss("hurt_down").snd(d("critic_punch2"), 1.1f, 0.9f);
        c2.onPartial(8, BOSS).fx("impact_star", 9).size(1.1f).impact(2).boss("hurt_down");
        miss(c2);
        q.ev(68, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        Beat r = p.beat(Kind.CINE, 46);
        face(r, 0, 0, 1.75, 5f);
        r.shot(24, 8, "group", 0.4, 1.6, 4, "boss", 0, 1.5, 0, 0.95f);
        r.ev(4, BOSS).fx("charge", 30).size(1.2f).snd(d("ki_charge_loop"), 0.8f, 1.4f);
        r.ev(10, BOSS).boss("reset").move(MoveKind.ABS, 0, p.lift, 0, 0.15f);
        r.ev(24, BOSS).boss("attack:bx_double_arms").fx("aura_burst", 14).size(1.2f).shake(1.5f).snd(d("aura_start"), 0.9f, 0.9f);
    }

    /** Broly: o rugido empurra todos (segura no lugar) e o Eraser Blow passa colado: desvia e devolve. */
    static void brolyEraser(Phase p) {
        Beat b = p.beat(Kind.CINE, 24);
        b.shot(0, 0, "boss", 0.5, 1.0, 2.2, "boss", 0, 1.9, 0, 0.7f, -5f);
        b.ev(2, BOSS).boss("attack:bx_roar").snd(d("aura_start"), 1.2f, 0.5f);
        b.ev(6, BOSS).fx("shockwave", 18).size(2f).shake(3f);
        Beat m = p.beat(Kind.MASH, 110).caption(cap("endure")).tug(0.012f, 0.05f).start(0.45f).surge(40, 70);
        m.shot(0, 0, "group", 0.6, 0.8, 2.8, "group", 0, 1.5, 0, 0.8f, 5f)
                .shot(55, 12, "boss", 1.6, 1.6, 2.6, "group", 0, 1.4, 0, 0.95f, -4f);
        m.ev(0, ALL).pose("base.block", 110).fx("charge", 110);
        m.ev(0, BOSS).fx("aura_burst", 30).size(1.6f);
        m.ev(40, BOSS).boss("attack:bx_roar").fx("shockwave", 16).size(2.2f).shake(3f);
        Beat win = m.onWin(20, 0.04f);
        win.ev(0, ALL).fx("aura_burst", 12).shake(1.5f).snd(d("aura_start"), 1f, 1.1f);
        Beat lose = m.onLose(40, 0.08f);
        lose.ev(0, ALL).pose("base.flyback", 26).impact(2).shake(3f).move(MoveKind.OFFSET, 0, 1, 6, 0.35f).snd(d("knockback_character"));
        lose.ev(28, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("dbz_guard", 12);

        Beat q = p.beat(Kind.PROMPT, 80).caption(cap("dodge"));
        q.shot(0, 0, "mid", 5.2, 1.0, 1.0, "mid", 0, 1.5, 0, 1.0f, 4f)
                .shot(40, 0, "boss", 1.6, 0.8, 1.6, "boss", 0, 1.4, 0, 0.75f, -5f);
        Cue c = q.cue(22, Mode.TURN, Key.DODGE, 4).lead(14).hurt(0.10f);
        c.tell(-12, BOSS).fx("afterimage", 8).moveTo(SELF, 0, 0, -1.2, 1f).snd(ZANZOKEN, 0.9f, 0.8f);
        c.tell(-4, BOSS).boss("attack:bx_palm");
        c.tell(-2, BOSS).fx("kiblast", 2, SELF).size(1.6f).snd(d("kiblast_shoot"), 1f, 0.6f);
        dodge(c, MoveKind.HOP);
        c.onHit(3, SELF).fx("blast_behind", 14).size(1.6f).snd(d("ki_explosion_impact"), 0.8f, 0.8f);
        c.onMiss(0, SELF).fx("burst", 14).size(1.6f).pose("base.flyback", 18).impact(3).shake(3.5f).move(MoveKind.OFFSET, 0, 1, 4, 0.4f);
        Cue k = together(q, 52, Key.ATTACK, 0.08f);
        k.onHit(0, SELF).pose("sx_dropkick", 14).fx("afterimage", 8).move(MoveKind.CLOSE, 1.6, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1f);
        k.onSync(6, BOSS).fx("impact_star", 14).size(2f).impact(3).shake(4f).boss("hurt_top")
                .move(MoveKind.ABS, 0, p.lift + 0.5, -4, 0.4f).snd(d("critic_punch2"), 1.1f, 0.8f);
        k.onPartial(6, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_top");
        miss(k);
        q.ev(68, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 10);
        recover(p, -1);
    }

    /** Moro: suga a energia do chao com a palma; o chao estoura embaixo do grupo, e o punho cheio de ki responde. */
    static void moroPlanet(Phase p) {
        Beat b = p.beat(Kind.CINE, 36);
        b.shot(0, 0, "boss", 0.8, 0.4, 2.4, "boss", 0, 1.2, 0, 0.8f, 4f);
        b.ev(2, BOSS).boss("attack:bx_palm").fx("boss_charge", 34).snd(d("ki_charge_loop"), 0.8f, 0.5f);
        b.ev(6, BOSS).fx("shockwave", 20).size(1.8f).shake(1.5f);
        Beat q = p.beat(Kind.PROMPT, 110).caption(cap("dodge"));
        q.shot(0, 0, "group", 0, 0.6, 5, "boss", 0, 1.4, 0, 1.05f, 3f)
                .shot(66, 0, "boss", 1.6, 1.0, 1.6, "boss", 0, 1.4, 0, 0.75f, -5f);
        int[] ts = {22, 40, 58};
        for (int i = 0; i < ts.length; i++) {
            Cue c = q.cue(ts[i], Mode.EACH, Key.UP, 4).lead(14).hurt(0.05f);
            c.tell(-6, BOSS).boss("attack:bx_two_fingers");
            c.tell(-2, SELF).fx("finger_glow", 4);
            c.onHit(0, SELF).pose("float_spread", 12).move(MoveKind.OFFSET, 0, 2.2, 0, 0.8f).fx("afterimage", 8).snd(ZANZOKEN);
            c.onHit(2, SELF).fx("crater", 20).size(1f).snd(d("ki_explosion_impact"), 0.7f, 0.9f);
            c.onHit(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            c.onMiss(0, SELF).fx("burst", 10).pose("base.flyback", 14).impact(2).shake(2.5f).move(MoveKind.OFFSET, 0, 1, 3, 0.4f);
            c.onMiss(16, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        }
        Cue k = together(q, 86, Key.ATTACK, 0.10f);
        k.onHit(0, SELF).pose("mc_cross2", 12).fx("aura_burst", 10).move(MoveKind.CLOSE, 1.34, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 0.9f);
        k.onSync(5, BOSS).fx("impact_star", 16).size(2.2f).impact(3).shake(4.5f).boss("hurt_top2")
                .move(MoveKind.ABS, 0, p.lift + 0.5, -5, 0.35f).snd(d("critic_punch2"), 1.3f, 0.6f);
        k.onSync(7, BOSS).fx("blast_behind", 16).size(1.4f);
        k.onPartial(5, BOSS).fx("impact_star", 10).size(1.3f).impact(2).boss("hurt_top2");
        miss(k);
        recover(p, -1);
    }

    /** Gas: o grupo aguenta os socos sem recuar (o Ultra Ego cresce apanhando) e devolve tudo num golpe. */
    static void gasEndure(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 130).caption(cap("endure"));
        q.shot(0, 0, "boss", 1.2, 1.0, -1.6, "group", 0, 1.3, 0, 0.8f, 4f)
                .shot(60, 0, "group", 0.4, 1.0, 2.2, "group", 0, 1.5, 0, 0.7f, -4f)
                .shot(96, 0, "boss", 1.7, 0.5, 1.3, "boss", 0, 1.1, 0, 0.72f, 7f);
        for (int i = 0; i < 4; i++) {
            Cue c = q.cue(20 + i * 16, Mode.TURN, Key.ATTACK, 4).lead(12).hurt(0.03f);
            c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.3, 1f).fx("afterimage", 8);
            c.tell(-4, BOSS).boss("attack:in4");
            // apanha de peito aberto: o golpe estoura, ele nem mexe e a aura cresce
            c.onHit(0, SELF).fx("impact_star", 8).size(1f).impact(1).shake(1.5f).snd(PUNCH[i], 1f, 0.7f);
            c.onHit(2, SELF).fx("aura_burst", 8).size(0.5f + i * 0.2f);
            c.onMiss(0, SELF).pose("base.flyback", 14).fx("impact_star", 8).impact(2).shake(2f).move(MoveKind.OFFSET, 0, 0.6, 3, 0.4f).snd(d("critic_punch1"));
            c.onMiss(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        }
        Cue g = together(q, 100, Key.ATTACK, 0.10f);
        g.onHit(0, SELF).pose("dbz_gut_punch", 26).fx("rage", 14).move(MoveKind.CLOSE, 1.74, 0, 0, 1f);
        g.onSync(6, BOSS).fx("impact_star", 16).size(2.3f).impact(3).shake(5f).boss("hurt_down").snd(d("critic_punch2"), 1.3f, 0.6f);
        g.onSync(8, BOSS).fx("blast_behind", 16).size(1.6f);
        g.onSync(16, BOSS).move(MoveKind.ABS, 0, p.lift + 0.5, -5, 0.3f);
        g.onPartial(6, BOSS).fx("impact_star", 10).size(1.4f).impact(2).boss("hurt_down");
        miss(g);
        recover(p, -1);
    }

    /** Granolah: o olho mira o ponto vital; os tiros de dedo chegam rapidos, e o grupo fecha com os tres mortais. */
    static void granolahSniper(Phase p) {
        Beat b = p.beat(Kind.CINE, 28);
        face(b, 0, 0, 1.7, -6f);
        b.shot(16, 0, "group", 0.4, 1.4, 3.4, "group", 0, 1.4, 0, 0.9f, 3f);
        b.ev(2, BOSS).fx("finger_glow", 26);
        Beat q = p.beat(Kind.PROMPT, 120).caption(cap("dodge"));
        q.shot(0, 0, "boss", 0.7, 1.7, -1.4, "group", 0, 1.3, 0, 0.75f, 3f)
                .shot(66, 0, "mid", 5.0, 1.2, 1.0, "mid", 0, 1.4, 0, 1.0f, -4f);
        Key[] ks = {Key.DODGE, Key.UP, Key.DODGE, Key.DODGE};
        for (int i = 0; i < ks.length; i++) {
            Cue c = q.cue(18 + i * 13, Mode.EACH, ks[i], 3).lead(8).hurt(0.04f);
            c.tell(-5, BOSS).boss("attack:bx_finger_beam");
            c.tell(-3, BOSS).fx("deathbeam", 3, SELF).size(0.45f).snd(d("laserbeam"), 0.8f, 1.7f);
            if (ks[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.6, 0, 0.9f).fx("afterimage", 8).snd(ZANZOKEN);
                c.onHit(9, SELF).move(MoveKind.LANE, 0, 0, 0, 0.35f);
            } else dodge(c, MoveKind.MIRROR);
            c.onMiss(0, SELF).pose("hit_recoil", 10).fx("impact_star", 7).impact(1).shake(1.6f).snd(d("critic_punch1"));
        }
        Cue k = together(q, 78, Key.ATTACK, 0.10f);
        k.onHit(0, SELF).pose("sx_flip_kick", 30).move(MoveKind.CLOSE, 1.5, 0, 0, 0.7f);
        k.onSync(20, BOSS).fx("impact_star", 16).size(2f).impact(3).shake(4.5f).boss("hurt_top")
                .move(MoveKind.ABS, 0, p.lift + 1, -4, 0.4f).snd(d("critic_punch2"), 1.2f, 0.8f);
        k.onPartial(20, BOSS).fx("impact_star", 10).size(1.2f).impact(2).boss("hurt_top");
        miss(k);
        q.ev(108, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 10);
        recover(p, -1);
    }

    /** Gamma 2: a pose de super-heroi, os tiros rapidos para rebater e o chute de machado vindo de cima. */
    static void gammaHero(Phase p) {
        Beat b = p.beat(Kind.CINE, 36);
        b.shot(0, 0, "boss", 0.4, 0.2, 3.0, "boss", 0, 1.8, 0, 0.85f, -7f)
                .shot(20, 0, "boss", -1.4, 2.4, 2.2, "boss", 0, 1.4, 0, 0.8f, 6f);
        b.ev(2, BOSS).boss("attack:bx_hero_pose").fx("aura_burst", 12).size(0.8f).snd(d("aura_start"), 0.8f, 1.3f);
        b.ev(4, BOSS).shake(0.8f);
        Beat q = p.beat(Kind.PROMPT, 104).caption(cap("deflect"));
        q.shot(0, 0, "mid", 5.2, 1.4, 1.0, "mid", 0, 1.5, 0, 1.0f, 4f)
                .shot(60, 0, "boss", 2.0, 3.2, 1.6, "boss", 0, 0.8, 0, 1.0f, -7f);
        int[] ts = {18, 30, 42};
        for (int i = 0; i < ts.length; i++) {
            Cue c = q.cue(ts[i], Mode.EACH, Key.ATTACK, 4).lead(10).hurt(0.03f);
            c.tell(-6, BOSS).boss("attack:bx_finger_beam");
            c.tell(-5, BOSS).fx("deathbeam", 5, SELF).size(0.55f).snd(d("laserbeam"), 0.8f, 1.5f + i * 0.1f);
            c.onHit(0, SELF).pose("combat.one_handed_uppercut_right", 9).fx("deflect_spark", 7).snd(d("parry"), 1f, 1f + i * 0.05f);
            c.onMiss(0, SELF).fx("burst", 8).size(0.6f).pose("hit_recoil", 10).impact(1).shake(1.6f);
        }
        Cue k = together(q, 70, Key.JUMP, 0.10f);
        k.onHit(0, SELF).pose("sx_axe_kick", 16).fx("afterimage", 8).move(MoveKind.CLOSE, 1.5, 1.2, 0, 1f).snd(ZANZOKEN, 0.8f, 1.2f);
        k.onSync(8, BOSS).fx("impact_star", 16).size(2f).impact(3).shake(4.5f).boss("knocked_out")
                .move(MoveKind.ABS, 0, 0, -3, 0.6f).snd(d("ki_explosion_impact"), 1.1f, 0.8f);
        k.onSync(14, BOSS).fx("crater", 34).size(1.5f);
        k.onPartial(8, BOSS).fx("impact_star", 10).size(1.2f).impact(2).boss("hurt_down");
        miss(k);
        q.ev(92, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 10);
        recover(p, -1);
    }

    /** Cell Max: o grupo segura o gigante na base das rajadas na cabeca, enquanto ele se debate e ruge. */
    static void cellMaxHold(Phase p) {
        Beat b = p.beat(Kind.CINE, 30);
        b.shot(0, 0, "group", 0, 0.3, 6, "boss", 0, 3.6, 0, 1.15f, 3f);
        b.ev(2, BOSS).boss("attack:bx_roar").shake(3f).snd(d("aura_start"), 1.2f, 0.4f);
        b.ev(8, ALL).pose("dbz_ki_volley_loop", 24);
        Beat m = p.beat(Kind.MASH, 160).caption(cap("hold")).tug(0.011f, 0.05f).start(0.45f).surge(50, 80).surge(110, 140);
        m.shot(0, 0, "group", 1.2, 0.6, 4.2, "boss", 0, 3.6, 0, 1.1f, 5f)
                .shot(80, 20, "mid", 14, 2.0, 2, "boss", 0, 2.6, 0, 1.15f, -4f);
        m.ev(0, ALL).pose("dbz_ki_volley_loop", 160);
        for (int k = 0; k < 10; k++) {
            m.ev(6 + k * 15, ALL).fx("kiblast", 9, BOSS).size(1.0f).snd(d("kiblast_shoot"), 0.6f, 1f + (k % 3) * 0.1f);
            m.ev(15 + k * 15, BOSS).fx("burst", 8).size(1.2f).shake(0.8f);
        }
        m.ev(50, BOSS).boss("attack:bx_swat").shake(2.5f);
        m.ev(110, BOSS).boss("attack:bx_roar").shake(3f);
        Beat win = m.onWin(50, 0.08f);
        win.shot(0, 0, "group", 0, 0.3, 6, "boss", 0, 2.6, 0, 1.15f);
        win.ev(0, BOSS).fx("sky_explosion", 30).size(2.4f).impact(3).shake(4.5f).boss("knocked_out").snd(d("ki_explosion_impact"), 1.3f, 0.5f);
        win.ev(10, BOSS).fx("crater", 40).size(3f).shake(3f);
        win.ev(40, BOSS).boss("reset");
        win.ev(40, ALL).pose("dbz_guard", 10);
        Beat lose = m.onLose(50, 0.12f);
        lose.ev(0, BOSS).boss("attack:bx_mouth_beam");
        lose.ev(5, BOSS).fx("boss_laser", 6, ALL).size(2.0f).snd(d("laserbeam"), 1f, 0.6f);
        lose.ev(10, ALL).pose("base.flyback", 26).fx("burst", 12).size(1.4f).impact(3).shake(4f).move(MoveKind.OFFSET, 0, 1, 6, 0.35f);
        lose.ev(38, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 10);
    }

    // ================================================================== as lutas originais (Freeza 100%, Cell, Vegeta Majin, Boo, Beerus)

    /** Bloqueio com a mao aberta: o golpe do chefe para na palma (TURN, ATTACK). */
    private static Cue catchHit(Beat q, int t, int i) {
        Cue c = q.cue(t, Mode.TURN, Key.ATTACK, 4).lead(12).hurt(0.05f);
        c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.4, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 1f + i * 0.08f);
        c.tell(-3, BOSS).boss("attack:in3");
        c.onHit(0, SELF).pose("base.block", 10).fx("deflect_spark", 8).size(0.9f).impact(1).shake(1.2f).snd(d("block2"), 1f, 1f + i * 0.05f);
        c.onMiss(0, SELF).pose("base.flyback", 14).fx("impact_star", 8).impact(2).shake(2f).move(MoveKind.OFFSET, 0, 0.6, 3, 0.4f).snd(d("critic_punch1"));
        c.onMiss(14, SELF).move(MoveKind.CLOSE, 0, 0, 0, 0.35f);
        return c;
    }

    /**
     * Freeza 100%: ele ataca com tudo e o grupo segura cada golpe na mao aberta; no ultimo, devolve o giro com as
     * costas do punho e o soco no estomago que dobra o Freeza.
     */
    static void friezaFullPowerCatch(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 150).caption(cap("counter"));
        q.shot(0, 0, "mid", 4.0, 1.4, 0.6, "mid", 0, 1.5, 0, 0.95f, 4f)
                .shot(70, 0, "boss", 1.6, 1.2, 1.6, "boss", 0, 1.5, 0, 0.75f, -5f)
                .shot(104, 0, "boss", 1.7, 0.5, 1.3, "boss", 0, 1.1, 0, 0.72f, 7f);
        for (int i = 0; i < 3; i++) catchHit(q, 20 + i * 16, i);
        Cue a = together(q, 76, Key.LEFT, 0.06f);
        a.onHit(0, SELF).pose("sx_spin_backfist", 13).move(MoveKind.CLOSE, 1.4, 0, 0, 0.9f);
        a.onSync(7, BOSS).fx("impact_star", 12).size(1.5f).impact(2).shake(2.5f).boss("hurt_right").snd(d("critic_punch1"), 1f, 1f);
        a.onPartial(7, BOSS).fx("impact_star", 8).size(1f).impact(1).boss("hurt_right");
        miss(a);
        Cue g = together(q, 110, Key.ATTACK, 0.09f);
        g.onHit(0, SELF).pose("dbz_gut_punch", 30).fx("afterimage", 8).move(MoveKind.CLOSE, 1.74, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1f);
        g.onSync(6, BOSS).fx("impact_star", 16).size(2.2f).impact(3).shake(4.5f).boss("hurt_down").snd(d("critic_punch2"), 1.3f, 0.6f);
        g.onSync(8, BOSS).fx("blast_behind", 16).size(1.4f);
        g.onSync(18, BOSS).move(MoveKind.ABS, 0, p.lift, -4.0, 0.3f);
        g.onPartial(6, BOSS).fx("impact_star", 10).size(1.4f).impact(2).shake(2.5f).boss("hurt_down");
        miss(g);
        q.ev(136, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
    }

    /**
     * Cell Perfeito x Gohan Super Saiyajin 2: o Cell bate e o Gohan nem sai do lugar (segura tudo), depois o chute
     * no rosto e o chute de machado que crava o Cell no chao.
     */
    static void cellGohanStill(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 170).caption(cap("counter"));
        q.shot(0, 0, "me", 0.9, 1.7, 3.0, "boss", 0, 1.4, 0, 1.0f)
                .shot(66, 0, "boss", 1.6, 1.0, 1.8, "me", 0, 1.5, 0, 0.75f, -5f)
                .shot(110, 0, "mid", 4.8, 1.6, 0.6, "mid", 0, 2.0, 0, 1.0f, 4f);
        for (int i = 0; i < 4; i++) catchHit(q, 20 + i * 14, i);
        Cue k = together(q, 92, Key.ATTACK, 0.01f);
        k.onHit(0, SELF).pose("sx_spin_heel", 14).move(MoveKind.CLOSE, 1.5, 0, 0, 0.9f);
        k.onSync(7, BOSS).fx("impact_star", 14).size(1.8f).impact(3).shake(3.5f).boss("hurt_left")
                .move(MoveKind.ABS, 0, p.lift + 3, -1, 0.35f).snd(d("critic_punch2"), 1.1f, 0.9f);
        k.onPartial(7, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_left");
        miss(k);
        Cue d2 = together(q, 128, Key.DOWN, 0.02f);
        d2.tell(-14, SELF).move(MoveKind.OFFSET, 0, 3.2, 0, 0.4f).pose("base.fly_idle", 14);
        d2.onHit(0, SELF).pose("sx_axe_kick", 16).fx("afterimage", 8).move(MoveKind.CLOSE, 1.5, 1.2, 0, 1f).snd(ZANZOKEN, 0.8f, 1.3f);
        d2.onSync(8, BOSS).fx("impact_star", 14).size(1.9f).impact(3).shake(4.5f).boss("hurt_down")
                .move(MoveKind.ABS, 0, 0, 0, 0.6f).snd(d("ki_explosion_impact"), 1.1f, 0.8f);
        d2.onSync(14, BOSS).fx("crater", 34).size(1.5f);
        d2.onPartial(8, BOSS).fx("impact_star", 9).size(1.3f).impact(2).boss("hurt_top").move(MoveKind.ABS, 0, 0.6, 0, 0.4f);
        d2.onHit(16, SELF).move(MoveKind.LANE, 0, 0, -20, 0.3f);
        d2.onMiss(0, SELF).pose("hit_recoil", 14).impact(1).snd(d("block3"));
        d2.onMiss(14, SELF).move(MoveKind.LANE, 0, 0, -20, 0.3f);
    }

    /**
     * Vegeta Majin x Goku: dois choques de punho que tremem o ceu e o soco cruzado, cada um acertando o rosto do
     * outro ao mesmo tempo.
     */
    static void vegetaCrossCounter(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 120).caption(cap("fist_clash"));
        q.shot(0, 0, "mid", 3.4, 0.4, 0.8, "mid", 0, 1.6, 0, 0.95f, 6f)
                .shot(66, 0, "mid", -3.6, 1.2, 0.6, "mid", 0, 1.6, 0, 0.9f, -5f);
        for (int i = 0; i < 2; i++) {
            Cue c = q.cue(20 + i * 22, Mode.TURN, Key.ATTACK, 4).lead(12).dmg(0.01f).hurt(0.03f);
            c.tell(-3, BOSS).boss("attack:in3");
            c.onHit(0, SELF).pose(i == 0 ? "mc_cross" : "mc_cross2", 9).move(MoveKind.CLOSE, 1.5, 0, 0, 0.9f);
            c.onHit(5, BOSS).fx("fist_clash", 12).size(0.9f).impact(2).shake(2.5f).snd(d("critic_punch1"), 1f, 0.9f).shove(0.4f);
            c.onHit(6, SELF).fx("shockwave", 12).size(1f);
            c.onHit(8, SELF).move(MoveKind.OFFSET, 0, 0.2, 0.9, 0.4f);
            c.onMiss(0, SELF).pose("hit_recoil", 12).fx("impact_star", 8).impact(2).shake(2f).snd(d("critic_punch1"));
        }
        // soco cruzado: os dois encostam no mesmo quadro
        Cue x = together(q, 80, Key.ATTACK, 0.06f);
        x.tell(2, BOSS).boss("attack:mc_cross");
        x.onHit(0, SELF).pose("mc_cross", 12).move(MoveKind.CLOSE, 1.34, 0, 0, 0.9f);
        x.onHit(6, SELF).pose("rx_head_left", 14).fx("impact_star", 10).size(1.2f).snd(d("critic_punch2"), 1f, 0.8f);
        x.onSync(5, BOSS).fx("impact_star", 14).size(1.8f).impact(3).shake(4f).boss("hurt_right").shove(0.8f).snd(d("critic_punch2"), 1.2f, 0.7f);
        x.onPartial(5, BOSS).fx("impact_star", 9).size(1.1f).impact(2).boss("hurt_right");
        x.onMiss(0, SELF).pose("hit_recoil", 12).impact(2).shake(2f).snd(d("critic_punch1"));
        q.ev(104, ALL).move(MoveKind.OFFSET, 0, 0.2, 1.2, 0.35f).pose("dbz_guard", 14);
    }

    /**
     * Super Boo: o braco estica de longe para agarrar (sobe ou sai de lado), e o chute do grupo joga ele para
     * longe, contra o chao.
     */
    static void superBuuStretch(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 130).caption(cap("dodge"));
        q.shot(0, 0, "mid", 6.0, 1.4, 1.2, "mid", 0, 1.6, 0, 1.0f, 4f)
                .shot(80, 0, "boss", 1.6, 1.0, 1.6, "boss", 0, 1.6, 0, 0.75f, -5f);
        Key[] ks = {Key.UP, Key.DODGE, Key.UP};
        for (int i = 0; i < ks.length; i++) {
            Cue c = q.cue(22 + i * 18, Mode.TURN, ks[i], 4).lead(12).hurt(0.05f);
            c.tell(-6, BOSS).boss("attack:skp.gum_punch");
            c.tell(-3, BOSS).fx("speedlines", 6);
            if (ks[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.8f).fx("afterimage", 8).snd(ZANZOKEN);
                c.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            } else dodge(c, MoveKind.MIRROR);
            c.onMiss(0, SELF).pose("tremble", 12).fx("impact_star", 8).impact(2).shake(2f).snd(d("block3"));
        }
        Cue k = together(q, 90, Key.ATTACK, 0.08f);
        k.onHit(0, SELF).pose("sx_dropkick", 14).fx("afterimage", 8).move(MoveKind.CLOSE, 1.6, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1.2f);
        k.onSync(6, BOSS).fx("impact_star", 16).size(2.1f).impact(3).shake(4.5f).boss("hurt_top")
                .move(MoveKind.ABS, 0, 0, -8, 0.5f).snd(d("critic_punch2"), 1.2f, 0.7f);
        k.onSync(14, BOSS).fx("crater", 40).size(1.8f).shake(3f).snd(d("ki_explosion_impact"), 1f, 0.6f);
        k.onPartial(6, BOSS).fx("impact_star", 10).size(1.3f).impact(2).boss("hurt_top").shove(1f);
        miss(k);
        q.ev(116, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
    }

    /**
     * Super Boo preso na Sala do Espirito e do Tempo (o Piccolo destruiu a saida): ele grita tanto que a dimensao
     * racha. O branco da sala se abre num rasgo escuro, ele atravessa e o rasgo fecha atras dele. Sem fala: so o
     * grito, o tremor e o rasgo. No fim ele sai da luta de vez (a missao do DMZ conta).
     */
    static void buuChamberScream(EncScript s) {
        Phase p = s.phase(0.12f, "enc.dmzkicontrol.title.superbuu_rift").distance(9).lift(2.0).story();
        Beat b = p.beat(Kind.CINE, 156).killAtEnd();
        // ele para, olha em volta (sem saida) e comeca a tremer de raiva
        b.shot(0, 0, "group", 0, 2.4, 6.5, "boss", 0, 1.6, 0, 1.0f);
        b.ev(0, ALL).pose("dbz_guard", 20);
        b.ev(4, BOSS).boss("charge_on").fx("rage", 44).snd(d("aura_start"), 1f, 0.6f);
        b.shot(12, 0, "boss", 0.9, 2.0, 2.6, "boss", 0, 1.9, 0, 0.6f, -6f);
        // o grito: tres ondas, cada uma mais forte; o grupo e empurrado para tras
        b.ev(16, BOSS).boss("attack:bx_roar").fx("shockwave", 16).size(1.4f).shake(2.2f).snd(d("ki_explosion_charge"), 1.2f, 0.45f);
        b.shot(24, 0, "group", -2.0, 0.6, 3.0, "boss", 0, 2.2, 0, 1.15f, 8f);
        b.ev(24, ALL).pose("tremble", 30).move(MoveKind.OFFSET, 0, 0, 1.2, 0.12f);
        b.ev(30, BOSS).fx("shockwave", 16).size(1.8f).shake(3f).impact(1).snd(d("aura_start"), 1.2f, 0.4f);
        // o branco da sala racha atras dele
        b.ev(34, BOSS).fx("rift", 104).size(1f).snd(d("ki_explosion_impact"), 1.4f, 0.35f);
        b.shot(40, 10, "boss", 2.8, 0.6, -1.6, "boss", 0, 1.4, -3.4, 1.05f, -4f);
        b.ev(44, BOSS).boss("attack:bx_roar").fx("shockwave", 18).size(2.4f).shake(4f).impact(2).snd(d("ki_explosion_impact"), 1.5f, 0.3f);
        b.ev(46, ALL).move(MoveKind.OFFSET, 0, 0, 1.0, 0.12f);
        b.ev(62, BOSS).fx("shockwave", 20).size(3f).shake(3f).snd(d("ki_explosion_charge"), 1f, 0.35f);
        // o rasgo aberto: o grupo olha, ele vira as costas e entra
        b.shot(70, 0, "group", 0.6, 1.4, 4.4, "boss", 0, 1.4, -3.4, 0.9f, 2f);
        b.ev(70, BOSS).boss("charge_off");
        b.ev(80, ALL).pose("dbz_guard", 30);
        b.ev(84, BOSS).move(MoveKind.ABS, 0, 2.6, -3.4, 0.22f).fx("afterimage", 10).snd(ZANZOKEN, 0.7f, 0.7f);
        b.shot(98, 0, "group", -1.6, 1.0, 3.0, "boss", 0, 1.2, 0, 1.0f, 3f);
        // o rasgo fecha; o branco volta e a sala fica em silencio
        b.ev(118, BOSS).shake(1.5f).snd(d("ki_explosion_impact"), 0.8f, 0.5f);
        b.shot(128, 12, "group", 0, 2.0, 6.0, "boss", 0, 1.2, 0, 1.05f);
        b.ev(134, ALL).move(MoveKind.LANE, 0, 0, 0, 0.2f);
    }

    /**
     * Kid Boo: ricocheteia de um lado para o outro como uma bola, cada passagem um desvio; no fim o chute de
     * machado acerta e ele se espalha e se refaz.
     */
    static void kidBuuBounce(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 140).caption(cap("instinct"));
        q.shot(0, 0, "group", 0.4, 1.6, 4.0, "group", 0, 1.4, 0, 1.0f, 3f)
                .shot(80, 0, "mid", 5.0, 1.4, 1.0, "mid", 0, 1.6, 0, 1.0f, -4f);
        Key[] ks = {Key.DODGE, Key.UP, Key.DODGE, Key.DODGE};
        for (int i = 0; i < ks.length; i++) {
            Cue c = q.cue(18 + i * 14, Mode.TURN, ks[i], 4).lead(9).hurt(0.04f);
            c.tell(-6, BOSS).fx("afterimage", 6).moveTo(SELF, i % 2 == 0 ? 2.5 : -2.5, 0.5, -1.0, 1f).snd(ZANZOKEN, 0.6f, 1.3f);
            c.tell(-2, BOSS).boss("attack:in2").fx("speedlines", 6);
            if (ks[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.6, 0, 0.9f).fx("afterimage", 8).snd(ZANZOKEN);
                c.onHit(10, SELF).move(MoveKind.LANE, 0, 0, 0, 0.35f);
            } else dodge(c, MoveKind.HOP);
            c.onMiss(0, SELF).pose("hit_recoil", 12).fx("impact_star", 8).impact(2).shake(2f).snd(d("critic_punch1"));
        }
        q.ev(76, BOSS).move(MoveKind.ABS, 0, p.lift, 0, 0.5f);
        Cue k = together(q, 100, Key.DOWN, 0.07f);
        k.tell(-14, SELF).move(MoveKind.OFFSET, 0, 2.6, 0, 0.4f).pose("base.fly_idle", 14);
        k.onHit(0, SELF).pose("sx_axe_kick", 16).fx("afterimage", 8).move(MoveKind.CLOSE, 1.5, 1.2, 0, 1f).snd(ZANZOKEN, 0.8f, 1.3f);
        k.onSync(8, BOSS).fx("burst", 16).size(2f).impact(3).shake(4.5f).boss("knocked_out").snd(d("ki_explosion_impact"), 1.1f, 0.8f);
        k.onSync(10, BOSS).fx("crater", 30).size(1.3f);
        k.onPartial(8, BOSS).fx("impact_star", 10).size(1.2f).impact(2).boss("hurt_down");
        miss(k);
        q.ev(124, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        // ele se espalha e se refaz, rindo
        Beat r = p.beat(Kind.CINE, 36);
        r.shot(0, 0, "boss", 1.2, 1.0, 2.4, "boss", 0, 1.2, 0, 0.8f, 4f);
        r.ev(2, BOSS).fx("charge", 24).size(1f).snd(d("ki_charge_loop"), 0.7f, 1.6f);
        r.ev(8, BOSS).boss("reset");
        r.ev(18, BOSS).boss("attack:bx_double_arms").fx("aura_burst", 12).size(0.9f).shake(1.2f);
    }

    /**
     * Beerus: a voadora do grupo para num dedo dele e volta com um peteleco; na segunda vez o soco cheio de raiva
     * encosta, e ele mal se mexe.
     */
    static void beerusFinger(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 120).caption(cap("counter"));
        q.shot(0, 0, "mid", 4.0, 1.2, 0.6, "mid", 0, 1.6, 0, 0.95f, 4f)
                .shot(60, 0, "boss", 1.4, 1.2, 1.4, "boss", 0, 1.6, 0, 0.7f, -6f);
        Cue a = together(q, 24, Key.ATTACK, 0.02f);
        a.onHit(0, SELF).pose("sx_dropkick", 14).fx("afterimage", 8).move(MoveKind.CLOSE, 1.6, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1.2f);
        a.tell(5, BOSS).boss("attack:bx_finger_stop");
        a.onHit(6, SELF).fx("deflect_spark", 8).size(0.5f).impact(2).shake(1f).snd(d("block1"), 1f, 1.6f);
        a.onHit(9, SELF).pose("base.flyback", 16).move(MoveKind.OFFSET, 0, 0.5, 3.0, 0.5f).snd(d("knockback_character"), 0.7f, 1.2f);
        a.onHit(26, SELF).move(MoveKind.CLOSE, 0, 0, 0, 0.4f);
        a.onMiss(0, SELF).pose("hit_recoil", 12).impact(1);
        q.ev(54, ALL).fx("rage", 30).pose("evs.rage_scream", 12).shake(1.5f).snd(d("aura_start"), 1f, 1.2f);
        Cue g = together(q, 82, Key.ATTACK, 0.08f);
        g.onHit(0, SELF).pose("mc_cross2", 12).fx("afterimage", 8).move(MoveKind.CLOSE, 1.34, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 0.9f);
        g.onSync(5, BOSS).fx("impact_star", 14).size(1.6f).impact(3).shake(3.5f).boss("hurt_right").snd(d("critic_punch2"), 1.1f, 0.8f);
        g.onSync(7, BOSS).fx("shockwave", 16).size(1.6f);
        g.onPartial(5, BOSS).fx("impact_star", 9).size(1f).impact(2).boss("hurt_right");
        miss(g);
        q.ev(104, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
    }

    // ================================================================== Namekusei (Forcas Especiais e capangas)

    /** Rajada da palma do jogador no chefe, de perto (o fim do Cui, do Dodoria, do Jeice, do Zarbon). */
    private static Cue palmBlast(Beat q, int t, Phase p, double back, float dmg) {
        Cue c = together(q, t, Key.ATTACK, dmg);
        c.onHit(0, SELF).pose("ki.kameha_fire", 16).fx("dmz_beam", 16, BOSS).size(1.1f).snd(d("ki_kame_fire"), 1f, 1.1f).impact(2).shake(2f);
        c.onSync(6, BOSS).fx("sky_explosion", 30).size(1.5f).impact(3).shake(4.5f).boss("knocked_out")
                .move(MoveKind.ABS, 0, p.lift + 1.5, -back, 0.3f).snd(d("ki_explosion_impact"), 1.3f, 0.7f);
        c.onPartial(6, BOSS).fx("burst", 14).size(1.4f).impact(2).shake(2.5f).boss("hurt_down").shove(1.5f).snd(d("ki_explosion_impact"));
        c.onMiss(0, SELF).pose("hit_recoil", 10);
        return c;
    }

    /**
     * Cui: ele solta a rajada grande, acerta so a imagem que ficou para tras, e quem estava ali ja esta nas costas
     * dele: a cotovelada no estomago e a rajada a queima-roupa (o Vegeta no Cui).
     */
    static void cuiBehind(Phase p) {
        Beat b = p.beat(Kind.CINE, 30);
        b.shot(0, 0, "boss", 0.8, 1.6, 2.4, "boss", 0, 1.5, 0, 0.75f, 4f);
        b.ev(0, BOSS).boss("charge_on").fx("boss_charge", 28).snd(d("ki_explosion_charge"), 0.8f, 1.2f);
        b.ev(22, ALL).pose("dbz_guard", 10);
        Beat q = p.beat(Kind.PROMPT, 100).caption(cap("dodge"));
        q.shot(0, 0, "mid", 5.2, 1.0, 0.6, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(34, 0, "boss", -1.0, 1.5, -2.6, "boss", 0, 1.3, 0, 0.8f, -6f);
        Cue c = together(q, 20, Key.DODGE, 0.04f);
        c.tell(-12, BOSS).fx("kiblast", 12, SELF).size(1.6f).boss("attack").snd(d("kiblast_shoot"), 1f, 0.8f);
        c.onHit(0, SELF).fx("afterimage", 14).snd(ZANZOKEN, 1f, 0.9f).move(MoveKind.ABS, 0, p.lift, -1.6, 1f).pose("dbz_guard", 14);
        c.onHit(2, SELF).fx("blast_behind", 14).size(1.3f).snd(d("ki_explosion_impact"), 0.8f, 1.1f);
        c.onMiss(0, SELF).fx("burst", 12).size(1.1f).pose("base.flyback", 16).impact(2).shake(3f)
                .move(MoveKind.OFFSET, 0, 0.6, 3.2, 0.4f).snd(d("ki_explosion_impact"));
        q.ev(14, BOSS).boss("charge_off");
        Cue g = together(q, 52, Key.ATTACK, 0.06f);
        g.onHit(0, SELF).pose("dbz_gut_punch", 24).move(MoveKind.CLOSE, 1.74, 0, 0, 1f).snd(ZANZOKEN, 0.6f, 1.3f);
        g.onSync(6, BOSS).fx("impact_star", 14).size(1.9f).impact(3).shake(3.5f).boss("hurt_down").snd(d("critic_punch2"), 1.1f, 0.8f);
        g.onPartial(6, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_down");
        miss(g);
        palmBlast(q, 80, p, 5, 0.08f);
        recover(p, -1);
    }

    /**
     * Dodoria: ele vem com a investida de corpo inteiro, quem desvia torce o braco dele nas costas; ele se solta e
     * foge voando, e a rajada pega ele no ar (o Vegeta no Dodoria).
     */
    static void dodoriaArmLock(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 70).caption(cap("dodge"));
        q.shot(0, 0, "mid", 5.4, 1.0, 0.6, "mid", 0, 1.3, 0, 0.95f, 4f);
        Cue c = q.cue(24, Mode.TURN, Key.DODGE, 4).lead(14).hurt(0.06f);
        c.tell(-12, BOSS).moveTo(SELF, 0, 0, -1.2, 0.8f).fx("speedlines", 12).snd(d("tp_short"), 0.8f, 0.6f);
        c.tell(-3, BOSS).boss("attack:in3");
        dodge(c, MoveKind.MIRROR);
        c.onMiss(0, SELF).pose("base.flyback", 16).fx("impact_star", 9).impact(2).shake(2.5f).move(MoveKind.OFFSET, 0, 0.6, 3.4, 0.4f).snd(d("critic_punch2"));
        q.ev(50, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        // o braco torcido nas costas
        Beat b = p.beat(Kind.CINE, 30);
        b.shot(0, 0, "boss", -1.4, 1.5, -2.2, "boss", 0, 1.4, 0, 0.7f, -5f);
        b.ev(0, 0).fx("afterimage", 10).snd(ZANZOKEN).move(MoveKind.ABS, 0, p.lift, -1.0, 1f);
        b.ev(4, BOSS).fx("grab", 22, 0).boss("hurt_right").snd(d("block3"), 1f, 0.7f);
        b.ev(5, 0).pose("dbz_guard", 20);
        b.ev(14, BOSS).boss("hurt_left").impact(1).shake(1.5f).snd(d("critic_punch1"), 0.9f, 0.6f);
        Beat m = p.beat(Kind.MASH, 90).caption(cap("hold")).tug(0.014f, 0.05f).start(0.5f).surge(30, 60);
        m.shot(0, 0, "boss", -1.6, 1.4, -2.4, "boss", 0, 1.4, 0, 0.75f, 4f);
        m.ev(0, BOSS).fx("grab", 90, 0).boss("charge_on");
        Beat w = m.onWin(20, 0.05f);
        w.ev(0, BOSS).boss("hurt_down").fx("impact_star", 10).size(1.4f).impact(2).shake(2.5f).snd(d("critic_punch2"));
        Beat l = m.onLose(24, 0.03f);
        l.ev(0, 0).pose("base.flyback", 18).move(MoveKind.OFFSET, 0, 0.5, 2.6, 0.4f).fx("impact_star", 8).impact(1);
        // ele foge voando; a rajada pega ele no ar
        Beat f = p.beat(Kind.CINE, 24);
        f.shot(0, 0, "group", 0.8, 1.2, 3.2, "boss", 0, 1.6, 0, 0.9f, 3f);
        f.ev(0, BOSS).boss("charge_off").fx("speedlines", 20).move(MoveKind.ABS, 0, p.lift + 4, -9, 0.18f).snd(d("tp_short"), 0.8f, 0.5f);
        f.ev(4, ALL).move(MoveKind.LANE, 0, 0, 0, 0.35f).pose("ki.kameha_cast", 18);
        Beat q2 = p.beat(Kind.PROMPT, 60).caption(cap("aim"));
        q2.shot(0, 0, "group", 0.6, 1.6, 3.6, "boss", 0, 1.0, 0, 0.95f, 3f);
        palmBlast(q2, 22, p, 12, 0.08f);
        recover(p, -1);
    }

    /** Zarbon (bonito): o grupo acerta o rosto dele, e ele se irrita a ponto de mostrar a outra forma. */
    static void zarbonFace(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 90).caption(cap("counter"));
        q.shot(0, 0, "mid", 4.6, 1.2, 0.6, "mid", 0, 1.5, 0, 0.95f, 4f)
                .shot(44, 0, "boss", 0.4, 1.7, 1.3, "boss", 0, 1.7, 0, 0.55f, -5f);
        int[] ts = {20, 40};
        for (int i = 0; i < ts.length; i++) {
            Cue c = q.cue(ts[i], Mode.TURN, Key.UP, 4).lead(12).hurt(0.04f);
            c.tell(-9, BOSS).moveTo(SELF, 0, 0, -1.3, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 1.2f);
            c.tell(-3, BOSS).boss("attack:in3");
            c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.6, 0, 0.7f).fx("afterimage", 8).snd(ZANZOKEN);
            c.onHit(10, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            c.onMiss(0, SELF).pose("base.flyback", 14).fx("impact_star", 8).impact(2).shake(2f).move(MoveKind.OFFSET, 0, 0.6, 3, 0.4f).snd(d("critic_punch1"));
            c.onMiss(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        }
        Cue g = together(q, 66, Key.ATTACK, 0.06f);
        g.onHit(0, SELF).pose("mc_cross", 12).fx("afterimage", 8).move(MoveKind.CLOSE, 1.34, 0, 0, 1f).snd(ZANZOKEN, 0.7f, 1.1f);
        g.onSync(5, BOSS).fx("impact_star", 12).size(1.6f).impact(3).shake(3f).boss("hurt_top").shove(1.2f).snd(d("critic_punch2"));
        g.onPartial(5, BOSS).fx("impact_star", 8).size(1.1f).impact(2).boss("hurt_top");
        miss(g);
        // tocou no rosto: a aura dele explode de raiva
        Beat b = p.beat(Kind.CINE, 36);
        face(b, 0, 0, 1.7, -5f);
        b.shot(18, 0, "boss", 0.8, 1.2, 3.0, "boss", 0, 1.5, 0, 0.9f, 4f);
        b.ev(4, BOSS).fx("rage", 30).shake(1.5f).snd(d("aura_start"), 1f, 0.6f);
        b.ev(18, BOSS).fx("aura_burst", 16).size(1.4f).impact(2).shake(3f).boss("charge_on");
        b.ev(18, ALL).pose("dbz_guard", 18).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        b.ev(34, BOSS).boss("charge_off");
    }

    /**
     * Zarbon monstro: o abraco de urso (quem foi pego aperta para se soltar), e na revanche o soco que atravessa e
     * a rajada que joga ele longe (o Vegeta depois do tanque de cura).
     */
    static void zarbonMonsterEnd(Phase p) {
        Beat b = p.beat(Kind.CINE, 26);
        b.shot(0, 0, "mid", 5, 1.3, 1.2, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(14, 0, "p0", 0.5, 1.6, -1.3, "p0", 0, 1.4, 0, 0.6f, -6f);
        b.ev(0, BOSS).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.7f).moveTo(0, 0, 0, -1.0, 1f);
        b.ev(8, BOSS).boss("attack:dmz").fx("grab", 150, 0);
        b.ev(10, 0).pose("tremble", 140).impact(2).shake(2f).snd(d("block3"), 1f, 0.6f);
        Beat m = p.beat(Kind.MASH, 120).caption(cap("break_free")).tug(0.012f, 0.06f).start(0.42f).surge(40, 80);
        m.shot(0, 0, "p0", 1.6, 1.2, 2.6, "p0", 0, 1.4, 0, 0.75f, 5f);
        m.ev(0, BOSS).fx("grab", 120, 0);
        m.ev(0, 0).pose("tremble", 120).fx("charge", 120);
        Beat w = m.onWin(24, 0.04f);
        w.ev(0, 0).fx("aura_burst", 16).impact(2).shake(2.5f).pose("evs.rage_scream", 14);
        w.ev(0, BOSS).boss("hurt_top").shove(1.2f);
        Beat l = m.onLose(30, 0.08f);
        l.ev(0, 0).fx("impact_star", 12).size(1.4f).impact(3).shake(3f).pose("base.flyback", 20).move(MoveKind.OFFSET, 0, 0.4, 3.6, 0.4f)
                .snd(d("critic_punch2"));
        l.ev(22, 0).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        Beat q = p.beat(Kind.PROMPT, 90).caption(cap("rage"));
        q.shot(0, 0, "mid", 4.8, 0.8, 0.6, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(30, 0, "boss", 1.5, 1.0, 1.8, "boss", 0, 1.2, 0, 0.75f, -6f);
        q.ev(0, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).fx("rage", 24);
        Cue g = together(q, 24, Key.ATTACK, 0.08f);
        g.onHit(0, SELF).pose("dbz_gut_punch", 26).fx("afterimage", 8).move(MoveKind.CLOSE, 1.74, 0, 0, 1f).snd(ZANZOKEN, 0.7f, 1f);
        g.onSync(6, BOSS).fx("impact_star", 16).size(2.2f).impact(3).shake(4f).boss("hurt_down").snd(d("critic_punch2"), 1.3f, 0.6f);
        g.onSync(8, BOSS).fx("blast_behind", 16).size(1.2f);
        g.onPartial(6, BOSS).fx("impact_star", 10).size(1.4f).impact(2).boss("hurt_down");
        miss(g);
        palmBlast(q, 58, p, 9, 0.08f);
        recover(p, -1);
    }

    /**
     * Guldo: ele prende a respiracao e o tempo para (os golpes chegam sem aviso), depois prende todos no ar com a
     * mente; quando o ar acaba, o grupo ja esta atras dele e o golpe de mao corta (o Vegeta no Guldo).
     */
    static void guldoChop(Phase p) {
        Beat b = p.beat(Kind.CINE, 30);
        face(b, 0, 0, 1.2, 5f);
        b.shot(14, 0, "group", 1.4, 1.2, 3.2, "boss", 0, 1.0, 0, 0.9f);
        b.ev(0, BOSS).boss("charge_on").fx("telekinesis", 30).snd(d("ki_explosion_charge"), 0.7f, 1.6f);
        b.ev(4, ALL).pose("tremble", 26).impact(1);
        Beat m = p.beat(Kind.MASH, 110).caption(cap("break_free")).tug(0.012f, 0.05f).start(0.45f).surge(40, 70);
        m.shot(0, 0, "group", 1.6, 1.2, 3, "group", 0, 1.4, 0, 0.8f, 5f);
        m.ev(0, BOSS).fx("telekinesis", 110);
        m.ev(0, ALL).pose("tremble", 110).fx("charge", 110);
        Beat w = m.onWin(20, 0.03f);
        w.ev(0, ALL).fx("aura_burst", 14).impact(2).shake(2f).pose("evs.rage_scream", 14);
        w.ev(0, BOSS).boss("hurt_top");
        Beat l = m.onLose(30, 0.07f);
        l.ev(0, ALL).fx("burst", 12).pose("base.flyback", 22).impact(2).shake(3f).move(MoveKind.OFFSET, 0, -1, 4, 0.4f).snd(d("ki_explosion_impact"));
        l.ev(24, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        Beat q = p.beat(Kind.PROMPT, 70).caption(cap("counter"));
        q.shot(0, 0, "boss", -1.4, 1.2, -2.4, "boss", 0, 1.1, 0, 0.75f, -5f);
        q.ev(0, BOSS).boss("charge_off");
        Cue c = together(q, 26, Key.ATTACK, 0.10f);
        c.tell(-12, SELF).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.8f).move(MoveKind.ABS, 0, p.lift, -1.5, 1f);
        c.onHit(0, SELF).pose("sx_spin_backfist", 16);
        c.onSync(7, BOSS).fx("cut", 14).size(1.6f).impact(3).shake(4f).boss("knocked_out").snd(d("critic_punch2"), 1.2f, 1.1f);
        c.onPartial(7, BOSS).fx("impact_star", 10).size(1.3f).impact(2).boss("hurt_down");
        miss(c);
        q.ev(56, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        recover(p, -1);
    }

    /**
     * Recoome: a pose inteira do Ultra Fighting Bomber e a carga rosa; antes de soltar, uma cotovelada no estomago
     * sem dizer nada e ele cai de cara (o Goku chegando em Namekusei). Perdeu o tempo: a explosao joga todos longe.
     */
    static void recoomeElbow(Phase p) {
        Beat b = p.beat(Kind.CINE, 44);
        b.shot(0, 0, "boss", 0.4, 0.6, 3.2, "boss", 0, 1.8, 0, 0.95f, -6f)
                .shot(22, 0, "boss", -1.4, 2.4, 2.4, "boss", 0, 1.4, 0, 0.85f, 6f);
        b.ev(2, BOSS).boss("attack:bx_hero_pose").snd(d("aura_start"), 0.8f, 1.3f);
        b.ev(20, BOSS).boss("attack:bx_double_arms");
        b.ev(22, BOSS).boss("charge_on").fx("boss_charge", 60).snd(d("ki_explosion_charge"), 1f, 0.9f);
        b.ev(30, ALL).pose("dbz_guard", 14);
        Beat q = p.beat(Kind.PROMPT, 70).caption(cap("rush"));
        q.shot(0, 0, "mid", 4.2, 0.6, 0.4, "mid", 0, 1.5, 0, 0.95f, 4f)
                .shot(28, 0, "boss", 1.6, 0.8, 1.6, "boss", 0, 1.6, 0, 0.7f, -6f);
        Cue g = together(q, 20, Key.ATTACK, 0.12f);
        g.onHit(0, SELF).pose("dbz_gut_punch", 30).fx("afterimage", 8).move(MoveKind.CLOSE, 1.74, 0, 0, 1f).snd(ZANZOKEN, 0.9f, 0.9f);
        g.onSync(6, BOSS).fx("impact_star", 16).size(2.2f).impact(3).shake(4f).boss("hurt_down").snd(d("critic_punch2"), 1.3f, 0.6f);
        g.onSync(7, BOSS).boss("charge_off");
        g.onSync(22, BOSS).boss("knocked_out").move(MoveKind.ABS, 0, 0, -1.5, 0.3f);
        g.onSync(30, BOSS).fx("crater", 24).size(1.1f).shake(1.5f);
        g.onPartial(6, BOSS).fx("impact_star", 10).size(1.4f).impact(2).boss("hurt_down");
        g.onPartial(7, BOSS).boss("charge_off");
        g.onMiss(0, BOSS).boss("charge_off").fx("burst", 20).size(2.6f).impact(3).shake(5f).snd(d("ki_explosion_impact"), 1.4f, 0.7f);
        g.onMiss(1, SELF).pose("base.flyback", 24).move(MoveKind.OFFSET, 0, 1, 6, 0.4f);
        q.ev(56, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        recover(p, -1);
    }

    /**
     * Burter, o mais rapido do universo: ele roda o grupo deixando imagens; quem sente de onde ele vem fica com o
     * chute nas costas e ele cai desacordado (o Goku mais rapido que ele).
     */
    static void burterOutrun(Phase p) {
        Beat b = p.beat(Kind.CINE, 26);
        b.shot(0, 0, "group", 0, 3.2, 6, "group", 0, 1.0, 0, 1.1f);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            b.ev(2 + i * 5, BOSS).fx("afterimage", 8).snd(ZANZOKEN, 0.6f, 1.2f + i * 0.08f)
                    .move(MoveKind.ABS, Math.cos(a) * 4.5, p.lift, p.distance * 0.5 + Math.sin(a) * 4.5, 1f);
        }
        b.ev(8, ALL).pose("dbz_guard", 18);
        Beat q = p.beat(Kind.PROMPT, 80).caption(cap("sense"));
        q.shot(0, 0, "me", 0.9, 1.7, 3.6, "me", 0, 1.3, -4.0, 1.08f);
        Cue c = q.cue(30, Mode.TURN, Key.ATTACK, 6).lead(12).dmg(0.10f).hurt(0.05f).sense();
        c.tell(-22, BOSS).fx("afterimage", 10).snd(ZANZOKEN, 0.9f, 1.3f);
        c.tell(-21, BOSS).move(MoveKind.ABS, 0, p.lift + 30, -30, 1f);
        c.tell(-5, BOSS).senseMove(c.index);
        c.onHit(0, SELF).pose("sx_spin_heel", 16).move(MoveKind.CLOSE, 1.4, 0, 0, 1f);
        c.onHit(7, BOSS).fx("impact_star", 16).size(2f).impact(3).shake(4f).boss("knocked_out").shove(2f).snd(d("critic_punch2"), 1.2f, 0.8f);
        c.onMiss(0, SELF).pose("hit_recoil", 12).fx("impact_star", 8).impact(2).shake(2f).snd(d("critic_punch1"));
        q.ev(54, BOSS).fx("crater", 24).size(1f);
        q.ev(60, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        recover(p, -1);
    }

    /** Jeice: a Crusher Ball vermelha passa por quem desvia; ele foge para avisar o capitao e a rajada pega ele. */
    static void jeiceCrusher(Phase p) {
        Beat b = p.beat(Kind.CINE, 30);
        b.shot(0, 0, "boss", 0.8, 2.0, 2.4, "boss", 0, 2.4, 0, 0.8f, 4f);
        b.ev(0, BOSS).boss("charge_on").fx("finger_glow", 26).snd(d("ki_explosion_charge"), 0.9f, 1.3f);
        b.ev(18, ALL).pose("dbz_guard", 12);
        Beat q = p.beat(Kind.PROMPT, 60).caption(cap("dodge"));
        q.shot(0, 0, "mid", 6.0, 1.4, 1.0, "mid", 0, 1.4, 0, 1.0f, 5f);
        Cue c = together(q, 24, Key.UP, 0.05f);
        c.tell(-16, BOSS).fx("kiblast", 16, SELF).size(2.4f).boss("attack").snd(d("kiblast_shoot"), 1.2f, 0.6f);
        c.tell(-14, BOSS).boss("charge_off");
        c.onHit(0, SELF).pose("float_spread", 12).move(MoveKind.OFFSET, 0, 2.2, 0, 0.8f).fx("afterimage", 10).snd(ZANZOKEN);
        c.onHit(3, SELF).fx("blast_behind", 16).size(1.6f).snd(d("ki_explosion_impact"), 0.9f, 0.9f);
        c.onHit(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        c.onMiss(0, SELF).fx("burst", 14).size(1.4f).pose("base.flyback", 20).impact(2).shake(3.5f)
                .move(MoveKind.OFFSET, 0, 0.8, 4, 0.4f).snd(d("ki_explosion_impact"));
        c.onMiss(18, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        Beat f = p.beat(Kind.CINE, 22);
        f.shot(0, 0, "group", 0.8, 1.2, 3.2, "boss", 0, 1.6, 0, 0.9f, 3f);
        f.ev(0, BOSS).fx("speedlines", 18).move(MoveKind.ABS, 0, p.lift + 5, -10, 0.18f).snd(d("tp_short"), 0.8f, 0.7f);
        f.ev(2, ALL).pose("ki.kameha_cast", 18);
        Beat q2 = p.beat(Kind.PROMPT, 60).caption(cap("aim"));
        q2.shot(0, 0, "group", 0.6, 1.6, 3.6, "boss", 0, 1.0, 0, 0.95f, 3f);
        palmBlast(q2, 22, p, 13, 0.08f);
        recover(p, -1);
    }

    /**
     * Ginyu no corpo do Goku: ele nao sabe usar o corpo e a rajada sai fraca; tenta a Troca de Corpos de novo, o
     * grupo sai da frente do raio. Quando ele cai de vez, o sapo-Ginyu aparece no lugar
     * ({@code EncounterDirector.onGinyuDeath}).
     */
    static void ginyuFrog(Phase p) {
        Beat b = p.beat(Kind.CINE, 30);
        b.shot(0, 0, "boss", 0.8, 1.6, 2.4, "boss", 0, 1.5, 0, 0.75f, 4f);
        b.ev(0, BOSS).boss("charge_on").fx("boss_charge", 22).snd(d("ki_charge_loop"), 0.7f, 1.2f);
        // a rajada morre na mao: ele nao controla o ki do corpo novo
        b.ev(20, BOSS).boss("attack").fx("burst", 6).size(0.4f).snd(d("ki_explosion_impact"), 0.4f, 1.8f);
        b.ev(22, BOSS).boss("charge_off");
        b.ev(24, ALL).pose("dbz_guard", 10);
        Cue c;
        Beat q = p.beat(Kind.PROMPT, 60).caption(cap("counter"));
        q.shot(0, 0, "mid", 4.6, 1.0, 0.6, "mid", 0, 1.5, 0, 0.95f, 4f);
        c = together(q, 22, Key.ATTACK, 0.08f);
        c.onHit(0, SELF).pose("sx_dropkick", 14).fx("afterimage", 8).move(MoveKind.CLOSE, 1.6, 0, 0, 1f).snd(ZANZOKEN, 0.8f, 1.1f);
        c.onSync(6, BOSS).fx("impact_star", 14).size(1.8f).impact(3).shake(3.5f).boss("hurt_top").move(MoveKind.ABS, 0, p.lift + 1, -3, 0.4f)
                .snd(d("critic_punch2"));
        c.onPartial(6, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_top");
        miss(c);
        q.ev(44, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        // a Troca de Corpos outra vez: todos saem da frente
        Beat t = p.beat(Kind.CINE, 30);
        t.shot(0, 0, "boss", 0.8, 1.6, 2.4, "boss", 0, 1.6, 0, 0.75f);
        face(t, 14, 0, 1.6, 5f);
        t.ev(0, BOSS).boss("charge_on").fx("boss_charge", 30).snd(d("ki_explosion_charge"), 0.8f, 1.4f);
        Beat d2 = p.beat(Kind.PROMPT, 56).caption(cap("dodge"));
        d2.shot(0, 0, "mid", 6, 1.2, 1.2, "mid", 0, 1.5, 0, 1.0f, 4f);
        Cue u = d2.cue(26, Mode.EACH, Key.UP, 4).lead(18).hurt(0.08f);
        u.tell(-6, BOSS).fx("boss_laser", 14, SELF).size(1.4f).snd(d("laserbeam"), 1f, 1.5f).boss("charge_off");
        u.onHit(0, SELF).pose("float_spread", 12).move(MoveKind.OFFSET, 0, 2.2, 0, 0.8f).fx("afterimage", 10).snd(ZANZOKEN);
        u.onHit(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        u.onMiss(0, SELF).pose("tremble", 24).fx("burst", 12).size(0.8f).impact(2).shake(3f).snd(d("ki_explosion_impact"));
        Beat e = p.beat(Kind.CINE, 30);
        e.shot(0, 0, "boss", 0.6, 0.8, 2.2, "boss", 0, 0.6, 0, 0.8f, -4f);
        e.ev(2, BOSS).fx("aura_burst", 14).size(0.9f).impact(2).shake(1.5f).boss("knocked_out").snd(d("ki_explosion_impact"), 0.7f, 1.5f);
        e.ev(20, ALL).pose("dbz_guard", 10);
    }

    // ================================================================== momentos grandes (5.23)

    /**
     * Cell Perfeito, depois do Kamehameha: o soco no estomago que faz ele vomitar a Androide 18, o corpo inchando
     * para explodir a Terra e o Teletransporte: o grupo encosta nele e some junto; a explosao e la longe.
     */
    static void cellSelfDestruct(Phase p) {
        Beat q = p.beat(Kind.PROMPT, 74).caption(cap("counter"));
        q.shot(0, 0, "mid", 4.4, 1.2, 0.8, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(34, 0, "boss", 1.1, 1.1, 1.7, "boss", 0, 1.2, 0, 0.6f, -5f)
                .shot(52, 0, "group", 0.6, 1.0, 3.0, "boss", 0, 1.3, 0, 0.85f, 3f);
        q.ev(0, BOSS).boss("reset").move(MoveKind.ABS, 0, 0, 0, 0.2f).fx("rage", 24).snd(d("aura_start"), 1f, 0.6f);
        Cue k = together(q, 28, Key.ATTACK, 0.04f);
        k.tell(-12, BOSS).moveTo(0, 0, 0, -1.5, 1f).fx("afterimage", 8).snd(ZANZOKEN, 0.9f, 0.8f);
        k.tell(-4, BOSS).boss("attack:in4");
        k.onHit(0, SELF).pose("dbz_gut_punch", 16).move(MoveKind.CLOSE, 1.74, 0, 0, 0.9f);
        k.onSync(6, BOSS).fx("gut_dent", 24).size(1.3f).impact(3).shake(4.5f).boss("hurt_top2").snd(d("critic_punch2"), 1.4f, 0.6f);
        k.onSync(7, BOSS).fx("dmz_impact", 16).size(1.5f);
        k.onSync(8, BOSS).fx("shockwave", 16).size(1.2f);
        k.onSync(9, BOSS).fx("rocks_blast", 1).size(1.6f);
        k.onPartial(6, BOSS).fx("gut_dent", 14).size(0.9f).impact(2).shake(2f).boss("hurt_top2").snd(d("punch4"));
        miss(k);
        // ele se dobra, cambaleia para tras e devolve a 18 (o corpo perde a forma perfeita)
        q.ev(44, BOSS).boss("hurt_top2").move(MoveKind.ABS, 0, 0, -1.6, 0.18f);
        q.ev(56, BOSS).fx("burst", 10).size(0.6f).shake(1.2f).snd(d("knockback_character"), 0.8f, 0.6f);
        q.ev(62, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);

        // o corpo inchando: rindo, cada vez maior, brilhando
        Beat b = p.beat(Kind.CINE, 140);
        b.shot(0, 0, "boss", 0.9, 1.5, 2.8, "boss", 0, 1.5, 0, 0.85f, 3f);
        face(b, 28, 6, 1.75, -5f);
        b.shot(56, 8, "group", 0.8, 1.0, 3.6, "boss", 0, 2.4, 0, 1.0f, 4f);
        eyes(b, 88, 4f);
        b.shot(108, 6, "group", 0, 2.2, 7.5, "boss", 0, 2.6, 0, 1.1f);
        b.ev(0, BOSS).boss("reset").move(MoveKind.ABS, 0, 0, -1.6, 0.3f);
        b.ev(10, BOSS).boss("attack:base.explodecell@460").snd(d("ki_explosion_charge"), 1.1f, 0.45f);
        b.ev(10, BOSS).fx("swell", 110).size(1.45f);
        b.ev(10, BOSS).fx("rocks_blast", 1).size(0.8f);
        b.ev(16, BOSS).fx("boss_charge", 420).size(1.7f);
        b.ev(40, BOSS).shake(1f).snd(d("ki_charge_loop"), 0.7f, 0.5f);
        b.ev(80, BOSS).shake(1.6f);
        b.ev(118, BOSS).shake(2.2f).snd(d("ki_explosion_charge"), 1.2f, 0.6f);
        b.ev(60, ALL).pose("dbz_guard", 70);

        // o Teletransporte: dois dedos na testa, encosta nele e some junto
        Beat t = p.beat(Kind.PROMPT, 80).caption(cap("teleport"));
        t.shot(0, 0, "mid", 5.2, 1.4, 0.8, "mid", 0, 1.8, 0, 1.0f, 3f)
                .shot(40, 0, "boss", 1.4, 1.6, 2.4, "boss", 0, 2.0, 0, 0.9f, -4f);
        t.ev(0, BOSS).shake(2.6f);
        Cue c = t.cue(30, Mode.ALL, Key.UP, 6).lead(22).hurt(0.18f);
        c.tell(-20, SELF).pose("evs.dimensional_teleport", 20).fx("charge", 18).size(0.5f).snd(d("ki_charge_loop"), 0.6f, 1.6f);
        c.onHit(0, SELF).fx("afterimage", 8).move(MoveKind.CLOSE, 1.1, 0, 0, 1f).snd(ZANZOKEN, 1f, 0.8f);
        c.onHit(1, SELF).pose("base.block", 30);
        // atrasou: a onda da explosao comeca e pega quem nao chegou
        c.onMiss(0, BOSS).fx("burst", 12).size(1.6f).impact(2).shake(3f).snd(d("ki_explosion_impact"), 1f, 0.8f);
        c.onMiss(2, SELF).pose("base.flyback", 16).move(MoveKind.OFFSET, 0, 0.6, 2.6, 0.4f);
        c.onMiss(18, SELF).fx("afterimage", 8).move(MoveKind.CLOSE, 1.1, 0, 0, 1f).snd(ZANZOKEN, 1f, 0.8f);

        // somem os dois; a explosao acontece longe, no horizonte, e quem foi volta
        Beat f = p.beat(Kind.CINE, 130).killAtEnd();
        f.shot(0, 0, "boss", 2.6, 1.4, 3.0, "boss", 0, 1.6, 0, 0.9f, 3f)
                .shot(12, 0, "arena", 0, 2.0, 7.0, "arena", 0, 2.0, 0, 1.05f)
                .shot(34, 0, "arena", 0, 1.2, 6.0, "arena", 0, 14, -60, 1.0f, -2f)
                .shot(96, 10, "group", 0.8, 1.2, 3.6, "group", 0, 1.4, 0, 0.9f, 3f);
        f.ev(2, ALL).fx("vanish", 82).snd(d("tp_short"), 1f, 0.9f);
        f.ev(2, BOSS).fx("vanish", 400);
        f.ev(3, BOSS).fx("afterimage", 8);
        f.ev(6, BOSS).move(MoveKind.ABS, 0, 18, -64, 1f);
        f.ev(44, BOSS).fx("sky_explosion", 60).size(7f).snd(d("ki_explosion_impact"), 1.8f, 0.35f);
        f.ev(44, ALL).fx("whiteout", 26).shake(2.5f);
        f.ev(46, BOSS).fx("shockwave", 30).size(6f);
        f.ev(84, ALL).fx("afterimage", 8).pose("base.fly_idle", 40).snd(ZANZOKEN, 0.8f, 1.2f);
    }

    /**
     * Boo Gordo: a Explosao Final. O grupo junta tudo o que tem num ponto so e explode junto com o Boo; ele vira
     * pedacos, os pedacos se juntam e ele volta rindo.
     */
    static void buuFinalExplosion(Phase p) {
        Beat b = p.beat(Kind.CINE, 110);
        b.shot(0, 0, "boss", 0.9, 1.4, 2.6, "boss", 0, 1.3, 0, 0.8f, 3f);
        eyes(b, 30, -3f);
        b.shot(56, 8, "group", 0.6, 0.8, 3.0, "group", 0, 1.4, 0, 0.8f, 5f);
        b.shot(84, 0, "group", 0, 3.0, 8.0, "group", 0, 1.2, 0, 1.1f);
        b.ev(0, BOSS).boss("attack:dmz").snd(d("aura_start"), 0.8f, 1.4f);
        b.ev(20, ALL).move(MoveKind.CLOSE, 2.4, 0, 0, 0.3f);
        b.ev(30, ALL).pose("ki.explosion_cast", 200).fx("aura_burst", 24).size(1.8f).impact(2).shake(2f).snd(d("transform_on"), 1f, 0.8f);
        b.ev(36, ALL).fx("charge", 200).size(1.6f).snd(d("ki_charge_loop"), 1f, 0.7f);
        b.ev(60, BOSS).boss("hurt_left").shake(1.5f);
        b.ev(84, ALL).fx("rage", 26).shake(2f);

        Beat m = p.beat(Kind.MASH, 140).caption(cap("endure")).tug(0.010f, 0.045f).start(0.5f).surge(50, 80).surge(100, 125);
        m.shot(0, 0, "mid", 5.4, 1.0, 0.6, "mid", 0, 1.6, 0, 1.0f, 4f)
                .shot(70, 20, "group", 0.4, 0.6, 2.6, "group", 0, 1.5, 0, 0.7f, -5f);
        m.ev(0, ALL).pose("ki.explosion_cast", 140).fx("aura_burst", 140).size(2.2f).shake(1.5f);
        m.ev(0, BOSS).boss("attack:dmz").fx("boss_charge", 140).size(1.2f);
        m.ev(50, ALL).shake(2.5f).fx("shockwave", 16).size(2f);
        m.ev(100, ALL).shake(3.2f).fx("shockwave", 16).size(2.6f);

        Beat win = m.onWin(170, 0.10f);
        finalExplosion(p, win, 8f, true);
        Beat lose = m.onLose(170, 0.16f);
        finalExplosion(p, lose, 4.5f, false);
    }

    private static void finalExplosion(Phase p, Beat e, float size, boolean apart) {
        e.shot(0, 0, "group", 0, 1.6, 6, "group", 0, 1.4, 0, 1.05f)
                .shot(6, 0, "arena", 0, 9, 17, "arena", 0, 1.5, 0, 1.15f)
                .shot(80, 10, "boss", 1.4, 0.6, 3.4, "boss", 0, 0.9, 0, 0.9f, 4f)
                .shot(140, 8, "group", 0.8, 1.0, 4.0, "boss", 0, 1.4, 0, 0.95f, -3f);
        e.ev(0, ALL).pose("ki.explosion_fire", 60).impact(3).shake(6f).snd(d("ki_explosion_impact"), 1.8f, 0.4f);
        e.ev(0, ALL).fx("whiteout", apart ? 50 : 30);
        e.ev(1, ALL).fx("burst", 40).size(size);
        e.ev(2, BOSS).fx("rocks_blast", 1).size(2f);
        e.ev(2, ALL).fx("dmz_shockwave", 34).size(size * 1.2f);
        e.ev(3, BOSS).fx("crater", 80).size(size * 0.5f);
        e.ev(4, BOSS).fx("sky_explosion", 40).size(size * 0.6f);
        e.ev(6, ALL).fx("shockwave", 30).size(size);
        e.ev(60, ALL).pose("base.hurt_down", 60).hurt(0.08f);
        if (apart) {
            // em pedacos: some, os pedacos se juntam e ele volta crescendo
            e.ev(2, BOSS).fx("disintegrate", 40).size(2.2f).boss("knocked_out");
            e.ev(30, BOSS).fx("vanish", 70);
            e.ev(80, BOSS).fx("swell", 1).size(0.25f);
            e.ev(100, BOSS).fx("swell", 50).size(1f);
            e.ev(100, BOSS).fx("charge", 50).size(1.2f).boss("reset").snd(d("ki_charge_loop"), 0.8f, 1.6f);
        } else {
            e.ev(2, BOSS).boss("knocked_out").shove(2f);
            e.ev(90, BOSS).fx("charge", 40).size(1f).boss("reset").snd(d("ki_charge_loop"), 0.8f, 1.6f);
        }
        e.ev(150, BOSS).boss("attack:dmz").move(MoveKind.ABS, 0, p.lift, 0, 0.2f).snd(d("aura_start"), 0.8f, 1.5f);
        e.ev(150, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("dbz_guard", 18);
    }

    /**
     * Super Boo em dupla: os brincos Potara. Um poe o brinco, os dois viram um so (o segundo some) e o Vegetto bate
     * no Boo como quer: a danca de golpes dele e a espada de ki. Depois a absorcao separa os dois de novo.
     */
    static void vegitoPotara(Phase p) {
        int duo = EncScript.DUO;
        Beat b = p.beat(Kind.CINE, 96).groups(duo);
        b.shot(0, 0, "group", 0, 1.4, 4.4, "group", 0, 1.5, 0, 0.85f, 3f)
                .shot(22, 0, "p0", 0.35, 1.65, 1.0, "p0", 0, 1.62, 0, 0.5f, -4f)
                .shot(46, 4, "group", 2.4, 1.2, 3.0, "group", 0, 1.4, 0, 0.9f, 4f)
                .shot(70, 0, "p0", 0.6, 1.5, 2.6, "p0", 0, 1.4, 0, 0.75f, -3f);
        b.ev(0, 1).moveTo(0, 2.0, 0, 0, 0.3f);
        b.ev(6, 0).pose("base.fusion_pothala_left", 56).snd(d("tp_short"), 0.6f, 1.6f);
        b.ev(6, 1).pose("base.fusion_pothala_right", 56);
        b.ev(40, 1).moveTo(0, 0, 0, 0, 0.35f);
        b.ev(52, 0).fx("whiteout", 14).impact(3).shake(3f).snd(d("transform_on"), 1.2f, 0.9f);
        b.ev(52, 1).fx("vanish", 900);
        b.ev(54, 0).fx("aura_burst", 30).size(2.4f);
        b.ev(58, 0).fx("dmz_shockwave", 24).size(3f);
        b.ev(72, BOSS).boss("hurt_down").shake(1f);

        Beat q = p.beat(Kind.PROMPT, 130).caption(cap("vegito")).groups(duo);
        q.shot(0, 0, "boss", 2.4, 1.3, 2.4, "boss", 0, 1.4, 0, 0.85f, 4f)
                .shot(60, 0, "mid", 4.4, 1.2, 0.8, "mid", 0, 1.4, 0, 0.95f, -4f)
                .shot(96, 0, "boss", -1.8, 1.6, 2.0, "boss", 0, 1.5, 0, 0.8f, 5f);
        // a danca: golpes seguidos, cada um num lado
        Cue c = q.cue(24, Mode.EACH, Key.ATTACK, 5).lead(14).dmg(0.03f).hurt(0.03f);
        c.tell(-8, SELF).fx("afterimage", 8).move(MoveKind.CLOSE, 1.3, 0, 0, 1f).snd(ZANZOKEN, 0.9f, 1.1f);
        c.onHit(0, SELF).pose("skp.deadly_dance_vegetto", 40);
        int[] at = {6, 13, 20, 30};
        String[] rx = {"hurt_left", "hurt_right", "hurt_top", "hurt_top2"};
        for (int i = 0; i < at.length; i++)
            c.onHit(at[i], BOSS).fx("impact_star", 8).size(1.2f + i * 0.2f).impact(i == 3 ? 3 : 1).shake(1f + i * 0.6f)
                    .boss(rx[i]).snd(PUNCH[i % PUNCH.length], 1f, 1f);
        c.onHit(31, BOSS).shove(2.2f);
        c.onMiss(0, BOSS).boss("attack:in2");
        c.onMiss(2, SELF).pose("base.flyback", 12).impact(1).move(MoveKind.OFFSET, 0, 0.4, 2, 0.4f);
        // a espada de ki
        Cue k = q.cue(90, Mode.EACH, Key.ATTACK, 5).lead(18).dmg(0.04f).hurt(0.04f);
        k.tell(-16, SELF).fx("charge", 14).size(0.7f).snd(d("ki_charge_loop"), 0.8f, 1.5f);
        k.tell(-6, SELF).fx("afterimage", 6).move(MoveKind.CLOSE, 1.6, 0, 0, 1f).snd(ZANZOKEN, 0.9f, 1.1f);
        k.onHit(0, SELF).pose("skp.beam_sword_slash", 24).snd(d("sword_slash"), 1f, 0.9f);
        k.onHit(6, BOSS).fx("dmz_slash", 14).size(1.6f).impact(2).shake(2f).boss("hurt_left");
        k.onHit(12, BOSS).fx("dmz_slash", 14).size(2f).impact(3).shake(3.5f).boss("knocked_out").shove(3f).snd(d("critic_punch2"), 1.2f, 0.8f);
        k.onMiss(0, BOSS).boss("attack:in2");
        k.onMiss(2, SELF).pose("base.flyback", 14).impact(1).move(MoveKind.OFFSET, 0, 0.4, 2.4, 0.4f);
        q.ev(124, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("dbz_guard", 12);
        q.ev(124, BOSS).boss("reset").move(MoveKind.ABS, 0, p.lift, 0, 0.2f);
    }

    /** Dentro do Boo a fusao se desfaz: o segundo volta antes da absorcao. */
    static void vegitoApart(Phase p) {
        Beat b = p.beat(Kind.CINE, 24).groups(EncScript.DUO);
        b.shot(0, 0, "group", 0, 1.4, 4.4, "group", 0, 1.5, 0, 0.9f, 3f);
        b.ev(0, 1).fx("appear", 1);
        b.ev(1, 1).fx("afterimage", 8).move(MoveKind.LANE, 0, 0, 0, 0.6f).snd(ZANZOKEN, 0.8f, 1.2f);
        b.ev(1, 0).fx("aura_burst", 10).size(1f).impact(1);
    }
}
