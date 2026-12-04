# DragonMineZ Evolution (mod id `dmzkicontrol`)

Addon do **DragonMineZ 2.2.1** para **Forge 1.20.1** (Forge 47.4.x, Java 17). O objetivo é publicar e monetizar.
Versão atual: **5.6.4** (`gradle.properties` → `mod_version`). A lista de recursos para o jogador está no `README.md`.

## Como o dono trabalha (respeitar sempre)
- Fala português. Textos curtos e diretos, sem cara de "texto de IA".
- **Fiel ao Dragon Ball**: nada inventado (fan-made) nem recurso duplicado. Exemplo: não refazer a câmera por cima do ombro do DMZ, que já existe.
- **Nada de falas na tela nem de texto/onomatopeia em japonês** nas cenas.
- Só assets gratuitos e com crédito (sons Kenney CC0, pacote HD do ZoneMC com permissão, sagas do DMZ Ultra com permissão).
- Quando ele diz "deixa que eu testo", entregar o jar e **não** assumir o PC dele.
- **Direitos autorais**: não desenhar nem "melhorar" o visual (modelo, textura, rosto, pixel art) de personagens conhecidos, como o Granolah, nem criar visual novo de forma de chefe.
  - Pode: trabalho técnico em modelo que já existe (separar ossos, animar, escala, hitbox, corrigir bug, usar o cabelo do DMZ).
  - Pode: transformação do jogador (stats, aura, cor de cabelo via DMZ, regras de desbloqueio) e integrar modelos que o dono ou outro modelador fornecer.

## Build, CI e instalação
- Cada push na `main` dispara o GitHub Actions "Build add-on jar":
  1. baixa o jar do DMZ do Modrinth para `libs/`, se faltar;
  2. roda `./gradlew build`;
  3. roda o teste da curadoria de formas;
  4. publica a release `v<mod_version>` com o `DragonMineZ-Evolution-<versão>.jar`.
- **Toda mudança sobe a versão** em `gradle.properties`, com commit em português no formato `4.x.y: o que mudou em linguagem de jogador`.
- Repositório: `jao18faca-dev/dmzkicontrol`.
- Baixar o jar: `gh release view v<ver> --json assets`, depois `gh api repos/jao18faca-dev/dmzkicontrol/releases/assets/<id> -H 'Accept: application/octet-stream' > jar`.
- Instância de teste (PC do dono, Windows, SKLauncher):
  - instalação "DragonMine123", Forge 47.4.28, mundo "testess";
  - o jar vai em `D:\Jogos\Mine\Pasta 7\mods\DragonMineZ-Evolution-5.0.0.jar` (era `-4.9.0.jar` até a 5.0, renomeado a pedido do dono). O nome do arquivo ficou fixo; o conteúdo é sobrescrito.
  - **Nunca sobrescrever o jar com o Minecraft aberto** (`Get-Process javaw`): o Forge carrega as classes aos poucos e o jogo trava com `NoClassDefFoundError` (aconteceu em 03/12/2026).
- Mods junto na instância: dmzsparking 1.5.1, Dragon Block Noea 1.2.2 (`noeabosses`, desde 04/12/2026; o espaço que vale é o dele), geckolib 4.8.4, curios, embeddium, ferritecore, c2me, jei, TerraBlender, xaero minimap/worldmap.

## Mapa do código (`src/main/java/com/dmzkicontrol/`)

| Pacote | O que faz |
|---|---|
| `encounter/` | Lutas cinematográficas com QTE (servidor). `EncounterDirector` roda as cenas; `EncScripts` tem os roteiros originais (Freeza, Cell, Boo, Beerus…); `EncSagaScripts` tem os 23 chefes novos até o Super Hero, mais o kit de trechos reutilizáveis; `EncDuo` põe os lances de dupla e de fusão em todas as lutas. |
| `client/encounter/` | Lado do cliente das lutas: `EncClient` (teclas/QTE), `EncCamera`, `EncFx` (efeitos, `bossBeam`/`bossBall` por chefe), `EncHud`, `EncBeams` (projéteis do DMZ como fantoches), `EncTransformCine`. |
| `client/anime/` | Cara de anime: `AnimeFx` (hitstop, jolt rígido), `AnimClock` (relógio de animação que pausa no hitstop) e `AnimeBackdrop` (fundo com linhas de velocidade). |
| `combat/` + `client/combat/` | Combate aberto fora das cenas: `CombatFlow` (zanzoken, perseguição, chefe some, choque de golpes) e `OpenCombat` (sequência jab/direto/gancho/chute/estômago + finalizações). |
| `planet/` + `client/planet/` | Gravidade no planeta do Senhor Kaio: `KaiPlanet` (zona e "para cima") e `PlanetClient` (física, câmera e modelo deitados na curva). |
| `training/`, `kaio/`, `kivision/` | Treinos: drones, esquiva do Piccolo, leite do Kame, Bubbles, venda nos olhos (visão de ki). |
| `trial/` + `client/trial/` | Treinos da história (5.3): motor (`Trials`, `Run`, `TrialFx`) e um arquivo por treino; HUD `TrialHud`; botões no diálogo do DMZ (`TrialTab`, `mixin/client/DmzTrialTabMixin`). |
| `cerealian/` | Raça Cerealiana, flechas, laser, Olho Cereal, Toronbo. |
| `race/` | `RaceInstaller` (Cerealiano, skills no `skills.json`) e `FutureSaiyanInstaller` (Saiyajin do Futuro). |
| `saga/`, `story/` | Sagas próprias (Moro, Granolah), inimigos, escala do Sparking, prazos e ajuste dos chefes. |
| `city/` | `MetroBuilder`: bairros em volta das cidades do Sparking. |
| `formscene/` | Cenas de transformação, hoje desligadas por config. |
| `compat/` | Curadoria de formas (`FormCurator`), compat com Sparking/Noea/DMZ Ultra, plugin de mixin. |
| `control/` | Selamento de Aura e Aura Control. |
| `mixin/`, `mixin/client/` | Mixins nas classes do DMZ. |
| `config/KiControlConfig` | `config/dmzkicontrol.json`, com `configVersion` e migração. |
| `client/lang/LangPatch` | Corrige nomes de formas no menu radial. |

Recursos:
- `src/main/resources/dmzkicontrol_sagas/`: sagas `s1_moro` e `s2_granolah`, 28 missões; a do Granolah libera depois da do Moro.
- `assets/dmzkicontrol/animations/cutscene.animation.json`:
  - `dbz_*`: `tools/animation/dbz_moves.py` (`merge_into`), sem canal de escala;
  - `mc_*` (socos/chutes de mocap CMU): `tools/animation/mocap_strikes.py build <cmu/data> <json>`, que imprime o tick de contato;
  - `rx_*` (reações à mão): `tools/animation/reactions.py <json>`;
  - prévia em PNG: `tools/animation/preview.py <json> <png> nome...`.
- Python: `py -3.12 -I` (numpy, scipy, matplotlib). Os BVH da CMU ficam fora do repo, em `C:/Users/Simpson gamer/dmz-mocap/cmu/data`.
- Sons: `tools/sounds/`.

## Motor das lutas (encounter)
- Estrutura de um roteiro (`EncScript`): Phase → Beat (`CINE` / `PROMPT` / `MASH` / `CHARGE`; `groups(SOLO|DUO|GROUP|FUSED)` faz a batida tocar só para aquele grupo, as outras pulam) → Cue (modo `EACH` / `TURN` / `ALL`; tecla `LEFT` / `RIGHT` / `UP` / `DOWN` / `JUMP` / `ATTACK` / `DODGE`) → Ev.
- Uma `Ev` pode ter: `fx`, `pose`, anim do chefe, `move` (`ABS` / `OFFSET` / `LANE` / `CLOSE` / `MIRROR` / `HOP` / `SWING` / `TO_ROLE`), `shake`, `impact`, `snd`, e `n(min,max)` para filtrar pelo número de jogadores.
- **Uma Ev guarda só um fx e uma anim de chefe.** Encadear dois `.fx()` faz o segundo sobrescrever o primeiro, então use duas evs.
- Câmera: `Shot(t, blend, from, r, u, f, at, ar, au, af, fov[, roll])`, com âncoras `boss` / `group` / `mid` / `me` / `p0` / `arena` (parada).
- Golpe que mataria o chefe é limitado em `tryStart`, para a cena da fase seguinte sempre tocar.
- `/dmzluta <chefe>` testa qualquer luta. Os apelidos estão em `command/EncounterCommand`: raditz, nappa, vegeta, oozaru, cui, dodoria, zarbon, zarbonmonstro, guldo, recoome, burter, jeice, ginyu, ginyugoku, freeza1, freeza3, a19, cellimperfeito, cellsemi, dabura, boogordo, freezadourado, hit, black, zamasu, jiren, broly, moro, gas, granolah, gamma, cellmax, além dos antigos.
- `/dmzluta parar` encerra.
- `/dmzviagem <cena>` testa as viagens da história (kaio, nave, namek, explosao, cratera, arena, torneio, palacio, terra); `/dmzprazo <id>` começa um prazo (e a viagem dele).
- `/dmzdemo` é o modo demonstração, para gravar trailer.

## Armadilhas técnicas já resolvidas (não repetir)
- **Câmera.** No `ViewportEvent.ComputeCameraAngles`, o `setAnglesInternal` do Forge não atualiza os vetores forward/up/left da `Camera`.
  - Calcule a base por `Quaternionf().rotationYXZ(-yaw, pitch, 0)`; já existe `EncCamera.basis(Camera)`.
  - Roll: view = Rz(roll)·Rx(pitch)·Ry(yaw+180).
- **GeckoLib 4.8.4.** `GeoRenderEvent.Entity.Pre/Post` tem `getPoseStack`. O Pre é cancelável e dispara antes das rotações. O `DMZPlayerRenderer` estende `GeoEntityRenderer`.
- **Mixins.**
  - Nas classes do DMZ use `@Pseudo` e `remap=false`.
  - Evite mixin em classe vanilla: não há refmap.
  - Listas em `dmzkicontrol.mixins.json` (common: `BattlePowerDisplayMixin`…; client: `DmzTextWrapMixin`…).
