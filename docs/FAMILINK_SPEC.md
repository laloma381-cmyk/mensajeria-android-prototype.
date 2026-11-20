# FamiLink — Especificación maestra

## Identidad
- Nombre: FamiLink.
- Lema: Conectados siempre.
- Aplicación de comunicación familiar con Modo Infantil y Modo Adulto.

## Selección de modo
Después de aceptar condiciones e iniciar sesión, mostrar una pantalla para elegir Modo Infantil o Modo Adulto. Guardar la selección localmente para conservarla entre aperturas. Mantener un selector visible y accesible desde la pantalla principal y las conversaciones para cambiar libremente de modo en cualquier momento, sin PIN, bloqueo, cierre de sesión ni pérdida de datos. Ambos modos usan la misma cuenta, contactos, conversaciones, base de datos y servicios. La selección no crea permisos ni controles parentales por sí sola.

## Modo Adulto
Inspiración visual: Telegram con Material 3.
- Buscador superior.
- Avatar, nombre, último mensaje y hora en cada conversación.
- Conversaciones fijadas arriba.
- Prioridad visual para conversaciones familiares.
- Centro Familiar, contactos, recuerdos, llamadas y ajustes.
- Chat con texto, fotografías, audio, dibujos, archivos, emojis y stickers según las funciones realmente disponibles.
- Indicadores de envío/recepción/lectura únicamente cuando el backend proporcione esos estados.
- Estados de conexión Online, red local, Bluetooth, LoRa y sin conexión solo cuando los transportes informen estados verificables. No inventar presencia ni conectividad.

## Modo Infantil
- Interfaz simplificada, botones grandes y lenguaje claro.
- Accesos previstos: hablar con Papá, audio, foto, dibujo, corazón y ayuda.
- Botón SOS persistente previsto, con confirmación real de entrega.
- Los controles parentales y contactos autorizados requieren implementación y validación de backend; no deben simularse mediante elementos visuales.

## Centro Familiar
Espacio previsto para miembros, perfiles, contactos autorizados, actividad y preferencias familiares. Respetar permisos y políticas de seguridad existentes.

## Objetivo de conectividad
Wi-Fi Direct, Bluetooth Mesh, LoRa y redes locales son líneas de evolución. La versión actual depende de los servicios de Internet que ya utiliza. No afirmar comunicación sin Internet hasta implementar y probar dichos transportes.

## Reglas técnicas obligatorias
No modificar Supabase, tablas, RLS, autenticación, OAuth/PKCE, deep links, mensajería, contactos, conversaciones, transportes actuales, Jitsi, seguridad, applicationId, keystore ni secretos de GitHub durante el rediseño visual.
Se permite modificar pantallas, navegación, colores, iconografía y componentes Jetpack Compose/Material 3.
Conservar modelos, repositorios, servicios y compatibilidad arquitectónica.

## Validación antes de distribuir
Probar registro, inicio de sesión, Google OAuth, recuperación, conversaciones, mensajes, fotos, archivos, audio, llamadas, videollamadas, permisos, cambio de modo y persistencia de sesión. Verificar que el APK se firma con el keystore permanente y puede actualizar la instalación existente.

## Estado de implementación
La entrega actual incorpora selección inicial de modo y cambio libre entre Modo Infantil y Modo Adulto desde la pantalla principal y desde una conversación, guardando la elección localmente. También corrige saltos de línea escapados en el archivo de ajustes que impedían compilar el código Kotlin. No constituye todavía la implementación visual completa y diferenciada del Modo Infantil, el rediseño completo del Modo Adulto, Centro Familiar, SOS, estados de transporte ni estados de lectura. Estas funciones deben añadirse por fases y conectarse a servicios reales sin alterar la infraestructura protegida.
