# Escáner: diseño, medición y límites

## Qué fallaba

El comparador anterior reducía la moneda a 16×16 píxeles y comparaba brillos. Las referencias son monedas nuevas con fondo de espejo negro y las del usuario están gastadas, con fondo claro: en las dos fotos reales disponibles, la moneda correcta quedaba en los puestos 66 y 73 de 75. Además, la foto usaba un detector genérico de objetos limitado a cinco.

## Cómo funciona ahora

1. `CircleFinder` busca bordes circulares. En una foto admite hasta 60 y aprovecha que las monedas de un mismo valor miden igual.
2. `ReliefDescriptor` describe la dirección de los contornos y prueba 60 giros con ajuste fino.
3. `CoinClassifier` compara con el modelo de `coin_model.bin` y elige las seis más parecidas.
4. `CoinNet`, una red neuronal pequeña entrenada con monedas nuevas y gastadas, da su opinión sobre la imagen con el contraste igualado (`CoinView`).
5. `PointMap` comprueba los 64 puntos distintivos de cada candidata. Las tres señales forman la certeza: *segura*, *dudosa*, *cara del escudo* o *no reconocida*.
6. Si queda en duda, un segundo vistazo prueba todos los giros con la red.
7. En vivo, `EvidenceAccumulator` junta varias tomas antes de decidir. Los puntos que coinciden se dibujan sobre la moneda.
8. Lo que el usuario confirma a mano se guarda como ejemplo: acerca ese diseño a sus monedas reales y la app recuerda la huella de esa pieza. Una foto que es con claridad otro diseño no se usa para aprender.

Todo ocurre en el teléfono y sin internet. Los resultados y el entrenamiento están en [`experiments/reconocedor`](../experiments/reconocedor/README.md).

## Uso

- **Conteo rápido:** una moneda a la vez, con voz. «Sumar sola» viene apagado; al activarlo, cuenta cada moneda segura una vez y espera a que se retire. Siempre se puede deshacer.
- **Foto de varias:** reconoce todas y pide confirmar la lista.
- Las monedas de plata se excluyen por defecto para no confundirlas con las de 1 sol.

## Pendiente de medir en teléfonos reales

- Aciertos por diseño, sobre todo en monedas muy gastadas, sucias o con reflejos.
- Latencia: en una compilación debug, `adb logcat -s CoinScanMetrics:D` muestra el promedio cada 30 fotogramas.
- Monedas ajenas al catálogo (la de 1 sol común, 50 céntimos, extranjeras).
- Fondos del mismo tono que la moneda: es donde más falla la detección en la simulación.

Las monedas pegadas o encimadas no están soportadas. El escáner no verifica autenticidad.
