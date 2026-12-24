# Entrenamiento del reconocedor

`entrenar.py` genera `app/src/main/assets/coin_model.bin`. Hay que volver a ejecutarlo cuando se agrega una moneda al catálogo; la prueba `modelCoversTheWholeCatalog` falla si alguien lo olvida.

```bash
pip install -r experiments/reconocedor/requirements.txt
python experiments/reconocedor/entrenar.py
```

## Cómo funciona

1. **Contornos, no brillo.** Las láminas muestran monedas nuevas con fondo de espejo negro; las reales están gastadas y opacas. `relieve.c` (y su equivalente `ReliefDescriptor` en Kotlin) resume hacia dónde van los bordes del relieve en una cuadrícula de 12×12.
2. **Fotos simuladas.** Cada diseño se convierte en unas 400 fotos con luz lateral, rayones, brillos, giro, desenfoque y ruido.
3. **Análisis discriminante regularizado.** Aprende qué rasgos distinguen un diseño de otro e ignora los comunes («1 SOL», octágono, barras).

## Resultados

| Prueba | Antes (16×16) | Ahora |
|:--|--:|--:|
| Foto real de Luna Pizarro: puesto de la correcta | 66 de 75 | 1 |
| Foto real de Suri: puesto de la correcta | 73 de 75 | 1 |
| Fotos simuladas: la correcta en primer lugar | 4 % | 97 % |
| Simuladas marcadas como seguras | — | 92 % |
| Error entre las seguras | — | 0,1 % |
| Diseños ajenos al catálogo aceptados por error | — | 6 % |

«Antes» se midió con el catálogo completo; «ahora», con los 56 diseños de 1 sol, que es la opción por defecto. Con las 75 fichas, una versión previa del modelo acertó el 93 % de las simuladas.

**Límites:** solo hay dos fotos reales y son capturas de pantalla. Las cifras simuladas sirven para comparar versiones, no como precisión en el teléfono. Las dos fotos no se usaron para entrenar, pero sí para elegir la regularización, así que no son una prueba del todo independiente.
