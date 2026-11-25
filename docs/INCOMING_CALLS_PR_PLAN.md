# CAJUMA — flujo de llamadas entrantes (Issue #11)

## Alcance de esta PR

Esta PR queda dedicada exclusivamente al flujo de llamadas entrantes. No cambia `CajumaLoginScreen`, Gradle ni la identidad de firma Android (keystore, alias, contraseñas o huella).

## Estado inicial auditado

- La app inicia llamadas salientes directamente con Jitsi mediante `launchCajumaCall()`.
- El manifiesto declara `POST_NOTIFICATIONS` y el servicio de Realtime en primer plano.
- El listener actual recibe cambios de `messages` y `cajuma_presence`; no existe todavía un contrato de señalización de llamadas entrantes ni una actividad de llamada entrante.
- El listener Realtime mantenido por un servicio foreground no garantiza entrega tras cierre forzado del proceso, detención del servicio por el sistema o restricciones del fabricante.
- No se encontró configuración de Firebase Messaging en el módulo Android. Por tanto, no se debe afirmar que FCM está operativo ni prometer recepción push con proceso muerto hasta integrar y probar credenciales/configuración FCM.

## Implementación requerida

1. Definir señalización autenticada de llamadas (invitación, respuesta, rechazo, cancelación y expiración), con RLS que limite cada evento a los participantes de la conversación.
2. Suscribir Realtime a las invitaciones dirigidas al usuario autenticado y validar destinatario, estado y caducidad antes de mostrar UI.
3. Crear canal de llamada entrante con `IMPORTANCE_HIGH`, sonido/vibración y permiso `POST_NOTIFICATIONS`; respetar el canal y los ajustes de sonido del usuario.
4. Crear una actividad entrante dedicada, con `showWhenLocked`, `turnScreenOn` y `fullScreenIntent` solo donde Android y los permisos lo permitan. La notificación debe abrir esta actividad directamente, nunca el Lobby ni una pantalla intermedia.
5. Implementar acciones idempotentes de aceptar/rechazar y transiciones de cancelación/expiración/llamada perdida. Cancelar la notificación y detener el tono inmediatamente en todos los terminales.
6. Al aceptar, abrir Jitsi en la sala asociada a la invitación validada; evitar generar un identificador de sala a partir de datos no confiables.
7. Añadir pruebas unitarias de transiciones/duplicados y pruebas manuales con dos dispositivos en primer plano, segundo plano, pantalla bloqueada y proceso terminado.

## Condiciones de plataforma

- Android 13+ requiere permiso runtime para publicar notificaciones.
- Android limita el uso de full-screen intents y puede exigir acceso especial; la app debe degradar a notificación heads-up/actividad al tocarla cuando no esté autorizado.
- Ninguna solución basada solo en un socket dentro del proceso garantiza entrega con la app forzada a detenerse. Para esa cobertura se necesita FCM correctamente configurado y probado (incluidas las restricciones de Android/OEM).
- No reproducir audio de llamada desde un servicio o notificación sin una invitación válida y vigente.

## Criterios de aceptación

- La invitación válida abre directamente la UI de llamada entrante, sin Lobby.
- Aceptar, rechazar, cancelar y expirar son operaciones idempotentes y coherentes entre dispositivos.
- La llamada perdida se registra una sola vez.
- El tono se detiene inmediatamente al aceptar, rechazar, cancelar o expirar.
- Las notificaciones respetan permisos y restricciones del sistema.
- Pruebas Release + verificación de firma permanente en CI.
- Verificación explícita de que `CajumaLoginScreen` y la configuración/identidad de firma permanecen sin cambios.

## Estado

Documento de alcance y auditoría inicial. La funcionalidad no se considera implementada hasta que el código, las migraciones, las pruebas de dos dispositivos y CI estén completos.
