#!/usr/bin/env python3
"""Sintetiza todos los efectos de sonido y la música de fondo del juego.

Genera archivos OGG Vorbis en res/raw. Todo el audio se crea por síntesis
(modal, FM, aditiva) con reverberación por convolución, así que no depende de
muestras de terceros.

Requisitos: pip install numpy soundfile
"""
import os

import numpy as np
import soundfile as sf

SR = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "res", "raw")
os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(2026)


# ----------------------------------------------------------------- utilidades

def midi(n):
    return 440.0 * 2 ** ((n - 69) / 12.0)


def tl(d):
    return np.arange(int(d * SR)) / SR


def spectral_filter(x, lo=None, hi=None, order=2):
    n = len(x)
    X = np.fft.rfft(x, n)
    f = np.fft.rfftfreq(n, 1 / SR)
    H = np.ones_like(f)
    if hi:
        H *= 1 / np.sqrt(1 + (f / hi) ** (2 * order))
    if lo:
        H *= 1 / np.sqrt(1 + (lo / np.maximum(f, 1e-6)) ** (2 * order))
    return np.fft.irfft(X * H, n)


def exp_env(t, tau, attack=0.002):
    e = np.exp(-t / tau)
    if attack > 0:
        e = e * np.minimum(1.0, t / attack)
    return e


def sweep_phase(f0, f1, dur):
    t = tl(dur)
    f = f0 * (f1 / f0) ** (t / dur)
    return 2 * np.pi * np.cumsum(f) / SR, t


def pan(x, p):
    """p en [-1, 1] -> estéreo con ley de potencia constante."""
    a = (p + 1) * np.pi / 4
    return np.stack([x * np.cos(a), x * np.sin(a)], 1)


def to_stereo(x):
    return np.stack([x, x], 1) if x.ndim == 1 else x


def mix(events, extra=0.0):
    """events: lista de (inicio_seg, señal mono o estéreo)."""
    events = [(s, to_stereo(x)) for s, x in events]
    length = max(int(s * SR) + len(x) for s, x in events) + int(extra * SR)
    out = np.zeros((length, 2))
    for s, x in events:
        i = int(s * SR)
        out[i:i + len(x)] += x
    return out


def noise(d):
    return rng.standard_normal(int(d * SR))


# ----------------------------------------------------------------- instrumentos

def marimba(f, dur=1.2, vel=1.0):
    t = tl(dur)
    y = np.zeros_like(t)
    for ratio, amp, tau in [(1, 1.0, 0.42), (3.93, 0.28, 0.08), (9.2, 0.07, 0.022)]:
        if f * ratio < SR / 2:
            y += amp * np.sin(2 * np.pi * f * ratio * t) * exp_env(t, tau, 0.0015)
    nc = int(0.006 * SR)
    click = np.zeros_like(t)
    click[:nc] = rng.standard_normal(nc) * np.linspace(1, 0, nc) ** 2
    y += 0.22 * spectral_filter(click, hi=3500)
    return y * vel


def bell(f, dur=2.0, vel=1.0, ratio=3.5, index=2.0, tau=0.6):
    t = tl(dur)
    idx = index * np.exp(-t / (tau * 0.5))
    y = np.sin(2 * np.pi * f * t + idx * np.sin(2 * np.pi * f * ratio * t))
    return y * exp_env(t, tau, 0.002) * vel


def epiano(f, dur=2.2, vel=1.0):
    t = tl(dur)
    idx = 1.6 * np.exp(-t / 0.22)
    y = np.sin(2 * np.pi * f * t + idx * np.sin(2 * np.pi * f * t)) * exp_env(t, 1.0, 0.004)
    if f * 14 < SR / 2:
        y += 0.12 * np.sin(2 * np.pi * f * 14 * t) * exp_env(t, 0.012, 0.0005)
    return y * vel


def soft_square(phase, harmonics=(1, 3, 5, 7)):
    return sum(np.sin(k * phase) / k ** 1.4 for k in harmonics)


