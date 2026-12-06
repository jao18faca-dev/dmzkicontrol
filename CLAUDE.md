# CLAUDE.md — DragonMineZ Evolution (`dmzkicontrol`)

Addon do **DragonMineZ 2.2.1** · Minecraft Forge 1.20.1 (47.4.x) · Java 17.
Repositório: `jao18faca-dev/dmzkicontrol`. Versão atual: `mod_version` em `gradle.properties` (não confie em número escrito em texto). Recursos para o jogador: `README.md`.
Objetivo: **publicar e monetizar**. Por isso licença e crédito de asset contam (seção 2).

Detalhe técnico e histórico por versão, "Ainda não testado", limitações e ideias: **`HISTORICO.md`**. É consulta, não leitura obrigatória: abra só a parte da área em que vai mexer (busque pelo nome da classe ou da versão).

---

## 0. Como trabalhar aqui

- Gaste o raciocínio onde compensa: matemática de eixos, ordem de ticks, sincronia cliente/servidor, mixin, conversão de animação. Na resposta, a conclusão, não o caminho.
- Antes de mexer numa área, leia o código atual dela e a entrada do `HISTORICO.md`. Quase toda armadilha deste projeto já foi paga uma vez.
- Nome que você não conferiu (classe, método, evento, osso, animação, efeito, chave de lang) se confere no código, nos `.animation.json`/`.geo.json` ou no jar (`libs/dragonminez-2.2.1.jar`, `unzip -p`). Se não der para conferir, pergunte uma coisa só.
- O projeto é maduro. Não refaça auditoria geral: audite só a área tocada. Não reimplemente o que o histórico dá como feito sem ler o código de hoje.
- **Trabalho com Claude e Copilot:** use worktrees/branches separadas, confira `git status` e o diff antes de editar, e não trabalhe nos mesmos arquivos ao mesmo tempo. Faça o handoff por commit ou diff; quem recebe lê as mudanças e não presume que o outro agente compilou, testou ou recebeu aprovação. O dono escolhe uma frente por vez.

## 1. Dono e comunicação

- Português. Textos curtos, técnicos, diretos, sem cara de texto de IA. Vale para resposta, commit e texto dentro do jogo.
- "Deixa que eu testo": entregue o jar e as mudanças. Não assuma o PC dele.
- Ao relatar, separe três níveis e nunca os misture:
  1. **compilou** (`./gradlew build`);
  2. **visto no cliente de dev** (`gradlew runClient`), dizendo o que foi visto;
  3. **confirmado pelo dono**.
  Nunca escreva "validado visualmente" sem execução real.
- **Nunca sobrescrever** `D:\Jogos\Mine\Pasta 7\mods\DragonMineZ-Evolution-5.0.0.jar` com o Minecraft aberto (`Get-Process javaw` com janela de jogo; o SKlauncher sozinho também é `javaw`): dá `NoClassDefFoundError`. O nome do arquivo é fixo; o conteúdo é sobrescrito.
- Toda mudança de mod sobe a versão em `gradle.properties` e vai num commit em português: `<versão>: o que mudou em linguagem de jogador`. Commit só de documentação não sobe versão.
- O push na `main` roda o Actions "Build add-on jar": baixa o DMZ do Modrinth para `libs/` se faltar, `./gradlew build`, teste da curadoria de formas, release `v<versão>` com `DragonMineZ-Evolution-<versão>.jar`. Baixar: `gh release view v<ver> --json assets`, depois `gh api repos/jao18faca-dev/dmzkicontrol/releases/assets/<id> -H 'Accept: application/octet-stream' > jar`.
- Instância de teste: SKLauncher, instalação "DragonMine123", Forge 47.4.28, mundo "testess". Junto: dmzsparking 1.5.1, Dragon Block Noea 1.2.2 (`noeabosses`; o espaço que vale é o dele), geckolib 4.8.4, curios, embeddium, ferritecore, c2me, jei, TerraBlender, xaero.
- Não usar com Legendary Tooltips, Epic Fight ou Better Combat (o DMZ se recusa a iniciar; o jar dele cita os três).

## 2. Conteúdo, fidelidade e direitos

