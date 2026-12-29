#!/usr/bin/env python3
"""Original WE49 artwork, drawn from primitives. Run from the repository root (needs Pillow + Poppins)."""
import math
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

BG, BLACK, RED, BLUE, NEON, WHITE = '#0B0C10', '#121212', '#E61C24', '#2979FF', '#00D2FF', '#F4F6FA'
FONT = '/usr/share/fonts/truetype/google-fonts/Poppins-%s.ttf'
RES = 'app/src/main/res'

def font(size, weight='BoldItalic'):
    return ImageFont.truetype(FONT % weight, size)

def layer(size):
    return Image.new('RGBA', size, (0, 0, 0, 0))

def glow(base, draw_fn, colour, radius):
    g = layer(base.size)
    draw_fn(ImageDraw.Draw(g), colour)
    base.alpha_composite(g.filter(ImageFilter.GaussianBlur(radius)))

def ngon(cx, cy, r, n, rot):
    return [(cx + r * math.cos(rot + i * 2 * math.pi / n), cy + r * math.sin(rot + i * 2 * math.pi / n)) for i in range(n)]

def background(size):
    w, h = size
    img = Image.new('RGBA', size, BG)
    for x, colour in ((0.12, RED), (0.88, BLUE)):  # floodlights
        glow(img, lambda d, c: d.polygon([(w * x - w * .06, 0), (w * x + w * .06, 0), (w * .5, h)], fill=c + '55'), colour, w // 20)
    hexes = layer(size)  # separate layer so the faint outline is blended, not overwritten
    d = ImageDraw.Draw(hexes)
    r = max(w, h) / 18
    for row in range(int(h / (r * 1.5)) + 2):
        for col in range(int(w / (r * 1.73)) + 2):
            d.polygon(ngon(col * r * 1.73 + (row % 2) * r * .866, row * r * 1.5, r * .96, 6, math.pi / 6), outline=(255, 255, 255, 22))
    img.alpha_composite(hexes)
    return img

def ball(img, cx, cy, r):
    d = ImageDraw.Draw(img)
    for i, (colour, dy) in enumerate(((RED, -.45), (WHITE, 0), (NEON, .45))):  # speed trails
        y = cy + r * dy
        glow(img, lambda g, c: g.polygon([(cx, y - r * .14), (cx - r * (3.0 - i * .3), y + r * .25), (cx, y + r * .14)], fill=c), colour, r / 14)
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=WHITE)
    d.polygon(ngon(cx, cy, r * .38, 5, -math.pi / 2), fill=BLACK)
    for x, y in ngon(cx, cy, r * .88, 5, -math.pi / 2):
        d.line((cx + (x - cx) * .42, cy + (y - cy) * .42, x, y), fill=BLACK, width=max(2, int(r * .06)))
        d.polygon(ngon(x, y, r * .18, 5, math.atan2(y - cy, x - cx)), fill=BLACK)

def symbols(img, cx, cy, s, gap):
    d = ImageDraw.Draw(img)
    w = max(2, int(s * .22))
    x = cx - 1.5 * gap
    d.polygon(ngon(x, cy + s * .15, s * 1.15, 3, -math.pi / 2), outline=NEON, width=w)
    x += gap
    d.ellipse((x - s, cy - s, x + s, cy + s), outline=RED, width=w)
    x += gap
    d.line((x - s, cy - s, x + s, cy + s), fill=BLUE, width=w)
    d.line((x - s, cy + s, x + s, cy - s), fill=BLUE, width=w)
    x += gap
    d.rectangle((x - s * .9, cy - s * .9, x + s * .9, cy + s * .9), outline=WHITE, width=w)

def metal_text(img, xy, text, f, anchor='mm'):
    for colour, dx in ((RED, -8), (NEON, 8)):
        glow(img, lambda d, c: d.text((xy[0] + dx, xy[1]), text, font=f, fill=c, anchor=anchor), colour, 12)
    mask = Image.new('L', img.size, 0)
    ImageDraw.Draw(mask).text(xy, text, font=f, fill=255, anchor=anchor)
    top, bottom = mask.getbbox()[1], mask.getbbox()[3]
    grad = layer(img.size)
    d = ImageDraw.Draw(grad)
    for y in range(top, bottom):
        t = (y - top) / (bottom - top)
        v = int(255 - 90 * t) if t < .55 else int(185 + 150 * (t - .55))
        d.line((0, y, img.width, y), fill=(v, v, min(255, v + 10), 255))
    img.paste(grad, (0, 0), mask)