# ----------------------------------------------------------------- reverberación

def make_ir(dur=2.0, rt60=1.6, seed=1, lp=6500):
    t = tl(dur)
    r = np.random.default_rng(seed)
    chans = []
    for _ in range(2):
        n = r.standard_normal(len(t)) * np.exp(-6.91 * t / rt60)
        n = spectral_filter(n, lo=180, hi=lp)
        pre = int(0.015 * SR)
        n = np.concatenate([np.zeros(pre), n])[:len(t)]
        chans.append(n / np.sqrt(np.sum(n ** 2)))
    return np.stack(chans, 1)


def conv(x, h):
    n = len(x) + len(h) - 1
    nfft = 1 << (n - 1).bit_length()
    return np.fft.irfft(np.fft.rfft(x, nfft) * np.fft.rfft(h, nfft), nfft)[:n]


def reverb(x, wet=0.25, rt60=1.4):
    x = to_stereo(x)
    ir = make_ir(rt60 * 1.3, rt60)
    l = conv(x[:, 0], ir[:, 0])
    r = conv(x[:, 1], ir[:, 1])
    out = np.zeros((len(l), 2))
    out[:len(x)] += x
    out[:, 0] += wet * l
    out[:, 1] += wet * r
    return out


# ----------------------------------------------------------------- exportación

def save(name, x, peak=0.89):
    x = to_stereo(np.asarray(x, dtype=np.float64))
    a = np.max(np.abs(x), axis=1)
    idx = np.nonzero(a > a.max() * 0.0015)[0]
    x = x[:idx[-1] + 1]
    nf = min(int(0.03 * SR), len(x))
    x[-nf:] *= np.linspace(1, 0, nf)[:, None]
    x = x / np.max(np.abs(x)) * peak
    path = os.path.join(OUT, name + ".ogg")
    sf.write(path, x.astype(np.float32), SR, format="OGG", subtype="VORBIS")
    print(f"  {name:9s} {len(x) / SR:5.2f}s  {os.path.getsize(path) / 1024:6.1f} KB")


# ----------------------------------------------------------------- efectos

def sfx_tap():
    t = tl(0.06)
    y = np.sin(2 * np.pi * 1500 * t) * exp_env(t, 0.007, 0.0005)
    y += 0.6 * np.sin(2 * np.pi * 760 * t) * exp_env(t, 0.012, 0.0005)
    save("tap", reverb(y, 0.06, 0.3), 0.33)


def sfx_button():
    ph, t = sweep_phase(1400, 650, 0.07)
    y = np.sin(ph) * exp_env(t, 0.016, 0.0008)
    c = np.zeros_like(t)
    c[:90] = rng.standard_normal(90)
    y += 0.15 * spectral_filter(c, lo=2000, hi=8000)
    save("button", reverb(y, 0.08, 0.35), 0.42)


def sfx_note():
    events = []
    for start, amp in [(0.0, 1.0), (0.032, 0.6), (0.058, 0.35)]:
        n = np.zeros(int(0.02 * SR))
        k = int(0.005 * SR)
        n[:k] = rng.standard_normal(k) * np.linspace(1, 0, k)
        n = spectral_filter(n, lo=2500, hi=7000) * amp
        t = tl(0.02)
        n += 0.25 * amp * np.sin(2 * np.pi * 3300 * t) * exp_env(t, 0.004, 0.0003)
        events.append((start, n))
    save("note", reverb(mix(events), 0.05, 0.25), 0.38)


def sfx_place():
    save("place", reverb(marimba(midi(72), 1.0), 0.18, 1.0), 0.8)


def sfx_error():
    events = []
    for start, n, amp in [(0.0, 64, 1.0), (0.11, 60, 0.85)]:
        ph, t = sweep_phase(midi(n) * 1.01, midi(n) * 0.97, 0.22)
        y = soft_square(ph) * exp_env(t, 0.07, 0.003) * amp
        events.append((start, spectral_filter(y, hi=1800)))
    ph, t = sweep_phase(130, 55, 0.12)
    events.append((0.0, 0.7 * np.sin(ph) * exp_env(t, 0.045, 0.001)))
    save("error", reverb(mix(events), 0.12, 0.6), 0.7)


