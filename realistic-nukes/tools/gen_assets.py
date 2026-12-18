"""Generates every JSON, texture and sound of the Realistic Nukes mod (run once; outputs are committed)."""
import json, os, random, subprocess, wave
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
A = os.path.join(ROOT, "assets", "realnukes")
D = os.path.join(ROOT, "data", "realnukes")
MC = os.path.join(ROOT, "data", "minecraft")
random.seed(11); np.random.seed(11)

def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)

TIERS = ["tactical", "standard", "strategic"]

# ------------------------------------------------------------------ blockstates / models / loot / tags
for t in TIERS:
    n = "nuke_" + t
    wj(f"{A}/blockstates/{n}.json", {"variants": {"": {"model": f"realnukes:block/{n}"}}})
    wj(f"{A}/models/block/{n}.json", {"parent": "minecraft:block/cube_bottom_top",
        "textures": {"top": "realnukes:block/nuke_top", "bottom": "realnukes:block/nuke_bottom",
                     "side": f"realnukes:block/{n}_side", "particle": f"realnukes:block/{n}_side"}})
    wj(f"{A}/models/item/{n}.json", {"parent": f"realnukes:block/{n}"})

wj(f"{A}/blockstates/detonator_plunger.json", {"variants": {
    "powered=false": {"model": "realnukes:block/detonator_plunger"},
    "powered=true": {"model": "realnukes:block/detonator_plunger_pressed"}}})
for name, top in (("detonator_plunger", "plunger_top_up"), ("detonator_plunger_pressed", "plunger_top_down")):
    wj(f"{A}/models/block/{name}.json", {"parent": "minecraft:block/cube_bottom_top",
        "textures": {"top": f"realnukes:block/{top}", "bottom": "realnukes:block/nuke_bottom",
                     "side": "realnukes:block/plunger_side", "particle": "realnukes:block/plunger_side"}})
wj(f"{A}/models/item/detonator_plunger.json", {"parent": "realnukes:block/detonator_plunger"})