- **Fiel ao Dragon Ball e ao DMZ.** Nada fan-made, a não ser que o dono peça (exemplo: Saiyajin do Futuro).
- **Não duplicar** o que já existe no DMZ 2.2.1, no DMZ Sparking, no Noea ou no próprio add-on. Já existem no DMZ: câmera por cima do ombro, parry (`CombatConfig.enableParrying`), esquiva perfeita, `ComboState`, quique em parede e chão (`MomentumImpactHandler`), `EnemyBrain`/`CombatMemory`. O Sparking narra sagas em texto e não desenha cenas. Confirme no código antes de propor algo parecido.
- **Zero texto na tela durante cenas**: sem fala, legenda ou onomatopeia, inclusive em japonês. Referência de mangá com onomatopeia vale só pela composição.
- **Visual de personagem conhecido**: não desenhar nem "melhorar" (modelo, textura, rosto, pixel art) e não criar visual novo de forma de chefe.
  - Pode: trabalho técnico em modelo existente (separar ossos, animar, escala, hitbox, corrigir bug, usar o cabelo do DMZ), regras e stats do jogador (aura, cor, desbloqueio via DMZ), integrar modelo que o dono ou um modelador entregar.
- **Assets**: só gratuitos ou autorizados, com crédito. Kenney (CC0); pacote HD do ZoneMC e sagas do DMZ Ultra com permissão; Iku the Kid e Yung Exu com permissão dos artistas (segundo o dono, em 05/12/2026).
  - Mixamo: o FBX não entra no repo (a Adobe não deixa redistribuir); só o clipe derivado no JSON. Mocap CMU também fica fora do repo.
  - Permissão do ZoneMC **para monetizar** ainda não está confirmada. Não diga que está.
- **Referência visual**: só frame real do anime ou do mangá, com a fonte. Nunca arte gerada por IA como referência, nem apresentada como frame original.

## 3. Animações: pode criar, não pode inventar

- **Criar animação nova é permitido e esperado** quando a cena pede e o resultado fica bom e coerente com Dragon Ball. Ferramentas em `tools/animation/`: `dbz_moves.py` (à mão, `merge_into`), `mocap_strikes.py build <cmu/data> <json>` (CMU, imprime o contato), `mixamo_moves.py` + `to_bvh.py` (Mixamo, Blender 5.3 sem janela), `reactions.py`, `signature_moves.py`, e os pós-processos `fix_flips.py` e `anime_timing.py`. Prévia: `preview.py <json> <png> nome...`. Python: `py -3.12 -I` (numpy, scipy, matplotlib). BVH da CMU em `C:/Users/Simpson gamer/dmz-mocap/cmu/data`; FBX do Mixamo em `.../dmz-mocap/mixamo` (fora do repo).
- **Inventar referência é proibido**: usar nome de animação, osso, clipe, efeito, classe, método ou evento que ninguém conferiu. "Nunca invente" vale para o que você *refere*, não para o que você *cria*. Uma animação criada passa a existir quando entra no `cutscene.animation.json` e é conferida.
- Antes de criar, procure se o DMZ, o Sparking ou o Noea já têm. No DMZ: `ki.*` (`races/ki`), `skp.*` (`races/skp`), `combat.*` (`races/combat`), `base.*` (`races/movement`), `evs.*` (`races/evs`), `transf.*`; no Sparking, `races/sparking`. O `BossMoves` toca qualquer uma no chefe por `boss("attack:<nome>")` (`@N` segura o último quadro N ticks). Se servem, use as deles (5.16, 5.22, 5.23). Não troque em silêncio a que falta por uma genérica: crie a certa ou avise.
- **Ossos dos modelos** (conferidos): jogador e os 378 modelos de saga têm `root` > `waist` > `head`, `body`, braços (`right_arm`), pernas no `root` (`right_leg`). Os de saga têm também `right_forearm` e `right_knee` (cotovelo e joelho, canais `_e` + dobra nos `mc_*`); o jogador (`human.geo.json`) não tem. Alguns têm extras (Cell: `cola`, `alas`). Não existe osso `torso`. Os 17 modelos `dmzk_saga_*` (Moro, Gas, Granolah e cia.) têm braço e perna de cubo único, sem cotovelo nem joelho.
- **Barra de qualidade.** O clipe só entra se passar em tudo:
  1. Prévia em PNG vista e descrita. Reprovou na prévia, descarta (precedente: o uppercut esquerdo 143_23).
  2. Tick de contato medido e registrado. O golpe encosta no tempo da tecla; o do chefe sai 2 ticks antes (`BossMoves.CONTACT`).
  3. `fix_flips.py` aplicado (sem braço ou perna rodopiando por escrita dupla de ângulo) e o fim volta à guarda.
  4. `anime_timing.warp` uma vez só. Os builders já aplicam; não rode de novo no mesmo clipe.
  5. Sem canal de escala nos ossos (efeito "massinha"). Exceção: `base.*` do DMZ, como o `explodecell`, via `BossMoves.whole`.
  6. Prefixo certo, porque o código reconhece por prefixo: `mc_` golpe de mocap, `rx_` reação, `sx_` assinatura do jogador, `bx_` do chefe, `dbz_` feito à mão, `o_` combate aberto. Prefixo errado quebra gigante, vento e transição.
  7. Silhueta de Dragon Ball: tronco girando, extensão máxima no contato, linha de ação clara (seções 7 e 8). Mocap tímido dentro de corpo cúbico não serve.
  8. Funciona nos modelos em que vai tocar (inclusive gigante e modelo sem cotovelo).
