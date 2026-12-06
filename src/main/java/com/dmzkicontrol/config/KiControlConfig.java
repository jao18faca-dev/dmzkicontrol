package com.dmzkicontrol.config;

import com.dmzkicontrol.KiControlMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Config do servidor em JSON: config/dmzkicontrol.json  (recarregue com /auracontrol reload).
 *
 * Valores finais = valor do tier x dominio (0..1) naquela forma.
 * Busca do tier de uma forma (chave "grupo:forma", minuscula):
 *   1) forms (chave exata)  2) rules (a PRIMEIRA cujo "contains" aparece na chave)  3) defaultTier
 */
public class KiControlConfig {

    /** Quanto a tecnica rende numa forma com 100% de dominio. */
    public static class Tier {
        /** Fracao do upkeep de ki da forma que voce deixa de pagar (0.80 = -80%). */
        public double maxKiReduction;
        /** Bonus no multiplicador da forma enquanto selado (0.10 = forma x1.10): sobe STR, SKP, PWR (metade em DEF) e o power level. */
        public double maxPowerBonus;
        /** Chance de critico extra somada (0.05 = +5 pontos percentuais). */
        public double maxCritBonus;
        /** Multiplica o tempo necessario para dominar esta forma (2.0 = demora o dobro). */
        public double trainTimeMultiplier = 1.0;
        /** Nivel minimo da habilidade Aura Control (1-5) para selar nesta forma. */
        public int minAuraLevel = 1;

        public Tier() {}

        public Tier(double maxKiReduction, double maxPowerBonus, double maxCritBonus, double trainTimeMultiplier) {
            this.maxKiReduction = maxKiReduction;
            this.maxPowerBonus = maxPowerBonus;
            this.maxCritBonus = maxCritBonus;
            this.trainTimeMultiplier = trainTimeMultiplier;
        }
    }

    public static class Rule extends Tier {
        public String contains;

        public Rule() {}

        public Rule(String contains, double ki, double power, double crit, double trainMul) {
            super(ki, power, crit, trainMul);
            this.contains = contains;
        }

        public Rule(String contains, double ki, double power, double crit, double trainMul, int minLevel) {
            this(contains, ki, power, crit, trainMul);
            this.minAuraLevel = minLevel;
        }
    }

    /**
     * Tensao interna ("cansaco" de segurar o ki dentro do corpo), em PORCENTAGEM (0-100).
     * Enche enquanto a aura esta selada (mais devagar quanto maior o dominio), esvazia quando livre.
     */
    public static class Strain {
        /** Liga a tensao interna. */
        public boolean enabled = true;
        /** % de tensao por segundo selado com 0% de dominio (x trainTimeMultiplier do tier: o Blue cansa o dobro). */
        public double fillPercentPerSecond = 1.6;
        /**
         * Peso do custo da forma: tensao x (1 + peso x %kiMaximo/s que a forma gasta sem o selo).
         * Formas do DMZ/Sparking/Noea gastam ~0,2%-0,6%/s; com 3.0: 0,2%/s = x1,6 e 0,5%/s = x2,5.
         */
        public double drainWeight = 3.0;
        /** Limite desse multiplicador. */
        public double drainMaxFactor = 4.0;
        /** Curva do alivio pelo dominio: taxa = fill x (1 - dominio/strainFreeMastery)^curve. */
        public double curve = 1.5;
        /** A partir deste dominio (0..1) o selo nao cansa mais: controle perfeito. */
        public double strainFreeMastery = 0.90;
        /** % recuperada por segundo com a aura livre (x (1 + dominio)). */
        public double recoverPercentPerSecond = 5.0;
        /** Nao da para selar de novo enquanto a tensao estiver acima disto (%): corpo exausto. */
        public double resealLockoutPercent = 60.0;
        /** % extra por golpe recebido selado (x (1 - dominio)). */
        public double perHitTakenPercent = 3.0;
        /** % extra por tecnica de ki disparada selado (x (1 - dominio)). */
        public double perKiAttackPercent = 2.0;
        /** A partir desta %: cansaco, perde estamina continuamente. */
        public double fatiguePercent = 50.0;
        /** Estamina perdida por segundo no cansaco (% da estamina maxima). */
        public double staminaPercentPerSecond = 2.0;
        /** A partir desta %: o corpo pesa (Lentidao I). */
        public double slownessPercent = 75.0;
        /** A partir desta %: o ki preso fere o corpo. */
        public double hurtPercent = 90.0;
        /** Ticks entre cada pulso de dano. */
        public int pulseTicks = 40;
        /** Vida perdida por pulso (% da vida maxima). A tensao sozinha nunca mata. */
        public double healthPercentPerPulse = 3.0;
        /** Ki atual perdido quando a aura explode a 100% (%). */
        public double kiLossOnBreakPercent = 15.0;
    }

    /** Como o dominio cresce: rapido no comeco, cada vez mais lento perto da perfeicao. */
    public static class Mastery {
        /** Inclinacao da curva: dominio = inicial + (1-inicial) x (1 - e^(-k x pratica/trainSeconds)). */
        public double curveSteepness = 3.0;
        /** Treino rende mais lutando (golpe dado/recebido nos ultimos segundos). */
        public double combatMultiplier = 1.75;
        /** Janela de combate, em segundos. */
        public double combatWindowSeconds = 5.0;
        /** Treino rende mais forcando o limite (tensao entre 40% e 90%). */
        public double pushingLimitMultiplier = 1.5;
        /** Treino rende menos perdendo o controle (tensao acima de 90%). */
        public double overstrainMultiplier = 0.6;
    }

    public static class Burst {
        /** Liberar o selo depois de segura-lo um tempo da um pico de poder ("explosao de ki"). */
        public boolean enabled = true;
        /** Segundos minimos selado para a liberacao contar. */
        public double minSealSeconds = 20.0;
        /** Duracao do pico em segundos. */
        public double durationSeconds = 6.0;
        /** Bonus no multiplicador da forma durante o pico, com 100% de dominio (somado ao bonus normal). */
        public double damageBonus = 0.15;
        /** Tempo de recarga entre picos, em segundos. */
        public double cooldownSeconds = 30.0;
    }

