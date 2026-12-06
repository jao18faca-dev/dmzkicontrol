package com.dmzkicontrol.encounter;

/**
 * Como cada chefe luta no anime: os golpes dele (no cliente, quando o roteiro pede um ataque) e os lances que
 * entram entre as teclas (no servidor, em {@link EncScripts}). Antes todo chefe trocava socos de boxe, ate o
 * Oozaru. Chave: o caminho do id da entidade (ex. "saga_frieza_first"), igual nos dois lados.
 */
public final class BossStyle {
    /** Lances entre as teclas. */
    public enum Piece {
        // do grupo (Goku e cia.)
        FLIP_KICK(32), DROPKICK(18), SPIN_HEEL(20), SPIN_BACKFIST(22), CLASH(16), VOLLEY_BACK(18),
        // do chefe
        TAIL_WHIP(30), DEATH_BEAM(24), TELEKINESIS(26), FINGER_SHOTS(24), BLAST(18), AFTERIMAGE_BLAST(24),
        STOMP(28), SWAT(28), MOUTH_BEAM(28), ROAR(30), BARRIER(30), TWO_FINGERS(24), DOUBLE_ARMS(24),
        BLADE(26), SPIT(18), HERO_POSE(24), FINGER_STOP(26), GLARE(24), RUBBER(24), ABSORB(20), TIME_SKIP(22);

        public final int len;

        Piece(int len) {
            this.len = len;
        }
    }

    public final boolean giant;
    /** Golpes de perto do chefe (clipes bx_/mc_): o roteiro pede "attack:inN" e sai um destes. */
    public final String[] melee;
    /** Gesto ao atirar ki (null = direto de mocap). */
    public final String shot;
    /** Rajada dele nos lances (deathbeam fino ou esfera). */
    public final String beam;
    public final Piece[] close, far;

    private BossStyle(boolean giant, String[] melee, String shot, String beam, Piece[] close, Piece[] far) {
        this.giant = giant;
        this.melee = melee;
        this.shot = shot;
        this.beam = beam;
        this.close = close;
        this.far = far;
    }

    private static Piece[] p(Piece... ps) {
        return ps;
    }

    private static String[] m(String... s) {
        return s;
    }

    private static final String[] FIGHTER = m("mc_front_kick_l", "mc_roundhouse2", "mc_uppercut2", "mc_cross", "mc_roundhouse_l", "mc_hook", "mc_uppercut_l2",
            "mc_jab2", "mc_roundhouse");
    static final BossStyle DEFAULT = new BossStyle(false, FIGHTER, null, "kiblast",
            p(Piece.FLIP_KICK, Piece.DROPKICK, Piece.SPIN_HEEL, Piece.CLASH, Piece.SPIN_BACKFIST),
            p(Piece.BLAST, Piece.VOLLEY_BACK, Piece.AFTERIMAGE_BLAST));

    /**
     * O gesto do chefe na abertura (null = so a aura do DMZ): o dedo balancando do Freeza e do Bills, a cauda do
     * Cell, a pose do Ginyu e do Gamma, os dois dedos do Nappa, o olhar do Jiren e do Hit, o rugido do Broly.
     */
    public static String intro(String entityId) {
        if (entityId == null) return null;
        String id = entityId.substring(entityId.indexOf(':') + 1);
        if (id.contains("ozaru") || id.contains("cell_max")) return null;
        if (id.contains("frieza") || id.contains("freeza") || id.contains("beerus")) return "bx_finger_stop";
        if (id.contains("cell_imperfect") || id.contains("cell_semi")) return "bx_tail_whip";
        // as poses das Forcas Especiais Ginyu
        if (id.contains("ginyu") || id.contains("gamma") || id.contains("recoome") || id.contains("burter")
                || id.contains("jeice") || id.contains("guldo")) return "bx_hero_pose";
        if (id.contains("dodoria")) return "bx_double_arms";
        if (id.contains("nappa")) return "bx_two_fingers";
        if (id.contains("raditz") || id.contains("buufat") || id.contains("zamasu")) return "bx_double_arms";
        if (id.contains("a19") || id.contains("moro")) return "bx_palm";
        if (id.contains("dabura") || id.contains("black")) return "bx_blade";
        if (id.contains("broly") || id.contains("gas")) return "bx_roar";
        if (id.contains("granolah")) return "bx_finger_beam";
        if (id.contains("jiren") || id.contains("cell") || id.equals("saga_hit") || id.endsWith("_hit")) return "bx_glare";
        return null;
    }

