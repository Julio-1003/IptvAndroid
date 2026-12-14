# VAP TV (IptvAndroid)

App para Android que reproduce canales de TV en directo desde listas M3U. Por defecto usa
la lista pública de [iptv-org](https://github.com/iptv-org/iptv) y permite cambiarla por
cualquier lista propia.

**Funciones:** búsqueda (sin distinguir tildes), filtro por país de emisión, filtros por grupo, favoritos, zapping
Anterior/Siguiente, pantalla completa, lista guardada para usar sin conexión y cambio de lista.

Requiere Android 7.0 (API 24) o superior. Novedades en [CHANGELOG.md](CHANGELOG.md).

## Instalar el APK en el móvil

1. Descarga `IptvApp.apk` en el móvil (desde el enlace que te pasen, o desde la pestaña
   **Releases** del repositorio).
2. Ábrelo. Android pedirá permiso para **instalar apps de origen desconocido** desde esa app
   (navegador, Drive, WhatsApp…). Concédelo y pulsa **Instalar**.
3. Si Google Play Protect avisa de que la app es desconocida, pulsa **Más detalles → Instalar
   de todos modos**. Ocurre con cualquier app que no viene de Play Store.

Las versiones nuevas firmadas con la misma clave se instalan encima y conservan los favoritos.

## Compilar

Requisitos: JDK 17 o superior y Android SDK con la plataforma 36 (Android Studio lo instala solo).

```bash
./gradlew testDebugUnitTest   # tests
./gradlew assembleDebug       # APK de depuración: app/build/outputs/apk/debug/
./gradlew assembleRelease     # APK firmado: app/build/outputs/apk/release/ (requiere clave)
```

### Clave de firma

La clave **no está en el repositorio**. Para compilar el release en local, crea
`keystore.properties` en la raíz:

```properties
storeFile=/ruta/a/iptv-release.jks
storePassword=…
keyAlias=iptv
keyPassword=…
```

> ⚠️ Guarda la clave y sus contraseñas en un sitio seguro. Si se pierden, los usuarios
> tendrán que desinstalar la app (y perder los favoritos) para instalar versiones nuevas.

### GitHub Actions

Cada push y pull request ejecuta tests y lint y genera el APK como artefacto. Al crear un tag
`v1.2.0`, el APK se publica en **Releases** con `versionName` 1.2.0.

Para que el APK de CI salga firmado, añade estos secretos en
*Settings → Secrets and variables → Actions*:

| Secreto | Valor |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0 iptv-release.jks` |
| `SIGNING_STORE_PASSWORD` | contraseña del almacén |
| `SIGNING_KEY_ALIAS` | `iptv` |
| `SIGNING_KEY_PASSWORD` | contraseña de la clave |

Sin secretos se genera el APK de depuración.

## Estructura

```
app/src/main/java/es/julio/iptv/
├── IptvApplication.kt      contenedor de dependencias
├── MainActivity.kt         raíz: catálogo o reproductor
├── data/
│   ├── Channel.kt          modelo y normalización para búsqueda
│   ├── M3uParser.kt        parser M3U (Kotlin puro, con tests)
│   ├── ChannelFilter.kt    filtros, búsqueda e índice por país (puros)
│   ├── Countries.kt        códigos ISO, nombres y banderas
│   ├── PlaylistRepository  descarga, validación y caché
│   └── PreferencesStore    lista elegida, favoritos y migración
├── ui/
│   ├── CatalogViewModel    estado de la pantalla, carga y sesión de reproducción
│   ├── CatalogScreen.kt    lista, buscador, filtros y diálogo de lista
│   ├── CountrySheet.kt     selector de país
│   └── Theme.kt
└── player/
    ├── PlaybackController  ExoPlayer: cabeceras, foco de audio, errores, ciclo de vida
    └── PlayerScreen.kt     vídeo, pantalla completa y zapping
```

## Notas

- Algunos canales pueden estar caídos o bloqueados según el país; la app lo indica y
  permite probar el siguiente.
- Se permite tráfico HTTP porque muchos streams solo se sirven así. El parser solo acepta
  direcciones `http(s)`.
- La lista de iptv-org enlaza emisiones públicas de terceros. Antes de distribuir la app
  públicamente o en Google Play, revisa los derechos de las fuentes que vayas a ofrecer.

## Compilación de prueba sin filtro de deportes

Por defecto la app oculta los canales de deportes (`ContentPolicy`). Para una prueba local:

```bash
./gradlew assembleRelease -PhideSports=false   # o HIDE_SPORTS=false
```

Esa APK lleva el mismo versionName que la normal; no la publiques.
