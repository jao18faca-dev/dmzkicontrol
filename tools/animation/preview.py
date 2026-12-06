"""Previa das animacoes do boneco do DMZ: desenha o boneco de caixas (esqueleto do human.geo.json do DMZ) em
alguns quadros de cada animacao, de lado e de frente, numa folha PNG. Serve para conferir golpes e reacoes
antes de testar no jogo (braco para tras, perna torta, giro errado).

Uso: py tools/animation/preview.py cutscene.animation.json saida.png nome1 nome2 ... [--chefe]
     (--chefe: esqueleto de chefe de saga, com cotovelo e joelho)
     (nomes sem o prefixo dmzkicontrol.cs.; quadros = --frames 8)

Convencao do GeckoLib: geometria com x espelhado, giro = Rz(z) * Ry(-y) * Rx(-x) no pivo, frente em -Z.
"""
import json
import math
import sys

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
from mpl_toolkits.mplot3d.art3d import Poly3DCollection

# esqueleto do human.geo.json do DragonMineZ 2.2.1 (pivo, pai, caixas origem/tamanho), em pixels
RIG = {
    "root": dict(parent=None, pivot=(0, 0, 0), cubes=[]),
    "waist": dict(parent="root", pivot=(0, 12, 0), cubes=[]),
    "body": dict(parent="waist", pivot=(0, 24, 0), cubes=[((-4, 12, -2), (8, 12, 4))]),
    "head": dict(parent="waist", pivot=(0, 24, 0), cubes=[((-4, 24, -4), (8, 8, 8))]),
    "right_arm": dict(parent="waist", pivot=(-5, 22, 0), cubes=[((-8, 12, -2), (4, 12, 4))]),
    "left_arm": dict(parent="waist", pivot=(5, 22, 0), cubes=[((4, 12, -2), (4, 12, 4))]),
    "right_leg": dict(parent="root", pivot=(-1.9, 12, 0), cubes=[((-3.9, 0, -2), (4, 12, 4))]),
    "left_leg": dict(parent="root", pivot=(1.9, 12, 0), cubes=[((-0.1, 0, -2), (4, 12, 4))]),
}
# chefe de saga do DMZ (saga_cell_perfect.geo.json): braco e perna em dois cubos, com cotovelo e joelho
RIG_BOSS = {
    "root": dict(parent=None, pivot=(0, 0, 0), cubes=[]),
    "waist": dict(parent="root", pivot=(0, 12, 0), cubes=[]),
    "body": dict(parent="waist", pivot=(0, 24, 0), cubes=[((-4, 12, -2), (8, 12, 4))]),
    "head": dict(parent="waist", pivot=(0, 24, 0), cubes=[((-4, 24, -4), (8, 8, 8))]),
    "right_arm": dict(parent="waist", pivot=(-5, 22, 0), cubes=[((-8, 18, -2), (4, 6, 4))], chan="right_arm_e"),
    "right_forearm": dict(parent="right_arm", pivot=(-6, 19, 0), cubes=[((-8, 12, -2), (4, 6, 4))]),
    "left_arm": dict(parent="waist", pivot=(5, 22, 0), cubes=[((4, 18, -2), (4, 6, 4))], chan="left_arm_e"),
    "left_forearm": dict(parent="left_arm", pivot=(6, 19, 0), cubes=[((4, 12, -2), (4, 6, 4))]),
    "right_leg": dict(parent="root", pivot=(-1.9, 12, 0), cubes=[((-3.9, 6, -2), (4, 6, 4))], chan="right_leg_e"),
    "right_knee": dict(parent="right_leg", pivot=(-1.9, 6, 0), cubes=[((-3.9, 0, -2), (4, 6, 4))]),
    "left_leg": dict(parent="root", pivot=(1.9, 12, 0), cubes=[((-0.1, 6, -2), (4, 6, 4))], chan="left_leg_e"),
    "left_knee": dict(parent="left_leg", pivot=(1.9, 6, 0), cubes=[((-0.1, 0, -2), (4, 6, 4))]),
}
COLORS = {"right_forearm": "#f08a87", "left_forearm": "#8fd98f", "right_knee": "#c95a57", "left_knee": "#5aa85a",
          "body": "#3b6fb6", "head": "#e8c39e", "right_arm": "#d9534f", "left_arm": "#5cb85c",
          "right_leg": "#a33b38", "left_leg": "#3d8b3d"}


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def channel(anim, bone, ch, t):
    keys = anim.get("bones", {}).get(bone, {}).get(ch)
    if not keys:
        return np.zeros(3)
    if isinstance(keys, list):
        return np.array(keys, dtype=float)
    ts = sorted(keys, key=float)
    vals = [np.array(keys[k]["vector"] if isinstance(keys[k], dict) else keys[k], dtype=float) for k in ts]
    tf = [float(k) for k in ts]
    if t <= tf[0]:
        return vals[0]
    for i in range(len(tf) - 1):
        if tf[i] <= t <= tf[i + 1]:
            u = (t - tf[i]) / max(1e-9, tf[i + 1] - tf[i])
            return vals[i] + (vals[i + 1] - vals[i]) * u
    return vals[-1]


