"""Golpes no estilo Dragon Ball para o boneco do DMZ (root > waist > head/body/bracos; pernas no root).

Cada golpe e uma lista de poses-chave (tempo, pose, curva ate a proxima). O script reamostra a 40 quadros/s
com a curva escolhida, para o GeckoLib so interpolar entre quadros proximos (fica liso a 60 fps).
Eixos do DMZ: braco x -90 = para a frente; perna x -90 = chute para a frente; waist/root x+ = inclina para a
frente; waist y+ = gira o ombro direito para a frente; root position z- = avanca.
"""
import json, math, sys

FPS = 40
BONES = ["root", "waist", "head", "right_arm", "left_arm", "right_leg", "left_leg"]

def ease(kind, u):
    if kind == "lin": return u
    if kind == "in": return u * u * u                      # acelera (golpe chegando)
    if kind == "out": return 1 - (1 - u) ** 3               # desacelera (recuo, pouso)
    if kind == "snap": return 1 - (1 - u) ** 5              # estalo quase instantaneo
    if kind == "hold": return 0.0
    return u * u * (3 - 2 * u)                              # io

def P(**bones):
    """pose: bone=dict(r=[..], p=[..], s=[..])"""
    return bones

def val(pose, bone, ch):
    d = {"r": [0, 0, 0], "p": [0, 0, 0], "s": [1, 1, 1]}[ch]
    return pose.get(bone, {}).get(ch, d)

STEP = 12  # "animacao em dois" do anime: preparacao e recuo seguram a pose em degraus de 1/12 s

def build(keys, length, stepped=False):
    """keys: [(t, pose, curve_to_next)]. stepped: preparacao/recuo em degraus (o golpe em si continua liso)."""
    out = {}
    n = int(round(length * FPS))
    for b in BONES:
        # sem escala: braco/perna esticando no golpe deixava os bonecos com cara de massinha
        for ch, name in (("r", "rotation"), ("p", "position")):
            used = any(ch in k[1].get(b, {}) for k in keys)
            if not used: continue
            frames = {}
            for f in range(n + 1):
                t = f / FPS
                i = 0
                while i + 1 < len(keys) and keys[i + 1][0] <= t + 1e-9: i += 1
                if i + 1 >= len(keys):
                    v = val(keys[i][1], b, ch)
                else:
                    t0, p0, cv = keys[i]
                    t1, p1, _ = keys[i + 1]
                    tt = t
                    if stepped and cv in ("in", "out", "io"):
                        tt = max(t0, math.floor((t - t0) * STEP + 1e-6) / STEP + t0)
                    u = ease(cv, (tt - t0) / (t1 - t0))
                    a, c = val(p0, b, ch), val(p1, b, ch)
                    v = [a[j] + (c[j] - a[j]) * u for j in range(3)]
                frames["%.4f" % t] = {"vector": [round(x, 3) for x in v]}
            # tira quadros repetidos
            ks = sorted(frames, key=float)
            keep = {}
            for j, k in enumerate(ks):
                if 0 < j < len(ks) - 1 and frames[k] == frames[ks[j - 1]] == frames[ks[j + 1]]: continue
                keep[k] = frames[k]
            out.setdefault(b, {})[name] = keep
    return {"animation_length": length, "bones": out}

# ---------------------------------------------------------------- poses base
GUARD = P(root=dict(r=[6, 0, 0], p=[0, -0.6, 0]), waist=dict(r=[6, 12, 0]),
          right_arm=dict(r=[-55, 10, 12]), left_arm=dict(r=[-70, -18, -8]),
          right_leg=dict(r=[14, 0, 3]), left_leg=dict(r=[-16, 0, -3]))

MOVES = {}