    /** Modulo da raca Cerealiana (Granolah). */
    public static class Cerealian {
        /** Instala os arquivos da raca em config/dragonminez/races/cerealian (so os que faltarem). */
        public boolean installRace = true;
        /** Chave da raca no DMZ. */
        public String raceKey = "cerealian";
        /** Olho Cereal: ki gasto por segundo segurando a tecla (% do ki maximo). */
        public double eyeKiCostPercentPerSecond = 0.8;
        /** Alcance da mira e da visao de ki, em blocos. */
        public double eyeRange = 64.0;
        /** Dano extra do primeiro golpe no ponto fraco marcado (0.25 = +25%). */
        public double weakPointDamageBonus = 0.25;
        /** Penetracao de defesa extra nesse golpe (0.20 = ignora +20% da defesa). */
        public double weakPointDefensePenetration = 0.20;
        /** Segundos que a marca do ponto fraco dura depois de mirar. */
        public double markSeconds = 10.0;
        /** Tiros (rajadas de ki, flechas...) a partir desta distancia ganham bonus de atirador. */
        public double sniperMinDistance = 12.0;
        /** Distancia em que o bonus de atirador chega ao maximo. */
        public double sniperMaxDistance = 48.0;
        /** Bonus maximo de dano de tiro a longa distancia (0.30 = +30%). */
        public double sniperMaxBonus = 0.30;
        /** Trecho do id da forma "Olho Desperto" e quanto ela multiplica os bonus do olho. */
        public String awakenedEyeForm = "olhodesperto";
        public double awakenedEyeMultiplier = 1.5;
        /** Trecho do id da forma "Olhos Gemeos" e quanto ela multiplica os bonus do olho. */
        public String twinEyesForm = "olhosgemeos";
        public double twinEyesMultiplier = 2.0;
        /** Poder do Desejo (o Granolah depois do desejo as Esferas de Cereal): bonus do olho. */
        public String wishForm = "poderdodesejo";
        public double wishMultiplier = 2.3;
        /** Alem do Limite (queimando a propria vida): bonus do olho. */
        public String limitForm = "alemdolimite";
        public double limitMultiplier = 2.6;
        /** Desejo ao Toronbo: parte da vida maxima entregue para sempre (0.10 = -10%; 0 = sem custo). */
        public double toronboLifeCost = 0.10;
        /** TP que o Toronbo da a quem nao e Cerealiano (ou ja fez o desejo) ao pedir para ser o mais forte. */
        public int toronboOtherRaceTp = 5000000;
        /** Troca a bola de ki basica dos Cerealianos por um tiro fino e preciso. */
        public boolean preciseKiShot = true;
        /** Tempo mirando com a mao antes do laser sair (ticks; 20 = 1 s). */
        public int laserAimTicks = 30;
        /** Flechas e laser entram no choque de ki e podem ser rebatidas no parry do DMZ. */
        public boolean kiClashAndParry = true;
        /** Passiva "Leitura de Trajetoria": chance de desviar de projeteis (base + por nivel da Mira). */
        public double dodgeChanceBase = 0.06;
        public double dodgeChancePerLevel = 0.03;
        /** Intervalo minimo entre duas esquivas, em segundos. */
        public double dodgeCooldownSeconds = 3.0;
        /** Passiva "Olhar Preciso": chance de critico extra por nivel da Mira (0.015 = +1,5 pontos). */
        public double critChancePerLevel = 0.015;
        /** Custo em TP de cada nivel da Mira (o nivel 1 vem de graca para todo Cerealiano). */
        public java.util.List<Integer> eyeSkillCosts = new java.util.ArrayList<>(java.util.List.of(8000, 24000, 60000, 120000));
        /** Nivel da Mira que libera a Flecha de Ki. */
        public int kiArrowUnlockLevel = 2;
        /** Raio da explosao do Arco de Ki (respeita as gamerules de destruicao do DMZ). 0 = sem destruicao. */
        public float kiBowExplosionRadius = 2.0f;
        /** Raio extra por carga (carga 1.0 = 100%). */
        public float kiBowExplosionRadiusPerCharge = 1.5f;
        /** Raio da cratera do tiro de ki comum ao bater em bloco (0 = nao quebra blocos). */
        public float kiShotExplosionRadius = 0.0f;
        /** Mira assistida: angulo (graus) para o tiro travar num ponto fraco marcado. */
        public double aimAssistDegrees = 7.0;
        /** Angulo com o Olho Cereal aberto (segurando a tecla). */
        public double aimAssistEyeDegrees = 16.0;
    }

    // ------------------------------------------------------------------ geral

    /**
     * Habilidade exigida para usar o selo: "aura_control" (Aura Control, niveis 1-5, ensinada pelo Goku
     * depois da Saga do Freeza). Vazio = qualquer um usa, com eficiencia de nivel 5.
     */
    public String requiredSkill = "aura_control";
    /** Custo em TP de cada nivel do Aura Control (o 1o e pago ao Goku, os outros no menu de habilidades). */
    public List<Integer> auraControlCosts = new ArrayList<>(List.of(10000, 20000, 40000, 70000, 110000));
    /** Mestre que ensina o Aura Control (id de mestre do DMZ). */
    public String auraControlTeacher = "goku";
    /** Outros mestres que tambem ensinam (no manga o Whis treina o controle do Blue). */
    public List<String> auraControlTeachers = new ArrayList<>(List.of("goku", "whis"));
    /**
     * Teto do Aura Control pela historia: nivel -> "saga:missao" que precisa estar completa. So vale se
     * a saga existir (ex.: sagas do DMZ Sparking); missao 0 = a saga inteira. Vazio = sem teto.
     */
    public Map<String, String> auraLevelStoryRequirements = defaultStoryRequirements();
    /** Saga que precisa estar completa para aprender (vazio = sem exigencia; ignorado com o modo historia desligado). */
    public String auraControlRequiredSaga = "frieza_saga";
    /** Por nivel (1-5): fracao do rendimento maximo da forma (reducao de ki, poder, critico). */
    public List<Double> auraLevelEfficiency = new ArrayList<>(List.of(0.60, 0.70, 0.80, 0.90, 1.00));
    /** Por nivel: velocidade do treino de dominio. */
    public List<Double> auraLevelTrainSpeed = new ArrayList<>(List.of(1.00, 1.15, 1.30, 1.45, 1.60));
    /** Por nivel: multiplicador da tensao interna (quanto menor, mais tempo da para segurar). */
    public List<Double> auraLevelStrain = new ArrayList<>(List.of(1.00, 0.90, 0.80, 0.70, 0.60));
    /** Versao do formato do arquivo. */
    public int configVersion = 20;
    /** Escala do treino: com este tanto de segundos de pratica efetiva numa forma voce chega a ~95% (antes do trainTimeMultiplier). */
    public double trainSeconds = 900.0;
    /** Dominio inicial (0..1) numa forma que voce nunca treinou. */
    public double startingMastery = 0.05;
    /** Quanto o dominio de forma DO DMZ acelera o treino: velocidade x (1 + dominioDMZ% x valor). */
    public double dmzMasteryTrainBoost = 1.0;
    /** Multiplicador da reducao quando uma stack form (Kaioken, UI...) esta ativa junto. */
    public double stackFormPenalty = 0.5;
    /** O mesmo, com controle perfeito (Aura Control 5 e dominio sem tensao): o "Blue Kaioken". */
    public double perfectControlStackPenalty = 0.85;
    /** Fracao da reducao de ki aplicada tambem ao dreno de estamina da forma. */
    public double staminaReductionShare = 0.5;
    /** Bonus de regeneracao de ki enquanto selado com 100% de dominio (o ki nao vaza do corpo). */
    public double energyRegenBonus = 0.15;
    /** Esconde a aura permanente enquanto selado (ela volta ao liberar). */
    public boolean hideAura = true;
    /** Ligar a aura permanente do DMZ enquanto selado libera o selo. */
    public boolean auraToggleReleasesSeal = true;
    /** Carregar ki enquanto selado libera o selo (carregar = expandir a aura). */
    public boolean chargingReleasesSeal = false;
    /** Ticks entre apertar a tecla e o selo valer, sem cutscene (o tempo da mao chegar ao peito). */
    public int quickSealDelayTicks = 8;
    /** Ticks entre apertar a tecla e o selo valer, com cutscene (o momento do pulso na cena). */
    public int cutsceneSealDelayTicks = 44;
    /** Toca sons ao selar, liberar e quando a aura explode. */
    public boolean playSounds = true;
    /** A cada quantos ticks o estado e enviado ao HUD do jogador. */
    public int hudSyncTicks = 10;

    public Strain strain = new Strain();
    public Mastery mastery = new Mastery();
    public Cerealian cerealian = new Cerealian();

    /** Raca Saiyajin do Futuro (4.35): Saiyajin sem cauda com as formas do Saiyajin e um grupo so dela. */
    public static class FutureSaiyan {
        /** Instala a raca em config/dragonminez/races/futuresaiyan (so os arquivos que faltarem). */
        public boolean installRace = true;
        /** Chave da raca no DMZ. */
        public String raceKey = "futuresaiyan";
        /** Preco em TP de cada nivel do Poder do Futuro (Sobrevivente, Desespero, Ultima Esperanca, Guardiao do Tempo,
         *  Vingador, Esperanca Eterna, Paradoxo, Alem do Tempo). Nivel sem preco aqui usa o padrao. */
        public java.util.List<Integer> formCosts = new java.util.ArrayList<>(java.util.List.of(60000, 160000, 420000, 950000,
                1600000, 2600000, 4000000, 6000000));
        /** Passivas da raca (5.9.0), so nas tecnicas de golpe do DMZ (Ataque Kaioken, Punho do Dragao...). */
        public boolean passives = true;
        /** Treinado na Guerra: tecnica de golpe sempre +8%. */
        public double strikeBonus = 0.08;
        /** Forca do Desespero: ate +15% com a vida em 25% ou menos (comeca em 75%). */
        public double lowHpStrikeBonus = 0.15;
        /** Golpes em Sequencia: cada tecnica de golpe que acerta da uma carga (+4%) para as proximas. */
        public double chainBonusPerStack = 0.04;
        public int chainMaxStacks = 3;
        public int chainSeconds = 8;
        /** Danca da Fusao entre Saiyajin e Saiyajin do Futuro (o DMZ so funde a mesma raca). */
        public boolean fuseWithSaiyan = true;
    }

