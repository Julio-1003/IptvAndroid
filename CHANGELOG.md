# Cambios

## 1.2.5 — 2026-12-14

### Cambiado
- Nombre de la app: «IPTV» → «VAP TV».

### Añadido
- Interruptor de compilación `-PhideSports=false` (o `HIDE_SPORTS=false`) para desactivar
  el filtro de deportes/pago en pruebas locales. Por defecto sigue activo; la compilación
  sin filtro lleva el sufijo `-prueba` en el versionName.

## 1.2.4 — 2026-12-14

### Cambiado
- Logo oficial «Ven a Perú TV» del paquete de marca, con un recurso por situación:
  - Icono adaptativo (Android 8+): fondo blanco + `vp_foreground` (marca VP en zona segura).
  - Icono temático (Android 13+): `vp_mono` (silueta monocroma).
  - Android 7.x: iconos clásicos 48 dp cuadrado redondeado y redondo, generados desde `VenAPeruTV_Android_512.png`.
  - Smart TV: banner `vp_banner` (marca + texto «VEN A PERÚ TV»), con los recuadros casi blancos del original limpiados.
- Se eliminan los iconos/banner provisionales de 1.2.3 (`ic_launcher*`, `tv_banner`).
- Originales de la marca guardados en `docs/branding/` (el 512 px es para la ficha de tienda).

## 1.2.3 — 14 de diciembre de 2026

- **Nuevo logo «Ven a Perú TV».** Icono adaptativo (símbolo VP sobre fondo blanco, dentro de
  la zona segura), icono monocromo para los temas de Android 13+, iconos clásicos cuadrado y
  redondo para Android 7, y banner horizontal de Google TV / Android TV con símbolo y texto.

## 1.2.2 — 14 de diciembre de 2026

- **Aparece en la lista de apps de Android TV y Google TV.** La app se declara como app de TV
  (`LEANBACK_LAUNCHER`) y trae su banner (en 5 densidades, hasta 4K), así que ya no hace falta
  Sideload Launcher para abrirla.
- La pantalla táctil y la TV pasan a ser opcionales (`uses-feature required="false"`): la misma
  APK sirve para móvil, tablet y tele.

## 1.2.1 — 10 de diciembre de 2026

- **Sin canales de deportes.** Se ocultan por completo antes de construir el catálogo: no
  aparecen en la lista, los filtros, el índice por país ni el zapping. Se excluyen los grupos de
  deportes (Sports, Deportes…), las marcas deportivas conocidas (ESPN, DAZN, beIN, TUDN…) y los
  nombres con palabras de deportes que no son canales de noticias. Con la lista real: 517 canales
  ocultados, ninguno de otra temática.
- **Panel de error más claro:** opaco, y el botón ▶ del reproductor ya no se ve por detrás.
  Con un error, el nombre del canal y los botones ◀ ▶ siguen visibles en pantalla completa.
- 4 tests nuevos (27 en total).

## 1.2.0 — 9 de diciembre de 2026

### Filtro por país
- Cada canal sabe **en qué países se emite**. Con las listas de iptv-org se descarga en paralelo
  su índice por zona de emisión (`index.country.m3u`) y se cruza por dirección. Con datos reales:
  el 100% de los 11.451 canales tiene país, 190 países más «Internacional».
- Respaldo automático: si el índice no está disponible, o la lista es propia, se usa
  `tvg-country` o el país de origen del `tvg-id` (`La1.es@SD` → España).
- **Índice por país** creado una vez al cargar: elegir país no recorre la lista entera
  (el cruce tarda unos 40 ms y el filtro por país es inmediato).
- Chip **🌍 País** al principio de los filtros. Abre una hoja con buscador (por nombre en
  español, en inglés o por código), **sugeridos** (tu país y los que más canales tienen) y lista
  A–Z con banderas y número de canales.
- El país se combina con grupos, favoritos y búsqueda. Al elegir país, los grupos mostrados son
  solo los de ese país, y si el grupo activo no existe allí vuelve a «Todos».
- La app **recuerda el último país** elegido. ✕ en el chip lo quita.
- Banderas de los países de emisión en cada canal (hasta 3, «+n» si hay más).
- Mensaje específico si ninguno de tus favoritos se emite en el país elegido.
- 7 tests nuevos (23 en total): códigos y nombres de país, extracción, cruce y filtros combinados.

## 1.1.0 — 9 de diciembre de 2026

Versión de prueba que aplica las dos revisiones técnicas del proyecto (la primera, y la
revisión independiente con hallazgos 01–15). Entre paréntesis, el hallazgo que resuelve.