- **Hitstop e animação.**
  - Não fotografar ossos nem mudar `setAnimationSpeed` no meio da animação: o GeckoLib calcula o quadro por velocidade × tempo, e o golpe pula.
  - O congelamento pausa o relógio: `GeckoClockMixin` (redirect de `AnimationProcessor.tickAnimation` em `GeoModel.handleAnimations`) passa o tempo por `AnimClock`.
  - O servidor segura o chefe parado durante o congelamento (`Run.holdUntil`, `EncScript.stopTicks`).
  - Nada de escala nos ossos (era o efeito "massinha").
- **Física do jogador.** `Player.tick` repõe `noPhysics = isSpectator()` antes do `LivingTickEvent`. Por isso `KaiPlanet` religa o `noPhysics` toda tick, em prioridade LOWEST.
- **Poder de luta.** `StatsData.getBattlePowerExact()` do DMZ é multiplicado só na tela: só no thread "Render thread", por `playerBattlePowerMultiplier`, padrão 100. As contas do jogo não mudam.
- **Traduções.**
  - O DMZ baixa traduções ao vivo (`LiveTranslationManager`, pacote `dmz_live_translations` no topo). É de lá que vinham "Presságio" repetido e chaves cruas.
  - `LangPatch` usa `Language.inject` depois de cada reload e reaplica a cada 40 ticks.
- **Menu radial do DMZ.** `UtilityMenuScreen.drawLabel` chama `TextUtil.wrap`. O mixin `DmzTextWrapMixin` faz a quebra só entre palavras.
- **Planeta do Kaio.**
  - Esfera de raio 71, centro (59.5, 230, 1048.5) no Outro Mundo do DMZ.
  - Casca de terracota verde; nuvens não sólidas em y 256–270; o Caminho da Serpente termina em r≈87.
  - O servidor não confere colisão de quem está deitado na curva (`serverRelaxed`).
- **Valores do DMZ e do Sparking.**
  - BP dos chefes é int canônico, com teto de 2.1 bilhões.
  - Ids de chefes do Sparking: `dmzsparking:saga_*`, por exemplo `saga_rof_golden_frieza`, `saga_hit`, `saga_goku_black_rose`, `saga_zamasu_fused`, `saga_jiren_fp`, `saga_super_broly_lssj`, `saga_super_gamma2`, `saga_super_cell_max`.
  - Os nossos: `dmzkicontrol:saga_moro_full`, `saga_gas_berserk`, `saga_granolah`.
- **Comandos úteis.**
  - `/dmzquest finishsaga` (do DMZ) completa uma saga.
  - Os nossos: `/dmzcidade`, `/dmzbarriga` (corpo com partes), `/dmzhud`, `/dmzprazo`, `/dmzpronto`, `/dmzidade [anos|historia]`, `/dmzkicontrol reload|setform|mastery…`.

## Histórico recente (detalhe no `git log`)
- **4.17.x — combate aberto.**
  - Golpes novos `o_jab`, `o_cross`, `o_hook`, `o_kick`, `o_body` e finalizações `o_hammer`, `o_flying_kick`, `o_uppercut`. Saem no clique, direto no cliente.
  - Hitstop e jolt também em mobs comuns.
  - Revisão: zanzoken nunca dentro de parede (`safeSpot`), contra-ataque do chefe não vira choque, cena continua certa quando um jogador sai (`dropGone`).
- **4.18.0 — gravidade no planeta do Kaio.** Dá para andar em volta dele inteiro; câmera, mira e boneco acompanham a curva. Config `planet.*`.
- **4.18.1.**
  - Rajada desviada explode longe e de lado (`EncFx.missPoint`).
  - Apertar um pouco cedo conta como acerto.
  - Fundo de anime e brilhos alinhados com a câmera.
- **4.18.2 — poder de luta ×100 na tela.** Configurável.
- **4.19.0 — 23 lutas cinematográficas novas até o Super Hero, e as antigas melhoradas.**
  - Trechos novos: rosto/olhos em close, duelo de velocidade, golpes às cegas, agarra-e-arremessa, dreno, fúria, combo, choque de feixes ou esferas, Makankosappo.
  - Fx novos: `makanko_charge`, `makanko`, `boss_laser`.
- **4.19.1 — cenas de transformação desligadas.** `formScenes.enabled = false`, aplicado por migração no `configVersion` 11.
- **4.19.2 — nomes do menu radial corrigidos.** Ficam Instinto Presságio / Completo / Verdadeiro, Ego Presságio / Ultra Ego.
- **4.20.0 — golpes e reações.**
  - Hitstop pausa a animação em vez de congelar a pose; jolt rígido sem quique; sem escala nos ossos.
  - `slowMotion` padrão 1.0 (migração no `configVersion` 12).
  - Socos e chutes de mocap (`mc_*`) no `COMBO`; reações `rx_*` trocam `hit_recoil`, `base.flyback` de pancada e `base.block` curto (`EncScripts.reactions`).
- **4.21.0 — luta mais limpa e dinâmica (todas as lutas).**
  - `EncHud.impactFrames`: nível 1 sem clarão; nível 2 clarão curto e linhas de foco; quadro invertido/preto no máximo a cada 80 ticks.
  - `EncFx`: `impact_star` com clarão, onda e faíscas desenhadas; sem nuvem/`SWEEP_ATTACK`/`FLASH` do vanilla no golpe e no zanzoken.
  - `EncCamera`: `blend` 0 com ângulo > 35° ou câmera > 3,5 blocos vira corte seco (resto desliza no mínimo 8 ticks); alvo nos terços (`thirds`).
  - `EncScripts.spot`: círculo 3,4 × 1,9 e golpe forte ×2,1.
- **4.21.1 — correções do teste com o Raditz.**
  - Câmera: `unblock` tira quem está entre a câmera e o alvo (cabelo do Raditz, jogador de costas); folga maior em `outOfBodies`; por trás do chefe fica bem de lado (ox ≥ 2,2); `aboveGround`; `hide` com folga para o cabelo.
  - Golpes: pausa embutida no contato encurtada (`dbz_moves.tighten`, 0,04 s; volta 0,2 s); mocap com preparação curta (contato em 4–7 ticks); hitstop 2/3/5.
  - `AnimeBackdrop.pulseRare`: fundo azul só no impacto 3, no máximo a cada 100 ticks.
- **4.22.0 — QTEs novos e barra de vida do chefe.**
  - Sentir o ki (`Cue.sense()`, `MoveKind.SENSE`, `EncSagaScripts.speedDuel`): lado sorteado por `EncScript.senseKey(id da luta, fase, batida, deixa)`, igual nos dois lados; dica `EncHud.senseEdge` + `EncClient.senseSound` 10 ticks antes.
  - Combo em cadeia (`Cue.chain`, `EncScripts.chainCombo`): teclas por `EncScript.chainKey`; erro corta o resto (`Run.broken` no servidor, `EncClient.chainBroken` no cliente; deixa cortada volta `RES_NONE`).
  - `EncHud.bossBar`: vida do chefe no topo, com marcas das fases.
- **4.23.0 — a luta não para entre as teclas.**
  - `EncScripts.choreograph` (no `add()`, depois do `flyDash`): nos buracos das batidas PROMPT (sem aviso, golpe ou reação marcados) entram trocas de 16 ticks só visuais. Perto do chefe (`meleeSnippet`): jab defendido, choque de punhos, zanzoken com chute, chefe ataca e grupo devolve. Longe (`rangedSnippet`): rajadas.
  - Balanço parado: `EncClient.sway` e `EncounterDirector.bossSway` circulam o lugar depois de 14 ticks sem ordem de movimento (`lastMoveAt`/`lastBossMove`, zerados a cada batida).
  - Sentir o ki mostra a tecla na borda nos últimos 10 ticks.
