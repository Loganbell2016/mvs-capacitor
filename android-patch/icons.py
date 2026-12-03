# Makes the Android launcher icons and splash images from the Munfordville Sports logo (logo on white).
import glob, os
from PIL import Image, ImageDraw

SRC = 'ios-patch/514412664_1296806425781103_2023976538211842074_n.jpg'
RES = 'android/app/src/main/res'

im = Image.open(SRC).convert('RGB')
w, h = im.size
c = min(w, h, 948)
logo = im.crop(((w - c) // 2, (h - c) // 2, (w - c) // 2 + c, (h - c) // 2 + c))

def on_white(size, frac):
    canvas = Image.new('RGB', (size, size), 'white')
    s = max(1, int(size * frac))
    canvas.paste(logo.resize((s, s), Image.LANCZOS), ((size - s) // 2, (size - s) // 2))
    return canvas

def round_icon(size):
    sq = on_white(size, 0.86).convert('RGBA')
    mask = Image.new('L', (size, size), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    out.paste(sq, (0, 0), mask)
    return out

legacy = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}
for d, px in legacy.items():
    folder = os.path.join(RES, 'mipmap-' + d)
    os.makedirs(folder, exist_ok=True)
    on_white(px, 0.86).save(os.path.join(folder, 'ic_launcher.png'))
    round_icon(px).save(os.path.join(folder, 'ic_launcher_round.png'))
    # Adaptive foreground: 108dp canvas, logo inside the 66dp safe zone, white background layer behind it.
    fg = px * 108 // 48
    on_white(fg, 0.64).save(os.path.join(folder, 'ic_launcher_foreground.png'))

# White adaptive-icon background.
vals = os.path.join(RES, 'values')
os.makedirs(vals, exist_ok=True)
with open(os.path.join(vals, 'ic_launcher_background.xml'), 'w') as f:
    f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#FFFFFF</color>\n</resources>\n')

# Replace Capacitor's default splash images with the logo on white.
n = 0
for p in glob.glob(os.path.join(RES, 'drawable*', 'splash.png')):
    sw, sh = Image.open(p).size
    canvas = Image.new('RGB', (sw, sh), 'white')
    s = int(min(sw, sh) * 0.45)
    canvas.paste(logo.resize((s, s), Image.LANCZOS), ((sw - s) // 2, (sh - s) // 2))
    canvas.save(p)
    n += 1

# Play Store icon (512x512) for the listing.
os.makedirs('out', exist_ok=True)
on_white(512, 0.86).save('out/play-icon-512.png')
print('icons done, splash images replaced:', n)