    public FutureSaiyan futureSaiyan = new FutureSaiyan();

    /** Instinto Superior e Ultra Ego (5.12.0, pedido do dono). */
    public static class DivineForms {
        /** Instinto Pressagio, Instinto Completo, Ego Pressagio e Ultra Ego viram formas normais do Saiyajin e do
         *  Saiyajin do Futuro (grupos "instinctforms" e "egoforms"); so o Instinto Verdadeiro fica somado (stack).
         *  Desligar devolve as quatro ao stack. */
        public boolean normalForms = true;
    }

    public DivineForms divineForms = new DivineForms();
    public Burst burst = new Burst();

    public Tier defaultTier = new Tier(0.35, 0.04, 0.02, 1.0);
    public List<Rule> rules = defaultRules();
    public Map<String, Tier> forms = new LinkedHashMap<>();

    /**
     * Regras para formas do Dragon Block Noea (addon de ButterJaffa). Precisam vir antes das genericas:
     * "godforms:supersaiyanrose" contem "god", mas o Rose e o equivalente do Blue para o Black.
     */
    /** Regras para formas do DMZ Sparking (addon de Yami). Precisam vir antes das genericas. */
    static List<Rule> sparkingRules() {
        List<Rule> r = new ArrayList<>();
        // Blue Aperfeicoado: o proprio controle perfeito do manga; selar nele rende muito e treina rapido
        r.add(new Rule("blueperfected", 0.90, 0.12, 0.06, 0.5, 4));
        r.add(new Rule("evildivineforms", 0.80, 0.10, 0.05, 2.0, 4));
        r.add(new Rule("ssj5", 0.40, 0.10, 0.04, 2.0, 5));
        r.add(new Rule("ssjlegendary", 0.30, 0.08, 0.03, 2.0, 4));
        r.add(new Rule("cellmax", 0.00, 0.00, 0.00, 1.0, 1));
        r.add(new Rule("divineforms", 0.55, 0.07, 0.03, 1.5, 3));
        return r;
    }

    static List<Rule> noeaRules() {
        List<Rule> r = new ArrayList<>();
        r.add(new Rule("rose", 0.80, 0.10, 0.05, 2.0, 4));
        r.add(new Rule("beastforms", 0.50, 0.10, 0.04, 2.0, 4));
        r.add(new Rule("frostgodforms", 0.60, 0.08, 0.04, 1.5, 3));
        r.add(new Rule("orangepiccolo", 0.45, 0.07, 0.03, 1.5, 3));
        r.add(new Rule("enhancewithgodki", 0.40, 0.06, 0.03, 1.5, 3));
        return r;
    }

    private static Map<String, String> defaultStoryRequirements() {
        Map<String, String> m = new LinkedHashMap<>();
        // "saga:missao|outra:missao" = vale a primeira saga que existir (ids do DMZ Sparking 1.5 e os antigos)
        m.put("3", "dmzsparking_s1_beerus:11|beerus_saga:11");   // a licao do Whis
        m.put("4", "dmzsparking_s4_black:1|black_saga:1");       // o primeiro encontro com o Black
        m.put("5", "dmzsparking_s4_black:10|black_saga:10");     // o controle perfeito contra o Black e o Zamasu juntos
        return m;
    }

    /** Integracao com outros add-ons (so vale quando eles estao instalados). */
    public static class Integrations {
        /** DMZ Sparking + Dragon Block Noea (4.45): o espaco e o do Noea. A capsula do DMZ nao passa mais pelo espaco do
         *  Sparking (viaja direto pelo menu, como no DMZ) e voar bem alto nao leva ao espaco do Sparking; acima da
         *  altura 500 o Noea leva ao Espaco Profundo dele. Yardrat entra no menu da capsula depois do Freeza. */
        public boolean noeaSpace = true;
        /** DMZ Sparking: meditar com a aura selada multiplica o treino do dominio. */
        public double sparkingMeditationTrainMultiplier = 2.0;
        /** DMZ Sparking: % de tensao aliviada por segundo meditando, mesmo selado. */
        public double sparkingMeditationStrainRelief = 2.0;
        /** DMZ Sparking: transformar no Blue Aperfeicoado ja sela a aura (controle perfeito do manga). */
        public boolean perfectedBlueAutoSeal = true;
        /** Olho Cereal mostra o poder de luta do alvo (usa o calculo do DMZ e dos add-ons instalados). */
        public boolean eyeShowsBattlePower = true;
        /**
         * Desvio automatico do Instinto Superior do Dragon Block Noea. Com o DMZ Sparking instalado, o
         * Instinto Superior ja tem o desvio do Sparking (esquiva do DMZ melhorada); os dois juntos
         * davam desvio dobrado. false = so o do Sparking. Sem o Sparking, o do Noea continua valendo.
         */
        public boolean noeaUltraInstinctDodge = false;
        /** Quem ganhou o Ultra Ego pela carreira de destruidor do DMZ Sparking tambem passa no portao do Noea. */
        public boolean sparkingUltraEgoPassesNoea = true;
    }

    public Integrations integrations = new Integrations();

    /**
     * Visao de ki (luta as cegas). So para jogadores: sem enxergar, voce sente o ki de quem esta perto.
     * Liga com a Venda de Treino ou quando um Taiyoken te cega e voce tem Ki Sense.
     */
    public static class KiVision {
        public boolean enabled = true;
        /** Ticks do clarao do Taiyoken antes de fechar os olhos e sentir o ki (20 = 1 s). */
        public int taiyokenFlashTicks = 8;
        /** Alcance para sentir o ki, em blocos: base + por nivel do Ki Sense, ate o maximo. */
        public double baseRange = 6.0;
        public double rangePerKiSenseLevel = 6.0;
        public double maxRange = 48.0;
        /** Quantos blocos em volta ainda se enxerga (so o contorno, para nao cair de penhasco). */
        public double sightBlocks = 2.5;
        /** Quem esta com a aura selada aparece com esta fracao do brilho e do alcance. */
        public double sealedVisibility = 0.3;
        /** Venda de Treino: TP extra ganho em combate (0.20 = +20%), mais um tanto por nivel do Ki Sense. */
        public double blindfoldTpBonus = 0.20;
        public double blindfoldTpBonusPerKiSense = 0.05;
        public double blindfoldTpBonusMax = 0.50;
        /** Conta como "em combate" ate estes ticks depois de bater ou apanhar. */
        public int combatWindowTicks = 100;
    }

    public KiVision kiVision = new KiVision();

    /**
     * Treino do Senhor Kaioh: pegar o Bubbles sem voar, so correndo e pulando. 5 niveis; listas por nivel.
     */
    public static class Bubbles {
        public boolean enabled = true;
        /** O Bubbles aparece sozinho perto do Senhor Kaioh do DMZ. */
        public boolean spawnNearKingKai = true;
        /** Raio (blocos) em volta da casa dele por onde ele corre. */
        public int homeRadius = 14;
        public int timeSeconds = 60;
        /** Velocidade do Bubbles em relacao a sua (1.0 = igual). */
        public List<Double> speedFactors = new ArrayList<>(List.of(0.82, 0.92, 1.0, 1.07, 1.14));
        /** Chance de pular para o lado quando voce chega perto, e o intervalo minimo entre pulos (ticks). */
        public List<Double> leapChance = new ArrayList<>(List.of(0.35, 0.5, 0.65, 0.8, 0.9));
        public List<Integer> leapCooldownTicks = new ArrayList<>(List.of(40, 30, 22, 16, 12));
        /** Distancia em que ele para para dancar e te provocar. */
        public double tauntDistance = 9.0;
        /** Recompensa em "pontos de atributo" do DMZ (o TP de 1 ponto no seu nivel atual) por nivel. */
        public List<Double> rewardStatPoints = new ArrayList<>(List.of(1.0, 1.5, 2.0, 2.5, 3.0));
        /** A primeira vitoria em cada nivel rende isto vezes mais. */
        public double firstClearMultiplier = 2.0;
        /** Espera depois de pegar o Bubbles (minutos) e depois de falhar (segundos). */
        public int cooldownMinutes = 10;
        public int failCooldownSeconds = 10;
    }

