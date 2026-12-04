# Go Music Next (nombre provisional)

Proyecto Android nuevo e independiente, sin código de Metrolist. Java + vistas Android; diseño oscuro original con inspiración visual de Apple Music.

## Funciones iniciales
- Busca perfiles en MusicBrainz y filtra grabaciones por identificador exacto del artista y lanzamiento con estado Official. Puede haber errores o faltantes en la base de datos.
- Muestra créditos, nombre de grabación y lanzamiento; enlace a ficha y búsqueda en Apple Music.
- Reproduce audio local seleccionado mediante el selector de Android; lee sus metadatos y carátula incrustada.
- Letras LRC importadas por el usuario: tiempo por línea, resaltado brillante y desplazamiento automático.
- Compilación de APK debug mediante GitHub Actions. La reproducción de audio local se pausa al pasar a segundo plano.
- No contiene un servicio de streaming comercial: MusicBrainz proporciona metadatos, no audio. El acceso a canciones completas requiere una integración autorizada (MusicKit para Android, por ejemplo, con token de desarrollador y suscripción cuando corresponda). No se prometen disponibilidad universal ni ausencia de fallos. Las letras remotas requieren autorización y una fuente apropiada.

## Compilación
Java 17, Gradle 8.11.1, Android SDK 35. `gradle :app:assembleDebug`. En Actions > Build Android > Run workflow, seleccionar la rama go-music-next y debug. El ZIP Go-Music-Next-Android contiene el APK de prueba. No se ha realizado prueba de ejecución en un dispositivo.

## Fuentes
https://musicbrainz.org/doc/MusicBrainz_API
https://developer.apple.com/musickit/
