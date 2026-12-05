"""Golpes do Mixamo (Adobe, mixamo.com: uso livre em jogos, inclusive comerciais; o FBX cru nao vai no mod)
para o boneco do DMZ.

Passo 1, no Blender (FBX "Without Skin", 30 fps):
    blender --background --factory-startup --python tools/animation/to_bvh.py -- "Flip Kick.fbx" flip_kick.bvh
Passo 2:
    py -3.12 -I tools/animation/mixamo_moves.py <pasta dos .bvh> <cutscene.animation.json> [--preview saida.png]

Cada golpe substitui um clipe feito a mao com o MESMO nome e o MESMO instante de contato (os roteiros das lutas
nao mudam): o recorte comeca `pre` segundos antes do contato da captura e roda na velocidade que poe esse contato
no segundo pedido. Mortais usam o root com giro completo (retarget.full_root).
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from scipy.spatial.transform import Rotation as Rot  # noqa: E402
from retarget import load, to_anim, anim_json, _euler_near  # noqa: E402
from fix_flips import fix_channel, zero_ends  # noqa: E402
from anime_timing import warp  # noqa: E402
from mocap_strikes import GUARD, blend_to_guard, contact_time  # noqa: E402

FPS = 40
# nome -> (arquivo, contato, membro, contato pedido (s), antes do contato na captura (s), depois (s), opcoes)
# contato: com membro, pico do scan (o contato e o alcance maximo logo depois); sem membro (None), o segundo exato
# do contato na captura. Contato pedido None: velocidade das opcoes (golpe novo, contato impresso no fim).
PUNCH = dict(exag=1.15, speed=1.15, yaw_limit=60, yaw_scale=0.6)  # soco: so o giro do quadril (o giro grande travava os eixos)
KICK = dict(full_root=True, exag=1.05, speed=1.1)
REACT = dict(full_root=True, exag=1.1, speed=1.15)
CLIPS = {
    # mortal para tras chutando para cima (Goku no Freeza): pe esquerdo sobe no meio do giro
    "sx_flip_kick": ("flip_kick.bvh", 0.83, "lfoot", 0.92, 0.90, 0.62, dict(full_root=True, exag=1.0)),
    # chute giratorio de costas (calcanhar): giro inteiro e o pe direito por tras
    "sx_spin_heel": ("spinning_back_kick.bvh", 0.97, "rfoot", 0.26, 0.40, 0.45, dict(full_root=True, exag=1.05)),
    # golpes novos no rodizio (jogador e chefe): roundhouse de perna de tras e uppercut de esquerda com o corpo
    "mc_roundhouse2": ("roundhouse_kick.bvh", 0.93, None, None, 0.25, 0.45, KICK),
    "mc_uppercut_l2": ("uppercut.bvh", 0.53, None, None, 0.18, 0.35, PUNCH),
    # reacoes: soco forte no rosto (cabeca e tronco jogados para tras) e uppercut no queixo
    "rx_big_hit": ("big_hit_to_head.bvh", 0.10, None, None, 0.08, 0.70, REACT),
    "rx_uppercut_face": ("receive_uppercut_to_the_face.bvh", 0.06, None, None, 0.05, 0.75, REACT),
}


def _root_matrix(v):
    """Angulos do arquivo (x e y com sinal trocado, como o GeckoLib le) -> giro R = Rz Ry Rx."""
    return Rot.from_euler("ZYX", [v[2], -v[1], -v[0]], degrees=True)


def root_fade(times, rr, lead, tail=0.15):
    """Giro do root entrando da guarda e voltando para ela pelo menor caminho (no giro de verdade, nao angulo por
    angulo: escalar os tres angulos de um corpo deitado passava por inclinacoes que a captura nao tem)."""
    u0 = np.clip(times / lead, 0, 1)
    u1 = np.clip((times[-1] - times) / tail, 0, 1)
    w = (u0 * u0 * (3 - 2 * u0)) * (u1 * u1 * (3 - 2 * u1))
    out, prev = [], None
    for v, k in zip(rr, w):
        R = Rot.from_rotvec(_root_matrix(v).as_rotvec() * k).as_matrix()
        e = _euler_near(R, prev)
        prev = e
        out.append([-e[0], -e[1], e[2]])
    return out


def build(root, out_path):
    data = json.load(open(out_path))
    rows = []
    for name, (rel, peak, key, want, pre, post, opt) in CLIPS.items():
        c = load(os.path.join(root, rel), "mixamo")
        hit = contact_time(c, key, peak - 0.03, peak + 0.14) if key else peak
        t0, t1 = max(0.0, hit - pre), min((c.n - 1) * c.dt, hit + post)
        o_opt = dict(fps=FPS, root_pos=True, step_scale=0.5, yaw_limit=180)
        o_opt.update(opt)
        if want is not None:
            o_opt["speed"] = (hit - t0) / want
        speed = o_opt.get("speed", 1.0)
        times, o = to_anim(c, t0, t1, **o_opt)
        # entra da guarda nos primeiros 0,06 s e volta para ela no fim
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
        rr = o.pop("root_rot")
        blend_to_guard(times, o, tail=min(0.2, post * 0.6 / speed))
        o["root_rot"] = root_fade(times, rr, lead)
        # o passo do root tambem sai do zero (a captura nao comeca com o quadril no lugar da guarda)
        rp = np.array(o["root_pos"], dtype=float)
        u = np.clip(times / lead, 0, 1)
        rp *= (u * u * (3 - 2 * u))[:, None]
        o["root_pos"] = rp.tolist()
        anim = anim_json(times, o)
        for b in ("right_arm", "left_arm", "right_leg", "left_leg"):
            anim["bones"][b]["rotation"], _ = fix_channel(anim["bones"][b]["rotation"])
        anim["bones"]["root"]["rotation"] = zero_ends(anim["bones"]["root"]["rotation"])
        warp(anim, None if name.startswith("rx_") else (hit - t0) / speed)  # tempo de anime (anime_timing)
        data["animations"]["dmzkicontrol.cs." + name] = anim
        rows.append((name, anim["animation_length"], (hit - t0) / speed, speed))
    json.dump(data, open(out_path, "w"), separators=(",", ":"))
    print("golpe              duracao  contato(s)  contato(ticks, +2)  velocidade")
    for name, ln, ct, sp in rows:
        print(f"{name:18s} {ln:6.2f}s  {ct:6.3f}     {ct * 20 + 2:5.1f}           x{sp:.2f}")


if __name__ == "__main__":
    build(sys.argv[1], sys.argv[2])
