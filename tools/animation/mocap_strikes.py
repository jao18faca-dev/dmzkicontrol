"""Golpes de captura de movimento (CMU, mocap.cs.cmu.edu - uso livre, com credito) para o boneco do DMZ.

Dois modos:
  scan  <pasta cmu/data>                 lista os socos/chutes de cada arquivo, ja classificados
  build <pasta cmu/data> <anim.json>     converte os golpes escolhidos (CLIPS) e junta no arquivo de animacoes;
                                          imprime o quadro de contato de cada um (para o EncScripts)

Cada golpe e recortado em volta do instante do contato, com o exagero do anime (giros maiores e mais
rapidos), e termina misturando na guarda das lutas, para voltar sem tranco.
"""
import glob
import json
import math
import os
import sys

import numpy as np
from scipy.ndimage import gaussian_filter1d
from scipy.signal import find_peaks

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from anime_timing import warp  # noqa: E402
from retarget import load, to_anim, anim_json  # noqa: E402

FPS = 40
GUARD = {"root_rot": [0, 0, 0], "waist": [6, 12, 0], "head": [0, 0, 0],
         "right_arm": [-55, 10, 12], "left_arm": [-70, -18, -8], "right_leg": [14, 0, 3], "left_leg": [-16, 0, -3]}
# chefe com cotovelo e joelho: a guarda e a mesma, com o membro reto (o canal _e e o membro ate o cotovelo)
GUARD.update({"right_arm_e": GUARD["right_arm"], "left_arm_e": GUARD["left_arm"], "right_leg_e": GUARD["right_leg"],
              "left_leg_e": GUARD["left_leg"], "right_forearm": [0, 0, 0], "left_forearm": [0, 0, 0],
              "right_knee": [0, 0, 0], "left_knee": [0, 0, 0]})


def unit(v):
    return v / max(1e-9, np.linalg.norm(v))


def frame_axes(c, k):
    """Direita e frente do lutador no quadro k (horizontais)."""
    r = c.P("rsho")[k] - c.P("lsho")[k] + c.P("rhip")[k] - c.P("lhip")[k]
    r[1] = 0
    r = unit(r)
    f = np.cross(np.array([0, 1.0, 0]), r)
    return r, f


def scan(root):
    for f in sorted(glob.glob(os.path.join(root, "*", "*.bvh"))):
        name = os.path.basename(f)[:-4]
        try:
            c = load(f, "cmu")
        except Exception:
            continue
        dt = c.dt
        hips = c.P("hips")
        for key, side in (("rhand", "D"), ("lhand", "E"), ("rfoot", "D"), ("lfoot", "E")):
            limb = "mao" if "hand" in key else "pe"
            rel = c.P(key) - hips
            vel = np.gradient(rel, dt, axis=0)
            sp = gaussian_filter1d(np.linalg.norm(vel, axis=1) / c.leg, max(1, 0.02 / dt))
            pk, _ = find_peaks(sp, height=6.0 if limb == "mao" else 5.0, distance=int(0.35 / dt))
            for p in pk:
                r, fw = frame_axes(c, p)
                v = unit(vel[p])
                out = (v @ r) * (1 if side == "D" else -1)
                fwd, up = v @ fw, v[1]
                if limb == "mao":
                    kind = "uppercut" if up > 0.55 else "gancho" if out < -0.55 else "direto" if fwd > 0.5 else "?"
                else:
                    kind = "frontal" if fwd > 0.6 else "circular" if abs(v @ r) > 0.5 else "?"
                print(f"{name:7s} {p * dt:6.2f}s {limb}{side} {kind:8s} vel={sp[p]:4.1f} frente={fwd:+.2f} fora={out:+.2f} cima={up:+.2f}")


