# Auditoría del escáner

## Estado y alcance

El análisis en vivo usa CameraX 1.4.2, un ejecutor de un hilo, `STRATEGY_KEEP_ONLY_LATEST` y un intervalo mínimo de 400 ms. Convierte el frame a bitmap, recorta la guía, aplica rotación y busca un borde circular; compara imágenes con correlación de plantillas en 16×16. No hay TFLite ni modelo de identidad entrenado, cuantización, NNAPI ni GPU. El detector circular solo busca una moneda en la guía: no cumple detección de cinco monedas solapadas en cámara.

La galería usa ML Kit Object Detection 17.0.2 en modo imagen única y múltiples objetos. Es un detector genérico: las cajas no prueban que el objeto sea una moneda. La imagen se decodifica en IO hasta 2048 px y se corrige la orientación EXIF; el resultado se dibuja con escala Fit. La cámara cierra cada ImageProxy en `finally` y desasocia preview y análisis al salir. No se envían imágenes a servidores.

## Prioridades

1. Alto impacto / bajo esfuerzo: límites, recorte y supresión de cajas duplicadas; control de callbacks tras abandonar la vista y pruebas de coordenadas.
2. Alto impacto / esfuerzo medio: comprobar en dispositivos reales rotación, permisos, memoria, precisión del círculo, fotos grandes, fondos complejos y latencia. Revisar el uso de `ImageProxy.toBitmap()` porque convierte el fotograma completo antes de recortar y puede provocar picos.
3. Alto impacto / esfuerzo alto: dataset con monedas reales y negativos, separado por ejemplar; detector multimoneda y modelo de embeddings o clasificador cuantizado evaluado sin conexión. Medir falsos positivos, superposición, top-1 y top-3 antes de ajustar umbrales o anunciar precisión. NMS de esta versión es geométrico, sin confianza: ML Kit no proporciona una confianza fiable de moneda.
4. Esfuerzo medio: tracking temporal de cajas, transformaciones basadas en `PreviewView` y su ViewPort compartido, zoom y enfoque en distintos dispositivos; revisión de memoria del ViewModel y de `ImageBitmap`.

## Medición reproducible

En una versión debug, observar `adb logcat -s CoinScanMetrics:D`: cada 30 análisis muestra tiempo medio del pipeline, fps de análisis y heap Java aproximado; no registra imágenes, ubicaciones, nombres ni IDs. Incluye preprocesamiento y comparación, no solo inferencia. Medir en un teléfono de gama media: luz buena y baja, moneda frontal/inclinada, fondo ruidoso, cinco monedas separadas y solapadas; registrar modelo, Android, resolución, tiempo promedio y p95 (profiler), fps, memoria nativa y Java, temperatura y duración. Usar Android Studio CPU/Memory Profiler para p95, memoria nativa, GC y pausas de UI. Ejecutar 5 minutos y repetir con modo avión, rotaciones, permisos denegados y entrada/salida de cámara.

No se dispone de un dispositivo conectado ni de mediciones comparables antes/después. Por tanto no se atribuyen mejoras cuantitativas, ni se garantiza precisión, ausencia de ANR o compatibilidad con todos los equipos. La prueba automatizada se ejecuta con `./gradlew testDebugUnitTest`.

## Optimización posterior

Se precalculan los desplazamientos radiales por radio en lugar de recalcularlos en cada centro, manteniendo la búsqueda y los umbrales. Además, si Android devuelve el mismo bitmap para un recorte completo, se hace una copia antes de que el analizador libere el original. Falta medir tiempo y memoria en dispositivos reales; no se afirma una mejora cuantitativa.

Las coordenadas de las 324 transformaciones de correlación ahora se calculan una vez y se reutilizan. Una prueba compara el resultado con la implementación original usando imágenes sintéticas, incluyendo superficies uniformes. El cambio no convierte el comparador en un modelo entrenado ni garantiza mayor precisión; la latencia debe medirse en el teléfono.
