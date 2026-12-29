"""3D item models of the phones: screen in front, camera on the back. Run after ui_assets.py."""
import json
from PIL import Image, ImageDraw, ImageFont

A = 'src/main/resources/assets/realphone/'
UI = A + 'textures/ui/'
BOLD = '/usr/share/fonts/opentype/inter/Inter-SemiBold.otf'
PHONES = {'keypad': (0x555B66, 'MineKey', 1), 'bluemagic': (0x1E4FD8, 'BlueMagic', 3), 'nova': (0x6E6A75, 'Sunsang', 4),
          'aiku': (0xD8501E, 'aiKU', 3), 'rubin_note': (0x2E9E6B, 'Rubin', 2), 'rubin_k90': (0x8E2E9E, 'Rubin', 3),
          'vivid': (0xC8A24A, 'Vivid', 3)}

def rgb(c): return ((c >> 16) & 255, (c >> 8) & 255, c & 255)
def shade(c, f): return tuple(max(0, min(255, round(v * f if f <= 1 else v + (255 - v) * (f - 1)))) for v in c)

def rounded(img, r):
    m = Image.new('L', (img.width * 4, img.height * 4), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, m.width - 1, m.height - 1], r * 4, fill=255)
    img.putalpha(m.resize(img.size, Image.LANCZOS))
    return img