- **4.23.1 — troca invisível e cortes nas trocas.** `meleeSnippet` caso 4: três saltos `OFFSET` que somam zero, choque em cada ponto. `snippetShot` corta para um plano de perfil (`mid`) se não há plano do roteiro dentro da troca, e volta copiando o plano ativo (`activeShot`). `Beat.addShot` ficou público.
- **4.24.0 — golpes e reações novos.** Mocap: `mc_jab2` (141_14, 1,27 s), `mc_front_kick_l` (141_14, 2,84 s), `mc_roundhouse_l` (135_11, 10,82 s), contato 4/8/7; o uppercut esquerdo (143_23) foi descartado na prévia. Reações à mão: `rx_ribs_right`/`rx_ribs_left` (dobra de lado) e `rx_chin` (cabeça para trás, ponta dos pés), no rodízio `LIGHT`. Trocas automáticas alternam os lados.
- **4.25.0 — chefe com golpes e reações de mocap.** `client/body/BossMoves`: lê as rotações `mc_*`/`rx_*` do `cutscene.animation.json` e põe nos ossos do chefe depois do DMZ (`DmzSagaBodyMixin`, antes do `AnimeFx`). Todos os 378 modelos de saga têm root > waist > head/braços e pernas no root, como o jogador. Conversão igual à do GeckoLib (`BakedAnimationsAdapter`): graus → rad, X e Y invertidos, somado ao `getInitialSnapshot`. Entra em 2 ticks, sai em 3, pausa no congelamento. `attack` → rodízio `STRIKES` (só socos se tem fx junto); `hurt_left/right/top/top2` → `rx_head_left/right`, `rx_chin`, `rx_gut` no lugar da reação do DMZ (`hurt_down` continua do DMZ).
- **4.25.1 — mocap no combate aberto.** `BossMoves.apply` vê o balanço (`swinging`, `swingTime <= 1`) de qualquer entidade de saga e toca um golpe (ignora se já houve ataque há ≤ 8 ticks, `LAST_ATTACK`). `OpenCombat.onHit`: `BossMoves.react` no acerto (rodízio) e `rx_stagger` na finalização.
- **4.25.2 — sincronia das trocas.** `boss("attack:mc_cross")` escolhe o golpe do chefe (o servidor só balança; `localBossAnim` ignora `attack*`). No chefe o contato vem ~2 ticks antes que no jogador (sem a transição do GeckoLib). Troca invisível com saltos a cada 8 ticks (`RUSH` = 24): o servidor move o chefe 3 ticks antes, então o próximo salto só sai depois do contato. Zanzoken com chute: volta do chefe em +15.
- **4.25.3 — jogador reage ao apanhar fora das cenas.** `ArmAnimDriver.hitReactions`: `hurtTime` no início, com um `Mob` a até 4 blocos, toca `rx_*` em rodízio (nada nas lutas: o roteiro cuida).
- **4.25.4 — passo no golpe do chefe.** `BossMoves` também põe a posição do root (`root.position` do arquivo, sem conversão: o GeckoLib aplica `setPosX(valor)` direto; somada ao `getInitialSnapshot().getOffset*`).
- **4.25.5 — vento do golpe do chefe.** `BossMoves.whoosh`: `enc.dash` (sintetizado, `tools/sounds`) baixo e agudo quando o golpe sai.
- **4.25.6 — vento nos golpes do jogador.** `BossMoves.whoosh` (público) também nos golpes `mc_*`/`dbz_*` das cenas (`EncClient.fire`) e no combo aberto (`OpenCombat`).
- **4.25.7 — chave `encounters.bossMocap`** (padrão true): false volta o chefe às animações do DMZ, sem jar novo.
- **4.25.8 — chefe defende nas trocas e troca nova a distância.** `boss("block")` → `rx_block_push` no chefe (`BossMoves.hurt`). `rangedSnippet` caso 3: duas rajadas, a primeira desviada no zanzoken (`dodge`), a segunda rebatida.
- **4.25.9 — chefe defende em todas as lutas.** `EncScripts.react`: ev do chefe com `deflect_spark` e sem `bossAnim` ganha `boss("block")`.
- **4.26.0 — mais golpes de mocap.** `mc_uppercut2` (90_16, 2,72 s; uppercut de corpo inteiro, contato 6 pela prévia), `mc_hook_l` (14_01, 24,24 s; contato 5), `mc_uppercut_l` (14_01, 19,79 s; contato 4). No `COMBO` e no rodízio do chefe.
- **4.26.1 — gestos do chefe.** `boss("attack:dmz")` mantém o balanço do DMZ (sem mocap): pisada do gigante, grito de poder (`aura_start`), explosão de ki ao carregar e a pegada pela perna. Lançar Hakai e Makankosappo: `attack:mc_cross`/`mc_cross2`.
- **4.26.2 — âncora de câmera `arena`.** `EncCamera.anchor`: ponto parado `world(0, lift, distance/2)`. A troca invisível usa plano aberto e parado nela (antes seguia o `mid`, que salta a cada choque).
- **4.26.3 — congelamento nas trocas.** Contatos das trocas automáticas (defesa, choque, chute do zanzoken, gancho) com `impact(1)` (2 ticks). Fica de fora a troca invisível: o servidor segura o chefe no congelamento e o salto seguinte atrasaria.
- **4.26.4 — tremor mais seco.** `EncHud.shakeOffset`: queda quadrática em 12 ticks (×1,25 no início), em vez de linear.
- **4.26.5 — chefe defende a rajada do grupo.** `rangedSnippet` caso 1: `boss("block")` junto da explosão.
- **4.26.6 — rajada rebatida ricocheteia.** `EncFx.settleBlasts`: `deflect_spark` em quem a rajada vai atingir (idade travel−4 a travel+2) faz ela sair de lado e para cima (`fate` 1); `burst`/`impact_star`/`explosion` faz ela sumir ali (`fate` 2). Antes passava reto pelo corpo por mais 10 ticks.
- **4.26.7 — rebatida no tempo certo.** O tapa do `deflect` sai 5 ticks depois da pose (0,16 s + 2 de transição): pose 5 antes da faísca. A esfera do chefe nas trocas sai 2 ticks depois do `attack:` (braço esticado), com voo mais curto.
- **4.26.8 — reação no jogador x jogador.** `OpenCombat.onHit`: vítima jogador → `ArmAnimDriver.react` (rodízio `rx_*`, `rx_stagger` na finalização; divide o `LAST_HIT` com o `hitReactions`). Antes só reagia com um mob perto.
- **4.26.9 — esfera do chefe sai do braço esticado (todas as lutas).** `EncFx.spawn(..., delay)`: `kiblast` do chefe em ev com `boss("attack")` puro (e `fxDur` ≥ 6) aparece 2 ticks depois e voa mais rápido; chega na mesma hora, então os QTEs não mudam. Só com `bossMocap` ligado.
- **4.26.10 — gestos sem soco.** Viraram `attack:dmz`: carga da explosão de ki (`boss_charge`), fúria (`rage`, 2 lugares), segurar a Genki Dama (`genki_clash`), pegada da saga (`grab`) e explosão de aura na derrota. `BossMoves.apply` não detecta o balanço do chefe da cena (`sceneBoss`): o balanço do servidor podia chegar antes do evento e soltar um soco.
- **4.26.11 — golpe do chefe chega na deixa.** `boss("attack:inN")`: o cliente escolhe do rodízio um golpe com contato em N±1 ticks (`BossMoves.CONTACT`, contato do jogador − 2). Usado nas deixas `tell(-3)`/`tell(-4)`/`tell(-1)`; antes um chute podia encostar 2–3 ticks depois da defesa.
- **4.26.12 — contra-ataque no tempo.** `attack:in2` no chefe quando o jogador erra (`onMiss(0)`, o recuo é em +2), na chegada do chefe e nos socos da surra (`EncSagaScripts`, golpe 2 ticks antes do `impact_star`; antes o soco saía junto e era um direto de rajada).
- **4.26.13 — investida com golpe no fim.** Na esquiva da investida (`EncScripts`, `ht = {28, 62, 96}`) o `attack` saiu do zanzoken em −16 e foi para `tell(-3)` com `attack:in3`.
- **4.26.14 — arremesso com o braço.** Soltar o jogador no fim do giro (`b.ev(44, BOSS)`, nos dois arquivos) virou `attack:dmz`: o rodízio podia sortear um chute.
- **4.26.15 — golpe rápido no combate aberto.** O balanço do chefe/inimigo fora das cenas toca `attack:in2` (jab, direto, gancho; contato em 1–3 ticks): o dano do Minecraft sai no tick do balanço e o chute chegava bem depois.
- **4.26.16 — rajada do jogador sai do braço.** `kiblast` de jogador em ev com `pose` (e `fxDur` ≥ 6) também aparece 2 ticks depois (transição da pose), chegando na mesma hora.
- **4.26.17 — tremor sem repique.** `EncHud.shake` calcula a sobra com a mesma queda quadrática do `shakeOffset` (estava linear: um tremor fraco no meio de um forte fazia a tela tremer mais de novo).
- **4.26.18 — guarda antes do golpe nas trocas.** `meleeSnippet` casos 0 e padrão: `base.block` 2 ticks antes da faísca (a pose leva 2 de transição).
- **4.26.19 — reação do chefe estala.** `BossMoves.Play.snap`: clipes `rx_*` entram em 1 tick (golpes continuam em 2).
- **4.27.0 — cada chefe luta como no anime.** Estilos na memória `dbz-fighting-styles`.
  - `encounter/BossStyle` (comum, chave = id da entidade): `giant`, `melee` (golpes do `attack:inN`), `shot` (gesto ao atirar: `attack` puro), `beam`, lances `close`/`far`.
  - `EncScripts.choreo` usa `piece(...)` com lances do anime (cauda, Death Beam, telecinese, pisada, varrida, raio pela boca, rugido, barreira, dois dedos, Double Sunday, lâmina, cuspe, pose de herói, dedo do Bills, olhar do Jiren, barriga de borracha, absorver, Salto Temporal) e do grupo (`FLIP_KICK`, `DROPKICK`, `SPIN_HEEL`, `SPIN_BACKFIST`, `CLASH`, `VOLLEY_BACK`), 6 ticks de respiro. Rodízio por luta (`s.id.hashCode`). Saiu a troca invisível e os snippets de boxe.
  - Clipes novos `tools/animation/signature_moves.py`: jogador `sx_flip_kick` (contato 20), `sx_spin_heel` 7, `sx_dropkick` 6, `sx_spin_backfist` 7, `sx_axe_kick` 8 (já com +2); chefe `bx_*` (contato em `BossMoves.CONTACT`).
  - `BossMoves`: `attack:inN` aceita contato −1..+4 e começa adiantado (`skip`, mistura pelo `born`); gigante troca `mc_*` por `bx_swat`/`bx_stomp`; cauda procedural (`tail`, onda no `bx_tail_whip`), boca do Oozaru (`jaw`, `boca1`/`boca2`), passo do root × pivô da cintura/12.
  - `stomps(..., move, contact)`: Oozaru/Cell Max `bx_stomp`, Nappa `bx_two_fingers`. Intro do Oozaru e do Cell Max com `bx_roar`. COMBO com `sx_*`.
- **4.28.0 — cada luta termina como no anime.** `encounter/EncFinales`: uma finalização por chefe no lugar de `combo()` (cadeia + rajada + rodada + martelo, igual em todas): `raditzHeadbutt`, `nappaKaioken`, `vegetaKaioken`, `ozaruCrush` (antes do Kienzan) + `ozaruFall`, `ginyuPoses`, `friezaTail`, `gohanBarrage` (3ª forma, no lugar da fúria), `friezaKienzanTail` (2ª forma, no lugar da fúria e do combo), `friezaSuperSaiyan` (forma final, `sx_flip_kick`), `cellSolarFlare`, `daburaSword`, `buuRubber`, `friezaBetrayal`, `hitDeathBlow`, `blackScythe`, `zamasuImmortal`, `brolyEraser`, `moroPlanet`, `gasEndure`, `granolahSniper`, `gammaHero`, `cellMaxHold`. `rage(p, dent, variante)`: 4 trincas de golpes (`RAGE`). `BossStyle.intro`: gesto do chefe na abertura (posto em `choreograph`). (As lutas antigas restantes ganharam finalização própria na 4.30.0.)