    /**
     * Carga e disparo do ataque de ki de cada chefe, com as animacoes do jogador no DMZ ({@code ki.*}) e no Sparking
     * (Death Ball, Eraser Cannon...). Cada par vem com reservas: o primeiro que existir vale (sem o Sparking cai na
     * do DMZ). null = o chefe nao tem gesto de ki proprio (gigantes usam a boca).
     */
    public static String[][] ki(String entityId) {
        if (entityId == null) return null;
        String id = entityId.substring(entityId.indexOf(':') + 1);
        if (id.contains("ozaru") || id.contains("cell_max")) return null;
        if (id.contains("golden")) return pairs("golden_death_ball", "death_ball", "large_ball");
        if (id.contains("frieza") || id.contains("freeza")) return pairs("death_ball", "large_ball");
        if (id.contains("cell") || id.contains("ginyu_goku") || id.contains("black")) return pairs("kameha");
        if (id.contains("vegeta")) return pairs("galick", "finalflash");
        // Break Cannon do Nappa, Eraser Gun do Recoome e a onda pela boca do Dodoria
        if (id.contains("nappa") || id.contains("recoome") || id.contains("dodoria")) return pairs("mouth_blast", "large_ball");
        if (id.contains("a19")) return pairs("laser", "large_ball");
        if (id.contains("broly")) return pairs("eraser_cannon", "omega_blaster", "large_ball");
        if (id.contains("jiren")) return pairs("power_blitz", "large_ball");
        if (id.contains("beerus")) return pairs("beerus_ball", "bigbang", "large_ball");
        // Kid Boo e Super Boo: Vanishing Ball; o gordo usa a esfera comum
        if ((id.contains("buu") || id.contains("boo")) && !id.contains("fat")) return pairs("vanishing_ball", "large_ball");
        if (id.contains("granolah") || id.contains("gamma")) return pairs("laser", "dodonpa", "large_ball");
        if (id.contains("raditz") || id.contains("jeice")) return pairs("large_ball");
        return pairs("large_ball");
    }

    /** {cast...}, {fire...} para os nomes dados, na ordem de preferencia. */
    private static String[][] pairs(String... names) {
        String[] cast = new String[names.length], fire = new String[names.length];
        for (int i = 0; i < names.length; i++) {
            cast[i] = "ki." + names[i] + "_cast";
            fire[i] = "ki." + names[i] + "_fire";
        }
        return new String[][]{cast, fire};
    }

