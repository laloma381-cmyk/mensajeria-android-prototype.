# Requisito funcional: CAJUMA sin SIM y llamadas con pantalla bloqueada

## Objetivo
Una persona debe poder utilizar CAJUMA en un teléfono o tableta que no tenga tarjeta SIM, eSIM ni número de teléfono, siempre que disponga de conexión Wi-Fi a Internet.

## Caso de uso prioritario
- La hija utiliza en casa un teléfono sin SIM conectado al Wi-Fi.
- El padre sale de casa y utiliza los datos móviles de su propio operador.
- El padre inicia una llamada de voz o videollamada desde CAJUMA.
- La hija recibe un aviso de llamada entrante por Wi-Fi, incluso si CAJUMA está en segundo plano y el teléfono está bloqueado.
- La pantalla de llamada muestra el nombre visible de CAJUMA de quien llama (por ejemplo, «Papá te está llamando»), su foto de perfil si existe y botones claros para contestar o rechazar.
- La hija puede contestar y hablar por Internet; no se inicia una llamada de la red telefónica.
- Ambos pueden intercambiar mensajes, fotos y vídeos sin que CAJUMA solicite o almacene sus números telefónicos.

## Identidad del llamante y contactos
- La identidad se basa en la cuenta autenticada de CAJUMA (UUID interno y nombre visible/nombre de usuario), nunca en el número SIM.
- El usuario puede guardar o reconocer familiares en el directorio de CAJUMA con nombres como «Papá», «Mamá», «Abuela» o «Tía».
- Mostrar el nombre de contacto que el destinatario haya asignado, si existe; si no, mostrar el nombre visible de la cuenta que llama.
- No leer la agenda del teléfono ni solicitar permisos de contactos como requisito. La agenda familiar puede gestionarse dentro de CAJUMA.
- No confiar en un nombre enviado libremente por el dispositivo que llama: el backend debe asociar la identidad a la cuenta autenticada para evitar suplantaciones.

## Requisitos de producto
1. El registro y el inicio de sesión se realizan con correo electrónico y contraseña; no pedir ni verificar número de teléfono.
2. No utilizar SMS, llamadas telefónicas convencionales ni OTP por SMS como requisito de autenticación.
3. Identificar a los usuarios mediante su UUID interno y nombre de usuario de CAJUMA.
4. Permitir llamadas VoIP y videollamadas sobre Wi-Fi o datos móviles.
5. Las llamadas entrantes deben avisar al usuario aunque la aplicación esté en segundo plano o el dispositivo esté bloqueado, mediante notificaciones push de alta prioridad y señalización de llamadas.
6. Mostrar una notificación de llamada entrante con nombre/foto del llamante, tipo de llamada y acciones para contestar o rechazar. Al pulsarla, abrir la interfaz de llamada.
7. Usar los mecanismos Android adecuados para llamadas entrantes (por ejemplo, notificación CallStyle y actividad de llamada a pantalla completa cuando esté permitido por la versión del sistema y los permisos). Si Android no permite abrir pantalla completa, mantener una notificación visible y accionable en la pantalla bloqueada.
8. Solicitar y explicar el permiso de notificaciones. Solicitar micrófono y cámara solo cuando se utilicen esas funciones. Respetar los ajustes de pantalla bloqueada, No molestar y notificaciones del usuario.
9. Permitir controlar quién puede llamar al usuario y bloquear/reportar cuentas.
10. No prometer que una llamada entrante funcionará si el dispositivo está apagado, sin Internet, con notificaciones deshabilitadas o con restricciones de batería que impidan recibir avisos.
11. No solicitar permisos de llamadas telefónicas ni acceso al registro de llamadas para ofrecer llamadas dentro de CAJUMA.

## Condiciones técnicas pendientes
- Integrar un SDK de llamadas en Android (por ejemplo, LiveKit/WebRTC).
- Implementar señalización, creación de salas y emisión de tokens temporales desde backend seguro.
- Configurar Firebase Cloud Messaging (FCM) con prioridad apropiada para avisos de llamada y un servicio backend que envíe avisos solo a los dispositivos vinculados a la cuenta destinataria.
- Implementar un flujo robusto de llamada entrante: crear llamada, enviar push, mostrar notificación, aceptar/rechazar, cancelar en todos los dispositivos y expirar llamadas no contestadas.
- Implementar notificación Android de llamada compatible con la versión de Android, con canal propio, sonido/vibración configurables y acciones contestar/rechazar.
- Evaluar la integración con Android Telecom/Core-Telecom para una experiencia de llamada consistente, sin convertirla en una llamada telefónica convencional.
- Implementar actividad de llamada a pantalla completa únicamente donde Android lo permita y cuando se cumplan los requisitos y permisos aplicables; disponer de fallback con notificación.
- Gestionar token FCM por dispositivo, rotación, cierre de sesión y eliminación segura.
- Probar dos dispositivos: uno sin SIM con Wi-Fi y otro con datos móviles, incluyendo aplicación en primer plano, segundo plano y pantalla bloqueada.
- Probar permiso de notificaciones denegado, dispositivo en No molestar, ahorro de batería, pérdida de conexión, llamada cancelada y varios dispositivos por cuenta.
- Validar consumo de batería, reconexión y permisos de cámara/micrófono.

## Criterios de aceptación
- Un dispositivo Android sin SIM puede crear una cuenta con correo y contraseña.
- Con Wi-Fi, puede enviar y recibir mensajes y aceptar una llamada CAJUMA.
- Otro dispositivo conectado solo por datos móviles puede llamar al primero.
- Con el dispositivo destinatario bloqueado y CAJUMA en segundo plano, aparece un aviso de llamada con el nombre del familiar y acciones para contestar/rechazar, siempre que el sistema permita notificaciones y exista Internet.
- La identidad que aparece es el contacto guardado en CAJUMA o, en su defecto, el nombre visible de la cuenta autenticada.
- Ningún paso exige un número telefónico ni permiso de agenda del sistema.
- La llamada es una llamada por Internet dentro de CAJUMA, no una llamada de la red telefónica.
