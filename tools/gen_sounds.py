"""Synthesises all sounds of the mod (NumPy + ffmpeg with libvorbis) and writes sounds.json.

  python3 tools/gen_sounds.py [name ...]      without names: everything

Not part of gen_assets.py: the .ogg files are committed, so ffmpeg is only needed to change a sound.
Everything is mono (positional) and normalised to a similar loudness.
"""
import json, os, subprocess, sys
import numpy as np

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'highcraft')
RATE = 44100


# ---------------------------------------------------------------- building blocks
def secs(s): return np.arange(int(s * RATE)) / RATE
def noise(rng, n): return rng.standard_normal(n)


def band(x, lo, hi, soft=0.35):
    """Band-pass with soft edges (in octaves), done in the frequency domain."""
    f = np.fft.rfftfreq(len(x), 1 / RATE) + 1e-9
    g = 1 / (1 + (lo / f) ** (2 / soft)) / (1 + (f / hi) ** (2 / soft))
    return np.fft.irfft(np.fft.rfft(x) * g, len(x))


def tone(t, hz, parts=(1,), decay=None):
    """Sine with harmonics (1/k loud); hz may be a curve."""
    ph = 2 * np.pi * np.cumsum(np.broadcast_to(np.asarray(hz, float), t.shape)) / RATE
    x = sum(np.sin(k * ph) / k for k in parts)
    return x * np.exp(-t / decay) if decay else x


def env(t, attack, release):
    return np.clip(np.minimum(t / attack, (t[-1] - t) / release), 0, 1)


def curve(t, *points):
    """Envelope through (second, value) points."""
    return np.interp(t, [p[0] for p in points], [p[1] for p in points])


def place(out, clip, at, gain=1.0):
    i = int(at * RATE)
    m = min(len(clip), len(out) - i)
    if m > 0: out[i:i + m] += clip[:m] * gain


def bubble(rng, lo=280, hi=760, size=None):
    """One rising air bubble."""
    t = secs(size or rng.uniform(0.03, 0.075))
    f = rng.uniform(lo, hi)
    return np.sin(2 * np.pi * np.cumsum(f * (1 + 1.1 * (t / t[-1]) ** 2)) / RATE) * np.exp(-t / (t[-1] * 0.35)) * np.minimum(1, t / 0.002)


def bubbles(rng, length, rate, lo=280, hi=760):
    out, at = np.zeros(int(length * RATE)), 0.02
    while at < length - 0.08:
        place(out, bubble(rng, lo, hi), at, rng.uniform(0.4, 1))
        at += rng.exponential(1 / rate)
    return out


def rms(x, level): return x / (np.sqrt(np.mean(x ** 2)) + 1e-12) * level


def finish(x, level=0.14, fade=0.02):
    """Loudness, soft limiter, short fades against clicks."""
    x = np.tanh(rms(x - x.mean(), level) * 1.15) / 1.15
    n = int(fade * RATE)
    w = np.linspace(0, 1, n)
    x[:n] *= w; x[-n:] *= w[::-1]
    return x


# ---------------------------------------------------------------- consuming
def lighter(rng):
    t = secs(0.75)
    x = np.zeros_like(t)
    for at, g in ((0.03, 0.8), (0.16, 1.0)):                               # flint wheel
        c = secs(0.07)
        place(x, band(noise(rng, len(c)), 2500, 9000) * np.exp(-c / 0.018) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 190 * c))), at, g * 2.4)
    f = secs(0.5)
    place(x, band(noise(rng, len(f)), 300, 1800) * curve(f, (0, 0), (0.03, 1), (0.15, 0.45), (0.5, 0)), 0.22, 1.1)
    return finish(x, 0.10)


def inhale(rng):
    t = secs(1.25)
    x = band(noise(rng, len(t)), 700, 3200) * curve(t, (0, 0), (0.25, 0.7), (0.95, 1), (1.2, 0), (1.25, 0))
    for _ in range(26):                                                    # glowing tobacco
        c = secs(0.006)
        place(x, noise(rng, len(c)) * np.exp(-c / 0.0015), rng.uniform(0.2, 1.1), rng.uniform(0.6, 2.2))
    return finish(x, 0.075, 0.04)


def exhale(rng):
    t = secs(1.4)
    x = band(noise(rng, len(t)), 250, 1500) * curve(t, (0, 0), (0.12, 1), (0.5, 0.7), (1.4, 0))
    x += 0.35 * band(noise(rng, len(t)), 1500, 4500) * curve(t, (0, 0), (0.1, 1), (0.7, 0.2), (1.4, 0))
    return finish(x, 0.085, 0.05)


def bong(rng):
    t = secs(2.3)
    x = bubbles(rng, 2.3, 34, 150, 420) * curve(t, (0, 0.2), (0.25, 1), (1.7, 1), (2.1, 0.2), (2.3, 0))
    x += 0.5 * band(noise(rng, len(t)), 180, 900) * (0.6 + 0.4 * np.sin(2 * np.pi * 17 * t)) * curve(t, (0, 0), (0.3, 0.7), (1.7, 0.8), (2.0, 0), (2.3, 0)) * 0.35
    return finish(x, 0.15, 0.03)


