"""Fabrique le Pokémon-bouton : modèle Bedrock (relevé / enfoncé) et textures en pixel art.
Usage : python3 bouton.py bouton-abonner/src/main/resources/assets/boutonabonner. Pillow est nécessaire."""
import json, os, sys
from PIL import Image

D = 2            # 2 pixels de texture par unité du modèle
TW, TH = 128, 96 # taille de texture déclarée (unités)

GLYPHS = {
'S': ".#####. ####### ##...## ##..... ######. .###### .....## ##...## ####### .#####.",
'A': "..###.. .#####. ##...## ##...## ##...## ####### ####### ##...## ##...## ##...##",
'B': "######. ####### ##...## ##...## ######. ######. ##...## ##...## ####### ######.",
'O': ".#####. ####### ##...## ##...## ##...## ##...## ##...## ##...## ####### .#####.",
'N': "##...## ###..## ###..## ####.## ##.#.## ##.#### ##..### ##..### ##...## ##...##",
'E': "####### ####### ##..... ##..... ######. ######. ##..... ##..... ####### #######",
'R': "######. ####### ##...## ##...## ####### ######. ##.##.. ##..##. ##...## ##...##",
'U': "##...## ##...## ##...## ##...## ##...## ##...## ##...## ##...## ####### .#####.",
'V': "##...## ##...## ##...## ##...## ##...## ##...## .##.##. .##.##. ..###.. ...#...",
'I': "## ## ## ## ## ## ## ## ## ##",
"'": "## ## ## #. .. .. .. .. .. ..",
}
ACCENT = ["...###.", "..##...", "......."]

def text(img, box, s, color, shadow):
    """Écrit s au centre de la zone (x, y, largeur, hauteur), en pixels de texture."""
    glyphs = []
    for ch in s:
        accent = ch == 'É'
        rows = GLYPHS['E' if accent else ch].split()
        glyphs.append(((ACCENT if accent else ["." * len(rows[0])] * 3) + rows))
    w = sum(len(g[0]) for g in glyphs) + len(glyphs) - 1
    x0, y0 = box[0] + (box[2] - w) // 2, box[1] + (box[3] - 10) // 2 - 3
    for dy, col in ((1, shadow), (0, color)):
        x = x0
        for g in glyphs:
            for j, row in enumerate(g):
                for i, c in enumerate(row):
                    if c == '#': img.putpixel((x + i, y0 + j + dy), col)
            x += len(g[0]) + 1

def hexa(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)

class Atlas:
    """Range les cubes dans la texture (dépliage Bedrock « box UV »)."""
    def __init__(self): self.x = self.y = self.row = 0; self.faces = []
    def cube(self, origin, size, pal, inflate=0):
        w, h, d = size
        W, H = 2 * (w + d), h + d
        if self.x + W > TW: self.x, self.y, self.row = 0, self.y + self.row, 0
        u, v = self.x, self.y
        assert v + H <= TH, "texture trop petite"
        self.x += W; self.row = max(self.row, H)
        self.faces.append((u, v, w, h, d, pal))
        c = {"origin": origin, "size": size, "uv": [u, v]}
        if inflate: c["inflate"] = inflate
        return c

def fill(img, x, y, w, h, c):
    if w and h: img.paste(c, (x * D, y * D, (x + w) * D, (y + h) * D))

