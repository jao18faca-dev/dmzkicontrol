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
from retarget import load, to_anim, anim_json  # noqa: E402
from mocap_strikes import GUARD, blend_to_guard, contact_time  # noqa: E402

FPS = 40
# nome -> (arquivo, pico do scan, membro, contato pedido (s), antes do contato na captura (s), depois (s), opcoes)
CLIPS = {
    # mortal para tras chutando para cima (Goku no Freeza): pe esquerdo sobe no meio do giro
    "sx_flip_kick": ("flip_kick.bvh", 0.83, "lfoot", 0.92, 0.90, 0.62, dict(full_root=True, exag=1.0)),
    # chute giratorio de costas (calcanhar): giro inteiro e o pe direito por tras
    "sx_spin_heel": ("spinning_back_kick.bvh", 0.97, "rfoot", 0.26, 0.40, 0.45, dict(full_root=True, exag=1.05)),
}


def build(root, out_path):
    data = json.load(open(out_path))
    rows = []
    for name, (rel, peak, key, want, pre, post, opt) in CLIPS.items():
        c = load(os.path.join(root, rel), "mixamo")
        hit = contact_time(c, key, peak - 0.03, peak + 0.14)
        t0, t1 = max(0.0, hit - pre), min((c.n - 1) * c.dt, hit + post)
        speed = (hit - t0) / want
        o_opt = dict(fps=FPS, root_pos=True, step_scale=0.5, yaw_limit=180, speed=speed)
        o_opt.update(opt)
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
        # o giro do root volta ao zero no fim (multiplo de 360 mais perto: mortal termina de pe)
        rr = np.array(o["root_rot"], dtype=float)
        rr -= 360 * np.round(rr[-1] / 360)
        o["root_rot"] = rr.tolist()
        blend_to_guard(times, o, tail=min(0.2, post * 0.6 / speed))
        tail_u = np.clip((times - (times[-1] - 0.15)) / 0.15, 0, 1)
        o["root_rot"] = (np.array(o["root_rot"]) * (1 - tail_u[:, None] ** 2)).tolist()
        anim = anim_json(times, o)
        data["animations"]["dmzkicontrol.cs." + name] = anim
        rows.append((name, anim["animation_length"], (hit - t0) / speed, speed))
    json.dump(data, open(out_path, "w"), separators=(",", ":"))
    print("golpe              duracao  contato(s)  contato(ticks, +2)  velocidade")
    for name, ln, ct, sp in rows:
        print(f"{name:18s} {ln:6.2f}s  {ct:6.3f}     {ct * 20 + 2:5.1f}           x{sp:.2f}")


if __name__ == "__main__":
    build(sys.argv[1], sys.argv[2])
