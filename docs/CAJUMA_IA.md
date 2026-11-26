# CAJUMA IA — activación del servidor

CAJUMA IA utiliza una Supabase Edge Function como intermediario. La clave de OpenAI nunca debe incluirse en Android, en BuildConfig ni en el repositorio.

## Requisitos

- Proyecto Supabase de CAJUMA.
- Proyecto y clave de API de OpenAI con acceso a la API (la suscripción de ChatGPT no incluye automáticamente saldo de API).
- Supabase CLI autenticada y vinculada al proyecto correcto.

## Configurar secretos

Desde un terminal con Supabase CLI:

```bash
supabase secrets set OPENAI_API_KEY=tu_clave_de_api
supabase secrets set OPENAI_MODEL=gpt-6.2-astra
```

No escribas la clave en el código ni la subas a GitHub. Si el modelo configurado no está habilitado en el proyecto de API, usa otro modelo de texto compatible con Responses API.

## Desplegar

Desde la raíz del repositorio, con el proyecto Supabase ya vinculado:

```bash
supabase functions deploy cajuma-assistant
```

La función valida el JWT del usuario contra Supabase Auth y limita el tamaño de la consulta. Las respuestas generativas usan `store: false`.

## Privacidad y alcance actual

- Las búsquedas de agenda se hacen en el propio dispositivo, solo si Android ya concedió el permiso de contactos.
- La agenda completa no se envía al modelo.
- La búsqueda de mensajes consulta los chats accesibles con la sesión del usuario y las políticas RLS vigentes; el texto se procesa localmente.
- Las preguntas generales se envían al proveedor de IA a través de la Edge Function.
- El asistente no envía mensajes, no borra datos y no cambia ajustes.
- La entrada de IA está oculta en el modo infantil.

## Nota de activación

Si no se ha configurado `OPENAI_API_KEY` y desplegado la función, las búsquedas locales siguen disponibles y las preguntas generales muestran un aviso de configuración pendiente.