    public Bubbles bubbles = new Bubbles();

    /** Movimento enquanto carrega o ki (o DMZ deixa o personagem parado). */
    public static class Movement {
        /** true = da para andar, correr, pular e voar carregando o ki. */
        public boolean moveWhileChargingKi = true;
        /** Velocidade enquanto carrega (1.0 = normal). */
        public double chargingMoveSpeed = 1.0;
    }

    public Movement movement = new Movement();

    /** Sagas do Moro e do Granolah (vindas do DMZ Ultra, de DarkForest, com permissao). */
    public static class Sagas {
        /** true = escreve as sagas no mundo (pasta dragonminez/sagas e quests) ao abrir o mundo. */
        public boolean installMoroAndGranolah = true;
        /** true = coloca o Monaito e o Granolah no Planeta Cereal (aparecem depois de reabrir o mundo). */
        public boolean cerealNpcs = true;
        /** true = com o DMZ Sparking, Moro e Granolah entram na historia principal dele (depois do Torneio do Poder):
         *  aparecem nas paginas Agora/Episodios, logo abaixo da saga do Torneio na arvore e a historia continua nelas. */
        public boolean sparkingStory = true;
        /** true = com o DMZ Sparking, nivel e forca dos inimigos seguem a escala do Sparking (a do Torneio do Poder). */
        public boolean sparkingScale = true;
    }

    public Sagas sagas = new Sagas();

    /** Com o DMZ Ultra (DarkForest) instalado. Sem ele nada disto faz diferenca. */
    public static class Ultra {
        /** true = tira todo o conteudo de Bleach do DMZ Ultra (racas Shinigami/Fullbringer, Hollows, NPCs, sagas,
         *  formas, itens, telas e teclas). Usa o interruptor geral do proprio Ultra: nada e apagado do mundo,
         *  e false traz tudo de volta. */
        public boolean removeBleach = true;
        /** true = as sagas do Moro e do Granolah sao as do proprio DMZ Ultra (as deste add-on saem do mundo,
         *  com o progresso passado para as dele); Esferas de Cereal, Toronbo e as formas Cerealianas passam a
         *  usar o Planeta Cereal e a saga do Ultra. false = ficam as deste add-on. */
        public boolean useUltraSagas = true;
        /** true = sem o DMZ Ultra instalado, as racas que ele deixou na config do DMZ (Anjo, Fullbringer, Makaijin,
         *  Seiunjin, Sekhari, Shinigami, Taimujin) saem da criacao de personagem: as pastas vao para
         *  config/dragonminez/_removidos_evolution/races (nada e apagado). */
        public boolean removeLeftoverRaces = true;
    }

    public Ultra ultra = new Ultra();

    /** Grupo (party) do DMZ. */
    public static class Party {
        /** true = o TP dividido com o grupo funciona sem Transmissao Instantanea. O DMZ 2.2.1 so dividia o TP se quem
         *  ganhou tivesse a Transmissao Instantanea e o colega estivesse no alcance dela; agora vale o alcance do grupo. */
        public boolean fixTpShare = true;
        /** true = quando alguem do grupo termina uma missao, quem esta perto (alcance do grupo do DMZ) e ja podia fazer
         *  aquela missao tambem a termina, mesmo sem ter aceitado antes. A recompensa fica para cada um pegar. */
        public boolean shareQuestCompletion = true;
    }

    public Party party = new Party();

    /** Cutscenes de transformacao (4.0): uma cena para cada forma de cada raca, Kaioken, Instinto Superior... */
    public static class FormScenes {
        /** Liga/desliga as cutscenes de transformacao para todo mundo (desligadas por padrao desde a 4.19.1). */
        public boolean enabled = false;
        /** A cena completa toca so na primeira vez de cada forma (por personagem). */
        public boolean firstTimeFull = true;
        /** Da segunda vez em diante, a transformacao rapida (3 s). false = sem cena nenhuma depois da primeira. */
        public boolean quick = true;
        /** Quem esta na cena nao leva dano nem empurrao. */
        public boolean invulnerable = true;
        /** Quem esta na cena fica parado no lugar (no chao ou no ar). */
        public boolean freeze = true;
        /** Cena tambem para as formas que somam (Kaioken, Ki Divino, Instinto Superior, Ultra Ego...). */
        public boolean stackForms = true;
        /** Formas sem cena, como "grupo.forma" (ex.: "kaioken.x2"). */
        public java.util.List<String> disabledForms = new java.util.ArrayList<>();
    }

    public FormScenes formScenes = new FormScenes();

    /** Lutas cinematograficas contra os chefes finais (quick time events), de 1 a 4 jogadores. */
    public static class Encounters {
        /** Liga/desliga os quick time events dos chefes. */
        public boolean enabled = true;
        /** Quantos jogadores entram na cena (1 a 4). Quem bateu no chefe entra; os outros por perto completam. */
        public int maxPlayers = 4;
        /** Distancia (blocos) do chefe para entrar junto na cena. */
        public double joinRadius = 48.0;
        /** Tamanho da janela de acerto (1.0 = normal; 1.5 = mais facil; 0.7 = mais dificil). */
        public double windowScale = 1.0;
        /** Multiplica o dano que voce toma ao errar (nunca mata: fica no minimo 1 de vida). */
        public double missDamageMultiplier = 1.0;
        /** Multiplica o dano que os acertos tiram do chefe. */
        public double bossDamageMultiplier = 1.0;
        /** Segundos minimos entre duas cenas do mesmo chefe. */
        public double cooldownSeconds = 8.0;
        /** Cenas desligadas, pelo id (ex.: "frieza_fp", "frieza_base", "cell_perfect"). */
        public java.util.List<String> disabled = new java.util.ArrayList<>();
        /** true = com a historia do DMZ Sparking ligada, a cena "A Furia" (Freeza forma final) nao toca: o Sparking ja conta a morte do Kuririn. */
        /** Ritmo das lutas cinematograficas: 1.0 = original, 1.6 = 60% mais lentas (mais facil de ver tudo). Max 3. */
        public double slowMotion = 1.0;
        public boolean yieldToSparkingStory = true;
        /** Chefes e inimigos das sagas socam, chutam e reagem com os golpes de captura de movimento (false = animacoes do DMZ). */
        public boolean bossMocap = true;
        /** Pilares de pedra na arena que se quebram quando alguem e arremessado contra eles (so efeito, o mundo nao muda). */
        public boolean arenaRocks = true;
        /** Quem atravessa parede, morro ou piso na luta (arremessado ou voando rapido) quebra os blocos de verdade, e o golpe mais forte abre cratera. */
        public boolean destruction = true;
        /** true = o lugar volta como estava uns segundos depois da luta (false = a destruicao fica). */
        public boolean destructionRestore = true;
        /** Segundos depois da luta para o lugar voltar ao normal. */
        public int destructionRestoreSeconds = 8;
        /** Maximo de blocos quebrados por luta. */
        public int destructionMaxBlocks = 800;
        /** Chao reto em volta do chefe durante as cenas (volta ao normal quando o chefe cai). */
        public boolean flatArena = true;
        /** Raio maximo (blocos) do chao reto. */
        public int flatArenaRadius = 22;
    }

    public Encounters encounters = new Encounters();

