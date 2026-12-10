"""Synthetic-reference baseline: research only, not validated for real camera use.

Images in both train and evaluation are derived from the same 26 catalog sources;
reported accuracy measures synthetic perturbations, not real-world generalization.
"""
from pathlib import Path
import json
import numpy as np
from PIL import Image, ImageEnhance, ImageFilter
from sklearn.linear_model import LogisticRegression

root = Path(__file__).resolve().parents[1]
files = sorted((root / 'app/src/main/res/drawable-nodpi').glob('pair_rop_*.webp'))
if len(files) != 26:
    raise SystemExit(f'Expected 26 reference images, found {len(files)}')

def features(im):
    im = np.asarray(im.convert('L').resize((48,48)), dtype=np.float32) / 255
    # Remove uniform lighting; retain local relief changes at a higher detail than 16x16.
    gx = np.diff(im, axis=1, append=im[:,-1:])
    gy = np.diff(im, axis=0, append=im[-1:,:])
    v = np.concatenate((gx.ravel(), gy.ravel()))
    return v / max(float(np.linalg.norm(v)), 1e-6)

def variations(image, rng, count):
    for _ in range(count):
        im = image.rotate(float(rng.uniform(-25,25)), resample=Image.Resampling.BILINEAR, fillcolor=128)
        im = ImageEnhance.Brightness(im).enhance(float(rng.uniform(.65,1.35)))
        im = ImageEnhance.Contrast(im).enhance(float(rng.uniform(.65,1.45)))
        if rng.random() < .4:
            im = im.filter(ImageFilter.GaussianBlur(float(rng.uniform(.2,1.1))))
        yield features(im)

train_rng = np.random.default_rng(2010)
test_rng = np.random.default_rng(2026)
X=[]; y=[]; XT=[]; yT=[]
for i,p in enumerate(files):
    with Image.open(p) as src:
        side=min(src.width//2,src.height)
        im=src.crop((0,0,side,side)).convert('L').resize((128,128))
    for a in variations(im, train_rng, 18): X.append(a); y.append(i)
    for a in variations(im, test_rng, 6): XT.append(a); yT.append(i)
model=LogisticRegression(max_iter=300, C=4, random_state=1)
model.fit(np.array(X),np.array(y))
pred=model.predict(np.array(XT))
result={'classes':len(files),'training_variants':len(y),'synthetic_test_variants':len(yT),'synthetic_top1_accuracy':float(np.mean(pred == np.array(yT))), 'limitations':'Both partitions are transformations of the same source images. No evaluation on real photographs, negatives or camera streams. Not for production.'}
print(json.dumps(result,indent=2))