def front(name, colour):
    img = Image.new('RGBA', (128, 256), shade(colour, 1.5) + (255,))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([3, 3, 124, 252], 17, fill=(8, 9, 11))
    small = ImageFont.truetype(BOLD, 11)
    if name == 'keypad':
        d.rectangle([12, 22, 115, 110], fill=(143, 181, 143))
        d.text((64, 52), '12:00', font=ImageFont.truetype(BOLD, 28), fill=(20, 40, 20), anchor='mm')
        d.text((64, 88), 'MineKey', font=small, fill=(20, 40, 20), anchor='mm')
        for i, k in enumerate('123456789*0#'):
            x, y = 14 + (i % 3) * 35, 128 + (i // 3) * 28
            d.rounded_rectangle([x, y, x + 29, y + 21], 7, fill=(58, 63, 73))
            d.text((x + 15, y + 11), k, font=ImageFont.truetype(BOLD, 14), fill=(255, 255, 255), anchor='mm')
    else:
        screen = Image.open(UI + 'wall0.png').convert('RGBA').resize((116, 242), Image.LANCZOS)
        s = ImageDraw.Draw(screen, 'RGBA')
        s.text((10, 6), '12:00', font=small, fill=(255, 255, 255))
        s.rounded_rectangle([6, 24, 109, 62], 12, fill=(62, 34, 118))
        s.text((16, 43), '12:00', font=ImageFont.truetype(BOLD, 22), fill=(255, 255, 255), anchor='lm')
        def put(n, x, y):
            screen.alpha_composite(Image.open(UI + n + '.png').resize((22, 22), Image.LANCZOS), (x, y))
        for i, n in enumerate(['contacts', 'gram', 'tube', 'store', 'tariffs', 'gallery', 'maps', 'music',
                               'calc', 'notes', 'bank', 'weather']):
            put(n, 8 + (i % 4) * 26, 76 + (i // 4) * 34)
        s.rounded_rectangle([5, 200, 110, 234], 14, fill=(48, 46, 110))
        for i, n in enumerate(['phone', 'sms', 'camera', 'settings']):
            put(n, 8 + i * 26, 206)
        img.paste(rounded(screen, 13), (6, 7), rounded(screen, 13))
        d.ellipse([59, 9, 69, 19], fill=(5, 6, 8))
    return rounded(img, 20)

def back(colour, brand, lenses):
    w, h = 128, 256
    img = Image.new('RGBA', (w, h))
    px = img.load()
    for y in range(h):
        for x in range(w):
            t = (x / w * 0.6 + y / h * 0.4)
            glow = max(0.0, 1 - abs(t - 0.45) * 5) * 0.16
            px[x, y] = shade(colour, 1.18 - 0.45 * t + glow) + (255,)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([2, 2, w - 3, h - 3], 19, outline=shade(colour, 1.55), width=3)
    # camera island, top left seen from behind
    d.rounded_rectangle([12, 12, 66, 80], 15, fill=shade(colour, 0.5), outline=shade(colour, 1.6), width=2)
    spots = [(29, 30), (29, 62), (51, 30), (51, 62)][:max(1, lenses)]
    for x, y in spots:
        d.ellipse([x - 11, y - 11, x + 11, y + 11], fill=(150, 156, 168))
        d.ellipse([x - 9, y - 9, x + 9, y + 9], fill=(10, 11, 16))
        d.ellipse([x - 5, y - 5, x + 5, y + 5], fill=(28, 52, 110))
        d.ellipse([x - 3, y - 4, x, y - 1], fill=(190, 215, 255))
    if lenses < 4:
        d.ellipse([46, 56, 56, 66], fill=(255, 230, 150))
    d.text((w // 2, 170), brand, font=ImageFont.truetype(BOLD, 19), fill=shade(colour, 1.75), anchor='mm')
    return rounded(img, 20)

X0, X1, Y0, Y1, Z0, Z1 = 4.5, 11.5, 1.0, 15.0, 7.55, 8.45

def face(u0, v0, u1, v1, tex='#skin'):
    return {'uv': [round(v, 3) for v in (u0, v0, u1, v1)], 'texture': tex}

for name, (colour, brand, lenses) in PHONES.items():
    c = rgb(colour)
    sheet = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    sheet.paste(front(name, c), (0, 0))
    sheet.paste(back(c, brand, lenses), (128, 0))
    sheet.save(A + 'textures/items/%s.png' % name, optimize=True)
    # a plain patch for the metal edges
    Image.new('RGBA', (16, 16), shade(c, 1.35) + (255,)).save(A + 'textures/items/%s_edge.png' % name)
    edge = face(0, 0, 16, 16, '#edge')
    # camera bump on the back: the same area of the back picture, raised
    bx0, bx1, by0, by1 = X1 - 66 / 128 * 7, X1 - 12 / 128 * 7, Y1 - 80 / 256 * 14, Y1 - 12 / 256 * 14
    elements = [
        {'from': [X0, Y0, Z0], 'to': [X1, Y1, Z1], 'faces': {'south': face(0, 0, 8, 16), 'north': face(8, 0, 16, 16)}},
        {'from': [X0 + 0.02, Y0 + 1.1, Z0], 'to': [X1 - 0.02, Y1 - 1.1, Z1], 'faces': {'east': edge, 'west': edge}},
        {'from': [X0 + 1.1, Y0 + 0.02, Z0], 'to': [X1 - 1.1, Y1 - 0.02, Z1], 'faces': {'up': edge, 'down': edge}},
        {'from': [bx0, by0, Z0 - 0.25], 'to': [bx1, by1, Z0], 'faces': {
            'north': face(8 + 12 / 16, 12 / 16, 8 + 66 / 16, 80 / 16),
            'east': edge, 'west': edge, 'up': edge, 'down': edge}},
        {'from': [X1, 9.0, 7.75], 'to': [X1 + 0.2, 11.2, 8.25], 'faces': {k: edge for k in ('north', 'south', 'east', 'up', 'down')}},
    ]
    model = {
        'textures': {'skin': 'realphone:items/' + name, 'edge': 'realphone:items/%s_edge' % name,
                     'particle': 'realphone:items/%s_edge' % name},
        'display': {
            # screen towards the holder's face, camera towards whoever stands in front
            'thirdperson_righthand': {'rotation': [35, 0, 0], 'translation': [0, 2.5, 1], 'scale': [0.45, 0.45, 0.45]},
            'thirdperson_lefthand': {'rotation': [35, 0, 0], 'translation': [0, 2.5, 1], 'scale': [0.45, 0.45, 0.45]},
            'ground': {'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]},
            'fixed': {'rotation': [0, 180, 0]},
        },
        'elements': elements,
    }
    with open(A + 'models/item/%s.json' % name, 'w') as f:
        json.dump(model, f)