- Conversão de rotação: graus → rad, X e Y invertidos, somado ao `getInitialSnapshot` (igual ao `BakedAnimationsAdapter`). Posição entra sem conversão.
- Hitstop pausa o `AnimClock`. Nunca `setAnimationSpeed` no meio da animação e nunca fotografar ossos.
- Não controlar o mesmo osso que o DMZ no mesmo tick. O `BossMoves` aplica depois do DMZ (`DmzSagaBodyMixin`, antes do `AnimeFx`).

## 4. Método

**Quando pedir aprovação**
- *Pequeno e local* (bug, ajuste, um arquivo, comportamento claro): leia, corrija, compile, relate. Sem pedir OK.
- *Frente nova ou mudança que cruza cliente e servidor*, mixin, protocolo de rede, config com migração, animações em lote: plano curto antes (arquivos, lógica, riscos, critério de teste) e espere o OK. Se o dono já mandou fazer ("faz até 100%", "resolve a lista"), o pedido vale como aprovação.
- *Refatoração ampla*: só com justificativa e aprovação.

**Como executar**
- Uma frente por vez. Não emende na seguinte por conta própria, a não ser que o dono tenha pedido a lista toda.
- Compile sempre. Config nova pede chave + migração de `configVersion`. Texto novo pede `pt_br` e `en_us`. O protocolo de rede é a versão do mod.
- Autoridade: combate, progressão, QTE e sincronia no servidor; animação, câmera, partícula, afterimage e HUD no cliente. Considere `SOLO`, `DUO`, `GROUP`, `FUSED` e o ping (`latency/50 + 2`, até 30).
- Falha visual não derruba combate. Em efeito, animação ou câmera: capture, cancele só aquilo e restaure. Deixe chave de config para desligar (modelo: `encounters.bossMocap`).
- **Limpeza de estado.** Tudo que a cena liga volta ao normal no fim, na interrupção, na morte, na desconexão, ao sair do mundo e em exceção: pose, animação, invisibilidade (`vanish`), escala (`swell`), item na mão (`prop`), `whiteout` e escuridão, câmera, `noPhysics`, voo travado (`EncLock`), efeitos, blocos (`EncWreck`, `EncFloor`, devolvidos em `destructionRestoreSeconds`). Prefira o ponto central (`EncounterDirector`, `restorePlayer`, `EncLock.end`, `EncClient.stop`) a espalhar restauração. Entidade só fica escondida de vez quando a cena é a morte dela (`disintegrate` esconde o chefe até o fim).
- Efeito ou pose longa numa batida que pode acabar cedo (MASH): o fim da disputa corta raios e cargas (`EncFx.endHeld`), mas a pose do jogador só troca se a batida seguinte puser outra. Ponha.
- Não mexa em hitbox, dano ou IA do DMZ para ajudar uma cena. A camada do add-on é de apresentação.

## 5. Mapa do código (`src/main/java/com/dmzkicontrol/`)

| Pacote | Função |
|---|---|
| `encounter/` | Lutas com QTE, no servidor. `EncounterDirector` (roda as cenas), `EncScripts` (roteiros originais), `EncSagaScripts` (23 chefes, momentos da 5.21 e trechos reutilizáveis: `intro`, `face`, `eyes`, `together`, `speedDuel`, `beamDuel`…), `EncFinales` (finalização de cada chefe e os momentos grandes), `EncDuo` (dupla e fusão), `EncFloor`, `EncWreck`, `EncLock`, `BossStyle` |
| `client/encounter/` | `EncClient` (teclas, QTE, cabo de guerra), `EncCamera`, `EncFx` (efeitos por nome, `case` no `spawn`/render), `EncHud` (teclas, tremor, `mood`, `dark`, `white`), `EncBeams` (projéteis do DMZ como fantoches), `EncRocks` (pilares), `EncProps` (objeto na mão, inchaço, sumir), `EncTransformCine` |
| `client/anime/`, `client/body/` | `AnimeFx` (hitstop, jolt), `AnimClock`, `AnimeBackdrop`; `BossMoves` (mocap e animações do DMZ nos chefes), `ArmAnimDriver` (poses do jogador), `ChildBody` |
| `combat/`, `client/combat/` | Combate aberto: `CombatFlow`, `OpenCombat`, `SmashBounce` |
| `story/`, `saga/`, `trial/`, `kaio/`, `training/`, `planet/`, `kivision/`, `city/` | Prazos, viagens e habilidades pela história, sagas do Moro e do Granolah, treinos dos mestres, planeta do Kaio, visão de ki, metrópole |
| `race/`, `cerealian/`, `compat/`, `control/`, `formscene/` | Raças e formas, curadoria (`FormCurator`), compat Sparking/Noea/DMZ Ultra, Selamento de Aura, cenas de transformação (desligadas) |
| `mixin/`, `config/KiControlConfig`, `client/lang/LangPatch`, `command/` | Mixins (`dmzkicontrol.mixins.json`), `config/dmzkicontrol.json` (com `configVersion`), traduções, comandos |

