#!/usr/bin/env python3
"""
Release graphics and the trailer, made from the game's font and footage.

    ./gradlew runSplitscreenTest runSplitscreenFilm   # screenshots and run/film-raw.mp4
    python3 tools/promo.py                            # docs/promo/ (icon, banner, gallery) and build/promo/trailer.mp4

Text is drawn with Minecraft's own pixel font (ascii.png from the game jar Loom already downloaded), and panels in
the grey of its inventory windows, so everything looks like the game. Needs Pillow and ffmpeg.
"""
import glob
import io
import os
import subprocess
import sys
import zipfile

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RUN = os.path.join(ROOT, "run")
DOCS = os.path.join(ROOT, "docs", "promo")
BUILD = os.path.join(ROOT, "build", "promo")
MOD_GUI = os.path.join(ROOT, "src", "client", "resources", "assets", "splitscreen", "textures", "gui")

PANEL, LIGHT, SHADE, LABEL = (198, 198, 198), (255, 255, 255), (85, 85, 85), (64, 64, 64)


def game_jar():
    jars = glob.glob(os.path.expanduser("~/.gradle/caches/fabric-loom/*/minecraft-client.jar"))
    if not jars:
        sys.exit("No Minecraft client jar under ~/.gradle/caches/fabric-loom: run a gradle task first.")
    return sorted(jars)[-1]


def game_image(jar, path):
    with zipfile.ZipFile(jar) as z:
        return Image.open(io.BytesIO(z.read(path))).convert("RGBA")