def paint(img, faces, pals):
    for u, v, w, h, d, name in faces:
        if name == 'texte': continue
        light, main, dark, deep = (hexa(c) for c in pals[name])
        fill(img, u + d, v, w, d, light)               # dessus
        fill(img, u + d + w, v, w, d, deep)            # dessous
        fill(img, u, v + d, 2 * (w + d), h, main)      # tour
        X, Y = u * D, (v + d) * D
        W, H = 2 * (w + d) * D, h * D
        img.paste(light, (X, Y, X + W, Y + 1 * D // 2 + 1))
        img.paste(dark, (X, Y + H - (4 if h > 8 else 1), X + W, Y + H))
        if h > 8: img.paste(deep, (X, Y + H - 1, X + W, Y + H))

RED = ("ff6b6b", "f5142d", "c00a22", "8a0418")
ROSE = ("ff7d98", "fe2c55", "cc1540", "8f0b2c")
GREY = ("c3c8d4", "8f95a5", "6b7182", "4c5161")
WHITE = ("ffffff", "fff4f0", "eccac6", "cf9f9d")
GOLD = ("ffe98a", "ffc62e", "e09a12", "a86a08")

def pill(a, cx, cy, z, w, h, depth, pal):
    """Pavé aux coins arrondis, fait de colonnes côte à côte (aucune face superposée)."""
    cols, x = [], -w / 2
    for cw, ch in ((1, h - 6), (2, h - 2), (w - 6, h), (2, h - 2), (1, h - 6)):
        cols.append(a.cube([x + cx, cy - ch / 2, z], [cw, ch, depth], pal)); x += cw
    return cols

def model(name, z):
    """name : fichier du modèle ; z : enfoncement du bouton (0 = relevé)."""
    a = Atlas(); cy = 11
    base = pill(a, 0, cy, 0, 46, 22, 4, 'socle')
    cap = pill(a, 0, cy, -6 + z, 40, 16, 6, 'bouton')
    label = a.cube([-20, cy - 8, -6.05 + z], [40, 16, 0], 'texte')
    bell = [a.cube([15, 22, -1], [6, 1, 6], 'cloche'), a.cube([16, 23, 0], [4, 4, 4], 'cloche'),
            a.cube([17, 27, 1], [2, 1, 2], 'cloche'), a.cube([17, 21, 1], [2, 1, 2], 'cloche')]
    pivot = [0, 0, 2]
    bones = [
        {"name": "bouton", "pivot": [0, 0, 0]},
        {"name": "body", "parent": "bouton", "pivot": pivot, "cubes": base},
        {"name": "poussoir", "parent": "body", "pivot": [0, cy, 0], "cubes": cap + [label]},
        {"name": "cloche", "parent": "body", "pivot": [18, 22, 2], "cubes": bell, "rotation": [0, 0, -10]},
    ]
    for loc, p, key in (("locator_head", [0, 22, 0], ["head", "physical", "special"]), ("locator_middle", [0, cy, 0], ["middle"]),
                        ("locator_target", [0, cy, -8], ["target"]), ("locator_root", [0, 0, 0], ["root"]), ("locator_top", [0, 24, 0], ["top"])):
        bones.append({"name": loc, "parent": "body", "pivot": p, "locators": {k: p for k in key}})
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry." + name, "texture_width": TW, "texture_height": TH,
        "visible_bounds_width": 5, "visible_bounds_height": 4, "visible_bounds_offset": [0, 1, 0]}, "bones": bones}]}
    return geo, a.faces

def texture(faces, face_pal, label):
    img = Image.new('RGBA', (TW * D, TH * D), (0, 0, 0, 0))
    paint(img, faces, {'socle': WHITE, 'bouton': face_pal, 'cloche': GOLD})
    u, v, w, h, d, _ = next(f for f in faces if f[5] == 'texte')
    text(img, (u * D, v * D, w * D, h * D), label, (255, 255, 255, 255), hexa(face_pal[3]))
    return img

def main(out):
    geo, tex = f"{out}/bedrock/pokemon/models/bouton", f"{out}/textures/pokemon/bouton"
    os.makedirs(geo, exist_ok=True); os.makedirs(tex, exist_ok=True)
    for name, z in (("bouton", 0), ("bouton_enfonce", 4)):
        g, faces = model(name, z)
        json.dump(g, open(f"{geo}/{name}.geo.json", "w"), indent=1)
    for file, pal, label in (("abonner", RED, "S'ABONNER"), ("abonner_ok", GREY, "ABONNÉ"),
                             ("suivre", ROSE, "SUIVRE"), ("suivre_ok", GREY, "SUIVI")):
        img = texture(faces, pal, label)
        img.save(f"{tex}/{file}.png")
        # Le texte seul, posé par-dessus en lumineux : lisible même à l'ombre ou de nuit
        only = Image.new('RGBA', img.size, (0, 0, 0, 0))
        u, v, w, h, d, _ = next(f for f in faces if f[5] == 'texte')
        box = (u * D, v * D, (u + w) * D, (v + h) * D)
        zone = img.crop(box)
        zone.putdata([p if p == (255, 255, 255, 255) else (0, 0, 0, 0) for p in zone.get_flattened_data()])
        only.paste(zone, box)
        only.save(f"{tex}/{file}_texte.png")

if __name__ == '__main__': main(sys.argv[1])