def sfx_erase():
    d = 0.24
    t = tl(d)
    w = np.sin(np.pi * t / d) ** 2
    y = spectral_filter(noise(d), lo=900, hi=5000) * w * 0.5
    ph, _ = sweep_phase(1100, 320, d)
    y += 0.35 * np.sin(ph) * w * np.exp(-t / 0.12)
    save("erase", reverb(y, 0.12, 0.5), 0.48)


def sfx_undo():
    y = marimba(midi(79), 0.28)[::-1].copy()
    d = len(y) / SR
    t = tl(d)
    w = np.sin(np.pi * t / d) ** 2
    y += 0.25 * spectral_filter(noise(d), lo=1200, hi=6000) * w
    tick = marimba(midi(84), 0.15, 0.4)
    save("undo", reverb(mix([(0, y), (d - 0.01, tick)]), 0.15, 0.6), 0.5)


def sfx_hint():
    notes = [76, 79, 83, 88, 91]
    events = []
    for i, n in enumerate(notes):
        b = bell(midi(n), 1.4, 1.0 - i * 0.08, ratio=3.5, index=1.4, tau=0.5)
        events.append((i * 0.055, pan(b, -0.6 + i * 0.3)))
    for _ in range(10):
        f = rng.uniform(3500, 6500)
        events.append((rng.uniform(0.1, 0.6), pan(bell(f, 0.3, 0.12, ratio=1.41, index=0.8, tau=0.08),
                                                  rng.uniform(-0.8, 0.8))))
    save("hint", reverb(mix(events), 0.35, 1.8), 0.72)


def sfx_complete():
    notes = [72, 76, 79, 84]
    events = []
    for i, n in enumerate(notes):
        m = marimba(midi(n), 1.5, 0.9) + bell(midi(n + 12), 1.5, 0.3, ratio=3.0, index=1.0, tau=0.6)
        events.append((i * 0.07, pan(m, -0.5 + i * 0.33)))
    save("complete", reverb(mix(events), 0.3, 1.5), 0.8)


def pad_note(f, dur, attack=0.08, tau=1.2):
    t = tl(dur)
    env = np.minimum(1, t / attack) * np.exp(-t / tau)
    out = []
    for cents in (-8, 8):
        ff = f * 2 ** (cents / 1200)
        y = sum(np.sin(2 * np.pi * ff * h * t) / h for h in range(1, 7) if ff * h < 9000)
        out.append(spectral_filter(y * env, hi=3000))
    return np.stack(out, 1)


def sfx_win():
    events = []
    arp = [60, 64, 67, 72, 76, 79, 84, 88]
    for i, n in enumerate(arp):
        m = marimba(midi(n), 1.2, 0.8) + bell(midi(n), 1.2, 0.35, ratio=3.5, index=1.2, tau=0.5)
        events.append((i * 0.06, pan(m, -0.8 + i * 0.23)))
    t0 = 0.5
    for n in [48, 55, 60, 64, 67, 71, 74]:
        events.append((t0, 0.22 * pad_note(midi(n), 3.2)))
    for i, n in enumerate([84, 88, 91, 96]):
        events.append((t0 + i * 0.02, pan(bell(midi(n), 2.5, 0.45, ratio=3.5, index=1.5, tau=1.4),
                                          -0.4 + i * 0.27)))
    ph, t = sweep_phase(140, 60, 0.6)
    events.append((t0, 0.6 * (np.sin(ph) + 0.4 * np.sin(2 * ph)) * exp_env(t, 0.25, 0.003)))
    penta = [96, 98, 100, 103, 105, 108]
    for _ in range(14):
        n = penta[rng.integers(len(penta))]
        events.append((rng.uniform(0.7, 2.6), pan(bell(midi(n), 0.8, rng.uniform(0.08, 0.2),
                                                       ratio=3.5, index=1.0, tau=0.3),
                                                  rng.uniform(-0.9, 0.9))))
    save("win", reverb(mix(events), 0.35, 2.2), 0.9)