class Font:
    """Minecraft's default font: 8x8 glyphs in a 16x16 grid, each as wide as its pixels, one pixel apart."""

    def __init__(self, sheet):
        self.glyphs = {}
        for code in range(32, 127):
            col, row = code % 16, code // 16
            g = sheet.crop((col * 8, row * 8, col * 8 + 8, row * 8 + 8))
            width = max((x + 1 for x in range(8) for y in range(8) if g.getpixel((x, y))[3] > 0), default=0)
            self.glyphs[chr(code)] = (g, 3 if code == 32 else width)

    def width(self, text, bold=False):
        return sum(self.glyphs.get(c, self.glyphs["?"])[1] + 1 + (1 if bold else 0) for c in text)

    def draw(self, canvas, text, x, y, scale, colour, shadow=True, bold=False):
        """Text at (x, y), scale screen pixels per font pixel, with Minecraft's quarter-brightness shadow."""
        passes = ([((scale, scale), tuple(c // 4 for c in colour))] if shadow else []) + [((0, 0), colour)]
        for (ox, oy), col in passes:
            cx = x
            for ch in text:
                g, w = self.glyphs.get(ch, self.glyphs["?"])
                tinted = Image.new("RGBA", g.size, col + (255,))
                tinted.putalpha(g.getchannel("A"))
                big = tinted.resize((8 * scale, 8 * scale), Image.NEAREST)
                for b in range(2 if bold else 1):
                    canvas.alpha_composite(big, (cx + ox + b * scale, y + oy))
                cx += (w + 1 + (1 if bold else 0)) * scale

    def centred(self, canvas, text, cx, y, scale, colour, shadow=True, bold=False):
        self.draw(canvas, text, cx - self.width(text, bold) * scale // 2, y, scale, colour, shadow, bold)


def panel(canvas, x, y, w, h, s):
    """Minecraft's raised window, at s screen pixels per window pixel: black rim, light top left, shaded bottom right."""
    d = ImageDraw.Draw(canvas)
    px = lambda a, b, c, e, col: d.rectangle((x + a * s, y + b * s, x + c * s - 1, y + e * s - 1), fill=col + (255,))
    W, H = w // s, h // s
    px(2, 0, W - 2, 1, (0, 0, 0)); px(2, H - 1, W - 2, H, (0, 0, 0))
    px(0, 2, 1, H - 2, (0, 0, 0)); px(W - 1, 2, W, H - 2, (0, 0, 0))
    for cx, cy in ((1, 1), (W - 2, 1), (1, H - 2), (W - 2, H - 2)):
        px(cx, cy, cx + 1, cy + 1, (0, 0, 0))
    px(1, 2, W - 1, H - 2, PANEL); px(2, 1, W - 2, H - 1, PANEL)
    px(2, 1, W - 3, 3, LIGHT); px(1, 2, 3, H - 3, LIGHT)
    px(3, H - 3, W - 2, H - 1, SHADE); px(W - 3, 3, W - 1, H - 2, SHADE)


def cover(img, w, h):
    """Scale and crop to fill w x h."""
    s = max(w / img.width, h / img.height)
    img = img.resize((round(img.width * s), round(img.height * s)), Image.LANCZOS)
    left, top = (img.width - w) // 2, (img.height - h) // 2
    return img.crop((left, top, left + w, top + h))


def darken(img, amount):
    shade = Image.new("RGBA", img.size, (0, 0, 0, amount))
    out = img.convert("RGBA")
    out.alpha_composite(shade)
    return out


def frame_at(video, seconds, path):
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-ss", f"{seconds:.2f}", "-i", video, "-frames:v", "1", path], check=True)
    return Image.open(path).convert("RGBA")


def markers():
    out = {}
    with open(os.path.join(RUN, "film-markers.txt")) as f:
        for line in f:
            name, frame = line.split()
            out[name] = int(frame) / 30
    return out


def controller_icon():
    """The controller from the mod's own art (Controllable, MIT), as in the connection toast."""
    return Image.open(os.path.join(MOD_GUI, "controller.png")).convert("RGBA").crop((20, 43, 40, 59))


def main():
    os.makedirs(DOCS, exist_ok=True)
    os.makedirs(BUILD, exist_ok=True)
    jar = game_jar()
    font = Font(game_image(jar, "assets/minecraft/textures/font/ascii.png"))
    video = os.path.join(RUN, "film-raw.mp4")
    m = markers()
    shots = {name: frame_at(video, m[key] + offset, os.path.join(BUILD, f"shot-{name}.png")) for name, key, offset in [
        ("four", "wheel", -1.0), ("join", "join", 3.2), ("wheel", "wheel", 2.4), ("craft", "craft", 6.6),
        ("trade", "trade", 3.6), ("looks", "looks", 3.0), ("end", "clean", 1.5), ("one", "start", 1.0),
    ]}

    def player_view(img, where):
        """One player's view: a quarter of four (0 top left .. 3 bottom right), or the bottom half of two ("bottom")."""
        if where == "bottom":
            return img.crop((0, img.height // 2, img.width, img.height))
        qx, qy = where % 2, where // 2
        return img.crop((qx * img.width // 2, qy * img.height // 2, (qx + 1) * img.width // 2, (qy + 1) * img.height // 2))

    # ---- icon: four views, split like the game splits them, round a controller in a grey window ----
    icon = Image.new("RGBA", (512, 512), (0, 0, 0, 255))
    four = shots["end"]
    qw, qh = four.width // 2, four.height // 2
    for i, (qx, qy) in enumerate(((0, 0), (1, 0), (0, 1), (1, 1))):
        view = cover(four.crop((qx * qw, qy * qh, qx * qw + qw, qy * qh + qh)), 252, 252)
        icon.alpha_composite(view, (qx * 260, qy * 260))
    panel(icon, 176, 176, 160, 160, 8)
    pad = controller_icon().resize((120, 96), Image.NEAREST)
    icon.alpha_composite(pad, (196, 208))
    icon.save(os.path.join(DOCS, "icon.png"))
    icon.resize((128, 128), Image.LANCZOS).save(os.path.join(ROOT, "src", "client", "resources", "assets", "splitscreen", "icon.png"))

    # ---- banner: the title over four players in a cherry grove ----
    banner = darken(cover(shots["end"], 1920, 640).filter(ImageFilter.GaussianBlur(5)), 120)
    banner = Image.alpha_composite(banner, Image.new("RGBA", banner.size, (0, 0, 0, 0)))
    font.centred(banner, "Controller Splitscreen", 960, 200, 10, (255, 255, 255), bold=True)
    font.centred(banner, "Couch co-op for Minecraft: Java Edition", 960, 330, 5, (255, 255, 160))
    font.centred(banner, "Up to four players in one window, each with their own controller", 960, 410, 4, (220, 220, 220))
    banner.convert("RGB").save(os.path.join(DOCS, "banner.jpg"), quality=90)

    # ---- gallery: each feature, its screenshot in a grey window with a caption ----
    gallery = [
        ("four", None, "Up to four players in one window"),
        ("join", "bottom", "Press Start to join"),
        ("craft", 2, "Console crafting"),
        ("trade", 3, "Stonecutter, loom and trading"),
        ("wheel", 1, "The quick wheel"),
        ("looks", 0, "Skins, capes and names"),
    ]
    for i, (name, where, caption) in enumerate(gallery, 1):
        shot = shots[name] if where is None else player_view(shots[name], where)
        card = darken(cover(shot, 1920, 1080).filter(ImageFilter.GaussianBlur(18)), 120)
        panel(card, 160, 170, 1600, 880, 4)
        inner = cover(shot, 1568, 848)
        card.alpha_composite(inner, (176, 186))
        font.centred(card, caption, 960, 52, 8, (255, 255, 255), bold=True)
        card.convert("RGB").save(os.path.join(DOCS, f"{i}-{name}.jpg"), quality=90)

    # ---- the trailer: a title card, the footage with a caption on each scene, an end card ----
    W, H = 1920, 1080
    title = darken(cover(shots["one"], W, H).filter(ImageFilter.GaussianBlur(10)), 120)
    font.centred(title, "Controller Splitscreen", W // 2, 420, 11, (255, 255, 255), bold=True)
    font.centred(title, "Couch co-op for Minecraft: Java Edition", W // 2, 580, 5, (255, 255, 160))
    title.convert("RGB").save(os.path.join(BUILD, "title.png"))
    end = darken(cover(shots["end"], W, H).filter(ImageFilter.GaussianBlur(10)), 130)
    font.centred(end, "Controller Splitscreen", W // 2, 380, 10, (255, 255, 255), bold=True)
    font.centred(end, "For Fabric on Minecraft 26.3", W // 2, 540, 5, (220, 220, 220))
    font.centred(end, "github.com/rosedillon/controller-splitscreen", W // 2, 640, 4, (255, 255, 160))
    end.convert("RGB").save(os.path.join(BUILD, "end.png"))

    scenes = [
        ("start", "Full controller support"),
        ("join", "Press Start to join"),
        ("four", "Up to four players in one window"),
        ("wheel", "The quick wheel"),
        ("craft", "Console crafting"),
        ("trade", "Console-style trading"),
        ("looks", "Skins, capes and names"),
        ("end", "Each player has their own camera"),
    ]
    captions = []
    for name, text in scenes:
        cap = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        w = font.width(text, True) * 4 + 96
        panel(cap, (W - w) // 2 // 4 * 4, 64, w // 4 * 4, 96, 4)
        font.centred(cap, text, W // 2, 96, 4, LABEL, shadow=False, bold=True)
        path = os.path.join(BUILD, f"caption-{name}.png")
        cap.save(path)
        captions.append((path, m[name] + 0.3, min(m[name] + 3.8, m["stop"])))

    film_len = m["stop"]
    inputs = ["-loop", "1", "-t", "3.5", "-i", os.path.join(BUILD, "title.png"),
              "-t", f"{film_len:.2f}", "-i", video,
              "-loop", "1", "-t", "4", "-i", os.path.join(BUILD, "end.png")]
    graph = [f"[1:v]scale={W}:{H}:flags=lanczos,setsar=1,format=yuva420p[film0]"]
    last = "film0"
    for i, (path, a, b) in enumerate(captions):
        inputs += ["-loop", "1", "-t", f"{b - a:.2f}", "-i", path]
        n = 3 + i
        graph.append(f"[{n}:v]format=rgba,fade=in:st=0:d=0.3:alpha=1,fade=out:st={b - a - 0.3:.2f}:d=0.3:alpha=1,setpts=PTS-STARTPTS+{a:.2f}/TB[c{i}]")
        graph.append(f"[{last}][c{i}]overlay=0:0:eof_action=pass[f{i}]")
        last = f"f{i}"
    graph.append(f"[0:v]scale={W}:{H},setsar=1,format=yuv420p,fps=30[t]")
    graph.append(f"[{last}]format=yuv420p,fps=30[f]")
    graph.append(f"[2:v]scale={W}:{H},setsar=1,format=yuv420p,fps=30[e]")
    graph.append("[t][f]xfade=transition=fade:duration=0.6:offset=2.9[tf]")
    graph.append(f"[tf][e]xfade=transition=fade:duration=0.6:offset={2.9 + film_len - 0.6:.2f}[out]")
    out = os.path.join(BUILD, "trailer.mp4")
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", *inputs, "-filter_complex", ";".join(graph), "-map", "[out]",
                    "-c:v", "libx264", "-preset", "slow", "-crf", "20", "-pix_fmt", "yuv420p", "-movflags", "+faststart", out], check=True)
    print("wrote", os.path.relpath(DOCS, ROOT), "and", os.path.relpath(out, ROOT))


if __name__ == "__main__":
    main()
