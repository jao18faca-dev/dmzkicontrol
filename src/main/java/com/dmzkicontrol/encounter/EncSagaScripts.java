package com.dmzkicontrol.encounter;

import com.dmzkicontrol.encounter.EncScript.Beat;
import com.dmzkicontrol.encounter.EncScript.Cue;
import com.dmzkicontrol.encounter.EncScript.Key;
import com.dmzkicontrol.encounter.EncScript.Kind;
import com.dmzkicontrol.encounter.EncScript.Mode;
import com.dmzkicontrol.encounter.EncScript.MoveKind;
import com.dmzkicontrol.encounter.EncScript.Phase;

import java.util.ArrayList;
import java.util.List;

import static com.dmzkicontrol.encounter.EncScript.ALL;
import static com.dmzkicontrol.encounter.EncScript.BOSS;
import static com.dmzkicontrol.encounter.EncScript.OTHERS;
import static com.dmzkicontrol.encounter.EncScript.SELF;
import static com.dmzkicontrol.encounter.EncScripts.COMBO;
import static com.dmzkicontrol.encounter.EncScripts.HAMMER_CONTACT;
import static com.dmzkicontrol.encounter.EncScripts.HAMMER_REACH;
import static com.dmzkicontrol.encounter.EncScripts.HAMMER_UP;
import static com.dmzkicontrol.encounter.EncScripts.HURTS;
import static com.dmzkicontrol.encounter.EncScripts.PUNCH;
import static com.dmzkicontrol.encounter.EncScripts.ZANZOKEN;
import static com.dmzkicontrol.encounter.EncScripts.closeIn;
import static com.dmzkicontrol.encounter.EncScripts.chainCombo;
import static com.dmzkicontrol.encounter.EncScripts.comboHit;
import static com.dmzkicontrol.encounter.EncScripts.d;
import static com.dmzkicontrol.encounter.EncScripts.dodge;
import static com.dmzkicontrol.encounter.EncScripts.hammerFinish;
import static com.dmzkicontrol.encounter.EncScripts.rushVolley;
import static com.dmzkicontrol.encounter.EncScripts.teamRound;

/**
 * As lutas cinematograficas da Saga Saiyajin ate o Super Hero. Cada chefe tem o momento que marcou a luta no
 * anime (Makankosappo no Raditz, Final Flash no Cell, salto no tempo do Hit, Power Impact do Jiren...), montado
 * sobre um kit de pecas que ja funcionam no Cell: abertura com close no rosto, rajadas para desviar, duelo de
 * velocidade, agarrao com giro, dreno de energia, a furia (soco no estomago, gancho e martelo), combo em equipe e
 * duelo de raios com cabo de guerra.
 */
final class EncSagaScripts {
    private EncSagaScripts() {}

    static List<EncScript> build() {
        List<EncScript> l = new ArrayList<>();
        // Saiyajin
        l.add(raditz());
        l.add(nappa());
        l.add(vegetaSaiyan());
        l.add(ozaruVegeta());
        // Namekusei
        l.add(cui());
        l.add(dodoria());
        l.add(zarbon());
        l.add(zarbonMonster());
        l.add(guldo());
        l.add(recoome());
        l.add(burter());
        l.add(jeice());
        l.add(ginyu());
        l.add(ginyuGoku());
        l.add(friezaFirst());
        l.add(friezaThird());
        // Androides e Cell
        l.add(android19());
        l.add(cellImperfect());
        l.add(cellSemiPerfect());
        // Freeza Mecha e Rei Cold (o Trunks do futuro), os Cell Jr. (o Gohan SSJ2)
        l.add(mechaFrieza());
        l.add(kingCold());
        l.add(cellJr());
        // Boo
        l.add(puiPui());
        l.add(yakon());
        l.add(dabura());
        l.add(fatBuu());
        // Super
        l.add(goldenFrieza());
        l.add(hit());
        l.add(blackRose());
        l.add(zamasuFused());
        l.add(jiren());
        l.add(broly());
        l.add(moro());
        l.add(gas());
        l.add(granolah());
        l.add(gamma2());
        l.add(cellMax());
        return l;
    }

    // ================================================================== momentos do anime que faltavam

    private static final String SWORD = "prop:dragonminez:brave_sword";
    /** Cortes de espada do DMZ, um para cada lado. */
    private static final String[] SLASHES = {"combat.one_handed_slash_horizontal_right_1", "combat.two_handed_slash_vertical_right",
            "combat.one_handed_slash_horizontal_left_1", "combat.two_handed_slash_vertical_left"};

