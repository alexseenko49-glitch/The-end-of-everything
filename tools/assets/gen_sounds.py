"""Original sound effects, synthesised with numpy (mono, 44.1 kHz) and encoded to OGG Vorbis via ffmpeg.
Also writes sounds.json. Deterministic (fixed seeds)."""
import json
import os
import subprocess
import tempfile
import wave
import numpy as np
from pixlib import ASSETS

SR = 44100
NS = "the_end_of_everything"
SOUNDS = os.path.join(ASSETS, "sounds")


# ---------------------------------------------------------------- dsp helpers
def t_axis(dur):
    return np.arange(int(dur * SR)) / SR


def noise(dur, seed):
    return np.random.default_rng(seed).standard_normal(int(dur * SR))


def band(x, lo=None, hi=None, slope=1.5):
    """Zero-phase FFT filter with soft (butterworth-like) edges."""
    n = len(x)
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(n, 1 / SR)
    g = np.ones_like(f)
    if hi is not None:
        g *= 1 / np.sqrt(1 + (f / hi) ** (2 * slope * 2))
    if lo is not None:
        g *= 1 / np.sqrt(1 + (lo / np.maximum(f, 1e-3)) ** (2 * slope * 2))
    return np.fft.irfft(X * g, n)


def sweep_filter(x, f0, f1, q=4.0, blocks=64, seed=None):
    """Time-varying band-pass: process in overlapping blocks with a moving centre frequency."""
    n = len(x)
    out = np.zeros(n)
    win_len = max(256, n // blocks * 2)
    hop = win_len // 2
    w = np.hanning(win_len)
    centres = np.geomspace(f0, f1, max(2, (n - win_len) // hop + 2)) if np.isscalar(f0) else None
    i = 0
    k = 0
    while i < n:
        seg = x[i:i + win_len]
        if len(seg) < win_len:
            seg = np.pad(seg, (0, win_len - len(seg)))
        c = centres[min(k, len(centres) - 1)]
        y = band(seg * w, c / (1 + 1 / q), c * (1 + 1 / q), slope=2.5)
        end = min(n, i + win_len)
        out[i:end] += y[:end - i]
        i += hop
        k += 1
    return out


def env(dur, a, d, s_level=1.0, r=None, curve=2.0):
    """Attack / decay-to-sustain / release envelope over `dur` seconds."""
    t = t_axis(dur)
    e = np.ones_like(t) * s_level
    e[t < a] = (t[t < a] / a) ** (1 / curve) if a > 0 else 1
    dm = (t >= a) & (t < a + d)
    e[dm] = 1 - (1 - s_level) * ((t[dm] - a) / d) ** (1 / curve)
    if r:
        rm = t > dur - r
        e[rm] *= ((dur - t[rm]) / r) ** curve
    return e


def expdecay(dur, tau):
    return np.exp(-t_axis(dur) / tau)


def sine_sweep(dur, f0, f1, curve="exp", phase=0.0):
    t = t_axis(dur)
    if curve == "exp":
        f = f0 * (f1 / f0) ** (t / dur)
    else:
        f = f0 + (f1 - f0) * t / dur
    return np.sin(2 * np.pi * np.cumsum(f) / SR + phase)


def fm(t, fc, fm_, idx):
    return np.sin(2 * np.pi * fc * t + idx * np.sin(2 * np.pi * fm_ * t))


def reverb(x, decay=1.5, mix=0.3, seed=7, pre=0.02):
    n_ir = int(decay * SR)
    rng = np.random.default_rng(seed)
    ir = rng.standard_normal(n_ir) * np.exp(-np.arange(n_ir) / SR / (decay / 6.9))
    ir = band(ir, 120, 7000)
    ir = np.concatenate([np.zeros(int(pre * SR)), ir])
    ir /= np.sqrt(np.sum(ir ** 2))
    n = len(x) + len(ir)
    y = np.fft.irfft(np.fft.rfft(x, n) * np.fft.rfft(ir, n), n)[:len(x)]
    return x * (1 - mix) + y * mix


def drive(x, amt):
    return np.tanh(x * amt) / np.tanh(amt)


def crush(x, hold):
    """Sample-and-hold decimation for crunch."""
    idx = (np.arange(len(x)) // hold) * hold
    return x[idx]


def fade(x, fin=0.005, fout=0.02):
    x = x.copy()
    a = int(fin * SR)
    b = int(fout * SR)
    if a:
        x[:a] *= np.linspace(0, 1, a)
    if b:
        x[-b:] *= np.linspace(1, 0, b)
    return x


def norm(x, peak=0.89):
    m = np.max(np.abs(x))
    return x / m * peak if m > 0 else x


def mix(*parts):
    n = max(len(p) for p in parts)
    out = np.zeros(n)
    for p in parts:
        out[:len(p)] += p
    return out


def pad_to(x, dur):
    n = int(dur * SR)
    return np.pad(x, (0, max(0, n - len(x))))[:n]


def delay(x, sec):
    return np.concatenate([np.zeros(int(sec * SR)), x])


def bell(freq, dur, tau=0.6, seed=0):
    t = t_axis(dur)
    parts = [(1, 1.0, 1.0), (2.76, 0.45, 0.6), (5.40, 0.25, 0.35), (8.93, 0.12, 0.2)]
    y = np.zeros_like(t)
    for ratio, amp, tm in parts:
        y += amp * np.sin(2 * np.pi * freq * ratio * t) * np.exp(-t / (tau * tm))
    return y * env(dur, 0.002, 0.01)


def choir_voice(freq, dur, seed, vowel=(700, 1150, 2800), vib=5.2, depth=0.006):
    """Additive 'aah' voice: harmonics shaped by formant peaks, with vibrato & jitter."""
    rng = np.random.default_rng(seed)
    t = t_axis(dur)
    vibr = 1 + depth * np.sin(2 * np.pi * (vib + rng.normal(0, 0.3)) * t + rng.random() * 6) \
        + 0.002 * band(rng.standard_normal(len(t)), None, 6) * 30
    phase = 2 * np.pi * np.cumsum(freq * vibr) / SR
    y = np.zeros_like(t)
    for h in range(1, 24):
        fh = freq * h
        if fh > 9000:
            break
        g = sum(np.exp(-((fh - fmnt) / (90 + fmnt * 0.08)) ** 2) * w
                for fmnt, w in zip(vowel, (1.0, 0.6, 0.25)))
        g += 0.15 / h
        y += g * np.sin(h * phase + rng.random() * 6)
    breath = band(rng.standard_normal(len(t)), vowel[0] * 0.8, vowel[1] * 1.3) * 0.08
    return y + breath


def chord_choir(freqs, dur, seed, voices=3, vowel=(700, 1150, 2800)):
    y = np.zeros(int(dur * SR))
    k = 0
    for f in freqs:
        for v in range(voices):
            det = 1 + (v - (voices - 1) / 2) * 0.004
            y += choir_voice(f * det, dur, seed + k, vowel=vowel)
            k += 1
    return y


# ---------------------------------------------------------------- output
def write_ogg(x, rel):
    x = fade(norm(x))
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    out = os.path.join(SOUNDS, rel + ".ogg")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with tempfile.TemporaryDirectory() as td:
        wav = os.path.join(td, "x.wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4",
                        "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", out], check=True)
    return out


# ---------------------------------------------------------------- sound designs
def black_hole_hum():
    dur = 6.0  # every partial completes an integer number of cycles in 6 s -> seamless loop
    t = t_axis(dur)
    lfo = 0.75 + 0.25 * np.sin(2 * np.pi * t / dur * 1)
    y = (np.sin(2 * np.pi * 38 * t) * 1.0 + np.sin(2 * np.pi * 57 * t) * 0.45 * lfo
         + np.sin(2 * np.pi * 76.5 * t) * 0.25 * (1.5 - lfo) + np.sin(2 * np.pi * 19 * t) * 0.4)
    y = drive(y * 0.6, 1.6)
    # loopable filtered rumble noise (circular FFT filtering is inherently periodic)
    nz = band(noise(dur, 11), 20, 140) * 2.2
    nz *= 0.8 + 0.2 * np.sin(2 * np.pi * 2 * t / dur)
    shimmer = band(noise(dur, 12), 900, 1600) * 0.06 * (0.5 + 0.5 * np.sin(2 * np.pi * 3 * t / dur))
    out = y + nz + shimmer
    out = norm(out)
    write_loop(out, "black_hole/hum")


def write_loop(x, rel):
    # no fades: the buffer is periodic; only a micro crossfade of 2 ms to kill FFT edge ringing
    pcm = norm(x)
    n = int(0.002 * SR)
    pcm[:n] = pcm[:n] * np.linspace(0, 1, n) + pcm[-n:] * np.linspace(1, 0, n)
    pcm = pcm[:-n]
    out = os.path.join(SOUNDS, rel + ".ogg")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with tempfile.TemporaryDirectory() as td:
        wav = os.path.join(td, "x.wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes((np.clip(pcm, -1, 1) * 32767).astype(np.int16).tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4",
                        "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", out], check=True)


def black_hole_roar():
    dur = 3.2
    t = t_axis(dur)
    f = 62 * (0.55 + 0.45 * np.exp(-t / 1.2))
    ph = 2 * np.pi * np.cumsum(f) / SR
    saw = sum(np.sin(h * ph) / h for h in range(1, 14))
    saw2 = sum(np.sin(h * ph * 1.013 + 1) / h for h in range(1, 14))
    growl = 0.6 + 0.4 * np.sin(2 * np.pi * 27 * t)
    body = drive((saw + saw2) * growl, 3.0)
    roarn = sweep_filter(noise(dur, 21), 1800, 220, q=1.5) * 3
    sub = np.sin(2 * np.pi * np.cumsum(38 * (1 - 0.4 * t / dur)) / SR) * 1.2
    e = env(dur, 0.12, 0.6, 0.55, r=1.4)
    y = (body * 0.5 + roarn * 0.6 + sub) * e
    y = reverb(drive(y, 2.0), 2.2, 0.35, seed=22)
    write_ogg(y, "black_hole/roar")


def black_hole_consume(i):
    dur = [0.75, 0.9, 0.65][i]
    t = t_axis(dur)
    rng_seed = 30 + i
    # inward suck: noise band sweeping up then collapsing down
    nz = sweep_filter(noise(dur, rng_seed), 300 + 150 * i, 2400 - 300 * i, q=2.0)
    nz *= env(dur, dur * 0.7, dur * 0.3, 0.0, curve=1.3)
    tone = sine_sweep(dur, 420 + 60 * i, 38) * env(dur, 0.02, dur * 0.9, 0.0)
    crunch = crush(drive(band(noise(dur, rng_seed + 9), 200, 3000) * 3, 4), 7 + 3 * i)
    crunch *= np.exp(-((t - dur * 0.72) / 0.05) ** 2) * 0.9
    thump = sine_sweep(0.25, 110, 35) * expdecay(0.25, 0.06)
    y = mix(nz * 1.6, tone * 0.6, crunch, delay(thump * 1.4, dur * 0.7))
    y = reverb(y, 0.8, 0.2, seed=33 + i)
    write_ogg(y, f"black_hole/consume{i + 1}")


def black_hole_hit():
    dur = 0.6
    t = t_axis(dur)
    click = band(noise(dur, 41), 1500, 9000) * expdecay(dur, 0.012)
    body = sine_sweep(dur, 160, 45) * expdecay(dur, 0.12)
    zap = fm(t, 820, 63, 6 * np.exp(-t / 0.05)) * expdecay(dur, 0.08)
    y = drive(click * 1.4 + body * 1.2 + zap * 0.5, 3.5)
    y = reverb(y, 0.9, 0.25, seed=42)
    write_ogg(y, "black_hole/hit")


def black_hole_spawn():
    dur = 3.4
    t = t_axis(dur)
    tear = sweep_filter(noise(dur, 51), 150, 5000, q=3.0) * env(dur, 2.2, 0.3, 0.0, curve=1.0) * 2
    rng = np.random.default_rng(52)
    crackle = np.zeros(len(t))
    for _ in range(140):
        p = int(rng.beta(3, 1.5) * (len(t) - 2000))
        ln = rng.integers(40, 400)
        crackle[p:p + ln] += rng.standard_normal(ln) * np.exp(-np.arange(ln) / (ln / 4)) * rng.uniform(0.3, 1)
    crackle = band(crackle, 1200, None)
    dis = (np.sin(2 * np.pi * 233 * t) + np.sin(2 * np.pi * 247 * t) + 0.5 * np.sin(2 * np.pi * 116 * t)) \
        * env(dur, 2.3, 0.4, 0.0, curve=0.8) * 0.4
    boom_t = 2.35
    boom = sine_sweep(1.0, 90, 28) * expdecay(1.0, 0.35) * 2.2
    boomn = band(noise(1.0, 53), 20, 300) * expdecay(1.0, 0.25) * 2
    y = mix(tear, crackle * 0.8, dis, delay(boom + boomn, boom_t))
    y = reverb(drive(y, 1.5), 2.5, 0.35, seed=54)
    write_ogg(y, "black_hole/spawn")


def small_bh_ambient():
    dur = 2.6
    t = t_axis(dur)
    hum = fm(t, 92, 3.1, 2.5) * 0.7 + np.sin(2 * np.pi * 46 * t) * 0.6
    warble = band(noise(dur, 61), 300, 900) * (0.5 + 0.5 * np.sin(2 * np.pi * 6 * t)) * 0.8
    rng = np.random.default_rng(62)
    crk = np.zeros(len(t))
    for _ in range(25):
        p = rng.integers(0, len(t) - 600)
        crk[p:p + 300] += rng.standard_normal(300) * np.exp(-np.arange(300) / 60)
    crk = band(crk, 2000, None) * 0.6
    y = (hum + warble + crk) * env(dur, 0.4, 0.2, 1.0, r=0.7)
    y = reverb(y, 1.0, 0.25, seed=63)
    write_ogg(y, "small_black_hole/ambient")


def small_bh_hurt():
    dur = 0.45
    t = t_axis(dur)
    chirp = sine_sweep(dur, 640, 140) * expdecay(dur, 0.15)
    nz = band(noise(dur, 71), 500, 4000) * expdecay(dur, 0.05)
    y = drive(chirp * 1.2 + nz * 0.8 + fm(t, 300, 47, 3) * expdecay(dur, 0.08) * 0.5, 3)
    write_ogg(reverb(y, 0.6, 0.2, seed=72), "small_black_hole/hurt")


def small_bh_death():
    dur = 1.6
    t = t_axis(dur)
    pop = sine_sweep(0.2, 260, 60) * expdecay(0.2, 0.04) * 1.5
    click = band(noise(0.05, 81), 2000, None) * expdecay(0.05, 0.005)
    rng = np.random.default_rng(82)
    sh = np.zeros(len(t))
    for _ in range(18):
        f = rng.uniform(1800, 5200)
        st = rng.uniform(0.03, 0.6)
        p = int(st * SR)
        seg = np.arange(len(sh) - p) / SR
        sh[p:] += np.sin(2 * np.pi * f * seg) * np.exp(-seg / rng.uniform(0.1, 0.4)) * rng.uniform(0.2, 0.5)
    y = mix(pop, click, sh * 0.5)
    write_ogg(reverb(y, 1.4, 0.35, seed=83), "small_black_hole/death")


def white_hole_ambient(i):
    dur = 4.2
    chords = [[220.0, 277.18, 329.63, 440.0, 493.88], [196.0, 246.94, 293.66, 392.0, 440.0]]
    y = chord_choir(chords[i], dur, 100 + i * 50, voices=2, vowel=[(700, 1150, 2800), (450, 800, 2830)][i])
    t = t_axis(dur)
    rng = np.random.default_rng(90 + i)
    sh = np.zeros(len(t))
    for _ in range(14):
        st = rng.uniform(0, dur - 0.8)
        f = rng.choice(chords[i]) * rng.choice([4, 8])
        b = bell(f, 0.8, tau=0.4)
        sh[int(st * SR):int(st * SR) + len(b)] += b * rng.uniform(0.05, 0.15)
    y = norm(y) + sh
    y *= env(dur, 1.0, 0.1, 1.0, r=1.4, curve=1.5)
    write_ogg(reverb(y, 2.5, 0.45, seed=95 + i), f"white_hole/ambient{i + 1}")


def white_hole_tame():
    dur = 1.8
    notes = [523.25, 659.25, 783.99, 1046.5]
    y = np.zeros(int(dur * SR))
    for k, f in enumerate(notes):
        b = bell(f, dur - k * 0.11, tau=0.5)
        y[int(k * 0.11 * SR):] += b * (0.7 + 0.1 * k)
    t = t_axis(dur)
    pad = chord_choir([523.25, 783.99], dur, 120, voices=1) * env(dur, 0.4, 0.2, 0.8, r=0.8) * 0.15
    write_ogg(reverb(y + pad, 1.8, 0.4, seed=121), "white_hole/tame")


def white_hole_evolve():
    dur = 3.4
    freqs = [146.83, 220.0, 293.66, 369.99, 440.0, 587.33]
    y = chord_choir(freqs, dur, 130, voices=2, vowel=(800, 1200, 2900))
    y = norm(y) * env(dur, 2.2, 0.3, 0.9, r=0.8, curve=0.8)
    bright = sweep_filter(noise(dur, 131), 1000, 9000, q=2) * env(dur, 2.4, 0.2, 0.2, r=0.8, curve=0.6) * 0.4
    bells = mix(*[delay(bell(f * 2, 1.0, 0.5) * 0.25, 2.2 + k * 0.06) for k, f in enumerate(freqs[2:])])
    write_ogg(reverb(mix(y, bright, bells), 2.5, 0.4, seed=132), "white_hole/evolve")


def white_hole_eject():
    dur = 1.1
    t = t_axis(dur)
    w = sweep_filter(noise(dur, 141), 300, 4000, q=1.6) * env(dur, 0.35, 0.75, 0.0, curve=1.2) * 2
    tone = sine_sweep(dur, 300, 900) * env(dur, 0.3, 0.8, 0.0) * 0.2
    write_ogg(reverb(w + tone, 0.8, 0.2, seed=142), "white_hole/eject")


def seal_break():
    dur = 2.8
    t = t_axis(dur)
    rng = np.random.default_rng(151)
    cr = np.zeros(len(t))
    for k in range(9):
        st = 0.02 + k * 0.035 + rng.uniform(0, 0.02)
        ln = int(rng.uniform(0.02, 0.08) * SR)
        p = int(st * SR)
        cr[p:p + ln] += rng.standard_normal(ln) * np.exp(-np.arange(ln) / (ln / 5)) * rng.uniform(0.5, 1)
    crack = band(cr, 900, 9000) * 1.2 + band(cr, 150, 900) * 0.8
    boom = sine_sweep(2.2, 70, 26) * expdecay(2.2, 0.6) * 2.0
    boomn = band(noise(2.2, 152), 20, 180) * expdecay(2.2, 0.5) * 2
    rub = np.zeros(len(t))
    for _ in range(60):
        p = int(rng.uniform(0.3, 2.0) * SR)
        ln = rng.integers(100, 900)
        rub[p:p + ln] += rng.standard_normal(ln) * np.exp(-np.arange(ln) / (ln / 4)) * rng.uniform(0.05, 0.25)
    rub = band(rub, 300, 4000) * np.exp(-t / 1.0)
    y = mix(crack, delay(drive(boom + boomn, 1.8), 0.25), rub)
    write_ogg(reverb(y, 2.4, 0.35, seed=153), "seal/break")


def anomaly_whisper(i):
    dur = 2.6
    t = t_axis(dur)
    rng = np.random.default_rng(160 + i)
    src = noise(dur, 161 + i)
    # syllable envelope: irregular 3-6 Hz bursts
    syl = np.zeros(len(t))
    pos = 0.15
    while pos < dur - 0.3:
        ln = rng.uniform(0.12, 0.3)
        c = (t - pos - ln / 2) / (ln / 2)
        syl += np.clip(1 - c ** 2, 0, 1) ** 1.5 * rng.uniform(0.4, 1.0)
        pos += ln + rng.uniform(0.03, 0.15)
    # moving vowel formants (breathy, unvoiced)
    f1 = sweep_filter(src, [500, 800][i], [900, 450][i], q=5) * 1.5
    f2 = sweep_filter(noise(dur, 170 + i), [1400, 2200][i], [2400, 1200][i], q=6)
    sib = band(noise(dur, 175 + i), 4500, 9000) * 0.5 * np.clip((syl - 0.7) / 0.3, 0, 1)
    y = (f1 + f2) * syl + sib * syl
    # eerie reversed tail swell
    y = reverb(y, 2.0, 0.5, seed=180 + i)
    y = y * env(dur, 0.2, 0.1, 1, r=0.5)
    write_ogg(y, f"anomaly/whisper{i + 1}")


def anomaly_rumble():
    dur = 4.2
    t = t_axis(dur)
    low = band(noise(dur, 191), 18, 130) * 3
    am = 0.6 + 0.4 * band(noise(dur, 192), None, 3) * 25
    sub = np.sin(2 * np.pi * 31 * t) * 0.5 * (0.5 + 0.5 * np.sin(2 * np.pi * 0.4 * t))
    rattle = band(noise(dur, 193), 300, 1400) * 0.12 * (np.abs(band(noise(dur, 194), None, 8)) * 30)
    y = drive((low * am + sub + rattle), 1.4) * env(dur, 0.9, 0.5, 0.9, r=1.6, curve=1.2)
    write_ogg(reverb(y, 1.5, 0.2, seed=195), "anomaly/rumble")


def countdown_pulse():
    dur = 0.9

    def kick(amp):
        d = 0.35
        return (sine_sweep(d, 95, 38) * expdecay(d, 0.09) + band(noise(d, 201), 30, 200) * expdecay(d, 0.04) * 0.6) * amp

    y = mix(kick(1.0), delay(kick(0.7), 0.24))
    y = band(y, None, 400)
    write_ogg(reverb(y, 0.7, 0.15, seed=202), "countdown/pulse")


def bow_charge():
    dur = 1.6
    t = t_axis(dur)
    f = 110 * (4 ** (t / dur))
    ph = 2 * np.pi * np.cumsum(f) / SR
    tone = sum(np.sin(h * ph) / h for h in range(1, 8)) * 0.5
    tone = band(tone, None, 2500)
    trem = 0.75 + 0.25 * np.sin(2 * np.pi * (6 + 14 * t / dur) * t)
    sh = sweep_filter(noise(dur, 211), 1500, 7000, q=4) * 0.35
    y = (tone * trem + sh) * env(dur, 1.3, 0.2, 1.0, r=0.15, curve=0.7)
    write_ogg(reverb(y, 0.8, 0.2, seed=212), "bow/charge")


def bow_shoot():
    dur = 0.55
    t = t_axis(dur)
    z = sine_sweep(dur, 2600, 280) * expdecay(dur, 0.09)
    z2 = fm(t, 1400, 230, 4 * np.exp(-t / 0.04)) * expdecay(dur, 0.05) * 0.5
    clk = band(noise(dur, 221), 3000, None) * expdecay(dur, 0.01) * 0.8
    sp = mix(*[delay(bell(f, 0.4, 0.15) * 0.15, 0.02 + k * 0.03) for k, f in enumerate([2093, 2637, 3136])])
    write_ogg(reverb(mix(z + z2 + clk, sp), 0.9, 0.25, seed=222), "bow/shoot")


def cosmic_rebirth():
    dur = 5.2
    t = t_axis(dur)
    freqs = [73.42, 146.83, 220.0, 293.66, 369.99, 440.0, 587.33, 739.99]
    ch = chord_choir(freqs, dur, 300, voices=2, vowel=(750, 1180, 2900))
    ch = norm(ch) * env(dur, 3.0, 0.4, 0.85, r=1.6, curve=0.7)
    sub = sine_sweep(2.5, 60, 30) * expdecay(2.5, 0.8) * 0.9
    sizzle = band(noise(dur, 301), 5000, None) * env(dur, 3.1, 0.6, 0.3, r=1.4, curve=0.5) * 0.35
    swell = sweep_filter(noise(dur, 302), 200, 6000, q=1.5) * env(dur, 3.0, 0.3, 0.0, curve=0.6) * 0.6
    rng = np.random.default_rng(303)
    bells = np.zeros(len(t))
    for _ in range(24):
        st = rng.uniform(2.8, 4.3)
        b = bell(rng.choice(freqs[4:]) * rng.choice([2, 4]), 1.0, 0.5)
        p = int(st * SR)
        bells[p:p + len(b)] += b[:len(bells) - p] * rng.uniform(0.05, 0.12)
    y = mix(ch, sub, sizzle, swell, bells)
    write_ogg(reverb(y, 3.0, 0.45, seed=304), "event/cosmic_rebirth")


def cosmic_event():
    dur = 3.0
    t = t_axis(dur)
    sel = (np.floor(t / 0.375) % 2)
    f = np.where(sel == 0, 466.16, 440.0) * (1 + 0.01 * np.sin(2 * np.pi * 5 * t))
    ph = 2 * np.pi * np.cumsum(f) / SR
    tone = np.sin(ph) + 0.4 * np.sin(3 * ph) + 0.2 * np.sin(5 * ph)
    ring = tone * (0.6 + 0.4 * np.sin(2 * np.pi * 33 * t))
    slide = np.sin(2 * np.pi * np.cumsum(220 * (1 + 0.06 * np.sin(2 * np.pi * 0.7 * t))) / SR) * 0.35
    g = np.clip(np.sin(np.pi * ((t % 0.375) / 0.375)) * 1.6, 0, 1)
    y = (ring * g * 0.6 + slide) * env(dur, 0.05, 0.1, 1.0, r=0.6)
    write_ogg(reverb(y, 1.8, 0.35, seed=311), "event/cosmic_event")


# ---------------------------------------------------------------- sounds.json
SOUND_MAP = {
    "black_hole.hum": ["black_hole/hum"],
    "black_hole.roar": ["black_hole/roar"],
    "black_hole.consume": ["black_hole/consume1", "black_hole/consume2", "black_hole/consume3"],
    "black_hole.hit": ["black_hole/hit"],
    "black_hole.spawn": ["black_hole/spawn"],
    "small_black_hole.ambient": ["small_black_hole/ambient"],
    "small_black_hole.hurt": ["small_black_hole/hurt"],
    "small_black_hole.death": ["small_black_hole/death"],
    "white_hole.ambient": ["white_hole/ambient1", "white_hole/ambient2"],
    "white_hole.tame": ["white_hole/tame"],
    "white_hole.evolve": ["white_hole/evolve"],
    "white_hole.eject": ["white_hole/eject"],
    "seal.break": ["seal/break"],
    "anomaly.whisper": ["anomaly/whisper1", "anomaly/whisper2"],
    "anomaly.rumble": ["anomaly/rumble"],
    "countdown.pulse": ["countdown/pulse"],
    "bow.charge": ["bow/charge"],
    "bow.shoot": ["bow/shoot"],
    "cosmic_rebirth": ["event/cosmic_rebirth"],
    "cosmic_event": ["event/cosmic_event"],
}


def write_sounds_json():
    data = {}
    for key, files in SOUND_MAP.items():
        data[key] = {
            "sounds": [{"name": f"{NS}:{f}", "stream": False} for f in files],
            "subtitle": f"subtitles.{NS}.{key}",
        }
    with open(os.path.join(ASSETS, "sounds.json"), "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def build():
    black_hole_hum()
    black_hole_roar()
    for i in range(3):
        black_hole_consume(i)
    black_hole_hit()
    black_hole_spawn()
    small_bh_ambient()
    small_bh_hurt()
    small_bh_death()
    for i in range(2):
        white_hole_ambient(i)
    white_hole_tame()
    white_hole_evolve()
    white_hole_eject()
    seal_break()
    for i in range(2):
        anomaly_whisper(i)
    anomaly_rumble()
    countdown_pulse()
    bow_charge()
    bow_shoot()
    cosmic_rebirth()
    cosmic_event()
    write_sounds_json()


if __name__ == "__main__":
    build()