- **4.29.0 — viagens da história e história bem difícil.**
  - `story/StoryTrips`, ligado aos prazos (`StoryDeadlines.start`/`arrive`): ano dos Saiyajins no Planeta do Kaio (otherworld, topo do planeta); viagem a Namekusei na sala de gravidade da nave (overworld, piso em (24000, 296, 24000), raio 7, `gravity_device` do DMZ no meio, energia reposta a cada segundo pela capability FE); na chegada: cratera, Namekusei, Arena do Cell, Torneio (`StoryStages.sendTo`). O inimigo segurado vem 50 ticks depois do pouso (`RESUMMON`).
  - Namekusei explode: `saga_frieza_fp` vencido em Namek → relógio de `namekExplosionSeconds` (HUD `namek_blast`, `storyDays` 0 = mm:ss), explosões em volta; no fim, Palácio de Kami. Sair do planeta antes cancela.
  - Prazo novo `golden_frieza` (4 meses depois do Beerus, segura `dmzsparking:saga_rof_*`; "*" no fim do alvo = prefixo). `story.deadlineDays` por prazo. Spopovitch luta no Torneio.
  - História mais difícil: chefes 3× vida, 2× dano (migração `configVersion` 13, só se estava no padrão antigo 1,8/1,5).
- **4.30.0 — finalizações das lutas antigas e pilares que quebram.**
  - `EncFinales` no lugar do kit antigo (cadeia/rodada/rajada/martelo): `friezaFullPowerCatch` (Freeza 100%: segura 3 golpes, backfist giratório e soco no estômago), `cellGohanStill` (Cell Perfeito: Gohan segura 4 golpes sem se mexer, chute giratório e machado até o chão), `vegetaCrossCounter` (Vegeta Majin: 2 choques de punho e o cruzado ao mesmo tempo), `superBuuStretch` (braço esticado desviado, voadora que crava ele longe), `kidBuuBounce` (ricocheteia 4 vezes, machado, ele se refaz), `beerusFinger` (voadora parada no dedo e devolvida, fúria e o soco). `catchHit(q, t, i)`: chefe teleporta com `attack:in3`, guarda e faísca. O Cell Super Perfeito já não usava o kit.
  - `client/encounter/EncRocks`: pilares de pedra só desenhados (`renderSingleBlock`, AFTER_PARTICLES) atrás de cada raia (z = distância + 3–3,8, mais um em + 5,5) e atrás do chefe (z −3,6, −6,5, −7; não no gigante), no chão debaixo do ponto (até 18 blocos abaixo de origem + 4; nada se o espaço estiver tapado). Material pelo chão (areia → arenito, terracota, netherrack…; resto pedra com andesito; topo de grama/neve). Lutador a 0,4–4,5 blocos/tick (acima é zanzoken) que cruza um pilar quebra ele: pedaços com gravidade e quique, poeira do bloco, som de quebra + explosão baixa, `EncHud.shake(1.6)`. Arremessado por dentro de terreno de verdade solta poeira e pedras (o bloco fica). Pilar some se a câmera está a menos de raio + 2,6 dele. Config `encounters.arenaRocks`.
- **4.31.0 — a nave da Capsule Corp.** `story/CapsuleShip`: pega por reflexão o `ShipTemplate.interior()`/`exterior()` do Sparking (a viagem dele, `ShipVoyage.IN_SERVICE`, está desligada na 1.5.1 e não tem a dimensão de interiores; só o desenho é usado): esfera de raio 7 por dentro (piso em y −3, porta a oeste em x −7, `ENTRANCE` (−5, −2, 0), aparelho de gravidade + gerador + cabos) e 6,6 por fora (centro `EXTERIOR_CENTRE_Y` = 7 acima do chão, faixa de janelas, pernas, porta a oeste). Sem o Sparking: `simple()`. Viagem: centro em (24000, 300, 24000), limpa raio 9,5 (apaga a sala da 4.29), monta de novo se o aparelho sumiu; `shipDevice` achado no desenho. Chegada em Namekusei (`landShip`): uma nave por mundo (`Landed`, SavedData `dmzkicontrol_capsule_ship`), 10 blocos a leste do grupo, pernas descem até o chão (`legs`), grupo em fila na porta. `/dmzviagem namek` também pousa.
- **4.32.0 — Namekusei 1:1: lutas das Forças Especiais e dos capangas.** Comparação das sagas Saiyajin (16 missões do DMZ) e Namekusei (22 do DMZ + 10 do Sparking) com o anime: a sequência já bate; faltava a cena de cada luta. `EncSagaScripts`: `cui`, `dodoria`, `zarbon` (fase em 0,80: o DMZ troca pela `saga_zarbont1` no meio da vida), `zarbon_monster`, `guldo`, `recoome`, `burter`, `jeice`, `ginyu_goku`. `EncFinales`: `cuiBehind` (rajada acerta a imagem, cotovelada e rajada à queima-roupa), `dodoriaArmLock` (investida, braço torcido em MASH, foge e leva a rajada), `zarbonFace` (soco no rosto e a raiva), `zarbonMonsterEnd` (abraço de urso em MASH, soco que atravessa e rajada), `guldoChop` (mente que prende em MASH, golpe de mão por trás), `recoomeElbow` (pose do Ultra Fighting Bomber, cotovelada antes da explosão; errar = explosão), `burterOutrun` (imagens em volta, sentir o ki, chute nas costas), `jeiceCrusher` (Crusher Ball, foge e leva a rajada), `ginyuFrog` (rajada que morre na mão, Troca de Corpos desviada); `palmBlast` comum. `EncounterDirector.onGinyuDeath`: `dragonminez:namek_frog_ginyu` onde o Ginyu-Goku morre. `BossStyle`: estilos e poses das Forças Ginyu (`bx_hero_pose` na abertura). Oozaru: o rabo agora é cortado pela espada do Yajirobe por trás (o grupo atira no rosto para prender a atenção), sem o Kienzan. `/dmzluta`: cui, dodoria, zarbon, zarbonmonstro, guldo, recoome, burter, jeice, ginyugoku.

- **4.33.0 — lutas no cenário certo e destruição de verdade.**
  - Arena do Cell: o `ArenaPeace` do Sparking dá `discard` a cada 40 ticks em todo `Mob` não persistente dentro das arenas (+8) com jogador a até 128 blocos. Agora o chefe da cena (`start`), o do `/dmzluta` e todo inimigo de missão (`StoryStages.keepQuestEnemy`) ficam `setPersistenceRequired`. `onTestFinalize` libera o chefe de teste se alguém cancelar o `FinalizeSpawn` (o DMZ cancela monstro a 80 blocos de um mestre).
  - `/dmzluta` leva para o lugar do chefe antes (`StoryStages.stageKeyFor`/`atStageFor`/`sendTo`, começa 40 ticks depois). Vegeta e Oozaru na cratera; Cui, Dodoria e Zarbon em Namekusei.
  - `encounter/EncWreck`: lutador (chefe ou jogador) que anda 0,45–6 blocos/tick quebra os blocos que a caixa dele atravessa (caixa encolhida: pisar não quebra o piso); `impact` 3 abre cratera de raio 2,2 debaixo de quem apanhou (chão até 3 abaixo). Sem item, sem atualizar vizinhos (`UPDATE_CLIENTS`), pula bloco com block entity, líquido, indestrutível e de duas partes. Volta tudo `destructionRestoreSeconds` depois da luta (espera quem estiver dentro do buraco; desiste em 60 s); servidor fechando devolve na hora.

- **4.34.0 — idade pela história.** `story/StoryAge`: idade do Goku pela parte da história. Infância por missão: `classic_saga` (DMZ, 52) 12 → 13 na 13 → 15 na 31 → 18 na 47; `dball_saga` (Sparking antigo, 56) 13/37/52. Depois, `Span(from, to, ids…)` por saga, pela fração de missões completas (24–25 Saiyajin … 45 Super Hero, 52–53 GT). Vale a maior idade entre as sagas tocadas (missão aceita ou completa). Nada tocado e saga de infância existe = 12. Sem personagem ou modo história desligado = −1 (sem idade). Override em `PlayerPersisted.dmzkicontrol_age` (`/dmzidade`). Escala: ≤ 13 `childScale`, < 18 `teenScale`. `mixin/CharacterAgeMixin`: campo no `Character` do DMZ (`AgeScaled`) e RETURN em `getModelScalingFor` (desenho, colisão e olhos saem dali; formas com oozaru/ssj4 no nome ou modelo ficam de adulto, como o `YouthRules` do Sparking, que encolhe 0,65 só no GT/Daima). Servidor calcula a cada 20 ticks e repõe toda tick (`refreshDimensions` quando muda); `AgeS2C` (protocolo 10) para quem vê e para o próprio; `ClientAge` repõe toda tick no cliente. `DmzChildBodyMixin`: peito reto na criança (redirect de `getBoobScale` em `DMZPlayerModel.lambda$applyBoobScale$5` e `DMZCustomArmorLayer.resolveBoobScale`; o valor salvo não muda). `StatsAgeMixin`: "%s anos" em y 32 + offset na tela de status (nome em 19, raça em 46). Aviso na barra quando cresce.

