# MYAPP AI STUDIO

Progressive web studio for Android/mobile browsers.

## Current functionality
- Responsive Spanish-first UI.
- Image generation using the Pollinations Classic public image endpoint. Its documented free route has a roughly one-image-per-45-second-per-IP limit, a maximum 768x768 area and a provider watermark.
- Local image gallery stored in the browser on the device.
- Video project preparation and image preview. No fake video generation is presented.
- PWA manifest and service worker for caching the application shell.

## Important limitations
- Video generation is not connected. Wan 2.2 needs remote GPU capacity; a public demo is not a guaranteed production API.
- PixVerse web credits are not automatically API credits.
- Never put secret provider keys in this repository or frontend JavaScript.
- The gallery uses browser local storage and can be cleared by browser settings.

## Deployment
GitHub Actions workflow: `.github/workflows/deploy-studio.yml`.
GitHub Pages must be enabled for the repository with GitHub Actions as source.