# Arrancada + soco direto (Goku chegando voando no Cell).
# waist y- = ombro direito vai para a frente (y+ = recua o ombro direito, preparacao).
# Braco "horizontal para a frente" com o corpo inclinado L graus: x = -90 - L.
MOVES["dbz_dash_punch"] = (0.6, [
    # voando deitado, punho esquerdo na frente, direito armado na cintura
    (0.00, P(root=dict(r=[62, 0, 0], p=[0, 6, 13]), head=dict(r=[-52, 0, 0]), waist=dict(r=[0, 18, 0]),
             right_arm=dict(r=[18, 6, 14]), left_arm=dict(r=[-150, -6, -4]),
             right_leg=dict(r=[14, 0, 4]), left_leg=dict(r=[6, 0, -4])), "in"),
    (0.10, P(root=dict(r=[44, 0, 0], p=[0, 4, 8]), head=dict(r=[-36, 0, 0]), waist=dict(r=[4, 38, 0]),
             right_arm=dict(r=[30, 10, 20]), left_arm=dict(r=[-132, -6, -4]),
             right_leg=dict(r=[30, 0, 4]), left_leg=dict(r=[-4, 0, -4])), "in"),
    # estica o braco no quadro mais rapido (some no borrao) e encosta em 0,16
    (0.14, P(root=dict(r=[16, 0, 0], p=[0, 0.5, -1]), head=dict(r=[-18, 0, 0]), waist=dict(r=[10, -22, 0]),
             right_arm=dict(r=[-112, 2, 6], s=[1, 1.3, 1]), left_arm=dict(r=[24, -8, -18]),
             right_leg=dict(r=[32, 0, 4]), left_leg=dict(r=[-22, 0, -4])), "snap"),
    (0.16, P(root=dict(r=[14, 0, 0], p=[0, 0, -3]), head=dict(r=[-18, 0, 0]), waist=dict(r=[12, -36, 0]),
             right_arm=dict(r=[-116, 2, 4]), left_arm=dict(r=[36, -10, -24]),
             right_leg=dict(r=[34, 0, 4]), left_leg=dict(r=[-24, 0, -4])), "lin"),
    # segura o punho enterrado (o congelamento do impacto cai aqui)
    (0.30, P(root=dict(r=[15, 0, 0], p=[0, 0, -3.6]), head=dict(r=[-19, 0, 0]), waist=dict(r=[13, -38, 0]),
             right_arm=dict(r=[-117, 2, 4]), left_arm=dict(r=[38, -10, -24]),
             right_leg=dict(r=[35, 0, 4]), left_leg=dict(r=[-25, 0, -4])), "out"),
    (0.60, GUARD, "io"),
])

# Soco no estomago com o corpo todo (Gohan SSJ2 no Cell): base baixa, ombro e peso para a frente
MOVES["dbz_gut_punch"] = (0.75, [
    (0.00, GUARD, "out"),
    (0.09, P(root=dict(r=[6, 0, 0], p=[0, -2.5, 2]), head=dict(r=[-6, 0, 0]), waist=dict(r=[12, 46, 0]),
             right_arm=dict(r=[40, 12, 16]), left_arm=dict(r=[-96, -20, -8]),
             right_leg=dict(r=[20, 0, 4]), left_leg=dict(r=[-22, 0, -4])), "in"),
    (0.16, P(root=dict(r=[10, 0, 0], p=[0, -3, -4]), head=dict(r=[-26, 0, 0]), waist=dict(r=[22, -18, 0]),
             right_arm=dict(r=[-98, 2, 6], s=[1, 1.28, 1]), left_arm=dict(r=[30, -12, -22]),
             right_leg=dict(r=[38, 0, 4]), left_leg=dict(r=[-28, 0, -6])), "snap"),
    (0.19, P(root=dict(r=[12, 0, 0], p=[0, -3.2, -6.5]), head=dict(r=[-30, 0, 0]), waist=dict(r=[24, -34, 0]),
             right_arm=dict(r=[-105, 0, 4]), left_arm=dict(r=[40, -12, -24]),
             right_leg=dict(r=[42, 0, 4]), left_leg=dict(r=[-30, 0, -6])), "lin"),
    (0.46, P(root=dict(r=[13, 0, 0], p=[0, -3.3, -7]), head=dict(r=[-31, 0, 0]), waist=dict(r=[25, -35, 0]),
             right_arm=dict(r=[-106, 0, 4]), left_arm=dict(r=[41, -12, -24]),
             right_leg=dict(r=[43, 0, 4]), left_leg=dict(r=[-31, 0, -6])), "out"),
    (0.75, GUARD, "io"),
])

# Chute voador (Goku atravessando de lado): corpo deitado para tras, perna da frente reta no estomago.
# Perna horizontal com o corpo inclinado para tras B graus: x = -90 + B.
MOVES["dbz_flying_kick"] = (0.65, [
    (0.00, GUARD, "out"),
    (0.08, P(root=dict(r=[-10, 0, 0], p=[0, 2, 2]), waist=dict(r=[-4, 18, 0]), head=dict(r=[8, 0, 0]),
             right_arm=dict(r=[24, 0, 30]), left_arm=dict(r=[-70, 0, -30]),
             right_leg=dict(r=[-60, 0, 6]), left_leg=dict(r=[-70, 0, -4])), "in"),
    (0.15, P(root=dict(r=[-36, 0, 0], p=[0, 4, -13]), waist=dict(r=[-6, 8, 0]), head=dict(r=[30, 0, 0]),
             right_arm=dict(r=[40, 10, 44]), left_arm=dict(r=[30, -10, -44]),
             right_leg=dict(r=[-48, 0, 4], s=[1, 1.25, 1]), left_leg=dict(r=[-4, 0, -4])), "snap"),
    (0.18, P(root=dict(r=[-40, 0, 0], p=[0, 4, -16]), waist=dict(r=[-8, 6, 0]), head=dict(r=[34, 0, 0]),
             right_arm=dict(r=[46, 10, 50]), left_arm=dict(r=[36, -10, -50]),
             right_leg=dict(r=[-46, 0, 4]), left_leg=dict(r=[2, 0, -4])), "lin"),
    (0.36, P(root=dict(r=[-41, 0, 0], p=[0, 4, -16.5]), waist=dict(r=[-9, 6, 0]), head=dict(r=[35, 0, 0]),
             right_arm=dict(r=[47, 10, 51]), left_arm=dict(r=[37, -10, -51]),
             right_leg=dict(r=[-45, 0, 4]), left_leg=dict(r=[3, 0, -4])), "out"),
    (0.65, GUARD, "io"),
])

