"""Reacoes de quem apanha, feitas a mao para o boneco do DMZ (root > waist > head/bracos; pernas no root).

Diferente do dbz_moves.py (pose inteira por chave), aqui cada osso tem as proprias chaves: a cabeca vira
primeiro, o tronco vem logo atras e os bracos/pernas chegam atrasados (o corpo segue o golpe, como numa
pancada de verdade). Tudo comeca e termina na guarda, para entrar e sair sem tranco. Sem escala (nada de
membro esticando) e sem quicar.

Uso: py tools/animation/reactions.py src/main/resources/assets/dmzkicontrol/animations/cutscene.animation.json
(junta/atualiza as animacoes dmzkicontrol.cs.rx_* no arquivo).
"""
import json
import sys

FPS = 40

# guarda do dbz_moves.py (mesma pose de descanso das lutas)
G = {"root": {"r": [6, 0, 0], "p": [0, -0.6, 0]}, "waist": {"r": [6, 12, 0]}, "head": {"r": [0, 0, 0]},
     "right_arm": {"r": [-55, 10, 12]}, "left_arm": {"r": [-70, -18, -8]},
     "right_leg": {"r": [14, 0, 3]}, "left_leg": {"r": [-16, 0, -3]}}
BONES = ["root", "waist", "head", "right_arm", "left_arm", "right_leg", "left_leg"]


def ease(kind, u):
    if kind == "lin": return u
    if kind == "in": return u * u * u
    if kind == "out": return 1 - (1 - u) ** 3
    if kind == "snap": return 1 - (1 - u) ** 5
    return u * u * (3 - 2 * u)  # io


def g(bone, ch="r"):
    return list(G[bone][ch])


def sample(keys, t):
    i = 0
    while i + 1 < len(keys) and keys[i + 1][0] <= t + 1e-9:
        i += 1
    if i + 1 >= len(keys):
        return keys[i][1]
    t0, a, cv = keys[i]
    t1, b, _ = keys[i + 1]
    u = ease(cv, (t - t0) / (t1 - t0))
    return [a[j] + (b[j] - a[j]) * u for j in range(3)]


def build(tracks, length):
    """tracks: {bone: {"r"/"p": [(t, [x,y,z], curva_ate_a_proxima)]}}; ossos sem trilha ficam na guarda."""
    n = int(round(length * FPS))
    bones = {}
    for b in BONES:
        for ch, name in (("r", "rotation"), ("p", "position")):
            keys = tracks.get(b, {}).get(ch)
            if keys is None:
                if ch not in G[b]:
                    continue
                keys = [(0.0, g(b, ch), "lin")]
            frames = {}
            for f in range(n + 1):
                t = f / FPS
                frames["%.4f" % t] = {"vector": [round(x, 2) for x in sample(keys, t)]}
            ks = sorted(frames, key=float)
            keep = {}
            for j, k in enumerate(ks):
                if 0 < j < len(ks) - 1 and frames[k] == frames[ks[j - 1]] == frames[ks[j + 1]]:
                    continue
                keep[k] = frames[k]
            bones.setdefault(b, {})[name] = keep
    return {"animation_length": length, "bones": bones}


def mirror(tracks):
    """Lado contrario: troca direita/esquerda e inverte os giros de lado (y, z) e o x da posicao."""
    swap = {"right_arm": "left_arm", "left_arm": "right_arm", "right_leg": "left_leg", "left_leg": "right_leg"}
    out = {}
    for b, chans in tracks.items():
        nb = swap.get(b, b)
        out[nb] = {}
        for ch, keys in chans.items():
            if ch == "r":
                out[nb][ch] = [(t, [v[0], -v[1], -v[2]], c) for t, v, c in keys]
            else:
                out[nb][ch] = [(t, [-v[0], v[1], v[2]], c) for t, v, c in keys]
    return out


R = {}

