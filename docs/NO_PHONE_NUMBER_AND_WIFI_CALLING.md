# Requisito funcional: CAJUMA sin SIM ni número de teléfono

## Objetivo
Una persona debe poder utilizar CAJUMA en un teléfono o tableta que no tenga tarjeta SIM, eSIM ni número de teléfono, siempre que disponga de conexión Wi-Fi a Internet.

## Caso de uso prioritario
- La hija utiliza en casa un teléfono sin SIM conectado al Wi-Fi.
- El padre sale de casa y utiliza los datos móviles de su propio operador.
- El padre inicia una llamada de voz o videollamada desde CAJUMA.
- La hija recibe la llamada por Internet a través del Wi-Fi y puede contestar.
- Ambos pueden intercambiar mensajes, fotos y vídeos sin que CAJUMA solicite o almacene sus números telefónicos.

## Requisitos de producto
1. El registro y el inicio de sesión se realizan con correo electrónico y contraseña; no pedir ni verificar número de teléfono.
2. No utilizar SMS, llamadas telefónicas convencionales ni OTP por SMS como requisito de autenticación.
3. Identificar a los usuarios mediante su UUID interno y nombre de usuario de CAJUMA.
4. Permitir llamadas VoIP y videollamadas sobre Wi-Fi o datos móviles.
5. Las llamadas entrantes deben poder avisar al usuario aunque la aplicación esté en segundo plano o el dispositivo esté bloqueado, mediante notificaciones push y un servicio de señalización de llamadas.
6. La aplicación debe solicitar permisos de micrófono y cámara solo cuando se utilicen esas funciones.
7. Permitir controlar quién puede llamar al usuario y bloquear/reportar cuentas.
8. No prometer que una llamada entrante funcionará si el dispositivo está apagado, sin Internet, con notificaciones deshabilitadas o con restricciones de batería que impidan recibir avisos.
9. No solicitar permisos de llamadas telefónicas ni acceso al registro de llamadas para ofrecer llamadas dentro de CAJUMA.

## Condiciones técnicas pendientes
- Integrar un SDK de llamadas en Android (por ejemplo, LiveKit/WebRTC).
- Implementar señalización, creación de salas y emisión de tokens temporales desde backend seguro.
- Configurar notificaciones push Android (FCM) y el flujo de llamada entrante.
- Implementar notificación de llamada compatible con la versión de Android y sus permisos.
- Probar dos dispositivos: uno sin SIM con Wi-Fi y otro con datos móviles, incluyendo aplicación en primer plano, segundo plano y pantalla bloqueada.
- Validar consumo de batería, reconexión y permisos de cámara/micrófono.

## Criterios de aceptación
- Un dispositivo Android sin SIM puede crear una cuenta con correo y contraseña.
- Con Wi-Fi, puede enviar y recibir mensajes y aceptar una llamada CAJUMA.
- Otro dispositivo conectado solo por datos móviles puede llamar al primero.
- Ningún paso exige un número telefónico.
- La llamada es una llamada por Internet dentro de CAJUMA, no una llamada de la red telefónica.
