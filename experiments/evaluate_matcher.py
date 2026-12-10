#!/usr/bin/env python3
"""Evaluate an offline 16x16 grayscale baseline, not the Android live scanner.

Requires Pillow: python -m pip install Pillow
Uses leave-one-file-out. Reports uncalibrated nearest-neighbor scores, not probabilities.
"""
import argparse
import collections
import math
from pathlib import Path

try:
    from PIL import Image, ImageOps
except ImportError:
    raise SystemExit('Instala Pillow: python -m pip install Pillow')

EXT = {'.jpg', '.jpeg', '.png', '.webp'}

def feature(path):
    with Image.open(path) as image:
        image = ImageOps.fit(image.convert('L'), (16, 16))
        values = list(image.getdata())
    mean = sum(values) / len(values)
    centered = [v - mean for v in values]
    norm = math.sqrt(sum(v * v for v in centered))
    return [v / norm for v in centered] if norm else [0.0] * len(values)

def rank(query, references, exclude=None):
    by_id = {}
    for path, coin_id, vector in references:
        if path == exclude:
            continue
        score = sum(a * b for a, b in zip(query, vector))
        by_id[coin_id] = max(by_id.get(coin_id, -2.0), score)
    return sorted(by_id.items(), key=lambda pair: (-pair[1], pair[0]))

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--eval', type=Path, default=Path('eval'))
    parser.add_argument('--threshold', type=float, help='Umbral experimental para falsos positivos; debe calibrarse con datos separados')
    args = parser.parse_args()
    refs, negatives = [], []
    for folder in sorted(args.eval.iterdir()) if args.eval.is_dir() else []:
        if not folder.is_dir():
            continue
        for path in sorted(folder.iterdir()):
            if path.suffix.lower() not in EXT:
                continue
            try:
                vec = feature(path)
                (negatives if folder.name == 'non_coin' else refs).append((path, folder.name, vec))
            except (OSError, ValueError) as exc:
                print(f'Imagen omitida {path}: {exc}')
    by_coin = collections.Counter(coin for _, coin, _ in refs)
    eligible = [item for item in refs if by_coin[item[1]] >= 2]
    if not eligible:
        print('Sin resultados: se requieren al menos dos fotos por moneda. No se ha medido la exactitud.')
        return
    top1 = top3 = 0
    confusion = collections.Counter()
    for path, coin, vec in eligible:
        candidates = rank(vec, refs, exclude=path)
        ids = [key for key, _ in candidates]
        top1 += bool(ids and ids[0] == coin)
        top3 += coin in ids[:3]
        if ids:
            confusion[(coin.split('-')[0], ids[0].split('-')[0])] += 1
    print(f'Fotos: {len(eligible)}; top-1: {top1 / len(eligible):.1%}; top-3: {top3 / len(eligible):.1%}')
    print('Matriz por serie (real, predicha, cantidad):')
    for (actual, predicted), count in sorted(confusion.items()):
        print(f'{actual}, {predicted}, {count}')
    if args.threshold is None:
        print('Falsos positivos: no calculados; proporciona --threshold calibrado por separado.')
    elif not negatives:
        print('Falsos positivos: no calculados; agrega fotos en eval/non_coin/.')
    else:
        positives = sum(bool((scores := rank(vec, refs)) and scores[0][1] >= args.threshold) for _, _, vec in negatives)
        print(f'Falsos positivos en objetos: {positives}/{len(negatives)} ({positives / len(negatives):.1%})')
    print('Esta evaluación es una línea base Python; no mide el algoritmo Android ni exactitud en cámara.')

if __name__ == '__main__':
    main()
