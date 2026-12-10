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

> **Estado actual:** aplicación en desarrollo. El catálogo no cubre todas las emisiones del Perú y el escáner todavía es experimental. Las funciones y fuentes se presentan según lo que está implementado en esta rama.

<a id="funcionalidades"></a>
## ✦ Lo que puedes hacer

| Área | Funcionalidad | Estado |
|:--|:--|:--|
| **Álbum** | Explorar monedas agrupadas por serie, buscar y filtrar | Disponible |
| **Colección** | Registrar cantidades, consultar faltantes y repetidas | Disponible en el dispositivo |
| **Fichas** | Ver imágenes disponibles, historia, datos técnicos y enlaces a fuentes | Disponible; algunos datos están por verificar |
| **Escáner** | Usar cámara o galería y revisar sugerencias antes de confirmar | Experimental |
| **Exportación** | Guardar las cantidades en CSV | Disponible |
| **Respaldo** | Crear y restaurar copias de colección; ZIP opcional con fotos personales | Disponible con confirmación |
| **Sincronización** | Mantener una colección compartida entre dispositivos | Pendiente |

<a id="catalogo"></a>
## ◉ Catálogo numismático

El catálogo actual contiene **75 fichas** organizadas en ocho grupos. Los espacios previstos de una serie incompleta se distinguen de las monedas que ya tienen ficha.

| Serie o grupo | Fichas incluidas |
|:--|--:|
| Riqueza y Orgullo del Perú | 26 |
| Recursos Naturales del Perú | 3 |
| Fauna Silvestre Amenazada del Perú | 10 |
| Constructores de la República | 9 |
| La Mujer en el Proceso de Independencia | 3 |
| Cerámica Precolombina Peruana | 5 |
| Bicentenario · monedas de plata | 9 |
| Otras conmemorativas de plata | 10 |
| **Total** | **75** |

Las especificaciones técnicas se guardan por moneda en [`coin_specs.json`](app/src/main/assets/coin_specs.json). La fecha de circulación y el año de acuñación se tratan como datos diferentes; los campos sin respaldo aparecen **por verificar**. Tener una ficha no significa que todos sus datos o imágenes estén completos.

Consulta el detalle de las series en [`docs/CATALOGO_SERIES.md`](docs/CATALOGO_SERIES.md) y la procedencia de los datos e imágenes en [`docs/FUENTES_CATALOGO.md`](docs/FUENTES_CATALOGO.md).

<a id="escaner"></a>
## ◎ Escáner experimental

El escáner busca facilitar el registro, pero **cada incorporación requiere confirmación del usuario**. Las sugerencias pueden ser incorrectas y no verifican la autenticidad de una pieza.

```mermaid
flowchart LR
    A["Cámara o galería"] --> B["Preparación local"]
    B --> C["Detección experimental"]
    C --> D["Posibles coincidencias"]
    D --> E["Revisión y confirmación"]
    E --> F["Colección local"]
```

- **Cámara en vivo:** analiza la zona de la guía, busca un borde circular y compara la imagen con referencias disponibles. Ofrece zoom y enfoque cuando la cámara los admite.
- **Galería:** ML Kit detecta objetos en la fotografía; las cajas son sugerencias y no garantizan que los objetos sean monedas. La aplicación limita y filtra las cajas antes de mostrarlas.
- **Fotos personales:** una foto confirmada puede guardarse como referencia local para comparaciones posteriores.
- **Privacidad:** el análisis se realiza en el dispositivo. El proyecto no declara permiso `INTERNET` para enviar imágenes a un servidor.

El comparador actual es una **heurística experimental**, no un modelo entrenado con precisión validada. Quedan pendientes pruebas con monedas reales, distintos teléfonos, fondos, luces y piezas superpuestas. Consulta [`docs/AUDITORIA_ESCANER.md`](docs/AUDITORIA_ESCANER.md).

## ▣ Tu colección y tus respaldos

Los conteos y fotos personales se guardan localmente. En Perfil puedes exportar un CSV o crear una copia JSON de cantidades. También existe una copia ZIP opcional con fotos: al restaurarla se reemplazan las cantidades y se añaden las fotos sin borrar las existentes, después de solicitar confirmación.

Las copias periódicas pueden guardarse en una carpeta elegida por el usuario, local o de un proveedor de documentos. Su programación depende de Android y una carpeta de nube depende del proveedor para completar la subida. **Esto no es sincronización automática entre dispositivos.**

| Formato | Incluye | Uso |
|:--|:--|:--|
| CSV | Diseños registrados y cantidades | Consultar datos fuera de la app |
| JSON v2 | Cantidades; conserva lectura de copias v1 | Copia y restauración de colección |
| ZIP | JSON de cantidades y fotos personales | Copia y restauración con fotos |

El respaldo automático del sistema está desactivado (`allowBackup=false`). Antes de desinstalar o cambiar de teléfono, guarda una copia y verifica que el archivo esté accesible.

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
    SCAN --> ML["CameraX · ML Kit · comparador"]
    BACK --> ROOM
    BACK --> REF
```

| Componente | Tecnología o responsabilidad |
|:--|:--|
| Lenguaje e interfaz | Kotlin, Jetpack Compose y Material 3 |
| Persistencia | Room, esquema actual v3 y migraciones aditivas |
| Cámara | CameraX: vista previa, análisis, zoom y enfoque |
| Detección y comparación | ML Kit para objetos en galería y comparador visual experimental en vivo |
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

### Pruebas y evaluación

```bash
# Pruebas unitarias
./gradlew testDebugUnitTest

# Línea base experimental de imágenes
python -m pip install -r experiments/requirements.txt
python experiments/evaluate_matcher.py
```

La evaluación Python utiliza fotos aportadas localmente en `eval/<id_moneda>/` y objetos negativos en `eval/non_coin/`. Es una línea base independiente: **no reproduce ni mide el motor Android**. No hay un porcentaje de precisión del escáner respaldado por un conjunto de prueba real.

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
