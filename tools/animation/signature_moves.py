"""Golpes caracteristicos do anime (nao boxe): acrobacias do jogador (sx_*) e golpes de cada chefe (bx_*).

Mesmo boneco e convencoes do dbz_moves.py (braco x -90 = para a frente, perna x -90 = chute para a frente,
root/waist x+ = inclina para a frente, root z- = avanca, posicao em pixels). Os mortais giram o root em volta
do centro do corpo (12 px acima dos pes): a posicao do root compensa o giro, senao o boneco gira pelos pes.

Uso: py -3.12 -I tools/animation/signature_moves.py <cutscene.animation.json>   (junta no arquivo e imprime
o tick de contato de cada golpe, ja com os 2 ticks de transicao do GeckoLib para o jogador).
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from dbz_moves import build, P, GUARD  # noqa: E402

N = P()
MOVES = {}
CONTACT = {}  # nome -> segundos do contato


def spin_root(rx=0.0, ry=0.0, lift=0.0, zc=0.0, h=12.0):
    """Root girado em volta do centro do corpo (h px acima dos pes), centro levantado `lift` e em z `zc`."""
    # preview/GeckoLib: R = Rz * Ry(-y) * Rx(-x); centro (0, h, 0)
    a, b = math.radians(-rx), math.radians(-ry)
    y1, z1 = h * math.cos(a), h * math.sin(a)          # Rx(-x)
    x2, z2 = z1 * math.sin(b), z1 * math.cos(b)        # Ry(-y)
    pos = [-(0 - x2), h + lift - y1, zc - z2]          # posicao do root (x espelhado como no preview)
    return dict(r=[rx, ry, 0], p=[round(pos[0], 3), round(pos[1], 3), round(pos[2], 3)])


def merge(a, b):
    out = {k: dict(v) for k, v in a.items()}
    for k, v in b.items():
        out.setdefault(k, {}).update(v)
    return out


# ------------------------------------------------------------------------------------------- jogador

def flip_kick():
    """Tres mortais para tras e um chute de machado na cabeca (Goku). Contato em 0,92 s."""
    keys = [(0.00, GUARD, "out"),
            (0.06, P(root=dict(r=[14, 0, 0], p=[0, -3, 1]), waist=dict(r=[10, 0, 0]), head=dict(r=[-10, 0, 0]),
                     right_arm=dict(r=[40, 0, 20]), left_arm=dict(r=[40, 0, -20]),
                     right_leg=dict(r=[-30, 0, 4]), left_leg=dict(r=[-30, 0, -4])), "lin")]
    tuck = dict(waist=dict(r=[30, 0, 0]), head=dict(r=[20, 0, 0]), right_arm=dict(r=[-70, 0, 14]),
                left_arm=dict(r=[-70, 0, -14]), right_leg=dict(r=[-110, 0, 6]), left_leg=dict(r=[-110, 0, -6]))
    t0, t1 = 0.08, 0.68
    n = 24
    for i in range(n + 1):
        u = i / n
        e = u * u * (3 - 2 * u)                            # acelera e freia o giro
        rx = -1080 * e
        lift = 16 * math.sin(math.pi * u)
        keys.append((t0 + (t1 - t0) * u, P(root=spin_root(rx, 0, lift, 4 * u), **tuck), "lin"))
    # o giro termina inteiro (-1080 = 0): a proxima chave volta a 0 no mesmo instante (sem girar de volta)
    keys.append((t1 + 0.0005, P(root=spin_root(0, 0, 0, 4), **tuck), "io"))
    keys += [
        # abre o corpo no ar, perna direita sobe por cima da cabeca
        (0.84, P(root=spin_root(-14, 0, 14, 2), waist=dict(r=[-10, 0, 0]), head=dict(r=[-6, 0, 0]),
                 right_arm=dict(r=[-20, 0, 70]), left_arm=dict(r=[-20, 0, -70]),
                 right_leg=dict(r=[-170, 0, 4]), left_leg=dict(r=[20, 0, -4])), "snap"),
        # machado: o calcanhar desce na cabeca
        (0.92, P(root=spin_root(24, 0, 12, -2), waist=dict(r=[16, 0, 0]), head=dict(r=[-12, 0, 0]),
                 right_arm=dict(r=[20, 0, 40]), left_arm=dict(r=[20, 0, -40]),
                 right_leg=dict(r=[-46, 0, 4]), left_leg=dict(r=[30, 0, -4])), "lin"),
        (1.04, P(root=spin_root(26, 0, 11, -2), waist=dict(r=[17, 0, 0]), head=dict(r=[-12, 0, 0]),
                 right_arm=dict(r=[21, 0, 41]), left_arm=dict(r=[21, 0, -41]),
                 right_leg=dict(r=[-44, 0, 4]), left_leg=dict(r=[31, 0, -4])), "io"),
        (1.30, GUARD, "io"),
    ]
    CONTACT["sx_flip_kick"] = 0.92
    return 1.30, keys


def spin_heel():
    """Chute giratorio de calcanhar: vira de costas e o calcanhar acerta a cabeca. Contato em 0,26 s."""
    def spin(ry, lean, leg, arm_r, arm_l, t, cv):
        return (t, P(root=dict(r=[lean, ry, 0], p=[0, 1 if lean else 0, 0]), waist=dict(r=[0, 0, 0]),
                     right_arm=dict(r=arm_r), left_arm=dict(r=arm_l),
                     right_leg=dict(r=leg), left_leg=dict(r=[6, 0, -4])), cv)
    keys = [(0.00, GUARD, "out"),
            spin(-90, 6, [-40, 0, 10], [-40, 0, 40], [-40, 0, -40], 0.10, "in"),
            spin(-180, 30, [100, 0, 6], [10, 0, 60], [10, 0, -60], 0.26, "lin"),   # de costas, calcanhar na cabeca
            spin(-190, 32, [102, 0, 6], [12, 0, 61], [12, 0, -61], 0.34, "io"),
            spin(-360, 6, [10, 0, 4], [-50, 0, 12], [-60, 0, -10], 0.50, "io"),
            (0.5005, GUARD, "io"),
            (0.62, GUARD, "io")]
    CONTACT["sx_spin_heel"] = 0.26
    return 0.62, keys


def dropkick():
    """Voadora com os dois pes: o corpo deita para tras no ar. Contato em 0,20 s."""
    keys = [(0.00, GUARD, "out"),
            (0.08, P(root=spin_root(-10, 0, 4, 2), right_leg=dict(r=[-60, 0, 4]), left_leg=dict(r=[-60, 0, -4]),
                     right_arm=dict(r=[30, 0, 30]), left_arm=dict(r=[30, 0, -30]), head=dict(r=[10, 0, 0])), "in"),
            (0.20, P(root=spin_root(-55, 0, 12, -4), waist=dict(r=[-10, 0, 0]), head=dict(r=[40, 0, 0]),
                     right_leg=dict(r=[-40, 0, 6]), left_leg=dict(r=[-40, 0, -6]),
                     right_arm=dict(r=[40, 0, 50]), left_arm=dict(r=[40, 0, -50])), "lin"),
            (0.32, P(root=spin_root(-58, 0, 12, -4), waist=dict(r=[-10, 0, 0]), head=dict(r=[42, 0, 0]),
                     right_leg=dict(r=[-38, 0, 6]), left_leg=dict(r=[-38, 0, -6]),
                     right_arm=dict(r=[42, 0, 51]), left_arm=dict(r=[42, 0, -51])), "io"),
            (0.60, GUARD, "io")]
    CONTACT["sx_dropkick"] = 0.20
    return 0.60, keys


def spin_backfist():
    """Gira o corpo inteiro e acerta com as costas da mao. Contato em 0,24 s."""
    keys = [(0.00, GUARD, "out"),
            (0.10, P(root=dict(r=[4, -120, 0]), waist=dict(r=[0, 20, 0]), right_arm=dict(r=[-30, 0, 30]),
                     left_arm=dict(r=[-60, 0, -10]), right_leg=dict(r=[10, 0, 4]), left_leg=dict(r=[-10, 0, -4])), "in"),
            (0.24, P(root=dict(r=[6, -300, 0]), waist=dict(r=[0, -10, 0]), right_arm=dict(r=[-90, 0, 95]),
                     left_arm=dict(r=[-40, 0, -20]), right_leg=dict(r=[14, 0, 4]), left_leg=dict(r=[-14, 0, -4])), "lin"),
            (0.34, P(root=dict(r=[6, -320, 0]), waist=dict(r=[0, -12, 0]), right_arm=dict(r=[-90, 0, 96]),
                     left_arm=dict(r=[-40, 0, -20]), right_leg=dict(r=[14, 0, 4]), left_leg=dict(r=[-14, 0, -4])), "io"),
            (0.48, P(root=dict(r=[6, -360, 0]), waist=dict(r=[6, 12, 0]), right_arm=dict(r=[-55, 10, 12]),
                     left_arm=dict(r=[-70, -18, -8]), right_leg=dict(r=[14, 0, 3]), left_leg=dict(r=[-16, 0, -3])), "io"),
            (0.4805, GUARD, "io"),
            (0.56, GUARD, "io")]
    CONTACT["sx_spin_backfist"] = 0.24
    return 0.56, keys


def axe_kick():
    """Perna reta sobe por cima da cabeca e o calcanhar desce. Contato em 0,30 s."""
    keys = [(0.00, GUARD, "out"),
            (0.18, P(root=dict(r=[-10, 0, 0], p=[0, 1, 1]), waist=dict(r=[-8, 10, 0]), head=dict(r=[6, 0, 0]),
                     right_arm=dict(r=[-10, 0, 50]), left_arm=dict(r=[-30, 0, -50]),
                     right_leg=dict(r=[-175, 0, 6]), left_leg=dict(r=[10, 0, -4])), "snap"),
            (0.30, P(root=dict(r=[18, 0, 0], p=[0, -1, -3]), waist=dict(r=[12, 0, 0]), head=dict(r=[-14, 0, 0]),
                     right_arm=dict(r=[10, 0, 40]), left_arm=dict(r=[10, 0, -40]),
                     right_leg=dict(r=[-40, 0, 4]), left_leg=dict(r=[16, 0, -4])), "lin"),
            (0.42, P(root=dict(r=[19, 0, 0], p=[0, -1, -3.2]), waist=dict(r=[13, 0, 0]), head=dict(r=[-14, 0, 0]),
                     right_arm=dict(r=[11, 0, 41]), left_arm=dict(r=[11, 0, -41]),
                     right_leg=dict(r=[-38, 0, 4]), left_leg=dict(r=[17, 0, -4])), "io"),
            (0.62, GUARD, "io")]
    CONTACT["sx_axe_kick"] = 0.30
    return 0.62, keys


MOVES["sx_flip_kick"] = flip_kick()
MOVES["sx_spin_heel"] = spin_heel()
MOVES["sx_dropkick"] = dropkick()
MOVES["sx_spin_backfist"] = spin_backfist()
MOVES["sx_axe_kick"] = axe_kick()

# ------------------------------------------------------------------------------------------- chefes
# Comecam e terminam neutros (o BossMoves mistura na entrada e na saida). Pernas sem joelho: o BossMoves deixa
# antebraco/joelho retos. Cauda e boca sao do BossMoves (procedural), aqui so o corpo.

def stomp():
    """Pisada de gigante (Oozaru, Cell Max): levanta a perna e desce com o corpo. Contato em 0,42 s."""
    return 0.80, [
        (0.00, N, "out"),
        (0.26, P(root=dict(r=[-8, 0, 0], p=[0, 2, 1]), waist=dict(r=[-6, 0, 0]), head=dict(r=[10, 0, 0]),
                 right_arm=dict(r=[-20, 0, 40]), left_arm=dict(r=[-20, 0, -40]),
                 right_leg=dict(r=[-75, 0, 6]), left_leg=dict(r=[4, 0, -2])), "in"),
        (0.42, P(root=dict(r=[10, 0, 0], p=[0, -2, -2]), waist=dict(r=[10, 0, 0]), head=dict(r=[-10, 0, 0]),
                 right_arm=dict(r=[10, 0, 30]), left_arm=dict(r=[10, 0, -30]),
                 right_leg=dict(r=[-6, 0, 4]), left_leg=dict(r=[12, 0, -2])), "lin"),
        (0.56, P(root=dict(r=[11, 0, 0], p=[0, -2, -2]), waist=dict(r=[11, 0, 0]), head=dict(r=[-10, 0, 0]),
                 right_arm=dict(r=[11, 0, 31]), left_arm=dict(r=[11, 0, -31]),
                 right_leg=dict(r=[-6, 0, 4]), left_leg=dict(r=[12, 0, -2])), "io"),
        (0.80, N, "io")]


def swat():
    """Tapa de gigante: o braco abre e varre de lado. Contato em 0,36 s."""
    return 0.80, [
        (0.00, N, "out"),
        (0.22, P(root=dict(r=[0, 0, 0]), waist=dict(r=[0, 40, 0]), head=dict(r=[0, 10, 0]),
                 right_arm=dict(r=[-40, 0, 100]), left_arm=dict(r=[-20, 0, -20]),
                 right_leg=dict(r=[6, 0, 4]), left_leg=dict(r=[-6, 0, -4])), "in"),
        (0.36, P(root=dict(r=[8, 0, 0], p=[0, 0, -2]), waist=dict(r=[8, -45, 0]), head=dict(r=[-4, -10, 0]),
                 right_arm=dict(r=[-85, 0, -10]), left_arm=dict(r=[-10, 0, -30]),
                 right_leg=dict(r=[-10, 0, 4]), left_leg=dict(r=[12, 0, -4])), "lin"),
        (0.50, P(root=dict(r=[8, 0, 0], p=[0, 0, -2]), waist=dict(r=[8, -50, 0]), head=dict(r=[-4, -10, 0]),
                 right_arm=dict(r=[-70, 0, -30]), left_arm=dict(r=[-10, 0, -30]),
                 right_leg=dict(r=[-10, 0, 4]), left_leg=dict(r=[12, 0, -4])), "io"),
        (0.80, N, "io")]


def hammer():
    """Martelo de duas maos de gigante (Oozaru contra o Goku): as duas maos sobem juntas acima da cabeca, o corpo
    arqueia para tras e desce inteiro, socando o chao na frente. Contato em 0,40 s."""
    return 0.90, [
        (0.00, N, "out"),
        (0.24, P(root=dict(r=[-10, 0, 0], p=[0, 1, 1]), waist=dict(r=[-14, 0, 0]), head=dict(r=[-12, 0, 0]),
                 right_arm=dict(r=[-165, 0, 12]), left_arm=dict(r=[-165, 0, -12]),
                 right_leg=dict(r=[-8, 0, 4]), left_leg=dict(r=[8, 0, -4])), "in"),
        (0.40, P(root=dict(r=[18, 0, 0], p=[0, -2, -2]), waist=dict(r=[22, 0, 0]), head=dict(r=[-8, 0, 0]),
                 right_arm=dict(r=[-50, 0, 8]), left_arm=dict(r=[-50, 0, -8]),
                 right_leg=dict(r=[-14, 0, 4]), left_leg=dict(r=[14, 0, -4])), "lin"),
        (0.58, P(root=dict(r=[19, 0, 0], p=[0, -2, -2]), waist=dict(r=[23, 0, 0]), head=dict(r=[-8, 0, 0]),
                 right_arm=dict(r=[-46, 0, 10]), left_arm=dict(r=[-46, 0, -10]),
                 right_leg=dict(r=[-14, 0, 4]), left_leg=dict(r=[14, 0, -4])), "io"),
        (0.90, N, "io")]


def roar():
    """Rugido: peito para fora, cabeca para tras, bracos abertos (Oozaru, Broly, fúria)."""
    pose = P(root=dict(r=[-6, 0, 0]), waist=dict(r=[-14, 0, 0]), head=dict(r=[-32, 0, 0]),
             right_arm=dict(r=[20, 0, 40]), left_arm=dict(r=[20, 0, -40]),
             right_leg=dict(r=[8, 0, 8]), left_leg=dict(r=[8, 0, -8]))
    return 1.40, [(0.00, N, "out"), (0.20, pose, "lin"), (1.10, merge(pose, dict(head=dict(r=[-34, 0, 0]))), "io"),
                  (1.40, N, "io")]


def mouth_beam():
    """Rajada pela boca (Oozaru, Cell Max, Nappa): corpo inclina para a frente, bracos para tras."""
    pose = P(root=dict(r=[10, 0, 0]), waist=dict(r=[14, 0, 0]), head=dict(r=[6, 0, 0]),
             right_arm=dict(r=[30, 0, 30]), left_arm=dict(r=[30, 0, -30]),
             right_leg=dict(r=[-12, 0, 4]), left_leg=dict(r=[14, 0, -4])),
    pose = pose[0]
    return 1.60, [(0.00, N, "out"), (0.16, merge(pose, dict(head=dict(r=[-14, 0, 0]))), "snap"),
                  (0.30, pose, "lin"), (1.30, pose, "io"), (1.60, N, "io")]


def finger_beam():
    """Raio da Morte / raio do dedo: braco reto para a frente, ombro na frente. Disparo em 0,12 s."""
    pose = P(waist=dict(r=[0, -25, 0]), head=dict(r=[0, -8, 0]),
             right_arm=dict(r=[-92, 0, 4]), left_arm=dict(r=[10, 0, -10]))
    return 0.80, [(0.00, N, "out"), (0.12, pose, "snap"), (0.55, pose, "io"), (0.80, N, "io")]


def palm():
    """Palma aberta para a frente, depois sobe (telecinese do Freeza levantando o alvo)."""
    fwd = P(waist=dict(r=[0, -15, 0]), right_arm=dict(r=[-88, 0, 0]), left_arm=dict(r=[0, 0, -10]))
    up = P(waist=dict(r=[-6, -15, 0]), head=dict(r=[-14, 0, 0]), right_arm=dict(r=[-150, 0, 0]), left_arm=dict(r=[0, 0, -10]))
    return 1.20, [(0.00, N, "out"), (0.14, fwd, "snap"), (0.50, fwd, "io"), (0.70, up, "in"), (0.95, up, "io"), (1.20, N, "io")]


def two_fingers():
    """Nappa levanta dois dedos e o chao explode na frente. Gesto em 0,24 s."""
    down = P(waist=dict(r=[6, 10, 0]), right_arm=dict(r=[-20, 0, 6]))
    up = P(waist=dict(r=[-8, -10, 0]), head=dict(r=[-6, 0, 0]), right_arm=dict(r=[-150, 0, 8]), left_arm=dict(r=[10, 0, -14]))
    return 0.80, [(0.00, N, "out"), (0.12, down, "in"), (0.24, up, "snap"), (0.55, up, "io"), (0.80, N, "io")]


def double_arms():
    """Os dois bracos para a frente, abertos (Double Sunday do Raditz, absorcao do 19 e do Moro)."""
    pose = P(root=dict(r=[6, 0, 0]), waist=dict(r=[6, 0, 0]),
             right_arm=dict(r=[-90, 0, 22]), left_arm=dict(r=[-90, 0, -22]),
             right_leg=dict(r=[-10, 0, 4]), left_leg=dict(r=[12, 0, -4]))
    return 1.00, [(0.00, N, "out"), (0.16, pose, "snap"), (0.75, pose, "io"), (1.00, N, "io")]


def tail_whip():
    """Giro com a cauda (Freeza, Cell): o corpo vira de costas e a cauda varre. Cauda no BossMoves. Contato 0,28 s."""
    keys = [(0.00, N, "out")]
    for i, (t, ry, lean) in enumerate([(0.12, 60, 4), (0.28, 190, 10), (0.40, 230, 8), (0.58, 360, 2)]):
        keys.append((t, P(root=dict(r=[lean, ry, 0]), waist=dict(r=[0, -20 if i < 2 else 0, 0]),
                          right_arm=dict(r=[-20, 0, 30]), left_arm=dict(r=[-20, 0, -30])), "io" if i else "in"))
    keys += [(0.5805, N, "io"), (0.66, N, "io")]
    return 0.66, keys


def blade():
    """Lamina de ki (Black, Zamasu, espada do Dabura): braco sobe e corta na diagonal. Contato em 0,22 s."""
    return 0.70, [
        (0.00, N, "out"),
        (0.12, P(waist=dict(r=[-6, 30, 0]), right_arm=dict(r=[-160, 0, 30]), left_arm=dict(r=[-30, 0, -20])), "in"),
        (0.22, P(root=dict(r=[10, 0, 0], p=[0, 0, -2]), waist=dict(r=[14, -35, 0]),
                 right_arm=dict(r=[-40, 0, -30]), left_arm=dict(r=[10, 0, -30]),
                 right_leg=dict(r=[-14, 0, 4]), left_leg=dict(r=[14, 0, -4])), "lin"),
        (0.40, P(root=dict(r=[10, 0, 0], p=[0, 0, -2]), waist=dict(r=[14, -38, 0]),
                 right_arm=dict(r=[-38, 0, -32]), left_arm=dict(r=[10, 0, -30]),
                 right_leg=dict(r=[-14, 0, 4]), left_leg=dict(r=[14, 0, -4])), "io"),
        (0.70, N, "io")]


def spit():
    """Cuspe (Dabura): cabeca vai para tras e estala para a frente. Disparo em 0,16 s."""
    return 0.50, [(0.00, N, "out"),
                  (0.10, P(waist=dict(r=[-10, 0, 0]), head=dict(r=[-24, 0, 0])), "in"),
                  (0.16, P(waist=dict(r=[10, 0, 0]), head=dict(r=[22, 0, 0])), "snap"),
                  (0.30, P(waist=dict(r=[8, 0, 0]), head=dict(r=[16, 0, 0])), "io"),
                  (0.50, N, "io")]


def hero_pose():
    """Pose de luta exagerada antes de atacar (Forca Ginyu, Gamma 2)."""
    pose = P(root=dict(r=[0, 0, 4], p=[0, -1, 0]), waist=dict(r=[0, 20, 6]), head=dict(r=[0, -16, 0]),
             right_arm=dict(r=[-150, 0, 40]), left_arm=dict(r=[-80, 0, -60]),
             right_leg=dict(r=[-10, 0, 20]), left_leg=dict(r=[10, 0, -24]))
    return 1.20, [(0.00, N, "out"), (0.12, pose, "snap"), (0.95, pose, "io"), (1.20, N, "io")]


def finger_stop():
    """Para o golpe com um dedo (Beerus): braco quase parado, reto para a frente."""
    pose = P(waist=dict(r=[0, -6, 0]), head=dict(r=[-4, 0, 0]), right_arm=dict(r=[-80, 0, 2]), left_arm=dict(r=[6, 0, -6]))
    return 0.90, [(0.00, N, "out"), (0.06, pose, "snap"), (0.65, pose, "io"), (0.90, N, "io")]


def glare():
    """Olhar do Jiren: o corpo nao se mexe; so o queixo desce e o peito estufa. Onda em 0,10 s."""
    pose = P(waist=dict(r=[-4, 0, 0]), head=dict(r=[10, 0, 0]))
    return 0.60, [(0.00, N, "out"), (0.10, pose, "snap"), (0.40, pose, "io"), (0.60, N, "io")]


MOVES["bx_stomp"] = stomp()
MOVES["bx_swat"] = swat()
MOVES["bx_hammer"] = hammer()
MOVES["bx_roar"] = roar()
MOVES["bx_mouth_beam"] = mouth_beam()
MOVES["bx_finger_beam"] = finger_beam()
MOVES["bx_palm"] = palm()
MOVES["bx_two_fingers"] = two_fingers()
MOVES["bx_double_arms"] = double_arms()
MOVES["bx_tail_whip"] = tail_whip()
MOVES["bx_blade"] = blade()
MOVES["bx_spit"] = spit()
MOVES["bx_hero_pose"] = hero_pose()
MOVES["bx_finger_stop"] = finger_stop()
MOVES["bx_glare"] = glare()
CONTACT.update({"bx_stomp": 0.42, "bx_swat": 0.36, "bx_hammer": 0.40, "bx_finger_beam": 0.12, "bx_palm": 0.14, "bx_two_fingers": 0.24,
                "bx_double_arms": 0.16, "bx_tail_whip": 0.28, "bx_blade": 0.22, "bx_spit": 0.16, "bx_finger_stop": 0.06,
                "bx_glare": 0.10, "bx_mouth_beam": 0.30, "bx_roar": 0.20, "bx_hero_pose": 0.12})


def export():
    anims = {}
    for name, (length, keys) in MOVES.items():
        anims["dmzkicontrol.cs." + name] = build(keys, length, stepped=False)
    # chaves de "giro inteiro": o build reamostra a 40 q/s e perde a chave colada (t + 0,0005) que zera o giro;
    # aqui ela volta: logo depois do fim do giro o valor pula para o equivalente sem passar pelo meio
    for name, (length, keys) in MOVES.items():
        rot = anims["dmzkicontrol.cs." + name]["bones"].get("root", {}).get("rotation")
        if not rot:
            continue
        for i, (t, pose, _) in enumerate(keys):
            if i and abs(t - keys[i - 1][0] - 0.0005) < 1e-6:
                prev = keys[i - 1][1].get("root", {})
                cur = pose.get("root", {})
                rot["%.4f" % keys[i - 1][0]] = {"vector": [round(x, 3) for x in prev.get("r", [0, 0, 0])]}
                rot["%.4f" % t] = {"vector": [round(x, 3) for x in cur.get("r", [0, 0, 0])]}
                pos = anims["dmzkicontrol.cs." + name]["bones"]["root"].get("position")
                if pos is not None:
                    pos["%.4f" % keys[i - 1][0]] = {"vector": [round(x, 3) for x in prev.get("p", [0, 0, 0])]}
                    pos["%.4f" % t] = {"vector": [round(x, 3) for x in cur.get("p", [0, 0, 0])]}
        for ch in ("rotation", "position"):
            d = anims["dmzkicontrol.cs." + name]["bones"]["root"].get(ch)
            if d:
                anims["dmzkicontrol.cs." + name]["bones"]["root"][ch] = dict(sorted(d.items(), key=lambda kv: float(kv[0])))
    return anims


if __name__ == "__main__":
    path = sys.argv[1]
    d = json.load(open(path))
    d["animations"].update(export())
    json.dump(d, open(path, "w"), separators=(",", ":"))
    for n, (length, _) in MOVES.items():
        c = CONTACT.get(n)
        extra = 2 if n.startswith("sx_") else 0
        print(f"{n}: {length:.2f}s = {round(length * 20)} ticks; contato {c}s = tick {round(c * 20) + extra if c is not None else '-'}")
