# Plan de trabajo

## Estado de partida

La primera entrega crea una aplicación Android con Kotlin, Compose y Room. El catálogo local ha crecido a 75 fichas en ocho series, incluidos los 26 diseños de Riqueza y Orgullo del Perú, progreso, búsqueda, filtros, cantidades, navegación rediseñada y exportación CSV. Los datos proceden del folleto del BCRP referenciado en el README. La serie de 26 no constituye un catálogo nacional completo. No se han copiado código, fotografías ni modelos de los proyectos consultados.

## Referencias revisadas

- OpenNumismat (GPL-3.0): enfoque de catálogo, ficha y exportación; su repositorio principal es de escritorio. https://github.com/OpenNumismat/open-numismat
- Coin Collection Android: álbumes, cantidades y faltantes para series estadounidenses. https://github.com/anwilli5/coin-collection-android-US
- Coin Counter: revisar detecciones y corregir clasificación de monedas. https://github.com/TVycas/Coin-Counter
- CoinDetector: detección y clasificación por separado. https://github.com/vito-filo/CoinDetector
- Kolektor (MIT): fichas distintas para monedas y billetes, fotos de ambas caras. https://github.com/marinfrankovic/Kolektor
- coin-vision (MIT): separación de detección, clasificación y tratamiento de baja confianza. https://github.com/liorboord/coin-vision

Revisar por separado licencias de código, modelos, conjuntos de datos, imágenes y dependencias antes de reutilizarlos. Referencias conceptuales no implican copiar código.

## Fases

1. **Base offline (iniciada):** catálogo con IDs estables, Room, búsqueda, progreso y registro manual. Completar pruebas de dispositivo, accesibilidad, migraciones, imágenes autorizadas, fichas históricas y más series verificadas.
2. **Inventario completo:** ejemplares individuales, variantes, notas, duplicados, fotos y restauración probada sin red; ya existe exportación CSV de cantidades.
3. **Escáner offline:** recopilar fotos autorizadas de monedas peruanas, etiquetar y dividir los datos por ejemplar y condiciones; entrenar, evaluar detección y clasificación por clase; admitir desconocidas; mostrar resultados para confirmación; probar rendimiento y errores en dispositivos reales. No prometer precisión sin evaluación.
4. **Servicio online:** diseñar autenticación opcional, API y almacenamiento; cola transaccional de operaciones con identificadores únicos, reintentos idempotentes, versiones, bajas lógicas y resolución de conflictos; pruebas de dos dispositivos y restauración. Ningún respaldo existe hasta completar esta fase.
5. **Catálogo actualizable:** panel de revisión, trazabilidad de fuentes, versiones y paquetes descargables offline, permisos de imágenes y actualización segura.
6. **Ampliación:** billetes y otras categorías, múltiples álbumes, comunidad e intercambios; cada categoría requiere fuentes y evaluación propias.

## Criterios de aceptación prioritarios

- El catálogo incluido y la colección funcionan en modo avión y sobreviven a reinicios.
- Ninguna cantidad puede ser negativa; añadir y quitar actualiza los indicadores.
- El usuario conoce que la colección permanece solo en el dispositivo hasta activar una sincronización real.
- El escáner no guarda resultados dudosos sin confirmación; sus métricas se documentan sobre datos no usados para entrenar.
- La sincronización nunca marca como respaldado un cambio que no haya sido confirmado por el servidor.

## Avance: fotografía y copia de seguridad

- La pestaña Escanear permite capturar o elegir una fotografía y asignar manualmente diseños, revisar cantidades y confirmar el lote. No detecta monedas ni realiza clasificación automática; la fotografía es temporal y no se carga a un servidor.
- El perfil permite exportar e importar una copia JSON versionada mediante el selector de documentos de Android, incluyendo proveedores de nube disponibles. Restaurar reemplaza la colección solo después de confirmación. Esto es una copia manual, no sincronización automática, cuenta, ni resolución de conflictos.
- Las imágenes oficiales de monedas modernas requieren verificar derechos y autorización de uso antes de redistribuirlas; el enlace al BCRP sigue disponible. No se usan ilustraciones como fotografías auténticas.

## Avance: detección local experimental

La cámara o galería envía la imagen al detector genérico de ML Kit en el dispositivo. Marca hasta cinco objetos; no garantiza que sean monedas, puede omitirlos o incluir otros objetos y ofrece sugerencias experimentales de diseño. El usuario debe confirmar las piezas. Se requiere una evaluación con fotos reales, un detector especializado y un clasificador entrenado para monedas peruanas antes de anunciar identificación automática. Las fuentes oficiales se mantienen enlazadas; la recopilación de imágenes sigue pendiente de obtener archivos verificables y atribución individual.