- **Motor das lutas:** `EncScript` → Phase (`chained`, `story`) → Beat (`CINE` / `PROMPT` / `MASH` / `CHARGE`; `groups(SOLO|DUO|GROUP|FUSED)`; `killAtEnd`, `finisher`, `mustWin`, `onWin`/`onLose`) → Cue (`EACH` / `TURN` / `ALL`) → Ev (`fx`, `pose`, `boss`, `move`, `shake`, `impact`, `snd`, `n(min,max)`). Roteiro por lugar: `EncScript.at(dimensão)`. Câmera: `Shot(t, blend, from, r, u, f, at, ar, au, af, fov[, roll])`, âncoras `boss` / `group` / `mid` / `me` / `p0` / `arena`. Detalhe no `HISTORICO.md`.
- **Recursos:** `assets/dmzkicontrol/animations/cutscene.animation.json` (`dbz_*`, `mc_*`, `rx_*`, `sx_*`, `bx_*`); sagas próprias em `src/main/resources/dmzkicontrol_sagas/` (`s1_moro`, `s2_granolah`); sons em `tools/sounds/`.

## 6. Armadilhas já resolvidas (não reintroduzir)

- **Câmera.** Em `ViewportEvent.ComputeCameraAngles` o `setAnglesInternal` do Forge não atualiza forward/up/left. Use `EncCamera.basis(Camera)` (`Quaternionf().rotationYXZ(-yaw, pitch, 0)`). Roll: `Rz(roll)·Rx(pitch)·Ry(yaw+180)`.
- **Mixins.** Em classe do DMZ: `@Pseudo` e `remap=false`. Evite mixin em classe vanilla (sem refmap). No dev, o `runClient` precisa de `--mixin.config dmzkicontrol.mixins.json` (já está no `build.gradle.kts`).
- **GeckoLib 4.8.4.** `GeoRenderEvent.Entity.Pre` é cancelável e dispara antes das rotações. `DMZPlayerRenderer` estende `GeoEntityRenderer`. O tempo passa por `AnimClock` (`GeckoClockMixin`). O servidor segura o chefe parado no congelamento (`Run.holdUntil`, `EncScript.stopTicks`).
- **Ev.** Uma `Ev` guarda um só `fx` e uma só anim de chefe. Para dois, use duas evs.
- **Física.** `Player.tick` repõe `noPhysics = isSpectator()` antes do `LivingTickEvent`. Religue toda tick em prioridade LOWEST (`KaiPlanet`, `EncClient.onLocalTick`).
- **Poder de luta.** O ×100 é só de tela (thread "Render thread"). As contas do jogo não mudam.
- **Traduções.** O `LiveTranslationManager` do DMZ baixa traduções ao vivo. `LangPatch` reaplica em `Language.inject` e no `I18n` (campo estático próprio).
- **Arena do Cell.** O `ArenaPeace` do Sparking dá `discard` em `Mob` não persistente. Chefe e inimigo de missão ficam `setPersistenceRequired`.
- **Sparking.** `AllyFight.step` dos ajudantes é interceptado (`SparkingAllyStepMixin`). Com `sparkingStory()` ligado, não leve o grupo a outro lugar: o Sparking monta a cena.
- **Noea + C2ME.** Deadlock no `OtherworldHeightmapRepair` resolvido por `NoeaHeightmapRepairMixin`.
- **Cabo de guerra.** O espaço conta por `keyJump.consumeClick()` (todo toque); o `isDown` por tick perdia toques acima de ~10/s.
- **Valores.** BP de chefe é `int`, teto 2,1 bilhões. Ids: `dmzsparking:saga_*` (Sparking) e `dmzkicontrol:saga_*` (nossos).

## 7. Direção de cena e animação

### 7.1 Regras de composição (das imagens do dono)
1. **Impacto = extensão máxima numa linha de ação só.** Um vetor atravessa atacante e alvo. O alvo dobra para trás na mesma linha.
2. **Diagonais fortes, horizonte baixo ou inclinado.** Câmera nivelada no impacto é exceção.
3. **Linhas de velocidade seguem a direção do golpe**, não o centro da tela.
4. **Plano aberto e parado, com um elemento pequeno no primeiro plano**, dá escala. Entre planos, corte seco em vez de deslize.
5. **Alvo deformado** no soco forte: coluna em arco, cabeça projetada, detrito no ar.

