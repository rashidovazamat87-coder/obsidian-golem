"""Textures and JSON of DeepSea. Run from the submarine folder."""
import json, math, os, random
from PIL import Image, ImageDraw, ImageFilter

A = 'src/main/resources/assets/deepsea/'
for d in ('textures/blocks', 'textures/items', 'textures/entity', 'textures/gui', 'models/block', 'models/item',
          'blockstates', 'lang', 'recipes'):
    os.makedirs(A + d, exist_ok=True)
random.seed(7)

def write(path, data):
    with open(path, 'w') as f:
        f.write(data if isinstance(data, str) else json.dumps(data))

def metal(size, colour, plates=1, rivets=True):
    img = Image.new('RGBA', (size, size))
    px = img.load()
    for y in range(size):
        streak = random.randint(-5, 5)
        for x in range(size):
            n = random.randint(-5, 5) + streak + int(14 * (1 - y / size)) - 7
            px[x, y] = tuple(max(0, min(255, c + n)) for c in colour) + (255,)
    d = ImageDraw.Draw(img)
    step = size // plates
    light = tuple(min(255, c + 45) for c in colour)
    dark = tuple(c // 2 for c in colour)
    for i in range(plates):
        for j in range(plates):
            x, y = i * step, j * step
            d.line([(x, y), (x + step - 1, y)], fill=light, width=2)
            d.line([(x, y), (x, y + step - 1)], fill=light, width=2)
            d.line([(x, y + step - 2), (x + step, y + step - 2)], fill=dark, width=2)
            d.line([(x + step - 2, y), (x + step - 2, y + step)], fill=dark, width=2)
            if rivets:
                m = max(3, size // 12)
                for cx in (x + m, x + step - m):
                    for cy in (y + m, y + step - m):
                        d.ellipse([cx - 2, cy - 2, cx + 1, cy + 1], fill=dark)
                        d.point((cx - 1, cy - 1), fill=light)
    return img

def strip(name, frames, draw, time):
    sheet = Image.new('RGBA', (32, 32 * frames))
    for i in range(frames):
        sheet.paste(draw(i / frames), (0, 32 * i))
    sheet.save(A + 'textures/blocks/%s.png' % name)
    write(A + 'textures/blocks/%s.png.mcmeta' % name, {'animation': {'frametime': time}})

STEEL, BRASS, DARK = (112, 124, 134), (178, 134, 62), (70, 78, 88)
metal(32, STEEL).save(A + 'textures/blocks/hull.png')
deck = metal(32, DARK, rivets=False)
d = ImageDraw.Draw(deck)
for y in range(3, 32, 8):
    for x in range(3, 32, 8):
        d.line([(x, y + 3), (x + 3, y)], fill=(128, 138, 150), width=2)
deck.save(A + 'textures/blocks/deck.png')

pipe = metal(32, STEEL, rivets=False)
d = ImageDraw.Draw(pipe)
for top, colour in ((3, (190, 110, 60)), (18, (60, 130, 120))):
    for k in range(10):
        f = 0.55 + 0.75 * math.sin((k + 0.5) / 10 * math.pi)
        d.line([(0, top + k), (31, top + k)], fill=tuple(min(255, int(c * f)) for c in colour))
    for x in (7, 23):
        d.rectangle([x, top - 1, x + 3, top + 10], fill=BRASS, outline=(100, 74, 30))
pipe.save(A + 'textures/blocks/pipe.png')

bubbles = [(random.randint(6, 25), random.random(), random.choice((1, 1, 2))) for _ in range(6)]
def porthole(t):
    img = metal(32, STEEL)
    water = Image.new('RGBA', (32, 32))
    d = ImageDraw.Draw(water)
    for y in range(32):
        d.line([(0, y), (31, y)], fill=(20 - y // 3, 120 - y * 2, 175 - y * 2, 255))
    fx = int(t * 44) - 8
    d.ellipse([fx, 17, fx + 7, 21], fill=(255, 168, 60))
    d.polygon([(fx, 19), (fx - 3, 16), (fx - 3, 22)], fill=(255, 140, 40))
    for x, start, r in bubbles:
        y = int((start - t) % 1.0 * 32)
        d.ellipse([x - r, y - r, x + r, y + r], outline=(200, 240, 255))
    mask = Image.new('L', (32, 32))
    ImageDraw.Draw(mask).ellipse([4, 4, 27, 27], fill=255)
    img.paste(water, (0, 0), mask)
    d = ImageDraw.Draw(img)
    d.ellipse([2, 2, 29, 29], outline=BRASS, width=3)
    d.arc([7, 7, 24, 24], 190, 260, fill=(220, 245, 255), width=2)
    return img
strip('porthole', 16, porthole, 3)

def cog(d, cx, cy, r, teeth, angle, colour):
    pts = []
    for i in range(teeth * 4):
        a = angle + i * math.pi * 2 / (teeth * 4)
        rr = r if i % 4 < 2 else r * 0.76
        pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr))
    d.polygon(pts, fill=colour, outline=(90, 66, 28))
    d.ellipse([cx - r * 0.3, cy - r * 0.3, cx + r * 0.3, cy + r * 0.3], fill=(60, 66, 74))

def gear(t):
    img = metal(32, DARK)
    d = ImageDraw.Draw(img)
    cog(d, 12, 13, 11, 8, t * math.pi / 4, BRASS)
    cog(d, 23, 23, 8, 6, -t * math.pi / 3 + 0.3, (150, 156, 166))
    return img
strip('gear', 8, gear, 2)

def gauge(t):
    img = metal(32, STEEL)
    d = ImageDraw.Draw(img)
    d.ellipse([3, 3, 28, 28], fill=(232, 228, 210), outline=BRASS, width=3)
    for i in range(9):
        a = math.pi * 0.75 + i * math.pi * 1.5 / 8
        d.line([(16 + math.cos(a) * 8, 16 + math.sin(a) * 8), (16 + math.cos(a) * 10, 16 + math.sin(a) * 10)], fill=(40, 40, 40))
    a = math.pi * 1.5 + math.sin(t * math.pi * 2) * 0.9
    d.line([(16, 16), (16 + math.cos(a) * 9, 16 + math.sin(a) * 9)], fill=(200, 40, 30), width=2)
    d.ellipse([14, 14, 18, 18], fill=(50, 50, 50))
    return img
strip('gauge', 16, gauge, 4)

hatch = metal(32, STEEL)
d = ImageDraw.Draw(hatch)
d.ellipse([3, 3, 28, 28], fill=(150, 40, 34), outline=(240, 200, 60), width=2)
d.ellipse([9, 9, 22, 22], outline=(220, 224, 230), width=2)
for a in range(0, 360, 60):
    d.line([(15.5, 15.5), (15.5 + math.cos(math.radians(a)) * 7, 15.5 + math.sin(math.radians(a)) * 7)], fill=(220, 224, 230), width=2)
hatch.save(A + 'textures/blocks/hatch.png')

wheel = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
d = ImageDraw.Draw(wheel)
wood = (150, 98, 46)
for a in range(0, 360, 45):
    end = (32 + math.cos(math.radians(a)) * 30, 32 + math.sin(math.radians(a)) * 30)
    d.line([(32, 32), end], fill=wood, width=5)
    d.ellipse([end[0] - 3, end[1] - 3, end[0] + 3, end[1] + 3], fill=(184, 128, 62))
d.ellipse([9, 9, 54, 54], outline=wood, width=7)
d.ellipse([9, 9, 54, 54], outline=(92, 56, 22), width=1)
d.ellipse([25, 25, 38, 38], fill=BRASS, outline=(100, 74, 30), width=2)
wheel.save(A + 'textures/blocks/wheel.png')

# ---------- entity and screen pictures ----------
hull = metal(256, (214, 158, 40), plates=4)
ImageDraw.Draw(hull).rectangle([0, 176, 255, 196], fill=(150, 46, 36))
hull.save(A + 'textures/entity/hull.png')
metal(64, DARK, plates=2).save(A + 'textures/entity/metal.png')
glass = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
d = ImageDraw.Draw(glass)
d.ellipse([0, 0, 63, 63], fill=BRASS)
d.ellipse([9, 9, 54, 54], fill=(255, 226, 150))
d.ellipse([16, 14, 34, 28], fill=(255, 250, 225))
glass.save(A + 'textures/entity/glass.png')

w, h = 1024, 512
cockpit = metal(1024, DARK, plates=8).crop((0, 0, w, h))
hole = Image.new('L', (w, h), 0)
ImageDraw.Draw(hole).rounded_rectangle([42, 30, w - 43, h - 62], 90, fill=255)
alpha = cockpit.getchannel('A')
alpha.paste(0, (0, 0), hole)
cockpit.putalpha(alpha)
d = ImageDraw.Draw(cockpit)
d.rounded_rectangle([42, 30, w - 43, h - 62], 90, outline=BRASS, width=9)
cockpit.save(A + 'textures/gui/cockpit.png')

lid = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
lid.paste(hatch.resize((256, 256), Image.LANCZOS), (0, 0))
m = Image.new('L', (256, 256), 0)
ImageDraw.Draw(m).ellipse([8, 8, 247, 247], fill=255)
lid.putalpha(m)
lid.save(A + 'textures/gui/lid.png')
shaft = Image.new('RGBA', (256, 256), (10, 14, 20, 255))
d = ImageDraw.Draw(shaft)
for x in (0, 232):
    shaft.paste(metal(64, STEEL).crop((0, 0, 24, 64)).resize((24, 256)), (x, 0))
for x in (80, 168):
    d.rectangle([x, 0, x + 10, 255], fill=(170, 176, 186))
for y in range(16, 256, 48):
    d.rectangle([80, y, 178, y + 9], fill=(190, 196, 206))
shaft.save(A + 'textures/gui/shaft.png')

icon = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
d = ImageDraw.Draw(icon)
d.rectangle([26, 14, 40, 28], fill=(150, 112, 30))
d.line([(33, 14), (33, 6), (40, 6)], fill=(90, 96, 104), width=3)
d.ellipse([4, 24, 58, 50], fill=(230, 172, 44), outline=(120, 84, 20), width=2)
for x in (16, 29, 42):
    d.ellipse([x, 32, x + 8, 40], fill=(170, 220, 255), outline=(90, 66, 28))
d.polygon([(58, 37), (63, 27), (63, 47)], fill=(90, 96, 104))
icon.save(A + 'textures/items/submarine.png')

# ---------- models ----------
names = {'hull': 'Kema devori', 'deck': 'Kema poli', 'porthole': 'Illyuminator', 'pipe': 'Quvurlar',
         'gear': 'Mexanizm', 'gauge': 'Asbob', 'hatch': 'Lyuk', 'helm': 'Rul'}
for n in names:
    write(A + 'blockstates/%s.json' % n, {'variants': {'normal': {'model': 'deepsea:' + n}}})
    write(A + 'models/item/%s.json' % n, {'parent': 'deepsea:block/' + n})
    if n != 'helm':
        write(A + 'models/block/%s.json' % n, {'parent': 'block/cube_all', 'textures': {'all': 'deepsea:blocks/' + n}})

def box(f, t, tex, faces=('north', 'south', 'east', 'west', 'up', 'down')):
    return {'from': f, 'to': t, 'faces': {k: {'uv': [0, 0, 16, 16], 'texture': tex} for k in faces}}
write(A + 'models/block/helm.json', {
    'parent': 'block/block',
    'textures': {'metal': 'deepsea:blocks/hull', 'wheel': 'deepsea:blocks/wheel', 'dial': 'deepsea:blocks/gauge',
                 'particle': 'deepsea:blocks/hull'},
    'elements': [box([3, 0, 6], [13, 2, 15], '#metal'), box([6, 2, 9], [10, 11, 13], '#metal'),
                 box([4, 11, 9], [12, 14, 14], '#metal'), box([5, 14, 10], [11, 15, 13], '#dial'),
                 box([7, 7, 4], [9, 9, 9], '#metal'), box([0, 0, 4], [16, 16, 4], '#wheel', ('north', 'south'))]})
write(A + 'models/item/submarine.json', {'parent': 'item/generated', 'textures': {'layer0': 'deepsea:items/submarine'}})
lang = 'itemGroup.deepsea=DeepSea\nentity.deepsea.submarine.name=Suv osti kemasi\nitem.deepsea.submarine.name=Suv osti kemasi\n'
lang += ''.join('tile.deepsea.%s.name=%s\n' % kv for kv in names.items())
write(A + 'lang/en_us.lang', lang)
write(A + 'recipes/submarine.json', {
    'type': 'minecraft:crafting_shaped', 'pattern': [' G ', 'IRI', 'III'],
    'key': {'G': {'item': 'minecraft:glass'}, 'I': {'item': 'minecraft:iron_ingot'}, 'R': {'item': 'minecraft:redstone_block'}},
    'result': {'item': 'deepsea:submarine'}})
write('src/main/resources/mcmod.info', [{'modid': 'deepsea', 'name': 'DeepSea', 'version': '1.0', 'mcversion': '1.12.2',
      'description': 'A submarine with rooms you can walk in.', 'authorList': ['Azamat']}])
write('src/main/resources/pack.mcmeta', {'pack': {'pack_format': 3, 'description': 'DeepSea'}})
