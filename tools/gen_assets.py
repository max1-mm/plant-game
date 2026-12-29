"""Draws every plant texture and writes its models. Edit PLANTS, then run: python3 tools/gen_assets.py"""
import json, os, random, shutil
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
A = os.path.join(ROOT, 'assets', 'plantgame')

# name: (shape, skin colour, detail colour, pattern, leaf colour, leaf style)
PLANTS = {
 'potato': ('root', (196,154,92), (130,92,48), 'spots', (72,140,52), 'broad'),
 'carrot': ('root', (240,128,24), (190,84,8), 'bands', (60,160,60), 'feather'),
 'tomato': ('bush', (222,44,34), (255,140,120), 'shine', (62,128,48), 'broad'),
 'beetroot': ('root', (140,24,60), (90,8,40), 'bands', (66,130,56), 'redstem'),
 'onion': ('root', (214,170,96), (245,225,170), 'stripes', (110,170,70), 'blades'),
 'mushrooms': ('mushroom', (176,116,78), (236,220,196), 'spots', (150,128,104), 'tufts'),
 'strawberry': ('bush', (226,30,60), (255,226,110), 'seeds', (48,140,52), 'broad'),
 'blueberry': ('bush', (66,86,180), (150,170,240), 'shine', (70,124,72), 'small'),
 'blackberry': ('bush', (44,20,56), (130,80,150), 'bumps', (52,108,46), 'small'),
 'pepper': ('bush', (40,170,50), (150,230,120), 'stripes', (56,132,44), 'broad'),
 'garlic': ('root', (236,232,220), (176,150,180), 'stripes', (130,176,96), 'blades'),
 'watermelon': ('gourd', (50,134,44), (24,78,26), 'stripes', (80,148,56), 'broad'),
 'pumpkin': ('gourd', (232,132,20), (168,86,6), 'stripes', (74,134,44), 'broad'),
 'sweet_potato': ('root', (184,80,90), (232,140,80), 'spots', (90,120,60), 'redstem'),
 'olives': ('bush', (112,132,34), (60,48,62), 'spots', (126,156,116), 'small'),
 'eggplant': ('bush', (86,30,112), (180,120,210), 'shine', (80,118,84), 'broad'),
 'bamboo': ('bamboo', (120,180,48), (70,120,24), 'bands', (90,170,50), 'blades'),
 'kiwi': ('bush', (134,100,56), (150,210,60), 'fuzz', (60,130,62), 'small'),
 'dragon_fruit': ('cactus', (236,40,138), (130,220,90), 'scales', (46,150,90), 'tufts'),
 'coconut': ('palm', (120,78,40), (176,130,82), 'fuzz', (54,150,46), 'feather'),
 'carolina_reaper': ('bush', (198,6,6), (255,110,10), 'bumps', (44,100,40), 'small'),
 'pineapple': ('pineapple', (232,178,28), (150,92,10), 'lattice', (78,140,96), 'blades'),
 'thelmathorn': ('thorn', (170,12,50), (255,190,70), 'scales', (58,30,48), 'thorns'),
}
GOLD = ((250,200,40), (255,244,160))

def shade(c, k): return tuple(max(0, min(255, int(v * k))) for v in c) + (255,)

def save(img, *path):
    f = os.path.join(A, *path); os.makedirs(os.path.dirname(f), exist_ok=True); img.save(f)

def dump(data, *path):
    f = os.path.join(*path); os.makedirs(os.path.dirname(f), exist_ok=True)
    with open(f, 'w') as out: json.dump(data, out, separators=(',', ':'))

