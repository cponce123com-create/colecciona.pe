# Entrenamiento del reconocedor

`entrenar.py` (con `puntos.py`, `cerebro.py` y `red.py`) genera `app/src/main/assets/coin_model.bin`. Hay que volver a ejecutarlo cuando se agrega una moneda al catálogo; la prueba `modelCoversTheWholeCatalog` falla si alguien lo olvida.

```bash
pip install -r experiments/reconocedor/requirements.txt
python experiments/reconocedor/entrenar.py            # cerca de hora y media
python experiments/reconocedor/entrenar.py 40 /tmp/x  # prueba corta, no toca la app
```

## Cómo funciona

1. **Contornos, no brillo.** Las láminas muestran monedas nuevas con fondo de espejo negro; las reales están gastadas y opacas. `relieve.c` (y su equivalente `ReliefDescriptor` en Kotlin) resume hacia dónde van los bordes del relieve en una cuadrícula de 12×12.
2. **Fotos simuladas.** Cada diseño se convierte en unas 400 fotos con luz lateral, rayones, brillos, giro, desenfoque y ruido.
3. **Análisis discriminante regularizado.** Aprende qué rasgos distinguen un diseño de otro e ignora los comunes («1 SOL», octágono, barras).
4. **Puntos distintivos.** Para cada moneda se eligen 64 lugares cuyo relieve se ve casi siempre en ella y casi nunca en las demás. Las seis candidatas más parecidas pasan esta comprobación: un punto cuenta si aparece cerca de donde debe y si su corrimiento encaja con el de los otros puntos.
5. **Red neuronal («el cerebro»).** 293 mil pesos en 8 bits, ejecutados en Kotlin puro (`CoinNet`). Se entrenó con unas 100 mil imágenes: monedas nuevas, gastadas hasta casi quedar la silueta, manchadas, con reflejo, y «ninguna» (mezclas de diseños, monedas mal orientadas y texturas). El desgaste simulado aplana lo alto, borra el detalle interior, conserva la silueta y acumula suciedad en los bordes.
6. **Certeza calibrada.** Parecido, puntos y red se juntan en una certeza de 0 a 1 que compite contra las demás candidatas y contra «no es ninguna del catálogo». Los ejemplos de «desconocida» salen de otra red que nunca vio nueve diseños.
7. **Varias tomas.** La cámara suma la evidencia de tomas seguidas.
8. **Memoria.** Cuando el usuario confirma una moneda a mano, la app guarda la huella que la red hace de esa pieza. La misma pieza ronda 0,93 de parecido; otro diseño solo pasa de 0,67 una vez de cada mil.

## Resultados

Moneda reconocida con seguridad, en condiciones de celular. «Antes» es la versión de 64 puntos sin red.

| Desgaste (simulado) | Antes, 3 tomas | Ahora, 3 tomas | Ahora, 4 tomas |
|:--|--:|--:|--:|
| Casi nueva | 93 % | 98 % | 97 % |
| Leve | 81 % | 94 % | 94 % |
| Medio | 62 % | 83 % | 87 % |
| Fuerte | 36 % | 64 % | 68 % |
| Solo Tumi de Oro, medio | 43 % | 80 % | 90 % |
| Solo Tumi de Oro, fuerte | 27 % | 60 % | 73 % |

| Otras pruebas | Antes | Ahora |
|:--|--:|--:|
| Nombres equivocados dados como seguros | 0 | 0 |
| Diseños que la red nunca vio, aceptados | 0,6 % | 0 % (de 252) |
| Mezclas artificiales de dos monedas, aceptadas | — | 23 % |

Las mezclas artificiales no existen en la realidad; se incluyen porque muestran que una pieza muy parecida a un diseño puede confundir a la red.

**Qué se probó y no ayudó:** más puntos por moneda (90 y 140), puntos menos estrictos, ajustar los puntos con las fotos del usuario y reentrenar el parecido general con más desgaste.

**Límites:** casi todo se midió con el mismo simulador que genera el entrenamiento, así que las cifras reales pueden ser menores. Solo hay dos fotos reales y se usaron para elegir ajustes, aunque no para entrenar. Lo que más mejoraría el modelo son fotos reales de monedas gastadas de cada diseño.
