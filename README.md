# Tokay Master — App Android

App estilo Zedge con fondos de pantalla y tonos para celular, todo contenido
original. Lo que la página web no puede, la app sí: **poner el fondo y el
tono directo en el teléfono con un toque**.

## Qué hace

- **Catálogo** con pestañas: Fondos (64), Con movimiento (27), Tonos (60) y
  Notificaciones (44), con filtro por categoría. El catálogo se descarga de
  GitHub Pages (`catalog.json`) y queda guardado para usarlo sin internet.
- **Fondos**: vista previa y botón "Poner de fondo" con opciones (pantalla
  principal, bloqueo o ambas) usando `WallpaperManager`.
- **Fondos con movimiento**: botón "Poner de fondo animado" — abre la vista
  previa del sistema para confirmar el live wallpaper (Android no deja
  ponerlo en silencio).
- **Tonos**: escuchar, "Poner de tono" (llamada) y "Poner de notificación".
  Guarda el MP3 en MediaStore (carpetas Ringtones/ o Notifications/) y lo
  fija como predeterminado con `RingtoneManager`. Pide el permiso especial
  **WRITE_SETTINGS** ("Modificar ajustes del sistema") una sola vez, con una
  explicación en español.
- **Descarga bajo demanda + caché**: el APK **no lleva el contenido dentro**.
  Cada fondo/tono se baja solo cuando el usuario lo pide y queda guardado en
  la caché de la app. También hay botón "Descargar" para guardar una copia
  en la carpeta Descargas.
- **Branding**: logo del dragón de Mopri como ícono de la app y en el
  encabezado.

## Estructura del proyecto

```
tokay-master-app/
├── README.md                  Este archivo
├── MANIFEST-sync.md           Archivos a subir a GitHub Pages (catálogo completo)
├── build.gradle.kts           AGP 8.3.2 + Kotlin 1.9.22
├── settings.gradle.kts
├── gradle.properties          Sin AndroidX (igual que Pixel Universal Remote)
├── .github/workflows/build-apk.yml   Compila el APK debug en GitHub Actions
├── tools/
│   └── generar_catalogo.py    Genera catalog.json desde el contenido real
└── app/
    ├── build.gradle.kts       compileSdk/targetSdk 34, minSdk 24, JDK 17
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/tokay/master/
        │   ├── MainActivity.kt          Catálogo (pestañas + filtro + rejilla/lista)
        │   ├── DetailActivity.kt        Vista previa + acciones con un toque
        │   ├── Catalog.kt               Modelo del catálogo
        │   ├── CatalogRepository.kt     Baja catalog.json + caché local
        │   ├── DownloadCache.kt         Descarga bajo demanda + Descargas
        │   ├── WallpaperHelper.kt       WallpaperManager (principal/bloqueo/ambas)
        │   ├── RingtoneHelper.kt        MediaStore + tono predeterminado + WRITE_SETTINGS
        │   └── VideoWallpaperService.kt Fondo animado (WallpaperService + MediaPlayer)
        └── res/
            ├── drawable/logo.jpg        Logo del dragón (ícono + encabezado)
            ├── layout/                  activity_main, activity_detail, item_catalog, item_tono
            ├── values/strings.xml       Textos en español
            └── xml/wallpaper.xml        Descripción del live wallpaper
```

Sin dependencias externas: solo SDK de Android + stdlib de Kotlin
(`org.json` viene incluido en Android). Sin AndroidX, igual que el proyecto
Pixel Universal Remote.

## Cómo se compila (GitHub Actions)

Igual que Pixel Universal Remote:

1. Subir este proyecto al repositorio (por ejemplo
   `aj054420-svg/TokayMaster` o dentro de `angel-digital-studio`).
2. Cada push a `main` (o "Run workflow" manual) compila el APK debug.
3. El artefacto se llama **Tokay-Master-debug-apk** y contiene
   `app-debug.apk`. Se descarga desde la pestaña Actions del repositorio.

Local (si tienes Android Studio): abrir el proyecto y correr `assembleDebug`.

## Cómo se sincroniza el catálogo

El contenido vive en GitHub Pages:
`https://aj054420-svg.github.io/angel-digital-studio/tokay/`

1. Cuando hay contenido nuevo (lotes diarios), correr:
   `python3 tools/generar_catalogo.py`
   Esto regenera `catalog.json` en
   `~/workspace/goals/tokay-master-fondos-y-tonos/pwa-site/tokay/catalog.json`
   y imprime la lista de archivos que faltan por subir (líneas `SYNC`).