- **4.35.0 — raça Saiyajin do Futuro (fan-made, pedido do dono em 04/12/2026).** `race/FutureSaiyanInstaller` (chamado no `RaceInstaller.runAll`): `races/futuresaiyan/` com `character.json` e `stats.json` copiados do Saiyajin do jogo (sem cauda, aura `#9FD8FF`, sem os custos de legendary/evildivine/beast/corrupted), `ssgrades`/`supersaiyan`/`godforms` copiados sem as formas de cauda (`supersaiyan4*`, `hairType` ssj4) e o grupo próprio `futureforms` (formType novo, `dmzkicontrol_defaults/races/futuresaiyan/forms/futureforms.json`): `sobrevivente` (`future_saga:3`, ×2), `desespero` (`future_saga:5`, ×3,4), `ultimaesperanca` (`future_saga:7`, ×5/5,2), `guardiaodotempo` (×6,6, aura god). `skills.json`: `futureforms` em `formSkills` + `skills.futureforms` (custos `futureSaiyan.formCosts`, só a raça) e a raça em toda habilidade só de `saiyan` (Instinto Superior, Ultra Ego), menos os grupos que ela não tem. `LangPatch`: chave `race.dragonminez.futuresaiyan.*` sem tradução usa a do `saiyan`. Visual só por cor/aura/tipo de cabelo do DMZ.

- **4.36.0 — mais formas do Saiyajin do Futuro e sem Marca Majin.** `futureforms` com 8 níveis: + `vingador` (×7,2, vermelho), `esperancaeterna` (×8, ssj3 branco, god), `paradoxo` (×8,8, verde-água), `alemdotempo` (×9,6, violeta-escuro); cada uma pede a anterior, sem saga. `FutureSaiyanInstaller.addNewForms`: acrescenta as que faltam no arquivo do dono (estado `futureFormsAdded` em `config/dmzkicontrol_state.json`) e completa os preços no `character.json` e no `skills.json` (`DEFAULT_COSTS`, config antiga com 4 preços completa com o padrão). Curadoria versão 7: `corruptedforms` (Marca Majin do Saiyajin) em `removeGroups`, a pedido do dono.

- **4.37.0 — dupla, fusão, sem ajudantes do Sparking, sem raças do Ultra.**
  - Motor: `Beat.groups` (bits `SOLO` 1, `DUO` 2, `GROUP` 4, `FUSED` 8; 0 = sempre). `EncounterDirector.beginBeat` (variante 0) pula batidas de outro grupo; `Run.group()`: `FUSED` se algum jogador é fusão líder (`Status.isFused && isFusionLeader`, `isFusion`), senão pelo número de jogadores. O cliente segue o índice que o servidor manda.
  - `EncDuo.weave` (primeiro em `EncScripts.add`): DUO na 1ª fase depois da abertura e no começo da última — `pincer` (um de cada lado, `sx_spin_heel` dos dois em ALL), `holdAndBlast` (p0 `clench` por trás, p1 `kame_charge`, MASH, `dmz_beam` quando p0 escapa) ou `doubleBeam` (`beamDuel` KAME; gigantes sempre); escolha por `id.hashCode() % 2`, e `pincer` se a última fase já tem `clench` (Raditz). FUSED na última fase: `fusionRush` (CINE de aura + 4 zanzokens com `sx_spin_heel`/`sx_spin_backfist`/`sx_axe_kick`/`dbz_flying_kick` e Kamehameha colado; gigante com posições ×2 e +3,2 de altura). Batidas com `groups` ficam fora do `choreograph`.
  - Fusão do DMZ: o parceiro vira espectador montado no líder (`FusionLogic.applyFusion`), já fica fora da cena. `EncClient`: espectador montado num lutador assiste com o papel dele (`S.watching`: sem teclas, sem `moveMine`, sem `moveLocal`, sem `EncTransformCine`).
  - `story/SparkingHelpers` + `mixin/SparkingAllyStepMixin` (HEAD de `AllyFight.step`, chamado por `SaiyanScenes`/`FriezaScenes`/`SuperScenes`): com inimigos na lista, o ajudante fica invisível, sem IA, invulnerável, sem nome (estado guardado na tag `dmzkicontrol_helper_hidden`) e o `step` devolve false; sem inimigos volta. Config `story.hideSparkingHelpers`.
  - `race/UltraRaceCleanup` (no `RaceInstaller.runAll`): sem o `dmzultra`, move `angel`, `fullbringer`, `makaijin`, `seiunjin`, `sekhari`, `soulreaper`, `taimujin` de `races/` para `_removidos_evolution/races`. Config `ultra.removeLeftoverRaces`. A `glind` é do DMZ e fica.

- **4.38.0 — câmera girando em mundo novo.** Causa achada em 04/12/2026: com o DMZ Sparking, enquanto `PlayerQuestData.isDifficultyChosen()` é false ("o mundo aguarda sua resposta"), o personagem fica preso e a câmera gira sem parar; escolher a dificuldade resolve (mundo 1 tinha HARD; mundos 2 e 3 não tinham escolha). `client/DifficultyPrompt`: com o Sparking, personagem criado, modo história ligado, alguma missão aceita ou feita e sem dificuldade, abre `DifficultyScreen.open(null)` do Sparking por reflexão; reabre a cada 45 s. Config `story.promptStoryDifficulty`. Corrigido o mixin do peito da criança: `DMZPlayerModel.lambda$applyBoobScale$5` é estático, então virou `DmzChildModelMixin` com redirect estático; a conta foi para `client/body/ChildBody`.

- **4.39.0 — curva de treino nos prazos.** `story/StoryTraining`: `begin` (no `StoryDeadlines.start`, ou na primeira TP de um prazo antigo) guarda `from` = `getTpCostTotalStats`, `target` = from × `trainingGrowth[id]` e `need` = soma de `getSingleStatCost` de from até target (amostrado em até 4.000 passos; compra manual desligada = sem curva), na tag `PlayerPersisted.dmzkicontrol_train`. `onTpGain` (`DMZEvent.TPGainEvent`, LOW): com prazo ativo, ritmo `want` = max(0,05, `StoryDeadlines.progress`) × need; atrás dele o ganho vira × min(cap, want / max(earned + ganho, need × 0,01)), teto `trainingBoostCap[id]`. Crescimento padrão pela força √(vida × dano) dos chefes das missões (DMZ + Sparking): Raditz 402 → Vegeta 755 (1,9); Vegeta → Ginyu 2366 (3,1); Mecha Freeza 11473 → Cell Semi 23597 (2,1); Cell Semi → Perfeito 31272 (1,35); Cell Super Perfeito 41711 → Boo Gordo 63253 (1,5); Beerus e Freeza Dourado 1,5. Tetos: Kaio e nave 10, Jogos do Cell 6, resto 4.

- **4.40.0 — balanceamento medido.** Modelo (scratchpad `sim/`, não versionado) com as fórmulas do DMZ lidas do bytecode: custo = 16 + 1,25·S − desconto (140 − S) até o joelho em 5% de 6×maxValue; dano corpo a corpo = 1 + STR·STR_scaling·release; vida = 20 + curva(VIT, scaling, max, 16000); defesa = RES·DEF_scaling com redução D/(3600 + D) até 50% (Guerreiro); TP de abate = 25% da vida, 2 por golpe; recompensas de missão em pontos de atributo (Clássico 567, Saiyajin 247, Freeza 825, Androides 1064, Boo 3410). Resultado: com 3×/2× por cima do Difícil, o Raditz pedia ~1040 de atributos contra ~730 de quem pula o Clássico (o dono e a dupla não passavam). Mudanças: `bossHealthMultiplier`/`bossDamageMultiplier` padrão 1,0 (migração `configVersion` 14, só se estava em 3/2); `SagaBossTuning` guarda `dmzk_tuned_hp` e reescala chefe antigo (sem a tag = 3,0) ao carregar; `trainingGrowth` 1,8/2,4/2,0/1,5/1,4 (migração se estava nos valores da 4.39); `TrainingKit.reward` passa por `StoryTraining.boost` (o treino do add-on conta na curva); `race/UnversedTune` (Unversed ~80% do especialista, só valores no padrão, todas as raças; `story.unversedRebalance`). Estimativa: Saiyajin → fim do Boo em ~11–12 h treinando nos prazos (Normal ou Difícil, solo ou dupla); sem treinar nos prazos, 50–80 h com paredes de 5–10 h (Androide 18, Cell Super Perfeito, Kid Boo).

- **4.41.0 — chefes 3×/2× de volta, ganhos equilibrados.** A 4.40 baixou os multiplicadores para 1; o dono quis manter 3×/2× ("gosto da dificuldade elevada, é só deixar os ganhos balanceados"). Padrão volta a 3/2 e a migração 14 não mexe neles. `story/StoryGains`: k = √(vida × dano) = 2,45 (`story.balancedGains`); TP × k (`TPGainEvent` em NORMAL, antes da curva em LOW; `TrainingKit` via `scale`, antes do `StoryTraining.boost`); recompensas `AttributesReward` + (k − 1)·amount (`QuestRewardClaimEvent` → `StatsData.grantAttributeReward`); compensação única no login (tag `PlayerPersisted.dmzkicontrol_gains`) só para quem já tinha personagem, dificuldade escolhida e missões feitas (personagem novo e Clássico esperando pagamento recebem pelo evento). Modelo: Raditz no Difícil 3×/2× pede ~1040; quem pula o Clássico começa com 20 + 567 × 1,25 × 2,45 ≈ 1760. Estimativa: Saiyajin → fim do Boo ~11 h treinando nos prazos; sem os prazos 45–50 h (paradas de 5–6 h no Androide 18 e Kid Boo).

- **4.42.0 — história de ~30 h.** O dono gosta do grind e quer ~30 h da saga Saiyajin ao fim do Boo. Varredura no modelo (scratchpad `sim/sweep.py`): curva com o crescimento de cada prazo elevado a 0,5 (`trainingGrowth` 1,35/1,55/1,4/1,2/1,2, migração `configVersion` 15 se estava nos valores da 4.40), TP × k^0,75 = 1,96 (`story.balancedGainsTpPower`), atributos de missão × k = 2,45 (`balancedGainsAttributePower`). Resultado no Difícil 3×/2×: 33,6 h sozinho (Saiyajin 3, Freeza 9,4, Androides 12,7, Boo 8,5), 28 h em dupla; maior parada 5–7 h antes do Kid Boo.