# Soco no rosto vindo da esquerda: a cabeca vira para a direita e para tras, o tronco torce atras dela,
# os bracos abrem atrasados, um passo para tras e volta para a guarda.
HEAD = {
    "head": {"r": [(0, [0, 0, 0], "snap"), (0.035, [-14, 34, 12], "out"), (0.11, [-20, 44, 16], "io"),
                   (0.30, [-4, 12, 4], "io"), (0.60, [0, 0, 0], "lin")]},
    "waist": {"r": [(0, g("waist"), "in"), (0.05, [-2, 24, 6], "out"), (0.14, [-8, 30, 9], "io"),
                    (0.36, [3, 16, 2], "io"), (0.60, g("waist"), "lin")]},
    "root": {"r": [(0, g("root"), "in"), (0.06, [-4, 0, 5], "out"), (0.16, [-9, 0, 7], "io"),
                   (0.40, [2, 0, 1], "io"), (0.60, g("root"), "lin")],
             "p": [(0, g("root", "p"), "in"), (0.06, [0, -0.2, 2.5], "out"), (0.20, [0, 0, 5], "io"),
                   (0.45, [0, -0.5, 3], "io"), (0.60, g("root", "p"), "lin")]},
    "right_arm": {"r": [(0, g("right_arm"), "lin"), (0.04, g("right_arm"), "out"), (0.16, [-18, 4, 46], "io"),
                        (0.40, [-45, 8, 20], "io"), (0.60, g("right_arm"), "lin")]},
    "left_arm": {"r": [(0, g("left_arm"), "lin"), (0.05, g("left_arm"), "out"), (0.17, [-38, -10, -34], "io"),
                       (0.42, [-62, -16, -12], "io"), (0.60, g("left_arm"), "lin")]},
    "right_leg": {"r": [(0, g("right_leg"), "lin"), (0.06, g("right_leg"), "out"), (0.18, [-14, 0, 10], "io"),
                        (0.42, [8, 0, 4], "io"), (0.60, g("right_leg"), "lin")]},
    "left_leg": {"r": [(0, g("left_leg"), "lin"), (0.06, g("left_leg"), "out"), (0.18, [18, 0, -8], "io"),
                       (0.42, [-10, 0, -4], "io"), (0.60, g("left_leg"), "lin")]},
}
R["rx_head_right"] = (0.60, HEAD)
R["rx_head_left"] = (0.60, mirror(HEAD))

# Soco no estomago: dobra para a frente, os bracos fecham na barriga, os joelhos sobem, segura a dor e volta.
R["rx_gut"] = (0.75, {
    "waist": {"r": [(0, g("waist"), "snap"), (0.05, [34, 4, 0], "out"), (0.14, [44, 0, 0], "lin"),
                    (0.34, [40, 0, 0], "io"), (0.75, g("waist"), "lin")]},
    "head": {"r": [(0, [0, 0, 0], "snap"), (0.05, [24, 0, 0], "out"), (0.16, [14, 0, 0], "lin"),
                   (0.34, [18, 0, 0], "io"), (0.75, [0, 0, 0], "lin")]},
    "root": {"r": [(0, g("root"), "snap"), (0.06, [18, 0, 0], "out"), (0.18, [24, 0, 0], "lin"),
                   (0.36, [20, 0, 0], "io"), (0.75, g("root"), "lin")],
             "p": [(0, g("root", "p"), "snap"), (0.06, [0, 1.2, 3], "out"), (0.22, [0, 0.8, 6], "io"),
                   (0.50, [0, -0.4, 4], "io"), (0.75, g("root", "p"), "lin")]},
    "right_arm": {"r": [(0, g("right_arm"), "lin"), (0.03, g("right_arm"), "out"), (0.12, [-36, 6, -24], "lin"),
                        (0.36, [-40, 6, -20], "io"), (0.75, g("right_arm"), "lin")]},
    "left_arm": {"r": [(0, g("left_arm"), "lin"), (0.03, g("left_arm"), "out"), (0.12, [-40, -6, 22], "lin"),
                       (0.36, [-44, -6, 18], "io"), (0.75, g("left_arm"), "lin")]},
    "right_leg": {"r": [(0, g("right_leg"), "lin"), (0.04, g("right_leg"), "out"), (0.14, [-34, 0, 6], "lin"),
                        (0.36, [-26, 0, 5], "io"), (0.75, g("right_leg"), "lin")]},
    "left_leg": {"r": [(0, g("left_leg"), "lin"), (0.04, g("left_leg"), "out"), (0.14, [-12, 0, -6], "lin"),
                       (0.36, [-8, 0, -5], "io"), (0.75, g("left_leg"), "lin")]},
})