def skin(colour, detail, pattern, rng):
    img = Image.new('RGBA', (16, 16))
    for x in range(16):
        for y in range(16):
            c = shade(colour, rng.uniform(.9, 1.08))
            if pattern == 'stripes' and x % 4 == 0: c = shade(detail, 1)
            if pattern == 'bands' and y % 5 == 2 and rng.random() < .8: c = shade(detail, 1)
            if pattern == 'spots' and rng.random() < .09: c = shade(detail, 1)
            if pattern == 'seeds' and x % 4 == (y // 3 * 2) % 4 and y % 3 == 1: c = shade(detail, 1)
            if pattern == 'bumps' and x % 3 == 0 and y % 3 == 0: c = shade(detail, 1)
            if pattern == 'fuzz' and rng.random() < .3: c = shade(colour, rng.choice([.7, 1.3]))
            if pattern == 'scales' and (x + y % 8 // 4 * 4) % 8 in (0, 1) and y % 4 == 0: c = shade(detail, 1)
            if pattern == 'lattice' and ((x + y) % 5 == 0 or (x - y) % 5 == 0): c = shade(detail, 1)
            if pattern == 'shine' and 2 <= x <= 4 and 2 <= y <= 5: c = shade(detail, 1)
            img.putpixel((x, y), c)
    return img

def leaf(colour, style, rng):
    img = Image.new('RGBA', (16, 16)); d = ImageDraw.Draw(img)
    for i, x in enumerate((3, 8, 13)):
        top = rng.randint(1, 4)
        d.line([(8, 15), (x, top + 3)], fill=shade((140,40,60) if style == 'redstem' else colour, .7))
        if style in ('broad', 'redstem'): d.ellipse([x - 3, top, x + 2, top + 6], fill=shade(colour, 1 - .08 * i))
        elif style == 'small':
            for y in range(top, 14, 4): d.ellipse([x - 2, y, x + 1, y + 2], fill=shade(colour, rng.uniform(.85, 1.15)))
        elif style == 'blades': d.line([(8, 15), (x, top)], fill=shade(colour, 1), width=2)
        elif style == 'tufts': d.line([(x, 15), (x + rng.randint(-1, 1), 11)], fill=shade(colour, 1))
        else:
            d.line([(8, 15), (x, top)], fill=shade(colour, .8))
            for k in range(2, 13, 2):
                px = 8 + (x - 8) * k // 14; py = 15 - (15 - top) * k // 14
                d.line([(px - 2, py - 1), (px, py), (px + 2, py - 1)], fill=shade(colour, 1.1))
    return img

def icon(shape, texture):
    mask = Image.new('L', (16, 16)); d = ImageDraw.Draw(mask)
    if shape == 'mushroom': d.pieslice([2, 2, 13, 13], 180, 360, fill=255); d.rectangle([6, 7, 9, 13], fill=255)
    elif shape == 'bamboo': d.rectangle([4, 1, 6, 14], fill=255); d.rectangle([9, 3, 11, 15], fill=255)
    elif shape == 'pineapple': d.ellipse([4, 5, 11, 15], fill=255); d.polygon([(5,5),(4,0),(8,3),(11,0),(10,5)], fill=255)
    elif shape == 'root': d.polygon([(3,4),(12,4),(12,8),(8,15),(3,8)], fill=255); d.line([(7,4),(5,1)], fill=255); d.line([(8,4),(11,1)], fill=255)
    elif shape == 'gourd': d.ellipse([1, 3, 14, 14], fill=255); d.line([(8, 3), (9, 1)], fill=255, width=2)
    elif shape in ('cactus', 'thorn'): d.ellipse([3, 3, 12, 13], fill=255); [d.polygon([p, (8, 8), (p[0] + 2, p[1] + 2)], fill=255) for p in ((1,1),(12,1),(1,10),(12,11))]
    else: d.ellipse([3, 3, 12, 13], fill=255); d.line([(8, 3), (10, 1)], fill=255)
    out = Image.new('RGBA', (16, 16)); out.paste(texture, (0, 0), mask); return out

def box(a, b, tex):
    return {'from': list(a), 'to': list(b), 'faces': {f: {'uv': [0,0,16,16], 'texture': '#' + tex}
            for f in ('north','south','east','west','up','down')}}

def cross(tex, h, w=14, y=0):
    lo, hi = 8 - w / 2, 8 + w / 2
    return [{'from': [lo, y, 8], 'to': [hi, y + h, 8], 'shade': False,
             'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': a},
             'faces': {f: {'uv': [0,0,16,16], 'texture': '#' + tex} for f in ('north','south')}} for a in (45, -45)]

def cube(x, y, z, s, tex='skin', h=None):
    h = h or s
    return box((x - s/2, y, z - s/2), (x + s/2, y + h, z + s/2), tex)

# bush fruit (width, height), so lookalike bushes differ
FRUIT = {'tomato': (4.5, 4), 'strawberry': (3, 4), 'blueberry': (2.5, 2.5), 'blackberry': (3, 3.8),
         'pepper': (2.8, 5.5), 'eggplant': (3.5, 6.5), 'olives': (2, 3), 'kiwi': (3.5, 4.5), 'carolina_reaper': (2.2, 4.5)}

def shape_parts(shape, age, name):
    if age == 0: return cross('leaf', 5, 6)
    f = {1: 0, 2: .6, 3: 1}[age]   # fruit scale
    g = {1: .6, 2: .85, 3: 1}[age] # plant scale
    if shape == 'root':
        out = cross('leaf', 13 * g)
        if f: out += [cube(x, 0, z, 4 * f, h=4.5 * f) for x, z in ((4,5), (11,4), (8,11.5))]
    elif shape == 'bush':
        out = cross('leaf', 15 * g)
        w, h = FRUIT.get(name, (3.5, 3.5))
        if f: out += [cube(x, y, z, w * f, h=h * f) for x, y, z in ((4,5,5), (12,7,6), (6,9,12), (10,3,12), (9,11,4))]
    elif shape == 'gourd':
        out = cross('leaf', 7 * g)
        if f: out += [cube(8, 0, 8, 12 * f, h=10 * f), cube(8, 10 * f, 8, 2, 'leaf_solid', 2)]
    elif shape == 'mushroom':
        out = cross('leaf', 4)
        for x, z, s in ((5,5,1), (11,8,.75), (6,12,.55)):
            k = g * s
            out += [cube(x, 0, z, 2.5 * k, 'stem', 7 * k), cube(x, 7 * k, z, 7 * k, h=3 * k)]
    elif shape == 'bamboo':
        out = []
        for x, z, h in ((5,6,24), (10,10,29), (11,4,18)):
            out += [cube(x, 0, z, 2.2, h=h * g)] + cross('leaf', 6, 7, h * g - 4)
    elif shape == 'cactus':
        out = [cube(8, 0, 8, 4, 'leaf_solid', 16 * g)]
        out += [box((3, 8*g, 7), (6, 10*g, 9), 'leaf_solid'), box((3, 10*g, 7), (5, 15*g, 9), 'leaf_solid'),
                box((10, 5*g, 7), (13, 7*g, 9), 'leaf_solid'), box((11, 7*g, 7), (13, 12*g, 9), 'leaf_solid')]
        if f: out += [cube(x, y*g, 8, 5 * f, h=6 * f) for x, y in ((4,15), (12,12), (8,16))]
    elif shape == 'palm':
        top = 22 * g
        out = [cube(8, 0, 8, 3.5, 'stem', top)] + cross('leaf', 11, 16, top - 2)
        if f: out += [cube(x, top - 6, z, 4.5 * f) for x, z in ((5,8), (11,7), (8,11))]
    elif shape == 'pineapple':
        out = cross('leaf', 8 * g)
        if f: out += [cube(8, 3, 8, 7.5 * f, h=11 * f)] + cross('leaf', 8 * f, 9 * f, 3 + 10 * f)
    else: # thorn
        out = cross('leaf', 16 * g) + [cube(8, 0, 8, 2.5, 'stem', 18 * g)]
        if f: out += [cube(8, 18 * g, 8, 8 * f, h=7 * f)] + cross('bloom', 12 * f, 16 * f, 16 * g)
    return out

def scaled(element, k):
    def pt(p): return [round(max(-16, min(32, v)), 2) for v in (8 + (p[0]-8)*k, p[1]*k, 8 + (p[2]-8)*k)]
    e = dict(element, **{'from': pt(element['from']), 'to': pt(element['to'])})
    if 'rotation' in e: e['rotation'] = dict(e['rotation'], origin=pt(e['rotation']['origin']))
    return e

shutil.rmtree(os.path.join(ROOT, 'assets'), ignore_errors=True)
lang = {}
for name, (shape, colour, detail, pattern, leaf_colour, style) in PLANTS.items():
    rng = random.Random(name)
    save(leaf(leaf_colour, style, rng), 'textures', 'block', name + '_leaf.png')
    save(skin(leaf_colour, tuple(int(v * .7) for v in leaf_colour), 'spots', rng), 'textures', 'block', name + '_leaf_solid.png')
    fruit = skin(colour, detail, pattern, rng)
    save(fruit, 'textures', 'block', name + '_skin.png')
    save(skin(*GOLD, pattern, rng), 'textures', 'block', name + '_gold.png')
    save(icon(shape, fruit), 'textures', 'item', name + '.png')
    dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'plantgame:item/' + name}}, A, 'models', 'item', name + '.json')
    dump({'model': {'type': 'minecraft:model', 'model': 'plantgame:item/' + name}}, A, 'items', name + '.json')
    parts = []
    for age in range(4):
        for gilded in (False, True):
            for size, k in enumerate((1, 1.2, 1.45)):
                model = f'{name}_{age}_{size}{"_gold" if gilded else ""}'
                t = {n: f'plantgame:block/{name}_{n}' for n in ('leaf', 'leaf_solid')}
                t['skin'] = f'plantgame:block/{name}_{"gold" if gilded else "skin"}'
                t['stem'] = 'plantgame:block/stem'
                t['bloom'] = 'plantgame:block/bloom'
                t['particle'] = t['skin']
                dump({'ambientocclusion': False, 'textures': t,
                      'elements': [scaled(e, k) for e in shape_parts(shape, age, name)]}, A, 'models', 'block', model + '.json')
                parts.append({'when': {'age': str(age), 'gilded': str(gilded).lower(), 'size': str(size)},
                              'apply': {'model': 'plantgame:block/' + model}})
    for m in ('warped', 'fertilized', 'chance'):
        parts.append({'when': {m: 'true'}, 'apply': {'model': 'plantgame:block/overlay_' + m}})
    dump({'multipart': parts}, A, 'blockstates', name + '.json')
    lang['block.plantgame.' + name] = name.replace('_', ' ').title()