- **4.43.0 — metrópole desligada.** O dono viu a cidade "gerando infinitamente": era o `MetroBuilder` montando 24 bairros (2 anéis, cada bairro uma West City inteira, ~2.800 blocos) em volta da Central City conforme o jogador andava. `cities.megaCities` padrão false (migração `configVersion` 16 só se estava em true com rings 2). O que já foi construído fica. À parte, o Sparking registra `west_city_tiles` parado em 37/1521 chunks a cada 30 s (dele, não nosso).

- **4.44.0 — metrópole nasce com o mundo.** Pedido do dono: "se for pra fazer a mega metrópole, faz ser gerada ao criar o mundo". `MetroBuilder`: `Data.judged/worldgen` — mundo só tem metrópole se, no primeiro tick com esta versão, não tinha metrópoles e o tempo do mundo era < 1200 ticks. Planeja pelo Sparking (`com.yami.dmzsparking.origin.StructureSite.start(OVERWORLD, Town.key())` para cada `Cities.ALL`, por reflexão, a cada 600 ticks; a busca perto dos jogadores fica de reserva) em `addMetro`. Bairros alinhados aos chunks (`align`, sempre para fora da cidade): cada pedaço de 16×16 é um chunk. `ChunkEvent.Load` com `isNewChunk` põe o chunk numa fila (thread-safe por causa do C2ME); `placeNew` no tick coloca o pedaço daquele chunk. Nada é construído perto do jogador depois (o `build` antigo ficou sem uso). `megaCities` volta a true (migração 16 liga de novo se rings 2).

- **4.45.0 — espaço do Noea.** Pedido do dono: cápsula e voo alto vão para o espaço do Noea; Yardrat do Sparking na cápsula (Teletransporte). Noea: `DeepSpaceEvents.onPlayerTick` manda para `dmzsuper:space` quem está no overworld acima de y 500 (`DeepSpaceTravel.enterSpaceFromEarth`, com o gate da história). Sparking: `space/free` sobe floaters acima de 700 para `dmzsparking:space` (`SpaceFreeConfig.RISE`) e `travel/PodTakeover.takesOver(de, para)` assume a cápsula entre overworld/namek/vegeta pelo espaço dele. `compat/NoeaSpace` (com os dois mods e `integrations.noeaSpace`): `RISE.set(false)` no ServerAboutToStart; `mixin/SparkingPodTakeoverMixin` faz `takesOver` devolver false (a cápsula volta à viagem direta do DMZ). `data/dragonminez/spacepod/zzz_dmzkicontrol.json`: destino `evolution_yardrat` (`dmzsparking:yardrat`, 0,5 80 −33,5) liberado por `frieza_saga:15` ou pela marca do Sparking (os arquivos de destino só se somam; o `sparking_yardrat` fica preso à marca que vinha pelo espaço dele).

- **5.0.0 — Timing Update: curva de treino sem paredes.** (Saiu antes como 4.46.0; o dono chamou de 5.0. `release_name` em `gradle.properties` vai no título da Release.) O dono quis a dificuldade como estava (chefes 3×/2×) e só a curva melhor. O realismo do Noea (`RealisticProgression`: TP ×`storyTpGainMultiplier`, vida ×`storyEnemyHealthMultiplier` em todo `Enemy`) só vale com `RealisticModeSavedData.progression` (arquivo `data/noeabosses_realistic_mode.dat`), desligado nos mundos do dono. Modelo (scratchpad `sim/sim8.py`, `sim11.py`): na 4.42 o grind ficava em paredes de 3–7 h (Freeza base e 100%, A17, Kid Boo). Agora cada prazo leva até o fim do arco seguinte, e há dois prazos novos em `StoryDeadlines.WINDOWS`: `zenkai` (cápsula médica, gatilho `saga_ginyu_goku`, segura `saga_frieza_*`, 1 dia da história) e `kaioshin` (Mundo Sagrado, gatilho `saga_gotenks_ssj3`, segura Gohan Supremo e os Super Boo, 2 dias). Dias: nave 6, cápsula 6, Androides 18, Jogos do Cell 6, Boo 21, Mundo Sagrado 12. Crescimento 1,35/1,9/1,45/1,6/1,2/1,32/1,15; teto ×8 (Kaio 10, Beerus e Freeza Dourado 4). Migração `configVersion` 17 só troca o que estava no padrão da 4.42 (`trainingGrowth`, `trainingBoostCap`, `deadlineDays`); `fillMissing` completa chaves novas. Estimativa: ~28 h sozinho ou em dupla, nenhuma parede acima de 10 min.

- **5.0.1 — dupla, chão reto, câmera e efeitos (pedido do dono em 04/12/2026).**
  - Dupla: `EncScripts.tempo()` e a janela vinham da config de cada PC; com o `slowMotion`/`windowScale` diferentes no amigo, os roteiros dele tinham outro tempo. `EncStateS2C` leva `tempo`/`window` do servidor; `EncScripts.useServer` refaz os roteiros (`buildAll` troca os mapas inteiros; `reactionTurn` zera). `ready()` usa a janela escalada + `GRACE` + ping do jogador (`latency/50 + 2`, até 30). Protocolo do canal = versão do mod (era "10" desde a 4.34: jar antigo do amigo entrava). Log `[Lutas] teclas por jogador` no fim de cada fase (acertos, erros, sem resposta).
  - `encounter/EncFloor`: na primeira cena de um chefe, disco de raio `maxDist + 6` (gigante + 9; 12 a `flatArenaRadius`) em volta da origem: limpa 12 acima (gigante 20), piso com o material de baixo do chefe, enche até 4 abaixo; sem item, sem vizinhos, pula block entity/indestrutível/duas partes e posição com alguém. Fora no planeta do Kaio e em luta toda no ar. Volta `destructionRestoreSeconds + 3` s depois que o chefe morre (ou 10 min sem cena); servidor fechando devolve na hora. Não sobrevive a queda do servidor.
  - Câmera (`EncCamera`): olho/alvo suavizados (constante 1/14 s; corte seco e troca de batida com corte não suavizam); colisão encosta na hora e solta em 1/5 s. `pieceShot` sempre do mesmo lado e volta com blend 10; `REST` 6 → 16. `EncHud`: tremor com teto de 2,2°, roll ×0,3; impacto 3 = 1 tick invertido + clarão (sem preto/vermelho), no máximo a cada 120 ticks; impacto 2 mais leve.
  - `DifficultyPrompt`: abre sem esperar missão aceita (o mundo solo novo do amigo girava a câmera antes da primeira missão); reabre a cada 20 s.

- **5.1.0 — treinos na aba do Senhor Kaio.** Pedido do dono: a aba "Treinar" do Senhor Kaio só tinha o Clone de Sombra. No DMZ 2.2.1 a aba de cada mestre sai de `NpcDialogueContent.lambda$training$14` (Clone de Sombra + o minigame com `masterName` daquele mestre no `training.json`; o Kaio não tem nenhum). `mixin/client/DmzKaioTrainingTabMixin` (RETURN, `npcId` "kingkai") põe "Pegar o Bubbles" e "Acertar o Gregory" (`DialogueOption.of`), que fecham o diálogo e mandam `/dmzkaio bubbles|gregory` (`client/KaioTab`). `kaio/KaioTrainingCommand`: acha o `master_kaiosama` a até 24 blocos (op: 64, ou o próprio lugar). `kaio/GregoryTraining`: cria o `dmzsparking:saga_gregory` (NoAI, sem gravidade, invulnerável, tag `dmzkicontrol_gregory`, some se ficar salvo no mundo) e move ele no servidor: perto do jogador (3,6–6 blocos por nível) pula 5–9 blocos em arco (11–7 ticks), longe do jogador e a até 13 da casa; parado, pulinhos e canto (silverfish agudo). Um golpe (`AttackEntityEvent`, até 4,5 blocos) vence; rajadas não contam (`LivingAttackEvent` cancelado). Sem voar/dash/teletransporte, 60 s, 5 níveis, pede `BubblesTraining.levelDone ≥ 1`, descanso 10 min (falha 10 s), TP pelo `TrainingKit.reward` (1,5–3,5 pontos, 1ª vitória ×2). `release_name` ficou vazio (5.0 era o Timing Update).

- **5.2.0 — Torre Karin.** `training/karin/KarinTower`: no desenho `dragonminez:kamilookout` a escada é `dragonminez:invisible_ladder_block` (4 colunas em volta do pilar, 48 blocos) e termina numa sala fechada embaixo da plataforma do Karin (piso em +55, sem buraco; o resto só voando). Subida: agachar na escada a até 4 blocos do pé (dica na barra a cada 3 s) começa; termina no topo da escada (`ladTop + 0,5`) e o jogador vai para o piso ao lado do Karin (`arrive`). Falha: voar (`flying`, ou fora da escada e do chão 2,5 acima do último ponto de escalada), montado, salto > 6 blocos/tick, queda > 8 do mais alto, tempo (60/45/34/26/20 s). Toca `dragonminez:menu_music_9` ("Climbing The Tower") do meio da torre, volume 4, e para no fim (`ClientboundStopSoundPacket`). Marcas de 25/50/75% com sino e anel de `END_ROD`. Água Sagrada: agachar + clicar no Karin (cancela o diálogo do DMZ), pede `karin_climb_level ≥ 1`; o Karin fica NoAI e é movido no servidor pelos pontos livres da plataforma (`platform`, raio 11), pula 4–6 blocos quando o jogador chega a 2,8–4,8; golpe até 4 blocos ou encostar vence; ele volta ao lugar no fim. `/dmzkarin subida|agua` (op). TP por `TrainingKit.reward`.

