# Guía de pruebas · IPTV 1.2.0

Gracias por probar la app. Son unos 20 minutos. Anota el resultado de cada punto
(✅ bien / ❌ falla / ⚠️ raro) y, si algo falla, una captura o una frase de qué pasó.

**Antes de empezar, apunta:** modelo del móvil y versión de Android
(Ajustes → Información del teléfono).

## 1. Instalación
- [ ] Se instala sin errores. Si Android pide permiso para «orígenes desconocidos» o Play Protect avisa, es normal: acepta.
- [ ] El icono de la app es un televisor azul, no el robot verde genérico.

## 2. Primera carga
- [ ] Al abrir aparece «Descargando lista de canales…» y luego la lista. Anota cuántos segundos tarda.
- [ ] El título muestra «Canales (número)».
- [ ] La lista se desplaza con fluidez, sin tirones.

## 3. Búsqueda y filtros
- [ ] Busca «noticias» y luego «NOTICIAS»: salen los mismos resultados.
- [ ] Busca algo con tilde sin ponerla (por ejemplo «musica»): encuentra «Música».
- [ ] Escribir rápido en el buscador no congela la app.
- [ ] Busca algo que no exista: sale «No hay canales que coincidan…».
- [ ] Pulsa varios chips de grupo (News, Sports…): la lista cambia.
- [ ] Pulsa «★ Favoritos» sin tener ninguno: sale el mensaje «Aún no tienes favoritos…».

## 3b. Filtro por país (nuevo en 1.2.0)
- [ ] Pulsa el chip «🌍 País»: se abre una lista con banderas y número de canales.
- [ ] Arriba, en «Sugeridos», aparece tu país primero.
- [ ] Busca «japon», «japan» y «jp»: las tres encuentran Japón.
- [ ] Elige España: la lista se filtra al instante y los grupos de abajo cambian.
- [ ] Combina España + un grupo (por ejemplo, News) + una búsqueda: los resultados tienen sentido.
- [ ] Pulsa ✕ en el chip: vuelven todos los canales.
- [ ] Elige un país, cierra la app del todo y ábrela: sigue ese país seleccionado.
- [ ] Cada canal muestra banderas de los países donde se emite.

## 4. Reproducción (lo más importante)
- [ ] Abre **al menos 10 canales distintos** de varios grupos. Anota cuántos se ven bien y cuántos dan error.
- [ ] Cuando un canal falla, el mensaje se entiende y los botones **Reintentar** y **Probar el siguiente** funcionan.
- [ ] Anterior / Siguiente cambian de canal; el contador «n / total» es correcto.
- [ ] La pantalla no se apaga mientras ves un canal (déjalo 3–4 minutos sin tocar).

## 5. Pantalla completa
- [ ] Gira el móvil en horizontal: el vídeo ocupa toda la pantalla y se ocultan las barras.
- [ ] El canal **no se corta ni vuelve a cargar** al girar.
- [ ] Toca el vídeo: aparecen el nombre y los botones ◀ ▶ laterales.
- [ ] Con el móvil en vertical, pulsa «Pantalla completa»: pasa a horizontal. El botón Atrás sale de la pantalla completa.

## 6. Interrupciones
- [ ] Viendo un canal, pulsa Inicio: **el sonido se para**. Vuelve a la app: el canal se reanuda.
- [ ] Bloquea el móvil y desbloquéalo: igual.
- [ ] Recibe una llamada (o pide que te llamen): el canal se pausa.
- [ ] Con auriculares puestos, desconéctalos: el canal se pausa (no suena por el altavoz de golpe).

## 7. Favoritos
- [ ] Marca 3 canales con ☆: la estrella se pone amarilla.
- [ ] El filtro «★ Favoritos» muestra solo esos 3.
- [ ] Cierra la app del todo (deslízala fuera de recientes) y vuelve a abrirla: los favoritos siguen ahí.

## 8. Sin conexión
- [ ] Activa el modo avión y abre la app: aparece la lista guardada, con un aviso arriba de que no se pudo actualizar.
- [ ] Los favoritos siguen visibles. (Reproducir no funcionará sin conexión: es lo esperado.)
- [ ] Quita el modo avión y pulsa «Reintentar» o ↻: el aviso desaparece.

## 9. Cambiar lista (opcional)
- [ ] «Cambiar lista» → escribe una dirección que no empiece por http: el botón Guardar se desactiva.
- [ ] «Usar la predeterminada» vuelve a la lista original.

## 10. Accesibilidad (opcional)
- [ ] Con letra grande (Ajustes → Pantalla → Tamaño de fuente al máximo), los botones del reproductor siguen accesibles desplazando.
- [ ] Con TalkBack activado, la estrella se anuncia como «Añadir [canal] a favoritos».

## Al terminar
Envía: modelo y versión de Android, la lista de ❌ y ⚠️ con una frase cada uno, cuántos
canales de los 10 se vieron bien, y cualquier otra cosa que te haya llamado la atención.
