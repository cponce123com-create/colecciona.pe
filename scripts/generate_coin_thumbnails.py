#!/usr/bin/env python3
"""Genera vistas previas de 256 px en build/ sin modificar los originales.

Requiere Pillow. Las miniaturas heredarán las restricciones de las imágenes de origen.
"""
import re
from pathlib import Path
from PIL import Image

root = Path(__file__).resolve().parents[1]
source = root / 'app/src/main/res/drawable-nodpi'
out = root / 'build/generated/coin-thumbnails'
out.mkdir(parents=True, exist_ok=True)
manifest = (root / 'app/src/main/java/pe/colecciona/app/PairImages.kt').read_text(encoding='utf-8')
entries = re.findall(r'"([a-z]+-\d+)"\s+to\s+Item\(R\.drawable\.(pair_[a-z0-9_]+)', manifest)
for coin_id, name in entries:
    path = source / (name + '.webp')
    with Image.open(path) as im:
        side = min(im.width // 2, im.height)
        crop = im.crop((0, 0, side, side)).convert('RGB')
        crop.thumbnail((256, 256), Image.Resampling.LANCZOS)
        crop.save(out / (coin_id + '.webp'), 'WEBP', quality=88, method=6)

fauna = [(54,124),(337,126),(615,126),(890,126),(68,449),(350,449),(622,449),(894,449),(336,758),(622,758)]
with Image.open(source / 'fauna_referencias.webp') as im:
    for i,(x,y) in enumerate(fauna, 1):
        im.crop((x,y,x+252,y+252)).convert('RGB').save(out / f'fau-{i:02}.webp', 'WEBP', quality=88, method=6)
with Image.open(source / 'bcrp_mujeres.jpg') as im:
    for i in range(3):
        im.crop((i*220,0,(i+1)*220,220)).convert('RGB').save(out / f'muj-{i+1:02}.webp', 'WEBP', quality=88, method=6)
print(f'{len(entries)+len(fauna)+3} miniaturas en {out}')

# El APK almacena todas las miniaturas derivadas en un solo recurso versionado.
import zipfile
bundle = root / 'app/src/main/assets/coin_thumbnails.zip'
with zipfile.ZipFile(bundle, 'w', compression=zipfile.ZIP_STORED) as archive:
    for path in sorted(out.glob('*.webp')):
        archive.write(path, path.name)
print(f'Paquete: {bundle}')