# Gancho que lanca para cima: agacha fundo e explode para cima com o braco reto no queixo
MOVES["dbz_rising_uppercut"] = (0.8, [
    (0.00, GUARD, "out"),
    (0.11, P(root=dict(r=[12, 0, 0], p=[0, -4, 1]), waist=dict(r=[22, 36, 0]), head=dict(r=[-18, 0, 0]),
             right_arm=dict(r=[24, 10, 14]), left_arm=dict(r=[-80, -20, -10]),
             right_leg=dict(r=[26, 0, 4]), left_leg=dict(r=[-30, 0, -4])), "in"),
    (0.19, P(root=dict(r=[2, 0, 0], p=[0, 4, -4]), waist=dict(r=[-6, -28, -8]), head=dict(r=[-24, 0, 0]),
             right_arm=dict(r=[-136, 8, 2], s=[1, 1.3, 1]), left_arm=dict(r=[30, -10, -20]),
             right_leg=dict(r=[14, 0, 4]), left_leg=dict(r=[-24, 0, -4])), "snap"),
    (0.22, P(root=dict(r=[0, 0, 0], p=[0, 6, -4.5]), waist=dict(r=[-10, -34, -10]), head=dict(r=[-30, 0, 0]),
             right_arm=dict(r=[-150, 6, 0]), left_arm=dict(r=[36, -10, -24]),
             right_leg=dict(r=[18, 0, 4]), left_leg=dict(r=[-20, 0, -4])), "lin"),
    (0.45, P(root=dict(r=[-1, 0, 0], p=[0, 6.5, -4.6]), waist=dict(r=[-11, -35, -10]), head=dict(r=[-31, 0, 0]),
             right_arm=dict(r=[-168, 6, 0]), left_arm=dict(r=[37, -10, -24]),
             right_leg=dict(r=[19, 0, 4]), left_leg=dict(r=[-19, 0, -4])), "out"),
    (0.80, GUARD, "io"),
])

# Martelo duplo (maos juntas acima da cabeca, desce com o corpo todo na cabeca do chefe)
MOVES["dbz_hammer"] = (0.75, [
    (0.00, GUARD, "out"),
    (0.13, P(root=dict(r=[-12, 0, 0], p=[0, 1, 1]), head=dict(r=[-20, 0, 0]), waist=dict(r=[-18, 0, 0]),
             right_arm=dict(r=[-200, 0, -16]), left_arm=dict(r=[-200, 0, 16]),
             right_leg=dict(r=[-30, 0, 4]), left_leg=dict(r=[10, 0, -4])), "in"),
    (0.19, P(root=dict(r=[18, 0, 0], p=[0, 0, -2]), head=dict(r=[-26, 0, 0]), waist=dict(r=[26, 0, 0]),
             right_arm=dict(r=[-92, 0, -14], s=[1, 1.3, 1]), left_arm=dict(r=[-92, 0, 14], s=[1, 1.3, 1]),
             right_leg=dict(r=[-10, 0, 4]), left_leg=dict(r=[24, 0, -4])), "snap"),
    (0.22, P(root=dict(r=[22, 0, 0], p=[0, 0, -3]), head=dict(r=[-30, 0, 0]), waist=dict(r=[30, 0, 0]),
             right_arm=dict(r=[-72, 0, -14]), left_arm=dict(r=[-72, 0, 14]),
             right_leg=dict(r=[-8, 0, 4]), left_leg=dict(r=[28, 0, -4])), "lin"),
    (0.46, P(root=dict(r=[23, 0, 0], p=[0, 0, -3.2]), head=dict(r=[-31, 0, 0]), waist=dict(r=[31, 0, 0]),
             right_arm=dict(r=[-70, 0, -14]), left_arm=dict(r=[-70, 0, 14]),
             right_leg=dict(r=[-7, 0, 4]), left_leg=dict(r=[29, 0, -4])), "out"),
    (0.75, GUARD, "io"),
])

