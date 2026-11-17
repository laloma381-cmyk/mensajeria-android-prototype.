# CAJUMA — Comunicación Familiar

## Objetivo
Convertir CAJUMA en una aplicación privada de comunicación familiar. La experiencia visual combina:
- La referencia "ConectaFamilia": inicio cálido, recuerdos, galería, directorio y conversaciones familiares.
- La base técnica ya existente: Android nativo con Kotlin/Jetpack Compose, autenticación y datos en Supabase.
- Una navegación sencilla, legible y accesible para familiares de distintas edades.

## Diseño y navegación
Paleta propuesta: verde azulado, crema claro y acentos coral suaves. Evitar la apariencia oscura de prototipo como interfaz final.

Barra inferior:
1. **Chats**: lista de conversaciones, último mensaje, hora, mensajes no leídos y acceso a nuevo chat.
2. **Galería**: fotos y vídeos compartidos por la familia, organizados por conversación/álbum y fecha.
3. **Directorio**: familiares, búsqueda, perfil, estado de conexión y acciones de mensaje/llamada.
4. **Perfil**: nombre, foto, privacidad, notificaciones, dispositivos y cerrar sesión.

Inicio de Chats:
- Cabecera CAJUMA y avatar/perfil.
- Sección "Recuerdos de hoy" con contenido multimedia reciente.
- Accesos a "Familia general", "Los abuelos", "Papá y mamá" y otros grupos creados por el usuario; no precargar contactos ficticios.
- Estados vacíos claros cuando aún no existan conversaciones o medios.

## Mensajería
- Conversaciones privadas y grupos.
- Mensajes de texto, respuestas, edición/eliminación controlada, confirmaciones de lectura y marcas de hora.
- Adjuntos: fotografías, vídeos, documentos y notas de voz.
- Indicadores de envío, enviado, entregado y leído cuando el backend lo soporte.
- Actualización en tiempo real mediante Supabase Realtime; evitar depender de sondeos cada pocos segundos.
- Búsqueda de mensajes y compartir contenido desde Android.

## Llamadas y videochat
- Llamada de voz individual.
- Videollamada individual con cámara frontal/trasera.
- Videollamada grupal con cuadrícula adaptable, participantes, anfitrión, silenciar micrófono, apagar/encender cámara, altavoz, cambiar cámara y colgar.
- Pantalla previa para comprobar cámara/micrófono y seleccionar dispositivos.
- Invitación a una llamada desde un chat o grupo; avisos de llamada entrante, perdida y finalizada.
- Estados de conexión, reconexión y salida de participantes.

**Requisito técnico real:** WebRTC para audio/vídeo y un canal de señalización autenticado para negociar sesiones y participantes. Supabase puede coordinar invitaciones y señalización, pero no sustituye a los servidores ICE. Configurar STUN y, para conexiones difíciles, TURN. Para llamadas grupales con calidad y escalabilidad, evaluar un SFU (por ejemplo, LiveKit) en lugar de una malla P2P completa. Las credenciales/secretos del proveedor deben residir en servidor, nunca en el APK.

No mostrar botones de llamada como funcionales hasta que la señalización, permisos, ciclo de vida, notificaciones y pruebas entre dispositivos estén implementados.

## Backend y seguridad
- Mantener Supabase Auth como identidad.
- Perfiles y membresías con Row Level Security.
- Añadir tablas para adjuntos, llamadas, participantes, invitaciones y eventos de llamada.
- Storage privado para archivos; URLs firmadas y políticas por pertenencia a conversación.
- Validar que solo miembros puedan leer conversaciones, mensajes, archivos y metadatos de llamadas.
- Bloqueo/denuncia, controles de invitación a grupos y salida/eliminación de grupos.
- Nunca exponer service-role keys en Android.
- Política de privacidad, retención/borrado de cuenta y permisos transparentes.

## Accesibilidad y experiencia familiar
- Texto escalable, botones grandes y etiquetas descriptivas.
- Contraste suficiente y estados visuales además del color.
- Confirmaciones antes de acciones destructivas.
- Notificaciones configurables por conversación y horario.
- Sin contactos, mensajes, fotos ni estados inventados en producción.

## Plan de entrega
### Fase 1 — Base estable
- Corregir y validar esquema SQL y políticas RLS.
- Probar registro, confirmación de correo, inicio/cierre de sesión y recuperación.
- Probar dos cuentas reales y conversaciones privadas/grupales.
- Añadir perfiles/directorio y navegación principal.

### Fase 2 — Multimedia
- Storage privado, carga/descarga de fotos y vídeos, galería, notas de voz y notificaciones push.
- Realtime para mensajes y presencia con límites de privacidad.

### Fase 3 — Voz y vídeo
- Integrar proveedor/servidor de señalización y WebRTC/SFU.
- Implementar llamadas individuales y grupales, permisos, notificaciones entrantes y reconexión.
- Probar en redes Wi-Fi y móviles, Android en segundo plano y varios fabricantes.

### Fase 4 — Publicación
- Pruebas de seguridad y accesibilidad, política de privacidad, firma Release, AAB y ficha de Google Play.

## Estado verificado al iniciar este trabajo
El repositorio ya contiene una app Android Kotlin/Compose, autenticación Supabase, conversaciones y envío/lectura de mensajes básicos. La compilación debug anterior terminó correctamente. Esto no demuestra todavía que estén listas las llamadas, el chat multimedia, las notificaciones ni la publicación Release. Esas funciones requieren implementación y pruebas reales antes de anunciarlas como disponibles.