### 7.2 Já no código (use estes valores; mexer exige calibrar de novo)
- **Câmera.** `blend` 0 com ângulo > 35° ou câmera > 3,5 blocos vira corte seco; o resto desliza no mínimo 8 ticks. Olho e alvo suavizados (1/14 s). Colisão encosta na hora e solta em 1/5 s. Alvo nos terços. `unblock`, `outOfBodies`, `aboveGround`, `keepBoss`. Pilar e pedaço entre a câmera e o alvo (`EncCamera.target()`) não são desenhados. Câmera dentro de pilar, de corpo ou de morro é bug.
- **Tremor.** `EncHud.shakeOffset` com queda quadrática em 12 ticks, teto 2,2°, roll ×0,3. O dono já reclamou de tranco: não aumente sem pedido.
- **Impact frames.** Nível 1 sem clarão. Nível 2 clarão curto e linhas de foco. Nível 3: 1 tick invertido + clarão, no máximo a cada **120 ticks**. `AnimeBackdrop.pulseRare` só no impacto 3, no mínimo a cada 100 ticks.
- **Hitstop** 2 / 3 / 5 ticks (troca automática: `impact(1)`, 2 ticks).
- **Timing.** Preparação `s = c·x^1,45`; depois do contato `0,6·smoothstep + 0,4·x`. Contato do mocap em 4–7 ticks. Chefe (`BossMoves`): golpe entra em 2 ticks, sai em 3; `rx_*` entra em 1. Jogador (`ArmAnimDriver`): pose 3, loop 4, golpe 2. Vento do golpe: `BossMoves.whoosh`.
- **Cauda procedural** (`tail`, onda no `bx_tail_whip`) e boca do Oozaru (`jaw`) já existem.

### 7.3 Ideias a testar (nenhuma é obrigatória; meça antes de adotar)
- **Amplificar silhueta**: rotação de `waist` e `body` ×1,25–1,4 e overshoot de 8°–12° no membro no tick de contato, voltando no seguinte. Só nos builders de mocap, comparando prévias. Cuidado com o contato já calibrado.
- **Blend por distância angular** (giro > 110° entra em 1 tick; volta à guarda em 4–5 com `easeOutCubic`). Mexe nos ticks de que a tabela `CONTACT` depende: se aplicar, recalibre a tabela inteira.
- **Mola (spring-damper)** em ossos leves além da cauda: atraso proporcional à velocidade angular da cintura.
- **Câmera no hitstop**: micro-dolly de 0,3–0,5 bloco com FOV 50–55, soltando em 85–95. Coice direcional de 0,3–0,6 bloco e roll de 5°–15° só em `Shot` autorado (não no tremor), amortecido em 6–8 ticks. Espaço na direção do arremesso.
- **Afterimages** no zanzoken e nos `sx_*`: 2–3 fantasmas na cor da aura, alpha 0,45 → 0 em 4 ticks.
- **Feixes em 3 camadas** (núcleo branco, camada colorida ondulando, aura translúcida com anéis) e **identidade por técnica** (seção 11, bloco 4).
- **Só a parte de cima** (`waist`, `body`, `head`, braços) para clipes sem passo, para bater deslizando no ar.
- **`animation_meta.json`** com `contactTick`, `recoveryTick` e `impactDir` ao lado do `cutscene.animation.json`, para o runtime sincronizar som, hitstop e câmera (hoje `CONTACT` é tabela manual).

## 8. Referências visuais

**Frames do dono** (enviados junto de pedidos; não estão no repo. Para uma sessão nova ver, salve em `docs/refs/`):

| # | Frame | Aplicar em |
|---|---|---|
| 1 | Feixe subindo com clarão em estrela na base e detritos | `EncBeams`, `EncRocks.blast`, impacto no chão |
| 2 | Painel de mangá, explosão radial (o texto gigante **não** entra) | Composição radial do impacto 3 |
| 3 | Costa rochosa aberta, um personagem de ponta-cabeça perto e outro minúsculo ao fundo | Escala e profundidade; plano `arena` parado |
| 4 | Goku soca o estômago do Piccolo: alvo dobrado, cuspe e detrito | `rx_gut`, `gut_dent`, `rx_uppercut_face` |
| 5 | Goku SSJ chuta o Cell no ar: diagonal forte, tronco estendido, câmera baixa | `sx_flip_kick`, `mc_roundhouse2`, roll no impacto |
| 6 | Lutador de gi laranja de perfil investindo, rochas, linhas de velocidade e rastro | `AnimeBackdrop`, armação em 1 tick |
| 7 | Goku acerta o Freeza com o braço esticado numa linha só | Extensão máxima no contato; câmera no eixo do braço |
| 8 | Lutador de gi laranja mergulhando em diagonal sobre o Cell, com blur | `DROPKICK`, `FLIP_KICK`, lances do grupo |