    /**
     * Freeza Mecha: o Trunks (Super Saiyajin) segura a Supernova com uma mao e joga ela para o ceu, saca a espada,
     * corta o Freeza de todos os lados num piscar de olhos e para de costas; o Freeza cai em pedacos e o Burning
     * Attack apaga o que sobrou.
     */
    private static EncScript mechaFrieza() {
        EncScript s = new EncScript("mecha_frieza", d("saga_mecha_frieza"));
        Phase p = s.phase(0.6f, t("mecha_frieza")).distance(8).lift(1.0);
        intro(p, 50, 1.7, null);
        volley(p, 110, cap("dodge"), new int[]{26, 50, 76}, new Key[]{Key.DODGE, Key.UP, Key.DODGE}, "deathbeam", 1f, d("laserbeam"));
        speedDuel(p, 100, new Key[]{Key.ATTACK, Key.RIGHT, Key.ATTACK}, 0.006f, false);

        Phase f = s.phase(0.22f, t("trunks_sword")).distance(8).lift(1.0);
        // o grupo vira Super Saiyajin; ele sobe e cresce a Supernova em cima do dedo
        Beat b = f.beat(Kind.CINE, 96);
        b.shot(0, 0, "group", 0.6, 1.4, 3.4, "group", 0, 1.4, 0, 0.9f, 3f);
        b.ev(0, ALL).pose("base.ki_charge", 24).fx("aura_burst", 22).size(1.4f).impact(2).shake(2f).snd(d("transform_on"), 1f, 1f);
        b.shot(24, 0, "group", 0, 1.0, 5.0, "boss", 0, 5, 0, 1.1f, 3f);
        b.ev(24, BOSS).move(MoveKind.ABS, 0, f.lift + 3.5, -1, 0.15f).boss("charge_on");
        b.ev(28, BOSS).fx("supernova", 66).size(1.4f).snd(d("ki_explosion_charge"), 1.2f, 0.5f);
        b.shot(54, 0, "boss", 0.6, 1.8, 2.0, "boss", 0, 4.6, 0, 0.8f, -5f);
        b.ev(70, ALL).pose("dbz_guard", 24);
        b.ev(90, BOSS).boss("charge_off").shake(2f).snd(d("kiblast_shoot"), 1.2f, 0.5f);
        // ela desce e o grupo segura com uma mao em cima da cabeca
        Beat m = f.beat(Kind.MASH, 150).caption(cap("hold")).tug(0.012f, 0.05f).start(0.45f).surge(50, 84).surge(110, 130);
        m.shot(0, 0, "group", 2.2, -0.2, 3.4, "group", 0, 3.6, 0, 1.05f, 6f)
                .shot(70, 16, "me", 0.9, 0.4, -1.4, "me", 0, 4.0, 0, 0.85f, -4f);
        m.ev(0, BOSS).fx("ball_end", 1);
        m.ev(0, BOSS).fx("supernova_hold", 150).size(1.4f);
        m.ev(0, ALL).pose("ki.large_ball_cast", 150).snd(d("block3"), 1f, 0.6f);
        m.ev(4, ALL).impact(2).shake(3f).fx("shockwave", 14).size(1.6f);
        Beat lose = m.onLose(50, 0.12f);
        lose.ev(0, BOSS).fx("ball_end", 1);
        lose.ev(0, ALL).pose("base.flyback", 26).fx("burst", 22).size(2.6f).impact(3).shake(4.5f).move(MoveKind.OFFSET, 0, 0.6, 4, 0.35f).snd(d("ki_explosion_impact"));
        lose.ev(36, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        Beat win = m.onWin(54, 0.02f);
        win.shot(0, 0, "group", 0, 0.6, 5.0, "group", 0, 8, 0, 1.15f, 3f);
        win.ev(0, BOSS).fx("ball_end", 1);
        win.ev(0, BOSS).fx("supernova_throw", 50).size(1.4f);
        win.ev(0, ALL).pose("ki.large_ball_fire", 20).snd(d("kiblast_shoot"), 1.2f, 0.6f);
        win.ev(36, ALL).shake(3f).snd(d("ki_explosion_impact"), 1.6f, 0.5f);
        // ele vem com raiva; a espada sai da bainha
        Beat dr = f.beat(Kind.CINE, 36);
        dr.shot(0, 0, "me", 0.8, 1.6, -1.4, "boss", 0, 1.5, 0, 0.8f, 4f);
        dr.ev(0, BOSS).move(MoveKind.ABS, 0, f.lift, 0, 0.35f).boss("attack:dmz").fx("speedlines", 14);
        dr.ev(6, ALL).fx(SWORD, 900).pose("combat.pose_two_handed_sword", 30).snd(d("sword_out"), 1f, 1f);
        // os cortes: some e aparece de cada lado, um corte por tecla; o ultimo, o X, todos juntos
        Beat q = f.beat(Kind.PROMPT, 120).caption(cap("combo"));
        q.shot(0, 0, "mid", 6.0, 1.6, 0.8, "mid", 0, 1.6, 0, 1.0f, 4f)
                .shot(66, 0, "boss", 1.4, 1.4, 1.6, "boss", 0, 1.4, 0, 0.75f, -6f);
        double[][] side = {{1.5, 0.3, 0.4}, {-1.5, 0.9, -0.3}, {0.4, 0.4, -1.5}, {-0.4, 1.6, 1.2}};
        for (int i = 0; i < side.length; i++) {
            Cue c = q.cue(20 + i * 13, Mode.TURN, Key.ATTACK, 4).lead(11).dmg(0.01f).hurt(0.03f);
            c.onHit(0, SELF).fx("afterimage", 6).snd(ZANZOKEN, 0.8f, 1.3f).move(MoveKind.ABS, side[i][0], f.lift + side[i][1], side[i][2], 1f)
                    .pose(SLASHES[i], 12);
            c.onHit(4, BOSS).fx("cut", 10).size(1.5f).impact(1).shake(1.5f).boss(HURTS[i % HURTS.length]).snd(d("sword_slash"), 1f, 1.1f + i * 0.05f);
            c.onHit(4, BOSS).fx("dmz_slash", 10).size(1.2f);
            c.onMiss(0, BOSS).boss("attack:in2");
            c.onMiss(2, SELF).pose("hit_recoil", 10).fx("impact_star", 6).impact(1);
        }
        Cue x = together(q, 84, Key.ATTACK, 0.02f);
        x.onHit(0, SELF).fx("afterimage", 8).snd(ZANZOKEN, 1f, 1.1f).move(MoveKind.ABS, 0, f.lift + 0.4, 1.4, 1f).pose("combat.dual_handed_slash_cross", 16);
        x.onSync(5, BOSS).fx("cut", 16).size(2.4f).impact(3).shake(4f).snd(d("sword_slash"), 1.3f, 0.8f);
        x.onSync(7, BOSS).fx("cut", 14).size(2.0f).boss("hurt_top");
        x.onSync(5, BOSS).fx("dmz_slash", 14).size(2f);
        x.onPartial(5, BOSS).fx("cut", 10).size(1.4f).impact(2).boss("hurt_top");
        x.onMiss(0, SELF).pose("hit_recoil", 10);
        // de costas, a espada volta para a bainha; ele desmonta em cortes e o Burning Attack apaga o resto
        // o Ataque da Espada Brilhante (tecnica do DMZ): sobe, corta de cima a baixo e para de costas
        Beat e = f.beat(Kind.CINE, 150).killAtEnd();
        e.shot(0, 0, "mid", 5.0, 1.6, 0.6, "mid", 0, 1.8, 0, 1.0f, 4f);
        e.ev(0, ALL).move(MoveKind.CLOSE, 1.8, 0.6, 0, 0.9f).pose("skp.shining_sword_attack", 66).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.9f);
        for (int i = 0; i < 6; i++) {
            e.ev(10 + i * 7, BOSS).fx("dmz_slash", 10).size(1.4f + 0.1f * i).snd(d("sword_slash"), 0.9f, 1.1f + i * 0.07f).shake(1.2f);
            e.ev(10 + i * 7, BOSS).boss(HURTS[i % HURTS.length]);
        }
        e.shot(30, 0, "boss", 2.0, 2.4, 1.6, "boss", 0, 1.6, 0, 0.8f, -6f);
        e.ev(52, BOSS).fx("cut", 16).size(2.4f).impact(3).shake(4f).snd(d("critic_punch2"), 1.2f, 1.2f);
        e.ev(66, ALL).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 1f).move(MoveKind.ABS, 0, f.lift, -2.6, 1f).pose("combat.pose_two_handed_sword", 30);
        e.shot(66, 0, "boss", 2.4, 1.0, 2.4, "boss", 0, 1.3, 0, 0.9f, -4f);
        e.ev(68, BOSS).boss("attack:rx_stagger");
        for (int i = 0; i < 7; i++) e.ev(80 + i, BOSS).fx("cut", 12).size(1.2f + 0.15f * i).snd(d("sword_slash"), 0.7f, 1.5f + i * 0.06f);
        e.ev(84, BOSS).fx("dmz_slash", 16).size(2.2f);
        e.ev(88, BOSS).boss("knocked_out").impact(3).shake(3.5f).snd(d("critic_punch2"), 1f, 0.6f);
        e.ev(96, ALL).fx("prop_end", 1).snd(d("sword_in"), 1f, 1f).pose("dbz_guard", 10);
        e.shot(104, 0, "group", 1.0, 1.4, 3.0, "boss", 0, 0.8, 0, 0.85f, 4f);
        e.ev(104, ALL).move(MoveKind.ABS, 0, f.lift + 0.5, 4.5, 0.6f).pose("ki.burning_attack_cast", 26).fx("charge", 22).snd(d("ki_charge_loop"), 0.8f, 1.4f);
        e.ev(126, ALL).fx("dmz_beam", 18, BOSS).size(1.4f).impact(3).shake(4.5f).snd(d("ki_kame_fire"), 1.2f, 1.2f);
        e.ev(130, BOSS).fx("disintegrate", 18).size(1.4f).snd(d("ki_explosion_impact"), 1.4f, 0.7f);
        e.ev(131, BOSS).fx("dmz_impact", 16).size(2.4f);
        e.ev(134, BOSS).fx("sky_explosion", 14).size(1.2f);
        e.ev(144, ALL).pose("dbz_guard", 6);
        return s;
    }

    /**
     * Rei Cold: o grupo joga a espada para ele ver; ele tenta o golpe, a lamina para na mao levantada, a rajada
     * atravessa o peito dele e o joga longe; caido, a espada volta e a ultima rajada acaba com ele.
     */
    private static EncScript kingCold() {
        EncScript s = new EncScript("king_cold", d("saga_king_cold"));
        Phase p = s.phase(0.5f, t("king_cold")).distance(7).lift(0.0);
        intro(p, 46, 2.0, null);
        // a espada passa para a mao dele
        Beat b = p.beat(Kind.CINE, 50);
        b.shot(0, 0, "mid", 4.4, 1.2, 0.8, "mid", 0, 1.6, 0, 0.95f, 4f);
        b.ev(0, ALL).fx(SWORD, 30).pose("combat.pose_two_handed_sword", 18).snd(d("sword_out"), 1f, 1f);
        b.ev(20, ALL).pose("ki.large_ball_fire", 14).snd(d("tp_short"), 0.6f, 1.4f);
        b.ev(24, ALL).fx("prop_end", 1);
        b.ev(30, BOSS).fx(SWORD, 140).snd(d("sword_in"), 1f, 0.8f);
        b.shot(30, 0, "boss", 0.8, 1.8, 2.2, "boss", 0, 1.8, 0, 0.7f, -4f);
        // o golpe de cima: a lamina para na mao
        Beat q = p.beat(Kind.PROMPT, 70).caption(cap("counter"));
        q.shot(0, 0, "mid", 4.6, 1.2, 0.8, "mid", 0, 1.6, 0, 0.95f, 4f)
                .shot(28, 0, "me", 0.7, 1.7, -1.2, "boss", 0, 2.0, 0, 0.7f, -4f);
        Cue c = q.cue(30, Mode.TURN, Key.ATTACK, 5).lead(18).hurt(0.06f);
        c.tell(-14, BOSS).moveTo(SELF, 0, 0, -1.6, 0.7f).snd(d("tp_short"), 0.8f, 0.7f);
        c.tell(-8, BOSS).boss("attack:combat.two_handed_slash_vertical_right").snd(d("sword_slash"), 1f, 0.7f);
        c.onHit(0, SELF).pose("ki.large_ball_cast", 30).fx("deflect_spark", 10).impact(2).shake(2f).snd(d("parry"));
        c.onHit(0, SELF).fx("dmz_impact", 10).size(0.8f);
        c.onMiss(0, SELF).pose("base.flyback", 16).fx("cut", 10).impact(2).shake(2.5f).move(MoveKind.OFFSET, 0, 0.5, 2.8, 0.4f);
        c.onMiss(20, SELF).move(MoveKind.CLOSE, 1.6, 0, 0, 0.5f).pose("ki.large_ball_cast", 30);
        // a rajada a queima-roupa atravessa o peito e joga ele contra o morro
        Beat t = p.beat(Kind.CINE, 50);
        t.shot(0, 0, "boss", -1.6, 1.4, 1.8, "boss", 0, 1.6, 0, 0.75f, 5f);
        t.ev(0, ALL).pose("dbz_kame_onehand_loop", 20).fx("charge", 8).snd(d("ki_kame_charge"), 0.7f, 1.5f);
        t.ev(8, ALL).fx("dmz_beam", 10, BOSS).size(0.6f).impact(3).shake(4f).snd(d("ki_kame_fire"), 1f, 1.3f);
        t.ev(9, BOSS).fx("burst", 14).size(1.2f).boss("knocked_out").move(MoveKind.ABS, 0, 0, -6, 0.5f).snd(d("ki_explosion_impact"), 1.2f, 0.8f);
        t.ev(9, BOSS).fx("dmz_impact", 14).size(1.6f);
        t.ev(14, BOSS).fx("prop_end", 1).fx("crater", 30).size(1.4f).shake(2.5f);
        t.shot(18, 6, "group", 0.4, 1.4, 3.2, "boss", 0, 0.6, 0, 0.9f, 3f);
        t.ev(30, ALL).fx(SWORD, 200).snd(d("sword_in"), 1f, 1f).pose("combat.pose_two_handed_sword", 20);
        // caido, ele ergue a mao; a ultima rajada
        Beat f = p.beat(Kind.CINE, 50).killAtEnd();
        f.shot(0, 0, "me", 1.0, 1.5, -1.6, "boss", 0, 0.6, 0, 0.8f, 4f);
        f.ev(0, BOSS).boss("hurt_down");
        f.ev(6, ALL).pose("dbz_kame_onehand_loop", 24).fx("charge", 12).snd(d("ki_kame_charge"), 0.8f, 1.2f);
        f.ev(18, ALL).fx("kiblast", 10, BOSS).size(2.4f).snd(d("kiblast_shoot"), 1.2f, 0.7f);
        f.ev(28, BOSS).fx("disintegrate", 20).size(1.6f).impact(3).shake(4.5f).snd(d("ki_explosion_impact"), 1.4f, 0.6f);
        f.ev(29, BOSS).fx("sky_explosion", 20).size(1.4f);
        f.ev(29, BOSS).fx("dmz_shockwave", 20).size(3f);
        f.ev(44, ALL).fx("prop_end", 1);
        return s;
    }

    /**
     * Cell Jr.: o Gohan chega ao limite e explode em Super Saiyajin 2 (raios, grito, chao rachando, pedras
     * subindo); o Cell Jr. salta nele e um golpe so atravessa.
     */
    private static EncScript cellJr() {
        EncScript s = new EncScript("cell_jr", d("saga_cell_jr"));
        Phase p = s.phase(0.7f, t("cell_jr")).distance(7).lift(0.0).story();
        Beat b = p.beat(Kind.CINE, 110);
        b.shot(0, 0, "group", 0, 2.4, 6.0, "group", 0, 1.2, 0, 1.0f);
        b.ev(0, ALL).pose("tremble", 44).fx("charge", 44).snd(d("ki_charge_loop"), 0.7f, 0.6f);
        b.ev(10, ALL).fx("gravity", 30).shake(1f);
        eyes(b, 20, -4f);
        b.ev(28, ALL).fx("rage", 70).shake(1.5f);
        b.shot(44, 0, "group", 3.0, 0.4, 3.4, "group", 0, 2.4, 0, 1.15f, 8f);
        b.ev(46, ALL).pose("evs.rage_scream", 44).fx("aura_burst", 26).size(2f).impact(3).shake(4.5f).snd(d("transform_on"), 1.3f, 0.8f);
        b.ev(46, ALL).fx("dmz_rage", 44);
        b.ev(50, ALL).fx("dmz_shockwave", 24).size(4f);
        b.ev(48, ALL).fx("shockwave", 20).size(2.6f);
        b.ev(50, ALL).fx("crater", 50).size(2.2f).shake(3f).snd(d("ki_explosion_impact"), 1.2f, 0.5f);
        b.ev(56, ALL).fx("shockwave", 22).size(3.4f);
        b.ev(60, BOSS).boss("hurt_left").move(MoveKind.OFFSET, 0, 0, -2, 0.3f);
        b.shot(76, 8, "group", 0.6, 1.5, 2.6, "group", 0, 1.6, 0, 0.8f, 3f);
        b.ev(92, ALL).pose("dbz_guard", 18);
        transformWindow(p, 120);

        Phase f = s.phase(0.3f, t("cell_jr_end")).distance(7).lift(0.0);
        // ele salta com tudo; o golpe sai antes, sem a guarda se mexer
        Beat q = f.beat(Kind.PROMPT, 70).caption(cap("counter"));
        q.shot(0, 0, "mid", 4.6, 1.0, 0.6, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(26, 0, "boss", 1.6, 0.6, 1.4, "boss", 0, 1.1, 0, 0.75f, 6f);
        Cue g = q.cue(28, Mode.TURN, Key.ATTACK, 5).lead(16).dmg(0.05f).hurt(0.05f);
        g.tell(-12, BOSS).moveTo(SELF, 0, 0.3, -1.4, 0.8f).fx("speedlines", 12).boss("attack:in3").snd(d("tp_short"), 0.8f, 0.8f);
        g.onHit(0, SELF).pose("dbz_gut_punch", 20).snd(d("punch3"), 1f, 0.7f);
        g.onHit(6, BOSS).fx("impact_star", 16).size(2.4f).impact(3).shake(4.5f).boss("hurt_down").snd(d("critic_punch2"), 1.3f, 0.6f);
        g.onHit(8, BOSS).fx("shockwave", 14).size(1.4f);
        g.onHit(6, BOSS).fx("dmz_impact", 14).size(2f);
        g.onMiss(0, SELF).pose("hit_recoil", 10).fx("impact_star", 7).impact(1);
        g.onMiss(14, SELF).move(MoveKind.CLOSE, 1.74, 0, 0, 0.8f).pose("dbz_gut_punch", 20);
        g.onMiss(20, BOSS).fx("impact_star", 14).size(2f).impact(3).shake(4f).boss("hurt_down");
        Beat e = f.beat(Kind.CINE, 34).killAtEnd();
        e.shot(0, 0, "group", 0, 1.4, 4.0, "boss", 0, 1.0, 0, 0.9f);
        e.ev(0, BOSS).boss("knocked_out").fx("disintegrate", 28).size(0.9f).snd(d("ki_explosion_impact"), 1f, 0.9f);
        e.ev(18, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 12);
        return s;
    }

    /**
     * Pui Pui: o Babidi muda o lugar para a gravidade do planeta Zoon, e nao faz diferenca. O grupo desvia dele, tira
     * a rajada com as costas da mao, crava a cotovelada no estomago, joga ele para o alto e a rajada estoura no ceu.
     */
    private static EncScript puiPui() {
        EncScript s = new EncScript("puipui", d("saga_puipui"));
        Phase p = s.phase(0.5f, t("puipui")).distance(8).lift(0.0);
        intro(p, 40, 1.6, null);
        // a gravidade de Zoon: tudo pesa, o grupo nem se abala
        Beat z = p.beat(Kind.CINE, 50);
        z.shot(0, 0, "group", 0.8, 3.0, 4.0, "group", 0, 1.0, 0, 1.0f, 3f);
        z.ev(0, ALL).fx("gravity", 80).shake(2f).snd(d("ki_explosion_charge"), 0.8f, 0.4f);
        z.ev(2, ALL).pose("tremble", 10);
        z.ev(16, ALL).pose("dbz_guard", 30);
        z.ev(20, BOSS).boss("attack:dmz");
        speedDuel(p, 100, new Key[]{Key.ATTACK, Key.LEFT, Key.ATTACK}, 0.006f, false);
        // a rajada dele: tapa e ela vai embora
        Beat q = p.beat(Kind.PROMPT, 56).caption(cap("deflect"));
        q.shot(0, 0, "me", 0.9, 1.6, -1.6, "boss", 0, 1.4, 0, 0.85f, 4f);
        Cue c = q.cue(26, Mode.TURN, Key.ATTACK, 5).lead(16).hurt(0.05f);
        c.tell(-14, BOSS).fx("kiblast", 14, SELF).size(1.2f).boss("attack").snd(d("kiblast_shoot"), 1f, 0.9f);
        c.onHit(-5, SELF).pose("combat.one_handed_uppercut_right", 10);
        c.onHit(0, SELF).fx("deflect_spark", 8).snd(d("parry"));
        c.onMiss(0, SELF).fx("burst", 10).pose("hit_recoil", 12).impact(2).shake(2f);
        // cotovelada, ele sobe, rajada no ceu
        Beat f = p.beat(Kind.CINE, 70).killAtEnd();
        f.shot(0, 0, "boss", 1.6, 0.8, 1.4, "boss", 0, 1.2, 0, 0.75f, 6f);
        f.ev(0, ALL).fx("afterimage", 8).snd(ZANZOKEN, 0.9f, 1f).move(MoveKind.CLOSE, 1.6, 0, 0, 1f).pose("dbz_gut_punch", 18);
        f.ev(6, BOSS).fx("impact_star", 14).size(2f).impact(3).shake(4f).boss("hurt_down").snd(d("critic_punch2"), 1.2f, 0.7f);
        f.ev(6, BOSS).fx("dmz_impact", 12).size(1.6f);
        f.ev(14, BOSS).move(MoveKind.ABS, 0, 9, -2, 0.5f).boss("knocked_out").snd(d("knockback_character"), 1f, 0.8f);
        f.shot(16, 0, "group", 0.6, 0.4, 3.0, "boss", 0, 0, 0, 1.1f, 4f);
        f.ev(18, ALL).move(MoveKind.LANE, 0, 0, 0, 0.4f).pose("dbz_kame_onehand_loop", 30).fx("charge", 12).snd(d("ki_kame_charge"), 0.8f, 1.3f);
        f.ev(32, ALL).fx("kiblast", 12, BOSS).size(1.6f).snd(d("kiblast_shoot"), 1.2f, 0.8f);
        f.ev(44, BOSS).fx("burst", 22).size(3.4f).impact(3).shake(4f).snd(d("ki_explosion_impact"), 1.5f, 0.6f);
        f.ev(45, BOSS).fx("disintegrate", 20).size(1.4f);
        f.ev(46, BOSS).fx("shockwave", 20).size(2.6f);
        f.ev(44, BOSS).fx("dmz_impact", 20).size(3f);
        f.ev(62, ALL).pose("dbz_guard", 8);
        return s;
    }

    /**
     * Yakon: o Babidi apaga a luz do lugar (so quem brilha aparece) e o Yakon come a luz. O grupo vira Super
     * Saiyajin e da luz demais: ele incha, brilha por dentro e estoura; a luz volta.
     */
    private static EncScript yakon() {
        EncScript s = new EncScript("yakon", d("saga_yakon"));
        Phase p = s.phase(0.5f, t("yakon")).distance(8).lift(0.0);
        intro(p, 46, 1.9, null);
        Beat b = p.beat(Kind.CINE, 76);
        b.shot(0, 0, "group", 0.8, 1.2, 3.6, "boss", 0, 1.8, 0, 0.9f, 3f);
        b.ev(0, ALL).fx("darkness", 600).snd(d("ki_explosion_charge"), 0.6f, 0.4f);
        b.ev(10, BOSS).boss("attack:bx_roar").fx("light_feed", 20).size(0.7f).snd(d("ki_charge_loop"), 0.6f, 0.6f);
        b.ev(36, ALL).pose("base.ki_charge", 40).fx("aura_burst", 22).size(1.6f).impact(2).shake(2.5f).snd(d("transform_on"), 1.1f, 1f);
        b.shot(36, 0, "group", 1.6, 0.8, 2.6, "group", 0, 1.4, 0, 0.8f, 5f);
        b.ev(56, BOSS).boss("attack:bx_roar").shake(1.5f);
        Beat m = p.beat(Kind.MASH, 160).caption(cap("mash")).tug(0.010f, 0.05f).start(0.45f).surge(60, 90).surge(120, 140);
        m.finisher();
        m.shot(0, 0, "mid", 6.0, 1.4, 0.6, "mid", 0, 1.6, 0, 1.0f, 4f)
                .shot(80, 20, "boss", 1.2, 1.4, 2.4, "boss", 0, 1.8, 0, 0.85f, -5f);
        m.ev(0, ALL).pose("base.ki_charge", 160).fx("charge", 160).snd(d("ki_charge_loop"), 0.9f, 1.2f);
        m.ev(0, BOSS).fx("light_feed", 160).size(1f).boss("attack:bx_roar");
        m.ev(0, BOSS).fx("swell", 160).size(1.45f);
        m.ev(60, BOSS).boss("attack:bx_roar").shake(1.5f);
        m.ev(120, BOSS).boss("attack:bx_roar").shake(2f);
        Beat win = m.onWin(70, 0f);
        win.shot(0, 0, "group", 0, 2.0, 6.0, "boss", 0, 1.6, 0, 1.05f);
        win.ev(0, BOSS).fx("swell", 26).size(1.95f).snd(d("ki_explosion_charge"), 1.2f, 1.6f);
        win.ev(0, BOSS).fx("boss_charge", 26).size(1.6f);
        win.ev(12, BOSS).boss("attack:rx_stagger").shake(2f);
        win.ev(26, BOSS).fx("burst", 24).size(3.6f).impact(3).shake(5f).snd(d("ki_explosion_impact"), 1.6f, 0.8f);
        win.ev(26, BOSS).fx("disintegrate", 30).size(2f);
        win.ev(27, BOSS).fx("shockwave", 22).size(3f);
        win.ev(26, BOSS).fx("dmz_shockwave", 26).size(5f);
        win.ev(26, BOSS).fx("dmz_impact", 20).size(3.4f);
        win.ev(40, ALL).fx("darkness", 1);
        win.ev(56, ALL).pose("dbz_guard", 12);
        Beat lose = m.onLose(44, 0.1f);
        lose.ev(0, BOSS).boss("attack:bx_roar").shake(2f).fx("swell", 30).size(1f);
        lose.ev(4, ALL).pose("base.flyback", 20).fx("burst", 14).size(1.4f).impact(2).move(MoveKind.OFFSET, 0, 0.4, 3, 0.35f);
        lose.ev(30, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).fx("darkness", 1);
        return s;
    }

    private static String spk(String s) {
        return "dmzsparking:" + s;
    }

    private static String ours(String s) {
        return "dmzkicontrol:" + s;
    }

    private static String t(String id) {
        return "enc.dmzkicontrol.title." + id;
    }

    private static String cap(String id) {
        return "enc.dmzkicontrol.cap." + id;
    }

    // ================================================================== kit

    /** Close no rosto do chefe (altura dos olhos h). */
    static void face(Beat b, int t, int blend, double h, float roll) {
        b.shot(t, blend, "boss", 0.38, h, 1.15, "boss", 0, h, 0, 0.5f, roll);
    }

    /** Close nos olhos de quem esta jogando. */
    static void eyes(Beat b, int t, float roll) {
        b.shot(t, 0, "me", 0.22, 1.66, -0.8, "me", 0, 1.62, 0, 0.5f, roll);
    }

    /** Abertura: o chefe de corpo inteiro, o rosto dele bem de perto, e o grupo acendendo a aura. */
    static Beat intro(Phase p, int len, double faceH, String bossSnd) {
        Beat b = p.beat(Kind.CINE, len);
        int a = len * 3 / 10, c = len * 6 / 10;
        b.shot(0, 0, "boss", 0.9, 1.6, 2.8, "boss", 0, 1.4, 0, 0.8f, 3f);
        face(b, a, 6, faceH, -4f);
        b.shot(c, 8, "group", -2.2, 1.1, 3.6, "boss", 0, 1.6, 0, 0.9f, 3f);
        b.ev(2, BOSS).boss("charge_on").fx("boss_charge", a + 6).snd(d("aura_start"), 0.9f, 0.7f);
        if (bossSnd != null) b.ev(a + 2, BOSS).snd(bossSnd);
        b.ev(a, BOSS).shake(1f);
        b.ev(c, ALL).pose("evs.rage_scream", 18).fx("aura_burst", 20).shake(1.5f).snd(d("aura_start"), 1f, 1f);
        b.ev(len - 6, BOSS).boss("charge_off");
        b.ev(len - 6, ALL).pose("dbz_guard", 12);
        return b;
    }

    /** Janela de transformacao (quem segura a carga se transforma, com a cena de transformacao). */
    static void transformWindow(Phase p, int len) {
        Beat w = p.beat(Kind.CHARGE, len).caption(cap("transform"));
        w.shot(0, 0, "group", 3.4, 1.0, 3.4, "group", 0, 1.3, 0, 0.85f)
                .shot(len / 2, len / 2, "group", -3.4, 1.8, 3.2, "group", 0, 1.3, 0, 0.8f);
        w.ev(0, ALL).pose("base.ki_charge", len).fx("charge", len).snd(d("ki_charge_loop"), 0.8f, 0.9f);
    }

    private static boolean laser(String fx) {
        return fx.equals("deathbeam") || fx.equals("boss_laser") || fx.equals("makanko");
    }

    /**
     * Rajadas do chefe, uma deixa por jogador: desvia para o lado (DODGE), sobe (UP) ou rebate (ATTACK). As
     * rajadas que voam (kiblast, ki_rain, kienzan) passam por quem desviou e explodem longe; os raios (deathbeam,
     * boss_laser) sao instantaneos e so dao para rebater ou sair do caminho.
     */
    static Beat volley(Phase p, int len, String caption, int[] ts, Key[] ks, String fx, float size, String snd) {
        Beat q = p.beat(Kind.PROMPT, len).caption(caption);
        q.shot(0, 0, "boss", 0.75, 2.2, -1.5, "group", 0, 1.0, 0, 0.85f, 3f)
                .shot(len * 2 / 5, 10, "mid", 7.5, 1.4, 0.8, "mid", 0, 1.4, 0, 1.0f, 5f)
                .shot(len * 3 / 4, 10, "group", -2.4, 0.8, 3.4, "boss", 0, 1.6, 0, 0.95f, -4f);
        boolean instant = laser(fx);
        int travel = instant ? 5 : fx.startsWith("kienzan") ? 20 : 14;
        for (int i = 0; i < ts.length; i++) {
            Cue c = q.cue(ts[i], Mode.EACH, ks[i], i < 3 ? 5 : 4).lead(Math.max(12, travel + 6)).hurt(0.04f);
            c.tell(-travel, BOSS).fx(fx, travel, SELF).size(size).snd(snd, 0.9f, 0.9f + i * 0.04f).boss("attack");
            if (ks[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.7f).fx("afterimage", 10).snd(ZANZOKEN);
                c.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            } else if (ks[i] == Key.ATTACK) {
                c.onHit(0, SELF).pose("combat.one_handed_uppercut_right", 9).fx("deflect_spark", 8).snd(d("parry"), 1f, 1f + i * 0.05f);
            } else {
                dodge(c, MoveKind.MIRROR);
            }
            if (!instant && ks[i] != Key.ATTACK) c.onHit(3, SELF).fx("blast_behind", 12).snd(d("ki_explosion_impact"), 0.5f, 1.3f);
            c.onMiss(0, SELF).fx("burst", 10).size(0.7f).pose("hit_recoil", 10).impact(1).shake(2f).snd(d("ki_explosion_impact"), 0.8f, 1.1f);
        }
        return q;
    }

    /**
     * Duelo de velocidade: o chefe some e aparece colado em cada um; defende ou devolve na hora. Com
     * {@code wave}, cada choque solta uma onda de choque (os golpes que tremem o ceu).
     */
    /** Defesas do duelo de velocidade: {pose, tick do choque, som}. */
    private static final String[][] GUARDS = {{"base.block", "3", "block1"}, {"dbz_cross_block", "3", "block2"}, {"deflect", "2", "block1"}};
    /** Contra-ataques: {pose, tick do contato (o do golpe no jogador), som}. */
    private static final String[][] COUNTERS = {{"mc_cross", "5", "punch3"}, {"mc_hook", "4", "punch3"}, {"mc_roundhouse", "7", "punch3"},
            {"mc_uppercut2", "6", "punch3"}, {"sx_spin_backfist", "7", "punch3"}};

    static Beat speedDuel(Phase p, int len, Key[] keys, float dmg, boolean wave) {
        // Sentir o ki: o chefe some num zanzoken e reaparece colado de um lado sorteado (esquerda, direita ou em
        // cima). Nenhuma tecla na tela: um estalo na borda e o som entregam o lado, e e para la que se aperta.
        Beat q = p.beat(Kind.PROMPT, len).caption(cap("sense"));
        // por tras do ombro: esquerda/direita da tela batem com esquerda/direita da arena
        q.shot(0, 0, "me", 0.9, 1.7, 3.6, "me", 0, 1.3, -4.0, 1.08f);
        // cada aparicao precisa de ~34 ticks (some, estalo, aparece, reacao) e o fim volta o chefe ao lugar
        int n = Math.max(2, Math.min(1 + (len - 50) / 34, Math.min(5, Math.max(2, keys.length))));
        int step = Math.max(34, (len - 50) / Math.max(1, n - 1));
        for (int i = 0; i < n; i++) {
            Cue c = q.cue(28 + step * i, Mode.TURN, Key.ATTACK, 6).lead(12).dmg(dmg).hurt(0.04f).sense();
            c.tell(-22, BOSS).fx("afterimage", 10).snd(ZANZOKEN, 0.9f, 1.0f);
            c.tell(-21, BOSS).move(MoveKind.ABS, 0, p.lift + 30, -30, 1f);
            c.tell(-5, BOSS).senseMove(c.index);
            c.tell(-1, BOSS).boss("attack:in1");
            // a troca varia como no anime: defesas diferentes e o contra-ataque com soco, gancho ou chute
            // (cada duelo comeca num ponto diferente da lista, pelo tamanho dele)
            boolean block = i % 2 == 0;
            String[] mv = block ? GUARDS[(i / 2 + len) % GUARDS.length] : COUNTERS[(i / 2 + len) % COUNTERS.length];
            EncScript.Ev ans = c.onHit(0, SELF).pose(mv[0], 10).snd(d(mv[2]));
            if (!block) ans.move(MoveKind.CLOSE, 1.34, 0, 0, 0.9f);
            c.onHit(Integer.parseInt(mv[1]), BOSS).fx(block ? "deflect_spark" : "impact_star", 7).size(wave ? 1.2f : 1f).impact(wave ? 2 : 1)
                    .shake(wave ? 1.6f : 1f).boss(HURTS[i % HURTS.length]).shove(0.7f);
            if (wave) c.onHit(4, SELF).fx("shockwave", 10).size(0.7f);
            c.onMiss(0, SELF).pose("hit_recoil", 12).fx("impact_star", 7).impact(1).shake(1.6f).snd(d("critic_punch1"));
        }
        q.ev(len - 8, BOSS).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 1.2f).move(MoveKind.ABS, 0, p.lift, 0, 1f);
        q.ev(len - 8, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        return q;
    }

    /**
     * Golpes que chegam sem aviso (o salto no tempo do Hit, a velocidade do Gas): o chefe nao some nem brilha
     * antes, so a tecla aparece em cima da hora.
     */
    static Beat blindHits(Phase p, int len, Key[] keys, int lead, float hurt) {
        Beat q = p.beat(Kind.PROMPT, len).caption(cap("instinct"));
        q.shot(0, 0, "group", 0.4, 1.6, 3.6, "group", 0, 1.4, 0, 0.9f, 3f)
                .shot(len / 2, 14, "boss", 1.0, 1.7, 2.6, "group", 0, 1.4, 0, 0.95f, -4f);
        int step = Math.max(12, (len - 20) / Math.max(1, keys.length));
        for (int i = 0; i < keys.length; i++) {
            Cue c = q.cue(14 + step * i, Mode.TURN, keys[i], 3).lead(lead).hurt(hurt);
            c.tell(-1, BOSS).moveTo(SELF, 0, 0, -1.1, 1f);
            if (keys[i] == Key.ATTACK) {
                c.onHit(0, SELF).pose("base.block", 9).fx("deflect_spark", 7).snd(d("block2"), 1f, 1.2f).impact(1);
            } else {
                dodge(c, MoveKind.HOP);
                c.onHit(10, SELF).move(MoveKind.LANE, 0, 0, 0, 0.4f);
            }
            c.onMiss(0, SELF).pose("hit_recoil", 12).fx("impact_star", 8).impact(2).shake(2.2f).snd(d("critic_punch2"));
        }
        q.ev(len - 6, BOSS).move(MoveKind.ABS, 0, p.lift, 0, 0.3f);
        return q;
    }

    /**
     * O chefe agarra pela perna, gira e arremessa (o Cell no Gohan, o Broly no Goku). Com 2 ou mais, arremessa um
     * no outro; sozinho, crava no chao.
     */
    static Beat grabThrow(Phase p, double radius, double turns) {
        Beat b = p.beat(Kind.CINE, 96);
        b.shot(0, 0, "group", 0, 2.0, 5, "group", 0, 1.3, 0, 1.0f)
                .shot(8, 0, "p0", 2.6, 1.6, 3.0, "p0", 0, 1.3, 0, 0.8f, -5f)
                .shot(18, 6, "boss", 0, 4.2, 7.5, "boss", 0, 1.4, 0, 1.1f)
                .shot(38, 10, "boss", 5.5, 1.2, 4.0, "boss", 0, 1.8, 0, 1.0f, 6f)
                .shot(54, 0, "mid", 9, 3, 2, "group", 0, 2, 1, 1.05f);
        b.ev(4, BOSS).fx("afterimage", 12).snd(ZANZOKEN).moveTo(0, 0, 0, 1.6, 1f);
        b.ev(12, BOSS).boss("attack:dmz");
        b.ev(13, BOSS).fx("grab", 34, 0);
        b.ev(14, 0).pose("dbz_swung_loop", 40).impact(1).shake(1.5f).snd(d("block3"));
        b.ev(16, 0).swing(radius, turns, 30).fx("speedlines", 30);
        b.ev(30, 0).snd(d("tp_short"), 0.8f, 0.7f);
        b.ev(44, BOSS).boss("attack:dmz").shake(2f);
        // grupo: igual ao do Cell (um jogado no outro)
        b.ev(46, 0).pose("base.flyback", 30).moveTo(1, 0, 0, 0, 0.5f).snd(d("knockback_character")).n(2, 4);
        b.ev(52, 1).impact(3).shake(3.5f).fx("impact_star", 10).size(1.4f).snd(d("critic_punch1")).n(2, 4);
        b.ev(53, 0).move(MoveKind.OFFSET, 0.8, 0.6, 7, 0.32f).hurt(0.06f).n(2, 4);
        b.ev(53, 1).move(MoveKind.OFFSET, -0.8, 0.6, 7, 0.32f).pose("base.flyback", 26).hurt(0.06f).n(2, 4);
        b.ev(53, OTHERS).fx("shockwave", 16).move(MoveKind.OFFSET, 0, 0.5, 6, 0.3f).pose("base.flyback", 22).hurt(0.04f).n(3, 4);
        // sozinho: voa longe, atravessa o que tiver no caminho, chega com pancada
        b.ev(46, 0).pose("dbz_thrown_loop", 30).fling(16, -6, 12).snd(d("knockback_character")).n(1, 1);
        b.ev(58, 0).impact(3).shake(4f).fx("crater", 30).hurt(0.07f).snd(d("ki_explosion_impact")).n(1, 1);
        b.ev(66, BOSS).move(MoveKind.ABS, 0, p.lift, 0, 0.3f);
        b.ev(80, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 16);
        return b;
    }

    /**
     * O chefe agarra e suga a energia (Androide 19, Cell, Moro): quem foi pego aperta para se soltar; os outros
     * ficam batendo para ajudar. Vencer: um chute solta e joga o chefe longe. Perder: toma o dano e e jogado.
     */
    static void drain(Phase p, int len) {
        Beat b = p.beat(Kind.CINE, 30);
        b.shot(0, 0, "mid", 5, 1.3, 1.2, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(14, 0, "p0", 0.4, 1.6, -1.3, "p0", 0, 1.4, 0, 0.6f, -6f);
        b.ev(0, BOSS).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.8f).moveTo(0, 0, 0, -1.1, 1f);
        b.ev(8, BOSS).boss("attack:dmz").fx("grab", len + 30, 0);
        b.ev(10, 0).pose("tremble", len + 20).impact(1).shake(1.5f).snd(d("block3"));
        b.ev(12, BOSS).fx("boss_charge", len + 20).boss("charge_on").snd(d("ki_charge_loop"), 0.8f, 0.6f);

        Beat m = p.beat(Kind.MASH, len).caption(cap("break_free")).tug(0.012f, 0.05f).start(0.42f).surge(len / 3, len / 3 + 30);
        m.shot(0, 0, "p0", 1.6, 1.0, 1.6, "p0", 0, 1.4, 0, 0.75f, 6f)
                .shot(len / 2, 16, "boss", -1.2, 2.0, -1.4, "p0", 0, 1.2, 0, 0.85f, -4f);
        m.ev(0, 0).fx("charge", len);
        m.ev(0, OTHERS).pose("dbz_ki_volley_loop", len).n(3, 4);
        m.ev(0, 1).pose("dbz_ki_volley_loop", len).n(2, 4);
        for (int k = 0; k < 4; k++) {
            m.ev(20 + k * (len / 5), 1).fx("kiblast", 8, BOSS).size(0.7f).snd(d("kiblast_shoot"), 0.7f, 1.2f).n(2, 4);
            m.ev(28 + k * (len / 5), BOSS).fx("burst", 8).size(0.5f).shake(0.6f).n(2, 4);
        }
        Beat win = m.onWin(40, 0.06f);
        win.shot(0, 0, "mid", 4.5, 1.0, 1.0, "boss", 0, 1.4, 0, 0.9f, 6f);
        win.ev(0, 0).pose("dbz_flying_kick", 14).fx("aura_burst", 16).impact(3).shake(3f).snd(d("critic_punch2"), 1.1f, 0.8f);
        win.ev(2, BOSS).boss("charge_off");
        win.ev(4, BOSS).boss("hurt_top").fx("impact_star", 12).size(1.6f).move(MoveKind.ABS, 0, p.lift + 1.5, -3, 0.4f);
        win.ev(24, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 16);
        Beat lose = m.onLose(40, 0.08f);
        lose.shot(0, 0, "group", 3, 2, 6, "group", 0, 1.2, 0, 1.1f);
        lose.ev(0, BOSS).boss("charge_off").fx("aura_burst", 14);
        lose.ev(0, 0).pose("base.flyback", 26).impact(2).shake(3f).move(MoveKind.OFFSET, 0, 1, 6, 0.4f).snd(d("knockback_character"));
        lose.ev(26, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 14);
    }

    /**
     * A furia (a do Gohan no Cell, servindo a qualquer chefe): some na frente dele, soco no estomago com o punho
     * enterrado, gancho que lanca e martelo ate o chao. {@code dent} so para chefes com a barriga separada.
     */
    static void rage(Phase p, boolean dent) {
        rage(p, dent, 0);
    }

    /**
     * Golpes da furia em cada variante (pose, alcance, contato com os 2 de transicao): o primeiro no corpo, o que
     * lanca para cima e o que crava no chao (alcance e altura do de cima). Cada luta usa uma, para nao repetir.
     */
    private static final Object[][] RAGE = {
            {"dbz_gut_punch", 1.74, 6, "dbz_rising_uppercut", 1.24, 6, "dbz_hammer", HAMMER_REACH, HAMMER_UP, HAMMER_CONTACT},
            {"sx_dropkick", 1.60, 6, "mc_uppercut2", 1.24, 6, "sx_axe_kick", 1.5, 1.2, 8},
            {"sx_spin_heel", 1.50, 7, "dbz_rising_uppercut", 1.24, 6, "dbz_hammer", HAMMER_REACH, HAMMER_UP, HAMMER_CONTACT},
            {"mc_roundhouse_l", 1.40, 7, "mc_uppercut2", 1.24, 6, "sx_axe_kick", 1.5, 1.2, 8}};

    static void rage(Phase p, boolean dent, int variant) {
        Object[] v = RAGE[Math.floorMod(variant, RAGE.length)];
        String p1 = (String) v[0], p2 = (String) v[3], p3 = (String) v[6];
        double r1 = (double) v[1], r2 = (double) v[4], r3 = (double) v[7], up3 = (double) v[8];
        int c1 = (int) v[2], c2 = (int) v[5], c3 = (int) v[9];
        Beat rg = p.beat(Kind.CINE, 36);
        rg.shot(0, 0, "boss", 0.5, 1.0, 2.0, "boss", 0, 1.7, 0, 0.6f, -5f)
                .shot(16, 0, "group", 0.4, 1.0, 2.4, "group", 0, 1.5, 0, 0.7f, 4f);
        rg.ev(0, BOSS).boss("attack:dmz").snd(d("aura_start"), 0.8f, 0.6f);
        rg.ev(16, ALL).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.9f).move(MoveKind.CLOSE, 1.74, 0, 0, 1f).pose("dbz_guard", 20);
        rg.ev(17, ALL).fx("rage", 20);

        Beat gut = p.beat(Kind.PROMPT, 118).caption(cap("rage"));
        gut.shot(0, 0, "boss", 1.7, 0.5, 1.3, "boss", 0, 1.1, 0, 0.72f, 7f)
                .shot(36, 6, "boss", 0.4, 1.25, 1.4, "boss", 0, 1.35, 0, 0.6f, 4f)
                .shot(48, 0, "boss", 0.5, 0.2, 2.2, "boss", 0, 2.6, 0, 0.95f, -5f)
                .shot(80, 0, "boss", 2.6, 3.4, 1.0, "boss", 0, 0.4, 0, 1.0f, 8f);
        Cue g1 = gut.cue(22, Mode.ALL, Key.ATTACK, 6).lead(18).syncDmg(0.02f).hurt(0.03f);
        g1.onHit(0, SELF).pose(p1, 30).move(MoveKind.CLOSE, r1, 0, 0, 0.9f);
        g1.onSync(c1, BOSS).fx("impact_star", 14).size(2.2f).impact(3).shake(4f).boss("hurt_down").shove(0.4f).snd(d("critic_punch2"), 1.2f, 0.7f);
        g1.onSync(c1 + 2, BOSS).fx("shockwave", 16).size(1.2f);
        if (dent) {
            g1.onSync(c1, BOSS).fx("gut_dent", 40).size(1.0f);
            g1.onPartial(c1, BOSS).fx("gut_dent", 26).size(0.55f);
        }
        g1.onPartial(c1, BOSS).fx("impact_star", 10).size(1.4f).impact(2).shake(2.5f).boss("hurt_down").snd(d("critic_punch1"));
        g1.onMiss(0, SELF).pose("hit_recoil", 12).impact(1).snd(d("block3"));
        Cue g2 = gut.cue(56, Mode.ALL, Key.JUMP, 6).lead(16).syncDmg(0.02f).hurt(0.03f);
        g2.onHit(0, SELF).pose(p2, 16).move(MoveKind.CLOSE, r2, 0, 0, 0.9f);
        g2.onSync(c2, BOSS).fx("impact_star", 12).size(1.9f).impact(3).shake(3.5f).boss("hurt_top").move(MoveKind.ABS, 0, p.lift + 6, 1.0, 0.3f).snd(d("critic_punch2"), 1f, 0.9f);
        g2.onPartial(c2, BOSS).fx("impact_star", 9).size(1.3f).impact(2).boss("hurt_top").move(MoveKind.ABS, 0, p.lift + 4, 1.0, 0.3f);
        g2.onHit(12, SELF).pose("base.fly_fast", 16).move(MoveKind.OFFSET, 0, 5.2, 0, 0.28f).fx("speedlines", 16);
        Cue g3 = gut.cue(92, Mode.ALL, Key.DOWN, 6).lead(16).syncDmg(0.02f).hurt(0.03f);
        g3.onHit(0, SELF).pose(p3, 16).move(MoveKind.CLOSE, r3, up3, 0, 0.85f).fx("afterimage", 8).snd(ZANZOKEN, 0.8f, 1.3f);
        g3.onSync(c3, BOSS).fx("impact_star", 14).size(2.0f).impact(3).shake(5f).boss("knocked_out").move(MoveKind.ABS, 0, 0, 0, 0.6f).snd(d("ki_explosion_impact"), 1.2f, 0.8f);
        g3.onSync(c3 + 6, BOSS).fx("crater", 40).size(1.8f).shake(3f);
        g3.onPartial(c3, BOSS).fx("impact_star", 9).size(1.3f).impact(2).boss("hurt_down").move(MoveKind.ABS, 0, 1, 0, 0.5f);
        g3.onHit(16, SELF).move(MoveKind.LANE, 0, 1.5, 0, 0.25f).pose("base.fly_idle", 20);
        g3.onMiss(0, SELF).pose("hit_recoil", 12).impact(1).snd(d("block3"));
        g3.onMiss(10, SELF).move(MoveKind.LANE, 0, 1.5, 0, 0.25f);

        Beat up = p.beat(Kind.CINE, 34);
        up.shot(0, 0, "boss", 1.4, 0.5, 2.4, "boss", 0, 1.2, 0, 0.8f, 4f);
        up.ev(4, BOSS).fx("crater", 18).size(0.9f).shake(1f);
        up.ev(16, BOSS).boss("reset").move(MoveKind.ABS, 0, p.lift, 0, 0.12f);
    }

    /** Combo completo: arrancada, golpes em rodizio, rajada em equipe, rodada em equipe e martelo de todos. */
    static void combo(Phase p, int seed, float dmg) {
        closeIn(p, 20);
        Beat q = p.beat(Kind.PROMPT, 176).caption(cap("combo"));
        q.shot(0, 0, "mid", 3.6, 1.5, 0.6, "mid", 0, 1.4, 0, 0.95f)
                .shot(26, 8, "mid", -3.4, 2.4, 1.2, "boss", 0, 1.5, 0, 0.9f, -5f);
        eyes(q, 142, -6f);
        q.shot(150, 0, "mid", 4.2, 0.2, 1.2, "boss", 0, 2.0, 0, 1.05f, 9f);
        // abre com a cadeia de 4 teclas sorteadas
        chainCombo(q, seed, 8, 4, 8, dmg);
        rushVolley(q, 42, p.lift, seed + 3);
        teamRound(q, 84, p.lift, p.distance, seed + 5);
        hammerFinish(q, 158, dmg * 6, 0);
        Beat a = p.beat(Kind.CINE, 36);
        a.shot(0, 0, "boss", 1.2, 0.6, -2.6, "boss", 0, 1.0, 0, 0.8f)
                .shot(18, 10, "group", 0, 2.2, 4, "boss", 0, 1.2, 0, 0.95f);
        a.ev(8, BOSS).fx("crater", 20).size(0.9f).shake(1f);
        a.ev(18, BOSS).boss("reset").move(MoveKind.ABS, 0, p.lift, 0, 0.12f);
    }

    /** Pose e efeito do golpe de energia dos jogadores. */
    enum Style {
        KAME("ki.kameha_cast", "ki.kameha_fire", "kame_charge"),
        FLASH("ki.finalflash_cast", "ki.finalflash_fire", "charge"),
        ONE_HAND("dbz_kame_onehand_loop", "dbz_kame_onehand_loop", "kame_charge");

        final String cast, fire, chargeFx;

        Style(String cast, String fire, String chargeFx) {
            this.cast = cast;
            this.fire = fire;
            this.chargeFx = chargeFx;
        }
    }

    /**
     * Duelo de raios: o chefe e o grupo carregam (close no rosto dele e nos olhos de quem segura), os raios se
     * encontram e vem o cabo de guerra com investidas. Vencer: o raio engole o chefe, close no rosto se
     * desfazendo ({@code finisher} acaba com ele). Perder: o grupo e jogado longe.
     */
    static void beamDuel(Phase p, Style st, int mashLen, float push, boolean finisher, float winDmg, double faceH) {
        Beat b = p.beat(Kind.CINE, 84);
        b.shot(0, 0, "boss", 1.3, 1.4, 2.4, "boss", 0, 1.5, 0, 0.8f);
        face(b, 22, 0, faceH, -6f);
        b.shot(40, 0, "group", 2.2, 1.0, 3.0, "group", 0, 1.4, 0, 0.85f, 4f);
        b.shot(58, 0, "p0", 0.25, 1.6, -0.9, "p0", 0, 1.3, 0, 0.55f, 5f);
        b.shot(70, 10, "mid", p.distance, 0.4, 0, "mid", 0, 1.8, 0, 1.0f);
        b.ev(0, BOSS).fx("boss_charge", 84).size(1.4f).snd(d("ki_explosion_charge"), 1f, 0.8f).boss("charge_on");
        b.ev(40, ALL).pose(st.cast, 44).fx(st.chargeFx, 44).snd(d("ki_kame_charge"), 1f, 1.1f);
        b.ev(58, ALL).fx("rage", 26).shake(1f);

        Beat m = p.beat(Kind.MASH, mashLen).caption(cap("mash")).tug(push, 0.04f)
                .surge(mashLen * 3 / 10, mashLen * 3 / 10 + 32).surge(mashLen * 2 / 3, mashLen * 2 / 3 + 32);
        if (finisher) m.finisher();
        m.shot(0, 0, "mid", p.distance, 1.0, 0, "mid", 0, 1.8, 0, 1.0f)
                .shot(mashLen / 4, 20, "group", 1.2, 0.5, 3.4, "mid", 0, 2.2, 0, 0.85f, 6f)
                .shot(mashLen / 2, 0, "boss", -1.6, 1.8, -3, "mid", 0, 1.8, 0, 0.9f, -4f)
                .shot(mashLen * 3 / 4, 24, "mid", -p.distance * 0.8, 3.0, 2, "mid", 0, 1.6, 0, 1.05f);
        eyes(m, mashLen - 40, 8f);
        m.ev(0, ALL).pose(st.fire, mashLen).impact(2).shake(2f).snd(d("ki_kame_fire"));
        m.ev(0, BOSS).fx("clash", mashLen).snd(d("ki_beam_fire"), 1f, 0.8f).boss("charge_off");
        m.ev(mashLen * 3 / 10, BOSS).shake(2f).fx("boss_charge", 40);
        m.ev(mashLen * 2 / 3, BOSS).shake(2.5f).fx("boss_charge", 40);
        m.ev(mashLen - 40, ALL).fx("rage", 30).shake(3f).impact(1);
        Beat win = m.onWin(84, winDmg);
        win.shot(0, 0, "group", 1.0, 0.8, 3.0, "boss", 0, 1.6, 0, 0.9f, 5f);
        face(win, 12, 4, faceH, -5f);
        win.shot(32, 6, "boss", 2.4, 1.2, -4, "boss", 0, 1.6, 0, 0.95f);
        win.shot(52, 18, "mid", 0, 9, 22, "boss", 0, 1, 0, 1.15f);
        win.ev(0, BOSS).fx("beam_win", 60).size(1.4f).impact(3).shake(5f).snd(d("ki_explosion_impact"), 1.3f, 0.7f).boss("knocked_out").shove(2.5f);
        win.ev(14, BOSS).impact(2).shake(3.5f);
        if (finisher) win.ev(14, BOSS).fx("disintegrate", 40).size(1.4f);
        win.ev(50, BOSS).fx("sky_explosion", 34).size(2.2f).impact(3).shake(4f).snd(d("ki_explosion_impact"), 1.4f, 0.6f);
        win.ev(66, ALL).pose("base.fly_idle", 18);
        Beat lose = m.onLose(56, 0.15f);
        lose.shot(0, 0, "group", 3, 2, 6, "group", 0, 1.2, 0, 1.1f);
        lose.ev(0, BOSS).fx("beam_lose", 30);
        lose.ev(0, ALL).pose("base.flyback", 30).impact(2).shake(3.5f).move(MoveKind.OFFSET, 0, 1, 6, 0.35f).snd(d("ki_explosion_impact"));
        lose.ev(34, ALL).move(MoveKind.LANE, 0, 0, 0, 0.2f).pose("base.fly_idle", 20);
    }

    /**
     * Esfera gigante acima do chefe (Esfera da Morte, Power Impact, Planet Burst): ela cresce, desce, e o grupo
     * segura com o Kamehameha. Vencer devolve a esfera no chefe.
     */
    static void ballDuel(Phase p, float size, boolean finisher) {
        Beat b = p.beat(Kind.CINE, 90);
        b.shot(0, 0, "boss", 0.8, 1.4, 2.4, "boss", 0, 2.6, 0, 0.7f, 4f)
                .shot(24, 0, "boss", 0.4, -0.4, 3.2, "boss", 0, 6, 0, 1.0f, -6f)
                .shot(56, 0, "group", 0, 1.2, 4.6, "boss", 0, 5, 0, 1.1f)
                .shot(76, 8, "mid", p.distance, 2, 0, "mid", 0, 3, 0, 1.15f);
        b.ev(0, BOSS).fx("hakai", 90).size(size).snd(d("ki_explosion_charge"), 1.2f, 0.6f).boss("charge_on");
        b.ev(40, ALL).pose("ki.kameha_cast", 50).fx("kame_charge", 50).snd(d("ki_kame_charge"));
        b.ev(60, BOSS).shake(2f).boss("attack:mc_cross");
        Beat m = p.beat(Kind.MASH, 220).caption(cap("mash")).tug(0.011f, 0.042f).start(0.4f).surge(70, 100).surge(150, 186);
        if (finisher) m.finisher();
        m.shot(0, 0, "mid", p.distance, 1.6, 0, "mid", 0, 2.4, 0, 1.05f)
                .shot(80, 24, "group", 2.0, 0.6, 4.4, "boss", 0, 4, 0, 1.0f, 5f)
                .shot(160, 20, "boss", -1.8, 1.8, -3, "group", 0, 1.6, 0, 0.95f, -5f);
        m.ev(0, ALL).pose("ki.kameha_fire", 220).impact(2).shake(2.5f).snd(d("ki_kame_fire"));
        m.ev(0, BOSS).fx("hakai_clash", 220).size(size).boss("charge_off");
        m.ev(70, BOSS).shake(3f);
        m.ev(150, BOSS).shake(3.5f);
        m.ev(150, ALL).fx("rage", 40).impact(1);
        Beat win = m.onWin(90, finisher ? 0f : 0.15f);
        win.shot(0, 0, "group", 2, 1.4, 5, "boss", 0, 2.4, 0, 1.0f)
                .shot(24, 0, "boss", 3.0, 1.2, -5, "boss", 0, 1.6, 0, 1.0f)
                .shot(56, 20, "mid", 0, 12, 24, "boss", 0, 1, 0, 1.2f);
        win.ev(0, BOSS).fx("hakai_win", 80).size(size).impact(3).shake(5f).snd(d("ki_explosion_impact"), 1.4f, 0.6f).boss("knocked_out");
        win.ev(34, BOSS).fx("sky_explosion", 40).size(2.4f).impact(3).shake(5f);
        win.ev(74, ALL).pose("base.fly_idle", 16);
        Beat lose = m.onLose(60, 0.18f);
        lose.shot(0, 0, "group", 3, 2, 6, "group", 0, 1.2, 0, 1.1f);
        lose.ev(0, ALL).pose("base.flyback", 30).impact(3).shake(4.5f).fx("burst", 20).size(2f).move(MoveKind.OFFSET, 0, 1, 7, 0.35f).snd(d("ki_explosion_impact"));
        lose.ev(36, ALL).move(MoveKind.LANE, 0, 0, 0, 0.2f).pose("base.fly_idle", 20);
    }

    /** Golpe em que todos apertam juntos (ALL) e o chefe toma o impacto inteiro no acerto sincronizado. */
    static Cue together(Beat q, int t, Key k, float dmg) {
        return q.cue(t, Mode.ALL, k, 6).lead(20).syncDmg(dmg).hurt(0.05f);
    }

    /** Pisada de gigante: o chao explode embaixo de cada um; pula na hora (UP) e fica a cratera. */
    static Beat stomps(Phase p, int len, int[] ts, String move, int contact) {
        Beat q = p.beat(Kind.PROMPT, len).caption(cap("dodge"));
        q.shot(0, 0, "group", 0, 0.4, 6, "boss", 0, 3, 0, 1.1f, 4f)
                .shot(len / 2, 12, "mid", 9, 1.0, 1, "mid", 0, 2, 0, 1.1f, -4f);
        for (int i = 0; i < ts.length; i++) {
            Cue c = q.cue(ts[i], Mode.EACH, Key.UP, 5).lead(16).hurt(0.05f);
            // o golpe do anime (pisada do Oozaru, dois dedos do Nappa) com o contato junto da onda, 2 antes da deixa
            c.tell(-2 - contact, BOSS).boss("attack:" + move).snd(d("ki_explosion_charge"), 0.6f, 0.5f);
            c.tell(-2, BOSS).shake(1.5f).fx("shockwave", 12).size(1.4f);
            c.onHit(0, SELF).pose("float_spread", 12).move(MoveKind.OFFSET, 0, 2.6, 0, 0.8f).fx("afterimage", 10).snd(ZANZOKEN);
            c.onHit(2, SELF).fx("crater", 24).size(1.1f).snd(d("ki_explosion_impact"), 0.7f, 0.8f);
            c.onHit(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            c.onMiss(0, SELF).fx("crater", 24).size(1.1f);
            c.onMiss(0, SELF).fx("burst", 10).pose("base.flyback", 16).impact(2).shake(3f)
                    .move(MoveKind.OFFSET, 0, 1.0, 3, 0.4f).snd(d("ki_explosion_impact"));
            c.onMiss(16, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        }
        return q;
    }

    /**
     * Makankosappo: quem dispara (com 2 ou mais, todos menos o 1o, que segura o chefe por tras) carrega com os
     * dedos na testa enquanto o chefe se debate; o raio sai ao vencer o cabo de guerra.
     */
    static void makankosappo(Phase p, boolean hold, boolean finisher, double faceH) {
        Beat b = p.beat(Kind.CINE, 70);
        b.shot(0, 0, "group", 1.4, 1.2, 3.2, "group", 0, 1.4, 0, 0.85f, 3f)
                .shot(24, 0, "p0", 0.3, 1.7, -0.9, "p0", 0, 1.75, 0, 0.5f, -4f)
                .shot(44, 8, "mid", 6, 1.6, 1.5, "boss", 0, 1.4, 0, 1.0f, 5f);
        if (hold) {
            b.ev(0, 0).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.9f).move(MoveKind.ABS, 0, p.lift, -1.0, 1f).pose("clench", 70).n(2, 4);
            b.ev(6, 0).impact(2).shake(2f).snd(d("block3")).n(2, 4);
            b.ev(8, BOSS).boss("hurt_down").n(2, 4);
            b.ev(10, 1).pose("ki.makkako_cast", 60).fx("makanko_charge", 60).size(0.8f).snd(d("ki_charge_loop"), 0.8f, 1.2f).n(2, 4);
            b.ev(10, OTHERS).pose("ki.makkako_cast", 60).fx("makanko_charge", 60).size(0.7f).n(3, 4);
        }
        b.ev(10, 0).pose("ki.makkako_cast", 60).fx("makanko_charge", 60).size(0.8f).snd(d("ki_charge_loop"), 0.8f, 1.2f).n(1, 1);
        b.ev(30, BOSS).boss("attack:mc_cross").shake(1f);

        Beat m = p.beat(Kind.MASH, 200).caption(cap(hold ? "hold" : "mash")).tug(0.011f, 0.045f).start(0.45f).surge(60, 92).surge(130, 166);
        if (finisher) m.finisher();
        m.shot(0, 0, "mid", 6, 1.2, 1.2, "mid", 0, 1.5, 0, 1.0f, 4f)
                .shot(70, 20, "boss", -0.8, 1.6, 2.4, "boss", 0, 1.6, 0, 0.8f, -5f)
                .shot(140, 16, "group", 1.0, 0.8, 3.0, "group", 0, 1.6, 0, 0.8f, 6f);
        m.ev(0, 1).fx("makanko_charge", 200).size(1f).n(2, 4);
        m.ev(0, OTHERS).fx("makanko_charge", 200).size(0.8f).n(3, 4);
        m.ev(0, 0).fx("makanko_charge", 200).size(1f).n(1, 1);
        m.ev(60, BOSS).boss("attack:mc_cross").shake(2f);
        m.ev(130, BOSS).boss("attack:mc_cross2").shake(2.6f);
        Beat win = m.onWin(80, finisher ? 0f : 0.15f);
        win.shot(0, 0, "mid", 5.5, 1.4, 1.0, "mid", 0, 1.5, 0, 1.0f, 5f);
        face(win, 14, 0, faceH, -6f);
        win.shot(30, 10, "boss", 2.0, 1.0, -3.4, "boss", 0, 1.4, 0, 0.95f);
        win.ev(0, 1).pose("ki.makkako_fire", 30).fx("makanko", 40, BOSS).size(1.2f).impact(3).shake(4f).snd(d("laserbeam"), 1.2f, 0.7f).n(2, 4);
        win.ev(0, OTHERS).pose("ki.makkako_fire", 30).fx("makanko", 40, BOSS).size(1.0f).n(3, 4);
        win.ev(0, 0).pose("ki.makkako_fire", 30).fx("makanko", 40, BOSS).size(1.2f).impact(3).shake(4f).snd(d("laserbeam"), 1.2f, 0.7f).n(1, 1);
        win.ev(2, BOSS).fx("impact_star", 14).size(2f).boss("knocked_out").snd(d("ki_explosion_impact"), 1.2f, 0.7f);
        if (hold) win.ev(4, 0).pose("base.flyback", 30).fx("burst", 10).size(0.6f).move(MoveKind.OFFSET, 0, 0.4, 2.5, 0.3f).n(2, 4);
        win.ev(60, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 18);
        Beat lose = m.onLose(50, 0.12f);
        lose.shot(0, 0, "group", 3, 2, 6, "group", 0, 1.2, 0, 1.1f);
        lose.ev(0, BOSS).fx("aura_burst", 16).impact(2).shake(3f).boss("attack:dmz");
        lose.ev(0, ALL).pose("base.flyback", 26).move(MoveKind.OFFSET, 0, 1, 5, 0.35f).snd(d("knockback_character"));
        lose.ev(30, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f).pose("base.fly_idle", 16);
    }

    // ================================================================== Saga Saiyajin

    /** Raditz: o Double Sunday e o Makankosappo do Piccolo com o Goku segurando. */
    private static EncScript raditz() {
        EncScript s = new EncScript("raditz", d("saga_raditz"));
        Phase p = s.phase(0.50f, t("raditz")).distance(8).lift(1.0);
        intro(p, 60, 1.6, null);
        volley(p, 140, cap("dodge"), new int[]{30, 66, 100}, new Key[]{Key.DODGE, Key.DODGE, Key.UP}, "boss_laser", 0.9f, d("laserbeam"));
        Beat duel = speedDuel(p, 110, new Key[]{Key.ATTACK, Key.LEFT, Key.ATTACK, Key.RIGHT, Key.ATTACK}, 0.005f, true);
        // Depois do primeiro choque, um perfil baixo segura os dois lutadores no mesmo quadro.
        duel.shot(36, 8, "mid", 3.8, 0.8, 1.0, "mid", 0, 1.3, 0, 0.9f, 6f);
        EncFinales.raditzHeadbutt(p);

        p = s.phase(0.20f, t("makankosappo")).distance(9).lift(1.0);
        makankosappo(p, true, true, 1.6);
        return s;
    }

    /** Nappa: o chao explodindo com dois dedos, o Break Cannon pela boca e o chute nas costas. */
    private static EncScript nappa() {
        EncScript s = new EncScript("nappa", d("saga_nappa"));
        Phase p = s.phase(0.50f, t("nappa")).distance(8).lift(0);
        Beat b = intro(p, 56, 1.75, null);
        b.ev(20, BOSS).fx("finger_glow", 20);
        // Giant Storm: aponta dois dedos e o chao explode embaixo de cada um
        stomps(p, 130, new int[]{28, 58, 88, 114}, "bx_two_fingers", 5);
        volley(p, 110, cap("deflect"), new int[]{30, 62, 90}, new Key[]{Key.ATTACK, Key.DODGE, Key.ATTACK}, "boss_laser", 1.3f, d("laserbeam"));
        speedDuel(p, 100, new Key[]{Key.LEFT, Key.ATTACK, Key.RIGHT, Key.ATTACK}, 0.006f, true);

        // some na frente dele, aparece nas costas e chuta a coluna (o Goku chegando com o Kaioken)
        Beat k = p.beat(Kind.CINE, 30);
        k.shot(0, 0, "boss", -0.6, 1.4, -2.2, "boss", 0, 1.4, 0, 0.8f, -5f);
        k.ev(0, ALL).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.8f).move(MoveKind.ABS, 0, 0.4, -2.0, 1f).pose("dbz_guard", 30);
        k.ev(1, ALL).fx("rage", 30);
        Beat q = p.beat(Kind.PROMPT, 70).caption(cap("counter"));
        q.shot(0, 0, "boss", -1.8, 0.8, -1.4, "boss", 0, 1.3, 0, 0.8f, -6f)
                .shot(40, 0, "boss", 2.2, 3.2, 1.6, "boss", 0, 0.5, 0, 1.0f, 7f);
        Cue c = together(q, 24, Key.ATTACK, 0.05f);
        c.onHit(0, SELF).pose("dbz_flying_kick", 16).move(MoveKind.CLOSE, 1.34, 0, 0, 0.95f);
        c.onSync(5, BOSS).fx("impact_star", 14).size(2f).impact(3).shake(4.5f).boss("knocked_out").move(MoveKind.ABS, 0, 0, 3, 0.5f).snd(d("critic_punch2"), 1.2f, 0.7f);
        c.onSync(10, BOSS).fx("crater", 34).size(1.5f);
        c.onPartial(5, BOSS).fx("impact_star", 10).size(1.4f).impact(2).boss("hurt_down");
        c.onMiss(0, BOSS).boss("attack:in2");
        c.onMiss(2, SELF).pose("base.flyback", 16).impact(2).move(MoveKind.OFFSET, 0, 1, 4, 0.4f);
        q.ev(56, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 14);
        q.ev(56, BOSS).boss("reset");
        EncFinales.nappaKaioken(p);
        return s;
    }

    /** Vegeta (Saga Saiyajin): o duelo de velocidade e o Galick Ho contra o Kamehameha do Kaioken x3. */
    private static EncScript vegetaSaiyan() {
        EncScript s = new EncScript("vegeta_saiyan", d("saga_vegeta"));
        Phase p = s.phase(0.60f, t("vegeta_saiyan")).distance(8).lift(1.5);
        intro(p, 56, 1.55, null);
        speedDuel(p, 150, new Key[]{Key.ATTACK, Key.UP, Key.LEFT, Key.ATTACK, Key.RIGHT, Key.DOWN, Key.ATTACK}, 0.005f, true);
        volley(p, 120, cap("dodge"), new int[]{26, 52, 76, 98}, new Key[]{Key.DODGE, Key.DODGE, Key.UP, Key.ATTACK}, "kiblast", 1.0f, d("kiblast_shoot"));
        EncFinales.vegetaKaioken(p);

        // Galick Ho x Kamehameha: no aperto o grupo solta o Kaioken (aura vermelha)
        p = s.phase(0.25f, t("galick_ho")).distance(12).lift(2.0);
        beamDuel(p, Style.KAME, 260, 0.011f, false, 0.2f, 1.55);
        return s;
    }

    /** Vegeta Oozaru: pisadas, raio pela boca e o rabo cortado pela espada do Yajirobe. */
    private static EncScript ozaruVegeta() {
        EncScript s = new EncScript("ozaru_vegeta", d("saga_ozaruvegeta"));
        Phase p = s.phase(0.55f, t("ozaru")).distance(14).lift(0);
        Beat b = p.beat(Kind.CINE, 60);
        b.shot(0, 0, "group", 0, 0.2, 4, "boss", 0, 3, 0, 1.15f, 4f)
                .shot(24, 0, "boss", 0.6, 3.2, 3.0, "boss", 0, 3.2, 0, 0.7f, -4f)
                .shot(42, 8, "mid", 12, 2, 2, "boss", 0, 2, 0, 1.15f);
        b.ev(0, BOSS).boss("attack:bx_roar").shake(3f).snd(d("ki_explosion_charge"), 1f, 0.4f);
        b.ev(24, BOSS).fx("rage", 30).shake(2f);
        b.ev(42, ALL).pose("dbz_guard", 18);
        stomps(p, 140, new int[]{26, 52, 78, 104, 126}, "bx_stomp", 8);
        volley(p, 100, cap("dodge"), new int[]{30, 60, 86}, new Key[]{Key.DODGE, Key.UP, Key.DODGE}, "boss_laser", 2.2f, d("laserbeam"));
        EncFinales.ozaruCrush(p);

        // o grupo prende a atencao do gigante no rosto enquanto o Yajirobe chega por tras e corta o rabo com a espada
        Beat q = p.beat(Kind.PROMPT, 56).caption(cap("aim"));
        q.shot(0, 0, "group", 0.6, 2.4, 3.6, "boss", 0, 2.6, 0, 0.95f, 4f);
        Cue c = together(q, 22, Key.ATTACK, 0.05f);
        c.onHit(0, SELF).pose("combat.one_handed_uppercut_right", 10).fx("kiblast", 10, BOSS).size(1.2f).snd(d("kiblast_shoot"), 1f, 0.9f);
        c.onSync(10, BOSS).fx("burst", 12).size(2.2f).impact(2).shake(2.5f).boss("hurt_top").snd(d("ki_explosion_impact"), 1f, 0.8f);
        c.onPartial(10, BOSS).fx("burst", 8).size(1.4f).impact(1).boss("hurt_top");
        c.onMiss(0, SELF).pose("hit_recoil", 10);
        Beat k = p.beat(Kind.CINE, 30);
        k.shot(0, 0, "boss", -1.6, 0.9, -3.6, "boss", 0, 1.0, 0, 0.95f, -6f);
        k.ev(6, BOSS).fx("cut", 14).size(2.5f).impact(3).shake(5f).boss("knocked_out").snd(d("critic_punch2"), 1.3f, 0.6f);
        k.ev(8, BOSS).snd(d("ki_explosion_charge"), 1f, 0.3f);
        EncFinales.ozaruFall(p);
        return s;
    }

    // ================================================================== Namekusei

    /** Cui: as rajadas dele e o duelo de velocidade; no fim ele acerta so a imagem e leva a rajada nas costas. */
    private static EncScript cui() {
        EncScript s = new EncScript("cui", d("saga_cui"));
        Phase p = s.phase(0.55f, t("cui")).distance(8).lift(1.0);
        intro(p, 50, 1.6, null);
        volley(p, 110, cap("dodge"), new int[]{26, 52, 78}, new Key[]{Key.DODGE, Key.UP, Key.ATTACK}, "kiblast", 1.1f, d("kiblast_shoot"));
        speedDuel(p, 100, new Key[]{Key.ATTACK, Key.LEFT, Key.ATTACK, Key.RIGHT}, 0.006f, false);
        EncFinales.cuiBehind(p);
        return s;
    }

    /** Dodoria: o raio pela boca, a investida de corpo inteiro e o braco torcido. */
    private static EncScript dodoria() {
        EncScript s = new EncScript("dodoria", d("saga_dodoria"));
        Phase p = s.phase(0.55f, t("dodoria")).distance(8).lift(0.5);
        intro(p, 50, 1.7, null);
        volley(p, 110, cap("dodge"), new int[]{28, 58, 86}, new Key[]{Key.DODGE, Key.UP, Key.DODGE}, "boss_laser", 1.5f, d("laserbeam"));
        speedDuel(p, 90, new Key[]{Key.ATTACK, Key.RIGHT, Key.ATTACK}, 0.006f, true);
        EncFinales.dodoriaArmLock(p);
        return s;
    }

    /** Zarbon bonito: chutes elegantes, rajada da palma; acertar o rosto dele e o que traz a outra forma. */
    private static EncScript zarbon() {
        EncScript s = new EncScript("zarbon", d("saga_zarbon"));
        // cedo: o DragonMineZ troca o Zarbon pela forma monstro (outra entidade) no meio da vida
        Phase p = s.phase(0.80f, t("zarbon")).distance(8).lift(1.2);
        intro(p, 50, 1.7, null);
        speedDuel(p, 120, new Key[]{Key.ATTACK, Key.UP, Key.ATTACK, Key.LEFT, Key.ATTACK}, 0.006f, false);
        volley(p, 100, cap("deflect"), new int[]{26, 50, 74}, new Key[]{Key.ATTACK, Key.DODGE, Key.ATTACK}, "kiblast", 1.2f, d("kiblast_shoot"));
        EncFinales.zarbonFace(p);
        return s;
    }

    /** Zarbon monstro: forca bruta, o mergulho com o jogador preso e o abraco de urso. */
    private static EncScript zarbonMonster() {
        EncScript s = new EncScript("zarbon_monster", d("saga_zarbont1"));
        Phase p = s.phase(0.55f, t("zarbon_monster")).distance(8).lift(0.8);
        intro(p, 50, 1.9, null);
        speedDuel(p, 100, new Key[]{Key.ATTACK, Key.RIGHT, Key.ATTACK, Key.UP}, 0.006f, true);
        grabThrow(p, 2.2, 1.5);
        EncFinales.zarbonMonsterEnd(p);
        return s;
    }

    /** Guldo: o tempo parado (golpes sem aviso), a mente que prende e o golpe de mao quando o ar acaba. */
    private static EncScript guldo() {
        EncScript s = new EncScript("guldo", d("saga_guldo"));
        Phase p = s.phase(0.55f, t("guldo")).distance(7).lift(0.6);
        intro(p, 50, 1.1, null);
        blindHits(p, 110, new Key[]{Key.DODGE, Key.ATTACK, Key.DODGE, Key.ATTACK}, 7, 0.05f);
        volley(p, 100, cap("dodge"), new int[]{26, 52, 76}, new Key[]{Key.DODGE, Key.UP, Key.DODGE}, "kiblast", 0.9f, d("kiblast_shoot"));
        EncFinales.guldoChop(p);
        return s;
    }

    /** Recoome: a pose, o Eraser Gun pela boca, joelhada e cotovelada de forca bruta, e a cotovelada no estomago. */
    private static EncScript recoome() {
        EncScript s = new EncScript("recoome", d("saga_recoome"));
        Phase p = s.phase(0.55f, t("recoome")).distance(8).lift(0.4);
        intro(p, 56, 2.0, null);
        speedDuel(p, 100, new Key[]{Key.ATTACK, Key.UP, Key.ATTACK, Key.RIGHT}, 0.006f, true);
        volley(p, 90, cap("dodge"), new int[]{30, 62}, new Key[]{Key.UP, Key.DODGE}, "boss_laser", 1.9f, d("laserbeam"));
        EncFinales.recoomeElbow(p);
        return s;
    }

    /** Burter: a velocidade (sentir de onde ele vem) e o Blue Hurricane girando em cima do grupo. */
    private static EncScript burter() {
        EncScript s = new EncScript("burter", d("saga_burter"));
        Phase p = s.phase(0.55f, t("burter")).distance(8).lift(1.0);
        intro(p, 50, 1.9, null);
        speedDuel(p, 150, new Key[]{Key.ATTACK, Key.LEFT, Key.ATTACK, Key.RIGHT, Key.ATTACK}, 0.005f, false);
        blindHits(p, 90, new Key[]{Key.DODGE, Key.DODGE, Key.ATTACK}, 8, 0.05f);
        EncFinales.burterOutrun(p);
        return s;
    }

    /** Jeice: as rajadas, a Crusher Ball e a fuga. */
    private static EncScript jeice() {
        EncScript s = new EncScript("jeice", d("saga_jeice"));
        Phase p = s.phase(0.55f, t("jeice")).distance(8).lift(1.0);
        intro(p, 50, 1.6, null);
        volley(p, 110, cap("deflect"), new int[]{26, 50, 74, 96}, new Key[]{Key.ATTACK, Key.DODGE, Key.ATTACK, Key.UP}, "kiblast", 1.3f, d("kiblast_shoot"));
        speedDuel(p, 90, new Key[]{Key.ATTACK, Key.LEFT, Key.ATTACK}, 0.006f, false);
        EncFinales.jeiceCrusher(p);
        return s;
    }

    /** Ginyu no corpo do Goku: forte mas sem jeito; a Troca de Corpos de novo termina num sapo. */
    private static EncScript ginyuGoku() {
        EncScript s = new EncScript("ginyu_goku", d("saga_ginyu_goku"));
        Phase p = s.phase(0.55f, t("ginyu_goku")).distance(8).lift(1.0);
        intro(p, 50, 1.6, null);
        speedDuel(p, 100, new Key[]{Key.ATTACK, Key.UP, Key.ATTACK, Key.LEFT}, 0.007f, false);
        volley(p, 90, cap("deflect"), new int[]{26, 52, 74}, new Key[]{Key.ATTACK, Key.ATTACK, Key.DODGE}, "kiblast", 0.8f, d("kiblast_shoot"));
        EncFinales.ginyuFrog(p);
        return s;
    }

    /** Capitao Ginyu: Milky Cannon, duelo de velocidade e a Troca de Corpos (desvia do raio dele). */
    private static EncScript ginyu() {
        EncScript s = new EncScript("ginyu", d("saga_ginyu"));
        Phase p = s.phase(0.50f, t("ginyu")).distance(8).lift(1.0);
        intro(p, 54, 1.6, null);
        volley(p, 120, cap("dodge"), new int[]{26, 52, 78, 100}, new Key[]{Key.DODGE, Key.DODGE, Key.ATTACK, Key.DODGE}, "kiblast", 1.4f, d("kiblast_shoot"));
        speedDuel(p, 110, new Key[]{Key.ATTACK, Key.LEFT, Key.ATTACK, Key.UP, Key.ATTACK}, 0.006f, false);

        // Troca de Corpos: ele abre os bracos e o raio vem em quem estiver na frente
        Beat b = p.beat(Kind.CINE, 36);
        b.shot(0, 0, "boss", 0.8, 1.6, 2.4, "boss", 0, 1.6, 0, 0.75f);
        face(b, 14, 0, 1.6, 5f);
        b.ev(0, BOSS).boss("charge_on").fx("boss_charge", 34).snd(d("ki_explosion_charge"), 0.8f, 1.4f);
        Beat q = p.beat(Kind.PROMPT, 60).caption(cap("dodge"));
        q.shot(0, 0, "mid", 6, 1.2, 1.2, "mid", 0, 1.5, 0, 1.0f, 4f);
        Cue c = q.cue(30, Mode.EACH, Key.UP, 4).lead(18).hurt(0.12f);
        c.tell(-6, BOSS).fx("boss_laser", 14, SELF).size(1.4f).snd(d("laserbeam"), 1f, 1.5f).boss("charge_off");
        c.onHit(0, SELF).pose("float_spread", 12).move(MoveKind.OFFSET, 0, 2.2, 0, 0.8f).fx("afterimage", 10).snd(ZANZOKEN);
        c.onHit(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        c.onMiss(0, SELF).pose("tremble", 30).fx("burst", 14).size(0.8f).impact(2).shake(3f).snd(d("ki_explosion_impact"));
        EncFinales.ginyuPoses(p);
        return s;
    }

    /** Freeza 1a forma: o rabo, a telecinese e o Death Beam. */
    private static EncScript friezaFirst() {
        EncScript s = new EncScript("frieza_first", d("saga_frieza_first"));
        Phase p = s.phase(0.50f, t("frieza_first")).distance(8).lift(1.0);
        intro(p, 54, 1.45, d("entity.frieza.s.ambient"));
        // a cauda: ele aparece colado e chicoteia
        Beat q = p.beat(Kind.PROMPT, 110).caption(cap("dodge"));
        q.shot(0, 0, "group", 0, 1.8, 5, "boss", 0, 1.2, 0, 1.0f)
                .shot(56, 10, "mid", 7, 1.0, 0.5, "mid", 0, 1.1, 0, 1.0f, 5f);
        Key[] tk = {Key.UP, Key.DODGE, Key.UP, Key.DODGE};
        for (int i = 0; i < tk.length; i++) {
            Cue c = q.cue(22 + 22 * i, Mode.TURN, tk[i], 4).lead(14).hurt(0.05f);
            c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.4, 1f).fx("afterimage", 10).snd(ZANZOKEN, 0.9f, 1.1f);
            c.tell(-3, BOSS).boss("attack:in3");
            if (tk[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.7f).fx("afterimage", 10).snd(ZANZOKEN);
                c.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            } else dodge(c, MoveKind.MIRROR);
            c.onMiss(0, SELF).pose("base.flyback", 14).fx("impact_star", 8).impact(2).shake(2f).move(MoveKind.OFFSET, 0, 0.6, 3, 0.4f).snd(d("critic_punch1"));
            c.onMiss(14, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        }
        // a telecinese: prende todos no ar, quem se solta primeiro devolve
        Beat tk2 = p.beat(Kind.CINE, 30);
        tk2.shot(0, 0, "boss", 0.7, 1.7, 2.2, "boss", 0, 1.5, 0, 0.7f);
        tk2.ev(0, BOSS).fx("telekinesis", 30).snd(d("ki_explosion_charge"), 0.7f, 1.4f);
        tk2.ev(4, ALL).pose("tremble", 26);
        Beat m = p.beat(Kind.MASH, 140).caption(cap("break_free")).tug(0.012f, 0.05f).start(0.45f).surge(60, 90);
        m.shot(0, 0, "group", 1.6, 1.2, 3, "group", 0, 1.4, 0, 0.8f, 5f);
        m.ev(0, BOSS).fx("telekinesis", 140);
        m.ev(0, ALL).pose("tremble", 140).fx("charge", 140);
        Beat w = m.onWin(30, 0.05f);
        w.ev(0, ALL).fx("aura_burst", 16).impact(2).shake(2.5f).pose("evs.rage_scream", 16);
        w.ev(0, BOSS).boss("hurt_top").shove(1f);
        Beat l = m.onLose(40, 0.08f);
        l.ev(0, ALL).fx("burst", 12).pose("base.flyback", 24).impact(2).shake(3f).move(MoveKind.OFFSET, 0, -1, 4, 0.4f).snd(d("ki_explosion_impact"));
        l.ev(26, ALL).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        volley(p, 110, cap("deflect"), new int[]{24, 46, 66, 86}, new Key[]{Key.ATTACK, Key.DODGE, Key.ATTACK, Key.ATTACK}, "deathbeam", 1f, d("laserbeam"));
        EncFinales.friezaTail(p);
        return s;
    }

    /** Freeza 3a forma: a rajada de Death Beams dos dedos, o raio pela boca e a furia. */
    private static EncScript friezaThird() {
        EncScript s = new EncScript("frieza_third", d("saga_frieza_third"));
        Phase p = s.phase(0.50f, t("frieza_third")).distance(9).lift(1.0);
        intro(p, 54, 1.7, d("entity.frieza.s.ambient"));
        volley(p, 160, cap("deflect"), new int[]{22, 40, 56, 72, 88, 104, 120, 136},
                new Key[]{Key.ATTACK, Key.DODGE, Key.ATTACK, Key.ATTACK, Key.DODGE, Key.ATTACK, Key.DODGE, Key.ATTACK}, "deathbeam", 1f, d("laserbeam"));
        volley(p, 80, cap("dodge"), new int[]{34, 62}, new Key[]{Key.UP, Key.DODGE}, "boss_laser", 1.5f, d("laserbeam"));
        EncFinales.gohanBarrage(p);
        return s;
    }

    // ================================================================== Androides e Cell

    /** Androide 19: suga a energia pela mao; o grupo fecha com o Big Bang Attack. */
    private static EncScript android19() {
        EncScript s = new EncScript("a19", d("saga_a19"));
        Phase p = s.phase(0.55f, t("a19")).distance(7).lift(1.0);
        intro(p, 50, 1.65, null);
        speedDuel(p, 100, new Key[]{Key.ATTACK, Key.LEFT, Key.ATTACK, Key.RIGHT}, 0.006f, false);
        drain(p, 180);
        volley(p, 100, cap("dodge"), new int[]{26, 52, 76}, new Key[]{Key.DODGE, Key.DODGE, Key.UP}, "boss_laser", 1.0f, d("laserbeam"));
        a19Hands(p);

        p = s.phase(0.20f, t("big_bang")).distance(9).lift(1.0);
        Beat b = p.beat(Kind.CINE, 50);
        b.shot(0, 0, "group", 1.2, 1.0, 3.0, "group", 0, 1.4, 0, 0.8f, 4f);
        eyes(b, 24, 6f);
        b.ev(0, ALL).pose("palms", 50).fx("charge", 50).snd(d("ki_charge_loop"), 0.9f, 0.9f);
        b.ev(24, ALL).fx("aura_burst", 20).shake(1.5f);
        Beat q = p.beat(Kind.PROMPT, 70).caption(cap("aim"));
        q.shot(0, 0, "group", 0.8, 1.6, 3.4, "boss", 0, 1.4, 0, 0.9f, 4f)
                .shot(34, 0, "boss", 2.4, 1.2, -3.6, "boss", 0, 1.4, 0, 1.0f);
        Cue c = together(q, 28, Key.ATTACK, 0.2f);
        c.onHit(0, SELF).pose("palms", 30).fx("kiblast", 12, BOSS).size(2.6f).snd(d("kiblast_shoot"), 1.2f, 0.6f).impact(2).shake(2f);
        c.onSync(12, BOSS).fx("burst", 20).size(2.6f).impact(3).shake(5f).boss("knocked_out").snd(d("ki_explosion_impact"), 1.4f, 0.6f);
        c.onSync(20, BOSS).fx("sky_explosion", 30).size(1.8f);
        c.onPartial(12, BOSS).fx("burst", 14).size(1.6f).impact(2).boss("hurt_down");
        c.onMiss(0, SELF).pose("hit_recoil", 10);
        q.ev(64, ALL).pose("base.fly_idle", 10);
        return s;
    }

    /**
     * O Super Vegeta e o 19 (Dragon Ball Z 130 / Kai 61): o androide agarra os bracos dele para sugar a energia, o
     * Vegeta puxa e as maos do 19 saem pelos pulsos, ainda presas nos bracos dele. O 19 olha os tocos com medo.
     */
    private static void a19Hands(Phase p) {
        Beat b = p.beat(Kind.CINE, 34);
        b.shot(0, 0, "mid", 4.2, 1.2, 1.0, "mid", 0, 1.4, 0, 0.9f, 4f)
                .shot(16, 0, "p0", -0.6, 1.5, 1.4, "boss", 0, 1.3, 0, 0.6f, -5f);
        b.ev(0, BOSS).fx("afterimage", 10).snd(ZANZOKEN, 1f, 0.8f).moveTo(0, 0, 0, -1.0, 1f);
        b.ev(8, BOSS).boss("attack:dmz").fx("grab", 54, 0);
        b.ev(10, BOSS).fx("boss_charge", 60).boss("charge_on").snd(d("ki_charge_loop"), 0.7f, 0.6f);
        b.ev(12, 0).pose("clench", 60);
        b.ev(12, OTHERS).pose("dbz_guard", 34).n(2, 4);

        Beat q = p.beat(Kind.PROMPT, 64).caption(cap("break_free"));
        q.shot(0, 0, "boss", 0.7, 1.5, 1.6, "p0", 0, 1.3, 0, 0.6f, 5f)
                .shot(34, 0, "mid", 3.8, 0.8, 0.4, "mid", 0, 1.4, 0, 0.95f, -8f);
        Cue c = together(q, 26, Key.ATTACK, 0.08f);
        c.onHit(0, SELF).pose("arms_wide", 20).fx("aura_burst", 14).snd(d("aura_start"), 1f, 1.3f);
        c.onSync(2, BOSS).fx("lose_hand_r", 4).impact(3).shake(3.5f).boss("charge_off").snd(d("critic_punch2"), 1.2f, 0.6f);
        c.onSync(2, BOSS).fx("lose_hand_l", 4).snd(d("block3"), 1f, 0.5f);
        c.onSync(3, BOSS).boss("attack:rx_stagger").move(MoveKind.ABS, 0, p.lift, 2.0, 0.4f);
        c.onPartial(2, BOSS).fx("lose_hand_r", 4).impact(2).shake(2.5f).boss("charge_off").snd(d("critic_punch1"), 1f, 0.7f);
        c.onPartial(3, BOSS).boss("attack:rx_stagger").move(MoveKind.ABS, 0, p.lift, 1.6, 0.4f);
        c.onMiss(0, SELF).pose("tremble", 20).hurt(0.06f).fx("burst", 8).size(0.5f).impact(1);
        c.onMiss(0, BOSS).boss("charge_off");
        c.onMiss(10, BOSS).move(MoveKind.ABS, 0, p.lift, 0, 0.4f);
        // o 19 encara os tocos e recua: o androide sente medo
        q.ev(40, BOSS).boss("attack:rx_block_push").move(MoveKind.ABS, 0, p.lift, 3.0, 0.3f);
        q.ev(56, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f).pose("dbz_guard", 8);
    }

    /** Cell Imperfeito: o ferrao do rabo sugando, o Taiyoken e o Kamehameha copiado. */
    private static EncScript cellImperfect() {
        EncScript s = new EncScript("cell_imperfect", d("saga_cell_imperfect"));
        Phase p = s.phase(0.60f, t("cell_imperfect")).distance(8).lift(1.0);
        intro(p, 56, 1.75, null);
        drain(p, 180);
        // Taiyoken: um clarao cega todo mundo; ele vem no meio da luz
        Beat fl = p.beat(Kind.CINE, 24);
        fl.shot(0, 0, "boss", 0.6, 1.8, 2.0, "boss", 0, 1.8, 0, 0.6f);
        fl.ev(0, BOSS).fx("aura_burst", 20).size(2.4f).impact(3).shake(2f).snd(d("aura_start"), 1.2f, 1.8f);
        fl.ev(4, ALL).pose("head_pain", 20);
        blindHits(p, 100, new Key[]{Key.ATTACK, Key.DODGE, Key.ATTACK, Key.DODGE}, 10, 0.05f);
        EncFinales.cellSolarFlare(p);

        p = s.phase(0.25f, t("cell_kame")).distance(12).lift(2.0);
        beamDuel(p, Style.KAME, 240, 0.011f, false, 0.18f, 1.75);
        return s;
    }

    /** Cell Semi-Perfeito: o Super Vegeta e o Final Flash, que ele aguenta de peito aberto. */
    private static EncScript cellSemiPerfect() {
        EncScript s = new EncScript("cell_semiperfect", d("saga_cell_semiperfect"));
        Phase p = s.phase(0.55f, t("cell_semiperfect")).distance(8).lift(1.0);
        intro(p, 54, 1.8, null);
        speedDuel(p, 150, new Key[]{Key.ATTACK, Key.ATTACK, Key.UP, Key.ATTACK, Key.DOWN, Key.ATTACK, Key.ATTACK}, 0.006f, true);
        rage(p, false, 1);

        // Final Flash: bracos abertos, carga longa, ele de bracos abertos esperando
        p = s.phase(0.25f, t("final_flash")).distance(16).lift(2.0);
        Beat b = p.beat(Kind.CINE, 90);
        b.shot(0, 0, "group", 0.6, 0.8, 3.2, "group", 0, 1.6, 0, 0.85f, 4f);
        face(b, 30, 0, 1.8, -4f);
        b.shot(50, 0, "p0", 0.25, 1.6, -0.9, "p0", 0, 1.4, 0, 0.55f, 6f);
        b.shot(68, 10, "mid", 16, 1.0, 0, "mid", 0, 1.8, 0, 1.05f);
        b.ev(0, ALL).pose("ki.finalflash_cast", 90).fx("charge", 90).snd(d("ki_charge_loop"), 1f, 0.8f);
        b.ev(30, BOSS).boss("charge_on").fx("boss_charge", 50);
        b.ev(70, ALL).fx("rage", 20).shake(2f);
        Beat m = p.beat(Kind.MASH, 200).caption(cap("mash")).tug(0.010f, 0.045f).start(0.45f).surge(70, 104).surge(140, 170);
        m.shot(0, 0, "mid", 16, 1.2, 0, "mid", 0, 1.8, 0, 1.05f)
                .shot(80, 20, "boss", -1.6, 1.8, -3, "mid", 0, 1.8, 0, 0.9f, -4f)
                .shot(150, 20, "group", 1.0, 0.6, 3.4, "mid", 0, 2.2, 0, 0.85f, 6f);
        m.ev(0, ALL).pose("ki.finalflash_fire", 200).impact(3).shake(3f).snd(d("ki_kame_fire"), 1.3f, 0.7f);
        m.ev(0, BOSS).fx("clash", 200).size(1.2f).boss("charge_off");
        Beat win = m.onWin(80, 0.2f);
        win.shot(0, 0, "group", 1.0, 0.8, 3.0, "boss", 0, 1.6, 0, 0.9f, 5f);
        face(win, 12, 4, 1.8, -5f);
        win.shot(36, 16, "mid", 0, 9, 22, "boss", 0, 1, 0, 1.15f);
        win.ev(0, BOSS).fx("beam_win", 60).size(1.6f).impact(3).shake(5f).boss("knocked_out").snd(d("ki_explosion_impact"), 1.4f, 0.6f).shove(3f);
        win.ev(40, BOSS).fx("sky_explosion", 34).size(2.4f).impact(3).shake(4f);
        win.ev(66, ALL).pose("base.fly_idle", 14);
        Beat lose = m.onLose(50, 0.14f);
        lose.shot(0, 0, "group", 3, 2, 6, "group", 0, 1.2, 0, 1.1f);
        lose.ev(0, BOSS).fx("beam_lose", 30);
        lose.ev(0, ALL).pose("base.flyback", 30).impact(2).shake(3.5f).move(MoveKind.OFFSET, 0, 1, 6, 0.35f).snd(d("ki_explosion_impact"));
        lose.ev(34, ALL).move(MoveKind.LANE, 0, 0, 0, 0.2f).pose("base.fly_idle", 14);
        return s;
    }

    // ================================================================== Boo

    /** Dabura: o cuspe que petrifica, a espada e o fogo do inferno. */
    private static EncScript dabura() {
        EncScript s = new EncScript("dabura", d("saga_dabura"));
        Phase p = s.phase(0.50f, t("dabura")).distance(8).lift(1.0);
        intro(p, 54, 1.75, null);
        // o cuspe: quem nao desvia vira pedra um instante
        Beat q = p.beat(Kind.PROMPT, 110).caption(cap("dodge"));
        q.shot(0, 0, "boss", 0.75, 2.2, -1.5, "group", 0, 1.0, 0, 0.85f, 3f)
                .shot(56, 10, "mid", 7.5, 1.4, 0.8, "mid", 0, 1.4, 0, 1.0f, 5f);
        int[] st = {26, 54, 82};
        for (int i = 0; i < st.length; i++) {
            Cue c = q.cue(st[i], Mode.EACH, Key.DODGE, 5).lead(18).hurt(0.05f);
            c.tell(-12, BOSS).fx("kiblast", 12, SELF).size(0.45f).snd(d("kiblast_shoot"), 0.6f, 1.6f).boss("attack");
            dodge(c, MoveKind.MIRROR);
            c.onMiss(0, SELF).pose("tremble", 30).fx("burst", 8).size(0.4f).impact(1).shake(1f).snd(d("block3"), 1f, 0.5f);
        }
        // a espada: cortes que vem colados
        Beat sw = p.beat(Kind.PROMPT, 110).caption(cap("dodge"));
        sw.shot(0, 0, "mid", 5, 1.4, 1.2, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(56, 10, "boss", -1.2, 1.6, -1.8, "group", 0, 1.3, 0, 0.95f, -4f);
        Key[] sk = {Key.DODGE, Key.UP, Key.ATTACK, Key.DODGE};
        for (int i = 0; i < sk.length; i++) {
            Cue c = sw.cue(20 + 22 * i, Mode.TURN, sk[i], 4).lead(14).hurt(0.06f);
            c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.4, 1f).fx("afterimage", 10).snd(ZANZOKEN, 0.9f, 0.9f);
            c.tell(-3, BOSS).boss("attack:in3");
            if (sk[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.7f).fx("afterimage", 10).snd(ZANZOKEN);
                c.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            } else if (sk[i] == Key.ATTACK) {
                c.onHit(0, SELF).pose("dbz_cross_block", 10).fx("deflect_spark", 8).snd(d("parry"));
            } else dodge(c, MoveKind.MIRROR);
            c.onMiss(0, SELF).pose("hit_recoil", 12).fx("cut", 8).impact(1).shake(1.5f).snd(d("critic_punch1"));
        }
        volley(p, 80, cap("dodge"), new int[]{32, 60}, new Key[]{Key.UP, Key.DODGE}, "boss_laser", 1.6f, d("laserbeam"));
        EncFinales.daburaSword(p);
        return s;
    }

    /** Majin Boo (gordo): os socos afundam e voltam, o raio de doce e a esfera no fim. */
    private static EncScript fatBuu() {
        EncScript s = new EncScript("buu_fat", d("saga_buufat"));
        Phase p = s.phase(0.60f, t("buu_fat")).distance(8).lift(0.5);
        Beat b = intro(p, 50, 1.4, null);
        b.ev(20, BOSS).fx("rage", 20);
        // os socos afundam no corpo de borracha e voltam
        Beat q = p.beat(Kind.PROMPT, 90).caption(cap("combo"));
        q.shot(0, 0, "mid", 3.6, 1.3, 0.8, "boss", 0, 1.2, 0, 0.85f, 4f);
        for (int i = 0; i < 4; i++) {
            Cue c = q.cue(14 + 16 * i, Mode.TURN, i % 2 == 0 ? Key.ATTACK : Key.JUMP, 4).lead(12).dmg(0.003f).hurt(0.04f);
            c.onHit(0, SELF).pose(COMBO[i].pose(), 9).move(MoveKind.CLOSE, COMBO[i].reach(), 0, 0, 0.85f);
            c.onHit(COMBO[i].contact(), BOSS).fx("deflect_spark", 7).impact(1).shake(0.8f).snd(PUNCH[i], 1f, 0.7f).boss(HURTS[i]);
            c.onHit(COMBO[i].contact() + 3, SELF).pose("base.flyback", 10).move(MoveKind.OFFSET, 0, 0.3, 2.0, 0.5f);
            c.onMiss(0, SELF).pose("hit_recoil", 10).impact(1);
        }
        volley(p, 110, cap("dodge"), new int[]{26, 54, 82}, new Key[]{Key.DODGE, Key.UP, Key.DODGE}, "boss_laser", 1.0f, d("laserbeam"));
        speedDuel(p, 100, new Key[]{Key.ATTACK, Key.DOWN, Key.ATTACK, Key.LEFT}, 0.006f, true);
        EncFinales.buuRubber(p);

        // a Explosao Final: o grupo explode junto com ele, ele vira pedacos e se refaz
        p = s.phase(0.40f, t("final_explosion")).distance(7).lift(0.5).story();
        EncFinales.buuFinalExplosion(p);

        p = s.phase(0.20f, t("buu_ball")).distance(12).lift(1.5);
        ballDuel(p, 1.0f, false);
        return s;
    }

    // ================================================================== Super

    /** Freeza Dourado: a janela de transformacao, os Kienzans, a velocidade e a Esfera da Morte. */
    private static EncScript goldenFrieza() {
        EncScript s = new EncScript("golden_frieza", spk("saga_rof_golden_frieza"));
        Phase p = s.phase(0.60f, t("golden_frieza")).distance(8).lift(1.5);
        Beat b = intro(p, 60, 1.5, null);
        b.ev(10, BOSS).fx("aura_burst", 30).size(1.8f).impact(2).shake(2.5f);
        transformWindow(p, 160);
        volley(p, 130, cap("dodge"), new int[]{30, 60, 88, 112}, new Key[]{Key.DODGE, Key.UP, Key.DODGE, Key.ATTACK}, "kienzan", 1.1f, d("ki_disk_fire"));
        speedDuel(p, 150, new Key[]{Key.ATTACK, Key.LEFT, Key.UP, Key.ATTACK, Key.RIGHT, Key.ATTACK, Key.DOWN}, 0.006f, true);
        EncFinales.friezaBetrayal(p);

        p = s.phase(0.20f, t("death_ball")).distance(12).lift(2.0);
        ballDuel(p, 1.2f, true);
        return s;
    }

    /** Hit: o salto no tempo (os golpes chegam do nada) e o soco do Kaioken Azul. */
    private static EncScript hit() {
        EncScript s = new EncScript("hit", spk("saga_hit"));
        Phase p = s.phase(0.55f, t("hit")).distance(7).lift(1.0);
        Beat b = intro(p, 50, 1.65, null);
        b.ev(20, BOSS).boss("charge_off");
        blindHits(p, 130, new Key[]{Key.ATTACK, Key.DODGE, Key.ATTACK, Key.ATTACK, Key.DODGE, Key.ATTACK, Key.DODGE}, 9, 0.05f);
        // a mao no bolso e o golpe fatal nos pontos vitais: um so, todos juntos
        Beat q = p.beat(Kind.PROMPT, 70).caption(cap("counter"));
        q.shot(0, 0, "boss", 0.4, 1.6, 1.3, "boss", 0, 1.6, 0, 0.5f, -5f)
                .shot(28, 0, "mid", 4.5, 1.0, 1.0, "mid", 0, 1.4, 0, 0.95f, 6f);
        Cue c = together(q, 30, Key.ATTACK, 0.08f);
        c.tell(-12, BOSS).moveTo(0, 0, 0, -1.3, 1f);
        c.onHit(0, SELF).pose("dbz_dash_punch", 16).fx("afterimage", 8);
        c.onHit(1, SELF).fx("rage", 16);
        c.onSync(5, BOSS).fx("impact_star", 14).size(2.2f).impact(3).shake(5f).boss("hurt_top").shove(3f).snd(d("critic_punch2"), 1.3f, 0.7f);
        c.onSync(6, BOSS).fx("shockwave", 18).size(1.4f);
        c.onPartial(5, BOSS).fx("impact_star", 10).size(1.4f).impact(2).boss("hurt_left").shove(1.5f);
        c.onMiss(0, SELF).pose("hit_recoil", 16).fx("burst", 8).size(0.5f).impact(2).shake(3f).snd(d("critic_punch2"));
        q.ev(60, ALL).move(MoveKind.LANE, 0, 0, 0, 0.3f);
        speedDuel(p, 110, new Key[]{Key.ATTACK, Key.ATTACK, Key.LEFT, Key.ATTACK, Key.RIGHT}, 0.006f, true);
        EncFinales.hitDeathBlow(p);
        return s;
    }

    /** Goku Black (Rose): a foice de ki e o Kamehameha negro. */
    private static EncScript blackRose() {
        EncScript s = new EncScript("black_rose", spk("saga_goku_black_rose"));
        Phase p = s.phase(0.60f, t("black_rose")).distance(8).lift(1.5);
        intro(p, 56, 1.6, null);
        Beat q = p.beat(Kind.PROMPT, 120).caption(cap("dodge"));
        q.shot(0, 0, "mid", 5, 1.4, 1.2, "mid", 0, 1.4, 0, 0.95f, 4f)
                .shot(60, 10, "boss", -1.2, 1.6, -1.8, "group", 0, 1.3, 0, 0.95f, -4f);
        Key[] sk = {Key.DODGE, Key.ATTACK, Key.UP, Key.DODGE, Key.ATTACK};
        for (int i = 0; i < sk.length; i++) {
            Cue c = q.cue(18 + 20 * i, Mode.TURN, sk[i], 4).lead(14).hurt(0.06f);
            c.tell(-10, BOSS).moveTo(SELF, 0, 0, -1.4, 1f).fx("afterimage", 10).snd(ZANZOKEN, 0.9f, 1f);
            c.tell(-3, BOSS).boss("attack:in3");
            if (sk[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.7f).fx("afterimage", 10).snd(ZANZOKEN);
                c.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            } else if (sk[i] == Key.ATTACK) {
                c.onHit(0, SELF).pose("dbz_cross_block", 10).fx("deflect_spark", 8).snd(d("parry"));
            } else dodge(c, MoveKind.MIRROR);
            c.onMiss(0, SELF).pose("hit_recoil", 12).fx("cut", 9).impact(2).shake(2f).snd(d("critic_punch1"));
        }
        speedDuel(p, 120, new Key[]{Key.ATTACK, Key.UP, Key.ATTACK, Key.DOWN, Key.ATTACK}, 0.006f, true);
        EncFinales.blackScythe(p);

        p = s.phase(0.25f, t("black_kame")).distance(12).lift(2.0);
        beamDuel(p, Style.KAME, 240, 0.011f, false, 0.2f, 1.6);
        return s;
    }

    /** Zamasu Fundido: as laminas de luz, a Ira Divina e o Kamehameha final. */
    private static EncScript zamasuFused() {
        EncScript s = new EncScript("zamasu_fused", spk("saga_zamasu_fused"));
        Phase p = s.phase(0.60f, t("zamasu")).distance(9).lift(2.0);
        intro(p, 60, 1.65, null);
        Beat rain = volley(p, 150, cap("dodge"), new int[]{24, 46, 66, 86, 104, 122}, new Key[]{Key.DODGE, Key.UP, Key.DODGE, Key.DODGE, Key.UP, Key.DODGE}, "ki_rain", 1.0f, d("kiblast_shoot"));
        rain.ev(0, BOSS).fx("boss_charge", 140).size(1.4f);
        volley(p, 100, cap("deflect"), new int[]{30, 56, 80}, new Key[]{Key.ATTACK, Key.ATTACK, Key.DODGE}, "boss_laser", 1.2f, d("laserbeam"));
        EncFinales.zamasuImmortal(p);

        p = s.phase(0.20f, t("final_kame")).distance(13).lift(2.5);
        transformWindow(p, 140);
        beamDuel(p, Style.KAME, 280, 0.011f, true, 0f, 1.65);
        return s;
    }

    /** Jiren: o olhar que bate sem se mexer, o Power Impact e o Instinto Superior. */
    private static EncScript jiren() {
        EncScript s = new EncScript("jiren", spk("saga_jiren_fp"));
        Phase p = s.phase(0.60f, t("jiren")).distance(8).lift(1.5);
        intro(p, 60, 1.75, null);
        // o olhar: o impacto chega sem ele mexer um dedo
        Beat q = p.beat(Kind.PROMPT, 110).caption(cap("instinct"));
        q.shot(0, 0, "boss", 0.4, 1.8, 1.3, "boss", 0, 1.8, 0, 0.5f, -4f)
                .shot(40, 10, "group", 0.4, 1.6, 3.6, "group", 0, 1.4, 0, 0.9f, 3f);
        Key[] gk = {Key.DODGE, Key.ATTACK, Key.DODGE, Key.UP, Key.ATTACK};
        for (int i = 0; i < gk.length; i++) {
            Cue c = q.cue(18 + 18 * i, Mode.TURN, gk[i], 3).lead(10).hurt(0.06f);
            c.tell(-2, BOSS).shake(0.6f);
            if (gk[i] == Key.ATTACK) c.onHit(0, SELF).pose("dbz_cross_block", 10).fx("shockwave", 10).size(0.8f).snd(d("block2"));
            else if (gk[i] == Key.UP) {
                c.onHit(0, SELF).pose("float_spread", 10).move(MoveKind.OFFSET, 0, 1.8, 0, 0.7f).fx("afterimage", 10).snd(ZANZOKEN);
                c.onHit(12, SELF).move(MoveKind.LANE, 0, 0, 0, 0.3f);
            } else {
                dodge(c, MoveKind.HOP);
                c.onHit(10, SELF).move(MoveKind.LANE, 0, 0, 0, 0.4f);
            }
            c.onMiss(0, SELF).pose("base.flyback", 16).fx("impact_star", 10).size(1.4f).impact(2).shake(3f).move(MoveKind.OFFSET, 0, 0.6, 4, 0.45f).snd(d("critic_punch2"));
            c.onMiss(16, SELF).move(MoveKind.LANE, 0, 0, 0, 0.25f);
        }
        speedDuel(p, 140, new Key[]{Key.ATTACK, Key.ATTACK, Key.LEFT, Key.ATTACK, Key.RIGHT, Key.ATTACK}, 0.005f, true);
        p = s.phase(0.35f, t("power_impact")).distance(12).lift(2.0);
        ballDuel(p, 1.1f, false);

        // Instinto Superior: tudo vem ao mesmo tempo e o corpo desvia sozinho; depois o contra-ataque
        p = s.phase(0.15f, t("ultra_instinct")).distance(8).lift(1.5);
        Beat b = p.beat(Kind.CINE, 50);
        eyes(b, 0, -5f);
        b.shot(20, 10, "group", 2.6, 1.0, 3.2, "group", 0, 1.4, 0, 0.85f, 4f);
        b.ev(0, ALL).fx("aura_burst", 40).size(1.4f).snd(d("transform_on"), 1f, 1.2f).shake(1.5f);
        b.ev(20, ALL).pose("calm", 30);
        blindHits(p, 150, new Key[]{Key.DODGE, Key.DODGE, Key.ATTACK, Key.DODGE, Key.UP, Key.DODGE, Key.ATTACK, Key.DODGE}, 11, 0.06f);
        rage(p, false, 2);
        beamDuel(p, Style.KAME, 220, 0.011f, true, 0f, 1.75);
        return s;
    }

    /** Broly: o agarrao com giro, o Eraser Cannon, o rugido e o Gogeta. */
    private static EncScript broly() {
        EncScript s = new EncScript("broly", spk("saga_super_broly_lssj"));
        Phase p = s.phase(0.60f, t("broly")).distance(9).lift(1.0);
        Beat b = intro(p, 60, 1.9, null);
        b.ev(20, BOSS).fx("rage", 30).shake(3f);
        b.ev(21, BOSS).fx("shockwave", 20).size(1.6f);
        grabThrow(p, 1.5, 3.0);
        volley(p, 110, cap("dodge"), new int[]{26, 52, 78}, new Key[]{Key.DODGE, Key.UP, Key.DODGE}, "kiblast", 1.8f, d("kiblast_shoot"));
        speedDuel(p, 110, new Key[]{Key.ATTACK, Key.ATTACK, Key.DOWN, Key.ATTACK, Key.ATTACK}, 0.005f, true);
        EncFinales.brolyEraser(p);

        p = s.phase(0.20f, t("gogeta")).distance(12).lift(2.0);
        transformWindow(p, 140);
        rage(p, false, 3);
        beamDuel(p, Style.KAME, 240, 0.011f, false, 0.25f, 1.9);
        return s;
    }

    /** Moro: suga a energia de todos, chuva de meteoros e o Instinto Superior no fim. */
    private static EncScript moro() {
        EncScript s = new EncScript("moro", ours("saga_moro_full"));
        Phase p = s.phase(0.60f, t("moro")).distance(9).lift(1.5);
        intro(p, 60, 1.75, null);
        drain(p, 200);
        Beat rain = volley(p, 140, cap("dodge"), new int[]{24, 46, 68, 90, 110}, new Key[]{Key.DODGE, Key.UP, Key.DODGE, Key.DODGE, Key.UP}, "ki_rain", 1.4f, d("ki_explosion_charge"));
        rain.ev(0, BOSS).fx("boss_charge", 130).size(1.2f);
        EncFinales.moroPlanet(p);

        p = s.phase(0.20f, t("moro_final")).distance(10).lift(2.0);
        Beat b = p.beat(Kind.CINE, 44);
        eyes(b, 0, -5f);
        b.shot(22, 10, "group", 2.6, 1.0, 3.2, "group", 0, 1.4, 0, 0.85f, 4f);
        b.ev(0, ALL).fx("aura_burst", 40).size(1.4f).snd(d("transform_on"), 1f, 1.2f);
        blindHits(p, 120, new Key[]{Key.DODGE, Key.ATTACK, Key.DODGE, Key.UP, Key.ATTACK, Key.DODGE}, 11, 0.05f);
        beamDuel(p, Style.KAME, 240, 0.011f, true, 0f, 1.75);
        return s;
    }

    /**
     * Gas: a velocidade que nao da para ver, o agarrao, o tiro de precisao do olho cereal e o Ultra Ego do
     * Vegeta (aguenta apanhando para crescer).
     */
    private static EncScript gas() {
        EncScript s = new EncScript("gas", ours("saga_gas_berserk"));
        Phase p = s.phase(0.60f, t("gas")).distance(9).lift(1.5);
        Beat b = intro(p, 60, 1.9, null);
        b.ev(24, BOSS).fx("rage", 30).shake(2.5f);
        blindHits(p, 130, new Key[]{Key.DODGE, Key.ATTACK, Key.DODGE, Key.ATTACK, Key.DODGE, Key.ATTACK, Key.ATTACK}, 9, 0.06f);
        grabThrow(p, 1.4, 2.5);
        // o tiro de precisao: o olho trava no ponto vital e e um aperto so, na hora exata
        Beat a = p.beat(Kind.CINE, 30);
        eyes(a, 0, 4f);
        a.ev(0, ALL).pose("point", 30).fx("finger_glow", 30).snd(d("lockon"), 1f, 1f);
        Beat q = p.beat(Kind.PROMPT, 50).caption(cap("aim"));
        q.shot(0, 0, "group", 0.4, 1.7, 2.6, "boss", 0, 1.6, 0, 0.6f, 2f);
        Cue c = q.cue(24, Mode.ALL, Key.ATTACK, 3).lead(18).syncDmg(0.10f).hurt(0.04f);
        c.onHit(0, SELF).pose("point", 20).fx("deathbeam", 6, BOSS).size(0.8f).snd(d("laserbeam"), 1f, 1.8f);
        c.onSync(4, BOSS).fx("impact_star", 14).size(2f).impact(3).shake(4f).boss("hurt_down").snd(d("critic_punch2"), 1.2f, 1.2f);
        c.onPartial(4, BOSS).fx("impact_star", 9).size(1.2f).impact(2).boss("hurt_left");
        c.onMiss(0, SELF).pose("hit_recoil", 10);
        EncFinales.gasEndure(p);

        // Ultra Ego: cada golpe que toma deixa mais forte - segurar apanhando, e devolver tudo
        p = s.phase(0.20f, t("ultra_ego")).distance(8).lift(1.5);
        Beat e = p.beat(Kind.CINE, 40);
        e.shot(0, 0, "group", 1.4, 1.0, 3.0, "group", 0, 1.4, 0, 0.85f, 4f);
        eyes(e, 20, -6f);
        e.ev(0, ALL).fx("aura_burst", 40).size(1.4f).snd(d("transform_on"), 1f, 0.8f).shake(2f);
        Beat m = p.beat(Kind.MASH, 200).caption(cap("endure")).tug(0.012f, 0.045f).start(0.4f).surge(50, 90).surge(120, 160);
        m.shot(0, 0, "mid", 4, 1.2, 1.2, "mid", 0, 1.4, 0, 0.95f, 5f)
                .shot(100, 16, "boss", -1.4, 1.6, -1.6, "group", 0, 1.3, 0, 0.9f, -5f);
        m.ev(0, BOSS).moveTo(0, 0, 0, -1.3, 0.6f);
        for (int k = 0; k < 8; k++) {
            m.ev(10 + k * 22, BOSS).boss("attack:in2");
            m.ev(12 + k * 22, BOSS).fx("impact_star", 7).size(1.1f).shake(1.4f).snd(PUNCH[k % PUNCH.length], 1f, 0.8f);
            m.ev(13 + k * 22, ALL).pose("hit_recoil", 8);
        }
        m.ev(0, ALL).fx("rage", 200);
        Beat win = m.onWin(70, 0.08f);
        win.shot(0, 0, "mid", 4.5, 1.0, 1.0, "boss", 0, 1.4, 0, 0.9f, 6f);
        face(win, 20, 0, 1.9, -5f);
        win.ev(0, ALL).pose("dbz_gut_punch", 20).fx("aura_burst", 20).size(1.6f).impact(3).shake(5f).snd(d("critic_punch2"), 1.3f, 0.6f);
        win.ev(4, BOSS).fx("impact_star", 16).size(2.4f).boss("knocked_out").shove(3.5f);
        win.ev(5, BOSS).fx("shockwave", 20).size(1.6f);
        win.ev(50, ALL).pose("base.fly_idle", 18);
        Beat lose = m.onLose(50, 0.12f);
        lose.ev(0, ALL).pose("base.flyback", 30).impact(3).shake(4f).move(MoveKind.OFFSET, 0, 1, 6, 0.35f).snd(d("knockback_character"));
        lose.ev(34, ALL).move(MoveKind.LANE, 0, 0, 0, 0.2f).pose("base.fly_idle", 14);
        rage(p, false, 1);
        return s;
    }

    /** Granolah: tiros de longe com o olho cereal, a velocidade e o raio contra o Kamehameha. */
    private static EncScript granolah() {
        EncScript s = new EncScript("granolah", ours("saga_granolah"));
        Phase p = s.phase(0.60f, t("granolah")).distance(14).lift(1.5);
        intro(p, 56, 1.65, null);
        volley(p, 150, cap("dodge"), new int[]{24, 46, 66, 86, 106, 126}, new Key[]{Key.DODGE, Key.DODGE, Key.UP, Key.DODGE, Key.ATTACK, Key.DODGE}, "kiblast", 0.7f, d("kiblast_shoot"));
        closeIn(p, 22);
        speedDuel(p, 130, new Key[]{Key.ATTACK, Key.LEFT, Key.ATTACK, Key.UP, Key.ATTACK, Key.RIGHT}, 0.006f, true);
        EncFinales.granolahSniper(p);

        p = s.phase(0.25f, t("granolah_beam")).distance(12).lift(2.0);
        beamDuel(p, Style.KAME, 240, 0.011f, false, 0.2f, 1.65);
        return s;
    }

    /** Gamma 2: os tiros como pistola, o duelo no ar e o Gamma Burst Flash. */
    private static EncScript gamma2() {
        EncScript s = new EncScript("gamma2", spk("saga_super_gamma2"));
        Phase p = s.phase(0.55f, t("gamma")).distance(10).lift(2.0);
        intro(p, 54, 1.75, null);
        volley(p, 130, cap("deflect"), new int[]{24, 46, 66, 86, 106}, new Key[]{Key.ATTACK, Key.DODGE, Key.ATTACK, Key.UP, Key.ATTACK}, "boss_laser", 0.8f, d("laserbeam"));
        speedDuel(p, 130, new Key[]{Key.ATTACK, Key.UP, Key.ATTACK, Key.DOWN, Key.LEFT, Key.ATTACK}, 0.006f, true);
        EncFinales.gammaHero(p);

        p = s.phase(0.20f, t("gamma_flash")).distance(12).lift(2.0);
        beamDuel(p, Style.KAME, 220, 0.011f, true, 0f, 1.75);
        return s;
    }

    /** Cell Max: o gigante pisando, o raio pela boca, o Piccolo laranja segurando e o Makankosappo do Gohan Beast. */
    private static EncScript cellMax() {
        EncScript s = new EncScript("cell_max", spk("saga_super_cell_max"));
        Phase p = s.phase(0.60f, t("cell_max")).distance(16).lift(0);
        Beat b = p.beat(Kind.CINE, 60);
        b.shot(0, 0, "group", 0, 0.2, 4, "boss", 0, 3, 0, 1.15f, 4f)
                .shot(24, 0, "boss", 0.6, 3.4, 3.2, "boss", 0, 3.4, 0, 0.7f, -4f)
                .shot(42, 8, "mid", 14, 2, 2, "boss", 0, 2, 0, 1.15f);
        b.ev(0, BOSS).boss("attack:bx_roar").shake(3f).snd(d("ki_explosion_charge"), 1f, 0.3f);
        b.ev(24, BOSS).fx("rage", 30).shake(2.5f);
        b.ev(42, ALL).pose("dbz_guard", 18);
        stomps(p, 150, new int[]{24, 50, 76, 102, 128}, "bx_stomp", 8);
        volley(p, 110, cap("dodge"), new int[]{30, 60, 90}, new Key[]{Key.DODGE, Key.UP, Key.DODGE}, "boss_laser", 2.6f, d("laserbeam"));
        EncFinales.cellMaxHold(p);

        p = s.phase(0.20f, t("cell_max_final")).distance(14).lift(0);
        makankosappo(p, true, true, 3.4);
        return s;
    }
}
