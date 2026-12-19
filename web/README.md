# MYAPP AI STUDIO

Progressive web studio for Android/mobile browsers.

## Current functionality
- Responsive Spanish-first UI with Fotos IA, Vídeo IA, Galería and Motores.
- Image generation through Pollinations Classic's documented no-key route.
- The provider's free route is limited to about one image per 45 seconds per IP, a 768x768 area, and a visible provider watermark.
- Local image gallery stored in the browser on the device.
- Embedded NiftyVid public Wan 2.2 laboratory for experimental image-to-video generation, with a direct-open fallback.
- PWA manifest, custom icon and service worker caching of the application shell.

## Video service limits
- NiftyVid is an external project, not a MYAPP-owned inference service.
- Its public Wan 2.2 GPU is shared; clips are capped at about 4.5 seconds and cold starts can take 60–120 seconds.
- The external service may queue, change or become unavailable.
- Do not claim that a camera zoom effect is AI-generated video.

## Security and privacy
- No secret provider keys are embedded in this repository or frontend JavaScript.
- The gallery uses local browser storage and can be removed by clearing the app/browser data.
- Video uploads are sent to the external NiftyVid service only when the user chooses to use that laboratory.

## Deployment
GitHub Actions workflow: `.github/workflows/deploy-studio.yml`.
GitHub Pages is configured by the workflow with the Pages Actions deployment mode.