# Pancada forte (rajada, golpe pesado): cabeca para tras, bracos sobem soltos, dois passos para tras no ar
# tentando recuperar o equilibrio, e a guarda volta.
R["rx_stagger"] = (0.95, {
    "head": {"r": [(0, [0, 0, 0], "snap"), (0.04, [-30, 8, 6], "out"), (0.16, [-36, 10, 8], "io"),
                   (0.42, [-10, -6, -4], "io"), (0.70, [-4, 0, 0], "io"), (0.95, [0, 0, 0], "lin")]},
    "waist": {"r": [(0, g("waist"), "snap"), (0.05, [-16, 18, 4], "out"), (0.18, [-22, 20, 6], "io"),
                    (0.45, [0, 6, -2], "io"), (0.95, g("waist"), "lin")]},
    "root": {"r": [(0, g("root"), "snap"), (0.06, [-14, 0, 3], "out"), (0.20, [-18, 0, 4], "io"),
                   (0.50, [-2, 0, -2], "io"), (0.95, g("root"), "lin")],
             "p": [(0, g("root", "p"), "snap"), (0.06, [0, 0.4, 3], "out"), (0.24, [0, 0.6, 7], "io"),
                   (0.40, [0, 0, 8], "io"), (0.62, [0, -0.8, 8.5], "io"), (0.95, g("root", "p"), "lin")]},
    "right_arm": {"r": [(0, g("right_arm"), "lin"), (0.04, g("right_arm"), "out"), (0.18, [-150, 10, 40], "io"),
                        (0.42, [-90, 4, 30], "io"), (0.70, [-60, 10, 16], "io"), (0.95, g("right_arm"), "lin")]},
    "left_arm": {"r": [(0, g("left_arm"), "lin"), (0.05, g("left_arm"), "out"), (0.20, [-130, -10, -44], "io"),
                       (0.44, [-80, -10, -26], "io"), (0.72, [-70, -18, -10], "io"), (0.95, g("left_arm"), "lin")]},
    "right_leg": {"r": [(0, g("right_leg"), "lin"), (0.06, g("right_leg"), "out"), (0.20, [-30, 0, 6], "io"),
                        (0.36, [24, 0, 4], "io"), (0.56, [-6, 0, 4], "io"), (0.95, g("right_leg"), "lin")]},
    "left_leg": {"r": [(0, g("left_leg"), "lin"), (0.06, g("left_leg"), "out"), (0.22, [20, 0, -6], "io"),
                       (0.40, [-26, 0, -4], "io"), (0.60, [10, 0, -4], "io"), (0.95, g("left_leg"), "lin")]},
})

# Defendeu, mas o golpe empurra: bracos cruzados na frente, o corpo inclina contra o golpe e escorrega
# para tras com as pernas firmes; a cabeca recua um pouco atras da guarda.
BLOCK_R, BLOCK_L = [-128, -30, -12], [-128, 30, 12]
R["rx_block_push"] = (0.55, {
    "root": {"r": [(0, g("root"), "snap"), (0.04, [14, 0, 0], "out"), (0.20, [12, 0, 0], "io"), (0.55, g("root"), "lin")],
             "p": [(0, g("root", "p"), "snap"), (0.04, [0, -2.4, 1.5], "out"), (0.22, [0, -2.6, 6], "io"),
                   (0.55, g("root", "p"), "lin")]},
    "head": {"r": [(0, [0, 0, 0], "snap"), (0.04, [22, 0, 0], "out"), (0.14, [12, 0, 0], "io"), (0.55, [0, 0, 0], "lin")]},
    "waist": {"r": [(0, g("waist"), "snap"), (0.04, [16, 0, 0], "out"), (0.20, [12, 0, 0], "io"), (0.55, g("waist"), "lin")]},
    "right_arm": {"r": [(0, g("right_arm"), "snap"), (0.03, BLOCK_R, "out"), (0.08, [-118, -26, -10], "io"),
                        (0.30, BLOCK_R, "io"), (0.55, g("right_arm"), "lin")]},
    "left_arm": {"r": [(0, g("left_arm"), "snap"), (0.03, BLOCK_L, "out"), (0.08, [-118, 26, 10], "io"),
                       (0.30, BLOCK_L, "io"), (0.55, g("left_arm"), "lin")]},
    "right_leg": {"r": [(0, g("right_leg"), "snap"), (0.05, [-24, 0, 8], "out"), (0.22, [-30, 0, 8], "io"),
                        (0.55, g("right_leg"), "lin")]},
    "left_leg": {"r": [(0, g("left_leg"), "snap"), (0.05, [30, 0, -8], "out"), (0.22, [36, 0, -8], "io"),
                       (0.55, g("left_leg"), "lin")]},
})

