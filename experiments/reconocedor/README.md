# Entrenamiento del reconocedor

`entrenar.py` (con `puntos.py`, `cerebro.py` y `red.py`) genera `app/src/main/assets/coin_model.bin`. Hay que volver a ejecutarlo cuando se agrega una moneda al catálogo; la prueba `modelCoversTheWholeCatalog` falla si alguien lo olvida.

```bash
pip install -r experiments/reconocedor/requirements.txt
python experiments/reconocedor/entrenar.py            # cerca de hora y media
python experiments/reconocedor/entrenar.py 40 /tmp/x  # prueba corta, no toca la app
python experiments/reconocedor/reales.py copia1.zip copia2.zip nombres.json    # después: enseña con fotos reales y genera el modelo final
```

## Fotos reales

`reales.py` recibe el ZIP de «Exportar copia con fotos», quita repetidas, endereza cada moneda, deja una hoja para revisar los nombres a ojo (el aviso automático no detectó las dos etiquetas equivocadas de este lote) y afina las tres etapas. Las fotos son de su dueño y **no se guardan en el repositorio**. El modelo actual usa 103 fotos de 47 diseños, más `esp-01`, que se aprendió solo de fotos porque no tiene lámina.

Examen con 57 fotos reales que la red de examen no vio (una sola toma):

| | Antes | Con fotos reales y segundo vistazo |
|:--|--:|--:|
| 38 fotos de 16 diseños sin ninguna foto real en el entrenamiento, seguras | 66 % | 79 % |
| 19 fotos distintas de diseños que sí tenían otra foto, seguras | 58 % | 84 % |
| Nombres equivocados dados como seguros | 0 | 0 |
| Fotos reales de diseños quitados de la red, aceptadas por error | — | 0 de 12 |

El modelo publicado se entrenó después con todas las fotos, así que ya no se puede examinar con ellas. En monedas simuladas muy gastadas la seguridad en una toma bajó un poco (de 56 % a 44 %): se priorizó lo que mejora con fotos reales. Las fotos vienen de un solo celular, y muchas etiquetas partieron de lo que la propia app sugirió.

### Segundo lote: 134 fotos nuevas (24 de diciembre de 2026)

Se examinó con 132 de ellas, partidas en dos mitades: cada red se midió solo con la mitad que no vio. Se excluyeron dos fotos de una Estela de Raimondi cuyo dibujo no coincide con el oficial y se corrigió una etiqueta.

| Una sola toma | Modelo anterior | Solo afinar | Afinar y promediar (publicado) |
|:--|--:|--:|--:|
| Nombre correcto | 128 | 130 | 130 |
| Reconocidas con seguridad | 117 | 121 | 119 |
| Nombre equivocado dado como seguro | 0 | 1 | 0 |
| Fotos de diseños quitados de la red, aceptadas por error (de 27) | 0 | 2 | 1 |

La mejora es pequeña: con este número de fotos, dos aciertos más pueden ser azar. Afinar sin más reconocía algo mejor, pero inventaba más nombres; por eso `promediar` mezcla la red nueva (35 %) con la que ya usaba la app. Cada diseño pesa parecido en el entrenamiento aunque tenga más fotos.

## Cómo funciona

1. **Contornos, no brillo.** Las láminas muestran monedas nuevas con fondo de espejo negro; las reales están gastadas y opacas. `relieve.c` (y su equivalente `ReliefDescriptor` en Kotlin) resume hacia dónde van los bordes del relieve en una cuadrícula de 12×12.
2. **Fotos simuladas.** Cada diseño se convierte en unas 400 fotos con luz lateral, rayones, brillos, giro, desenfoque y ruido.
3. **Análisis discriminante regularizado.** Aprende qué rasgos distinguen un diseño de otro e ignora los comunes («1 SOL», octágono, barras).
4. **Puntos distintivos.** Para cada moneda se eligen 64 lugares cuyo relieve se ve casi siempre en ella y casi nunca en las demás. Las seis candidatas más parecidas pasan esta comprobación: un punto cuenta si aparece cerca de donde debe y si su corrimiento encaja con el de los otros puntos.
5. **Red neuronal («el cerebro»).** 293 mil pesos en 8 bits, ejecutados en Kotlin puro (`CoinNet`). Se entrenó con unas 100 mil imágenes: monedas nuevas, gastadas hasta casi quedar la silueta, manchadas, con reflejo, y «ninguna» (mezclas de diseños, monedas mal orientadas y texturas). El desgaste simulado aplana lo alto, borra el detalle interior, conserva la silueta y acumula suciedad en los bordes.
6. **Certeza calibrada.** Parecido, puntos y red se juntan en una certeza de 0 a 1 que compite contra las demás candidatas y contra «no es ninguna del catálogo». Los ejemplos de «desconocida» salen de otra red que nunca vio nueve diseños.
7. **Segundo vistazo.** Si queda en duda, la red prueba la moneda en 36 giros y afina los dos mejores. Muchas dudas eran monedas conocidas cuyo giro se adivinó mal.
8. **Varias tomas.** La cámara suma la evidencia de tomas seguidas.
9. **Memoria.** Cuando el usuario confirma una moneda a mano, la app guarda la huella que la red hace de esa pieza. La misma pieza ronda 0,93 de parecido; otro diseño solo pasa de 0,67 una vez de cada mil.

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

**Límites:** casi todo se midió con el mismo simulador que genera el entrenamiento, así que las cifras reales pueden ser menores. Las tablas de esta sección son de la versión anterior a las fotos reales.