    /** Estilo pelo id da entidade (com ou sem dominio). */
    public static BossStyle of(String entityId) {
        if (entityId == null) return DEFAULT;
        String id = entityId.substring(entityId.indexOf(':') + 1);
        // gigantes: nada de soco; pisa, varre com a mao, raio pela boca, rugido
        if (id.contains("ozaru") || id.contains("cell_max"))
            return new BossStyle(true, m("bx_swat", "bx_stomp", "bx_hammer"), "bx_mouth_beam", "boss_laser",
                    id.contains("cell_max") ? p(Piece.STOMP, Piece.MOUTH_BEAM, Piece.SWAT, Piece.BARRIER)
                            : p(Piece.STOMP, Piece.SWAT, Piece.MOUTH_BEAM, Piece.ROAR),
                    id.contains("cell_max") ? p(Piece.MOUTH_BEAM, Piece.STOMP, Piece.BARRIER) : p(Piece.MOUTH_BEAM, Piece.ROAR, Piece.STOMP));
        if (id.contains("frieza") || id.contains("freeza"))
            // chicote da cauda, chutes, Death Beam do dedo e a telecinese; quase nunca usa as maos
            return new BossStyle(false, m("bx_tail_whip", "mc_roundhouse", "mc_front_kick_l", "mc_roundhouse_l", "mc_jab"), "bx_finger_beam", "deathbeam",
                    id.contains("golden") ? p(Piece.TAIL_WHIP, Piece.FLIP_KICK, Piece.DEATH_BEAM, Piece.SPIN_HEEL, Piece.CLASH)
                            : p(Piece.TAIL_WHIP, Piece.FLIP_KICK, Piece.DEATH_BEAM, Piece.TELEKINESIS, Piece.SPIN_HEEL),
                    p(Piece.DEATH_BEAM, Piece.TELEKINESIS, Piece.FINGER_SHOTS, Piece.VOLLEY_BACK));
        if (id.contains("cell_imperfect") || id.contains("cell_semi"))
            // o ferrao da cauda, Death Beam e chutes
            return new BossStyle(false, m("bx_tail_whip", "mc_roundhouse", "mc_uppercut2", "mc_front_kick_l", "mc_jab2"), "bx_finger_beam", "deathbeam",
                    p(Piece.TAIL_WHIP, Piece.DEATH_BEAM, Piece.FLIP_KICK, Piece.CLASH, Piece.SPIN_BACKFIST),
                    p(Piece.DEATH_BEAM, Piece.TAIL_WHIP, Piece.BLAST));
        if (id.contains("cell"))
            // Cell perfeito: luta limpa, Death Beam e a Barreira Perfeita
            return new BossStyle(false, m("mc_roundhouse", "mc_front_kick_l", "mc_uppercut2", "mc_cross", "mc_jab2"), "bx_finger_beam", "deathbeam",
                    p(Piece.CLASH, Piece.FLIP_KICK, Piece.DEATH_BEAM, Piece.BARRIER, Piece.SPIN_HEEL),
                    p(Piece.DEATH_BEAM, Piece.BARRIER, Piece.BLAST));
        if (id.contains("raditz"))
            // Double Sunday (um raio de cada mao) e o tapa com as costas da mao
            return new BossStyle(false, m("bx_swat", "mc_roundhouse", "mc_front_kick_l", "mc_jab"), "bx_palm", "kiblast",
                    p(Piece.DOUBLE_ARMS, Piece.DROPKICK, Piece.SWAT, Piece.SPIN_HEEL),
                    p(Piece.DOUBLE_ARMS, Piece.BLAST, Piece.VOLLEY_BACK));
        if (id.contains("nappa"))
            // dois dedos para cima e o chao explode; Break Cannon pela boca; forca bruta
            return new BossStyle(false, m("mc_uppercut2", "bx_swat", "mc_hook", "mc_cross2"), "bx_two_fingers", "boss_laser",
                    p(Piece.TWO_FINGERS, Piece.SPIN_BACKFIST, Piece.MOUTH_BEAM, Piece.DROPKICK),
                    p(Piece.TWO_FINGERS, Piece.MOUTH_BEAM, Piece.VOLLEY_BACK));
        if (id.contains("ginyu_goku"))
            // o Ginyu no corpo do Goku: forte e sem jeito
            return new BossStyle(false, m("mc_cross", "mc_jab", "mc_hook"), "bx_palm", "kiblast",
                    p(Piece.CLASH, Piece.DROPKICK, Piece.SPIN_HEEL),
                    p(Piece.BLAST, Piece.VOLLEY_BACK));
        if (id.endsWith("_cui"))
            return new BossStyle(false, m("mc_roundhouse", "mc_jab2", "mc_cross"), "bx_palm", "kiblast",
                    p(Piece.CLASH, Piece.SPIN_HEEL, Piece.DROPKICK),
                    p(Piece.BLAST, Piece.VOLLEY_BACK));
        if (id.contains("dodoria"))
            // raio pela boca e investida de corpo inteiro
            return new BossStyle(false, m("bx_swat", "mc_hook", "mc_uppercut2"), "bx_mouth_beam", "boss_laser",
                    p(Piece.MOUTH_BEAM, Piece.DROPKICK, Piece.SWAT, Piece.SPIN_BACKFIST),
                    p(Piece.MOUTH_BEAM, Piece.BLAST));
        if (id.contains("zarbont1"))
            // o monstro: forca bruta
            return new BossStyle(false, m("bx_swat", "mc_uppercut2", "mc_hook", "mc_cross2"), "bx_palm", "kiblast",
                    p(Piece.SWAT, Piece.CLASH, Piece.DROPKICK, Piece.ROAR),
                    p(Piece.BLAST, Piece.VOLLEY_BACK));
        if (id.contains("zarbon"))
            // bonito: chutes elegantes
            return new BossStyle(false, m("mc_roundhouse", "mc_front_kick_l", "mc_roundhouse_l", "mc_jab"), "bx_palm", "kiblast",
                    p(Piece.SPIN_HEEL, Piece.FLIP_KICK, Piece.CLASH),
                    p(Piece.BLAST, Piece.VOLLEY_BACK));
        if (id.contains("guldo"))
            // tempo parado e a mente que prende
            return new BossStyle(false, m("mc_jab", "mc_cross"), "bx_palm", "kiblast",
                    p(Piece.TIME_SKIP, Piece.TELEKINESIS, Piece.CLASH),
                    p(Piece.TELEKINESIS, Piece.BLAST));
        if (id.contains("recoome"))
            // pose, Eraser Gun pela boca, joelhada e cotovelada
            return new BossStyle(false, m("mc_uppercut2", "bx_swat", "mc_hook", "mc_front_kick_l"), "bx_mouth_beam", "boss_laser",
                    p(Piece.HERO_POSE, Piece.DROPKICK, Piece.SWAT, Piece.CLASH),
                    p(Piece.MOUTH_BEAM, Piece.HERO_POSE));
        if (id.contains("burter"))
            // o mais rapido do universo
            return new BossStyle(false, m("mc_front_kick_l", "mc_roundhouse", "mc_jab2"), "bx_palm", "kiblast",
                    p(Piece.AFTERIMAGE_BLAST, Piece.SPIN_HEEL, Piece.CLASH, Piece.HERO_POSE),
                    p(Piece.AFTERIMAGE_BLAST, Piece.BLAST));
        if (id.contains("jeice"))
            return new BossStyle(false, m("mc_jab", "mc_cross", "mc_roundhouse"), "bx_palm", "kiblast",
                    p(Piece.CLASH, Piece.SPIN_HEEL, Piece.HERO_POSE),
                    p(Piece.BLAST, Piece.VOLLEY_BACK));
        if (id.contains("ginyu"))
            return new BossStyle(false, m("mc_roundhouse", "mc_hook", "mc_cross", "mc_front_kick_l"), "bx_palm", "kiblast",
                    p(Piece.HERO_POSE, Piece.SPIN_HEEL, Piece.CLASH, Piece.DROPKICK),
                    p(Piece.HERO_POSE, Piece.BLAST, Piece.VOLLEY_BACK));
        if (id.contains("a19") || id.contains("moro"))
            // suga a energia pela palma da mao
            return new BossStyle(false, m("mc_cross", "bx_palm", "mc_cross2", "mc_jab2"), "bx_palm", "kiblast",
                    p(Piece.ABSORB, Piece.DROPKICK, Piece.SPIN_HEEL, Piece.CLASH),
                    p(Piece.ABSORB, Piece.BLAST));
        if (id.contains("dabura"))
            // cuspe que petrifica, a espada e a imagem residual
            return new BossStyle(false, m("bx_blade", "mc_roundhouse", "mc_jab2"), "bx_palm", "kiblast",
                    p(Piece.BLADE, Piece.SPIT, Piece.AFTERIMAGE_BLAST, Piece.SPIN_HEEL),
                    p(Piece.SPIT, Piece.AFTERIMAGE_BLAST, Piece.BLAST));
        if (id.contains("buufat"))
            // corpo de borracha: o soco afunda e volta
            return new BossStyle(false, m("mc_hook", "bx_swat", "mc_uppercut2"), "bx_palm", "kiblast",
                    p(Piece.RUBBER, Piece.DROPKICK, Piece.RUBBER, Piece.SPIN_HEEL),
                    p(Piece.BLAST, Piece.VOLLEY_BACK));
        if (id.contains("beerus"))
            // para tudo com um dedo; golpes precisos
            return new BossStyle(false, m("bx_finger_stop", "mc_jab", "mc_front_kick_l"), "bx_finger_beam", "kiblast",
                    p(Piece.FINGER_STOP, Piece.SPIN_HEEL, Piece.FINGER_STOP, Piece.DROPKICK),
                    p(Piece.FINGER_STOP, Piece.BLAST));
        if (id.equals("saga_hit") || id.endsWith("_hit"))
            // Salto Temporal: some no meio do golpe e acerta de outro lugar
            return new BossStyle(false, m("mc_jab", "mc_jab2", "mc_cross"), "bx_finger_beam", "kiblast",
                    p(Piece.TIME_SKIP, Piece.CLASH, Piece.TIME_SKIP, Piece.SPIN_BACKFIST),
                    p(Piece.TIME_SKIP, Piece.BLAST));
        if (id.contains("black") || id.contains("zamasu"))
            // lamina de ki na mao
            return new BossStyle(false, m("bx_blade", "mc_roundhouse", "mc_jab2", "mc_front_kick_l"), "bx_palm", "kiblast",
                    p(Piece.BLADE, Piece.CLASH, Piece.SPIN_HEEL, Piece.FLIP_KICK),
                    p(Piece.BLAST, Piece.BLADE, Piece.VOLLEY_BACK));
        if (id.contains("jiren"))
            // parado ate bater; o olhar empurra sem movimento
            return new BossStyle(false, m("mc_cross", "mc_cross2", "mc_uppercut2"), "bx_glare", "kiblast",
                    p(Piece.GLARE, Piece.CLASH, Piece.SPIN_HEEL, Piece.GLARE),
                    p(Piece.GLARE, Piece.BLAST));
        if (id.contains("broly") || id.contains("gas"))
            // forca bruta, rugido, varrida de braco
            return new BossStyle(false, m("mc_uppercut2", "bx_swat", "mc_hook", "mc_cross2"), "bx_palm", "kiblast",
                    p(Piece.ROAR, Piece.CLASH, Piece.SWAT, Piece.DROPKICK),
                    p(Piece.ROAR, Piece.BLAST));
        if (id.contains("granolah"))
            // tiro de dedo mirando com o olho
            return new BossStyle(false, m("mc_jab", "mc_front_kick_l", "mc_cross"), "bx_finger_beam", "deathbeam",
                    p(Piece.FINGER_SHOTS, Piece.SPIN_HEEL, Piece.DROPKICK),
                    p(Piece.FINGER_SHOTS, Piece.BLAST));
        if (id.contains("gamma"))
            // pose de super-heroi e tiros rapidos
            return new BossStyle(false, m("mc_front_kick_l", "mc_roundhouse", "mc_cross"), "bx_finger_beam", "deathbeam",
                    p(Piece.HERO_POSE, Piece.FINGER_SHOTS, Piece.FLIP_KICK, Piece.DROPKICK),
                    p(Piece.HERO_POSE, Piece.FINGER_SHOTS));
        return DEFAULT;
    }
}