# Lancado longe: o corpo arqueia para tras com bracos e pernas atrasados (puxados pelo vento), voa um
# instante e se endireita no ar ate a guarda (para no ar, como no anime). Sem giro de 360 (a volta para a
# guarda desenrolaria o giro ao contrario).
R["rx_launched"] = (1.0, {
    "root": {"r": [(0, g("root"), "snap"), (0.05, [-28, 0, 6], "out"), (0.18, [-42, 0, 10], "io"),
                   (0.50, [-50, 0, 8], "io"), (0.72, [18, 0, 0], "out"), (0.86, [4, 0, 0], "io"), (1.0, g("root"), "lin")],
             "p": [(0, g("root", "p"), "snap"), (0.06, [0, 1, 3], "out"), (0.50, [0, 4, 6], "io"), (1.0, g("root", "p"), "lin")]},
    "waist": {"r": [(0, g("waist"), "snap"), (0.06, [-16, 0, 0], "out"), (0.20, [-22, 0, 0], "io"),
                    (0.50, [-18, 0, 0], "io"), (0.74, [16, 12, 0], "io"), (1.0, g("waist"), "lin")]},
    "head": {"r": [(0, [0, 0, 0], "snap"), (0.05, [-30, 0, 0], "out"), (0.20, [-20, 0, 0], "io"),
                   (0.50, [-10, 0, 0], "io"), (0.74, [18, 0, 0], "io"), (1.0, [0, 0, 0], "lin")]},
    "right_arm": {"r": [(0, g("right_arm"), "lin"), (0.05, g("right_arm"), "out"), (0.20, [-150, 10, 30], "io"),
                        (0.50, [-160, 10, 24], "io"), (0.74, [-40, 10, 40], "io"), (1.0, g("right_arm"), "lin")]},
    "left_arm": {"r": [(0, g("left_arm"), "lin"), (0.05, g("left_arm"), "out"), (0.20, [-150, -10, -30], "io"),
                       (0.50, [-160, -10, -24], "io"), (0.74, [-40, -10, -40], "io"), (1.0, g("left_arm"), "lin")]},
    "right_leg": {"r": [(0, g("right_leg"), "lin"), (0.06, g("right_leg"), "out"), (0.20, [-50, 0, 8], "io"),
                        (0.50, [-40, 0, 6], "io"), (0.74, [-70, 0, 6], "io"), (1.0, g("right_leg"), "lin")]},
    "left_leg": {"r": [(0, g("left_leg"), "lin"), (0.06, g("left_leg"), "out"), (0.20, [-34, 0, -8], "io"),
                       (0.50, [-30, 0, -6], "io"), (0.74, [-20, 0, -6], "io"), (1.0, g("left_leg"), "lin")]},
})


# Chute nas costelas vindo do lado: o tronco dobra de lado em volta do golpe, o braco daquele lado fecha
# nas costelas, o outro abre, a perna de fora da um passo para segurar o corpo e volta para a guarda.
RIBS = {
    "waist": {"r": [(0, g("waist"), "snap"), (0.05, [12, 10, 16], "out"), (0.16, [14, 12, 20], "io"),
                    (0.40, [10, 10, 12], "io"), (0.70, g("waist"), "lin")]},
    "head": {"r": [(0, [0, 0, 0], "snap"), (0.05, [10, -10, -14], "out"), (0.18, [14, -8, -10], "io"),
                   (0.42, [4, 0, -2], "io"), (0.70, [0, 0, 0], "lin")]},
    "root": {"r": [(0, g("root"), "snap"), (0.06, [6, 0, 8], "out"), (0.20, [8, 0, 9], "io"),
                   (0.45, [4, 0, 4], "io"), (0.70, g("root"), "lin")],
             "p": [(0, g("root", "p"), "snap"), (0.06, [0, -0.6, 2], "out"), (0.24, [0, -0.8, 4], "io"),
                   (0.50, [0, -0.4, 2], "io"), (0.70, g("root", "p"), "lin")]},
    "left_arm": {"r": [(0, g("left_arm"), "lin"), (0.03, g("left_arm"), "out"), (0.12, [-26, -8, 24], "io"),
                       (0.40, [-34, -8, 16], "io"), (0.70, g("left_arm"), "lin")]},
    "right_arm": {"r": [(0, g("right_arm"), "lin"), (0.05, g("right_arm"), "out"), (0.18, [-80, 10, 50], "io"),
                        (0.42, [-60, 10, 24], "io"), (0.70, g("right_arm"), "lin")]},
    "right_leg": {"r": [(0, g("right_leg"), "lin"), (0.06, g("right_leg"), "out"), (0.20, [-10, 0, 14], "io"),
                        (0.45, [6, 0, 6], "io"), (0.70, g("right_leg"), "lin")]},
    "left_leg": {"r": [(0, g("left_leg"), "lin"), (0.06, g("left_leg"), "out"), (0.20, [-24, 0, -4], "io"),
                       (0.45, [-18, 0, -3], "io"), (0.70, g("left_leg"), "lin")]},
}
R["rx_ribs_right"] = (0.70, RIBS)
R["rx_ribs_left"] = (0.70, mirror(RIBS))