def tighten(name, hold=0.04, back=0.2):
    """Encurta a pose parada no contato e a volta para a guarda. O congelamento do impacto (hitstop) ja pausa a
    animacao no contato; com a pausa embutida tambem, o golpe ficava parado em dobro ("poses paradas")."""
    length, keys = MOVES[name]
    snap = next(i for i, k in enumerate(keys) if k[2] == "snap")
    out, t = [], 0.0
    for i, (t0, pose, cv) in enumerate(keys):
        if i > 0:
            d = t0 - keys[i - 1][0]
            if i == snap + 2: d = min(d, hold)          # contato -> fim da pose segurada
            elif i == snap + 3: d = min(d, back)        # volta para a guarda
            t += d
        out.append((round(t, 4), pose, cv))
    MOVES[name] = (round(t, 4), out)

for _n in ("dbz_dash_punch", "dbz_gut_punch", "dbz_flying_kick", "dbz_rising_uppercut", "dbz_hammer"):
    tighten(_n)

# Defesa de bracos cruzados (Goku segurando o pisao do Cell) - pose mantida
BLOCK = P(root=dict(r=[4, 0, 0], p=[0, -2.4, 0]), head=dict(r=[16, 0, 0]), waist=dict(r=[10, 0, 0]),
          right_arm=dict(r=[-128, -30, -12]), left_arm=dict(r=[-128, 30, 12]),
          right_leg=dict(r=[-22, 0, 8]), left_leg=dict(r=[22, 0, -8]))
MOVES["dbz_cross_block"] = (0.4, [
    (0.00, GUARD, "snap"),
    (0.08, P(**{**BLOCK, "root": dict(r=[6, 0, 0], p=[0, -3.4, 0.8])}), "out"),
    (0.40, BLOCK, "hold"),
])

# Kamehameha de uma mao (Gohan no Cell Super Perfeito: o braco esquerdo machucado pendurado).
# Corpo de lado, ombro direito para a frente, braco direito reto, pernas abertas segurando o tranco.
def kame_onehand():
    keys = []
    for i, t in enumerate([0, 0.1, 0.2, 0.3, 0.4]):
        j = [0, 1.6, -1.2, 1.4, 0][i]   # tremendo de esforco
        keys.append((t, P(root=dict(r=[8, 0, 0], p=[0, -1.8, 0.4]), waist=dict(r=[10 + j * 0.5, -34 + j, 0]),
                          head=dict(r=[-14, 18, 0]),
                          right_arm=dict(r=[-96 + j, 6, 6]), left_arm=dict(r=[5, 2, -5 + j * 0.5]),
                          right_leg=dict(r=[30, 0, 6]), left_leg=dict(r=[-26, 0, -8])), "io"))
    return keys
MOVES["dbz_kame_onehand_loop"] = (0.4, kame_onehand())

# Guarda de luta (loop leve, respirando)
def guard_loop():
    keys = []
    for i, t in enumerate([0, 0.5, 1.0]):
        k = 0.6 if i == 1 else 0
        g = json.loads(json.dumps(GUARD))
        g["root"]["p"] = [0, -0.6 - k, 0]
        g["waist"]["r"] = [6 + k * 2, 12, 0]
        keys.append((t, g, "io"))
    return keys
MOVES["dbz_guard"] = (1.0, guard_loop())


# Rajada de socos (varios socos seguidos, os bracos somem no borrao) - loop de 0,24 s
def rush_loop():
    L = 10
    R_OUT = dict(r=[-90 - L, 2, 4], s=[1, 1.25, 1]); R_IN = dict(r=[-28, 10, 14])
    L_OUT = dict(r=[-90 - L, -2, -4], s=[1, 1.25, 1]); L_IN = dict(r=[-28, -10, -14])
    a = P(root=dict(r=[L, 0, 0], p=[0, -0.8, -0.6]), waist=dict(r=[4, -20, 0]), head=dict(r=[-L - 2, 8, 0]),
          right_arm=R_OUT, left_arm=L_IN, right_leg=dict(r=[16, 0, 4]), left_leg=dict(r=[-18, 0, -4]))
    b = P(root=dict(r=[L, 0, 0], p=[0, -0.8, -0.2]), waist=dict(r=[4, 20, 0]), head=dict(r=[-L - 2, -8, 0]),
          right_arm=R_IN, left_arm=L_OUT, right_leg=dict(r=[16, 0, 4]), left_leg=dict(r=[-18, 0, -4]))
    return [(0.00, a, "snap"), (0.12, b, "snap"), (0.24, a, "snap")]
