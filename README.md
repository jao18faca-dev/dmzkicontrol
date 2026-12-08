# DragonMineZ Evolution

Add-on de expansao para o DragonMineZ (antigo "DMZ Ki Control"). O id interno continua `dmzkicontrol` para manter configs, itens e mundos.

## Selamento de Aura

Add-on para **DragonMineZ 2.2.x** (Forge 1.20.1) inspirado no Goku da saga Goku Black.
Ele **prende a aura dentro do corpo** para não desperdiçar ki e consegue manter o
**Super Saiyajin Blue** gastando bem menos.

É um add-on de verdade: o DragonMineZ original continua na pasta `mods` e este jar vai junto.
O add-on segue as regras da [wiki de Add-on Development](https://wiki.dragonminez.com/pt/wiki/Add-on_Development):
- usa só o pacote estável `com.dragonminez.common`, os eventos `DMZEvent` e o slot do Menu Utilitário;
- não usa mixins nem classes internas do DMZ;
- tem canal de rede próprio, e o servidor valida tudo o que o cliente envia.

## Como se joga

1. Aprenda a skill **Controle de Ki** (`kicontrol`) com um mestre (Roshi, Goku, Kaioh, Vegeta…).
2. Transforme-se em qualquer forma.
3. Aperte **N** (dá para trocar em *Controles → DragonMineZ Evolution*; o G é a tecla de transformação do DMZ) ou use o botão **Selar Aura** no Menu Utilitário do DMZ.
   - Com a **cutscene** ligada, a câmera contorna o personagem enquanto ele leva a mão ao peito e puxa a aura para dentro. Aperte N de novo para pular.
   - Com a cutscene desligada, ele só leva a mão ao peito e sela. Para alternar, clique com o **botão direito** em *Selar Aura* no Menu Utilitário ou mude `cutscene.mode` em `config/dmzkicontrol-client.toml` (`ALWAYS`, `ONCE_PER_SESSION` ou `OFF`).
4. Com a aura selada:
   | Efeito | Como funciona |
   |---|---|
   | **Upkeep de ki reduzido** | Devolve parte do custo por segundo da forma, até **-80% no Blue** com domínio total. A estamina da forma também cai (metade da redução, configurável). |
   | **Aura escondida** | A aura permanente some enquanto o selo está ativo e volta quando você libera. |
   | **Um pouco mais forte** | O bônus entra **no multiplicador da forma** do DMZ, como uma porcentagem dele: no SSJ3 (×3,3), +8% vira ×3,56. Isso sobe STR, SKP e PWR (e metade em DEF), então aparece no power level e nos status. Também dá chance de crítico extra. |
   | **Ki não vaza** | A regeneração de ki fica um pouco maior (+15% com domínio total). |
   | **Domínio por forma** | Cada forma tem o próprio domínio. A curva é orgânica: sobe rápido no começo e fica cada vez mais lenta perto da perfeição. O treino rende **1,75×** lutando, **1,5×** forçando o limite (tensão entre 40% e 90%) e menos perdendo o controle. Ter domínio alto da forma no DMZ também acelera. |
5. **Tensão (cansaço):** um medidor no estilo dos medidores laterais do DMZ, do lado direito da tela, enche enquanto a aura está selada. Quanto maior o domínio, mais devagar ele enche, e formas fortes como o Blue cansam o dobro. Golpes recebidos e técnicas de ki também enchem o medidor.
   - **50%:** cansaço, a estamina vai caindo.
   - **75%:** o corpo pesa (Lentidão I).
   - **90%:** dor, perde um pouco de vida a cada 2 s (a tensão sozinha nunca mata).
   - **100%:** a aura explode para fora, o selo quebra e você perde 15% do ki atual.
   - Com a aura livre, a tensão desce. Só dá para selar de novo abaixo de 60%.
   - A partir de 90% de domínio a tensão some: é o controle perfeito, e o medidor fica roxo com "MAX".
6. **Liberação de Ki:** soltar o selo de propósito depois de 20 s ou mais dá um pico de poder por 6 s. A recarga é de 30 s.
7. Voltar à forma base, morrer ou deslogar encerra o selo. Trocar de forma mantém o selo, mas reinicia a contagem de tensão.

O medidor mostra a tensão, as marcas de 50% e 90%, o domínio e a Liberação. Ele usa as texturas e a fonte do próprio DMZ.
Enquanto o selo está ativo, as bordas da tela ganham um brilho suave, que fica vermelho com a tensão alta.
Lado, posição, escala e brilho ficam em `config/dmzkicontrol-client.toml`.

## Raça Saiyajin do Futuro
Uma variante de Saiyajin criada para este add-on (não existe no anime). São Saiyajins de uma linha do tempo destruída, **sem cauda**: não viram Oozaru nem Super Saiyajin 4. O add-on cria a raça em `config/dragonminez/races/futuresaiyan/` copiando o Saiyajin do seu jogo (aparência, atributos, Super Saiyajin com os graus 2 e 3, SSJ2, SSJ3, Deus e Blue). Só cria o que estiver faltando; para voltar aos padrões, apague a pasta.

Formas só dela, no grupo **Poder do Futuro** (compradas com TP na árvore de formas):
- **Sobrevivente** (saga do Futuro, missão 3): o cabelo continua normal, aura cinza-azulada. Atributos ×2.
- **Super Saiyajin do Desespero** (missão 5): cabelo dourado-pálido, aura dourada com raios azuis. ×3,4.
- **Última Esperança** (missão 7): cabelo longo branco-dourado, aura azul-clara com contorno brilhante. ×5.
- **Guardião do Tempo** (depois da Última Esperança): cabelo prateado-violeta, aura divina violeta. ×6,6.
- **Super Saiyajin Vingador** (4.36): cabelo longo dourado, olhos e aura vermelhos com raios vermelhos. ×7,2.
- **Esperança Eterna** (4.36): cabelo muito longo e branco, aura divina branca. ×8.
- **Paradoxo** (4.36): cabelo verde-água, aura divina verde-água. ×8,8.
- **Além do Tempo** (4.36): cabelo longo violeta-escuro, aura divina roxa com raios brancos. ×9,6.

Uma forma leva à próxima. Preços em `futureSaiyan.formCosts` (60 mil, 160 mil, 420 mil, 950 mil, 1,6 mi, 2,6 mi, 4 mi e 6 mi de TP). Para não instalar a raça: `futureSaiyan.installRace = false`.

**Corpo do Saiyajin (5.9.0):** a raça usa o modelo e os corpos do Saiyajin do DMZ (`"customModel": "saiyan"` no `character.json`), como na tela "Tipo de corpo" do Saiyajin. Antes ela só mostrava a skin do jogador.

**Passivas (5.9.0)**, só nas técnicas de golpe do DMZ (Ataque Kaioken, Punho do Dragão…), por cima da passiva da classe e do Zenkai:
- **Treinado na Guerra:** +8% sempre (`futureSaiyan.strikeBonus`).
- **Força do Desespero:** até +15% conforme a vida cai de 75% para 25% (`lowHpStrikeBonus`).
- **Golpes em Sequência:** cada técnica de golpe que acerta dá uma carga, até 3, que some 8 s depois da última; cada carga dá +4% às próximas técnicas (`chainBonusPerStack`, `chainMaxStacks`, `chainSeconds`). Os vários acertos de uma mesma técnica contam uma carga só.

No máximo +39% (sequência cheia e vida baixa); com vida cheia, de +8% a +21%. A raça não tem cauda (sem Oozaru, SSJ4, Lendário e Besta), então o bônus fica nos golpes. Desliga com `futureSaiyan.passives = false`.

**Fusão com o Saiyajin (5.9.0):** a Dança da Fusão do DMZ só funde a mesma raça; Saiyajin e Saiyajin do Futuro agora se fundem entre si (as outras regras do DMZ continuam: mesma forma, diferença de poder). Desliga com `futureSaiyan.fuseWithSaiyan = false`.

**Marca Majin do Saiyajin removida (4.36):** a forma Majin (grupo `corruptedforms`) sai da árvore do Saiyajin pela curadoria de formas; o arquivo vai para `config/dragonminez/_removidos_evolution`.

## Instinto Superior e Ultra Ego como formas normais (5.12)
O Instinto Presságio, o Instinto Completo, o Ego Presságio e o Ultra Ego saíram do stack e viraram formas normais do Saiyajin e do Saiyajin do Futuro (grupos **Instinto Superior** e **Ultra Ego** no menu de formas). Antes eram somadas por cima de outra forma e ficavam atrás do Místico. Agora:

| Forma | Força, técnica e poder | Defesa | Velocidade |
|---|---|---|---|
| Instinto Presságio | ×7,4 | ×6 | ×1,35 |
| Instinto Completo | ×8,6 | ×7,2 | ×1,5 |
| Ego Presságio | ×7,8 | ×5,4 | ×1,25 |
| Ultra Ego | ×9 | ×6,2 | ×1,35 |

Para comparar: Blue Evolution ×6,8; Místico ×2 somado. As formas usam a mesma habilidade de antes (liberada nos treinos do Whis e do Beerus) e o mesmo visual. O Completo pede 25% de domínio no Presságio; o Ultra Ego, 25% no Ego Presságio.

**Místico por cima de forma (5.30.3):** no DMZ o Místico vale a sua melhor forma + 1 e ainda multiplicava pela forma ativa (Ultra Ego + Místico dava ×195). Agora, por cima de uma forma, ele só soma o bônus dele: Ultra Ego + Místico fica igual ao Místico no corpo base (×14,5 com o Ultra Ego dominado). Formas que não aceitam stack (Beast etc.) deixam de ficar tão atrás. Volta ao jeito do DMZ com `mysticStackAdds: false`.

O **Instinto Verdadeiro** continua somado (stack) e libera com 50% de domínio no Instinto Completo. O domínio que você já tinha nas formas somadas passa para as normais ao entrar no mundo. O desvio do Instinto e a raiva do Ultra Ego (DMZ Sparking) e o Instinto Verdadeiro do Noea continuam valendo nas formas normais.

Os valores ficam em `config/dragonminez/races/<raça>/forms/instinctforms.json` e `egoforms.json`, criados uma vez. Desliga com `divineForms.normalForms = false` (as quatro voltam ao stack).

## Raça Cerealiana (Granolah)
O add-on instala a raça **Cerealiano** no sistema de raças do DMZ (`config/dragonminez/races/cerealian/`). Ele só cria os arquivos que estiverem faltando, então suas edições são mantidas. Para voltar aos padrões, apague a pasta.
- **Aparência:** modelo humano com orelhas pontudas e cabelo editável, um pouco mais baixo, e heterocromia (um olho bronze). As cores podem ser trocadas na criação do personagem.
- **Atributos:** voltados para precisão de ki (escala maior de PWR e SKP) e com um pouco menos de vida.
- **Formas** (skill *Formas Super*):
  - **Olho Desperto**, nível 1;
  - **Olhos Gêmeos**, nível 2, que exige 50% de domínio no Olho Desperto.
  - **Poder do Desejo**, nível 3: o Granolah depois do desejo. Cabelo longo (o estado SSJ3 do seu cabelo), corpo um pouco maior e aura verde. **Não se compra com TP: só pelo desejo ao Toronbo** (veja abaixo).
  - **Além do Limite**, nível 4: queimar a própria vida para ir além, como o Granolah contra o Gas. Gasta vida enquanto estiver ativa (como o Kaioken). Exige 50% de domínio no Poder do Desejo e libera na missão 26 da saga do Granolah.
  - Quem já tinha a raça instalada ganha as duas formas e os preços dos níveis novos sem perder o que editou. Se você apagar uma delas, ela não volta.
- **Esferas do Dragão de Cereal e o Toronbo:** como no mangá, são só duas esferas (1 e 2 estrelas), bem pequenas, espalhadas no Planeta Cereal. O Monaito te dá o Radar de Cereal na missão 11 da saga do Granolah. Juntando as duas aparece o Toronbo, o dragão com jeito de axolote, que realiza um desejo:
  - **Ser o guerreiro mais forte do universo:** para um Cerealiano, libera o Poder do Desejo e cobra anos de vida: a vida máxima cai 10% para sempre (`cerealian.toronboLifeCost`). Para outras raças, o Toronbo só desperta o potencial (5.000.000 TP, igual ao desejo de TP do Porunga).
  - 16 Sementes dos Deuses ou 5.000.000 TP.
  - **A força de um povo inteiro:** x90 Atributos (entre o Porunga, x75, e o Shenlong, x100).
  - **Mira dos Cerealianos:** a Mira Cereal.
  - **Trazer de volta quem caiu:** revive até 2 pessoas.
  - 24 Frutos da Árvore do Poder, ou a sucata dos Heeters (48 Fragmentos de Kikono e 96 Barras de Ferro).
  - **Refazer o treino** (redistribuir atributos), **Um novo rosto** (mudar a aparência), **Apagar o passado da raça** (zerar o progresso racial) e **Escolher a dificuldade de novo**.
- **Cabelo verde-água** por padrão.
- **Olho Cereal** (segure **B**): gasta um pouco de ki por segundo e dá:
  - zoom de atirador;
  - contorno em todos que têm ki ao seu redor, mesmo atrás das paredes;
  - **círculos vermelhos nos pontos fracos** de quem está na mira. Cada golpe corpo a corpo consome um ponto (+25% de dano, ignora 20% da defesa). Um tiro que acerta em cima de um ponto é um **tiro preciso** (+37,5%).
  - Tiros de longe ganham até +30% de dano, conforme a distância.
  - As formas multiplicam os bônus do olho: ×1,5 no Olho Desperto e ×2 nos Olhos Gêmeos.
- **Skill Mira** (menu de skills do DMZ, só para Cerealianos): nível 1 de graça, níveis 2 a 4 com TP. Cada nível revela mais um ponto fraco (coração → cabeça → costelas → coluna), aumenta o alcance e reduz o ki gasto. O nível 2 libera a **Flecha de Ki**.
- **Flecha de Ki:** técnica do DMZ exclusiva dos Cerealianos. É uma flecha de luz que atravessa até 3 alvos.
- **Tiro de ki:** a rajada básica dos Cerealianos vira um tiro fino, rápido e sem espalhar, em vez de uma bola de ki.
- **Passivas:**
  - **Leitura de Trajetória:** chance de desviar de projéteis, 9% a 18% conforme a Mira.
  - **Olhar Preciso:** +1,5% de crítico por nível da Mira.
- **Mira Cereal** (item): a lente de atirador. Vai na cabeça ou no slot Head Tech, como o scouter. Para Cerealianos dá +1 ponto fraco, +16 blocos de alcance e metade do ki gasto. Receita:
  ```
   [ametista]
  [ouro][luneta][ouro]
   [redstone]
  ```
- Os valores ficam no bloco `cerealian` de `config/dmzkicontrol.json`.

## Flechas e laser no choque de ki

- **Parry:** bloquear no tempo certo (a janela de parry do DMZ) rebate a flecha de volta em quem atirou,
  e devolve o laser.
- **Choque:** flecha contra rajada de ki, a mais forte passa; flecha contra uma onda de ki (Kamehameha,
  Galick Gun...) trava na ponta da onda por um instante e quem tiver mais poder vence (a flecha carregada
  pesa mais). Vale para o ki do DMZ, Sparking, Noea e Overhaul.
- **Laser:** derruba rajadas mais fracas no caminho; onda de ki ou rajada mais forte segura o laser.
- Desliga com `cerealian.kiClashAndParry: false`.

## Luta às cegas (visão de ki)

Sem enxergar, você sente o ki. O mundo apaga (só um contorno de poucos blocos em volta, para não cair
de penhasco) e quem está por perto aparece como uma silhueta brilhando na cor do próprio ki, até
através das paredes. Quanto mais forte em relação a você, mais brilha; ki maligno (mobs hostis) aparece
vermelho. Rajadas de ki aparecem como riscos de luz e uma onda de ki sai de você de tempos em tempos.
Quem está com a aura selada (Aura Control) quase some. É só para jogadores.

- **Venda de Treino** (1 lã preta + 2 linhas): na cabeça, liga a visão de ki. Em combate o TP que o DMZ
  dá rende +20% (+5% por nível do Ki Sense, até +50%).
- **Taiyoken:** quem tem Ki Sense não fica cego de vez. O clarão passa rápido e você luta de olhos
  fechados pelo ki até a cegueira acabar, como o Goku contra o Tenshinhan.
- Alcance: 6 blocos + 6 por nível do Ki Sense (até 48). Tudo ajustável em `kiVision` no
  `config/dmzkicontrol.json`.

## Treino do Senhor Kaioh: pegar o Bubbles

O Bubbles aparece perto do Senhor Kaioh do DMZ (ou pelo ovo gerador). Clique nele com o botão direito
para começar: você tem 60 segundos para encostar nele (ou bater, não machuca), sem voar, sem
teletransporte e sem dash, só correndo e pulando, como o Goku. Ele foge, muda de direção, pula para o
lado quando você chega perto e para para dançar quando você fica para trás.

- 5 níveis: a cada vitória ele fica mais rápido (a velocidade acompanha a sua) e pula mais.
- Recompensa: TP do DMZ, o custo de 1 a 3 pontos de atributo no seu nível; a primeira vitória em cada
  nível vale o dobro. Depois de pegar, 10 minutos de descanso.
- Tudo ajustável em `bubbles` no `config/dmzkicontrol.json`.

### Acertar o Gregory (5.1)

Depois do Bubbles vem o grilo Gregory, como no anime. Os dois treinos aparecem na aba **Treinar** do
Senhor Kaio (ao lado do Clone de Sombra do DMZ): "Pegar o Bubbles" e "Acertar o Gregory". O Gregory
pula para longe quando você chega perto; basta um golpe que encoste nele. 60 segundos, a pé: sem voar,
sem dash e sem teletransporte.

- Libera depois de pegar o Bubbles pelo menos uma vez.
- 5 níveis: a cada vitória ele percebe você mais de longe e pula mais longe e mais rápido.
- Recompensa: TP do DMZ, o custo de 1,5 a 3,5 pontos de atributo no seu nível; a primeira vitória em
  cada nível vale o dobro. Depois de acertar, 10 minutos de descanso.
- Usa o Gregory do DMZ Sparking (modelo e entidade dele); sem o Sparking o treino fica indisponível.
- Comando: `/dmzkaio bubbles` ou `/dmzkaio gregory` perto do Senhor Kaio. Op chama o Gregory em qualquer
  lugar, sem pedir o Bubbles antes nem esperar o descanso (teste).

## Torre Karin: subida e Água Sagrada (5.2)

Como o Goku criança na Torre Karin.

- **Subida:** no pé da torre, agache na escada (a escada invisível do DMZ em volta do pilar) para
  começar o cronômetro. Suba só com as mãos: voar, nuvem, dash ou teletransporte encerram, e cair mais de
  8 blocos também. A música "Climbing The Tower" do DMZ toca durante a subida. 5 níveis: 60, 45, 34, 26 e
  20 segundos. A escada do DMZ termina numa sala embaixo da plataforma (o resto do caminho só voando); quem
  chega no topo da escada sai no piso, ao lado do Karin. Guarda o seu recorde.
- **Água Sagrada:** depois de subir sem voar, escolha "Pegar a Água Sagrada" no diálogo do Karin (ou agache e clique nele). Ele pula pela plataforma quando
  você chega perto; um golpe que encoste nele vence. 60 segundos, 5 níveis, 10 minutos de descanso
  depois de pegar. Cair da plataforma encerra.
- Recompensa: TP do DMZ (subida: 1,4 a 3 pontos de atributo no seu nível; Água Sagrada: 2 a 4), a
  primeira vitória em cada nível vale o dobro. A subida que não chega no topo ainda rende um pouco.
- Teste (op): `/dmzkarin subida` leva ao pé da torre mais perto e começa; `/dmzkarin agua` leva para
  perto do Karin e começa.

## Treinos da história (5.3)

Momentos e treinos da história principal, cada um com o seu mestre. O botão fica no diálogo do mestre do
DMZ: na aba **Treinar** (Mestre Kame, Piccolo, Goku, Gohan, Kuririn, Velho Kaioshin, Senhor Kaio) ou direto na
lista principal (Senhor Enma, Karin e Mr. Popo, que não têm essa aba). Objetivo, tempo e medidor aparecem no HUD, sem
falas. Todos dão TP do DMZ (o custo de 1 a 4,5 pontos de atributo no seu nível, mais nos níveis altos; a
primeira vitória em cada nível vale 50% a mais), e o TP entra na curva de treino dos prazos da história.
Cada treino tem 5 níveis. Ninguém morre treinando: quem cairia fica com um pouco de vida e o treino acaba.

| Treino | Mestre | O que fazer |
|---|---|---|
| Caminho da Serpente | Senhor Enma | Correr a estrada do Outro Mundo do DMZ (~1.100 blocos) do palácio do Enma até o planeta do Senhor Kaio, a pé, pelos 23 pontos de passagem. Quem cai despenca rumo ao Inferno, volta ao último ponto e perde 20 s. Guarda o recorde. |
| Genki Dama | Senhor Kaio | Agachado e parado, olhar para a fonte de vida que brilha (árvore, grama, flor, bicho) para juntar a energia; cheia, mirar no alvo e soltar o agachar. |
| Água Ultra Divina | Karin | Beber e aguentar acordado: a consciência cai, com ondas de dor; apertar agachar sem parar. Desmaiar perde. |
| A pedra do Mestre Kame | Mestre Kame | Ele joga uma pedra longe; achar (o medidor esquenta perto) e trazer de volta. |
| Arar o campo | Mestre Kame | Socar com as mãos vazias a terra marcada até arar tudo. O campo volta ao normal 40 s depois. |
| Nadar no lago | Mestre Kame | Voltas a nado de boia em boia. Sair da água acaba. |
| Trabalho na obra | Mestre Kame | Carregar os tijolos da pilha até a obra, com peso; a parede sobe a cada entrega. |
| Entrega de leite | Mestre Kame | O treino antigo do casco, agora também na aba. |
| O peixe gigante | Goku | Agarrar o peixe gigante do DMZ na água, segurar (agachar) enquanto ele se debate e levar para a terra firme. |
| Rajadas que ricocheteiam | Goku | O treino da nave: as esferas batem nas paredes e voltam; desviar até o fim. |
| Transformado o tempo todo | Goku | Ficar transformado até o tempo acabar. Vencer dá domínio da forma: +2 no nível 1, +1 a cada nível (+6 no 5). Na Sala do Espírito e do Tempo rende 50% a mais (TP e domínio). |
| Sozinho na natureza | Piccolo | Como o Gohan: com fome, sem voar e sem sair da área, aguentar os dinossauros do DMZ; maçãs caem das árvores. |
| Esquiva do Piccolo | Piccolo | O treino antigo das rajadas, agora também na aba. |
| Aprender a voar | Gohan | Como a Videl: pairar parado e baixo, depois passar voando pelos aros. |
| Esconder o ki | Kuririn | Chegar ao esconderijo; quando o rastreador apita e o soldado do Freeza passa varrendo, ficar agachado e sem correr. |
| Sala do Espírito e do Tempo | Mr. Popo | Ir até o marco longe da porta e voltar com o calor e o frio extremos se alternando: no calor a fome aperta, no frio quem para de correr congela. Dentro da Sala de verdade rende 50% a mais. |
| Espada Z | Velho Kaioshin | Arrancar a espada da pedra (golpes seguidos no cabo), cortar as pedras atiradas e, no fim, o bloco de Katchin, onde ela quebra. |

- Sem voar e sem teletransporte (menos em Aprender a voar e Transformado o tempo todo).
- Comando: `/dmztreino <treino>` perto do mestre; `/dmztreino parar`. Op: `/dmztreino <treino> [nível]` em
  qualquer lugar, `/dmztreino lista`, `/dmztreino zerar`.
- Config: `trials.enabled` e `trials.rewardMultiplier` no `config/dmzkicontrol.json`.

## Habilidades pela história (5.4)

As habilidades chegam na missão em que o Goku aprende no anime, sem comprar no mestre:

| Missão | Habilidade |
|---|---|
| Entrega de leite (Mestre Kame) | Corrida e Salto 1 |
| Casco pesado | Corrida e Salto 2 |
| 22º Torneio | Zanzoken |
| Encontro com o Mestre Kame | Kamehameha, Controle de Ki |
| Treino no Templo de Kami | Voo, Sentir o Ki, Meditação |
| Acertar o Gregory / treino da Genki Dama (ou a volta do Senhor Kaio) | Kaioken / Genki Dama, Sentir o Ki 2 |
| Luta com o Vegeta | Kaioken x3 e x4, Ataque Kaioken, Voo 2 (ou o treino de voo do Gohan) |
| Freeza forma final | Kaioken x10 e x20 |
| Rei Cold (volta de Yardrat) | Teletransporte (3 no Cell Super Perfeito, 5 no Super Saiyajin 3, 7 no Kid Boo, 10 no fim dele) |
| Dança da Fusão | Fusão |
| Fim do Kid Boo | Genki Dama Gigante |

Poder Oculto sobe pelos 13 níveis do DMZ (5.30.2):

| Nível | Missão |
|---|---|
| 1 | Água Ultra Divina (treino do Karin ou derrota para o Piccolo Daimaoh) |
| 2 | Treino no Templo de Kami |
| 3 | Senhor Kaio |
| 4 | Grande Patriarca |
| 5 | Freeza com força total (Super Saiyajin) |
| 6 | Treino de 3 anos |
| 7 | Sala do Espírito e do Tempo |
| 8 | Cell Jr. (Gohan SSJ2) |
| 9 | Super Saiyajin 3 |
| 10 | Gotenks no deserto (abre a Espada Z) |
| 11 | Ritual do Velho Kaioshin (Gohan Supremo) |
| 12 | Vegetto |
| 13 | Fim do Kid Boo |

Habilidades de treino sobem até o nível 10 no fim do Kid Boo (5.11):

| Habilidade | Sobe em |
|---|---|
| Corrida e Salto | leite, casco, Templo de Kami, Senhor Kaio, nave, 3 anos de preparo, Sala do Tempo, 7 anos depois, Super Saiyajin 3, Kid Boo |
| Meditação | Templo de Kami, Senhor Kaio, nave, Grande Patriarca, preparo, Sala do Tempo, depois do Cell, 7 anos depois, Super Saiyajin 3, Kid Boo |
| Sentir o Ki | Templo de Kami, Senhor Kaio, Cui, Grande Patriarca, Cell aparece, Sala do Tempo, nave do Babidi, Boo desperta, Mundo Sagrado, Kid Boo |
| Voo | Templo de Kami, Vegeta, nave, Freeza 100%, preparo, Sala do Tempo, Jogos do Cell, 7 anos depois, Super Saiyajin 3, aulas da Videl |
| Manipulação de Ki | Senhor Kaio até o Kid Boo |
| Recuperação de Ki (4) | nave, preparo, 7 anos depois, Super Saiyajin 3 |
| Proteção de Ki, Infusão de Ki, Penetração de Defesa, Redução de Cura | lutas grandes do Nappa/Vegeta até o Kid Boo |

Quem já passou dessas missões recebe ao entrar no mundo (pulou o Clássico? recebe as dele ao pegar a primeira missão Saiyajin). Nível comprado nunca baixa. O mestre não vende nenhum nível que a história dá antes da missão dele e diz em que missão ele vem (`story.sagaSkillsOnlyStory`; o Controle de Ki, que libera as técnicas, sempre está à venda; sem o modo história do DMZ a loja fica como era); os níveis acima do que a história dá continuam com ele. Desliga tudo com `story.sagaSkills`.


Habilidades fracas do DMZ melhoradas (5.11, `story.skillRebalance`, só valores ainda no padrão do DMZ): Proteção de Ki 4,5% por nível (era 2,5%) gastando menos ki, Infusão de Ki 5% por nível (era 2,5%) gastando 1,5–4% do ki por golpe (era 2,5–7,5%), Penetração de Defesa 4% por nível (era 2,5%), Redução de Cura 3,5% por nível (era 2%). Técnicas de golpe com pouco dano pela recarga ganham dano: Meteoro Explosivo (+20% e recarga 21 s em vez de 30), Soco de Goma +30%, Olho das Trevas e Combo Androide +20%, Punho de Deus, Furacão Azul e Canhão Quebra-Espírito +15%, Espada Dimensional +10%.

## Templo de Kami antes dos Jogos do Cell (5.7)

Depois do Cell Semi-Perfeito, como o Vegeta e o Trunks, você vai para o Templo de Kami: a Sala do Espírito e do Tempo segura o relógio do prazo.

## Mundo Sagrado (5.7)

Depois do Gotenks SSJ3, o prazo do Mundo Sagrado leva você para o planeta dos Kaioshins, onde o Gohan treina com o Velho Kaioshin e as missões da Espada Z acontecem. A volta é pelo Teletransporte.

## Ano dos Saiyajins como no anime (5.6)

Depois do Raditz você chega no palácio do Enma e corre o Caminho da Serpente até o Senhor Kaio (`story.snakeWayTrip`). A gravidade 10x perto dele já vem do DMZ.

## Gravidade na nave rumo a Namekusei (5.5)

Como o Goku: a sala começa em 10x e sobe de 10 em 10 até 100x ao longo dos 6 dias, só quando todo mundo a bordo já aguenta. Desliga com `story.shipGravity`. Agache e clique no aparelho de gravidade para o treino das rajadas que voltam.

## Acertar o Mr. Popo (5.8)

Na lista do Mr. Popo, no Templo de Kami: como o Goku antes do 23º Torneio, tente encostar um golpe nele enquanto ele desvia sem esforço. 5 níveis, vale TP.

## Acertar o Whis (5.7)

No diálogo do Whis (depois do Bills, o prazo até o Freeza Dourado leva você para o planeta dele): como o Goku e o Vegeta, tente encostar um golpe nele. Ele desvia com passos curtos e às vezes devolve um toque de cajado. 5 níveis, sem voar, vale TP.

## Cutscenes de transformação (4.0)

Toda transformação toca uma cutscene própria, uma diferente para cada forma de cada raça: Saiyajin (do SSJ Falso ao Beast, Oozaru, SSJ4, Lendário, Deus, Blue, Rosé), Humano, Namekuseijin, Demônio do Frio, Majin, Bio-Androide, Cerealiano, Alienígena, Demônio, Glind e Esfinge, além do Kaioken (x2 até x100), Ki Divino, Instinto Superior, Ultra Ego, Golden e Black Freeza. São 108 cenas.

- **Câmera de cinema:** passeia em volta do personagem com cortes, close no rosto, zoom e tremor, e cresce junto com formas gigantes (Oozaru, Namekuseijin Gigante, Cell Max). Funciona no chão e voando.
- **Efeitos no mundo**, vistos por todos por perto (de frente e de costas): pilares de luz, anéis de choque, cúpulas de energia, raios, espirais, halos, fragmentos de casca, pedras que sobem do chão (só se houver chão perto), cratera e partículas.
- **Tela:** faixas de cinema, clarão, bordas tingidas e linhas de foco, sem falas, letreiros ou onomatopeias.
- **Poses** sincronizadas com a câmera (21 poses: grito, punhos cerrados, braços abertos, meditando, garras, guarda...).
- **Durante a cena** quem se transforma fica parado e não leva dano nem empurrão. **Enter** pula a cena (dá para trocar a tecla nos controles); não há aviso escrito na tela.
- Formas criadas pelo jogador e formas de outros add-ons ganham uma cena genérica.
- Configuração em `config/dmzkicontrol.json`, seção `formScenes`: `enabled`, `invulnerable`, `freeze`, `stackForms` (Kaioken, Instinto...) e `disabledForms` (ex.: `"kaioken.x2"`).

## Sagas do Moro e do Granolah

Duas sagas do Dragon Ball Super vindas do **DMZ Ultra**, de DarkForest (usadas com permissão), adaptadas para o DMZ 2.2:

- **O Prisioneiro da Patrulha Galáctica** (27 missões): Jaco, Merus, Saganbo, Seven-Three e as três fases do Moro.
- **Granolah, o Sobrevivente** (28 missões): os Heeter (Oil, Macki, Elec e as três fases do Gas), o Granolah normal e com o desejo, o Monaito e o Black Freeza no fim.

Como entram no jogo:
- Ao abrir o mundo, o add-on escreve as sagas em `world/dragonminez/sagas` e `world/dragonminez/quests`. Arquivo que você editou não é sobrescrito.
- Com o DMZ Sparking, as duas fazem parte da **história principal do Sparking**: a do Moro abre depois do Torneio do Poder, aparece nas páginas Agora e Episódios e logo abaixo do Torneio na árvore de missões, e a história continua por ela (os filmes do Broly e do Super Hero seguem opcionais). Nível pedido e força dos inimigos acompanham a escala do Sparking (medida no último chefe do Torneio do mundo). Sem o Sparking, abre depois da saga do Buu, na escala do DMZ. A do Granolah vem depois da do Moro.
- Para manter fora da história do Sparking: `sagas.sparkingStory = false`; para manter a escala antiga: `sagas.sparkingScale = false`.
- O nível e a força dos inimigos continuam a curva do Sparking (sem saltos).
- Jaco fica na Casa do Kame; Merus e Granolah, na casa do Goku. Monaito e outro Granolah ficam no **Planeta Cereal**, que a nave espacial libera depois da primeira missão do Granolah. Os do Planeta Cereal aparecem depois de reabrir o mundo uma vez.
- Os inimigos usam o sistema de inimigos de saga do próprio DMZ (voo, aura, ki, combos).
- Para desligar: `sagas.installMoroAndGranolah = false` no `config/dmzkicontrol.json`.

## Com o DMZ Ultra 0.4 instalado

- **Sem Bleach:** o add-on desliga o interruptor geral de Bleach do próprio Ultra. Saem as raças Shinigami e Fullbringer, os Hollows, os NPCs, sagas e missões de Bleach, as formas, técnicas, itens, telas e teclas. Nada é apagado do mundo: quem já era Shinigami ou Fullbringer continua com a raça, na forma base. Para trazer de volta: `ultra.removeBleach = false`.
- **Escolha da HUD:** na primeira vez que você entra num mundo aparece a pergunta: HUD original do DragonMineZ ou HUD do DMZ Ultra. A original desliga, na config do Ultra, a moldura com retrato, o painel do alvo, os menus redesenhados, a escolha de raça redesenhada, a placa acima da hotbar, os cartões no lugar do chat, a reorganização do canto direito e o anel da trava na tela. Para trocar depois: `/dmzhud` ou Mods > DragonMineZ Evolution > Config (fica em `ultra.hud` no `config/dmzkicontrol-client.toml`).
- **Uma saga do Moro e uma do Granolah:** valem as do Ultra, que já vêm na versão 0.4 com as mesmas missões e mais coisas (o Moro sugando ki, o Merus ensinando o último passo do Instinto Superior, o Vegeta ensinando a técnica). As deste add-on saem do mundo (guardadas em `world/dmzkicontrol/retired_sagas`), junto com os NPCs repetidos (Jaco, Merus, Granolah, Monaito) e o segundo Planeta Cereal da nave. Quem já tinha feito missões das sagas do add-on fica com as mesmas missões feitas nas do Ultra, sem receber a recompensa de novo.
- **Sem formas inventadas nas raças do DragonMineZ:** saem as linhas que o Ultra cria para Saiyajin, Humano, Namekuseijin, Raça do Freeza, Majin, Bio-Androide e Glind (Ultra SSJ, Saiyajin Maligno, Punho/Sábio/Gamma/Servo dos humanos, Gelo/Imperador/Tirano, Genomas, Núcleo, Parasita, Ancião/Dragão/Daimao, Caos/Malícia/Mira/Reflexo, Kishin) e as formas soltas SSJ5, SSJ4 Limit Breaker, Supernova, Clã do Dragão, Majin Primordial, Quinta Forma Poder Total e Hiper Perfeito. A Marca Majin do Saiyajin também sai (desde a 4.36). Os arquivos vão para `config/dragonminez/_removidos_evolution`; para manter alguma, tire da lista em `config/dmzkicontrol_forms.json`. As raças novas do Ultra continuam com as linhas delas.
- O que só existe aqui passa a usar as coisas do Ultra: as **Esferas de Cereal e o Toronbo** ficam no Planeta Cereal do Ultra, o **Radar de Cereal** chega na missão 11 da saga do Granolah do Ultra e o **Além do Limite** libera na missão 26 dela.
- As sagas do Ultra ganham **tradução em português** (o Ultra só vem em inglês).
- **Depois de tirar o Ultra (4.37):** as raças que ele deixou na config do DragonMineZ (Anjo, Fullbringer, Makaijin, Seiunjin, Sekhari, Shinigami, Taimujin) saem da criação de personagem: as pastas vão para `config/dragonminez/_removidos_evolution/races`. Com o Ultra instalado de novo, ele escreve as dele outra vez. Desligar: `ultra.removeLeftoverRaces = false`.
- Para manter as sagas deste add-on em vez das do Ultra: `ultra.useUltraSagas = false`.

## Freeza Dourado e Black Freeza

O DMZ só trocava a cor do corpo. Agora, de frente e de costas, voando ou em qualquer pose:
- **Dourado:** brilho metálico dourado correndo pelo corpo, gemas roxas acesas pulsando, pó dourado e faíscas brancas em volta, aura dourada com núcleo claro e contorno brilhante.
- **Black:** preto polido com reflexos lilás finos, gemas roxo-rosadas acesas, fagulhas roxas e rosa e estalos de energia, aura escura com borda roxa e rosa.
- Para voltar só às cores do DMZ: `forms.frostGodVisuals = false` no `config/dmzkicontrol-client.toml`. Cores e aura ficam em `config/dmzkicontrol_forms.json` (`frostgodforms.golden` / `frostgodforms.black`).

## Lutas cinematográficas contra os chefes (4.2)

Quando a vida de um chefe final cai abaixo de certos pontos, a luta vira uma cena com quick time events. Entram de **1 a 4 jogadores**: quem bateu no chefe e quem estiver por perto (até 48 blocos).

- **Formação:** vocês ficam em faixas lado a lado, e o primeiro fica na direita.
- **Deixas de botão:** usam as suas teclas de andar, atacar e pular, com um anel que vai fechando. Acertar na hora certa dá **PERFEITO**.
- **Desvios (zanzoken):** a tecla mandada é a do lado do colega, e vocês trocam de lado ("eu pra direita, ele pra esquerda"). Sozinho, você pula de um lado para o outro deixando imagens residuais.
- **Combos em rodízio:** cada golpe é de um jogador.
- **Golpe final:** todos apertam juntos. No mesmo instante sai o **GOLPE COMBINADO** (dano cheio); se só parte acertar, sai metade.
- **Cabo de guerra de energia:** a força de todo mundo soma, e o chefe tem momentos em que empurra mais forte.
- **Janela de transformação:** a luta pausa em câmera lenta e você se transforma com a tecla normal do DMZ, em qualquer forma que já tenha. Quem transforma fica 50% mais forte no resto da cena. Sem forma, dá para segurar *Carregar Ki* para elevar o ki (+25%).
- **Cena de transformação:** a primeira pessoa que se transforma na luta ganha uma cena no estilo do FighterZ: clarão, câmera baixa girando em volta dela, close no rosto gritando, explosão de poder com quadro de impacto e plano aberto. Ninguém fica preso nem invulnerável, é só câmera e efeito.
- **Erros:** errar tira vida, mas nunca mata. A cena continua.
- **Em dupla (4.37):** com exatamente 2 jogadores, toda luta ganha lances de dupla no começo e na última fase: um de cada lado do chefe e o chute girando dos dois ao mesmo tempo; um segura o chefe por trás enquanto o outro carrega o Kamehameha e solta quando o primeiro escapa; contra gigantes, os dois raios juntos. Sozinho ou com 3 ou 4 a luta continua igual.
- **Com a fusão (4.37):** quem está fundido (Dança ou Potara do DragonMineZ ou do Dragon Block Noea) ganha o lance da fusão: aparece dos quatro lados mais rápido do que o chefe enxerga e termina com o Kamehameha colado nele. O parceiro, que fica montado na fusão como espectador, assiste à cena pela mesma câmera.
- **Dupla de verdade e corpo preso na cena (5.15):** na cena o personagem só faz o que a animação manda: sem voar, sem dash, sem andar (nem carregando o ki) e sem parede ou pilar segurando ele fora do lugar. Quem estava voando volta a voar no fim. Cada PC agora mostra o parceiro no lugar certo da coreografia na hora, em vez da posição atrasada da rede, então a câmera não dá mais tranco seguindo o colega. Nas trocas entre as teclas, em dupla um bate e o outro cobre com uma rajada logo depois do contato (quem bate alterna a cada lance), em vez de os dois fazerem o mesmo golpe juntos.
- **Chefes atacando com o golpe deles (5.16):** o chefe carrega e solta o ataque de ki com as animações do próprio DMZ e do Dragon Ball Sparking: o Cell faz a pose do Kamehameha e segura o braço esticado no choque de raios, o Vegeta solta o Galick Gun, o Freeza ergue a Death Ball, o Nappa e o Recoome atiram pela boca, o Broly solta o Eraser Cannon, o Jiren o Power Impact, o Bills a esfera dele e o Kid Boo a Vanishing Ball. Sem o Sparking vale a animação parecida do DMZ. O Makankosappo e o Final Flash dos jogadores também usam as animações do DMZ. Na carga de um ataque grande o cenário escurece e a borda brilha na cor do ki, a câmera nunca deixa o chefe sair de quadro, o close no rosto fica de três quartos (as mãos não tapam mais) e golpes e poses não somem mais no congelamento do impacto.
- **Mortal e chute giratório de captura (5.17):** o mortal chutando para cima e o chute giratório de calcanhar das lutas agora vêm de captura de movimento de verdade (Mixamo), com o corpo inteiro girando no ar, no lugar das versões feitas à mão. O instante do golpe continua o mesmo, então as teclas não mudam.
- **Golpes e reações novos do Mixamo (5.18):** no combo das lutas entram um chute circular com o corpo inclinado e um uppercut de esquerda que sobe com o corpo todo; os chefes também usam os dois. Quem apanha ganhou duas reações novas: o soco forte que joga cabeça e tronco para trás e o uppercut no queixo, nas lutas, no combate aberto (você e os inimigos) e no chefe.
- **Golpes sem rodopio (5.18.1):** braços e pernas não dão mais voltas erradas no meio dos socos, chutes, mortais e reações de captura (jogador e todos os chefes), e os golpes giratórios voltam para a guarda sem inclinar o corpo.
- **Dupla de verdade e golpes com tempo de anime (5.19):** em dupla, nos lances do grupo, cada um tem seu papel: um joga o chefe para o alto e o outro crava ele no chão com o martelo de dois braços enquanto o primeiro solta o Kamehameha na queda; um chuta o chefe de lado e o outro devolve girando; um segura por trás e o outro bate e lança. Os golpes de captura ganharam o tempo do anime: preparação que acelera, golpe estalado, pausa no impacto e volta macia.
- **Golpes no estilo Dragon Ball:** feitos no Blockbench a partir da luta Goku/Gohan x Cell: arrancada voando deitado com o punho na frente, soco no estômago com o corpo todo (base baixa, ombro e peso pra frente), chute voador, gancho que lança e o martelo duplo do golpe final, mergulhando na cabeça do chefe. Cada golpe segura a pose no contato, com estrela de impacto, e o chefe só voa depois desse congelamento. Antes do golpe final tem um close nos olhos e uma câmera baixa e torta.
- **Golpes que encostam:** cada soco e chute coloca você na distância medida no Blockbench para o punho ou o pé tocar o chefe, e a reação dele sai no instante do contato.
- **Kamehameha do DMZ:** os Kamehamehas das lutas usam o modelo e o shader do próprio DragonMineZ (só a imagem: não causam dano nem quebram blocos).
- **Socos e chutes de verdade (4.20):** jab, direto, gancho, uppercut, chute frontal e chute circular feitos a partir de captura de movimento de lutadores reais, com o exagero do anime, misturados aos golpes do Blockbench. O som, a faísca e a reação do chefe saem no quadro em que o punho encosta.
- **Reações (4.20):** quem apanha vira a cabeça para um lado ou para o outro, dobra no estômago, cambaleia com rajada, tomba para trás quando é arremessado e escorrega para trás quando defende. Duas pancadas seguidas não saem iguais.
- **Sem travar (4.20):** no congelamento do golpe (hitstop) a animação pausa junto com a câmera e continua do mesmo quadro, em vez de pular. O chefe também para no lugar durante o congelamento.
- **Tela mais limpa (4.21):** golpe leve só treme e congela; golpe forte dá um clarão curto com linhas de foco; o quadro invertido e preto fica para o golpe que fecha a sequência (no máximo um a cada 4 segundos). O estouro do golpe ganhou onda e faíscas de anime, sem as nuvens e o corte de espada do Minecraft.
- **Câmera mais viva (4.21):** corte seco quando o ângulo muda de verdade, alvo nos terços da tela (você de um lado, o chefe do outro) e a troca de golpes andando mais pela arena, com o chefe voando mais longe no golpe forte.
- **Sentir o ki (4.22):** no duelo de velocidade o chefe some e reaparece colado em você, de um lado sorteado (esquerda, direita ou em cima). Um estalo de luz na borda da tela e o som entregam o lado; a tecla aparece ali mesmo, no último instante.
- **Combo em cadeia (4.22):** 3 ou 4 teclas sorteadas aparecem de uma vez; cada acerto já solta o golpe no ritmo. Errar quebra a cadeia e o chefe devolve. A cadeia inteira termina num golpe que lança o chefe.
- **Luta sem pausa (4.23):** entre uma tecla e outra a luta continua sozinha, como no anime: troca de jab e direto defendidos, choque de punhos, zanzoken com chute, rajadas desviadas e rebatidas e a troca invisível (os dois somem e só aparecem nos choques, em pontos diferentes do céu). A câmera corta para o perfil dos dois durante a troca e volta. Ninguém fica parado: você e o chefe circulam e flutuam na guarda.
- **Golpes e reações novos (4.24 e 4.26):** jab, gancho, uppercut, chute frontal e chute circular pelo lado esquerdo, e um uppercut de corpo inteiro (captura de movimento), e quem apanha agora também dobra de lado com chute nas costelas e joga a cabeça para trás com uppercut no queixo.
- **Chefe luta de verdade (4.25):** o chefe soca e chuta com os mesmos golpes de captura de movimento do jogador (jab, direto, gancho, chutes), em vez de só balançar o braço, e apanha com as reações novas (cabeça para o lado, queixo, estômago); quando defende, cruza os braços e escorrega para trás. Vale também fora das cenas: no combate aberto os chefes e inimigos das sagas batem com socos e chutes e reagem a cada golpe do seu combo. E quando é você que apanha de um inimigo, o seu corpo também reage (cabeça, estômago, costelas, queixo). Para voltar às animações originais do DMZ no chefe: `encounters.bossMocap = false` em `config/dmzkicontrol.json`.
- **Rajadas e trocas no tempo (4.26):** a esfera do chefe sai quando o braço dele estica; rebatida, ela ricocheteia para o lado e para cima, e quando explode no alvo some ali, sem atravessar o corpo. Nas trocas entre as teclas o golpe congela um instante no contato e a câmera da troca invisível fica aberta e parada. No jogador contra jogador quem apanha também reage. O tremor da tela é forte no golpe e para rápido. O golpe do chefe chega junto com a sua defesa (ou com o seu recuo quando você erra), e ele não dá mais soco no ar quando grita, carrega ki, segura a Genki Dama, agarra ou arremessa. Fora das cenas ele bate com socos rápidos, que encostam junto com o dano.
- **Cada chefe luta como no anime (4.27):** entre as teclas não tem mais troca de socos igual para todo mundo. Cada chefe usa os golpes dele: o Freeza gira e chicoteia com a cauda, aponta o dedo para o Raio da Morte e prende vocês com a telecinese; o Oozaru pisa no chão, varre quem chega perto com as costas da mão, abre a boca para o raio e ruge (nada de soco); o Nappa levanta dois dedos e o chão explode; o Raditz solta um raio de cada mão; o Cell chicoteia com a cauda e solta a Barreira Perfeita; o Dabura cospe e corta com a espada; o Majin Boo gordo devolve o soco com a barriga de borracha; o Bills para a voadora com um dedo; o Hit some no meio do golpe e acerta de outro lado; o Jiren empurra só com o olhar; o Broly e o Gas rugem e varrem com o braço; o Granolah atira com o dedo; o Gamma faz a pose de herói antes de atirar. O grupo responde com golpes de Dragon Ball: três mortais para trás com chute na cabeça, voadora com os dois pés, calcanhar girando, costas do punho e chute de machado (também no combo). Cada golpe encosta no tick certo.
- **Cada luta termina como no anime (4.28):** acabou o combo com martelo igual em todas. Raditz: o Gohan, com raiva, acerta a cabeçada no peito dele. Nappa: ele não consegue encostar (você desvia quase parado), leva o golpe que o lança para cima e cai de costas. Vegeta: você rebate as rajadas e entra com o Kaioken no estômago. Oozaru: ele agarra um no punho e aperta (se solta, os outros atiram no rosto) e, com o rabo cortado, tomba. Ginyu: as poses, e vocês não esperam ele terminar. Freeza 1ª forma: a cauda prende um pelo pescoço; solto, vem a joelhada e o tapa. Freeza 2ª forma: o Kienzan corta a cauda e ele explode de raiva. Freeza 3ª forma: a rajada sem parar do Gohan, e ele sai inteiro da fumaça. Freeza forma final: ele não encosta no Super Saiyajin, que responde com três mortais e o chute na cabeça. Cell Imperfeito: o ferrão três vezes e a fuga com o Taiyoken. Dabura: dois cortes de espada e a lâmina segurada. Boo: o soco afunda e volta, o Kamehameha abre um buraco e ele se refaz rindo. Freeza Dourado: caído, ele atira pelas costas. Hit: o golpe mortal sem aviso. Black: a foice em três cortes. Zamasu: se refaz depois do golpe. Broly: o rugido e o Eraser Blow. Moro: o chão estoura embaixo de vocês. Gas: vocês aguentam os socos sem recuar e devolvem tudo. Granolah: tiros no ponto vital. Gamma: a pose de herói e os tiros. Cell Max: vocês seguram o gigante na base das rajadas. A fúria (golpe no corpo, que lança e que crava no chão) também muda de golpes em cada luta, e cada chefe entra na abertura com um gesto próprio.
- **As lutas antigas também (4.30):** Freeza 100%: ele segura três golpes seus como se nada fosse até levar o soco no estômago. Cell Perfeito: o Gohan segura os golpes sem se mexer e crava ele no chão. Vegeta Majin: os punhos se chocam e o golpe final sai ao mesmo tempo dos dois lados. Super Boo: você escapa do braço que estica e a voadora joga ele longe. Kid Boo: ele ricocheteia de um lado para o outro e se refaz no fim. Bills: ele para a sua voadora com um dedo.
- **Namekusei como no anime (4.32):** o Cui, o Dodoria, o Zarbon (bonito e monstro), o Guldo, o Recoome, o Burter, o Jeice e o Ginyu no corpo do Goku ganharam luta cinematográfica com os golpes deles. O Cui acerta só a sua imagem e leva a rajada nas costas; o Dodoria tem o braço torcido e é pego fugindo; o Zarbon se irrita quando acertam o rosto e, monstro, dá o abraço de urso; o Guldo para o tempo e prende todos com a mente; o Recoome faz a pose inteira e cai com uma cotovelada antes de soltar a bomba; o Burter, o mais rápido do universo, leva o chute nas costas; o Jeice foge depois da Crusher Ball; o Ginyu não sabe usar o corpo do Goku e, no fim, vira sapo. No Oozaru, o rabo agora é cortado pela espada do Yajirobe, como no anime.
- **Lutas atravessando a paisagem (4.30):** pilares de pedra cercam a arena, atrás do chefe e atrás do grupo. Quem é arremessado contra um deles atravessa e ele se despedaça; arremessado por dentro de um morro ou parede, sai pedra e poeira pelo caminho. Dá para desligar em `encounters.arenaRocks`.
- **Chão reto (5.0.1):** quando a luta cinematográfica começa, um círculo em volta do chefe vira chão plano: morro, árvore e casa saem, buraco e água viram chão com o mesmo material de onde o chefe pisa. Alguns segundos depois que o chefe morre (ou se ninguém luta com ele por 10 minutos) tudo volta como era. Config: `encounters.flatArena`, `encounters.flatArenaRadius`.
- **Dupla de verdade (5.0.1):** o ritmo das lutas e a janela das teclas agora vêm do servidor (antes cada um usava a própria config, e o amigo que entrava no mundo do dono apertava fora do tempo), e o servidor espera o ping de cada um antes de fechar a janela. Jar de versão diferente não entra mais no mesmo mundo: o jogo avisa na hora de conectar.
- **Câmera e efeitos mais limpos (5.0.1):** a câmera desliza em vez de tremer quando segue os lutadores, encosta na parede sem dar pulo, não troca de lado a cada lance entre as teclas e volta deslizando; tremor com teto; o golpe mais forte dá um instante invertido e um clarão (sem a sequência preta e vermelha piscando), no máximo a cada 6 s; mais respiro entre os lances automáticos.
- **Destruição de verdade (4.33):** quem atravessa parede, morro ou o piso da arena arremessado (ou voando rápido) quebra os blocos no caminho, e os golpes mais fortes abrem uma cratera debaixo de quem apanhou. Nada vira item. Uns segundos depois da luta o lugar volta como estava. Config: `encounters.destruction`, `encounters.destructionRestore` (false = a destruição fica), `encounters.destructionRestoreSeconds`, `encounters.destructionMaxBlocks`.
- **Teclas mais gostosas de acertar (5.20):** um anel dourado parado marca onde o anel que fecha tem que chegar, o anel fica dourado quando é a hora, e depois do instante certo o que sobra da janela some num arco. Acerto estoura a tecla (anel e raios; no perfeito, dourado e duplo, com som de cristal), erro racha a tecla em vermelho e ela treme. Acertos seguidos aparecem do lado (x3, x8 dourado, x15 azul) e o som sobe com eles; errar derruba o número.
- **Super Boo na Sala do Espírito e do Tempo (5.20):** quando a luta é dentro da sala, no fim ele grita até a dimensão rachar: o branco se abre num rasgo escuro, ele atravessa e o rasgo fecha atrás dele. A missão conta como derrotado. Teste: `/dmzluta buusala 2`.
- **Momentos do anime que faltavam (5.21):** lutas novas com a cena marcante de cada uma.
  - Freeza Mecha: o Trunks segura a Supernova com uma mão, corta o Freeza com a espada de todos os lados e apaga o que sobrou com uma rajada.
  - Rei Cold: a lâmina para na mão e a rajada atravessa o peito.
  - Cell Jr.: o Gohan chega ao limite e explode em Super Saiyajin 2 (raios, cratera, janela de transformação); depois um golpe só acaba com ele.
  - Yakon: ele come a luz do Super Saiyajin; o grupo dá luz demais (cabo de guerra) e ele estoura.
  - Pui Pui: ele vem com tudo e uma rajada só acaba com ele.
  - Teste: `/dmzluta freezamecha|reicold|celljr|yakon|puipui`.
- **Cenas completas, com os golpes do DMZ (5.22):** as cinco cenas da 5.21 refeitas sem atalho.
  - Freeza Mecha: a Supernova laranja cresce em cima dele e cai, o grupo segura e devolve, saca a espada de verdade na mão, quatro cortes e o X junto, e o golpe da espada brilhante do DMZ fatiando ele em pedaços.
  - Rei Cold: ele pega a espada do grupo, desce o golpe e a lâmina para na mão; a rajada joga ele na cratera e a espada volta.
  - Cell Jr.: grito de fúria do DMZ, onda de choque e a cratera; o golpe final é um contra-ataque no estômago.
  - Yakon: a arena escurece, ele vai inchando de luz e estoura.
  - Pui Pui: gravidade do Zoon, duelo de velocidade, rajada rebatida e o soco que manda ele pro céu.
  - Golpes e efeitos das habilidades do DMZ nas cenas: Ataque Kaioken na finalização do Vegeta, Punho de Borracha no Super Boo, cortes, impactos e ondas do DMZ.
  - Título da fase menor, cabendo na tela.
- **Os momentos mais lembrados (5.23):**
  - Cell Perfeito: o Kamehameha queima ele, mas ele levanta. Vem o soco no estômago, que derruba os pilares da arena com a onda, e depois o corpo inchando para explodir a Terra. O grupo encosta nele com o Teletransporte e some junto; a explosão aparece longe, no horizonte.
  - Boo Gordo: a Explosão Final. O grupo junta tudo e explode junto com ele: clarão branco, cratera, o Boo em pedaços, e os pedaços se juntam com ele rindo de novo.
  - Super Boo em dupla: os brincos Potara. Os dois viram o Vegetto, que bate no Boo com a sequência de golpes e a espada de ki. Dentro do Boo a fusão se desfaz.
  - Animações do próprio DMZ: o Cell inchando, a Explosão Final, os brincos Potara, os golpes e a espada do Vegetto.
  - Cabo de guerra: cada toque do espaço conta (antes, quem apertava muito rápido perdia toques).
  - Pilares de pedra da arena não tapam mais a câmera: o que fica entre a câmera e quem ela mostra não é desenhado.
  - Teste: `/dmzluta cell 3`, `/dmzluta boogordo 2`, `/dmzluta superbuu` (Vegetto só em dupla).
- **Poder de luta do anime (5.30):** transformar sobe o poder de luta mostrado como no anime. Super Saiyajin é 50 vezes o poder base (50 milhões viram 2,5 bilhões), SSJ2 100, SSJ3 400, Kaioken x2 a x100, Oozaru 10. Só o número muda; os status continuam os do DMZ. A tabela fica na config (`formBattlePowerMultipliers`).
- **Nave para Namekusei (5.30):** a sala de dentro ficou maior (cabem 2 a 4 pessoas) e fechada, então a máquina de gravidade do DMZ funciona nela.
- **HUD de luta (5.29):**
  - Você numa moldura redonda à esquerda e o alvo à direita, com o modelo de verdade dentro, vida em gomos com o pedaço perdido descendo devagar, ki na cor da aura, stamina e o nome da forma.
  - O poder de luta aparece embaixo das barras e sobe contando quando você transforma.
  - A moldura treme quando você apanha, a vida pisca em vermelho quando está no fim, um brilho corre no ki enquanto você carrega e o alvo entra e sai deslizando.
  - O alvo é o chefe da cena, quem você travou na mira do DMZ ou com quem você acabou de trocar golpes.
  - Contador de golpes com o dano da sequência embaixo da sua moldura.
  - Nas lutas com teclas, a tecla aparece num anel deitado no chão, entre você e o chefe, que fecha até a hora de apertar.
  - `/dmzhud luta` liga e desliga (desligada, voltam as barras do DMZ). Na config do cliente: `fightHud`, `portraits` e `qteRing`.
- **QTE (5.28):**
  - Cabo de guerra mais disputado: o chefe empurra mais forte e junta o resto da força quando você está quase vencendo. Autoclicker não ganha sozinho.
  - Teclas com ícone da técnica (dois dedos do Teletransporte, alvo do Sentir o ki, raio da transformação) e som diferente para cada tipo.
  - No fim de cada fase, um resumo no chat: acertos, perfeitos e erros de cada um.
  - No Sentir o ki a resposta varia: bloqueio, braços cruzados, direto, gancho, chute giratório, uppercut.
  - Androide 19: ele agarra seus braços para sugar a energia e você arranca as mãos dele, como o Vegeta no anime.
- **Duelo do Raditz (5.30.4):** depois do primeiro choque, a câmera abre num perfil baixo dos dois; os acertos soltam uma onda de impacto.
- **Arremessos nas lutas:** no lance solo do Cell e nas cenas reutilizadas de agarrar e arremessar, o personagem voa em arco, cai com partículas e derrapa no chão.
- **Golpes e reações (5.27):**
  - Chefes com cotovelo e joelho (Cell, Freeza, Boo e os outros das sagas) dobram o braço no preparo do soco e a perna no chute, e esticam no contato.
  - O golpe chega na distância certa: chefe grande não bate mais do outro lado da arena, e a câmera de perto mira o tronco dele.
  - Oozaru e Cell Max ganham a martelada com as duas mãos, além da varrida e da pisada.
  - O chefe não repete o mesmo golpe duas vezes seguidas.
  - A Esfera da Morte do Freeza tem cara própria: vermelha com borda carmim, nascendo na ponta do dedo levantado (a do Beerus continua o sol laranja).
  - O chefe reage pelo peso do golpe: no leve vira a cabeça, no médio dobra ou cambaleia, no forte dobra inteiro em volta do punho, afunda com a martelada ou voa.
- **Câmera das lutas (5.26):**
  - O enquadramento segue o tamanho real do chefe, para cima e para baixo: close do Cell Jr. e do Kid Boo na altura certa, gigante inteiro no plano.
  - O chefe não fica cortado na borda da tela: a folga conta o tamanho dele.
  - Morro ou paredão na frente do plano: a câmera gira um pouco em volta do alvo ou sobe até ver, em vez de grudar nele.
  - Plano de longe não mira mais o chão entre os morros.
  - No máximo dois cortes secos seguidos; o terceiro desliza rápido.
  - Dupla espalhada e grupo de 3 ou 4: a câmera recua até caber todo mundo.
- **Ki com a cara da técnica (5.25):**
  - No cabo de guerra e nos feixes das cenas, o raio de cada jogador é a técnica de onda dele no DMZ (a selecionada, senão a equipada): Kamehameha azul, Galick Gun roxo, Masenko e Final Flash amarelos (o Final Flash mais grosso), Makankosappo fino com a espiral girando em volta. Técnica criada pelo jogador sai com as cores escolhidas. Sem técnica de onda, Kamehameha.
  - A pose e o som acompanham: quem tem o Galick Gun faz a pose do Galick Gun e ouve o som do raio do DMZ.
  - As rajadas de ki do jogador usam a técnica de esfera dele (Big Bang, Burning Attack, Sokidan) na cor e no tamanho.
  - A carga e a saída do feixe ficam presas nas mãos do personagem, mesmo com o corpo girando.
  - Cabo de guerra vivo: quem está empurrando tem o feixe inchando, e o feixe de quem está perdendo treme.
  - Oozaru e Cell Max rugem na carga e abrem a boca no disparo (antes ficavam parados).
- **Animações dos chefes mais fiéis (5.24):**
  - Os golpes de ki, os golpes especiais e o corpo dos chefes usam a animação do DMZ inteira: o corpo baixa e se inclina, o que vibra ou balança no DMZ vibra aqui também, as curvas suaves ficam suaves e a carga se repete enquanto o chefe segura.
  - Cauda e asas do Cell acompanham os golpes.
  - Depois de todo cabo de guerra a pose longa (carga, raio) solta na hora; o chefe levanta do nocaute quando a cena acaba ou recomeça.
  - Cena nova começa limpa: nada de chefe sumido, inchado, com objeto na mão ou tela escura sobrando da anterior.
  - Freeza Mecha cortado e Yakon cheio de luz cambaleiam antes de cair (antes ficavam parados).
- **Vida do chefe em destaque (4.22):** barra grossa no topo da tela, com o nome, a porcentagem, o pedaço perdido descendo em vermelho e marcas onde a luta muda de fase.
- **Golpes mais rápidos (4.21.1):** o golpe sai logo depois do botão e não fica parado na pose; a câmera não entra mais no cabelo dos personagens nem no chão.
- **Efeitos:** impact frames (tela invertida, quadro preto com linhas de impacto, clarão), câmera que congela um instante nos golpes fortes (hitstop) e entorta de leve, tela tremendo, faixas de cinema e sons do próprio DMZ.

Cenas:

| Chefe | Fases |
|---|---|
| Freeza (forma final, missão 14) | 50%: **A Fúria**. Freeza explode o Kuririn no céu e abre a janela de transformação. |
| Freeza 100% (missão 15) | 70%: **Kienzan**, desviar de discos e rebatê-los todos juntos.<br>45%: **Raio da Morte**, rebater e desviar em rodízio e depois contra-atacar com um combo.<br>20%: **Embate final**, Kamehameha contra a rajada dele. |
| Cell Perfeito (saga dos Androides) | 20%: **O Fim do Cell**, a finalização inteira numa cena longa: a arrancada vista pelo Cell (desviando das rajadas), o combo e o martelo, o arremesso com a janela de transformação, o duelo de velocidade, a fúria (soco no estômago, gancho que lança e martelo até o chão) e o Kamehameha contra Kamehameha. Vencer derrota o Cell; perder deixa ele vivo e a finalização volta depois. |
| Cell Super Perfeito (Jogos de Cell) | 20%: **Kamehameha Pai e Filho**. O Cell sobe e solta o Kamehameha dele; quem segura o feixe do grupo dispara com uma mão só, o braço machucado pendurado. Primeiro cabo de guerra perdendo; o espírito do Goku aparece atrás do ombro e o feixe dobra de tamanho; no último o Cell se desfaz dentro do Kamehameha. |

**Comando de teste** (precisa de cheats ligados; no LAN, marque "Permitir comandos"):
- `/dmzluta cell`: invoca o Cell Perfeito na sua frente e começa a finalização dele. Os chefes são `freeza`, `freeza100`, `cell` e `cellsuper` (Cell Super Perfeito); a fase é opcional (no Cell, 2 e 3 começam no meio da finalização).
- `/dmzduo cell 1`: inicia a luta com um parceiro automático visível, para testar as cenas de dupla mesmo jogando sozinho. Troque `cell` pelo chefe e informe a fase se quiser; o parceiro acerta deixas, carrega ki e aperta o cabo de guerra. Requer permissão de operador.
- Se o chefe já estiver por perto (32 blocos), a cena usa ele em vez de invocar outro.
- `/dmzluta parar`: encerra a cena.

Configuração em `config/dmzkicontrol.json` → `encounters`:
- `enabled`, `maxPlayers` (1 a 4), `joinRadius`;
- `windowScale`: maior = mais fácil;
- `missDamageMultiplier`, `bossDamageMultiplier`, `cooldownSeconds`;
- `disabled`: ids `frieza_base`, `frieza_fp`, `cell_perfect`.

## História mais desafiadora (4.7)

- **Prazo para treinar:** depois de certos chefes, o próximo inimigo só chega quando o tempo acaba. São eles: 1 ano até os Saiyajins (depois do Raditz), a viagem a Namekusei, a cápsula médica antes do Freeza (depois do Ginyu), 3 anos até os Androides, 10 dias até os Jogos do Cell, 7 anos até o Torneio (Babidi), o treino no Mundo Sagrado do Kaioshin antes do Super Boo (depois do Gotenks SSJ3), o despertar do Beerus e os 4 meses de treino do Freeza antes de voltar. O relógio aparece no canto da tela, em tempo da história e em tempo de jogo. Enquanto o prazo corre o inimigo não aparece; quando acaba, ele chega, pronto ou não. Na Sala do Tempo o relógio de fora quase para. Para lutar antes, use `/dmzpronto`. Para ajustar a duração: `story.deadlineDays` (cada prazo, em dias do Minecraft) ou `story.deadlineScale` (todos).
- **Curva de treino como no anime (4.39; refeita na 5.0, Timing Update):** cada prazo é uma janela de treino do anime: o ano com o Senhor Kaio, os 6 dias na nave até Namekusei, a cápsula médica depois do Ginyu, os 3 anos antes dos Androides, os 10 dias antes dos Jogos do Cell, os 7 anos antes do Boo e o Mundo Sagrado do Kaioshin. No começo do prazo o jogo calcula o nível de chegada, medido pela força dos chefes do próprio jogo para dar conta do arco seguinte inteiro: Kaio ×1,35, nave ×1,9 (até o Ginyu), cápsula médica ×1,45 (o Freeza até a forma final), 3 anos ×1,6 (até o Androide 17), Jogos do Cell ×1,2, 7 anos ×1,32 (até o Boo Gordo) e Mundo Sagrado ×1,15 (até o Kid Boo). O grind fica dentro dos prazos, sem parede de horas na frente de um chefe. O treino do add-on (drones na nave, Bubbles no planeta do Kaio, Piccolo, leite) também conta. Enquanto o prazo corre, quem treina e está atrás do ritmo ganha mais TP (até ×10 no Planeta do Kaio, ×8 nos prazos da história, ×4 no Beerus e no Freeza Dourado); quem já está no ritmo ganha normal, e quem não treina não ganha nada de graça. Config: `story.trainingCurve`, `story.trainingGrowth`, `story.trainingBoostCap`.
- **Chefes mais fortes (desde a 4.29):** os inimigos de missão têm 3× a vida e 2× o dano por cima da dificuldade do DMZ (`story.bossHealthMultiplier`, `story.bossDamageMultiplier`).
- **Ganhos equilibrados (4.41):** com chefes 3×/2×, o jogador precisa de uns 2,45× os atributos em cada ponto da história (√(3×2); medido com as fórmulas do DMZ, o Raditz do Difícil pede 418 de atributos e com 3×/2× pede 1039). Por isso as recompensas de atributo das missões rendem 2,45× e todo TP (do DMZ e dos treinos do add-on) rende 1,96× (desde a 4.42: a história fica com grind, umas 30 horas). Quem já tinha missões feitas recebe uma vez os atributos que faltaram. Com os multiplicadores em 1 nada muda. Desligar: `story.balancedGains = false`.
- **Quanto tempo leva (5.0, estimativa):** medido com as fórmulas do DMZ (custo de atributo, dano, vida e defesa) e a vida e o dano de cada chefe das missões, para um Guerreiro que usa as transformações liberadas, no Difícil com chefes 3×/2×: da saga Saiyajin até o fim do Boo, treinando nos prazos, umas 28 horas sozinho ou em dupla (Saiyajin 4 h, Freeza 3 h, Androides e Cell 16 h, Boo 5,5 h). Nenhuma parada para treinar fora dos prazos passa de uns 10 minutos; quem treina só metade de cada prazo leva uns 17 h e para 1 h e meia antes do Androide 17. Quem pula o Clássico começa acima do que o Raditz pede. Para mexer: `story.balancedGainsTpPower` (0,75; 1 = TP ×2,45, mais rápido), `story.trainingGrowth`.
- **Classe Unversed (4.40):** no DMZ ela escalava pior que todas as outras em tudo (Força ×0,9 contra ×1,4 do Guerreiro, Poder ×0,85 contra ×1,9 do Espiritualista) e precisava de uns 55% a mais de atributos para o mesmo chefe. Agora tem uns 80% do especialista em cada atributo: Força ×1,15, Técnica ×1,2, Poder ×1,5, Vitalidade ×2,0 (máx. ×8), Defesa ×0,24 (máx. ×0,96), Energia ×2,0, Stamina ×1,4. Só troca o que ainda está no padrão do DMZ. Desligar: `story.unversedRebalance = false`.
- **Lutas no lugar certo:** o grupo é levado até o lugar da luta e o chefe aparece lá. Cell vai para a Arena do Cell; Freeza e as Forças Especiais Ginyu, para a nave do Freeza em Namekusei (com a história do DMZ Sparking ligada, ninguém é levado: o Sparking já monta cada luta no lugar dele, 5.8.3); os capangas do Babidi e o Vegeta Majin, para a nave do Babidi; Super Boo, para o Palácio de Kami; Kid Boo, para o Planeta Sagrado dos Kaioshins; Beerus, para o planeta dele (do Sparking); Nappa, os Saibamen, o Vegeta e o Oozaru, para a cratera do pouso; Cui, Dodoria e Zarbon, para Namekusei; Dr. Gero, para o laboratório dele; Spopovitch, para o Torneio de Artes Marciais. O `/dmzluta` também leva para o lugar certo antes da luta. O chefe não some mais na Arena do Cell (o DMZ Sparking apagava bicho lá dentro). Desligar: `story.battleStages = false`.
- **Viagens da história (4.29):**
  - O ano antes dos Saiyajins é no Planeta do Senhor Kaio. Quando eles pousam, você volta para a Terra, na cratera.
  - A viagem até Namekusei é dentro da nave redonda da Capsule Corp (4.31), com o aparelho de gravidade do DMZ sempre carregado. No fim do prazo a nave pousa em Namekusei e fica lá, com pernas e janelas, e o grupo sai pela porta. O desenho da nave é o do DMZ Sparking (a viagem de nave dele ainda vem desligada); sem o Sparking, uma esfera simples no mesmo formato.
  - Namekusei explode em 5 minutos: relógio na tela, tremores e explosões em volta. Com o DMZ Sparking (5.2.1), o relógio começa com a missão de fuga dele ("Saia do planeta e volte para a Terra", achar uma cápsula e escolher a Terra) e ninguém é teleportado: se o tempo acabar, o planeta explode em volta e tira vida até você sair (nunca mata). Sem o Sparking, começa depois da forma final do Freeza e quem ficar vai para o Palácio de Kami.
  - No fim dos 10 dias você vai para a Arena do Cell; no fim dos 7 anos, para o Torneio de Artes Marciais.
  - Desligar: `story.tripScenes = false` e `story.namekExplodes = false`. Tempo da explosão: `story.namekExplosionSeconds`.
- **Idade pela história (4.34):** seu personagem tem a idade do Goku na parte da história em que você está. No começo do Dragon Ball você é criança (12 anos), no 22º Torneio está um pouco maior (15), e depois dos três anos de treino com o Kami vira adulto (18). Daí em diante a idade só segue o calendário: 24 no Raditz, 30 no Cell, 37 no Boo. Ninguém envelhece. Quem começa direto na saga Saiyajin já é adulto. Só o corpo muda (tamanho, caixa de colisão); a força é a mesma. Oozaru e Super Saiyajin 4 continuam do tamanho de adulto. A idade aparece na tela de status, abaixo do nome. `/dmzidade` mostra a idade; `/dmzidade <anos>` fixa uma para testar e `/dmzidade historia` volta ao normal. Config: `story.aging`, `story.childScale` (0,65), `story.teenScale` (0,75).
- **Sem ajudantes na luta (4.37):** com o DMZ Sparking, os personagens que chegam só para lutar junto na história (Piccolo, Gohan, Kuririn...) ficam escondidos enquanto a luta acontece e voltam quando ela acaba, para o fim da cena. Os personagens das missões continuam. Desligar: `story.hideSparkingHelpers = false`.
- **Dificuldade da história (4.38):** com o DMZ Sparking, enquanto a dificuldade não é escolhida o mundo fica esperando, o personagem fica preso e a câmera gira. Agora, assim que a história começa e a dificuldade ainda falta, a tela de escolha abre sozinha (e abre de novo depois de 45 s se você fechar sem escolher). Desligar: `story.promptStoryDifficulty = false`.
- **Com o DMZ Sparking:** as páginas de missões dele (Agora, História, Episódios, Missões extras) abrem a árvore de missões do DragonMineZ (`story.keepDmzQuestMenu`). As cidades (West City, Central City, East City, Satan City) já vêm no Sparking e aparecem em terreno novo; para achar uma, use `/locate structure dmzsparking:west_city`.

## Treino dos drones na sala de gravidade (4.7)

Agache e clique com o botão direito no Aparelho de Gravidade. São 6 ondas de drones da Capsule Corp que voam em volta, miram (o olho vermelho pulsa e aparece a linha da mira) e disparam lasers. Saia da mira na hora certa e destrua todos os drones antes do tempo acabar. A partir da segunda onda, eles desviam de alguns golpes. Quanto maior a gravidade da sala, mais difícil o treino e maior o TP. Seu recorde fica salvo. Para parar, agache e clique no aparelho de novo.

## Combate dinâmico (4.7)

- **Zanzoken:** dê dash logo antes do golpe chegar. Você some e aparece nas costas de quem atacou, e o próximo golpe nele tira 30% a mais.
- **Golpe pesado:** 6 golpes seguidos sem parar terminam num soco que arremessa o inimigo longe, com tremida e zoom de câmera.
- **Perseguição:** dê dash enquanto o inimigo voa para aparecer na frente dele e continuar o combo. Dá para repetir, como o *Vanishing Assault* do Sparking Zero.
- **Parede e chão (5.8.1):** o inimigo arremessado pelo golpe pesado que bate numa parede ou no chão leva o impacto do próprio DMZ (fica tonto e caído, poeira, pedras, cratera se a regra do mundo deixar). Na hora da batida a perseguição vale de novo.
- **Chefes:** os chefes da história também somem às vezes e contra-atacam pelas costas.
- Tudo isso fica em `combat.*` no arquivo de configuração.

## Texturas HD (4.8)

O pacote **DMZ HD Texturepack 2.1, do ZoneMC**, vem dentro do mod, já ligado e por cima dos outros pacotes (aparece como "DMZ HD (ZoneMC)"). Ele foi feito para o DragonMineZ 2.1, e no 2.2.1 o desenho das raças, de várias roupas e das partículas mudou; por isso só entram as texturas que ainda encaixam (chefes das sagas, mestres, parte das roupas e as telas). Não ligue o .zip original do pack junto, porque ele desalinha as raças. O drone de treino e o Bubbles ganharam texturas novas em HD no mesmo estilo de anime (`tools/textures/hd_boxuv.py`).

## Metrópoles (4.9, precisa do DMZ Sparking)

**Só em mundo novo, nascendo com o terreno (4.44):** a metrópole é planejada assim que o Sparking acha as cidades, no começo do mundo, e cada pedaço de bairro aparece quando o chunk dele é gerado pela primeira vez, como qualquer estrutura. Nada é construído depois, na sua frente (na 4.43 a cidade parecia gerar sem parar). Mundo que já existia não ganha metrópole; o que já tinha sido construído fica. Tamanho: `cities.rings` (2 = 24 bairros, ~2.800 blocos; 1 = 8 bairros). Desligar: `cities.megaCities = false`.

As cidades do Sparking (West City, Central City, East City e Satan City) viram metrópoles **enormes**. Em volta de cada uma nascem bairros inteiros, cada um uma West City completa, montada com os próprios pedaços de 16×16 do Sparking (lidos do jar dele, nada é copiado) e girada para os bairros não ficarem iguais.

- **Tamanho:** com 2 anéis (padrão), a cidade vira 5×5 bairros, uns 2800 × 2800 blocos. Com 3 anéis, 7×7 (`cities.rings`).
- **Construção:** os bairros são construídos aos poucos, perto de quem está andando por lá, como o Sparking faz com a cidade dele. O terreno é aplainado no nível da cidade, com aterro embaixo e o morro cortado em cima. Funciona também com cidades que já existem no seu mundo.
- **Monstros:** não nascem monstros nas ruas dos bairros.
- **Ajustes:** `cities.buildMillisPerTick` (velocidade da construção), `cities.buildRadius` (distância em volta de cada jogador), `cities.groundOffset` (altura do chão). Para desligar: `cities.megaCities = false`.

## Espaço do Dragon Block Noea (4.45)

Com o DMZ Sparking e o Dragon Block Noea juntos, o espaço é o do Noea:
- **Voando ou de cápsula:** passando da altura 500 na Terra, o Noea leva ao Espaço Profundo dele (depois que a história libera o voo espacial). O Sparking não leva mais ao espaço dele quem voa acima de 700.
- **Menu da cápsula:** a viagem entre Terra, Namekusei e o planeta Vegeta não passa mais pelo espaço do Sparking; a cápsula viaja direto, como no DragonMineZ.
- **Yardrat:** entra no menu da cápsula depois de derrotar o Freeza 100%, como o Goku foi parar lá. É lá que se aprende o Teletransporte.
- Desligar: `integrations.noeaSpace = false`.

## Grupo (party) do DMZ

- **TP dividido:** o DMZ 2.2.1 só dividia o TP com o grupo se quem ganhou tivesse a Transmissão Instantânea. Agora divide com quem está no mesmo mundo e dentro do alcance do grupo (`partyQuestShareRange` do DMZ), na proporção do DMZ (`partyTpShareRatio`). Desligar: `party.fixTpShare = false`.
- **Missões:** o DMZ só contava a missão para quem do grupo já a tinha aceitado. Agora, quando alguém termina uma missão, quem está perto e já podia fazê-la (a anterior da saga feita) também a termina; a recompensa fica esperando na árvore. Desligar: `party.shareQuestCompletion = false`.
- A **Venda de Treino** não esconde mais o cabelo (entra na lista `helmetsThatKeepHair` do DMZ).

## Comandos
| Comando | O que faz |
|---|---|
| `/auracontrol` | Mostra a forma atual (id `grupo:forma`), o selo, o domínio, o ki poupado, o poder, o crítico e a tolerância |
| `/auracontrol toggle` | Igual à tecla N |
| `/dmzpronto` | Termina o prazo de treino e chama o inimigo agora |
| `/dmzprazo <id>` | Começa um prazo de treino (teste, op): saiyans, namek, zenkai, androids, cell_games, buu, kaioshin, beerus, golden_frieza |
| `/dmzviagem <cena>` | Vai para uma cena da história (teste, op): kaio, nave, namek, explosao, cratera, arena, torneio, palacio, terra |
| `/dmztreino <treino>` | Começa um treino da história perto do mestre dele; `parar` encerra (op: qualquer lugar, nível, `lista`, `zerar`) |
| `/dmzluta <chefe>` | Testa a luta cinematográfica: freeza2, freeza, freeza100, cell, cellsuper, vegetamajin, superbuu, kidbuu, beerus (op) |
| `/dmzduo <chefe> [fase]` | Testa a luta com um parceiro automático para cenas de dupla (op) |
| `/auracontrol list` | Domínio em todas as formas treinadas |
| `/auracontrol reload` | Recarrega `config/dmzkicontrol.json` (op) |
| `/auracontrol mastery set <alvos> <0-100>` | Define o domínio na forma atual (op) |
| `/auracontrol mastery setform <alvos> <grupo:forma> <0-100>` | Define o domínio numa forma específica (op) |
| `/auracontrol mastery reset <alvos>` | Zera o domínio (op) |

## Balanceamento: `config/dmzkicontrol.json`
O arquivo é criado na primeira execução. Para cada forma, o valor final é **valor do tier × domínio (0 a 1)**.
- `forms`: ids exatos (veja com `/auracontrol`, por exemplo `"supersaiyan:supersaiyan3"`).
- `rules`: busca por trecho do id. **A primeira regra que casar vence.**
- `defaultTier`: usado quando nada casa.
- Cada tier tem `maxKiReduction`, `maxPowerBonus`, `maxCritBonus` e `trainTimeMultiplier` (quanto maior, mais difícil de dominar).

Regras padrão (ki poupado e tempo de domínio, em relação aos 15 min base):
| Trecho do id | Ki poupado | Tempo de domínio | Por quê |
|---|---|---|---|
| `blue` | 80% | 2× | o princípio da saga Black |
| `god` | 60% | 1,5× | |
| `ultrainstinct` / `ultraego` | 30% | 2,5× | |
| `kaioken` | 15% | | |
| `supersaiyan4` | 40% | | |
| `supersaiyan3` | 25% | | é notoriamente gastão |
| `supersaiyan2` | 40% | | |
| `mastered` | 60% | rápido | o SSJ Full Power já é eficiente |
| `grade` | 20% | | as graduações 2 e 3 são ineficientes |

Também dá para ajustar: `requiredSkill` (deixe `""` para liberar o selo sem a skill),
`stackFormPenalty` (o selo rende metade com Kaioken ou UI por cima), `hideAura`,
`auraToggleReleasesSeal`, `chargingReleasesSeal`, `energyRegenBonus` e os blocos `strain` e `burst`.

## Super Saiyajin God e Blue (opcional)
O DragonMineZ 2.2 não traz o SSJ Blue de fábrica: só o SSJ God do ritual. Para ter o Blue, siga estes passos:
1. Copie `extras/saiyan_godforms.json` para `config/dragonminez/races/saiyan/forms/` no servidor ou no mundo.
2. Rode `/dmzreload config`.
3. Libere a skill de formas divinas: `/dmzskill set godforms 2 <jogador>`. O nível 1 dá o SSJ God; o nível 2 dá o SSJ Blue, que pede 25% de domínio no God.

O Blue foi feito para ser forte (×5,5) e **muito caro** (drena 0,95). É aí que o selo faz diferença.
Todos os valores ficam no próprio JSON, no formato de [Custom Forms](https://wiki.dragonminez.com/wiki/Custom_Forms).

## Como gerar o .jar

**Opção A: GitHub (sem instalar nada)**
1. Abra a aba **Actions**, escolha **Build add-on jar** e clique em **Run workflow**. Um push para `main` ou `master` também inicia o build.
2. Baixe o artefato `dragonminez-evolution-jar` no fim da execução. O workflow também publica a release `v<versão>` com `DragonMineZ-Evolution-<versão>.jar`.

**Opção B: no PC (Java 17)**
1. Coloque o jar do DMZ em `libs/` com o nome `dragonminez-2.2.1.jar`. Use o jar normal, **não** o `-slim`. Se a sua versão for outra, ajuste `dmz_version` em `gradle.properties`.
2. Rode `gradlew build` (Windows: `gradlew.bat build`). O jar `DragonMineZ-Evolution-<mod_version>.jar` sai em `build/libs/`.
3. Para testar: `gradlew runClient`. O usuário de dev "Dev" está na whitelist das versões alfa do DMZ.

O add-on precisa estar no cliente e no servidor, junto com a mesma versão do DMZ.
**Não** use junto com Legendary Tooltips, Epic Fight ou Better Combat, porque o DMZ se recusa a iniciar com eles.

## Como funciona por dentro
O DMZ cobra o upkeep da forma uma vez por segundo, usando `StatsData.getEffectiveEnergyDrain()`.
Esse método é público, então o add-on sabe exatamente quanto será cobrado. A cada tick ele compara o ki
com o tick anterior, descontando a regeneração do mesmo tick (`EnergyRegenEvent`). Quando o upkeep
aparece, ele devolve `redução × upkeep`.
Gastos de ataque, dash, esquiva e troca de forma são ignorados (`KiAttackFireEvent`, `PlayerDashEvent`, …).
A sincronização com o cliente usa o próprio delta-sync do DMZ.

Licença: GPL-3.0-or-later, a mesma família do DragonMineZ.


## Discos de música (5.14)

Quatro discos novos, que aparecem sempre no minigame de ritmo do DragonMineZ, sem precisar ter o disco no inventário (o DMZ monta as notas de cada música pelo áudio) e tocam na jukebox. Ficam na aba de Ferramentas do criativo:

- Iku the Kid — Romance da 0
- Iku the Kid — Set 002 Rádio Meia Noite
- Iku the Kid — Deixe Inflamar (prod. Ohayomatsu)
- Yung Exu — Quem Matou Mário Covas

## Creditos

- Sagas do Moro e do Granolah, modelos e texturas dos personagens delas e o Planeta Cereal: **DMZ Ultra**, de DarkForest, usados com permissão.

- **Dragon Block Noea**, de ButterJaffa e contribuidores: o DragonMineZ Evolution reconhece as formas do Noea
  (Rose, Beast, Golden/Black, Orange Piccolo, Ki Divino) no Aura Control quando os dois estao instalados.
  Feito com permissao do autor. Nenhum codigo ou asset do Noea e incluido neste mod.
- **DMZ Sparking**, de Yami: o DragonMineZ Evolution se conecta as sagas do Super (os niveis do Aura Control
  acompanham a licao do Whis e o arco do Black), a meditacao (meditar selado treina o dominio e alivia a tensao)
  e ao Blue Aperfeicoado (ja transforma com a aura selada). Feito com permissao do autor; nenhum codigo ou asset
  do Sparking e incluido neste mod.
- Com os dois instalados, o Instinto Superior usa so o desvio do Sparking (o desvio automatico do Noea e
  desligado por um mixin opcional; volta com `integrations.noeaUltraInstinctDodge: true` em
  `config/dmzkicontrol.json`). A raiva crescente do Ultra Ego do Noea continua igual.
- **CMU Graphics Lab Motion Capture Database** (mocap.cs.cmu.edu), criado com o apoio da NSF EIA-0196217, de uso livre: base dos socos e chutes das lutas (`tools/animation/mocap_strikes.py`). As reações de quem apanha foram animadas à mão (`tools/animation/reactions.py`).
- **Mixamo** (mixamo.com, Adobe): mortal chutando, chute giratório, chute circular, uppercut e duas reações de apanhar (`tools/animation/mixamo_moves.py`). Os arquivos originais não vão no mod; só as rotações convertidas para o boneco do DMZ.
- **Impact Sounds**, de **Kenney** (kenney.nl), licença CC0: os socos das lutas, misturados com camadas sintetizadas (`tools/sounds/make_sounds.py`).
- **DMZ HD Texturepack 2.1**, de **ZoneMC**: as texturas HD dos personagens, raças, sagas, mestres, roupas e telas vêm embutidas no mod como um pacote de recursos que já fica ligado. Incluído com permissão do autor. Os arquivos que não servem mais no DragonMineZ 2.2.1 (5ª forma dos Demônios do Gelo e Janemba, cujos modelos mudaram) ficaram de fora. Para desligar: `textures.hdPack = false` (reinicie o jogo).
- **Músicas dos discos** (minigame de ritmo do DragonMineZ), usadas com permissão dos artistas: **Iku the Kid** — "Romance da 0", "Set 002 Rádio Meia Noite" e "Deixe Inflamar" (prod. Ohayomatsu); **Yung Exu** — "Quem Matou Mário Covas".
- **DragonMineZ**, base de tudo.