def flip(v):
    return np.array([-v[0], v[1], v[2]])


def pose(anim, t, rig=None):
    """Matriz 4x4 de cada osso no espaco do modelo (pixels)."""
    rig = rig or RIG
    world = {}
    for name, b in rig.items():
        ch = b.get("chan") if b.get("chan") in anim.get("bones", {}) else name
        rot = channel(anim, ch if name != "body" else "__none__", "rotation", t)
        pos = channel(anim, name if name != "body" else "__none__", "position", t)
        R = rz(math.radians(rot[2])) @ ry(math.radians(-rot[1])) @ rx(math.radians(-rot[0]))
        piv = flip(np.array(b["pivot"], dtype=float))
        M = np.eye(4)
        T1 = np.eye(4); T1[:3, 3] = piv + np.array([-pos[0], pos[1], pos[2]])
        Rm = np.eye(4); Rm[:3, :3] = R
        T2 = np.eye(4); T2[:3, 3] = -piv
        M = T1 @ Rm @ T2
        world[name] = (world[b["parent"]] @ M) if b["parent"] else M
    return world


def boxes(world, rig=None):
    out = []
    for name, b in (rig or RIG).items():
        for (o, s) in b["cubes"]:
            o = np.array(o, dtype=float); s = np.array(s, dtype=float)
            x0, x1 = -(o[0] + s[0]), -o[0]
            y0, y1 = o[1], o[1] + s[1]
            z0, z1 = o[2], o[2] + s[2]
            c = np.array([[x, y, z, 1] for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)])
            p = (world[name] @ c.T).T[:, :3]
            f = [[0, 1, 3, 2], [4, 5, 7, 6], [0, 1, 5, 4], [2, 3, 7, 6], [0, 2, 6, 4], [1, 3, 7, 5]]
            out.append((name, [[p[j] for j in face] for face in f]))
    return out


def draw(ax, world, elev, azim, title, rig=None):
    for name, faces in boxes(world, rig):
        # matplotlib: x, z(profundidade), y(cima)
        fs = [[(v[0], v[2], v[1]) for v in face] for face in faces]
        ax.add_collection3d(Poly3DCollection(fs, facecolor=COLORS.get(name, "#999"), edgecolor="k", linewidths=0.3, alpha=0.95))
    ax.set_xlim(-18, 18); ax.set_ylim(-18, 18); ax.set_zlim(-4, 34)
    ax.view_init(elev=elev, azim=azim)
    ax.set_box_aspect((1, 1, 1.05))
    ax.set_axis_off()
    ax.set_title(title, fontsize=7)


def main():
    args = sys.argv[1:]
    frames = 8
    rig = None
    if "--chefe" in args:
        args.remove("--chefe")
        rig = RIG_BOSS
    if "--frames" in args:
        i = args.index("--frames"); frames = int(args[i + 1]); del args[i:i + 2]
    src, out, names = args[0], args[1], args[2:]
    data = json.load(open(src))["animations"]
    rows = len(names) * 2
    fig = plt.figure(figsize=(frames * 1.5, rows * 1.7), dpi=90)
    for r, n in enumerate(names):
        a = data["dmzkicontrol.cs." + n] if "dmzkicontrol.cs." + n in data else data[n]
        L = float(a["animation_length"])
        for f in range(frames):
            t = L * f / (frames - 1)
            w = pose(a, t, rig)
            # lado: camera a direita do boneco (frente dele = -Z = para a esquerda da imagem)
            ax = fig.add_subplot(rows, frames, (2 * r) * frames + f + 1, projection="3d")
            draw(ax, w, 8, 0, f"{n} {t:.2f}s lado", rig)
            ax = fig.add_subplot(rows, frames, (2 * r + 1) * frames + f + 1, projection="3d")
            draw(ax, w, 12, -90, "frente", rig)
    plt.tight_layout()
    plt.savefig(out)
    print("ok", out)


if __name__ == "__main__":
    main()