    /** Historia (4.7): prazo para treinar antes de cada chegada, chefes mais fortes, lutas nos lugares certos. */
    public static class Story {
        /** Prazo para treinar entre um chefe e o proximo (o "1 ano ate os Saiyajins chegarem"). */
        public boolean trainingDeadlines = true;
        /** Multiplica todos os prazos (1.0 = padrao; 2.0 = o dobro de tempo para treinar). */
        public double deadlineScale = 1.0;
        /** Dentro da Sala do Tempo o relogio de fora quase para (1 dia la fora = 1 ano la dentro). */
        public boolean timeChamberSlowsClock = true;
        /** As lutas da historia acontecem no lugar certo (Cell na Arena do Cell, Freeza em Namekusei...). */
        public boolean battleStages = true;
        /** Vida dos chefes da historia (multiplica a da dificuldade escolhida no DMZ). */
        public double bossHealthMultiplier = 3.0;
        /** Dano dos chefes da historia (multiplica o da dificuldade escolhida no DMZ). */
        public double bossDamageMultiplier = 2.0;
        /** Ganhos equilibrados (4.40): TP e recompensas de atributo das missoes rendem raiz(vida x dano) vezes (3 e 2 =
         *  2,45x), o quanto a mais de atributos esses chefes pedem. Mais dificil de lutar, sem virar parede de grind. */
        public boolean balancedGains = true;
        /** Expoente do fator no TP (fator = raiz(vida x dano)): 0,75 = 1,96x com 3/2; 1 = 2,45x. Escolhido para a
         *  historia da saga Saiyajin ao fim do Boo levar ~30 h treinando nos prazos (pedido do dono, que gosta do grind). */
        public double balancedGainsTpPower = 0.75;
        /** Expoente do fator nas recompensas de atributo das missoes: 1 = 2,45x com 3/2. */
        public double balancedGainsAttributePower = 1.0;
        /** true = com o DMZ Sparking, as paginas de missoes dele (Agora, Historia, Episodios, Missoes extras)
         *  abrem a arvore de missoes do proprio DragonMineZ. */
        public boolean keepDmzQuestMenu = true;
        /** Viagens da historia: Planeta do Senhor Kaio no ano antes dos Saiyajins, nave de gravidade ate Namekusei,
         *  volta para a Terra quando os Saiyajins chegam, Arena do Cell e Torneio de Artes Marciais no fim do prazo. */
        public boolean tripScenes = true;
        /** Namekusei explode depois da forma final do Freeza: quem ficar no planeta vai para a Terra no fim. */
        public boolean namekExplodes = true;
        /** Segundos ate Namekusei explodir (no anime, 5 minutos). */
        public int namekExplosionSeconds = 300;
        /** Com o DMZ Sparking: os personagens que chegam so para lutar junto na historia (Piccolo, Gohan, Kuririn...)
         *  ficam escondidos enquanto a luta acontece e voltam no fim. Os das missoes continuam. */
        public boolean hideSparkingHelpers = true;
        /** Habilidades ganhas nas missoes em que o Goku aprende no anime (voo no Templo de Kami, Kaioken no Senhor Kaio...). */
        public boolean sagaSkills = true;
        /** Os niveis que a historia da nao sao vendidos no mestre antes da missao. */
        public boolean sagaSkillsOnlyStory = true;
        /** Habilidades fracas do DMZ melhoradas: Protecao e Infusao de Ki, Penetracao de Defesa, Reducao de Cura e as
         *  tecnicas de golpe com pouco dano pela recarga (so valores ainda no padrao do DMZ). */
        public boolean skillRebalance = true;
        /** Gravidade da nave rumo a Namekusei: 10x no comeco, subindo ate 100x no fim da viagem, como o Goku. */
        public boolean shipGravity = true;
        /** O ano no Senhor Kaio comeca no palacio do Enma, correndo o Caminho da Serpente (como o Goku). */
        public boolean snakeWayTrip = true;
        /** Com o DMZ Sparking: abre sozinha a tela de dificuldade da historia quando ela ainda nao foi escolhida
         *  (sem a escolha o Sparking deixa o mundo esperando, o personagem preso e a camera girando). */
        public boolean promptStoryDifficulty = true;
        /** Curva de treino (4.39): em cada prazo da historia, quem treina chega no proximo inimigo com o salto do anime
         *  (o Goku chegando em Namekusei pronto para as Forcas Ginyu). O TP rende mais enquanto o jogador estiver atras
         *  do ritmo para alcancar o nivel da chegada. */
        public boolean trainingCurve = true;
        /** Classe Unversed com ~80% do especialista em cada atributo (no DMZ ela escala pior que todas em tudo). So
         *  troca valores que ainda estao no padrao do DMZ. */
        public boolean unversedRebalance = true;
        /** Quanto o nivel cresce em cada prazo (5.0: o bastante para o arco seguinte inteiro). Antes (4.40): atributos que o chefe de referencia pede / os que o chefe que abre o
         *  prazo pede, medidos com as formulas do DMZ (4.40): Raditz -> Vegeta, Vegeta -> Ginyu (passando pelo Oozaru),
         *  Mecha Freeza -> Cell Semiperfeito, Cell Semiperfeito -> Cell Super Perfeito, Cell -> Dabura/Boo Gordo. */
        public java.util.Map<String, Double> trainingGrowth = defaultTrainingGrowth();
        /** O maximo que o TP pode render em cada prazo (gravidade 10x do Kaio, 100x da nave...). */
        public java.util.Map<String, Double> trainingBoostCap = defaultTrainingBoostCap();

        public static java.util.Map<String, Double> defaultTrainingGrowth() {
            java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
            m.put("saiyans", 1.35);
            m.put("namek", 1.9);
            m.put("zenkai", 1.45);
            m.put("androids", 1.6);
            m.put("cell_games", 1.2);
            m.put("buu", 1.32);
            m.put("kaioshin", 1.15);
            m.put("beerus", 1.2);
            m.put("golden_frieza", 1.2);
            return m;
        }

        public static java.util.Map<String, Double> defaultTrainingBoostCap() {
            java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
            m.put("saiyans", 10.0);
            m.put("namek", 8.0);
            m.put("zenkai", 8.0);
            m.put("androids", 8.0);
            m.put("cell_games", 8.0);
            m.put("buu", 8.0);
            m.put("kaioshin", 8.0);
            m.put("beerus", 4.0);
            m.put("golden_frieza", 4.0);
            return m;
        }
        /** Idade pela historia (4.34): crianca no comeco do Dragon Ball, adulto depois do treino com o Kami.
         *  Muda so o tamanho do corpo; a idade aparece na tela de status. */
        public boolean aging = true;
        /** Tamanho do corpo aos 12-13 anos (1.0 = adulto). */
        public double childScale = 0.65;
        /** Tamanho do corpo aos 15 anos (22o Torneio). */
        public double teenScale = 0.75;
        /** Prazo de cada parte da historia, em dias do Minecraft (20 min cada). O HUD mostra o tempo da historia. */
        public java.util.Map<String, Double> deadlineDays = defaultDeadlineDays();

        public static java.util.Map<String, Double> defaultDeadlineDays() {
            java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
            m.put("saiyans", 5.0);
            m.put("namek", 6.0);
            m.put("zenkai", 6.0);
            m.put("androids", 18.0);
            m.put("cell_games", 6.0);
            m.put("buu", 21.0);
            m.put("kaioshin", 12.0);
            m.put("beerus", 5.0);
            m.put("golden_frieza", 3.0);
            return m;
        }
    }

    public Story story = new Story();