MOVES["dbz_rush_loop"] = (0.24, rush_loop())

# Rajada de ki (Vegeta disparando com as duas maos alternadas) - loop de 0,3 s
def volley_loop():
    a = P(root=dict(r=[4, 0, 0], p=[0, -1, 0]), waist=dict(r=[2, -14, 0]), head=dict(r=[-6, 6, 0]),
          right_arm=dict(r=[-96, 4, 10]), left_arm=dict(r=[-60, -14, -16]),
          right_leg=dict(r=[22, 0, 6]), left_leg=dict(r=[-20, 0, -6]))
    b = P(root=dict(r=[4, 0, 0], p=[0, -1, 0]), waist=dict(r=[2, 14, 0]), head=dict(r=[-6, -6, 0]),
          right_arm=dict(r=[-60, 14, 16]), left_arm=dict(r=[-96, -4, -10]),
          right_leg=dict(r=[22, 0, 6]), left_leg=dict(r=[-20, 0, -6]))
    return [(0.00, a, "snap"), (0.15, b, "snap"), (0.30, a, "snap")]
MOVES["dbz_ki_volley_loop"] = (0.3, volley_loop())

# Genki Dama: os dois bracos esticados para o ceu, cabeca olhando para cima, tremendo de esforco (loop)
def spirit_raise():
    keys = []
    for i, t in enumerate([0, 0.35, 0.7, 1.0]):
        j = [0, 1.5, -1.2, 0][i]
        keys.append((t, P(root=dict(r=[-4, 0, 0], p=[0, -0.4 + j * 0.1, 0]), waist=dict(r=[-6, 0, 0]),
                          head=dict(r=[-34 + j, 0, 0]),
                          right_arm=dict(r=[-176 + j, 0, -10]), left_arm=dict(r=[-176 - j, 0, 10]),
                          right_leg=dict(r=[6, 0, 5]), left_leg=dict(r=[-6, 0, -5])), "io"))
    return keys
MOVES["dbz_spirit_raise_loop"] = (1.0, spirit_raise())

# Genki Dama: arremesso - joga os bracos para tras e depois para a frente com o corpo todo, segura no fim
MOVES["dbz_spirit_throw"] = (0.7, [
    (0.00, P(root=dict(r=[-4, 0, 0], p=[0, -0.4, 0]), waist=dict(r=[-6, 0, 0]), head=dict(r=[-34, 0, 0]),
             right_arm=dict(r=[-176, 0, -10]), left_arm=dict(r=[-176, 0, 10]),
             right_leg=dict(r=[6, 0, 5]), left_leg=dict(r=[-6, 0, -5])), "out"),
    (0.16, P(root=dict(r=[-14, 0, 0], p=[0, 0, 1.2]), waist=dict(r=[-18, 0, 0]), head=dict(r=[-30, 0, 0]),
             right_arm=dict(r=[-206, 0, -14]), left_arm=dict(r=[-206, 0, 14]),
             right_leg=dict(r=[-12, 0, 5]), left_leg=dict(r=[14, 0, -5])), "in"),
    (0.26, P(root=dict(r=[16, 0, 0], p=[0, -0.6, -1.6]), waist=dict(r=[20, 0, 0]), head=dict(r=[-24, 0, 0]),
             right_arm=dict(r=[-118, 0, -12], s=[1, 1.2, 1]), left_arm=dict(r=[-118, 0, 12], s=[1, 1.2, 1]),
             right_leg=dict(r=[-26, 0, 5]), left_leg=dict(r=[24, 0, -5])), "out"),
    (0.70, P(root=dict(r=[14, 0, 0], p=[0, -0.6, -1.4]), waist=dict(r=[18, 0, 0]), head=dict(r=[-22, 0, 0]),
             right_arm=dict(r=[-112, 0, -12]), left_arm=dict(r=[-112, 0, 12]),
             right_leg=dict(r=[-24, 0, 5]), left_leg=dict(r=[22, 0, -5])), "hold"),
])

# Voando para cima do inimigo (Goku indo contra o Vegeta): corpo inclinado para a frente, punho direito armado
# na frente do peito, o esquerdo puxado para tras, pernas arrastando atras. Loop de 0,6 s com o corpo balancando.
def fly_dash():
    keys = []
    for i, t in enumerate([0, 0.3, 0.6]):
        k = 1 if i == 1 else 0
        keys.append((t, P(root=dict(r=[36 + k * 2, 0, 0], p=[0, -0.5 - k * 0.3, 0]), head=dict(r=[-32 - k * 2, 0, 0]),
                          waist=dict(r=[4, -16, 0]),
                          right_arm=dict(r=[-100 + k * 3, 8, 12]), left_arm=dict(r=[30 - k * 4, -6, -16]),
                          right_leg=dict(r=[22 + k * 3, 0, 4]), left_leg=dict(r=[6 - k * 3, 0, -5])), "io"))
    return keys