**Cenas de referência** (links **não verificados**; se não abrir, busque a cena pelo nome, em frame real):

1. **Choque de feixes e detritos** — núcleo brilhante no encontro, rochas levitando. `beamDuel`, `EncRocks`, câmera aberta lateral. https://i.redd.it/ppkruqne3bcd1.jpg
2. **Chute aéreo com Dutch angle** — Goku SSJ no Cell (Jogos). `sx_flip_kick`, `mc_roundhouse2`, roll de 8°–12° no impacto. https://preview.redd.it/one-of-the-best-fights-in-the-whole-anime-v0-fbwsjrfe7fzc1.jpeg?auto=webp&s=ddd630f3bf0a4b7183582074764ecd94e1ea080c
3. **Soco no estômago com deformação** — Goku e Piccolo Jr. (23º Torneio). `rx_gut`, `gut_dent`, onda atrás do alvo. https://static.wikia.nocookie.net/dragonball/images/e/e9/Dragonball-Episode147_286.jpg/revision/latest?cb=20091123205425
4. **Galick Gun carregando** — mãos em garra do mesmo lado, tronco arqueado, aura subindo, contra-plongée. `ki.galick_cast` (par `galick` em `BossStyle.ki`). https://vignette.wikia.nocookie.net/dragonball/images/7/78/Galick_Gun.png/revision/latest?cb=20180411011526
5. **Tensão de olhares** — Goku Black e Zamasu (DBS ep. 60): close, sombra dura, dolly in lento, FOV 50. Abertura (`intro`). https://static.wikia.nocookie.net/dragonball/images/9/97/Goku_Black_and_Zamasu_DBS_Episode_60.png/revision/latest/scale-to-width-down/1920?cb=20210701160011
6. **Soco rompendo o tempo** — Goku SSB Kaioken e Hit: linhas radiais, rastro vermelho/azul, impacto sem atraso. `AnimeBackdrop`, `EncFinales.hitDeathBlow`. https://static.wikia.nocookie.net/dragonball/images/5/54/SSBKKGokuVShit.jpg/revision/latest/scale-to-width-down/1276?cb=20191006201120
7. **Coleta da Genki Dama** — plano aberto, usuário pequeno embaixo, esfera crescendo, raios convergindo. Treino `trial/GenkiDama`, fx `genki`/`genki_clash`, câmera para cima. https://vignette.wikia.nocookie.net/dragonball/images/5/53/Goku_DBZ_Ep_93_007.png/revision/latest/scale-to-width-down/236?cb=20171021004959
8. **Feixe contínuo** — anéis de energia ao longo do cilindro de luz, entorno escurecido. `EncBeams`, `EncHud.mood`. https://vignette.wikia.nocookie.net/dragonball/images/7/7e/Continuous_Kamehameha_%281%29.png/revision/latest/top-crop/width/300/height/300?cb=20121027135441
9. **Fusão Potara** — brincos puxando os dois, clarão central. `EncFinales.vegitoPotara` (`base.fusion_pothala_*`, `whiteout` curto). https://static.wikia.nocookie.net/dragonball/images/c/c8/Dragon_Ball_Z_Chapter_311.jpeg/revision/latest/scale-to-width-down/720?cb=20191126113842
10. **Makankosappo** — dois dedos na testa, feixe fino com espiral. `ki.makkako_*`, fx `makanko`. https://dragonball.fandom.com/pt-br/wiki/Makankosappo
11. **Death Ball / Supernova** — esfera colossal sobre a cabeça, vento no terreno. Fx `supernova` (Freeza Mecha); a Esfera da Morte própria ainda não existe (`death_ball` é animação do `BossStyle.ki` e título de fase). https://dragonball.fandom.com/wiki/Super_Death_Ball
12. **Explosão Final** — Majin Vegeta liberando cúpula de luz que sobe ao céu. `EncFinales.buuFinalExplosion`, `whiteout`, câmera afastando para o céu. https://www.reddit.com/r/dbz/comments/4tu5i5/oc_animemanga_comparison_gifs_vegetas_final/

## 9. Ferramentas de teste