2. Subir `catalog.json` + los archivos nuevos a GitHub Pages (ver la lista
   completa en `MANIFEST-sync.md`).
3. La app descarga el `catalog.json` nuevo sola la próxima vez que tenga
   internet. No hace falta recompilar el APK para contenido nuevo.

Formato de `catalog.json`:

```json
{
  "version": 1,
  "actualizado": "2026-12-06",
  "base_url": "https://aj054420-svg.github.io/angel-digital-studio/tokay/",
  "totales": {
    "fondos": 64, "movimiento": 27,
    "tonos_llamada": 60, "notificaciones": 44
  },
  "items": [
    {
      "id": "fondo-animales-1-lobo",
      "nombre": "Lobo aullando a la luna",
      "categoria": "Animales",
      "tipo": "fondo",
      "url": "assets/fondos/animales-1-lobo.jpg",
      "miniatura": "assets/fondos/animales-1-lobo.jpg",
      "tamano_bytes": 123456
    },
    {
      "id": "mov-aurora",
      "nombre": "Aurora boreal",
      "categoria": "Naturaleza",
      "tipo": "movimiento",
      "url": "assets/movimiento/aurora.mp4",
      "miniatura": null,
      "tamano_bytes": 123456,
      "duracion_seg": 10.0
    },
    {
      "id": "tono-electronica-1-pulso-neon",
      "nombre": "Pulso Neón",
      "categoria": "Electrónica",
      "tipo": "tono_llamada",
      "url": "assets/tonos/electronica-1-pulso-neon.mp3",
      "miniatura": null,
      "tamano_bytes": 123456,
      "duracion_seg": 20.0
    }
  ]
}
```

Tipos: `fondo` | `movimiento` | `tono_llamada` | `notificacion`.

## Cómo se instala el APK

1. Pasar `app-debug.apk` al teléfono (descarga del artefacto de Actions).
2. Abrirlo: Android pedirá permitir "Instalar apps desconocidas" para el
   navegador o el gestor de archivos (una sola vez).
3. Instalar y abrir. La primera vez baja el catálogo (necesita internet).
4. Al poner el primer tono, la app pedirá el permiso "Modificar ajustes del
   sistema": se autoriza una sola vez en Ajustes y listo.

## Permisos (AndroidManifest.xml)

| Permiso | Para qué |
|---|---|
| INTERNET + ACCESS_NETWORK_STATE | Bajar catálogo, fondos y tonos |
| SET_WALLPAPER | Poner fondos con WallpaperManager |
| WRITE_SETTINGS (especial) | Fijar un tono como predeterminado |
| WRITE_EXTERNAL_STORAGE (solo API < 29) | Guardar tonos en MediaStore en Android 7-9 |

## Límites honestos

- **iPhone no puede**: Apple no deja que ninguna app ponga tonos
  directamente; en iPhone sigue el camino de GarageBand. Esta app es solo
  Android.
- **Fondo animado**: Android obliga a confirmar en la vista previa del
  sistema; la app abre esa vista, no lo pone en silencio.
- **El catálogo depende de GitHub Pages**: si los archivos nuevos no se
  suben (ver `MANIFEST-sync.md`), la app muestra lo que sí está subido y
  lo demás falla al descargar. La primera carga necesita internet; después
  funciona con la copia guardada.
- **Ícono**: se usa el `logo.jpg` del dragón tal cual como ícono. Para un
  ícono adaptativo con recorte circular perfecto harían falta PNGs
  generados desde el logo (pendiente opcional).

## Pendientes (para Mopri / siguientes pasos)

- [ ] Subir el proyecto a GitHub y compilar el primer APK en Actions.
- [ ] Subir los 93 archivos de `MANIFEST-sync.md` a GitHub Pages
      (`catalog.json` + contenido nuevo) para que la app vea el catálogo
      completo (64/27/104).
- [ ] Probar en el teléfono: poner un fondo, un fondo animado y un tono.
- [ ] Decidir si los 5 tonos especiales (Destapar x3, Apertura de TV x2)
      entran al catálogo (hoy NO están en `catalog.json`).
- [ ] Opcional: publicar en Google Play (cuenta de desarrollador, $25 USD
      una sola vez) para que se instale desde la tienda.