MOVES["dbz_fly_dash_loop"] = (0.6, fly_dash())

# Pego pela perna e girado (Cell arremessando): deitado de costas, pes na mao do chefe, cabeca para fora,
# bracos jogados para tras pelo giro, a perna solta abrindo. Loop de 0,3 s tremendo.
def swung():
    keys = []
    for i, t in enumerate([0, 0.15, 0.3]):
        k = 1 if i == 1 else 0
        keys.append((t, P(root=dict(r=[-86 - k * 4, 0, 0], p=[0, 0, 0]), head=dict(r=[-10 + k * 8, 0, 0]),
                          right_arm=dict(r=[168 - k * 14, 4, 18]), left_arm=dict(r=[162 + k * 10, -4, -22]),
                          right_leg=dict(r=[0, 0, 2]), left_leg=dict(r=[26 + k * 10, 0, -14])), "io"))
    return keys
MOVES["dbz_swung_loop"] = (0.3, swung())

# Makankosappo (Piccolo): dois dedos na testa carregando, depois o braco esticado apontando.
def makanko_charge():
    keys = []
    for i, t in enumerate([0, 0.2, 0.4]):
        k = 0.8 if i == 1 else 0
        keys.append((t, P(root=dict(r=[4, 0, 0], p=[0, -0.4, 0]), waist=dict(r=[4, -14, 0]), head=dict(r=[10 + k, 6, 0]),
                          right_arm=dict(r=[-158 + k * 2, 18, -28]), left_arm=dict(r=[-38, -10, -12]),
                          right_leg=dict(r=[12, 0, 4]), left_leg=dict(r=[-14, 0, -4])), "io"))
    return keys
MOVES["dbz_makanko_charge_loop"] = (0.4, makanko_charge())

MOVES["dbz_makanko_fire"] = (0.9, [
    (0.00, P(root=dict(r=[4, 0, 0], p=[0, -0.4, 0]), waist=dict(r=[4, -14, 0]), head=dict(r=[10, 6, 0]),
             right_arm=dict(r=[-158, 18, -28]), left_arm=dict(r=[-38, -10, -12]),
             right_leg=dict(r=[12, 0, 4]), left_leg=dict(r=[-14, 0, -4])), "snap"),
    (0.08, P(root=dict(r=[8, 0, 0], p=[0, -0.6, -1.2]), waist=dict(r=[8, 20, 0]), head=dict(r=[-4, -6, 0]),
             right_arm=dict(r=[-94, 2, 2], s=[1, 1.25, 1]), left_arm=dict(r=[-20, -6, -26]),
             right_leg=dict(r=[22, 0, 4]), left_leg=dict(r=[-24, 0, -4])), "out"),
    (0.90, P(root=dict(r=[8, 0, 0], p=[0, -0.6, -1.3]), waist=dict(r=[8, 21, 0]), head=dict(r=[-4, -6, 0]),
             right_arm=dict(r=[-93, 2, 2]), left_arm=dict(r=[-20, -6, -26]),
             right_leg=dict(r=[22, 0, 4]), left_leg=dict(r=[-24, 0, -4])), "hold"),
])

# Final Flash (Vegeta): bracos abertos carregando, depois as duas palmas juntas na frente.
def flash_charge():
    keys = []
    for i, t in enumerate([0, 0.25, 0.5]):
        k = 1.0 if i == 1 else 0
        keys.append((t, P(root=dict(r=[-4, 0, 0], p=[0, -0.2, 0]), waist=dict(r=[-6 - k, 0, 0]), head=dict(r=[-12, 0, 0]),
                          right_arm=dict(r=[-10, 0, 96 + k * 2]), left_arm=dict(r=[-10, 0, -96 - k * 2]),
                          right_leg=dict(r=[8, 0, 6]), left_leg=dict(r=[-8, 0, -6])), "io"))
    return keys
MOVES["dbz_flash_charge_loop"] = (0.5, flash_charge())