def sfx_newgame():
    events = []
    for i in range(8):
        k = int(0.004 * SR)
        n = np.zeros(int(0.03 * SR))
        n[:k] = rng.standard_normal(k) * np.linspace(1, 0, k)
        events.append((i * 0.034 + rng.uniform(0, 0.006),
                       pan(spectral_filter(n, lo=1500, hi=6000) * rng.uniform(0.5, 1.0),
                           rng.uniform(-0.5, 0.5))))
    d = 0.3
    t = tl(d)
    w = np.sin(np.pi * t / d) ** 2
    ph, _ = sweep_phase(300, 900, d)
    events.append((0.2, 0.3 * spectral_filter(noise(d), lo=800, hi=4000) * w + 0.2 * np.sin(ph) * w))
    events.append((0.42, pan(bell(midi(79), 1.4, 0.6, ratio=3.0, index=1.0, tau=0.6), -0.3)))
    events.append((0.47, pan(bell(midi(84), 1.6, 0.6, ratio=3.0, index=1.0, tau=0.7), 0.3)))
    save("newgame", reverb(mix(events), 0.3, 1.4), 0.68)


# ----------------------------------------------------------------- música

def music():
    bpm = 72
    beat = 60 / bpm
    bar = 4 * beat
    chords = [
        (48, [55, 59, 64, 67]),  # Cmaj7
        (45, [55, 60, 64, 67]),  # Am7
        (41, [57, 60, 64, 69]),  # Fmaj7
        (43, [55, 59, 62, 69]),  # Gadd9
        (40, [55, 59, 62, 67]),  # Em7
        (45, [55, 60, 64, 71]),  # Am9
        (38, [53, 57, 60, 64]),  # Dm9
        (43, [53, 55, 60, 62]),  # G7sus4
    ]
    bpc = 2
    n_total = int(round(len(chords) * bpc * bar * SR))
    extra = int(6 * SR)
    buf = np.zeros((n_total + extra, 2))

    def add(sig, start):
        sig = to_stereo(sig)
        s = max(0, int(start * SR))
        n = min(len(sig), len(buf) - s)
        buf[s:s + n] += sig[:n]

    def pad_voice(f, dur, rel=2.2):
        t = tl(dur + rel)
        a = np.clip(t / 1.8, 0, 1)
        env = np.sin(a * np.pi / 2) ** 2
        env = env * np.where(t > dur, np.exp(-(t - dur) / 0.8), 1.0)
        chans = []
        for side, cents in ((0, -7), (1, 7)):
            y = np.zeros_like(t)
            for det in (cents, cents * 0.3):
                ff = f * 2 ** (det / 1200)
                ph0 = rng.uniform(0, 2 * np.pi)
                for h, amp in ((1, 1.0), (2, 0.32), (3, 0.13), (4, 0.05)):
                    y += amp * np.sin(2 * np.pi * ff * h * t + ph0 * h)
            lfo = 1 + 0.08 * np.sin(2 * np.pi * 0.13 * t + side * 1.3)
            chans.append(y * env * lfo)
        return np.stack(chans, 1)

    def bass_voice(f, dur):
        t = tl(dur + 1.0)
        env = np.minimum(1, t / 0.06) * (0.6 + 0.4 * np.exp(-t / 0.5))
        env = env * np.where(t > dur, np.exp(-(t - dur) / 0.3), 1.0)
        y = np.sin(2 * np.pi * f * t) + 0.35 * np.sin(4 * np.pi * f * t) + 0.12 * np.sin(6 * np.pi * f * t)
        return y * env

    walk = 4
    for ci, (bass, pad) in enumerate(chords):
        t0 = ci * bpc * bar
        dur = bpc * bar
        for n in pad:
            add(0.085 * pad_voice(midi(n), dur), t0)
        add(0.2 * bass_voice(midi(bass), dur), t0)

        tones = sorted({p + 12 for p in pad} | {p + 24 for p in pad})
        tones = [x for x in tones if 64 <= x <= 88]
        for b in range(bpc):
            for step in range(8):
                tt = t0 + b * bar + step * beat / 2
                prob = 0.6 if step % 2 == 0 else 0.28
                if step == 0:
                    prob = 0.95
                if rng.random() < prob:
                    walk = int(np.clip(walk + rng.choice([-2, -1, -1, 0, 1, 1, 2]), 0, len(tones) - 1))
                    vel = (0.55 + 0.35 * rng.random()) * (0.75 if step % 2 else 1.0)
                    sig = epiano(midi(tones[walk]), 2.4, vel)
                    add(0.15 * pan(sig, rng.uniform(-0.5, 0.5)), tt + rng.uniform(0, 0.012))
        add(0.05 * pan(bell(midi(pad[-1] + 24), 3.0, 1.0, ratio=3.5, index=1.0, tau=1.2),
                       rng.uniform(-0.7, 0.7)), t0 + bar + 2 * beat)

    # Bucle perfecto: las colas que exceden el final se suman al principio.
    buf[:extra] += buf[n_total:]
    dry = buf[:n_total]

    # Reverberación circular (la cola también da la vuelta al bucle).
    ir = make_ir(3.0, 2.6, seed=9, lp=5500)
    out = np.zeros_like(dry)
    for ch in range(2):
        h = np.zeros(n_total)
        h[:len(ir)] = ir[:, ch]
        wet = np.fft.irfft(np.fft.rfft(dry[:, ch]) * np.fft.rfft(h), n_total)
        out[:, ch] = 0.8 * dry[:, ch] + 0.5 * wet
    for ch in range(2):
        out[:, ch] = spectral_filter(out[:, ch], lo=40, hi=9000)
    out = np.tanh(out / np.max(np.abs(out)) * 1.2) / np.tanh(1.2) * 0.85
    path = os.path.join(OUT, "music.ogg")
    data = out.astype(np.float32)
    with sf.SoundFile(path, "w", SR, 2, format="OGG", subtype="VORBIS") as f:
        for i in range(0, len(data), 8192):
            f.write(data[i:i + 8192])
    print(f"  {'music':9s} {n_total / SR:5.2f}s  {os.path.getsize(path) / 1024:6.1f} KB (bucle)")