def cough(rng):
    x = np.zeros(int(1.25 * RATE))
    for at, g, d in ((0.02, 1.0, 0.26), (0.42, 0.85, 0.24), (0.78, 0.6, 0.3)):
        c = secs(d)
        voice = tone(c, 150 - 40 * c / d + 14 * np.sin(2 * np.pi * 31 * c), (1, 2, 3, 4, 5, 6, 7))
        burst = band(noise(rng, len(c)), 500, 2600) * 1.5 + band(voice, 300, 1300) * 0.9
        place(x, burst * curve(c, (0, 0), (0.012, 1), (0.07, 0.55), (d, 0)), at, g)
    return finish(x, 0.13)


def snort(rng):
    t = secs(0.75)
    x = band(noise(rng, len(t)), 900, 5200) * curve(t, (0, 0), (0.1, 0.5), (0.45, 1), (0.6, 0.15), (0.75, 0))
    x *= 0.75 + 0.25 * np.sin(2 * np.pi * (24 + 20 * t) * t)
    return finish(x, 0.10)


def syringe(rng):
    t = secs(0.7)
    x = np.zeros_like(t)
    c = secs(0.03)
    place(x, tone(c, 2100, (1, 2), 0.006) + noise(rng, len(c)) * np.exp(-c / 0.004), 0.02, 0.7)
    x += band(noise(rng, len(t)), 2600, 8000) * curve(t, (0, 0), (0.1, 0), (0.16, 0.5), (0.5, 0.35), (0.6, 0), (0.7, 0)) * 0.5
    place(x, tone(c, 900, (1, 2, 3), 0.008), 0.58, 0.6)
    return finish(x, 0.07)


def heartbeat(rng):
    x = np.zeros(int(0.62 * RATE))
    for at, f, g in ((0.02, 58, 1.0), (0.24, 72, 0.7)):
        c = secs(0.22)
        place(x, tone(c, f * (1 + 0.9 * np.exp(-c / 0.02)), (1, 2), 0.055) + 0.12 * band(noise(rng, len(c)), 60, 220) * np.exp(-c / 0.03), at, g)
    return finish(x, 0.19)


def _trip(rng, chord, length=4.2):
    t = secs(length)
    x = np.zeros_like(t)
    for k, f in enumerate(chord):
        slide = f * (1 + 0.012 * np.sin(2 * np.pi * rng.uniform(0.15, 0.5) * t + k) + rng.uniform(-0.05, 0.05) * t / length)
        x += tone(t, slide, (1, 2.01, 3.98)) * (0.6 + 0.4 * np.sin(2 * np.pi * rng.uniform(0.4, 1.6) * t + rng.uniform(0, 6)))
    e = int(0.31 * RATE)
    for g in (0.5, 0.3, 0.18): x[e:] += g * x[:-e]                          # echo
    return finish(x * curve(t, (0, 0), (1.1, 1), (2.6, 0.8), (length, 0)), 0.10, 0.1)


def trip_1(rng): return _trip(rng, (220, 277.2, 329.6, 493.9))
def trip_2(rng): return _trip(rng, (174.6, 261.6, 311.1, 466.2, 698.5))
def trip_3(rng): return _trip(rng, (392, 523.3, 587.3, 880)[::-1], 3.6)


# ---------------------------------------------------------------- machines (about two seconds each)
def machine_grinder(rng):
    t = secs(2.0)
    turn = 0.62 + 0.38 * np.sin(2 * np.pi * 1.5 * t) * np.sin(2 * np.pi * 0.5 * t)
    x = band(noise(rng, len(t)), 220, 1700) * turn + 0.7 * band(noise(rng, len(t)), 50, 160)
    for _ in range(40):
        c = secs(0.012)
        place(x, band(noise(rng, len(c)), 900, 4200) * np.exp(-c / 0.003), rng.uniform(0, 1.9), rng.uniform(1, 3))
    return finish(x * env(t, 0.25, 0.35), 0.10)


def machine_extractor(rng):
    t = secs(2.2)
    x = bubbles(rng, 2.2, 15, 380, 980) + 0.05 * band(noise(rng, len(t)), 90, 300)
    for at in (0.7, 1.6): place(x, bubble(rng, 1300, 1500, 0.05), at, 0.9)   # drops into the flask
    return finish(x * env(t, 0.2, 0.3), 0.085)


def machine_lab(rng):
    t = secs(2.2)
    x = 0.55 * band(noise(rng, len(t)), 350, 1500) * (0.85 + 0.15 * np.sin(2 * np.pi * 11 * t)) + 1.3 * bubbles(rng, 2.2, 10, 600, 1300)
    return finish(x * env(t, 0.3, 0.4), 0.075)


