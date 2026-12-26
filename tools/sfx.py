"""Genera efectos de sonido chiptune sencillos (WAV 22 kHz mono) para el juego."""
import math, random, struct, sys, wave
out = sys.argv[1]
SR = 22050
random.seed(7)

def env(i, n, a=0.01, r=0.6):
    t = i / n
    if t < a: return t / a
    return max(0.0, 1 - (t - a) / (1 - a)) ** (1 / max(r, 0.01))

def tone(freqs, dur, wave_type="square", vol=0.35, slide=0.0):
    n = int(SR * dur); out_s = []; ph = 0.0
    for i in range(n):
        seg = min(len(freqs) - 1, int(i / n * len(freqs)))
        f = freqs[seg] * (1 + slide * i / n)
        ph += f / SR
        x = ph % 1.0
        if wave_type == "square": v = 1.0 if x < 0.5 else -1.0
        elif wave_type == "tri": v = 4 * abs(x - 0.5) - 1
        elif wave_type == "saw": v = 2 * x - 1
        else: v = random.uniform(-1, 1)
        out_s.append(v * vol * env(i, n))
    return out_s

def noise(dur, vol=0.4, decay=0.5):
    n = int(SR * dur)
    return [random.uniform(-1, 1) * vol * env(i, n, 0.005, decay) for i in range(n)]

def mix(*parts):
    n = max(len(p) for p in parts)
    return [max(-1, min(1, sum(p[i] for p in parts if i < len(p)))) for i in range(n)]

def cat(*parts):
    r = []
    for p in parts: r += p
    return r

def save(name, s):
    with wave.open(f"{out}/{name}.wav", "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", int(v * 32000)) for v in s))

save("select", tone([880, 1320], 0.07, vol=0.25))
save("coin", cat(tone([988], 0.05, vol=0.3), tone([1319], 0.12, vol=0.3)))
save("dice", cat(*[mix(noise(0.03, 0.25, 0.3), tone([random.choice([400, 520, 640])], 0.03, "tri", 0.2)) for _ in range(5)]))
save("step", tone([330, 440], 0.05, "tri", 0.25))
save("hit", mix(noise(0.12, 0.5, 0.4), tone([180], 0.1, "square", 0.25, slide=-0.5)))
save("crit", mix(noise(0.2, 0.6, 0.5), tone([300, 150], 0.18, "saw", 0.35, slide=-0.4)))
save("hurt", mix(noise(0.15, 0.4, 0.5), tone([220, 110], 0.15, "square", 0.3)))
save("miss", tone([600], 0.12, "tri", 0.25, slide=-0.6))
save("heal", cat(tone([523], 0.07, "tri", 0.3), tone([659], 0.07, "tri", 0.3), tone([784], 0.14, "tri", 0.3)))
save("magic", tone([400, 600, 900, 1200], 0.3, "saw", 0.2, slide=0.3))
save("summon", cat(tone([196, 262, 330, 392], 0.4, "square", 0.25), mix(noise(0.3, 0.3, 0.8), tone([523], 0.3, "saw", 0.25))))
save("levelup", cat(tone([523], 0.08), tone([659], 0.08), tone([784], 0.08), tone([1047], 0.25)))
save("victory", cat(tone([784], 0.1), tone([784], 0.1), tone([784], 0.1), tone([1047], 0.35)))
save("defeat", cat(tone([392], 0.18, "tri"), tone([330], 0.18, "tri"), tone([262], 0.45, "tri")))
save("chest", cat(tone([659], 0.06, "tri"), tone([784], 0.06, "tri"), tone([1047], 0.06, "tri"), tone([1319], 0.15, "tri")))
save("boss", cat(tone([110, 104, 98], 0.6, "saw", 0.35), noise(0.3, 0.3, 0.9)))
save("forge", mix(noise(0.06, 0.5, 0.2), tone([1760, 1200], 0.25, "tri", 0.3, slide=-0.2)))
print("ok")
