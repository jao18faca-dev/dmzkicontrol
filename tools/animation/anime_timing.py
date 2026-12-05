"""Tempo de anime nos golpes de captura: preparacao que comeca devagar e acelera, golpe estalado, quase parado
no ponto do impacto e volta macia. Reacao: tranco rapido e recuperacao lenta. A captura de verdade fica natural,
o tempo fica de Dragon Ball.

So os tempos dos quadros mudam (o caminho de cada osso e o mesmo). O instante do contato e a duracao total ficam
iguais: as teclas das lutas e as tabelas de contato (EncScripts, BossMoves.CONTACT) nao mudam. Depois, uma
suavizacao leve (1-2-1) tira o tremor da captura, sem mexer no quadro do contato nem nas trocas de 1 ms.

    py -3.12 -I tools/animation/anime_timing.py <cutscene.animation.json> nome:contato_s ...
    (rodar uma vez por clipe gerado: aplicar de novo estica o tempo de novo)
"""
import json
import sys

import numpy as np

PRE = 1.45      # preparacao: s = c * x^PRE (comeca devagar, chega rapido no contato)
POST = 0.6      # depois do contato: g = POST*smoothstep(x) + (1-POST)*x (devagar no impacto e devagar ao chegar na guarda)
RECOIL = 1.8    # reacao: g(x) = 1 - (1-x)^RECOIL (tranco forte no comeco, assenta devagar)


def _src(u, c, L):
    """Tempo novo u -> tempo da captura s."""
    if c is None:
        x = u / L
        return L * (1 - (1 - x) ** RECOIL)
    if u <= c:
        return c * (u / c) ** PRE if c > 0 else u
    x = (u - c) / max(1e-9, L - c)
    return c + (L - c) * (POST * x * x * (3 - 2 * x) + (1 - POST) * x)


def _inverse(s, c, L):
    lo, hi = 0.0, L
    for _ in range(60):
        m = (lo + hi) / 2
        if _src(m, c, L) < s:
            lo = m
        else:
            hi = m
    return (lo + hi) / 2


def _key(t):
    s = ("%.4f" % t).rstrip("0").rstrip(".")
    return s if "." in s else s + ".0"


def _vec(k):
    return k["vector"] if isinstance(k, dict) else k


def warp(anim, contact):
    """contact em segundos (None = reacao, impacto no comeco)."""
    L = float(anim["animation_length"])
    c = None if contact is None else min(max(contact, 0.0), L)
    for bone in anim["bones"].values():
        for ch, keys in list(bone.items()):
            if not isinstance(keys, dict):
                continue
            ts = sorted(keys, key=float)
            vals = [list(map(float, _vec(keys[k]))) for k in ts]
            told = [float(k) for k in ts]
            tnew = [_inverse(t, c, L) if 0 < t < L else t for t in told]
            # suavizacao 1-2-1 nos quadros comuns (nao no primeiro/ultimo, nas trocas de 1 ms nem no contato)
            arr = np.array(vals)
            sm = arr.copy()
            for i in range(1, len(arr) - 1):
                if told[i] - told[i - 1] < 0.002 or told[i + 1] - told[i] < 0.002:
                    continue
                if c is not None and abs(told[i] - c) < 0.02:
                    continue
                sm[i] = 0.25 * arr[i - 1] + 0.5 * arr[i] + 0.25 * arr[i + 1]
            new = {}
            for t, v in zip(tnew, sm):
                k = _key(t)
                while k in new:  # dois quadros caindo no mesmo decimo de ms
                    t += 0.0001
                    k = _key(t)
                new[k] = {"vector": [round(x, 2) for x in v]}
            bone[ch] = new
    return anim


def main(path, specs):
    data = json.load(open(path))
    for spec in specs:
        name, _, ct = spec.partition(":")
        a = data["animations"]["dmzkicontrol.cs." + name]
        warp(a, None if ct in ("", "-") else float(ct))
        print("ok", name)
    json.dump(data, open(path, "w"), separators=(",", ":"))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:])
