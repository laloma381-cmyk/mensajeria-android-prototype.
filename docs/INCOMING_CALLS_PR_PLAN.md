# CAJUMA — flujo de llamadas entrantes (Issue #11)

## Alcance de esta PR

PR dedicada al flujo entrante sin Lobby. No modificar `CajumaLoginScreen`, Gradle ni la identidad permanente de firma Android (keystore, alias, contraseñas o huella).

## Estado y esquema verificado

- La tabla real usa `public.calls.call_status` (no `status`) y `public.call_participants.participant_status`.
- Estados de llamadas previos: `ringing`, `active`, `ended`, `missed`, `cancelled`.
- La migración `20261125023000_cajuma_incoming_calls_participant_rls.sql` amplía el CHECK con `accepted` y `rejected`, conserva los estados previos y limita las lecturas de llamadas a creador/participantes invitados.
- Las filas de `call_participants` quedan visibles únicamente para el usuario invitado correspondiente; solo el creador puede invitar miembros reales de la conversación. Las actualizaciones de participante quedan restringidas a su propio usuario.
- La migración se probó en una transacción `BEGIN/ROLLBACK` antes de aplicarse en producción al proyecto CAJUMA COMUNICACIÓN (`cxdfejzmeqrjhzupdhdb`).

## Android: implementación pendiente

La auditoría inicial encontró que el servicio foreground actual escucha mensajes/presencia, no invitaciones de llamada, y que no hay configuración Firebase Messaging. Por tanto, todavía no existe entrega fiable con proceso cerrado ni pantalla entrante implementada.

Implementar y verificar:
1. Suscripción Realtime autenticada a INSERT/UPDATE de `public.calls` y filtrado por participación explícita del usuario.
2. Canal `IMPORTANCE_HIGH`, sonido de tono mediante `AudioAttributes.USAGE_NOTIFICATION_RINGTONE` y vibración; permiso runtime `POST_NOTIFICATIONS`.
3. Notificación `CATEGORY_CALL` con `fullScreenIntent` solo cuando Android lo autorice y fallback heads-up.
4. Activity directa con `showWhenLocked` y `turnScreenOn`, mostrando perfil del llamante y botones Aceptar/Rechazar, sin Lobby.
5. Acciones idempotentes, timeout de 40 s, cierre/cancelación remota y detención inmediata de tono/vibración; al aceptar, abrir la sala Jitsi existente validada.
6. Pruebas unitarias, Release y `apksigner`; pruebas manuales en dos teléfonos (primer plano, segundo plano y bloqueo).

## FCM futuro (no configurado ni operativo)

Para recibir llamadas cuando Android haya terminado el proceso se necesitaría:
- `app/google-services.json` descargado desde el proyecto Firebase Android cuya package name coincida exactamente con `applicationId`.
- Firebase Cloud Messaging habilitado en ese proyecto.
- Una credencial de servidor FCM HTTP v1 (cuenta de servicio/ADC o credencial equivalente gestionada en backend), guardada exclusivamente como secreto del backend/Edge Function; nunca incluir una clave de servidor en el APK ni en Git.
- Registro y renovación del token FCM por usuario/dispositivo y una Edge Function autenticada que envíe el data message. Debe probarse entrega real en dispositivos; la mera presencia del JSON no demuestra FCM operativo.

## Restricciones de plataforma

Android 13+ requiere permiso de notificaciones. Android 14+ limita el uso de full-screen intents y puede exigir autorización especial. Un listener WebSocket foreground no garantiza entrega tras force-stop; FCM tampoco puede ejecutarse si el usuario fuerza la detención de la app hasta volver a abrirla.

## Estado

La migración SQL está aplicada y el contrato de estados/RLS queda ampliado. La parte Android, el APK Release, la firma y las pruebas en dos dispositivos siguen pendientes; no marcar esta PR como Ready ni afirmar que las llamadas entrantes funcionan hasta completar esos puntos.
