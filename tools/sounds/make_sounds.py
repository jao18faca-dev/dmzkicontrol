"""
Sons das lutas: socos do pacote "Impact Sounds" do Kenney (CC0) misturados com camadas sintetizadas
(estrondo grave, estalo, vento do zanzoken, explosao de ki). Gera .ogg mono em assets/dmzkicontrol/sounds/enc.
Uso: python3 make_sounds.py <pasta com os .ogg do Kenney>
"""
import os, subprocess, sys, tempfile
import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "dmzkicontrol", "sounds", "enc")
rng = np.random.default_rng(7)


def load(path):
    with tempfile.NamedTemporaryFile(suffix=".wav") as t:
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", path, "-ac", "1", "-ar", str(SR), t.name], check=True)
        sr, d = wavfile.read(t.name)
    return d.astype(np.float32) / 32768.0


def save(name, x):
    x = x / max(1e-6, np.max(np.abs(x))) * 0.95
    os.makedirs(OUT, exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix=".wav") as t:
        wavfile.write(t.name, SR, (x * 32767).astype(np.int16))
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", t.name, "-c:a", "libvorbis", "-q:a", "5", os.path.join(OUT, name + ".ogg")], check=True)


def env(n, a, d):
    t = np.arange(n) / SR
    return np.minimum(1, t / max(a, 1e-4)) * np.exp(-t / d)


def lp(x, f, o=4):
    return sosfilt(butter(o, f, "low", fs=SR, output="sos"), x)


def hp(x, f, o=4):
    return sosfilt(butter(o, f, "high", fs=SR, output="sos"), x)


def bp(x, lo, hi, o=4):
    return sosfilt(butter(o, [lo, hi], "band", fs=SR, output="sos"), x)


def mix(*parts):
    n = max(len(p) for p in parts)
    out = np.zeros(n, np.float32)
    for p in parts:
        out[:len(p)] += p
    return out


def boom(dur=0.6, f0=70, f1=38, dec=0.18):
    n = int(SR * dur)
    t = np.arange(n) / SR
    f = f1 + (f0 - f1) * np.exp(-t / 0.08)
    ph = 2 * np.pi * np.cumsum(f) / SR
    return np.sin(ph) * env(n, 0.002, dec)


def crack(dur=0.12, dec=0.02):
    n = int(SR * dur)
    return hp(rng.standard_normal(n), 2500) * env(n, 0.0005, dec)


def whoosh(dur=0.35, f0=600, f1=3500, up=True):
    n = int(SR * dur)
    x = rng.standard_normal(n)
    out = np.zeros(n)
    seg = 512
    for i in range(0, n, seg):
        u = i / n
        fc = f0 + (f1 - f0) * (u if up else 1 - u)
        out[i:i + seg] = bp(x[i:i + seg], fc * 0.7, min(fc * 1.4, SR / 2 - 100), 2)
    shape = np.sin(np.pi * np.linspace(0, 1, n)) ** 1.5
    return out * shape


def main(src):
    def k(name, i):
        return load(os.path.join(src, f"{name}_{i:03d}.ogg"))

    # socos: soco do Kenney + estalo seco + um pouco de grave (soa "anime", nao "tapa")
    for i in range(5):
        p = k("impact_punch_medium", i)
        save(f"hit_{i}", mix(p * 0.9, crack(0.08, 0.015) * 0.35, boom(0.25, 110, 60, 0.06) * 0.5))
    # golpe pesado: soco forte + estrondo grave longo + estalo
    for i in range(3):
        p = k("impact_punch_heavy", i)
        save(f"heavy_{i}", mix(p, boom(0.7, 80, 34, 0.22) * 0.9, crack(0.15, 0.03) * 0.5, lp(k("impact_soft_heavy", i), 900) * 0.6))
    # golpe final: dois estrondos e um rastro de vento
    p = k("impact_punch_heavy", 3)
    tail = np.concatenate([np.zeros(int(SR * 0.05)), whoosh(0.6, 2500, 300, False) * 0.35])
    save("final", mix(p, boom(1.2, 90, 28, 0.4), crack(0.2, 0.04) * 0.6, tail))
    # zanzoken: vento curto subindo + estalo agudo no fim
    for i in range(3):
        w = whoosh(0.22 + 0.04 * i, 900, 5200)
        c = np.concatenate([np.zeros(len(w) - int(SR * 0.03)), crack(0.05, 0.01) * 0.6])
        save(f"vanish_{i}", mix(w, c))
    # passagem rapida (arrancada)
    save("dash", whoosh(0.5, 400, 2200) + lp(rng.standard_normal(int(SR * 0.5)), 300) * env(int(SR * 0.5), 0.15, 0.2) * 0.4)
    # explosao de ki: estrondo, chiado e cauda longa
    n = int(SR * 1.6)
    noise = lp(rng.standard_normal(n), 1800) * env(n, 0.003, 0.45)
    save("boom", mix(boom(1.6, 60, 25, 0.6) * 1.2, noise * 0.8, crack(0.2, 0.05) * 0.5))


if __name__ == "__main__":
    main(sys.argv[1])