- `/dmzluta <chefe> [fase]` testa qualquer luta (apelidos em `command/EncounterCommand`) e leva ao cenário certo antes; `/dmzluta parar` encerra. `/dmzdemo` (liga e desliga) ganha os cabos de guerra e responde as teclas sozinho: serve para ver o caminho da vitória e gravar trailer, não para sentir o QTE.
- `/dmzviagem <cena>`, `/dmzprazo <id>`, `/dmzidade`, `/dmzcidade`, `/dmzbarriga`, `/dmzhud`, `/dmzpronto`, `/dmzkicontrol reload|setform|mastery`. Do DMZ: `/dmzquest finishsaga`.
- Só no cliente de dev (5.24.0; no jar do jogador não são registrados): `/dmzcena <chefe> <fase> <batida>`, `/dmzpose <anim> [ticks]`, `/dmzpose chefe <anim>`, `/dmzlento <fator>` (só animação), `/dmzprints <N>` (`run/screenshots/cena/`). O log mostra `[Contato]`: tick do golpe do chefe contra a deixa.
- Validador: `ci/ScriptCheck.java` (roda no CI). Local: compile com gson no classpath e rode `ScriptCheck . libs/dragonminez-2.2.1.jar [jar do Sparking]`.
- Cliente de dev: `cd "/c/Users/Simpson gamer/dmzkicontrol" && ./gradlew runClient > run/runN.log 2>&1` em segundo plano (sem o `cd` junto, o Bash em segundo plano sai com 127). JDK 17 em `~/.gradle/gradle.properties`. Pronto quando o log mostra o aviso do `z_sword.geo.json`.
  - Feche o cliente anterior antes (procure `java.exe` com `enableGameTest` na linha de comando); senão o mundo fica travado ("Locked by another running instance").
  - Menu sem mouse: Tab + Enter abre Um Jogador; Tab, ↓, Enter abre o mundo. Se o shell estiver na frente, traga a janela com `SetForegroundWindow` (precedido de um ALT por `keybd_event`).
  - **Antes de mandar teclas, confira que a janela da frente é o cliente de dev.** Com o SKlauncher ou o jogo do dono abertos, as teclas caem lá (aconteceu em 05/12/2026). Se o dono estiver usando o PC, pare.
  - O mundo do dev é morro (badlands): teste num campo plano (`/fill` de piso e de ar, até 32768 blocos por comando). Morro e paredão atrapalham os planos.
  - Aperto rápido simulado (`keybd_event` em laço) só conta com o `consumeClick` da 5.23.0; para vitória garantida use `/dmzdemo`.
- Dupla e fusão precisam de dois jogadores: o dev sozinho não cobre.
- Outros addons do DMZ circulam (DMZ Ragnarok, com dash e choque de golpes; DMZ Plus). Se surgir relato de conflito de dash, clash ou HBTC, comece por aí.

## 10. Relatório ao entregar (curto, sem seção vazia)

**Mudou** (1–3 linhas, em linguagem de jogador) · **Arquivos** · **Versão e commit** · **Compilou?** · **Visto no dev?** (o quê) · **Falta o dono testar** (acrescente em "Ainda não testado" do `HISTORICO.md`, e a entrada da versão no histórico) · **Limitações e riscos**. Atualize também o `README.md` quando muda algo que o jogador vê.

## 11. Rodada das animações (plano pedido pelo dono em 05/12/2026)

O dono vai rodar uma sessão para arrumar as animações dos QTEs e das cenas. Esta lista é um roadmap, não uma autorização automática para implementar tudo. Trabalhe apenas na frente que o dono escolher em cada rodada; o plano mestre de execução mais recente define a fila e suas dependências. Marque aqui o que ficar pronto (com a versão).

1. **Ferramentas (antes de tudo).** — pronto na 5.24.0 (`ci/ScriptCheck.java`, `client/DevTools`, `/dmzcena`).
   - Validador de roteiros no CI, que pega:
     - pose ou efeito passando do fim da batida;
     - animação que não existe (DMZ, Sparking, `cutscene.animation.json`);
     - efeito sem `case` no `EncFx`;
     - âncora de câmera inválida;
     - `disintegrate`/`vanish` no chefe sem `killAtEnd`.
   - `/dmzpose`, `/dmzlento` e `/dmzcena <luta> <fase> <batida>` (pula direto para uma batida), só no dev.
   - Prints automáticos da cena a cada N ticks numa pasta.
   - Log do tick de contato contra o tick da tecla.
2. **Animações do DMZ no chefe (`BossMoves`).** — pronto na 5.24.0 (`Track`, `Molang`); falta conferir chefe a chefe no jogo.
   - `ki.*`/`skp.*`/`combat.*` hoje só põem rotação (`base.*` já põe posição e escala, `whole`). Estender posição e escala a todas, conferindo chefe a chefe.
   - Molang calculado por tick (`math.sin/cos`, `query.anim_time`); hoje `num` pega só a parte fixa.
   - Curvas `catmullrom`/`step`; duração pelo último quadro quando falta `animation_length` (hoje vira 0,5 s); laço enquanto a pose é segurada.
   - Ossos extras (`cola`, `alas`).
   - Aviso no log para animação inexistente (hoje cai num soco do rodízio).
