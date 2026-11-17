# CAJUMA — lista de control para Google Play

## Material gráfico
- [ ] Icono de aplicación final en PNG de 512 × 512 px, sin transparencias no permitidas y sin texto pequeño.
- [ ] Imagen de funciones de Google Play (feature graphic) de 1024 × 500 px.
- [ ] Al menos 2 capturas reales de la app en uso; no usar maquetas como si fueran funciones operativas.
- [ ] Capturas de teléfono con proporción y resolución aceptadas por Play Console.
- [ ] No incluir en las imágenes funciones aún no disponibles ni afirmaciones absolutas como “privacidad total”.

## Ficha
- [ ] Nombre: CAJUMA – Comunicación Familiar.
- [ ] Descripción breve y descripción completa: ver GOOGLE_PLAY_LISTING.md.
- [ ] Categoría: Comunicación.
- [ ] Correo de soporte y web de soporte.
- [ ] URL HTTPS pública de política de privacidad.
- [ ] Declaración de anuncios y contenido, según la app real.

## Privacidad y cumplimiento
- [ ] Completar identidad y dirección del responsable en PRIVACY_POLICY_DRAFT.md y TERMS_OF_USE_DRAFT.md.
- [ ] Publicar ambas páginas legales en URL pública estable.
- [ ] Revisar RGPD/LOPDGDD, base jurídica, encargados, transferencias, conservación y derechos.
- [ ] Completar el formulario Data safety según el tráfico y SDK reales.
- [ ] Probar solicitud y eliminación de cuenta dentro de la app y el mecanismo web exigido por Google Play.
- [ ] Definir edad mínima y protección de menores; no marcar como app para familias/niños sin cumplir los requisitos correspondientes.
- [ ] Moderación: bloqueo, denuncia, tratamiento de abuso y contacto de soporte.
- [ ] Declarar cámara, micrófono, fotos, vídeos, archivos y notificaciones solo si se solicitan/usan realmente.
- [ ] Revisar permisos, dependencias y SDK de terceros.

## Pruebas y publicación
- [ ] Dos o más cuentas reales y pruebas de chats privados y grupos.
- [ ] Pruebas de adjuntos, almacenamiento y permisos de acceso.
- [ ] Pruebas de llamadas individuales y grupales en Wi-Fi y datos móviles, con segundo plano y reconexión.
- [ ] Revisión de seguridad RLS, Storage, Edge Functions y tokens.
- [ ] Generar Android App Bundle (AAB) Release firmado con clave de publicación protegida.
- [ ] Verificar versionCode/versionName, target API y compatibilidad.
- [ ] Ejecutar pruebas internas/cerradas y completar declaraciones de Play Console.

**Estado:** trabajo en desarrollo. La compilación debug no equivale a una versión Release lista para publicar.