## Avance de corrección

El progreso de una serie con total conocido usa ese total, incluso si aún faltan fichas en la app. La captura usa un archivo temporal en caché con acceso limitado, lectura reducida a 2048 píxeles y corrección de orientación EXIF; el reconocimiento del diseño continúa siendo manual. La búsqueda de la fotografía incluye todas las fichas, regiones y series, sin limitarse a ocho resultados. La sincronización, un modelo validado, las imágenes faltantes y el inventario completo continúan pendientes.

## Reconocimiento y respaldo experimental

El comparador local intenta sugerir, para los objetos detectados, los diseños con referencia visual disponible mediante una correlación simple en cuatro rotaciones. No se ha entrenado ni evaluado con un conjunto independiente de fotos reales; sus umbrales son heurísticos y no representan probabilidades. Las sugerencias pueden fallar, solo cubren diseños con imágenes incluidas y deben ser aceptadas por el usuario. El detector sigue siendo genérico y no se registra nada sin confirmación.

El perfil permite activar copias periódicas a una carpeta seleccionada mediante el proveedor de documentos. Se crea un archivo nuevo cuando cambia la colección, sin sobrescribir copias previas. El proveedor puede ser local o una nube; la aplicación no verifica la subida remota. Android controla el momento de ejecución. La restauración sigue siendo manual y no hay sincronización bidireccional, autenticación ni resolución de conflictos.

## Fotos confirmadas y cámara en vivo

Las fotos confirmadas se guardan en el almacenamiento privado del dispositivo por identificador de moneda. Se conserva el recorte del objeto asignado, o la fotografía completa si el usuario confirma que contiene una sola moneda. Estas referencias se usan para sugerencias posteriores y pueden aparecer en el catálogo. La cámara en vivo compara la región central con las fotos confirmadas y permite revisar las candidatas aun sin tres análisis estables. Es un comparador experimental, no un modelo entrenado ni un reconocimiento de autenticidad; necesita pruebas con monedas reales y distintas luces. Las cantidades y las fotos de entrenamiento anteriores a esta versión no se pueden reconstruir si solo se guardó la cantidad. Las copias JSON existentes incluyen cantidades, no fotografías de referencia.

## Cámara: encuadre y referencias

El botón Tomar foto usa ahora la cámara integrada con una guía circular. La imagen de referencia se guarda con recorte circular transparente y las referencias JPEG previas siguen siendo compatibles. El analizador de cámara mapea el círculo visible al fotograma con la geometría de la vista y mantiene las referencias en memoria durante la sesión. Se ajustó el umbral de la coincidencia experimental: la aplicación sigue pidiendo aceptación y no debe interpretarse como verificación de autenticidad. Se requieren pruebas en teléfonos con distintas relaciones de aspecto y con monedas reales; la sensibilidad y los falsos positivos aún no están medidos.

## Comparación más tolerante

El reconocimiento en vivo compara cada referencia en ambos sentidos con varios giros, desplazamientos y escalas. Se promedian muestras de píxeles y se redujo el umbral de sugerencia automática; no es una probabilidad calibrada. Se muestran hasta tres posibles diseños y se puede solicitar una revisión manual. Todas las opciones requieren confirmación explícita antes de modificar la colección. La comparación usa hasta cinco fotos recientes por diseño en cada sesión; todavía falta evaluar exactitud y falsos positivos con fotografías reales en diferentes teléfonos.

## Cámara: similitud y controles

El escáner muestra sugerencias sin porcentajes de confianza calibrados. No captura automáticamente; el usuario decide cuándo revisar candidatas y debe confirmar antes de registrar. La cámara ofrece zoom 1×/2× si el dispositivo lo permite y enfoque al centro bajo petición. El zoom digital no sustituye la capacidad de enfoque cercano de cada cámara. Se requieren pruebas en dispositivos reales.

## Reconocimiento por relieve

Reemplaza al detector genérico de ML Kit y a la comparación de 16×16 descritos en los avances anteriores. Detecta varias monedas por foto, identifica el diseño por sus contornos, reconoce la cara del escudo y ofrece conteo rápido con voz. «Sumar sola» es opcional y viene apagado. Falta medirlo con monedas reales en teléfonos; ver `AUDITORIA_ESCANER.md`.