# Uppercut no queixo: a cabeca vai para tras antes de tudo, o corpo sobe na ponta dos pes e arqueia, os
# bracos caem soltos para os lados, e a guarda volta.
R["rx_chin"] = (0.75, {
    "head": {"r": [(0, [0, 0, 0], "snap"), (0.035, [-38, 0, 0], "out"), (0.12, [-42, 4, 0], "io"),
                   (0.36, [-14, 0, 0], "io"), (0.75, [0, 0, 0], "lin")]},
    "waist": {"r": [(0, g("waist"), "snap"), (0.05, [-12, 4, 0], "out"), (0.16, [-16, 6, 0], "io"),
                    (0.42, [-4, 8, 0], "io"), (0.75, g("waist"), "lin")]},
    "root": {"r": [(0, g("root"), "snap"), (0.06, [-6, 0, 0], "out"), (0.20, [-8, 0, 0], "io"),
                   (0.45, [2, 0, 0], "io"), (0.75, g("root"), "lin")],
             "p": [(0, g("root", "p"), "snap"), (0.06, [0, 2.5, 1.5], "out"), (0.22, [0, 3.5, 3], "io"),
                   (0.45, [0, 0.5, 3.5], "io"), (0.75, g("root", "p"), "lin")]},
    "right_arm": {"r": [(0, g("right_arm"), "lin"), (0.05, g("right_arm"), "out"), (0.18, [-20, 6, 30], "io"),
                        (0.45, [-40, 8, 18], "io"), (0.75, g("right_arm"), "lin")]},
    "left_arm": {"r": [(0, g("left_arm"), "lin"), (0.05, g("left_arm"), "out"), (0.18, [-24, -6, -30], "io"),
                       (0.45, [-50, -12, -14], "io"), (0.75, g("left_arm"), "lin")]},
    "right_leg": {"r": [(0, g("right_leg"), "lin"), (0.06, g("right_leg"), "out"), (0.18, [6, 0, 4], "io"),
                        (0.45, [-14, 0, 3], "io"), (0.75, g("right_leg"), "lin")]},
    "left_leg": {"r": [(0, g("left_leg"), "lin"), (0.06, g("left_leg"), "out"), (0.18, [-6, 0, -4], "io"),
                       (0.45, [-20, 0, -3], "io"), (0.75, g("left_leg"), "lin")]},
})

