"""Comprueba la lista de monedas nuevas antes de publicarla. Uso: revisar_catalogo.py <nueva> <publicada>"""
import hashlib, json, pathlib, re, sys

nueva, publicada = map(pathlib.Path, sys.argv[1:3])
lista = json.loads((nueva / "novedades.json").read_text("utf8")); antes = json.loads((publicada / "novedades.json").read_text("utf8"))
fallos = []
if lista["version"] <= antes["version"]: fallos.append(f"sube el número de version: ya se publicó la {antes['version']}")
ids = [m["id"] for m in lista["coins"]]
if len(ids) != len(set(ids)): fallos.append("hay monedas repetidas")
fallos += [f"{m['id']}: ya no está, y alguien puede tenerla en su colección" for m in antes["coins"] if m["id"] not in ids]
for m in lista["coins"]:
    faltan = [c for c in ("name", "region", "year", "number", "date", "description", "source", "specs") if not m.get(c)]
    if faltan: fallos.append(f"{m['id']}: falta {', '.join(faltan)}")
    if not re.fullmatch(r"[a-z]{3}-[0-9]{2,3}", m["id"]): fallos.append(f"{m['id']}: código inválido")
    if not str(m.get("source", "")).startswith("https://"): fallos.append(f"{m['id']}: la fuente debe empezar con https://")
for f in [m["image"] for m in lista["coins"] if m.get("image")] + [f for f in [lista.get("model")] if f]:
    ruta = nueva / f["file"]
    if not ruta.is_file(): fallos.append(f"{f['file']}: no está en la carpeta")
    elif hashlib.sha256(ruta.read_bytes()).hexdigest() != f["sha256"]: fallos.append(f"{f['file']}: la huella no coincide")
if fallos: sys.exit("No se publicó:\n- " + "\n- ".join(fallos))
print(f"Lista {lista['version']} correcta: {len(ids)} monedas")