    /** Combate mais dinamico (estilo Sparking Zero / Xenoverse 2). */
    public static class Combat {
        /** Dash na hora certa (logo antes do golpe chegar) = zanzoken: some e aparece nas costas de quem atacou. */
        public boolean vanishDodge = true;
        /** Ticks antes do golpe em que o dash ainda conta como esquiva (20 = 1 s). */
        public int vanishWindowTicks = 5;
        /** Segundos entre duas esquivas zanzoken. */
        public double vanishCooldownSeconds = 1.5;
        /** Golpes seguidos (sem parar mais de 1,5 s) que viram um golpe pesado que arremessa o inimigo. */
        public int hitsForSmash = 6;
        /** Depois do arremesso, dar dash persegue o inimigo (aparece na frente dele) e o proximo golpe tira mais. */
        public boolean vanishingChase = true;
        /** Bonus de dano do golpe depois do zanzoken ou da perseguicao. */
        public double counterDamageBonus = 0.30;
        /** Os chefes da historia tambem somem e contra-atacam as vezes. */
        public boolean bossVanish = true;
        /** Chance (0 a 1) de um chefe sumir de um golpe corpo a corpo. */
        public double bossVanishChance = 0.10;
        /** Tremida de camera e "congelada" no golpe pesado. */
        public boolean impactFeel = true;
    }

    public Combat combat = new Combat();

    /** Texturas HD (pacote do ZoneMC, incluido com permissao). Mudar pede reiniciar o jogo. */
    public static class Textures {
        /** true = o pacote "DMZ HD Texturepack" (ZoneMC) fica sempre ligado, em cima dos outros. */
        public boolean hdPack = true;
    }

    public Textures textures = new Textures();

    /** Metropoles (precisa do DMZ Sparking): bairros inteiros crescem em volta das cidades dele. */
    public static class Cities {
        /** true = as cidades do Sparking viram metropoles enormes (bairros em volta, cada um uma West City inteira).
         *  Desde a 4.44 so em mundo novo, e a metropole nasce junto com o terreno (nada e construido na frente do
         *  jogador; na 4.43 o dono viu a cidade "gerando sem parar"). Mundo que ja existia nao ganha metropole. */
        public boolean megaCities = true;
        /** Aneis de bairros em volta da cidade: 1 = 3x3 (~1700 blocos), 2 = 5x5 (~2800 blocos), 3 = 7x7. */
        public int rings = 2;
        /** Milissegundos por tick para construir os bairros perto dos jogadores (mais = mais rapido, mais pesado). */
        public int buildMillisPerTick = 4;
        /** Distancia (blocos) em volta de cada jogador em que os bairros sao construidos. */
        public int buildRadius = 144;
        /** Ajuste fino da altura do chao dos bairros em relacao a cidade original (blocos). */
        public int groundOffset = 0;
    }

    public Cities cities = new Cities();

    public static class Planet {
        /** true = no planeta do Senhor Kaio a gravidade puxa para o centro: da para andar em volta dele inteiro. */
        public boolean kaiPlanetGravity = true;
        /** Dimensao e centro do planeta (o do Outro Mundo do DragonMineZ). */
        public String dimension = "dragonminez:otherworld";
        public double centerX = 59.5, centerY = 230.0, centerZ = 1048.5;
        /** Raio do chao do planeta (blocos). */
        public double radius = 71.0;
        /** Altura acima do chao em que a gravidade do planeta ainda puxa (o fim do Caminho da Serpente fica a ~16). */
        public double reach = 13.0;
        /** Inclinacao (graus, contando do topo) a partir da qual o corpo deita com a curva do planeta. No topo,
         *  onde fica a casa, anda normal. */
        public double tiltDegrees = 30.0;
    }

    public Planet planet = new Planet();

    /** Treinos da historia (5.3): botoes no dialogo dos mestres do DMZ e /dmztreino. */
    public static class Trials {
        /** false = os treinos novos nao comecam (os antigos continuam no agachar + clique direito do mestre). */
        public boolean enabled = true;
        /** Multiplica o TP de todos os treinos da historia (1 = normal). */
        public double rewardMultiplier = 1.0;
    }

    public Trials trials = new Trials();

    /** Quanto o poder de luta do jogador aparece multiplicado na tela (menu, HUD, rastreador). So a exibicao:
     *  as contas do jogo usam o numero original. 1 = como o DragonMineZ calcula. */
    public double playerBattlePowerMultiplier = 100.0;

    /** Mistico (stack do DMZ) por cima de uma forma soma o bonus dele em vez de multiplicar a melhor forma pela
     *  forma ativa (Ultra Ego + Mistico dava x195; fica x14,5, igual ao Mistico no corpo base). */
    public boolean mysticStackAdds = true;

    /** Poder de luta na tela sobe com a transformacao como no anime (SSJ x50 do poder base), sem mexer nos status. */
    public boolean formBattlePower = true;
    /**
     * Quanto cada forma multiplica o poder de luta mostrado ("grupo.forma" do DMZ; Kaioken e as outras de pilha
     * multiplicam por cima). Forma fora da lista fica com o aumento que o DMZ ja da. Numeros do anime onde ele
     * mostra (SSJ 50, SSJ2 100, SSJ3 400, Kaioken, Oozaru 10, SSJ4 4000); o resto e estimativa na mesma escada.
     */
    public java.util.Map<String, Double> formBattlePowerMultipliers = defaultFormBattlePower();

    public static java.util.Map<String, Double> defaultFormBattlePower() {
        java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
        // Saiyajin
        m.put("oozaru.oozaru", 10.0);
        m.put("oozaru.goldenoozaru", 500.0);
        m.put("oozaru.supersaiyan4", 4000.0);
        m.put("falseform.falsesupersaiyan", 20.0);
        m.put("ssgrades.supersaiyan", 50.0);
        m.put("ssgrades.supersaiyangrade2", 60.0);
        m.put("ssgrades.supersaiyangrade3", 75.0);
        m.put("supersaiyan.supersaiyanmastered", 55.0);
        m.put("supersaiyan.supersaiyan2", 100.0);
        m.put("supersaiyan.supersaiyan3", 400.0);
        m.put("supersaiyan.supersaiyan4", 4000.0);
        m.put("godritual.supersaiyangodritual", 2000.0);
        m.put("legendaryforms.ikari", 50.0);
        m.put("legendaryforms.ssjhybrid", 75.0);
        m.put("legendaryforms.ssjfullpower", 150.0);
        // Freeza: 530 mil na primeira forma, mais de 1 milhao na segunda, 120 milhoes no 100%
        m.put("evolutionforms.second", 2.0);
        m.put("evolutionforms.third", 4.0);
        m.put("evolutionforms.final", 100.0);
        m.put("evolutionforms.fullpower", 225.0);
        m.put("evolutionforms.fifth", 300.0);
        // Cell
        m.put("bioevolution.semiperfect", 4.0);
        m.put("bioevolution.perfect", 20.0);
        m.put("bioevolution.superperfect", 40.0);
        // Namekuseijin
        m.put("superforms.giant", 2.0);
        m.put("superforms.supernamekian", 50.0);
        // pilha: Kaioken exato; Supremo, Instinto e Ultra Ego por cima da forma
        m.put("kaioken.x2", 2.0);
        m.put("kaioken.x3", 3.0);
        m.put("kaioken.x4", 4.0);
        m.put("kaioken.x10", 10.0);
        m.put("kaioken.x20", 20.0);
        m.put("kaioken.x100", 100.0);
        m.put("ultimate.ultimate", 150.0);
        m.put("ultrainstinct.sign", 5000.0);
        m.put("ultrainstinct.mastered", 10000.0);
        m.put("instinctforms.sign", 5000.0);
        m.put("instinctforms.mastered", 10000.0);
        m.put("ultraego.sign", 5000.0);
        m.put("ultraego.mastered", 10000.0);
        return m;
    }