# Soco muito forte no estomago (impacto 3, frame do Goku no Piccolo): o tronco dobra quase em angulo reto em volta
# do punho, a cabeca projeta para a frente, os bracos ficam soltos para tras, os joelhos cedem; segura um instante
# dobrado e volta devagar para a guarda.
R["rx_fold"] = (1.0, {
    "root": {"r": [(0, g("root"), "snap"), (0.04, [18, 0, 0], "out"), (0.14, [22, 0, 0], "io"),
                   (0.48, [20, 0, 0], "io"), (1.0, g("root"), "lin")],
             "p": [(0, g("root", "p"), "snap"), (0.04, [0, 0.6, 5], "out"), (0.16, [0, -1.4, 8], "io"),
                   (0.50, [0, -1.8, 8], "io"), (1.0, g("root", "p"), "lin")]},
    "waist": {"r": [(0, g("waist"), "snap"), (0.035, [38, 0, 0], "out"), (0.12, [44, 2, 0], "io"),
                    (0.50, [38, 4, 0], "io"), (1.0, g("waist"), "lin")]},
    "head": {"r": [(0, [0, 0, 0], "snap"), (0.035, [-26, 0, 0], "out"), (0.14, [-18, 0, 0], "io"),
                   (0.50, [6, 0, 0], "io"), (1.0, [0, 0, 0], "lin")]},
    "right_arm": {"r": [(0, g("right_arm"), "lin"), (0.04, g("right_arm"), "out"), (0.16, [24, 6, 18], "io"),
                        (0.50, [-20, 6, 10], "io"), (1.0, g("right_arm"), "lin")]},
    "left_arm": {"r": [(0, g("left_arm"), "lin"), (0.05, g("left_arm"), "out"), (0.17, [20, -6, -18], "io"),
                       (0.50, [-24, -6, -10], "io"), (1.0, g("left_arm"), "lin")]},
    "right_leg": {"r": [(0, g("right_leg"), "lin"), (0.05, g("right_leg"), "out"), (0.18, [-40, 0, 6], "io"),
                        (0.50, [-34, 0, 5], "io"), (1.0, g("right_leg"), "lin")]},
    "left_leg": {"r": [(0, g("left_leg"), "lin"), (0.05, g("left_leg"), "out"), (0.18, [-22, 0, -6], "io"),
                       (0.50, [-18, 0, -5], "io"), (1.0, g("left_leg"), "lin")]},
})

# Martelada de cima (golpe que joga para baixo): a cabeca bate para baixo primeiro, o corpo afunda com os joelhos
# dobrando, os bracos sobem soltos pelo tranco, e o corpo se levanta ate a guarda.
R["rx_slammed"] = (0.90, {
    "head": {"r": [(0, [0, 0, 0], "snap"), (0.03, [40, 0, 0], "out"), (0.12, [30, 0, 0], "io"),
                   (0.45, [10, 0, 0], "io"), (0.90, [0, 0, 0], "lin")]},
    "waist": {"r": [(0, g("waist"), "snap"), (0.04, [18, 0, 0], "out"), (0.14, [20, 0, 0], "io"),
                    (0.45, [18, 6, 0], "io"), (0.90, g("waist"), "lin")]},
    "root": {"r": [(0, g("root"), "snap"), (0.05, [8, 0, 0], "out"), (0.18, [10, 0, 0], "io"),
                   (0.50, [8, 0, 0], "io"), (0.90, g("root"), "lin")],
             "p": [(0, g("root", "p"), "snap"), (0.05, [0, -3.5, 1], "out"), (0.20, [0, -4.5, 1.5], "io"),
                   (0.52, [0, -2, 1], "io"), (0.90, g("root", "p"), "lin")]},
    "right_arm": {"r": [(0, g("right_arm"), "lin"), (0.04, g("right_arm"), "out"), (0.16, [-120, 8, 44], "io"),
                        (0.48, [-60, 8, 24], "io"), (0.90, g("right_arm"), "lin")]},
    "left_arm": {"r": [(0, g("left_arm"), "lin"), (0.05, g("left_arm"), "out"), (0.17, [-110, -8, -44], "io"),
                       (0.48, [-64, -12, -20], "io"), (0.90, g("left_arm"), "lin")]},
    "right_leg": {"r": [(0, g("right_leg"), "lin"), (0.05, g("right_leg"), "out"), (0.18, [-44, 0, 10], "io"),
                        (0.50, [-20, 0, 6], "io"), (0.90, g("right_leg"), "lin")]},
    "left_leg": {"r": [(0, g("left_leg"), "lin"), (0.05, g("left_leg"), "out"), (0.18, [-30, 0, -10], "io"),
                       (0.50, [-26, 0, -6], "io"), (0.90, g("left_leg"), "lin")]},
})


def export():
    return {"dmzkicontrol.cs." + k: build(tr, ln) for k, (ln, tr) in R.items()}


if __name__ == "__main__":
    path = sys.argv[1]
    d = json.load(open(path))
    d["animations"].update(export())
    json.dump(d, open(path, "w"), separators=(",", ":"))
    print("ok", ", ".join(R))
