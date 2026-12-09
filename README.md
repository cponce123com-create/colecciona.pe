# Colecciona.pe

Álbum de colecciones peruano para Android, con una base local y diseño preparado para crecer. La primera versión incluye los 26 diseños de la serie Riqueza y Orgullo del Perú, con inicio, navegación inferior, búsqueda, filtros, fichas, cantidades guardadas sin conexión y exportación CSV.

## Estado real

- **Disponible:** catálogo inicial incluido en la app; colección local con Room; agregar o quitar ejemplares, filtros, progreso por diseño y exportación de cantidades a CSV.
- **Pendiente:** imágenes de mayor resolución, más series, reconocimiento de monedas, restauración de copias, cuenta, servidor, respaldo y sincronización. No se simula ninguna de estas funciones.
- El enlace a la fuente oficial requiere conexión. La información y el inventario incluidos funcionan sin ella.
- La colección se guarda en el dispositivo. Desinstalar la app puede eliminarla; no hay respaldo en la nube todavía.

## Compilar

Abrir el proyecto con Android Studio, instalar Android SDK 36 y usar JDK 17. Ejecutar `./gradlew testDebugUnitTest assembleDebug`. El APK de depuración se genera en `app/build/outputs/apk/debug/`. GitHub Actions ejecuta la misma compilación y adjunta el APK cuando el flujo termina correctamente.

## Datos y atribución

Los nombres, regiones y años del catálogo proceden del [BCRP, folleto institucional, páginas 40 y 41](https://www.bcrp.gob.pe/docs/sobre-el-bcrp/folleto/folleto-institucional-5.pdf). El catálogo inicial no pretende abarcar todas las emisiones del Perú. Las 26 imágenes de referencia del reverso proceden de la lámina oficial del BCRP publicada en [su cuenta institucional](https://x.com/bcrpoficial/status/781960431795666944), recuperada en su resolución original de 1656 × 630 píxeles. Cada moneda ocupa aproximadamente 100 × 100 píxeles, por lo que el detalle ampliado sigue siendo limitado. La fecha de la Estela de Raimondi se contrastó con la [Circular 043-2010-BCRP](https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2010/Circular-043-2010-BCRP.pdf). Los años de Huarautambo y Cerámica Vicús se contrastaron con la memoria del BCRP de 2015. Véase [plan y referencias](docs/PLAN.md).

## Fotografía y copia manual

La pestaña Escanear abre la cámara o galería y marca hasta cinco objetos mediante detección experimental en el dispositivo y permite registrar monedas manualmente a partir de la fotografía. Los objetos detectados no son necesariamente monedas; todavía no identifica diseños ni registra cantidades automáticamente. Perfil permite guardar una copia JSON en un proveedor de archivos disponible, incluso nube, y restaurarla tras confirmar que reemplazará la colección. Esta operación no es sincronización automática y depende del proveedor seleccionado.