    private static List<Rule> defaultRules() {
        List<Rule> r = new ArrayList<>();
        // A ordem importa: a primeira regra que casar vence.
        // Principio do Goku na saga Black: o Blue e onde o controle mais compensa,
        // mas tambem e o mais dificil de dominar.
        // DMZ Sparking (Yami) e Dragon Block Noea (ButterJaffa): formas que nao caem bem nas regras genericas
        r.addAll(sparkingRules());
        r.addAll(noeaRules());
        r.add(new Rule("blue", 0.80, 0.10, 0.05, 2.0, 4));
        r.add(new Rule("god", 0.60, 0.08, 0.04, 1.5, 3));
        r.add(new Rule("instinctforms", 0.30, 0.06, 0.08, 2.5, 5));
        r.add(new Rule("egoforms", 0.30, 0.10, 0.02, 2.5, 5));
        r.add(new Rule("ultrainstinct", 0.30, 0.06, 0.08, 2.5, 5));
        r.add(new Rule("ultraego", 0.30, 0.10, 0.02, 2.5, 5));
        r.add(new Rule("kaioken", 0.15, 0.03, 0.01, 1.5, 2));
        r.add(new Rule("oozaru", 0.00, 0.00, 0.00, 1.0, 1));
        r.add(new Rule("supersaiyan4", 0.40, 0.06, 0.03, 1.5, 4));
        r.add(new Rule("supersaiyan3", 0.25, 0.08, 0.02, 1.75, 3));
        r.add(new Rule("supersaiyan2", 0.40, 0.07, 0.03, 1.25, 2));
        r.add(new Rule("mastered", 0.60, 0.05, 0.03, 0.75, 1));
        r.add(new Rule("grade", 0.20, 0.03, 0.01, 1.0, 1));
        r.add(new Rule("fullpower", 0.30, 0.06, 0.02, 1.25, 2));
        r.add(new Rule("ultimate", 0.45, 0.06, 0.03, 1.5, 3));
        return r;
    }

    // ------------------------------------------------------------------ carga

    public static final String FILE_NAME = "dmzkicontrol.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static volatile KiControlConfig instance = new KiControlConfig();

    public static KiControlConfig get() {
        return instance;
    }

