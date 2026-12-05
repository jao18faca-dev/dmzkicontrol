"""Tira os rodopios dos bracos e pernas nos clipes do cutscene.animation.json.

Braco/perna: o membro apontando para o mesmo lugar tem duas escritas, (x, y, z) e (-180 - x, -y, z + 180), que so diferem por meia volta do membro em torno dele mesmo (o cubo e quadrado: quase nao
aparece). O retarget escolhia por quadro a de menor |z|; quando a escolha mudava de um quadro para o outro, os
angulos pulavam ~180 graus e, no lerp entre os dois quadros, o membro dava uma volta pelo lado errado.

Aqui cada quadro fica na escrita mais perto do anterior (voltas de 360 ajustadas). Se o clipe terminaria na outra
escrita (a guarda do fim nao bate), a troca de volta e feita de uma vez, dois quadros a 1 ms, no quadro em que o
membro anda mais rapido.

    py -3.12 -I tools/animation/fix_flips.py <cutscene.animation.json> [--check]
"""
import json
import sys

LIMBS = ("right_arm", "left_arm", "right_leg", "left_leg")


def _vec(k):
    return k["vector"] if isinstance(k, dict) else k


def _twist(v):
    # R = Rz Ry Rx; R * (meia volta no eixo do membro) = (180 - a, -b, c + 180) no GeckoLib, escrito com x e y trocados de sinal
    return [-180.0 - v[0], -v[1], v[2] + 180.0]


def _near(v, prev):
    return [v[c] - 360.0 * round((v[c] - prev[c]) / 360.0) for c in range(3)]


def _dist(a, b):
    return sum(abs(a[c] - b[c]) for c in range(3))


def _key(t):
    s = ("%.4f" % t).rstrip("0").rstrip(".")
    return s if "." in s else s + ".0"


def _numeric(vals):
    return all(isinstance(x, (int, float)) for v in vals for x in v)


def fix_channel(ch):
    """{tempo: {"vector": [x, y, z]}} -> (canal novo, trocas de volta)."""
    keys = sorted(ch, key=float)
    src = [list(map(float, _vec(ch[k]))) if _numeric([_vec(ch[k])]) else None for k in keys]
    if any(v is None for v in src):
        return ch, 0
    out = [src[0]]
    for v in src[1:]:
        prev = out[-1]
        cands = [_near(v, prev), _near(_twist(v), prev)]
        out.append(min(cands, key=lambda c: _dist(c, prev)))
    # tw[i]: o quadro i esta na escrita trocada em relacao a fonte
    tw = [False]
    for i in range(1, len(src)):
        tw.append(_dist(_near(src[i], out[i]), out[i]) > 1e-3)
    snap = None
    if tw[-1]:
        # o fim tem de bater com a fonte (guarda): troca no quadro mais rapido do ultimo trecho trocado
        i = len(src) - 1
        while i > 0 and tw[i - 1]:
            i -= 1
        snap = max(range(i, len(src)), key=lambda q: _dist(out[q], out[q - 1]) if q > 0 else 0)
        for q in range(snap, len(src)):
            out[q] = _near(src[q], out[q - 1]) if q > snap else _near(src[q], _near(_twist(out[q - 1]), out[q - 1]))
    new = {}
    for q, k in enumerate(keys):
        if q == snap:
            t = float(k)
            new[_key(t - 0.001)] = {"vector": [round(x, 2) for x in _near(_twist(out[q]), out[q - 1])]}
        new[k] = {"vector": [round(x, 2) for x in out[q]]}
    return new, int(snap is not None)


def zero_ends(ch):
    """Giro que termina com voltas inteiras (mortal, giro de 360) volta a 0 no fim: a troca de 360 vai num quadro so
    (dois quadros a 1 ms) onde o corpo gira mais rapido, senao a mistura para a proxima animacao daria outra volta."""
    keys = sorted(ch, key=float)
    vals = [list(map(float, _vec(ch[k]))) for k in keys]
    off = [360.0 * round((vals[-1][c] - vals[0][c]) / 360.0) for c in range(3)]
    if not any(off):
        return ch
    q = max(range(1, len(vals)), key=lambda i: _dist(vals[i], vals[i - 1]))
    new = {}
    for i, k in enumerate(keys):
        if i == q:
            new[_key(float(k) - 0.001)] = {"vector": [round(x, 2) for x in vals[i]]}
        v = [vals[i][c] - off[c] for c in range(3)] if i >= q else vals[i]
        new[k] = {"vector": [round(x, 2) for x in v]}
    return new


def spins(ch):
    keys = sorted(ch, key=float)
    vals = [_vec(ch[k]) for k in keys]
    if not _numeric(vals):
        return 0
    n = 0
    for i in range(1, len(keys)):
        dt = float(keys[i]) - float(keys[i - 1])
        if dt > 0.002 and max(abs(vals[i][c] - vals[i - 1][c]) for c in range(3)) > 120 * max(1.0, dt / 0.05):
            n += 1
    return n


def main(path, check=False):
    data = json.load(open(path))
    total = 0
    for name, a in data["animations"].items():
        bones = a.get("bones", {})
        before = after = sw = 0
        for b in LIMBS:
            ch = bones.get(b, {}).get("rotation")
            if not isinstance(ch, dict):
                continue
            before += spins(ch)
            new, s = fix_channel(ch)
            after += spins(new)
            sw += s
            if not check:
                bones[b]["rotation"] = new
        if before or after:
            total += 1
            print(f"{name.replace('dmzkicontrol.cs.', ''):24s} rodopios {before} -> {after}  trocas no fim {sw}")
    if not check:
        json.dump(data, open(path, "w"), separators=(",", ":"))
    print("clipes com rodopio:", total)


if __name__ == "__main__":
    main(sys.argv[1], "--check" in sys.argv)