### Reproducción
- Añadidos los módulos **HLS** y **DASH** de Media3: los canales `.m3u8`, la mayoría en IPTV, ya se pueden reproducir (02).
- Cabeceras por canal (`User-Agent`, `Referer`) desde `#EXTVLCOPT` y desde el formato Kodi `url|User-Agent=…` (11).
- Redirecciones http↔https permitidas en los streams.
- Si una dirección sin extensión falla como archivo normal, se reintenta como HLS.
- Recuperación automática cuando un directo se queda atrás (`BEHIND_LIVE_WINDOW`).
- **Ciclo de vida:** al salir de la app o bloquear el móvil se para el stream (deja de gastar datos y batería) y se reanuda al volver (06).
- **Foco de audio:** se pausa con llamadas u otras apps de audio y al desconectar los auriculares (06).
- La pantalla no se apaga mientras se ve un canal.
- **Pantalla completa** al girar el móvil o con el botón, en modo inmersivo, con zapping lateral (14).
- Errores en lenguaje claro (caído, bloqueado, sin conexión, formato no compatible…), con botones **Reintentar** y **Probar el siguiente** (14).
- Controles desplazables: no se pierden en horizontal ni con letra grande (14).

### Lista de canales
- Parser reescrito: nombres con comas, varios grupos separados por `;`, `#EXTGRP`, URLs relativas, listas de solo direcciones, BOM y descarte de esquemas no admitidos (11).
- Duplicados exactos eliminados e **ids únicos y estables** por canal: se acabó el riesgo de cierre por claves repetidas (04).
- Descarga con **tiempos máximos**, límite de 50 MB y validación: un HTML o una lista vacía nunca sustituyen a la lista buena (09).
- **Caché en disco:** la app abre al instante con la última lista y funciona sin conexión para consultar canales y favoritos. Solo vuelve a descargar si la lista tiene más de 6 horas o pulsas ↻ (09).
- Parseo, búsqueda y filtros **fuera del hilo principal**, con 250 ms de espera al escribir (05).
- Búsqueda sin distinguir mayúsculas ni tildes.
- Una sola carga activa a la vez; la cancelación ya no se trata como error (15).
- Filtros especiales (Todos, Favoritos, Sin grupo) separados de los grupos reales con el mismo nombre (15).
- Mensajes distintos para «sin favoritos», «sin resultados», «grupo vacío» y «lista inválida» (14).
- Opción **Cambiar lista** para usar cualquier lista M3U propia o autorizada (08).
- Se restauran búsqueda, filtro y canal tras una recreación completa de la app (12).

### Favoritos
- Guardados por id de canal (tvg-id + nombre cuando existe), no por dirección del stream (12).
- Migración automática de favoritos guardados por dirección en la 1.0 (12).

### Interfaz y accesibilidad
- Borde a borde (obligatorio con API 35+), barras del sistema adaptadas al tema oscuro.
- Estrella de favorito con etiqueta para TalkBack («Añadir X a favoritos») (15).
- Todos los textos en `strings.xml`, listos para traducir (15).
- Icono propio (adaptativo, con versión monocroma) en lugar del genérico de Android.
- La lista conserva la posición al volver del reproductor.

### Build, firma y CI
- **targetSdk 36**, el nivel que Google Play exige desde el 31-08-2026 (01). Se compila contra Android 37.1 porque lo exigen Material3 1.5 y Coil 3.7.
- AGP 9.5.3 con Kotlin integrado, Gradle 9.6, Kotlin 2.4.20 y librerías al día (Compose BOM 2026.12, Media3 1.11.1, Coil 3.7, Activity 1.13, Lifecycle 2.11.1).
- **Gradle wrapper** incluido, con checksum de la distribución, y `android.useAndroidX=true` declarado (03).
- Catálogo de versiones `gradle/libs.versions.toml`.
- Identificador propio `es.julio.iptv` (Google Play rechaza `com.example`) **[provisional]**.
- **Firma release con clave estable** y `versionCode` creciente: las actualizaciones se instalan encima sin perder favoritos (07).
- R8 activado (minificación y reducción de recursos).
- CI: tests y lint en cada push y pull request, APK firmado si hay secretos, permisos de escritura solo para publicar Releases (13).
- Dependabot para proponer actualizaciones mensuales.
- 16 tests unitarios del parser y los filtros (13).

### Pendiente (no incluido en esta versión)
- Reproducción en segundo plano con notificación (`MediaSessionService`), Picture-in-Picture y Chromecast.
- Android TV (navegación con mando), guía de programación (EPG) y filtros por país o idioma.
- Para Google Play: AAB, política de privacidad, ficha de seguridad de datos, prueba cerrada y revisión de derechos de las fuentes (08).
- Probar con la lista real de iptv-org y en dispositivos reales (lo hará el tester).
