# Entrenamiento del reconocedor

`entrenar.py` (con `puntos.py`) genera `app/src/main/assets/coin_model.bin`. Hay que volver a ejecutarlo cuando se agrega una moneda al catálogo; la prueba `modelCoversTheWholeCatalog` falla si alguien lo olvida.

```bash
pip install -r experiments/reconocedor/requirements.txt
python experiments/reconocedor/entrenar.py
```

## Cómo funciona

1. **Contornos, no brillo.** Las láminas muestran monedas nuevas con fondo de espejo negro; las reales están gastadas y opacas. `relieve.c` (y su equivalente `ReliefDescriptor` en Kotlin) resume hacia dónde van los bordes del relieve en una cuadrícula de 12×12.
2. **Fotos simuladas.** Cada diseño se convierte en unas 400 fotos con luz lateral, rayones, brillos, giro, desenfoque y ruido.
3. **Análisis discriminante regularizado.** Aprende qué rasgos distinguen un diseño de otro e ignora los comunes («1 SOL», octágono, barras).
4. **Puntos distintivos.** Para cada moneda se eligen 64 lugares cuyo relieve se ve casi siempre en ella y casi nunca en las demás. Las seis candidatas más parecidas pasan esta comprobación: un punto cuenta si aparece cerca de donde debe y si su corrimiento encaja con el de los otros puntos.
5. **Certeza calibrada.** El parecido general y los puntos se juntan en una certeza de 0 a 1 que compite contra las demás candidatas y contra «no es ninguna del catálogo».
6. **Varias tomas.** La cámara suma la evidencia de tomas seguidas, porque una sola puede tener reflejo o desenfoque.

## Resultados

Fotos en condiciones de celular: giro, poca resolución, desenfoque, luz despareja y ruido. «Segura» es cuando la app da el nombre sin pedir ayuda.

| Prueba | Solo parecido, 1 toma | Con puntos, 1 toma | Con puntos, 3 tomas |
|:--|--:|--:|--:|
| Foto real de Luna Pizarro, segura | 42 % | 75 % | 95 % |
| Foto real de Suri, segura | 100 % | 99 % | 100 % |
| Simuladas muy gastadas, segura | 59 % | 82 % | 83 % |
| Errores entre las seguras | 0 | 0 | 0 |
| Diseños ajenos al catálogo aceptados | 6 % | 0,3 % | 0,6 % |

Las columnas de una toma piden 90 % de certeza y la de tres tomas, 95 %. Las filas simuladas no usan el mismo lote en cada columna, así que sirven de orientación.

**Qué se probó y no ayudó:** más puntos por moneda (90 y 140), puntos menos estrictos y ajustar los puntos con las fotos del usuario. Las fotos confirmadas siguen ajustando el parecido general.

**Límites:** solo hay dos fotos reales y se usaron para elegir ajustes, aunque no para entrenar. «Cero errores» es sobre unos cientos de fotos simuladas, no una garantía. Lo que más mejoraría el modelo son fotos reales de cada diseño.