- **5.2.1 — fuga de Namekusei com o Sparking.** O Sparking já tem a missão da fuga (`frieza_saga:16`: cena do planeta desabando, achar uma `SpacePodEntity` do DMZ a até 256 blocos, sentar e escolher a Terra; só a própria fuga conta, sem relógio). `StoryTrips`, com `AddonCompat.sparkingStory()`: o relógio de `namekExplosionSeconds` começa quando a missão 16 está aceita e o jogador está em Namekusei (uma vez por missão, `blastStarted`); não começa mais na morte do `saga_frieza_fp`; acaba ao sair do planeta ou quando a missão sai de aberta. No fim do tempo não há teleporte: `erupting` (0:00 piscando no HUD) e `erupt` (explosões perto e a cada 3 s 8% da vida, mínimo 1, com empurrão) até sair. Sem o Sparking continua igual à 4.29. `StoryStages.onJoin`: com a história do Sparking, missão `frieza_saga:*` ou `saiyan_saga:*` não é levada a outro lugar (o Sparking monta as Forças Ginyu na planície de Ajissa, com aliados em volta).

- **5.3.0 — 15 treinos novos da história nos mestres.** Pedido do dono: "pelo menos 15 elementos da história principal (correr no Caminho da Serpente) e uns treinos assim, polidos". Fora o que já existe no DMZ/Sparking (pesos/casco/capa, gravidade, Sala do Tempo, esferas, meditação, Yardrat) e a Torre Karin/Água Sagrada da 5.2.
  - Motor `trial/Trials`: sessão por jogador (`Run`: `begin`/`tick`/`points`/`cleanup`, ganchos de golpe, clique, clique em bloco, agachar), regras comuns (voo por `abilities.flying` e > 4 blocos no ar por 80 ticks, salto > 14 blocos/tick, mesmo mundo, queda sem dano, morte cancelada com 10% da vida e falha "down", dash do DMZ cancelado se `noDash`), HUD `TrialHudS2C` a cada 5 ticks, fim com título, chat e `TrainingKit.reward` (1ª vitória do nível ×1,5; `trials.rewardMultiplier`). Nível vencido e recorde (ticks) em `PlayerPersisted.dmzkicontrol.trial_<id>` / `_best`. Enfeites (`BLOCK_DISPLAY`, `ITEM_DISPLAY`, `INTERACTION` com tag `dmzk_trial`) somem no fim e ao carregar do disco.
  - Botões: `DmzTrialTabMixin` (RETURN em `NpcDialogueContent.lambda$training$14` e `rootOptions`; ids do DMZ `roshi`, `piccolo`, `goku`, `gohan`, `krillin`, `oldkai`, `kingkai` na aba; `enma`, `karin` e `popo`, que estão em `TEXT_MASTERS` e não têm aba, na lista principal) → `/dmztreino <id>` (jogador a até 24 blocos do mestre; op 64 ou qualquer lugar, com nível). `TrainingFx`: `extra` das rajadas escolhe a cor (1 Genki Dama, 2 azul).
  - Treinos: `SnakeWay` (Outro Mundo do DMZ, estrada de z 71 a 996 tirada das regiões `data/dragonminez/regions/otherworld`, 23 pontos, `FLOOR` por 10 de z; queda = 8 abaixo do chão → 32 ticks e volta ao último ponto, −20 s e +20 s no recorde), `GenkiDama` (fonte que brilha: bicho, folha, flor, grama; agachado, parado, olhando a até 14°; alvo a 26 blocos; soltar o agachar mirando a até 18°), `UltraDivineWater` (consciência 700, queda contínua + ondas, agachar +58−4·nível), `RoshiStone`, `RoshiField` (retângulo de grama/terra, socos de mão vazia, volta em 40 s), `RoshiLake` (círculo de água raio 7+nível, 2–3 voltas), `RoshiWork`, `GokuFish` (`dragonminez:giant_fish`, NoAI quando agarrado), `GohanSurvival` (raio 36, `dino1`/`sabertooth`/`dino2`, maçãs), `ShipRebound` (esferas refletidas numa esfera de raio 6,5 + piso), `FullPower` (`hasActiveForm`, ×1,5 em `dragonminez:time_chamber`), `TimeChamberWalk` (Mr. Popo; ida e volta de 90+15·nível blocos; ciclo de 400 ticks: calor 160 com `causeFoodExhaustion`, frio 200–360 com `setTicksFrozen` subindo se não corre, o dano de congelar é o do Minecraft), `LearnToFly`, `HideKi` (`dragonminez:lockon` como rastreador, `saga_friezasoldier01` NoAI passando no céu), `ZSword` (`dragonminez:z_sword` como enfeite; pedras e Katchin = bloco de netherite). Entrega de leite e Esquiva do Piccolo também na aba (`MilkRun.begin`, `PiccoloDodge.begin`).

- **5.4.0 — habilidades pela história.** Pedido do dono: ganhar voo, sentir o ki etc. nas sagas, 1:1, em vez de comprar no mestre. `story/SagaSkills`: tabela missão (`sagaQuestKey`) → habilidade/nível; a cada 40 ticks, missão completa e nível menor → `StatsData.grantSkillLevel` + `ProgressionSyncS2C` (como o `SkillsCommand` do DMZ) e aviso no chat. Classico 7 corrida/salto 1, 30 nível 2, 31 `afterimage`, 46 `fly`/`kisense`/`kicontrol`/`meditation`; Saiyajin 10 `kaioken`/`spiritbomb`/`kisense` 2, 12 `kaioken` 2; Freeza 14 `kaioken` 3, 18 `potentialunlock`; Androides 2 `instant_transmission`; Boo 36 `fly` 2, 39 `fusion`. Todas abertas a todas as raças no `skills.json`. A compra no mestre continua (níveis acima). Config `story.sagaSkills`.
- **5.5.0 — gravidade da nave e loja travada.** O dono viu a gravidade da nave rumo a Namek sem funcionar: o `GravityDeviceBlockEntity` do DMZ só registra a zona com `active` (menu), energia e `roomValid` (flood-fill de passáveis entre `deviceMinRoomSize` 5 e `deviceMaxRoomSize` 25; a porta da nave abre para o céu, então vaza). `StoryTrips.shipGravity`: registra direto `GravityDeviceManager.register(lvl, SHIP, AABB(SHIP).inflate(7), g)` com alguém a até 7,5 do centro (chave = SHIP, separada da do aparelho); começa em 10x, sobe 10x a cada 15 s se todos a bordo têm `GravityLogic.getNetGravity` ≤ 40 (g − resistência), teto 10x + 10x por décimo do prazo `namek` (100x no fim); aviso na barra e som. Sem ninguém, `unregister`. Config `story.shipGravity`. Loja: `mixin/SkillShopStoryLockMixin` (HEAD de `UpdateSkillC2S.lambda$handle$0`, fora `TOGGLE`) → `SagaSkills.blockPurchase`: nível que a tabela dá numa missão ainda não feita não é vendido; mensagem com o lugar (`story.dmzkicontrol.skillwhere.<saga>.<n>`). `SagaSkills.done`: missão feita ou a missão 1 de uma saga seguinte feita (quem pula o Clássico). Config `story.sagaSkillsOnlyStory`.

- **5.5.1 — quicar na parede e no chão (combate aberto).** `combat/SmashBounce`: o golpe pesado (`CombatFlow.onDealt`, finalização) chama `track` (só mob; o voo do jogador é do cliente dele), 60 ticks. `LivingTickEvent` (antes do movimento): `horizontalCollision` com velocidade guardada > 0,55 = parede (eixo pela velocidade que zerou), `onGround` com queda/arrasto > 0,32 = chão; uma vez cada. Rachaduras só desenhadas (`destroyBlockProgress`, id por bloco a partir de 0x7D000000, disco no plano da batida, estágio 9 no centro), somem em 6 s; poeira do bloco, explosão, som de quebra + `enc.heavy`. Volta quicando para longe da parede (0,32 + 0,22·força, +0,28 para cima) ou para cima no chão; lentidão 22 ticks escondida; `CombatFlow.reopenChase` (dash persegue de novo por 20 ticks); `ComboHitS2C.BOUNCE` (cliente: `rx_stagger`, tranco, congela só ele, fundo raro) e `CombatFxS2C.SMASH` para quem bateu. Liga com `combat.impactFeel`. A defesa perfeita e o combo leve/pesado ficaram de fora: o DMZ já tem parry e `ComboState`.
- **5.6.0 — planeta do Kaio com 10x, Caminho da Serpente na história, mais habilidades.** `KaiPlanet.onServerTick` (a cada 100 ticks): zona `GravityDeviceManager.register(otherworld, centro, AABB(centro).inflate(radius + reach), planet.dmzGravity)` (padrão 10; ≤ 1 desliga). `StoryTrips.toSnakeWay`: o prazo `saiyans` começa com `Trials.start(sp, snake_way, null, null, true, 1)` (palácio do Enma), senão `toKaio`; config `story.snakeWayTrip`. `SagaSkills`: + `kamehameha` em `classic_saga:6`, `potentialunlock` 3 no Grande Patriarca e 10 em `buu_saga:40` (Velho Kaioshin).
- **5.6.1 — Kaioken e Genki Dama pelos treinos do Kaio.** `SagaSkills.Grant.alt`: `kaioken` 1 também com `GregoryTraining.levelDone ≥ 1`, `spiritbomb` com `Trials.cleared(genki_dama) ≥ 1`, `fly` 2 com `learn_to_fly`; a missão continua valendo para quem não treinou.
- **5.6.2 — Kaioken do anime e guia do Sparking.** Formas do Kaioken do DMZ (`forms/kaioken.json`): nível 1 x2, 2 x3, 3 x4, 4 x10, 5 x20, 6 x100. `SagaSkills`: nível 3 em `saiyan_saga:11` (x3/x4 contra o Vegeta), 5 em `frieza_saga:14` (x10/x20); `spiritbomb_super` em `buu_saga:34`. Lang `gui.dmzsparking.menu.now.guide.bridge|chapter.dmzkicontrol_s1_moro|s2_granolah` (o `SelfTest` "d3 guide" do Sparking reclamava).
- **5.6.3 — sem gravidade duplicada no Kaio.** O DMZ já põe `npcGravityValue` (10x) a até `npcGravityRange` (100) blocos do `MasterKaiosamaEntity` (`GravityLogic.getNpcGravity`); a zona da 5.6.0 (`KaiPlanet.onServerTick`, `planet.dmzGravity`) saiu.
- **5.6.4 — Espada Z sem travar.** A `buu_saga:24` do DMZ (Espada Z) tem requisito `SKILL potentialunlock minLevel 10`; com a loja travada até a 40 ninguém passava. `potentialunlock` 10 agora vem no fim da `buu_saga:23`. Missões do DMZ com `SKILL` (varrido em `world/dragonminez/quests`): só essa como requisito; `fly` 1 é objetivo da `buu_saga:36`.