dump(lang, A, 'lang', 'en_us.json')

rng = random.Random(1)
save(skin((214,196,160), (170,150,118), 'stripes', rng), 'textures', 'block', 'stem.png')
bloom = Image.new('RGBA', (16, 16)); d = ImageDraw.Draw(bloom)
for p in ((8,0), (15,4), (13,14), (3,14), (0,4)): d.polygon([p, (6,9), (10,7)], fill=(255,60,90,255))
d.ellipse([6, 6, 10, 10], fill=(255,200,80,255)); save(bloom, 'textures', 'block', 'bloom.png')

def sparkle(colour, points):
    img = Image.new('RGBA', (16, 16)); d = ImageDraw.Draw(img)
    for x, y in points:
        d.line([(x - 1, y), (x + 1, y)], fill=colour); d.line([(x, y - 1), (x, y + 1)], fill=colour)
    return img

save(sparkle((180,60,255,255), ((2,3), (12,1), (6,8), (14,10), (3,13), (10,14))), 'textures', 'block', 'overlay_warped.png')
save(sparkle((80,240,255,255), ((8,2), (1,8), (13,6), (7,13))), 'textures', 'block', 'overlay_chance.png')
soil = Image.new('RGBA', (16, 16))
for _ in range(34): soil.putpixel((rng.randrange(16), rng.randrange(16)), rng.choice([(240,240,230,255), (130,220,90,255)]))
save(soil, 'textures', 'block', 'overlay_fertilized.png')

def overlay(name, elements):
    t = 'plantgame:block/overlay_' + name
    dump({'ambientocclusion': False, 'textures': {'o': t, 'particle': t}, 'elements': elements},
         A, 'models', 'block', 'overlay_' + name + '.json')

overlay('warped', cross('o', 18, 16))
overlay('chance', [dict(e, rotation=dict(e['rotation'], angle=a)) for e, a in zip(cross('o', 16, 16, 4), (22.5, -22.5))])
overlay('fertilized', [{'from': [0, 0.1, 0], 'to': [16, 0.1, 16], 'faces': {'up': {'uv': [0,0,16,16], 'texture': '#o'}}}])
dump({'values': ['plantgame:' + n for n in PLANTS]}, ROOT, 'data', 'minecraft', 'tags', 'block', 'maintains_farmland.json')
print(len(PLANTS), 'plants written')
