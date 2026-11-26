# CAJUMA — Auditoría técnica inicial
Fecha: 26/11/2026
Rama base: main
Commit auditado: b6fcd6fe43caa868c4e13f65284b10d4438f5e24

## Estado verificado
- Proyecto Android nativo en Kotlin y Jetpack Compose.
- Backend integrado con Supabase (autenticación, datos y tiempo real).
- El árbol del proyecto incluye mensajería, contactos, ajustes, administración, zona infantil, llamadas/videollamadas y facturación VIP.
- La última ejecución de GitHub Actions consultada terminó correctamente: compilación release, verificación del paquete firmado y publicación en GitHub Release.
- No se han encontrado marcadores TODO/FIXME en la búsqueda inicial.

## Hallazgos y prioridades
### P0 — Seguridad y privacidad
1. Revisar reglas RLS de Supabase en tablas y buckets: ningún usuario debe leer o modificar datos ajenos.
2. Verificar que los privilegios de superadministrador se validan en backend; ocultar pantallas Android no es control de acceso.
3. Revisar almacenamiento/renovación de sesiones, cierre de sesión y limpieza local al cambiar de cuenta.
4. Revisar permisos Android, contactos/cámara/micrófono, notificaciones y servicio en primer plano.
5. Revisar modo infantil: controles parentales, salida protegida y exposición de datos personales.

### P1 — Fiabilidad funcional
1. Probar envío/recepción de mensajes, estados de entrega/lectura, reconexión y sincronización sin conexión.
2. Probar llamadas y videollamadas con permisos denegados, interrupciones, segundo plano y desconexión.
3. Probar contactos: permisos denegados, duplicados, números inválidos, búsqueda y sincronización.
4. Probar ajustes: persistencia local, sincronización con Supabase y recuperación ante errores.
5. Probar compras VIP: estados pendientes/cancelados, restauración y validación del recibo en servidor.

### P2 — Mantenibilidad y experiencia
1. MainActivity.kt concentra aproximadamente 3.600 líneas: separar navegación, estado de sesión y pantallas.
2. Añadir pruebas unitarias para validación de teléfonos, sesión, errores de API y permisos.
3. Añadir pruebas instrumentadas para recorridos críticos y regresión de navegación.
4. Normalizar errores para que no expongan tokens, respuestas internas ni datos sensibles.
5. Revisar accesibilidad, tamaños de toque, estados de carga/vacío/error y adaptación a pantallas.

## Limitaciones de esta primera pasada
Esta revisión es estática. Una compilación correcta no demuestra que todos los flujos funcionen en un dispositivo real. No se atribuyen fallos visuales concretos sin reproducirlos. Las reglas de Supabase y los flujos reales requieren validación de ejecución.

## Plan de corrección
1. Ejecutar pruebas de compilación y revisar configuración Android.
2. Auditar autenticación, RLS, roles y almacenamiento de sesión.
3. Recorrer cada flujo principal en dispositivo/emulador y registrar pasos de reproducción.
4. Corregir por bloques pequeños, añadir pruebas y validar cada cambio.
5. Mantener cambios en esta rama y fusionarlos a main solo tras superar comprobaciones.

## Resultado
La última compilación consultada está correcta. No se ha modificado código funcional en esta primera pasada: los puntos anteriores son prioridades de auditoría, no defectos confirmados.