def machine_press(rng):
    t = secs(2.0)
    x = 0.6 * tone(t, curve(t, (0, 70), (1.0, 96), (1.15, 58), (2, 52)), (1, 2, 3, 5)) * curve(t, (0, 0), (0.15, 0.8), (1.05, 1), (1.15, 0.25), (2, 0))
    x += 0.7 * band(noise(rng, len(t)), 1200, 4500) * curve(t, (0, 0), (1.1, 0), (1.16, 1), (1.7, 0.15), (2, 0))    # valve
    c = secs(0.2)
    place(x, tone(c, 85, (1, 2, 3), 0.05) + 0.5 * band(noise(rng, len(c)), 100, 700) * np.exp(-c / 0.03), 1.02, 2.2)
    return finish(x, 0.12)


def machine_reactor(rng):
    t = secs(2.6)
    x = 0.8 * bubbles(rng, 2.6, 24, 110, 330) + 0.22 * tone(t, 49 + 0.8 * np.sin(2 * np.pi * 1.2 * t), (1, 2, 3, 4)) + 0.25 * band(noise(rng, len(t)), 60, 420)
    x += 0.25 * band(noise(rng, len(t)), 2500, 7000) * curve(t, (0, 0), (1.5, 0), (1.6, 1), (2.1, 0), (2.6, 0))      # relief valve
    return finish(x * env(t, 0.3, 0.4), 0.12)


def machine_crystallizer(rng):
    t = secs(2.6)
    x = tone(t, 50, (1, 2, 4, 6)) * 0.7 + tone(t, 99.3, (1, 3)) * 0.3 + 0.35 * band(noise(rng, len(t)), 120, 900)
    x = rms(x, 1.0) * env(t, 0.5, 0.6)
    for at, f in ((0.6, 2637), (1.3, 3136), (1.75, 2349)):
        c = secs(0.5)
        place(x, tone(c, f, (1, 2.76), 0.12), at, 0.45)                     # growing crystals
    return finish(x, 0.075, 0.05)


def machine_pill_press(rng):
    x = np.zeros(int(1.5 * RATE))
    for k in range(4):
        c = secs(0.12)
        place(x, tone(c, 310, (1, 2.3, 3.9), 0.02) + band(noise(rng, len(c)), 700, 3800) * np.exp(-c / 0.012), 0.06 + k * 0.34, 1.0)
        place(x, tone(c, 520, (1, 2.7), 0.012), 0.20 + k * 0.34, 0.45)
    t = secs(1.5)
    return finish(x + 0.05 * tone(t, 62, (1, 2, 3)) * env(t, 0.1, 0.2), 0.085)


def machine_fan(rng):
    t = secs(2.6)
    x = band(noise(rng, len(t)), 140, 900) * (0.85 + 0.15 * np.sin(2 * np.pi * 6.25 * t)) + 0.12 * tone(t, 100, (1, 2, 3))
    return finish(x * env(t, 0.6, 0.7), 0.06, 0.08)


# event name -> (subtitle, files)
SOUNDS = {
    'lighter': ('Lighter clicks', ['lighter']), 'inhale': ('Someone inhales', ['inhale']), 'exhale': ('Someone exhales smoke', ['exhale']),
    'bong': ('Bong bubbles', ['bong']), 'cough': ('Someone coughs', ['cough']), 'snort': ('Someone sniffs', ['snort']),
    'syringe': ('Syringe clicks', ['syringe']), 'heartbeat': ('Your heart races', ['heartbeat']),
    'trip': ('Strange sounds', ['trip_1', 'trip_2', 'trip_3']),
    'machine.grinder': ('Herb grinder grinds', ['machine_grinder']), 'machine.extractor': ('Extractor bubbles', ['machine_extractor']),
    'machine.lab_station': ('Flask boils', ['machine_lab']), 'machine.press': ('Hydraulic press hisses', ['machine_press']),
    'machine.chemical_reactor': ('Reactor boils', ['machine_reactor']), 'machine.crystallizer': ('Crystallizer hums', ['machine_crystallizer']),
    'machine.pill_press': ('Pill press clacks', ['machine_pill_press']), 'machine.fan': ('Exhaust fan hums', ['machine_fan']),
}


def write(name):
    x = globals()[name](np.random.default_rng(sum(map(ord, name))))
    path = os.path.join(ROOT, 'sounds', name + '.ogg')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1',
                    '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', '3', path], input=pcm, check=True)
    spec = np.abs(np.fft.rfft(x)) ** 2
    print(f'{name:22s} {len(x) / RATE:4.2f} s  rms {np.sqrt(np.mean(x ** 2)):.3f}  peak {np.abs(x).max():.2f}  '
          f'centre {np.sum(spec * np.fft.rfftfreq(len(x), 1 / RATE)) / spec.sum():6.0f} Hz  {os.path.getsize(path) / 1024:.0f} KB')


if __name__ == '__main__':
    for n in sys.argv[1:] or [f for _, files in SOUNDS.values() for f in files]: write(n)
    with open(os.path.join(ROOT, 'sounds.json'), 'w', encoding='utf-8') as f:
        json.dump({k: {'subtitle': f'subtitles.highcraft.{k}', 'sounds': [f'highcraft:{x}' for x in files]} for k, (_, files) in SOUNDS.items()}, f, indent=2)
