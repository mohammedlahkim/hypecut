// The sound effects of the homepage video, made from nothing: no sample, no licence to pay.
const RATE = 48000;
const hz = (midi) => 440 * 2 ** ((midi - 69) / 12);
const TAU = Math.PI * 2;

let seed = 7;
/** The same noise at every run, so the same film gives the same file. */
const noise = () => { seed = (seed * 16807) % 2147483647; return seed / 1073741824 - 1; };

class Track {
  constructor(seconds) { this.left = new Float32Array(Math.ceil(seconds * RATE)); this.right = new Float32Array(this.left.length); }

  /** Adds sound(t) from the second `at`, during `length` seconds. pan: -1 left, 1 right. */
  add(at, length, gain, sound, pan = 0) {
    const from = Math.round(at * RATE), l = gain * Math.sqrt((1 - pan) / 2), r = gain * Math.sqrt((1 + pan) / 2);
    for (let i = 0, n = length * RATE; i < n; i++) {
      const s = sound(i / RATE);
      if (from + i >= 0 && from + i < this.left.length) { this.left[from + i] += s * l; this.right[from + i] += s * r; }
    }
  }

  /** A room: a few echoes that feed themselves, not the same on both sides. */
  room(amount) {
    for (const [side, times] of [[this.left, [1557, 1867, 2251, 2633]], [this.right, [1613, 1931, 2293, 2707]]]) {
      const dry = side.slice();
      for (const n of times) {
        const loop = new Float32Array(n); let low = 0;
        for (let i = 0; i < side.length; i++) { const e = loop[i % n]; low += 0.35 * (e - low); loop[i % n] = dry[i] + low * 0.83; side[i] += e * amount; }
      }
    }
  }

  wav() {
    const n = this.left.length, out = Buffer.alloc(44 + n * 8);
    out.write('RIFF', 0); out.writeUInt32LE(36 + n * 8, 4); out.write('WAVEfmt ', 8); out.writeUInt32LE(16, 16);
    out.writeUInt16LE(3, 20); out.writeUInt16LE(2, 22); out.writeUInt32LE(RATE, 24); out.writeUInt32LE(RATE * 8, 28);
    out.writeUInt16LE(8, 32); out.writeUInt16LE(32, 34); out.write('data', 36); out.writeUInt32LE(n * 8, 40);
    for (let i = 0; i < n; i++) { out.writeFloatLE(this.left[i], 44 + i * 8); out.writeFloatLE(this.right[i], 48 + i * 8); }
    return out;
  }
}

/** A filter that keeps its memory. Returns [low, band, high] for one sample. */
function filter() {
  let low = 0, band = 0;
  return (x, cut, q = 0.9) => { const f = 2 * Math.sin(Math.PI * Math.min(cut, 7500) / RATE); low += f * band; const high = x - low - q * band; band += f * high; return [low, band, high]; };
}
const saw = (f) => { let p = Math.abs(noise()); return () => { p = (p + f / RATE) % 1; return 2 * p - 1; }; };
const fall = (t, time) => Math.exp(-t / time);
const swell = (t, length, up, down) => Math.min(1, t / up) * Math.min(1, Math.max(0, (length - t) / down));

function thump(track, at, gain, from = 95, to = 42, time = 0.16) {
  let p = 0; track.add(at, time * 6, gain, (t) => { p += (to + (from - to) * fall(t, 0.035)) / RATE; return Math.sin(TAU * p) * fall(t, time) * Math.min(1, t / 0.003); });
}
function hiss(track, at, gain, time, pan = 0) {
  const f = filter(); track.add(at, time * 6, gain, (t) => f(noise(), 6500, 1.2)[2] * fall(t, time), pan);
}

/* ---------- effects ---------- */
const EFFECTS = {
  /** The blade: air first, then the steel rings. */
  cut(track, at) {
    const f = filter();
    track.add(at - 0.2, 0.75, 0.5, (t) => f(noise(), 700 + 5600 * Math.exp(-(((t - 0.2) / 0.1) ** 2)), 0.5)[1] * (t < 0.2 ? (t / 0.2) ** 2 : fall(t - 0.2, 0.12)));
    [2140, 3370, 4710, 6130].forEach((ring, i) => track.add(at, 1.1, 0.028 / (1 + i * 0.4), (t) => Math.sin(TAU * ring * t) * fall(t, 0.26 - i * 0.04) * Math.min(1, t / 0.004), i % 2 ? 0.5 : -0.5));
    thump(track, at + 0.03, 0.4, 110, 36, 0.24);
  },
  boom(track, at) { thump(track, at, 0.5, 130, 31, 0.5); const f = filter(); track.add(at, 1.4, 0.3, (t) => f(noise(), 200 + 1500 * fall(t, 0.15))[0] * fall(t, 0.3)); },
  /** Four seconds that climb: the sound stops where the next one starts. */
  rise(track, at) {
    const f = filter(), a = saw(hz(50)), b = saw(hz(50.12)); let p = 0;
    track.add(at, 4, 0.28, (t) => { const x = t / 4; p += hz(62 + 12 * x * x) / RATE; return (f(noise() * 0.5 + (a() + b()) * 0.3, 250 + 4200 * x ** 3, 0.5)[1] + Math.sin(TAU * p) * 0.16) * x ** 2.2 * Math.min(1, (4 - t) / 0.03); });
  },
  click(track, at) { hiss(track, at, 0.32, 0.006); track.add(at, 0.09, 0.16, (t) => Math.sin(TAU * 1250 * t) * fall(t, 0.012)); hiss(track, at + 0.07, 0.14, 0.005); },
  key(track, at) { hiss(track, at, 0.1, 0.005, noise() * 0.4); },
  pop(track, at) { let p = 0; track.add(at, 0.3, 0.17, (t) => { p += (420 + 460 * Math.min(1, t / 0.05)) / RATE; return Math.sin(TAU * p) * fall(t, 0.055) * Math.min(1, t / 0.003); }); },
  /** Something gets written: a short breath. */
  slide(track, at) { const f = filter(); track.add(at, 0.4, 0.15, (t) => f(noise(), 900 + 6500 * t, 0.7)[1] * swell(t, 0.4, 0.12, 0.26), -0.3 + t0(at)); },
};
const t0 = (at) => (at % 0.6); // not always at the same place

/** @returns the effects as a WAV file */
export function makeEffects(effects, duration) {
  const track = new Track(duration);
  for (const { at, kind } of effects) EFFECTS[kind](track, at);
  track.room(0.05);
  for (const side of [track.left, track.right]) for (let i = 0; i < side.length; i++) side[i] *= Math.min(1, (side.length - i) / (2.2 * RATE), i / (0.3 * RATE));
  return track.wav();
}