MOVES["dbz_flash_fire"] = (0.8, [
    (0.00, P(root=dict(r=[-4, 0, 0], p=[0, -0.2, 0]), waist=dict(r=[-6, 0, 0]), head=dict(r=[-12, 0, 0]),
             right_arm=dict(r=[-10, 0, 96]), left_arm=dict(r=[-10, 0, -96]),
             right_leg=dict(r=[8, 0, 6]), left_leg=dict(r=[-8, 0, -6])), "snap"),
    (0.10, P(root=dict(r=[10, 0, 0], p=[0, -0.6, -1.0]), waist=dict(r=[10, 0, 0]), head=dict(r=[-6, 0, 0]),
             right_arm=dict(r=[-92, -12, 0], s=[1, 1.2, 1]), left_arm=dict(r=[-92, 12, 0], s=[1, 1.2, 1]),
             right_leg=dict(r=[24, 0, 5]), left_leg=dict(r=[-26, 0, -5])), "out"),
    (0.80, P(root=dict(r=[10, 0, 0], p=[0, -0.6, -1.1]), waist=dict(r=[10, 0, 0]), head=dict(r=[-6, 0, 0]),
             right_arm=dict(r=[-91, -12, 0]), left_arm=dict(r=[-91, 12, 0]),
             right_leg=dict(r=[24, 0, 5]), left_leg=dict(r=[-26, 0, -5])), "hold"),
])

# ---------------------------------------------------------------- combate aberto (fora das cenas)
# Golpes curtos que comecam e terminam na pose neutra: quando acabam o DMZ volta a animar sem tranco.
N = P()

MOVES["o_jab"] = (0.34, [
    (0.00, N, "out"),
    (0.05, P(waist=dict(r=[2, -10, 0]), head=dict(r=[-4, 0, 0]), left_arm=dict(r=[-40, -4, -8]),
             right_arm=dict(r=[-58, 10, 12]), right_leg=dict(r=[10, 0, 3]), left_leg=dict(r=[-12, 0, -3])), "snap"),
    (0.09, P(root=dict(p=[0, 0, -2]), waist=dict(r=[6, 24, 0]), head=dict(r=[-8, 0, 0]),
             left_arm=dict(r=[-96, -4, -2], s=[1, 1.25, 1]), right_arm=dict(r=[-62, 12, 14]),
             right_leg=dict(r=[14, 0, 3]), left_leg=dict(r=[-16, 0, -3])), "lin"),
    (0.17, P(root=dict(p=[0, 0, -2.2]), waist=dict(r=[6, 25, 0]), head=dict(r=[-8, 0, 0]),
             left_arm=dict(r=[-95, -4, -2]), right_arm=dict(r=[-62, 12, 14]),
             right_leg=dict(r=[14, 0, 3]), left_leg=dict(r=[-16, 0, -3])), "io"),
    (0.34, N, "io"),
])

MOVES["o_cross"] = (0.38, [
    (0.00, N, "out"),
    (0.06, P(waist=dict(r=[4, 24, 0]), right_arm=dict(r=[18, 8, 12]), left_arm=dict(r=[-70, -16, -8]),
             right_leg=dict(r=[16, 0, 3]), left_leg=dict(r=[-14, 0, -3])), "snap"),
    (0.10, P(root=dict(r=[6, 0, 0], p=[0, -0.5, -3]), waist=dict(r=[8, -30, 0]), head=dict(r=[-10, 0, 0]),
             right_arm=dict(r=[-98, 4, 4], s=[1, 1.3, 1]), left_arm=dict(r=[-28, -10, -16]),
             right_leg=dict(r=[24, 0, 3]), left_leg=dict(r=[-20, 0, -3])), "lin"),
    (0.20, P(root=dict(r=[6, 0, 0], p=[0, -0.5, -3.3]), waist=dict(r=[8, -31, 0]), head=dict(r=[-10, 0, 0]),
             right_arm=dict(r=[-97, 4, 4]), left_arm=dict(r=[-28, -10, -16]),
             right_leg=dict(r=[24, 0, 3]), left_leg=dict(r=[-20, 0, -3])), "io"),
    (0.38, N, "io"),
])

MOVES["o_hook"] = (0.40, [
    (0.00, N, "out"),
    (0.07, P(waist=dict(r=[2, -26, 0]), left_arm=dict(r=[-78, 0, -64]), right_arm=dict(r=[-60, 12, 12]),
             right_leg=dict(r=[12, 0, 3]), left_leg=dict(r=[-14, 0, -3])), "snap"),
    (0.11, P(root=dict(p=[0, 0, -2]), waist=dict(r=[6, 36, 0]), head=dict(r=[-6, 10, 0]),
             left_arm=dict(r=[-96, 0, 12], s=[1, 1.2, 1]), right_arm=dict(r=[-56, 14, 16]),
             right_leg=dict(r=[18, 0, 3]), left_leg=dict(r=[-18, 0, -3])), "lin"),
    (0.21, P(root=dict(p=[0, 0, -2.2]), waist=dict(r=[6, 38, 0]), head=dict(r=[-6, 10, 0]),
             left_arm=dict(r=[-95, 0, 14]), right_arm=dict(r=[-56, 14, 16]),
             right_leg=dict(r=[18, 0, 3]), left_leg=dict(r=[-18, 0, -3])), "io"),
    (0.40, N, "io"),
])