3. **Poses e efeitos presos.** — pronto na 5.24.0; os 239 avisos de pose passando da batida ficam como ponte, revisar se o dono reclamar.
   - Pose longa do jogador volta à guarda no fim de todo cabo de guerra e batida cortada (só o Cell tem `fly_idle` no vencer).
   - `disintegrate` só esconde o chefe se a cena mata.
   - Cena nova limpa nocaute, inchaço, objeto na mão, invisível e escuridão.
   - `/dmzluta parar`, morte e desconexão restauram tudo.
4. **Ki com cara certa (`EncFx`, `EncBeams`).** — feito na 5.25.0 sem teste no dev (`EncTech` lê a técnica do DMZ, `Hands`); Esfera da Morte própria na 5.27.1.
   - Tabela técnica → cor, espessura, ponta e som: Kamehameha azul, Galick roxo, Masenko e Final Flash amarelos, Makankosappo espiral. Hoje o feixe do jogador é sempre azul.
   - Esferas próprias: Genki Dama, Esfera da Morte, Supernova, Big Bang.
   - Carga presa no osso da mão.
   - Feixe do cabo de guerra reagindo a quem ganha.
   - Gesto de ki para chefe sem `BossStyle.ki`.
5. **Câmera (`EncCamera`).** — feito na 5.26.0 sem teste no dev.
   - Close pelo tamanho real da cabeça e da caixa do chefe.
   - Linha da câmera testada contra blocos de verdade (morro e paredão).
   - Margem do chefe na borda.
   - Limite de cortes secos seguidos.
   - Plano de longe mirando acima do terreno.
   - Câmera em dupla e com 3–4 jogadores.
6. **Golpes e reações.** — feito na 5.27.0 sem teste no dev (`EncClient.reach`, `BossMoves.JOINTS`, `bx_hammer`, `rx_fold`, `rx_slammed`, `hurt` pelo impacto); queda no chão ficou de fora.
   - Alcance pelo tamanho do chefe.
   - Contato medido em cada golpe (`BossMoves.CONTACT`).
   - Dobrar cotovelo e joelho onde o modelo tem.
   - Rodízio sem repetir; mais golpes de gigante.
   - Reações novas da CMU (queda, lançado, dobrar); trocar o `hurt_down` do DMZ.
   - Reação pelo peso do golpe.
7. **QTE e coreografia.** — feito na 5.28.0 sem teste no dev (`pushAt`, `mashBudget`, `senseHint`, ícones, `summary`, `GUARDS`/`COUNTERS`, mãos do 19); "mais lances por chefe" segue aberto: um por vez, conferido no anime.
   - Força do chefe no cabo de guerra refeita (cada toque conta desde a 5.23.0).
   - Espaço mínimo nas cadeias.
   - Dica do Sentir o ki com ping.
   - Ícones de Teletransporte, carga e transformação.
   - Som por tipo de tecla.
   - Resumo no fim da luta (nada de texto durante a cena).
   - Trocas automáticas sem repetir; mais lances do anime por chefe.
8. **Dupla e fusão.**
   - Vegetto: o segundo jogador vira espectador montado no primeiro (como a fusão do DMZ) e só o primeiro aperta. Hoje ele só some no desenho e os dois apertam.
   - Combos de dupla com ping alto.
9. **Cenas, arena e efeitos.**
   - Cell: dois dedos na testa (animação à mão).
   - Explosão Final: jogador de joelhos antes.
   - Yakon: luz pelos olhos.
   - Pui Pui: gravidade visível.
   - Pedaços de pilar sumindo mais rápido; chão reto com rampa; crateras com borda; intensidade do impacto forte na config.

**Depende do dono:**
- PC livre nos testes.
- Um amigo para a dupla.
- Prints ou vídeos do que ficou ruim.
- Arquivos do Mixamo para golpes novos.
- Modelador para o que é arte: cotovelo e joelho dos `dmzk_saga_*`, Androide 18 saindo do Cell, barriga com partes em outros chefes.

## 12. Backlog (só com pedido do dono)

- Momentos que ainda faltam (são lutas novas, não correção; confira no código antes de tratar como pendente): Goku Super Saiyajin 3, chegada do Gohan Supremo, Vegeta Blue Evolução, Instinto Superior contra o Jiren.
- Comparador de animações (rotação por eixo, saltos, interpolação) além do `preview.py`.
- Transformações novas do jogador (sempre canônicas). Cidades com vida (preencher lotes, ruas).
- Publicação: trailer com `/dmzdemo`, página do mod, créditos, e **confirmar com o ZoneMC a permissão para monetizar**.