    public static void load() {
        Path file = FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                KiControlConfig loaded = GSON.fromJson(reader, KiControlConfig.class);
                if (loaded != null) {
                    loaded.migrate();
                    loaded.fillMissing();
                    instance = loaded;
                    save(file, loaded); // grava campos novos de versoes futuras
                    return;
                }
            } catch (Exception e) {
                KiControlMod.LOGGER.error("Falha ao ler {}; usando valores padrao.", file, e);
                instance = new KiControlConfig();
                return; // nao sobrescreve o arquivo do usuario com erro de sintaxe
            }
        }
        instance = new KiControlConfig();
        save(file, instance);
    }

    private static void save(Path file, KiControlConfig cfg) {
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(cfg, writer);
        } catch (IOException e) {
            KiControlMod.LOGGER.error("Nao foi possivel escrever {}", file, e);
        }
    }

    /** Atualiza configs de versoes antigas sem perder o que o dono mudou. */
    private void migrate() {
        if (configVersion < 4) {
            // o selo agora usa a habilidade propria Aura Control em vez do "kicontrol" do DMZ
            if ("kicontrol".equalsIgnoreCase(requiredSkill)) requiredSkill = "aura_control";
            // niveis minimos do Aura Control nas regras padrao que o dono nao mudou
            Map<String, Integer> levels = new java.util.HashMap<>();
            for (Rule d : defaultRules()) levels.put(d.contains, d.minAuraLevel);
            if (rules != null) for (Rule r : rules) {
                if (r != null && r.contains != null && r.minAuraLevel <= 1 && levels.containsKey(r.contains)) r.minAuraLevel = levels.get(r.contains);
            }
            configVersion = 4;
        }
        if (configVersion < 6) {
            if (strain != null && Math.abs(strain.drainWeight - 0.5) < 1e-6) strain.drainWeight = 3.0;
            if (rules != null) {
                List<Rule> add = new ArrayList<>();
                for (Rule n : sparkingRules()) {
                    boolean has = false;
                    for (Rule r : rules) if (r != null && n.contains.equalsIgnoreCase(r.contains)) has = true;
                    if (!has) add.add(n);
                }
                rules.addAll(0, add);
            }
        }
        if (configVersion < 5) {
            // formas do Dragon Block Noea: entram no comeco (antes de "god"), so as que faltam
            if (rules != null) {
                List<Rule> add = new ArrayList<>();
                for (Rule n : noeaRules()) {
                    boolean has = false;
                    for (Rule r : rules) if (r != null && n.contains.equalsIgnoreCase(r.contains)) has = true;
                    if (!has) add.add(n);
                }
                rules.addAll(0, add);
            }
            configVersion = 5;
        }
        if (configVersion < 6) configVersion = 6;
        if (configVersion < 7) {
            // DMZ Sparking 1.5: sagas do Super com ids proprios e missoes renumeradas; troca so os padroes antigos
            if (auraLevelStoryRequirements != null) {
                Map<String, String> old = Map.of("3", "beerus_saga:7", "4", "black_saga:3", "5", "black_saga:7");
                Map<String, String> now = defaultStoryRequirements();
                for (Map.Entry<String, String> e : old.entrySet()) {
                    if (e.getValue().equals(auraLevelStoryRequirements.get(e.getKey()))) auraLevelStoryRequirements.put(e.getKey(), now.get(e.getKey()));
                }
            }
            configVersion = 7;
        }
        if (configVersion < 8) {
            // as cenas de transformacao voltam: completa na primeira vez, rapida (3 s) nas outras
            if (formScenes == null) formScenes = new FormScenes();
            formScenes.enabled = true;
            formScenes.firstTimeFull = true;
            formScenes.quick = true;
            configVersion = 8;
        }
        if (configVersion < 9) {
            if (story == null) story = new Story();
            configVersion = 9;
        }
        if (configVersion < 10) {
            // lutas mais rapidas: o 1,6 antigo deixava tudo arrastado
            if (encounters != null && Math.abs(encounters.slowMotion - 1.6) < 1e-6) encounters.slowMotion = 1.15;
            configVersion = 10;
        }
        if (configVersion < 11) {
            // cenas de transformacao desligadas: transformar volta a ser na hora, sem cena
            if (formScenes == null) formScenes = new FormScenes();
            formScenes.enabled = false;
            configVersion = 11;
        }
        if (configVersion < 12) {
            // lutas no tempo normal: a camera lenta deixava os golpes moles e fora do tempo do som
            if (encounters != null && Math.abs(encounters.slowMotion - 1.15) < 1e-6) encounters.slowMotion = 1.0;
            configVersion = 12;
        }
        if (configVersion < 13) {
            // historia bem mais dificil: chefes com 3x a vida e 2x o dano (so se o dono nao tinha mudado)
            if (story != null) {
                if (Math.abs(story.bossHealthMultiplier - 1.8) < 1e-6) story.bossHealthMultiplier = 3.0;
                if (Math.abs(story.bossDamageMultiplier - 1.5) < 1e-6) story.bossDamageMultiplier = 2.0;
            }
            configVersion = 13;
        }
        if (configVersion < 14) {
            // 4.40: curva de treino recalibrada pelo balanceamento medido (os chefes continuam 3x/2x, ganhos equilibrados)
            if (story != null) {
                java.util.Map<String, Double> old = new java.util.LinkedHashMap<>();
                old.put("saiyans", 1.9); old.put("namek", 3.1); old.put("androids", 2.1); old.put("cell_games", 1.35);
                old.put("buu", 1.5); old.put("beerus", 1.5); old.put("golden_frieza", 1.5);
                if (story.trainingGrowth == null || story.trainingGrowth.equals(old)) story.trainingGrowth = Story.defaultTrainingGrowth();
            }
            configVersion = 14;
        }
        if (configVersion < 15) {
            // 4.42: historia de ~30 h (o dono gosta do grind) - curva de treino mais curta
            if (story != null) {
                java.util.Map<String, Double> old = new java.util.LinkedHashMap<>();
                old.put("saiyans", 1.8); old.put("namek", 2.4); old.put("androids", 2.0); old.put("cell_games", 1.5);
                old.put("buu", 1.4); old.put("beerus", 1.5); old.put("golden_frieza", 1.5);
                if (story.trainingGrowth == null || story.trainingGrowth.equals(old)) story.trainingGrowth = Story.defaultTrainingGrowth();
            }
            configVersion = 15;
        }
        if (configVersion < 16) {
            // 4.44: a metropole nasce junto com o terreno e so em mundo novo; volta a ficar ligada (padrao)
            if (cities != null && cities.rings == 2) cities.megaCities = true;
            configVersion = 16;
        }
        if (configVersion < 17) {
            // 5.0: curva de treino sem paredes - prazos mais longos que levam ate o fim do arco seguinte, e dois prazos
            // novos (capsula medica e Mundo Sagrado). So troca o que ainda esta no padrao antigo.
            if (story != null) {
                java.util.Map<String, Double> g = new java.util.LinkedHashMap<>();
                g.put("saiyans", 1.35); g.put("namek", 1.55); g.put("androids", 1.4); g.put("cell_games", 1.2);
                g.put("buu", 1.2); g.put("beerus", 1.2); g.put("golden_frieza", 1.2);
                if (story.trainingGrowth == null || story.trainingGrowth.equals(g)) story.trainingGrowth = Story.defaultTrainingGrowth();
                java.util.Map<String, Double> c = new java.util.LinkedHashMap<>();
                c.put("saiyans", 10.0); c.put("namek", 10.0); c.put("androids", 4.0); c.put("cell_games", 6.0);
                c.put("buu", 4.0); c.put("beerus", 4.0); c.put("golden_frieza", 4.0);
                if (story.trainingBoostCap == null || story.trainingBoostCap.equals(c)) story.trainingBoostCap = Story.defaultTrainingBoostCap();
                java.util.Map<String, Double> d = new java.util.LinkedHashMap<>();
                d.put("saiyans", 5.0); d.put("namek", 2.5); d.put("androids", 6.0); d.put("cell_games", 3.0);
                d.put("buu", 6.0); d.put("beerus", 5.0); d.put("golden_frieza", 3.0);
                if (story.deadlineDays == null || story.deadlineDays.equals(d)) story.deadlineDays = Story.defaultDeadlineDays();
            }
            configVersion = 17;
        }
        if (configVersion < 18) {
            // 5.12: Instinto e Ultra Ego como formas normais ("instinctforms", "egoforms"): mesmas regras do selo,
            // antes da regra generica "mastered"
            if (rules != null) {
                int at = 0;
                for (int i = 0; i < rules.size(); i++) {
                    Rule r = rules.get(i);
                    if (r != null && "ultrainstinct".equalsIgnoreCase(r.contains)) { at = i; break; }
                }
                for (Rule n : List.of(new Rule("egoforms", 0.30, 0.10, 0.02, 2.5, 5), new Rule("instinctforms", 0.30, 0.06, 0.08, 2.5, 5))) {
                    boolean has = false;
                    for (Rule r : rules) if (r != null && n.contains.equalsIgnoreCase(r.contains)) has = true;
                    if (!has) rules.add(at, n);
                }
            }
            configVersion = 18;
        }
        // 5.30: poder de luta pela forma (campos novos; o fillMissing poe os padroes)
        if (configVersion < 19) configVersion = 19;
        if (configVersion < 20) {
            mysticStackAdds = true;
            configVersion = 20;
        }
    }

    private void fillMissing() {
        if (requiredSkill == null) requiredSkill = "";
        if (auraControlCosts == null || auraControlCosts.isEmpty()) auraControlCosts = new ArrayList<>(List.of(10000, 20000, 40000, 70000, 110000));
        if (auraControlTeacher == null) auraControlTeacher = "";
        if (auraControlTeachers == null) auraControlTeachers = new ArrayList<>();
        if (auraLevelStoryRequirements == null) auraLevelStoryRequirements = new LinkedHashMap<>();
        if (integrations == null) integrations = new Integrations();
        if (formBattlePowerMultipliers == null) formBattlePowerMultipliers = defaultFormBattlePower();
        for (java.util.Map.Entry<String, Double> e : defaultFormBattlePower().entrySet()) formBattlePowerMultipliers.putIfAbsent(e.getKey(), e.getValue());
        if (story == null) story = new Story();
        if (story.deadlineDays == null) story.deadlineDays = Story.defaultDeadlineDays();
        for (java.util.Map.Entry<String, Double> e : Story.defaultDeadlineDays().entrySet()) story.deadlineDays.putIfAbsent(e.getKey(), e.getValue());
        if (story.trainingGrowth == null) story.trainingGrowth = Story.defaultTrainingGrowth();
        for (java.util.Map.Entry<String, Double> e : Story.defaultTrainingGrowth().entrySet()) story.trainingGrowth.putIfAbsent(e.getKey(), e.getValue());
        if (story.trainingBoostCap == null) story.trainingBoostCap = Story.defaultTrainingBoostCap();
        for (java.util.Map.Entry<String, Double> e : Story.defaultTrainingBoostCap().entrySet()) story.trainingBoostCap.putIfAbsent(e.getKey(), e.getValue());
        if (combat == null) combat = new Combat();
        if (divineForms == null) divineForms = new DivineForms();
        if (textures == null) textures = new Textures();
        if (cities == null) cities = new Cities();
        if (trials == null) trials = new Trials();
        if (kiVision == null) kiVision = new KiVision();
        if (bubbles == null) bubbles = new Bubbles();
        if (movement == null) movement = new Movement();
        if (sagas == null) sagas = new Sagas();
        if (formScenes == null) formScenes = new FormScenes();
        if (formScenes.disabledForms == null) formScenes.disabledForms = new java.util.ArrayList<>();
        if (encounters == null) encounters = new Encounters();
        if (encounters.disabled == null) encounters.disabled = new java.util.ArrayList<>();
        encounters.maxPlayers = Math.max(1, Math.min(4, encounters.maxPlayers));
        if (auraControlRequiredSaga == null) auraControlRequiredSaga = "";
        if (auraLevelEfficiency == null || auraLevelEfficiency.isEmpty()) auraLevelEfficiency = new ArrayList<>(List.of(0.60, 0.70, 0.80, 0.90, 1.00));
        if (auraLevelTrainSpeed == null || auraLevelTrainSpeed.isEmpty()) auraLevelTrainSpeed = new ArrayList<>(List.of(1.00, 1.15, 1.30, 1.45, 1.60));
        if (auraLevelStrain == null || auraLevelStrain.isEmpty()) auraLevelStrain = new ArrayList<>(List.of(1.00, 0.90, 0.80, 0.70, 0.60));
        if (strain == null) strain = new Strain();
        if (mastery == null) mastery = new Mastery();
        if (cerealian == null) cerealian = new Cerealian();
        // 3.12 dava so 150 mil TP; agora igual ao desejo de TP do Porunga
        if (cerealian.toronboOtherRaceTp == 150000) cerealian.toronboOtherRaceTp = 5000000;
        if (burst == null) burst = new Burst();
        if (defaultTier == null) defaultTier = new Tier(0.35, 0.04, 0.02, 1.0);
        if (rules == null) rules = new ArrayList<>();
        if (forms == null) forms = new LinkedHashMap<>();
        Map<String, Tier> lower = new LinkedHashMap<>();
        forms.forEach((k, v) -> { if (k != null && v != null) lower.put(k.toLowerCase(Locale.ROOT), v); });
        forms = lower;
    }

    /** Valor da lista para o nivel (1 = primeiro item; nivel acima do tamanho usa o ultimo). */
    public static double perLevel(List<Double> list, int level, double fallback) {
        if (list == null || list.isEmpty() || level <= 0) return fallback;
        Double v = list.get(Math.min(level, list.size()) - 1);
        return v == null ? fallback : v;
    }

    public Tier tierFor(String formKey) {
        String k = formKey.toLowerCase(Locale.ROOT);
        Tier exact = forms.get(k);
        if (exact != null) return exact;
        for (Rule r : rules) {
            if (r != null && r.contains != null && !r.contains.isEmpty()
                    && k.contains(r.contains.toLowerCase(Locale.ROOT))) {
                return r;
            }
        }
        return defaultTier;
    }
}