MOVES["o_kick"] = (0.48, [
    (0.00, N, "out"),
    (0.10, P(root=dict(r=[0, 0, -6], p=[0, 0.5, 0]), waist=dict(r=[0, 22, 0]),
             right_arm=dict(r=[-20, 0, 30]), left_arm=dict(r=[-60, 0, -30]),
             right_leg=dict(r=[-36, 0, 22]), left_leg=dict(r=[4, 0, -4])), "snap"),
    (0.16, P(root=dict(r=[0, 0, -16], p=[0, 1, -2]), waist=dict(r=[0, -30, 0]), head=dict(r=[0, -10, 0]),
             right_arm=dict(r=[10, 0, 40]), left_arm=dict(r=[-40, 0, -50]),
             right_leg=dict(r=[-86, 0, 34], s=[1, 1.2, 1]), left_leg=dict(r=[8, 0, -6])), "lin"),
    (0.28, P(root=dict(r=[0, 0, -17], p=[0, 1, -2.2]), waist=dict(r=[0, -31, 0]), head=dict(r=[0, -10, 0]),
             right_arm=dict(r=[10, 0, 41]), left_arm=dict(r=[-40, 0, -51]),
             right_leg=dict(r=[-85, 0, 34]), left_leg=dict(r=[8, 0, -6])), "io"),
    (0.48, N, "io"),
])

MOVES["o_body"] = (0.44, [
    (0.00, N, "out"),
    (0.08, P(root=dict(p=[0, -2, 1]), waist=dict(r=[10, 32, 0]), right_arm=dict(r=[30, 10, 14]),
             left_arm=dict(r=[-80, -18, -8]), right_leg=dict(r=[18, 0, 4]), left_leg=dict(r=[-20, 0, -4])), "snap"),
    (0.13, P(root=dict(r=[8, 0, 0], p=[0, -2.6, -4]), waist=dict(r=[18, -28, 0]), head=dict(r=[-16, 0, 0]),
             right_arm=dict(r=[-82, 0, 6], s=[1, 1.25, 1]), left_arm=dict(r=[30, -12, -20]),
             right_leg=dict(r=[34, 0, 4]), left_leg=dict(r=[-26, 0, -6])), "lin"),
    (0.24, P(root=dict(r=[8, 0, 0], p=[0, -2.7, -4.3]), waist=dict(r=[18, -29, 0]), head=dict(r=[-16, 0, 0]),
             right_arm=dict(r=[-81, 0, 6]), left_arm=dict(r=[30, -12, -20]),
             right_leg=dict(r=[34, 0, 4]), left_leg=dict(r=[-26, 0, -6])), "io"),
    (0.44, N, "io"),
])

def neutral_ends(name, extra=0.12):
    """Versao do golpe de cena que comeca e termina na pose neutra (para o combate aberto)."""
    length, keys = MOVES[name]
    keys = [(t, (N if p is GUARD else p), c) for t, p, c in keys]
    keys[-1] = (keys[-1][0] + extra, N, keys[-1][2])
    return (length + extra, keys)

MOVES["o_hammer"] = neutral_ends("dbz_hammer")
MOVES["o_flying_kick"] = neutral_ends("dbz_flying_kick")
MOVES["o_uppercut"] = neutral_ends("dbz_rising_uppercut")

# Defesa com um dedo (Beerus parando o golpe) - usado pelos jogadores so como "empurrado para tras"

def export():
    anims = {}
    for name, (length, keys) in MOVES.items():
        loopish = name in ("dbz_guard", "dbz_cross_block") or name.endswith("_loop")
        # liso em todos os quadros (o 'em dois' do anime ficava travado e com cara de amador no Minecraft)
        a = build(keys, length, stepped=False)
        if name in ("dbz_guard",) or name.endswith("_loop"): a["loop"] = True
        if name in ("dbz_cross_block", "dbz_spirit_throw"): a["loop"] = "hold_on_last_frame"
        anims["dmzkicontrol.cs." + name] = a
    return {"format_version": "1.8.0", "animations": anims}

if __name__ == "__main__":
    json.dump(export(), open(sys.argv[1], "w"), indent=1)
    print("ok", len(MOVES))

def merge_into(path):
    """Junta (ou atualiza) os golpes no cutscene.animation.json do mod."""
    d = json.load(open(path))
    d["animations"].update(export()["animations"])
    json.dump(d, open(path, "w"), separators=(",", ":"))
