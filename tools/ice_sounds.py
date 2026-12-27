"""Render five mono Vorbis effects from a single three-hit recording.

Usage: python tools/ice_sounds.py source.wav output-directory
Requires numpy and soundfile. Keep private samples under build/ only.
"""
import argparse
from pathlib import Path
import numpy as np
import soundfile as sf

RATE = 44100
# Every distributed take is pitch-shifted, including the middle one.
SHIFTS = (-6, -3, 1, 3, 6)


def transpose(x, factor):
    if factor == 1:
        return x.copy()
    # Band-limited resampling, followed by waveform-aligned overlap-add so that
    # the whole effect keeps the timing and duration of the original warning.
    length = int(round(len(x) / factor))
    spectrum = np.fft.rfft(x)
    if length < len(x):
        spectrum[length // 2:] = 0
    shifted = np.fft.irfft(spectrum, n=length) * (length / len(x))
    hop, overlap, search = 800, 640, 230
    out = np.zeros(len(x) + hop + overlap)
    pad = 3 * (hop + overlap)
    source = np.pad(shifted, pad)
    blend = .5 - .5 * np.cos(np.linspace(0, np.pi, overlap))
    for i in range(0, len(x), hop):
        start = pad + round(i / factor)
        if i:
            window = source[start-search:start+search+overlap]
            ref = out[i:i+overlap]
            power = np.cumsum(np.r_[0., window * window])
            energy = power[overlap:] - power[:-overlap]
            similarity = 2 * np.correlate(window, ref) / (energy + ref @ ref + 1e-10)
            cost = .05 * np.linspace(-1, 1, len(similarity)) ** 2
            start += int(np.argmax(similarity - cost)) - search
        block = source[start:start+hop+overlap]
        if i:
            out[i:i+overlap] += blend * (block[:overlap] - out[i:i+overlap])
        else:
            out[:overlap] = block[:overlap]
        out[i+overlap:i+hop+overlap] = block[overlap:]
    return out[:len(x)]


def render(path, dest):
    raw, rate = sf.read(path, always_2d=True)
    mono = raw.mean(axis=1)
    active = np.flatnonzero(np.abs(mono) > .002 * np.max(np.abs(mono)))
    if not len(active):
        raise ValueError("Silent source")
    mono = mono[max(0, active[0]-rate//70):active[-1]+rate//40]
    if not .3 <= len(mono)/rate <= 1.4:
        raise ValueError("Use a short warning that fits before a normal fuse ends")
    x = np.interp(np.arange(round(len(mono)*RATE/rate))*rate/RATE, np.arange(len(mono)), mono)
    dest.mkdir(parents=True, exist_ok=True)
    preview = [np.zeros(round(RATE * .45))]
    for index, shift in enumerate(SHIFTS):
        y = transpose(x, 2 ** (shift/12))
        if shift < 0:
            # Separate adjacent strikes on the lower versions. Find two fresh
            # attacks near the triplet's expected spacing in the rendered audio.
            power = np.convolve(y ** 2, np.ones(RATE // 250), mode="same")
            window = RATE // 100
            score = power[2*window:] - power[:-2*window]
            for center in (0.18, 0.34):
                left, right = int(RATE * (center - .045)), int(RATE * (center + .045))
                if left >= len(score):
                    continue
                attack = left + int(np.argmax(score[left:right])) + window
                offset = (np.arange(len(y)) - attack) / RATE
                depth = .99 if shift == -6 else .90
                envelope = np.interp(offset, [-.068, -.029, .000, .006], [0, 1, 1, 0])
                y *= 1 - depth * envelope
        y[:100] *= np.linspace(0, 1, 100)
        y[-550:] *= np.linspace(1, 0, 550)
        y *= min(.72 / np.max(np.abs(y)), .15 / np.sqrt(np.mean(y*y)))
        name = dest / f"ice_{index}.ogg"
        sf.write(name, y, RATE, format="OGG", subtype="VORBIS")
        z, sr = sf.read(name)
        if sr != RATE or len(z) != len(x) or not np.all(np.isfinite(z)) or np.max(abs(z)) >= .99:
            raise ValueError(f"Unexpected output in {name}")
        preview.extend([z, np.zeros(RATE//2)])
        print(name.name, shift, round(len(z) / sr, 3), "s, peak", round(np.max(abs(z)), 3))
    sf.write(dest / "preview.wav", np.concatenate(preview), RATE)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    render(args.source, args.output)
