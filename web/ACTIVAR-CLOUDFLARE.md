# Activar los motores de MYAPP AI STUDIO en Cloudflare

La web está preparada para usar FLUX.1 schnell mediante Cloudflare Workers AI. GitHub Pages solo publica archivos estáticos y no ejecuta la función del servidor. Por eso hay que crear una publicación de Cloudflare Pages desde esta misma rama.

## Crear la publicación

1. Abre https://dash.cloudflare.com/ e inicia sesión.
2. Entra en **Workers & Pages**.
3. Pulsa **Create application** y luego **Pages**.
4. Elige **Connect to Git** y selecciona GitHub.
5. Selecciona el repositorio `rodriquezdario59-crypto/Myapp`.
6. En la configuración, coloca:
   - Project name: `myapp-ai-studio`
   - Production branch: `feature/myapp-ai-studio-web`
   - Root directory: `web`
   - Build command: déjalo vacío
   - Build output directory: `.`
7. Pulsa **Save and Deploy**.

## Activar el motor de imágenes

1. En Cloudflare, abre el proyecto `myapp-ai-studio`.
2. Entra en **Settings** y luego en **Bindings**.
3. Pulsa **Add** y selecciona **Workers AI**.
4. En **Variable name** escribe exactamente: `AI`.
5. Guarda los cambios.
6. Vuelve a **Deployments** y pulsa **Retry deployment** o crea un nuevo despliegue.

No hay que pegar ninguna API key en la página ni en GitHub. El motor usa una vinculación segura de Cloudflare.

## Qué queda funcionando

- Generación de imágenes con `@cf/black-forest-labs/flux-1-schnell`.
- Vista previa y descarga del resultado.
- Formato solicitado vertical, cuadrado u horizontal como orientación de composición.

## Costes y límites

Workers AI incluye 10.000 Neurons gratis al día. Si se alcanza el límite, las solicitudes dejan de funcionar hasta el reinicio diario; no hace falta activar un plan de pago. No cambies a un plan de pago.

El motor de vídeo Wan 3.0 no está activado: Cloudflare muestra precios de proveedor desde 0,05 USD por segundo en 480p. Se mantiene desactivado para evitar cargos sin autorización.

La URL de GitHub Pages seguirá siendo una versión estática. La versión con generación real será la URL `*.pages.dev` que Cloudflare muestre al terminar la publicación.