# YouTube: búsqueda comercial y reproducción oficial

- El catálogo de grabaciones de MusicBrainz es independiente del servicio de reproducción.
- Sin clave, se consultan enlaces de grabaciones de MusicBrainz y oEmbed de YouTube. Se exige coincidencia exacta del identificador de canal o handle vinculado al artista y del título. No se afirma que oEmbed certifique una licencia.
- Con YouTube Data API v3, se resuelven canales vinculados mediante sus identificadores, handles o nombres de usuario. Se buscan vídeos únicamente en esos canales y se comprueban categoría musical, título, disponibilidad regional en Perú, estado público, indicador de contenido licenciado y, cuando existe, duración aproximada.
- No se extrae audio de YouTube, no se omiten anuncios, no se descargan vídeos ni se reproducen en segundo plano. Si la inserción es posible, se abre el reproductor oficial dentro de la app; en otro caso, se ofrece YouTube.
- Para activar las búsquedas ampliadas, crea un proyecto en Google Cloud, activa YouTube Data API v3, crea una clave propia con restricciones apropiadas a Android y a la API, e introdúcela en Ajustes. No compartas la clave en GitHub. El límite de cuota y la disponibilidad dependen de Google. La huella del APK debug puede cambiar entre compilaciones de GitHub.
- La coincidencia conservadora puede omitir grabaciones oficiales, canales no vinculados o vídeos no disponibles. No equivale a una garantía de cobertura universal.
- Pendiente: pruebas de extremo a extremo con una clave real, dispositivo y disponibilidad por región.
- Documentación: https://developers.google.com/youtube/v3/docs/search/list y https://developers.google.com/youtube/terms/required-minimum-functionality .
