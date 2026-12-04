# Especificación de Go Music Next — hoja de ruta y aceptación

Referencia: documento «Especificación completa: aplicación de música» aportado por el propietario. Objetivo: experiencia profesional comparable a Spotify/Apple Music, con identidad propia y prioridad Android.

## Reproducción
- Básica: reproducir/pausar, anterior/siguiente, progreso, volumen, repetir una/todas/desactivado, aleatorio.
- Cola: consultar, reordenar, quitar con confirmación, añadir y reproducir a continuación.
- Crossfade, gapless, normalización, ecualizador con preajustes y ajuste personalizado.
- Velocidad (podcasts), temporizador, letras sincronizadas a pantalla completa, mini-reproductor persistente y reproductor expandido.
- Salidas Bluetooth, Chromecast, AirPlay según plataforma; calidades automática, baja, normal, alta, sin pérdida, Hi-Res y espacial cuando el proveedor lo permita.

## Biblioteca y descubrimiento
- Canciones, álbumes, artistas, playlists, podcasts, favoritos; crear, editar, eliminar y colaborar en playlists; descargas autorizadas con estado; historial; lista/cuadrícula; ordenar/filtrar y ocultar contenido.
- Buscar canción/artista/álbum/playlist/letra/género, voz, sugerencias y recientes.
- Identidad de artista y grabación: no mezclar resultados ajenos; mostrar créditos, lanzamiento y carátula. Recomendaciones, radios, mezclas diarias, descubrimiento semanal, novedades, géneros, estados de ánimo y actividades, resumen anual.

## Cuenta y ajustes
- Inicio con correo, Google, Apple/redes según soporte; recuperación, cambio de correo, perfil público/privado, foto, usuario.
- Suscripción, planes, prueba, cambio de plan, pagos y facturas; cerrar una o todas las sesiones.
- Audio: calidad online/descargas, normalización, EQ y crossfade. Datos: Wi-Fi, ahorro y límite de caché. Almacenamiento: uso, borrar caché/descargas.
- Notificaciones de lanzamientos, conciertos, amigos y recordatorios; privacidad, sesión privada, actividad y visibilidad; contenido explícito/edad; idioma y región; dispositivos; versión, términos, privacidad, licencias y diagnóstico.

## Apariencia y accesibilidad
- Temas claro/oscuro/sistema; acento, fondo dinámico de carátula, tamaños de carátula/texto, densidad, pestañas configurables, posición del mini-reproductor, movimiento reducido, alto contraste, iconos y fondo del reproductor.
- TalkBack en Android, VoiceOver en iOS; controles etiquetados, texto escalable, descripciones visuales, contraste; navegación por teclado en web.
- Zonas táctiles Android >=48dp, iOS >=44pt. Todo gesto debe tener alternativa con botón.

## Sistema, ayuda y navegación
- Widgets, controles de bloqueo/notificaciones, actividad en vivo/Dynamic Island en iOS, asistentes de voz, Android Auto/CarPlay, auriculares, Apple Watch/Wear OS, modo conducción.
- Ayuda, FAQ, diagnóstico, reporte de problemas, comentarios, estado de servicio y tutorial.
- Android: atrás del sistema y predictivo donde corresponda; deslizar abajo para minimizar reproductor/cerrar hojas, pulsación larga para seleccionar, evitar conflictos de gestos.
- iOS futuro: atrás desde borde, hojas y reproductor minimizables, carruseles, menús contextuales, acciones al deslizar y deshacer.
- Web futura: historial atrás/adelante, Escape, clic fuera, espacio/flechas/M, foco de modales.

## Salidas y acciones
- Cancelar no guarda, Cerrar (X), Listo/Guardar confirma; preguntar antes de descartar cambios. Tocar fuera solo cierra menús sin datos pendientes. Pestaña activa vuelve a su raíz.
- Atrás raíz minimiza o confirma salida; respetar configuración de audio en fondo; persistir canción/posición/cola/pestaña y restaurar; confirmar cierre de sesión y borrar datos sensibles.
- Confirmar acciones destructivas y permitir deshacer cuando corresponda; distinguir quitar de biblioteca de eliminar archivo; verbos específicos.
- Carga con esqueletos, vacío útil, error con causa y reintento, estado offline y acceso a descargas, sesión expirada sin perder contexto.
- Animaciones coherentes, respuesta inmediata, opción de reducir movimiento y feedback háptico sutil.

## Calidad y aceptación
- Sin pérdida de datos no confirmada, restauración correcta, acciones destructivas confirmables o reversibles, gestos con botón alternativo, lectores de pantalla y tamaños táctiles.
- Probar con TalkBack y, en plataformas futuras, VoiceOver/teclado; documentar gestos y medir carga, reproducción y cierre de sesión.
- MVP: reproducción, cola, mini-reproductor, playlists/favoritos, búsqueda canción/artista, sesión, audio/temas, navegación y confirmaciones.
- Completa: descargas, EQ, letras, widgets, integraciones, colaboración, recomendaciones, accesibilidad y analítica.
- Interno: autenticación segura y renovación de tokens, streaming adaptativo, caché/descargas sincronizadas, licencias/regiones, sincronización entre dispositivos, pruebas A/B/feature flags, pagos e internacionalización.

## Estado de implementación Android (no equivale a pruebas de dispositivo)
- Código incorporado: audio local, cola persistente, favoritos, anterior/siguiente, volumen, repetición/aleatorio, temporizador, mini-reproductor, restauración de canción/posición, atrás raíz, confirmación de quitar de la cola, MusicBrainz con filtro por ID, carátulas por lanzamiento, LRCLIB por coincidencia y LRC local.
- Pendiente: pruebas en dispositivo, playlists independientes, historial, búsqueda general, diseño completo adaptable, accesibilidad comprobada y todas las demás funciones descritas.
- Dependencias externas: catálogo comercial completo, letras con licencia, descarga autorizada, cuenta/servidor, sincronización, pagos y recomendaciones. MusicBrainz proporciona metadatos y no streaming comercial. No prometer disponibilidad universal ni ausencia de fallos.
- iOS y web son futuras plataformas; Dynamic Island, CarPlay y AirPlay no son criterios de aceptación del APK Android actual.