def sfx_gameover():
    events = []
    # Frase descendente en Do menor (Sol - Mib - Do - Sol grave), cada vez más lenta.
    phrase = [(0.00, 67, 1.0), (0.20, 63, 0.9), (0.42, 60, 0.85), (0.70, 55, 0.95)]
    for start, n, vel in phrase:
        m = epiano(midi(n), 2.0, vel) + 0.5 * marimba(midi(n - 12), 2.0, vel)
        events.append((start, pan(m, 0.3 - start * 0.5)))
    # Golpe grave y pad oscuro de Do menor
    ph, t = sweep_phase(110, 42, 0.9)
    events.append((0.70, 0.8 * np.sin(ph) * exp_env(t, 0.35, 0.004)))
    for n in [36, 43, 48, 51, 55]:
        events.append((0.72, 0.16 * pad_note(midi(n), 2.6, attack=0.15, tau=1.0)))
    save("gameover", reverb(mix(events), 0.38, 2.0), 0.85)


if __name__ == "__main__":
    print("Generando audio en", OUT)
    sfx_tap()
    sfx_button()
    sfx_note()
    sfx_place()
    sfx_error()
    sfx_erase()
    sfx_undo()
    sfx_hint()
    sfx_complete()
    sfx_win()
    sfx_newgame()
    music()
    sfx_gameover()
