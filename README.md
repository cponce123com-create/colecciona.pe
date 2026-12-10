# Colecciona.pe

Álbum de colecciones peruano para Android, con una base local y diseño preparado para crecer. El catálogo incluye 75 fichas en ocho series, entre ellas los 26 diseños de Riqueza y Orgullo del Perú, con inicio, navegación inferior, búsqueda, filtros, fichas, cantidades guardadas sin conexión y exportación CSV.

## Estado real

- **Disponible:** catálogo inicial incluido en la app; colección local con Room; agregar o quitar ejemplares, filtros, progreso por diseño y exportación de cantidades a CSV.
- **Pendiente:** imágenes de mayor resolución, más series, reconocimiento de monedas, cuenta, servidor y sincronización automática. No se simula ninguna de estas funciones.
- El enlace a la fuente oficial requiere conexión. La información y el inventario incluidos funcionan sin ella.
- La colección se guarda en el dispositivo. Desinstalar la app puede eliminarla; no hay respaldo en la nube todavía.

## Compilar

Abrir el proyecto con Android Studio, instalar Android SDK 36 y usar JDK 17. Ejecutar `./gradlew testDebugUnitTest assembleDebug`. El APK de depuración se genera en `app/build/outputs/apk/debug/`. GitHub Actions ejecuta la misma compilación y adjunta el APK cuando el flujo termina correctamente.

## Datos y atribución

Los nombres, regiones y años del catálogo proceden del [BCRP, folleto institucional, páginas 40 y 41](https://www.bcrp.gob.pe/docs/sobre-el-bcrp/folleto/folleto-institucional-5.pdf). El catálogo inicial no pretende abarcar todas las emisiones del Perú. Las 26 imágenes de referencia del reverso proceden de la lámina oficial del BCRP publicada en [su cuenta institucional](https://x.com/bcrpoficial/status/781960431795666944), recuperada en el recurso local de 500 × 600 píxeles. Cada moneda ocupa aproximadamente 100 × 100 píxeles, por lo que el detalle ampliado sigue siendo limitado. La fecha de la Estela de Raimondi se contrastó con la [Circular 043-2010-BCRP](https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2010/Circular-043-2010-BCRP.pdf). Los años de Huarautambo y Cerámica Vicús se contrastaron con la memoria del BCRP de 2015. Véase [plan y referencias](docs/PLAN.md).

## Fotografía y copia manual

La pestaña Escanear abre la cámara o galería y marca hasta cinco objetos mediante detección experimental en el dispositivo y permite registrar monedas manualmente a partir de la fotografía. Los objetos detectados no son necesariamente monedas; ofrece sugerencias visuales experimentales que requieren confirmación; no registra cantidades automáticamente. Perfil permite guardar una copia JSON en un proveedor de archivos disponible, incluso nube, y restaurarla tras confirmar que reemplazará la colección. Esta operación no es sincronización automática y depende del proveedor seleccionado.


## Antes de publicar

El APK contiene imágenes de terceros cuya autorización de redistribución no ha sido verificada. Antes de una publicación pública, revisar individualmente su licencia o conseguir permiso escrito de los titulares. El hecho de que una moneda sea pública no concede automáticamente derechos sobre cada fotografía.

- Láminas institucionales BCRP: `bcrp_lamina_original.jpg` y `bcrp_mujeres.jpg`.
- Colecciones chéveres: `fauna_referencias.webp` y los recursos `pair_rop_*`, `pair_rec_*`, `pair_con_*` y `pair_cer_*`.
- Medallas del Perú: recursos `pair_bic_*` y `pair_pla_*`.
- `coin_con_03.png`: imagen institucional BCRP; verificar el origen y permiso de esa versión.
- `coin_thumbnails.zip`: miniaturas derivadas de los recursos anteriores, con las mismas restricciones.

Como alternativas, solicitar permiso por escrito o emplear fotografías propias aportadas por el usuario con autorización expresa. Las referencias y sus restricciones están documentadas en `docs/FUENTES_CATALOGO.md`.

### Evaluación experimental del reconocimiento

`python experiments/evaluate_matcher.py` ejecuta una línea base independiente sobre imágenes locales en `eval/<id_moneda>/`. Es necesaria la biblioteca Pillow. El procedimiento excluye cada foto de prueba de las referencias y calcula top-1, top-3 y una matriz agrupada por serie. Las imágenes de objetos van en `eval/non_coin/`; la tasa de falsos positivos requiere un umbral elegido con datos separados (`--threshold`). Esta línea base no reproduce el motor Android y no mide el rendimiento de cámara. Todavía no hay métricas de precisión medidas: se necesitan fotografías reales y una evaluación independiente.

La detección de bordes circulares de la cámara es experimental: sirve para localizar un posible objeto redondo, no para verificar que sea una moneda ni identificarla. Los resultados dependen del contraste, reflejos, enfoque y posición; deben probarse con fotos reales. En esta rama, el flujo de integración ejecuta solo pruebas unitarias y no genera APK.

Las especificaciones técnicas están en `app/src/main/assets/coin_specs.json`, separadas por moneda y con fuente cuando hay datos técnicos. El año grabado y la fecha de circulación son campos distintos; los datos no verificados se muestran como pendientes. La presencia de una ficha no garantiza que todos sus datos hayan sido contrastados individualmente.

## Antes de publicar

Las imágenes incluidas de Colecciones chéveres y Medallas del Perú, así como la lámina del BCRP, tienen condiciones de redistribución pendientes de verificar. Se debe obtener autorización escrita de los titulares o reemplazarlas por fotografías propias del usuario o imágenes con licencia compatible y atribución documentada. Los enlaces de procedencia están en `docs/FUENTES_CATALOGO.md`. No se han añadido imágenes de terceros en esta fase.

Las copias manuales JSON v2 contienen cantidades; la lectura de v1 se mantiene. La exportación ZIP opcional incluye las fotos personales. Al restaurar, reemplaza las cantidades y añade fotos sin eliminar las existentes. El lector valida rutas, imágenes, identificadores y límites de tamaño; ante errores ordinarios revierte las fotos añadidas. La operación registra las fotos pendientes y la confirmación de cantidades en Room; al reiniciar, conserva o retira las fotos añadidas según la transacción registrada. El respaldo automático del sistema está desactivado; las copias que el usuario elige siguen siendo manuales o periódicas mediante una carpeta.

La base Room está en versión 2 y agrega campos opcionales mediante una migración sin borrado de datos. La migración todavía requiere pruebas instrumentadas sobre una copia real antes de distribuir una actualización.

### Configuración de publicación

El procesamiento de Room usa KSP 2.3.3 con Kotlin 2.2.21. El tipo release activa R8 y reducción de recursos. El código de versión puede fijarse con `-PversionCode=NUMERO`. Para firmar mediante el entorno se requieren `COLECCIONA_KEYSTORE`, `COLECCIONA_STORE_PASSWORD`, `COLECCIONA_KEY_ALIAS` y `COLECCIONA_KEY_PASSWORD`. No se incluyen claves. La configuración release y las reglas R8 están pendientes de verificación en un dispositivo; no se genera un APK en esta fase.
