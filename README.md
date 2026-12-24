<div align="center">
  <img src="app/src/main/res/drawable-nodpi/colecciona_logo.webp" alt="Colecciona.pe" width="128" />

# Colecciona.pe

### Cada moneda guarda una historia. Tu colección también.

Un álbum digital para descubrir, organizar y conservar la memoria numismática del Perú.

![Plataforma](https://img.shields.io/badge/Android-26%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Interfaz](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Datos](https://img.shields.io/badge/Colecci%C3%B3n-local%20%2F%20offline-24543C?style=for-the-badge)

[Funcionalidades](#funcionalidades) · [Catálogo](#catalogo) · [Escáner](#escaner) · [Arquitectura](#arquitectura) · [Instalación](#instalacion) · [Hoja de ruta](#hoja-de-ruta)
</div>

---

## ◈ Un álbum para descubrir el Perú

Colecciona.pe reúne fichas de monedas peruanas en una aplicación Android. Permite consultar el catálogo, registrar ejemplares y seguir el avance de cada serie, incluso sin conexión. El proyecto está pensado para crecer hacia otras colecciones peruanas.

> **Estado actual:** aplicación en desarrollo. El catálogo no cubre todas las emisiones del Perú y el escáner está en prueba. Las funciones y fuentes se presentan según lo que está implementado en esta rama.

<a id="funcionalidades"></a>
## ✦ Lo que puedes hacer

| Área | Funcionalidad | Estado |
|:--|:--|:--|
| **Álbum** | Explorar monedas agrupadas por serie, buscar y filtrar | Disponible |
| **Colección** | Registrar cantidades, consultar faltantes y repetidas | Disponible en el dispositivo |
| **Fichas** | Ver imágenes disponibles, historia, datos técnicos y enlaces a fuentes | Disponible; algunos datos están por verificar |
| **Escáner** | Contar monedas una por una o varias en una foto | En prueba |
| **Tus fotos** | Se enderezan y se igualan de luz solas; si una salió borrosa se usa la del catálogo | Disponible |
| **Monedas de plata** | No circulan, así que vienen ocultas; se activan en Ajustes | Disponible |
| **Totales** | Diseños, cantidad de monedas y peso total de la colección | Disponible |
| **Compartir álbum** | Crear imágenes con carátula, catálogo, faltantes y repetidas para canjear | Disponible |
| **Serie completa** | Celebración con afiche para compartir al completar una serie | Disponible |
| **Monedas nuevas** | El catálogo se actualiza por internet una vez al día, sin reinstalar | Disponible |
| **Exportación** | Guardar las cantidades en CSV | Disponible |
| **Respaldo** | Crear y restaurar copias de colección; ZIP opcional con fotos personales | Disponible con confirmación |
| **Sincronización** | Mantener una colección compartida entre dispositivos | Pendiente |

<a id="catalogo"></a>
## ◉ Catálogo numismático

El catálogo actual contiene **76 fichas** organizadas en nueve grupos: 57 de circulación y 19 de plata, que solo aparecen si se activan. Los espacios previstos de una serie incompleta se distinguen de las monedas que ya tienen ficha.

| Serie o grupo | Fichas incluidas |
|:--|--:|
| Riqueza y Orgullo del Perú | 26 |
| Recursos Naturales del Perú | 3 |
| Fauna Silvestre Amenazada del Perú | 10 |
| Constructores de la República | 9 |
| La Mujer en el Proceso de Independencia | 3 |
| Cerámica Precolombina Peruana | 5 |
| Conmemorativas de un sol | 1 |
| Bicentenario · monedas de plata | 9 |
| Otras conmemorativas de plata | 10 |
| **Total** | **76** |

Las especificaciones técnicas se guardan por moneda en [`coin_specs.json`](app/src/main/assets/coin_specs.json). La fecha de circulación y el año de acuñación se tratan como datos diferentes; los campos sin respaldo aparecen **por verificar**. Tener una ficha no significa que todos sus datos o imágenes estén completos.

Consulta el detalle de las series en [`docs/CATALOGO_SERIES.md`](docs/CATALOGO_SERIES.md) y la procedencia de los datos e imágenes en [`docs/FUENTES_CATALOGO.md`](docs/FUENTES_CATALOGO.md).

<a id="escaner"></a>
## ◎ Escáner

Reconoce el diseño por los contornos del relieve con una red neuronal propia y 64 puntos distintivos por moneda. Todo ocurre en el teléfono y sin internet.

```mermaid
flowchart LR
    A["Cámara o foto"] --> B["Buscar monedas"]
    B --> C["Leer el relieve y comprobar puntos"]
    C --> D{"¿Segura?"}
    D -->|Sí| E["Sumar"]
    D -->|Dudosa| F["Elegir entre 3 y aprender"]
    F --> E
```

- **Conteo rápido:** pones una moneda, la app dice cuál es y la suma con un toque, o sola si activas el rayo («Sumar sola»).
- **Foto de varias:** reconoce todas las monedas separadas de una foto y te deja revisar la lista antes de confirmar.
- **Aprende de tus monedas:** cuando eliges una opción dudosa, guarda esa foto como ejemplo.
- **Privacidad:** el permiso `INTERNET` solo se usa para bajar el catálogo de monedas nuevas; no se envía ningún dato del usuario y se puede apagar en Ajustes.

El dibujo debe estar hacia arriba; la cara del escudo es igual en todas. Ayuda usar una tela oscura y luz de costado. Las mediciones actuales son sobre fotos simuladas y dos reales: consulta [`docs/AUDITORIA_ESCANER.md`](docs/AUDITORIA_ESCANER.md) y [`experiments/reconocedor`](experiments/reconocedor/README.md). No verifica autenticidad.

## ▣ Tu colección y tus respaldos

Los conteos y fotos personales se guardan localmente. En Ajustes puedes guardar una lista CSV o una copia ZIP con cantidades y fotos, y encender una copia automática JSON de cantidades. «Recuperar» acepta ambas copias: al restaurarla se reemplazan las cantidades y se añaden las fotos sin borrar las existentes, después de solicitar confirmación.

Las copias periódicas pueden guardarse en una carpeta elegida por el usuario, local o de un proveedor de documentos. Su programación depende de Android y una carpeta de nube depende del proveedor para completar la subida. **Esto no es sincronización automática entre dispositivos.**

| Formato | Incluye | Uso |
|:--|:--|:--|
| CSV | Diseños registrados y cantidades | Consultar datos fuera de la app |
| JSON v2 | Cantidades; conserva lectura de copias v1 | Copia y restauración de colección |
| ZIP | JSON de cantidades y fotos personales | Copia y restauración con fotos |

La copia del sistema (`allowBackup=true`) incluye cantidades y ajustes, sin fotos; al pasar datos de un teléfono a otro sí van las fotos. Depende de que el usuario tenga activada la copia de Android, así que antes de desinstalar o cambiar de teléfono conviene guardar una copia propia. La app lo recuerda en Inicio cuando hay muchas monedas sin copia.

<a id="arquitectura"></a>
## ⌘ Arquitectura

La aplicación se desarrolla en un módulo Android (`:app`), con almacenamiento local como base de la experiencia y componentes separados para catálogo, colección, cámara, comparación y respaldo.

```mermaid
flowchart TD
    UI["Interfaz · Jetpack Compose"] --> CAT["Catálogo y fichas"]
    UI --> INV["Colección y progreso"]
    UI --> SCAN["Cámara y galería"]
    UI --> BACK["Exportación y respaldo"]
    CAT --> ASSETS["Datos e imágenes incluidas"]
    INV --> ROOM["Room · base local"]
    SCAN --> REF["Referencias locales"]
    SCAN --> ML["CameraX · reconocedor de relieve"]
    BACK --> ROOM
    BACK --> REF
```

| Componente | Tecnología o responsabilidad |
|:--|:--|
| Lenguaje e interfaz | Kotlin, Jetpack Compose y Material 3 |
| Persistencia | Room, esquema actual v3 y migraciones aditivas |
| Cámara | CameraX: vista previa, análisis, zoom y enfoque |
| Detección y reconocimiento | `CoinVision.kt`, sin bibliotecas externas; modelo entrenado en `experiments/reconocedor` |
| Trabajo programado | WorkManager para copias periódicas |
| Archivos | Selector de documentos de Android; CSV, JSON y ZIP |
| Procesamiento de anotaciones | KSP |

### Mapa del proyecto

```text
app/
├── src/main/java/pe/colecciona/app/  # Interfaz, catálogo, colección y escáner
├── src/main/assets/                 # Datos incluidos con la aplicación
├── src/main/res/                    # Recursos visuales y Android
├── src/test/                        # Pruebas unitarias
└── schemas/                         # Directorio de esquemas Room
docs/                                # Fuentes, catálogo, auditoría y plan
experiments/                         # Herramientas locales de evaluación
eval/                                # Estructura para fotografías de prueba
```

<a id="instalacion"></a>
## ⚙ Instalación y desarrollo

### Requisitos

- Android Studio con Android SDK **36**.
- JDK **17**.
- Dispositivo o emulador con Android **8.0 / API 26** o superior; para la cámara se recomienda un teléfono físico.
- Acceso a Gradle y a los repositorios de dependencias durante la compilación.

```bash
git clone https://github.com/cponce123com-create/colecciona.pe.git
cd colecciona.pe
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

El APK de depuración se genera en `app/build/outputs/apk/debug/`. Una versión debug está destinada a pruebas; una versión release requiere revisar la firma, R8, los recursos y las licencias antes de distribuirla.

### Firma de una versión release

El `versionCode` se puede proporcionar con `-PversionCode=NUMERO`. La firma release usa las variables de entorno `COLECCIONA_KEYSTORE` (ruta al almacén), `COLECCIONA_STORE_PASSWORD`, `COLECCIONA_KEY_ALIAS` y `COLECCIONA_KEY_PASSWORD`. No incluyas el almacén ni contraseñas en el repositorio. La compilación y el comportamiento de release con R8 requieren verificación antes de publicar.

### Firma de las versiones de prueba

Para que cada APK de GitHub Actions se instale encima del anterior, el repositorio necesita un secreto llamado `CLAVE_APP` con el texto `contraseña:almacén PKCS12 en base64` (alias `colecciona`). Sin él, el APK se firma con una llave distinta en cada compilación y hay que desinstalar. **La clave no se puede recuperar si se pierde.**

### Publicar una moneda nueva

1. Agrega la moneda en `app/src/main/assets/novedades/novedades.json` y sube el número de `version`.
2. Si tienes imagen, ponla en la misma carpeta como `<id>.webp` e indica `"image": {"file": "...", "sha256": "..."}`. Sin imagen se muestra una moneda dibujada con su nombre.
3. Si el reconocedor ya aprendió la moneda, publica el modelo igual, con `"model": {"file": "....bin", "sha256": "..."}`.
4. Al unir el cambio en `main`, los teléfonos lo reciben en su siguiente revisión diaria.

### Pruebas y evaluación

```bash
# Pruebas unitarias
./gradlew testDebugUnitTest

# Línea base experimental de imágenes
python -m pip install -r experiments/requirements.txt
python experiments/evaluate_matcher.py
```

La evaluación Python utiliza fotos aportadas localmente en `eval/<id_moneda>/` y objetos negativos en `eval/non_coin/`. Es una línea base independiente: **no reproduce ni mide el motor actual**. No hay un porcentaje de precisión del escáner respaldado por un conjunto de prueba real.

Para medir el analizador en una compilación debug, consulta las instrucciones de `CoinScanMetrics` y Android Studio Profiler en la [auditoría del escáner](docs/AUDITORIA_ESCANER.md). Las mediciones en dispositivos reales siguen pendientes.

<a id="hoja-de-ruta"></a>
## ◇ Hoja de ruta

```mermaid
flowchart LR
    A["Álbum offline"] --> B["Catálogo verificado"]
    B --> C["Escáner evaluado"]
    C --> D["Respaldo y recuperación"]
    D --> E["Más colecciones"]
```

| Prioridad | Siguiente paso |
|:--|:--|
| **Catálogo** | Completar y contrastar datos técnicos, fechas e imágenes faltantes con sus fuentes |
| **Escáner** | Reunir fotos reales autorizadas, evaluar detección e identificación y medir falsos positivos |
| **Robustez** | Validar migraciones, respaldos y recuperación en dispositivos; versionar esquemas Room |
| **Interfaz** | Mejorar accesibilidad, rendimiento y coherencia visual |
| **Evolución** | Diseñar actualización de catálogo y sincronización opcional cuando exista una implementación verificada |

El plan detallado está en [`docs/PLAN.md`](docs/PLAN.md).

## ⚠ Fuentes y publicación

Las fichas enlazan al [Banco Central de Reserva del Perú](https://www.bcrp.gob.pe/) cuando existe una fuente identificada. Algunas imágenes incluidas proceden del BCRP, **Colecciones chéveres** y **Medallas del Perú**. Las condiciones de redistribución de imágenes concretas siguen pendientes de verificación.

Antes de publicar, corresponde revisar cada origen y obtener permiso escrito cuando sea necesario, o sustituir las imágenes por fotografías propias autorizadas o recursos con licencia compatible. Las miniaturas derivadas conservan las restricciones de sus originales. El carácter público de una moneda no establece por sí solo los derechos de cada fotografía.

Consulta el inventario y las atribuciones en [`docs/FUENTES_CATALOGO.md`](docs/FUENTES_CATALOGO.md).

---

<div align="center">
  <strong>Colecciona.pe</strong><br />
  Monedas con historia · Hecho para descubrir el Perú
</div>
