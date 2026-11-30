# IPTV Android

App sencilla para Android que carga la lista pública `https://iptv-org.github.io/iptv/index.m3u`,
permite buscar canales, filtrar por grupo, marcar favoritos y cambiar de canal (Anterior / Siguiente).

## Descargar el APK (sin instalar nada)
1. Sube esta carpeta a un repositorio de GitHub (ver instrucciones abajo).
2. Entra en la pestaña **Actions** del repositorio y abre la última ejecución de **Build APK**.
3. En la sección **Artifacts** descarga `IptvApp-debug` (contiene `app-debug.apk`).
4. Para una versión fija: crea un tag `v1.0.0` y el APK aparecerá en **Releases**.

## Instalar en el móvil
1. Copia el APK al móvil o ábrelo desde el navegador.
2. Permite "Instalar apps desconocidas" para ese origen cuando Android lo pida.

## Compilar en tu PC (alternativa)
Abre la carpeta en Android Studio, espera a la sincronización de Gradle y usa Build > Build APK(s).

## Notas
- Los favoritos se guardan en el dispositivo.
- Algunos streams pueden estar caídos o restringidos por país; la app muestra el error.
- Se permite tráfico HTTP porque muchos streams lo usan.