for item in ("remote_detonator", "timer_detonator", "geiger_counter"):
    wj(f"{A}/models/item/{item}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"realnukes:item/{item}"}})

all_blocks = [f"nuke_{t}" for t in TIERS] + ["detonator_plunger"]
for b in all_blocks:
    wj(f"{D}/loot_tables/blocks/{b}.json", {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0,
        "entries": [{"type": "minecraft:item", "name": f"realnukes:{b}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
wj(f"{MC}/tags/blocks/mineable/pickaxe.json", {"replace": False, "values": [f"realnukes:{b}" for b in all_blocks]})

# ------------------------------------------------------------------ recipes
def shaped(name, pattern, key, result, count=1):
    wj(f"{D}/recipes/{name}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
        "key": {k: {"item": v} for k, v in key.items()}, "result": {"item": result, "count": count}})

shaped("nuke_tactical", ["IRI", "TNT", "IRI"],
       {"I": "minecraft:iron_block", "R": "minecraft:redstone_block", "T": "minecraft:tnt", "N": "minecraft:netherite_ingot"},
       "realnukes:nuke_tactical")
shaped("nuke_standard", ["NTN", "SXS", "NTN"],
       {"N": "minecraft:netherite_ingot", "T": "minecraft:tnt", "S": "minecraft:nether_star", "X": "realnukes:nuke_tactical"},
       "realnukes:nuke_standard")
shaped("nuke_strategic", ["NBN", "SXS", "NBN"],
       {"N": "minecraft:netherite_ingot", "B": "minecraft:beacon", "S": "minecraft:nether_star", "X": "realnukes:nuke_standard"},
       "realnukes:nuke_strategic")
shaped("remote_detonator", [" R ", "IEI", "ICI"],
       {"R": "minecraft:redstone_torch", "I": "minecraft:iron_ingot", "E": "minecraft:ender_pearl", "C": "minecraft:comparator"},
       "realnukes:remote_detonator")
shaped("timer_detonator", ["III", "RCR", "III"],
       {"I": "minecraft:iron_ingot", "R": "minecraft:redstone", "C": "minecraft:clock"},
       "realnukes:timer_detonator")
shaped("detonator_plunger", [" L ", "IRI", "III"],
       {"L": "minecraft:lever", "I": "minecraft:iron_ingot", "R": "minecraft:redstone_block"},
       "realnukes:detonator_plunger")
shaped("geiger_counter", ["IGI", "RCR", "III"],
       {"I": "minecraft:iron_ingot", "G": "minecraft:glass_pane", "R": "minecraft:redstone", "C": "minecraft:comparator"},
       "realnukes:geiger_counter")

# ------------------------------------------------------------------ lang
en = {
  "itemGroup.realnukes": "Realistic Nukes",
  "block.realnukes.nuke_tactical": "Tactical Nuclear Bomb",
  "block.realnukes.nuke_standard": "Nuclear Bomb",
  "block.realnukes.nuke_strategic": "Strategic Nuclear Bomb",
  "block.realnukes.detonator_plunger": "Detonator Plunger",
  "item.realnukes.remote_detonator": "Remote Detonator",
  "item.realnukes.timer_detonator": "Timer Detonator",
  "item.realnukes.geiger_counter": "Geiger Counter",
  "entity.realnukes.primed_nuke": "Armed Nuclear Bomb",
  "effect.realnukes.radiation": "Radiation Sickness",
  "tooltip.realnukes.radius": "Blast radius: %s blocks",
  "tooltip.realnukes.arming": "Arm with a redstone signal, the remote or the timer detonator",
  "tooltip.realnukes.linked": "Linked to bomb at %s, %s, %s",
  "tooltip.realnukes.remote_help": "Right-click a bomb to link. Use twice in the air to arm and fire",
  "tooltip.realnukes.timer": "Delay: %s s",
  "tooltip.realnukes.timer_help": "Sneak + use in the air: change delay. Use on a bomb: start countdown",
  "message.realnukes.plunger_safety": "Safety: sneak + right-click with an empty hand to push",
  "message.realnukes.linked": "Linked to bomb at %s, %s, %s",
  "message.realnukes.not_linked": "Not linked. Right-click a bomb first",
  "message.realnukes.armed": "ARMED - use again within 10 seconds to fire",
  "message.realnukes.signal_sent": "Detonation signal sent",
  "message.realnukes.link_lost": "Link lost: the bomb is gone",
  "message.realnukes.not_loaded": "No response: the bomb's area is not loaded",
  "message.realnukes.timer_set": "Timer: %s s",
  "message.realnukes.timer_started": "Countdown started: %s s",
  "message.realnukes.geiger": "Radiation: %s mSv/h",
  "subtitles.realnukes.blast": "Nuclear explosion",
  "subtitles.realnukes.beep": "Detonator beeps",
  "subtitles.realnukes.geiger": "Geiger counter clicks",
}
ru = {
  "itemGroup.realnukes": "Реалистичные ядерки",
  "block.realnukes.nuke_tactical": "Тактическая ядерная бомба",
  "block.realnukes.nuke_standard": "Ядерная бомба",
  "block.realnukes.nuke_strategic": "Стратегическая ядерная бомба",
  "block.realnukes.detonator_plunger": "Подрывная машинка",
  "item.realnukes.remote_detonator": "Радиодетонатор",
  "item.realnukes.timer_detonator": "Таймер-детонатор",
  "item.realnukes.geiger_counter": "Счётчик Гейгера",
  "entity.realnukes.primed_nuke": "Взведённая ядерная бомба",
  "effect.realnukes.radiation": "Лучевая болезнь",
  "tooltip.realnukes.radius": "Радиус взрыва: %s блоков",
  "tooltip.realnukes.arming": "Взводится сигналом редстоуна, радио- или таймер-детонатором",
  "tooltip.realnukes.linked": "Привязан к бомбе: %s, %s, %s",
  "tooltip.realnukes.remote_help": "ПКМ по бомбе — привязать. Дважды ПКМ в воздухе — взвести и подорвать",
  "tooltip.realnukes.timer": "Задержка: %s с",
  "tooltip.realnukes.timer_help": "Shift + ПКМ в воздухе — сменить задержку. ПКМ по бомбе — запустить отсчёт",
  "message.realnukes.plunger_safety": "Предохранитель: Shift + ПКМ пустой рукой, чтобы нажать",
  "message.realnukes.linked": "Привязано к бомбе: %s, %s, %s",
  "message.realnukes.not_linked": "Не привязан. Сначала ПКМ по бомбе",
  "message.realnukes.armed": "ВЗВЕДЕНО — нажмите ещё раз в течение 10 секунд",
  "message.realnukes.signal_sent": "Сигнал подрыва отправлен",
  "message.realnukes.link_lost": "Связь потеряна: бомбы больше нет",
  "message.realnukes.not_loaded": "Нет ответа: область с бомбой не загружена",
  "message.realnukes.timer_set": "Таймер: %s с",
  "message.realnukes.timer_started": "Обратный отсчёт запущен: %s с",
  "message.realnukes.geiger": "Радиация: %s мЗв/ч",
  "subtitles.realnukes.blast": "Ядерный взрыв",
  "subtitles.realnukes.beep": "Пищит детонатор",
  "subtitles.realnukes.geiger": "Щёлкает счётчик Гейгера",
}
wj(f"{A}/lang/en_us.json", en)
wj(f"{A}/lang/ru_ru.json", ru)
wj(f"{A}/sounds.json", {
  "blast":  {"subtitle": "subtitles.realnukes.blast",  "sounds": [{"name": "realnukes:blast"}]},
  "beep":   {"subtitle": "subtitles.realnukes.beep",   "sounds": [{"name": "realnukes:beep"}]},
  "geiger": {"subtitle": "subtitles.realnukes.geiger", "sounds": [{"name": "realnukes:geiger"}]}})

# ------------------------------------------------------------------ textures
def noise(img, amt=8):
    px = img.load()
    for x in range(img.width):
        for y in range(img.height):
            r, g, b, a = px[x, y]
            if a:
                d = random.randint(-amt, amt)
                px[x, y] = (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), a)
    return img

def trefoil(size, fg, bg, ring=None):
    S = size * 8
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    c = S / 2; r = S * 0.46
    d.ellipse([c - r, c - r, c + r, c + r], fill=bg)
    if ring: d.ellipse([c - r, c - r, c + r, c + r], outline=ring, width=max(1, S // 22))
    rr = S * 0.36
    for start in (30, 150, 270):
        d.pieslice([c - rr, c - rr, c + rr, c + rr], start, start + 60, fill=fg)
    hole = S * 0.08
    d.ellipse([c - S * 0.12, c - S * 0.12, c + S * 0.12, c + S * 0.12], fill=bg)
    d.ellipse([c - hole, c - hole, c + hole, c + hole], fill=fg)
    return im.resize((size, size), Image.BOX)

def side(body, band, hazard):
    im = Image.new("RGBA", (16, 16), body + (255,)); d = ImageDraw.Draw(im)
    d.rectangle([0, 0, 15, 15], outline=tuple(int(v * 0.6) for v in body) + (255,))
    d.rectangle([1, 6, 14, 9], fill=band + (255,))
    for x in range(1, 15, 2): d.point((x, 5), fill=tuple(int(v * 0.75) for v in body) + (255,))
    tf = trefoil(9, (20, 20, 20, 255), hazard + (255,))
    im.alpha_composite(tf, (3, 3))
    for p in ((1, 1), (14, 1), (1, 14), (14, 14)): d.point(p, fill=(200, 200, 200, 255))
    return noise(im, 6)

side((92, 104, 70), (240, 190, 20), (240, 190, 20)).save(f"{A}/textures/block/nuke_tactical_side.png")
side((110, 114, 120), (235, 120, 25), (240, 190, 20)).save(f"{A}/textures/block/nuke_standard_side.png")
side((120, 40, 36), (235, 235, 235), (240, 190, 20)).save(f"{A}/textures/block/nuke_strategic_side.png")

top = Image.new("RGBA", (16, 16), (58, 60, 64, 255)); d = ImageDraw.Draw(top)
d.rectangle([0, 0, 15, 15], outline=(36, 36, 40, 255))
top.alpha_composite(trefoil(12, (20, 20, 20, 255), (240, 190, 20, 255)), (2, 2))
for p in ((1, 1), (14, 1), (1, 14), (14, 14)): d.point(p, fill=(190, 190, 190, 255))
noise(top, 5).save(f"{A}/textures/block/nuke_top.png")
bot = Image.new("RGBA", (16, 16), (44, 46, 50, 255)); ImageDraw.Draw(bot).rectangle([0, 0, 15, 15], outline=(30, 30, 33, 255))
noise(bot, 5).save(f"{A}/textures/block/nuke_bottom.png")

def plunger_top(pressed):
    im = Image.new("RGBA", (16, 16), (70, 72, 76, 255)); d = ImageDraw.Draw(im)
    d.rectangle([0, 0, 15, 15], outline=(40, 40, 44, 255))
    d.rectangle([3, 3, 12, 12], fill=(30, 30, 34, 255))
    if pressed:
        d.ellipse([4, 4, 11, 11], fill=(120, 20, 20, 255))
    else:
        d.ellipse([4, 4, 11, 11], fill=(225, 40, 35, 255)); d.ellipse([5, 5, 7, 7], fill=(255, 150, 140, 255))
    return noise(im, 4)
plunger_top(False).save(f"{A}/textures/block/plunger_top_up.png")
plunger_top(True).save(f"{A}/textures/block/plunger_top_down.png")
ps = Image.new("RGBA", (16, 16), (150, 40, 34, 255)); d = ImageDraw.Draw(ps)
d.rectangle([0, 0, 15, 15], outline=(90, 24, 20, 255)); d.rectangle([2, 7, 13, 8], fill=(240, 190, 20, 255))
noise(ps, 6).save(f"{A}/textures/block/plunger_side.png")

def box_icon(body, screen, button):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rectangle([3, 5, 12, 14], fill=body, outline=(30, 30, 34, 255))
    d.rectangle([5, 7, 10, 9], fill=screen)
    d.rectangle([5, 11, 7, 12], fill=button); d.rectangle([9, 11, 10, 12], fill=(60, 200, 80, 255))
    return im
remote = box_icon((80, 84, 90, 255), (120, 220, 140, 255), (225, 40, 35, 255)); d = ImageDraw.Draw(remote)
d.line([11, 5, 11, 1], fill=(190, 190, 195, 255)); d.point((11, 1), fill=(225, 40, 35, 255))
remote.save(f"{A}/textures/item/remote_detonator.png")
timer = box_icon((92, 104, 70, 255), (255, 80, 60, 255), (240, 190, 20, 255)); d = ImageDraw.Draw(timer)
d.line([6, 8, 9, 8], fill=(255, 220, 200, 255)); d.line([4, 3, 5, 5], fill=(200, 60, 40, 255)); d.line([10, 3, 11, 5], fill=(200, 60, 40, 255))
timer.save(f"{A}/textures/item/timer_detonator.png")
geiger = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(geiger)
d.rectangle([3, 3, 12, 14], fill=(235, 190, 40, 255), outline=(60, 50, 20, 255))
d.ellipse([4, 4, 11, 10], fill=(240, 240, 230, 255), outline=(60, 50, 20, 255)); d.line([7, 8, 10, 5], fill=(200, 30, 30, 255))
d.rectangle([5, 12, 10, 13], fill=(60, 60, 64, 255)); d.line([8, 3, 8, 1], fill=(120, 120, 125, 255))
geiger.save(f"{A}/textures/item/geiger_counter.png")
eff = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
eff.alpha_composite(trefoil(16, (20, 24, 10, 255), (140, 220, 50, 255), (60, 110, 20, 255)), (1, 1))
eff.save(f"{A}/textures/mob_effect/radiation.png")

# ------------------------------------------------------------------ sounds
SR = 44100
SND = f"{A}/sounds"

def lowpass(x, cutoff, order=4):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(X / (1.0 + (f / cutoff) ** order), len(x))

def highpass(x, cutoff):
    return x - lowpass(x, cutoff, 2)

def to_ogg(sig, name, peak=0.95):
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * peak
    wav = f"{SND}/{name}.wav"
    with wave.open(wav, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((sig * 32767).astype("<i2").tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "5", "-ac", "1",
                    f"{SND}/{name}.ogg"], check=True)
    os.remove(wav)

# blast: crack + sub boom sweep + long rumble with slow wobble, 11 s
T = 11.0; N = int(SR * T); t = np.arange(N) / SR
crack = highpass(np.random.randn(N) * np.exp(-t / 0.08), 300)
boom_f = 70 * np.exp(-t / 1.6) + 22
boom = np.sin(2 * np.pi * np.cumsum(boom_f) / SR) * np.exp(-t / 2.4)
rumble = lowpass(np.random.randn(N), 180) * np.exp(-t / 4.0) * (0.7 + 0.3 * np.sin(2 * np.pi * 3.1 * t))
roll = lowpass(np.random.randn(N), 600) * np.exp(-((t - 1.2) ** 2) / 2.5) * 0.25
sig = crack * 0.55 + boom * 1.0 + rumble * 3.2 + roll
sig *= np.minimum(1, (T - t) / 1.0) * np.minimum(1, t / 0.004)
to_ogg(sig, "blast")

n = int(SR * 0.14); tt = np.arange(n) / SR
beep = np.sin(2 * np.pi * 1000 * tt) * np.minimum(1, tt / 0.004) * np.minimum(1, (0.14 - tt) / 0.01)
to_ogg(beep, "beep", 0.8)

n = int(SR * 0.05); tt = np.arange(n) / SR
click = highpass(np.random.randn(n), 1500) * np.exp(-tt / 0.004) + np.sin(2 * np.pi * 3200 * tt) * np.exp(-tt / 0.006) * 0.4
to_ogg(click, "geiger", 0.9)
print("assets ok")