## Ainda não testado no jogo (o dono vai testar)
- 5.6.2: guia do Sparking (página Agora) mostrando o texto das sagas do Moro e do Granolah; Kaioken x4 depois do Vegeta, x20 depois do Freeza; Genki Dama Gigante.
- 5.6.1: Kaioken ao vencer o Gregory, Genki Dama ao vencer o treino dela, Voo 2 no treino do Gohan.
- 5.6.0: começo do prazo dos Saiyajins no Enma com o treino do Caminho, Kamehameha no Mestre Kame, Poder Oculto 3/10.
- 5.5.1: inimigo arremessado batendo em parede e chão (rachaduras somem, volta quicando, perseguição de novo), sem falso choque ao andar encostado.
- 5.5.0: gravidade na nave (10x ao entrar, subindo com o prazo, aviso na barra, efeito do DMZ de gravidade), loja do mestre recusando Voo/Kaioken etc. antes da missão, quem pulou o Clássico recebendo Voo.
- 5.4.0: habilidades chegando nas missões (aviso no chat, menu de habilidades do DMZ atualizado), mundo antigo recebendo ao entrar, dupla.
- 5.2.1: fuga de Namekusei com o Sparking (relógio ao aceitar a missão 16, explosões depois do tempo sem matar, relógio some ao sair na cápsula), Forças Ginyu e Freeza no lugar do Sparking.
- 5.3.0: botões nas abas Treinar (e na lista do Enma, do Karin e do Mr. Popo), HUD, e cada treino: Caminho da Serpente (pontos, queda, chegada), Genki Dama (fontes, esfera, arremesso), Água Ultra Divina, pedra, campo (volta ao normal), lago, obra, peixe gigante, rajadas da nave, transformado o tempo todo, sozinho na natureza (dinossauros caçando), aprender a voar, esconder o ki (soldado no céu), Sala do Espírito e do Tempo (calor, frio, congelar), Espada Z (espada na pedra, pedras, Katchin).
- 5.2.0: Torre Karin — dica e início na escada, cronômetro, música, falha ao voar (sem falso positivo na escada), saída no piso ao lado do Karin, Água Sagrada (pulos do Karin na plataforma, diálogo do DMZ não abrindo com agachar+clique, Karin voltando ao lugar).
- 5.1.0: botões "Pegar o Bubbles" e "Acertar o Gregory" na aba Treinar do Senhor Kaio, pulos do Gregory (suavidade no cliente, chão do planeta, telhado da casa), golpe que vence, mensagens e TP.
- 5.0.1: dupla (log `teclas por jogador`, os dois acertando), chão reto (aparece, some depois do chefe), câmera suave e sem pulo na parede, efeitos de impacto, tela de dificuldade em mundo novo, jar de versão diferente barrado.
- 5.0.0: prazos novos (cápsula médica depois do Ginyu-Goku, Mundo Sagrado depois do Gotenks SSJ3) segurando o Freeza e o Super Boo, prazos mais longos, ganho de TP no ritmo (×8), chegar no Freeza, no A17 e no Kid Boo sem parede.
- Combate aberto 4.17 e o jolt.
- Gravidade do planeta: sinal do roll, câmera, física, puxão do servidor, corpo na visão em primeira pessoa do DMZ.
- Correções da 4.18.1 e o multiplicador de BP.
- As 23 lutas novas e as melhoradas: tempos, enquadramentos, tamanho dos chefes.
- Cenas de transformação desligadas e nomes do menu radial.
- 4.20: pausa da animação no hitstop, golpes de mocap (alcance e contato), reações.
- 4.21: cortes secos, terços, efeitos de impacto novos, arena maior na troca de golpes.
- 4.21.1/4.22: câmera sem cabelo/chão, golpes sem pausa embutida, Sentir o ki, Combo em cadeia, barra de vida.
- 4.23: coreografia entre as deixas, balanço parado, tecla do Sentir o ki.
- 4.24: golpes `mc_jab2`, `mc_front_kick_l`, `mc_roundhouse_l`; reações `rx_ribs_*`, `rx_chin`.
- 4.25: chefe com golpes `mc_*` e reações `rx_*` (sinais dos eixos, cotovelo/joelho retos, mistura de entrada e saída).
- 4.25.1–4.26.1: mocap do chefe e reação do jogador no combate aberto, passo do root no chefe, vento dos golpes, defesa do chefe (`block`), troca a distância nova, golpes `mc_uppercut2`/`mc_hook_l`/`mc_uppercut_l`, gestos `attack:dmz`. Se o chefe ficar estranho em algum modelo: `encounters.bossMocap = false`.
- 4.45.0: voo alto e cápsula indo para o espaço do Noea (e não para o do Sparking), menu da cápsula viajando direto, Yardrat no menu depois do Freeza.
- 4.44.0: metrópole em mundo novo (bairros aparecendo com o terreno, sem buraco perto da cidade, mundo velho sem metrópole).
- 4.42.0: ritmo de ~30 h (TP ×1,96, curva mais curta).
- 4.41.0: TP e atributos de missão ×2,45, compensação no login (mensagem), Raditz 3×/2× passável depois de pular o Clássico.
- 4.40.0: Raditz passável no Difícil depois de pular o Clássico (sozinho e em dupla), chefe antigo com vida corrigida, treino de drones contando na curva, Unversed mais forte.
- 4.39.0: curva de treino (mensagem no começo do prazo, TP rendendo mais quando atrás do ritmo, aviso de treino completo, chegar em Namekusei forte o bastante para as Forças Ginyu).
- 4.38.0: tela de dificuldade abrindo sozinha em mundo novo (e reabrindo), peito reto da criança no modelo.
- 4.37.0: lances de dupla (2 jogadores) em todas as lutas, lance da fusão e o parceiro assistindo pela câmera, ajudantes do Sparking escondidos e voltando no fim, raças do Ultra fora da criação (e personagem que era de uma delas).
- 4.36.0: formas 5–8 do Saiyajin do Futuro (no arquivo de quem já tinha a 4.35, preços), Marca Majin sumida do Saiyajin.
- 4.35.0: raça Saiyajin do Futuro (aparece na criação, sem cauda, formas do Saiyajin copiadas, Poder do Futuro na árvore de formas e no menu radial, nomes das formas, preços, Ultra Instinto/Ultra Ego liberados).
- 4.34.0: idade pela história (criança no começo do Dragon Ball, tamanho, caixa de colisão, câmera, peito reto, Oozaru grande, idade na tela de status, crescer ao passar de fase, outros jogadores vendo o tamanho certo); junto do Dragon Block Noea (que também mexe no `Character`).
- 4.33.0: chefe que não some na Arena do Cell, `/dmzluta` indo para o lugar certo, destruição (paredes, piso, crateras) e a volta do lugar depois da luta; regra de fora do ringue do Sparking no Cell da missão.
- 4.32.0: lutas do Cui, Dodoria, Zarbon (as duas formas e se a cena toca antes da troca), Guldo, Recoome, Burter, Jeice, Ginyu-Goku e o sapo; rabo do Oozaru pela espada.
- 4.31.0: nave da Capsule Corp por dentro (viagem) e pousada em Namekusei (desenho do Sparking, terreno, pernas, porta, aparelho carregado).
- 4.30.0: finalizações do Freeza 100%, Cell Perfeito, Vegeta Majin, Super Boo, Kid Boo e Bills; pilares da arena (lugar, material, quebra, câmera dentro do pilar).
- 4.29.0: viagens (Kaio, nave, pouso em Namek, explosão de Namek, Arena, Torneio), carga do aparelho de gravidade na nave, prazo do Freeza Dourado, chefes 3×/2×.
- 4.28.0: finalizações por chefe (todas as 23 + Freeza 2ª forma e forma final), variantes da fúria, gesto de abertura.
- 4.27.0: lances do anime por chefe, cauda e boca procedurais, golpes `sx_*` (mortais, voadora), gigante sem soco.
- 4.26.2–4.26.19: câmera parada da troca invisível, congelamento nas trocas, tremor seco, ricochete da rajada rebatida, esfera saindo do braço esticado, reação no PvP, `attack:inN` nas deixas e no combate aberto, gestos sem soco.

## Limitações conhecidas
- Só o Cell tem corpo com partes (a barriga afunda no soco).
- Feixe do jogador é sempre azul (KAME).
- Esferas grandes usam o mesmo efeito.
- Mob vanilla não congela no hitstop; só amassa e tomba.

## Ideias pendentes (oferecidas, não confirmadas)
- Cabelo do DMZ nos nossos chefes; separar ossos do Granolah e do Gas para deformar.
- Transformações novas do jogador, sempre canônicas.
- Combate:
  - ramificação de combo leve/pesado;
  - defesa perfeita;
  - inimigos mais espertos;
  - quicar na parede e no chão.
- Cidades: preencher os lotes e dar vida às ruas.
- Publicação:
  - trailer com `/dmzdemo`;
  - página do mod e créditos;
  - confirmar com o ZoneMC a permissão para monetizar.