def emblem(size=1024):
    """Foreground of the launcher icon; all content stays inside the adaptive safe zone."""
    img = layer((size, size))
    c, s = size / 2, size / 1024
    hexagon = ngon(c, c, 320 * s, 6, -math.pi / 2)
    glow(img, lambda d, col: d.polygon(hexagon, outline=col, width=int(28 * s)), RED, 22 * s)
    d = ImageDraw.Draw(img)
    d.polygon(hexagon, fill=BLACK, outline=RED, width=int(12 * s))
    d.polygon(ngon(c, c, 292 * s, 6, -math.pi / 2), outline=BLUE, width=int(6 * s))
    ball(img, c + 70 * s, c - 160 * s, 66 * s)
    metal_text(img, (c - 6 * s, c + 8 * s), 'WE49', font(int(188 * s)))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((c - 155 * s, c + 108 * s, c + 155 * s, c + 170 * s), 14 * s, fill=RED)
    d.text((c, c + 139 * s), 'ANDROID', font=font(int(44 * s), 'Bold'), fill=WHITE, anchor='mm')
    symbols(img, c, c + 222 * s, 17 * s, 58 * s)
    return img

def header():
    img = background((1600, 600))
    d = ImageDraw.Draw(img)
    for i, colour in enumerate((RED, WHITE, BLUE)):  # racing stripes
        x = 80 + i * 55
        d.polygon([(x + 190, 40), (x + 225, 40), (x + 35, 560), (x, 560)], fill=colour)
    img.alpha_composite(emblem(1024).resize((560, 560), Image.LANCZOS), (40, 20))
    metal_text(img, (600, 230), 'WE49', font(200), 'lm')
    d = ImageDraw.Draw(img)
    d.text((600 + font(200).getlength('WE49') + 40, 262), 'ANDROID', font=font(70), fill=RED, anchor='lm')
    d.text((610, 380), 'DEDICATED PS2 FOOTBALL RUNTIME', font=font(46, 'Bold'), fill=NEON, anchor='lm')
    d.text((610, 450), 'Winning Eleven 49 Addon', font=font(38, 'Italic'), fill=WHITE, anchor='lm')
    return img

def cover():
    img = background((600, 800))
    ball(img, 380, 340, 130)
    metal_text(img, (300, 580), 'WE49', font(130))
    d = ImageDraw.Draw(img)
    d.text((300, 690), 'COVER PLACEHOLDER', font=font(30, 'Bold'), fill=NEON, anchor='mm')
    symbols(img, 300, 80, 22, 90)
    return img

head = header().convert('RGB')
head.save('assets/branding/logo.png', optimize=True)
head.resize((1200, 450), Image.LANCZOS).save(RES + '/drawable-nodpi/header_logo.webp', quality=88)
cover().convert('RGB').resize((450, 600), Image.LANCZOS).save(RES + '/drawable-nodpi/cover_placeholder.webp', quality=85)

fg, bg = emblem(), background((1024, 1024))
for name, k in (('mdpi', 1), ('hdpi', 1.5), ('xhdpi', 2), ('xxhdpi', 3), ('xxxhdpi', 4)):
    n = int(108 * k)
    fg.resize((n, n), Image.LANCZOS).save(f'{RES}/mipmap-{name}/ic_launcher_foreground.png', optimize=True)
    bg.resize((n, n), Image.LANCZOS).save(f'{RES}/mipmap-{name}/ic_launcher_background.png', optimize=True)
    # Legacy squircle: the visible 72/108 area of the adaptive layers.
    full = Image.alpha_composite(bg, fg).crop((170, 170, 854, 854))
    mask = Image.new('L', full.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, 683, 683), 180, fill=255)
    full.putalpha(mask)
    full.resize((int(48 * k),) * 2, Image.LANCZOS).save(f'{RES}/mipmap-{name}/ic_launcher.png', optimize=True)
full.resize((512, 512), Image.LANCZOS).save('assets/branding/icon-512.png')