# golpes escolhidos (saida do scan): nome -> (arquivo, pico, antes, depois, membro, opcoes do retarget).
# "antes" curto: o golpe sai logo depois do botao (a preparacao longa do mocap parecia atraso).
# Socos de boxeadores (13, 14, 79), chutes de artes marciais (135, 141).
PUNCH = dict(exag=1.2, speed=1.15, yaw_scale=0.6)
KICK = dict(exag=1.1, speed=1.1, yaw_scale=0.5)
CLIPS = {
    "mc_jab": ("079/79_08.bvh", 2.02, 0.10, 0.30, "lhand", PUNCH),
    "mc_cross": ("013/13_17.bvh", 1.91, 0.12, 0.32, "rhand", PUNCH),
    "mc_cross2": ("014/14_02.bvh", 39.06, 0.12, 0.32, "rhand", PUNCH),
    "mc_hook": ("079/79_08.bvh", 2.62, 0.12, 0.34, "rhand", PUNCH),
    "mc_uppercut": ("014/14_02.bvh", 14.94, 0.14, 0.36, "rhand", PUNCH),
    "mc_front_kick": ("141/141_14.bvh", 3.42, 0.18, 0.40, "rfoot", KICK),
    "mc_roundhouse": ("135/135_11.bvh", 5.00, 0.22, 0.45, "rfoot", KICK),
    # lado esquerdo e variacoes (a troca de golpes nao repete sempre o mesmo braco)
    "mc_jab2": ("141/141_14.bvh", 1.27, 0.10, 0.30, "lhand", PUNCH),
    "mc_front_kick_l": ("141/141_14.bvh", 2.84, 0.18, 0.40, "lfoot", KICK),
    "mc_roundhouse_l": ("135/135_11.bvh", 10.82, 0.22, 0.45, "lfoot", KICK),
    "mc_uppercut2": ("090/90_16.bvh", 2.72, 0.14, 0.36, "rhand", PUNCH),
    "mc_hook_l": ("014/14_01.bvh", 24.24, 0.12, 0.34, "lhand", PUNCH),
    "mc_uppercut_l": ("014/14_01.bvh", 19.79, 0.14, 0.36, "lhand", PUNCH),
}


def blend_to_guard(times, o, tail):
    """Ultimos {tail} s misturam ate a guarda (o golpe volta para a guarda sozinho, sem tranco)."""
    n = len(times)
    t_end = times[-1]
    for k in o:
        if k == "root_pos" or k not in GUARD:
            continue
        g = np.array(GUARD[k], dtype=float)
        arr = np.array(o[k], dtype=float)
        for i in range(n):
            u = (times[i] - (t_end - tail)) / tail
            if u <= 0:
                continue
            u = u * u * (3 - 2 * u)
            arr[i] = arr[i] * (1 - u) + g * u
        o[k] = arr.tolist()
    if "root_pos" in o:
        arr = np.array(o["root_pos"], dtype=float)
        for i in range(n):
            u = (times[i] - (t_end - tail)) / tail
            if u > 0:
                u = u * u * (3 - 2 * u)
                arr[i] = arr[i] * (1 - u)
        o["root_pos"] = arr.tolist()


def contact_time(c, key, t0, t1):
    """Instante de alcance maximo do membro (mao/pe mais longe do ombro/quadril) dentro do recorte."""
    base = "rsho" if key == "rhand" else "lsho" if key == "lhand" else "rhip" if key == "rfoot" else "lhip"
    i0, i1 = int(t0 / c.dt), int(t1 / c.dt)
    d = np.linalg.norm(c.P(key)[i0:i1] - c.P(base)[i0:i1], axis=1)
    return (i0 + int(np.argmax(d))) * c.dt


def build(root, out_path):
    data = json.load(open(out_path))
    rows = []
    for name, spec in CLIPS.items():
        rel, peak, before, after, key, opt = spec
        c = load(os.path.join(root, rel), "cmu")
        t0, t1 = peak - before, peak + after
        hit = contact_time(c, key, peak - 0.03, peak + 0.14)
        o_opt = dict(fps=FPS, root_pos=True, step_scale=0.6, yaw_limit=60, elbows=True)
        o_opt.update(opt)
        speed = o_opt.get("speed", 1.0)
        times, o = to_anim(c, t0, t1, **o_opt)
        # a pose inicial do recorte vira a guarda nos primeiros quadros (entra da guarda sem tranco)
        lead = 0.06
        for k in o:
            if k not in GUARD or not o[k]:
                continue
            g = np.array(GUARD[k], dtype=float)
            arr = np.array(o[k], dtype=float)
            for i, t in enumerate(times):
                if t >= lead:
                    break
                u = t / lead
                u = u * u * (3 - 2 * u)
                arr[i] = g * (1 - u) + arr[i] * u
            o[k] = arr.tolist()
        blend_to_guard(times, o, tail=min(0.2, after * 0.6 / speed))
        anim = anim_json(times, o)
        contact = (hit - t0) / speed
        warp(anim, contact)  # tempo de anime: preparacao acelerando, pausa no impacto, volta macia
        data["animations"]["dmzkicontrol.cs." + name] = anim
        rows.append((name, anim["animation_length"], contact))
    json.dump(data, open(out_path, "w"), separators=(",", ":"))
    print("golpe                 duracao  contato(s)  contato(ticks, +2 de transicao)")
    for name, ln, ct in rows:
        print(f"{name:20s} {ln:6.2f}s  {ct:6.3f}     {ct * 20 + 2:5.1f}")


if __name__ == "__main__":
    mode, root = sys.argv[1], sys.argv[2]
    if mode == "scan":
        scan(root)
    else:
        build(root, sys.argv[3])
