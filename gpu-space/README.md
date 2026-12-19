---
title: MYAPP AI STUDIO - Motion Lab
emoji: 🎬
colorFrom: blue
colorTo: purple
sdk: gradio
sdk_version: 5.0.0
python_version: "3.12"
app_file: app.py
pinned: false
---

# MYAPP AI STUDIO — Motion Lab

Experimental image-to-video Space using the open Wan 2.2 TI2V-5B Diffusers model.

## Hugging Face setup

1. Create a new **Gradio Space** in your Hugging Face account.
2. Select **ZeroGPU** as the hardware. Do not select paid GPU hardware.
3. Upload the contents of this folder to the root of the Space repository: `app.py` and `requirements.txt`.
4. Wait for the Space to build. The first startup downloads the model and can take a long time.
5. Test with a non-sensitive image and a short motion prompt.

Free personal accounts must be in good standing (verified email and account older than 30 days) to host up to two ZeroGPU Spaces. The documented free quota is 5 minutes of GPU time per 24-hour usage window. Queueing and runtime limits apply. This is a prototype, not an unlimited production service.

## Important limits

- ZeroGPU currently supports Gradio Spaces, not arbitrary FastAPI services.
- The model can exceed the free daily GPU allowance or the per-call execution limit. A successful build does not prove that a complete video can be generated within the free quota.
- Never add a Hugging Face access token to this repository or to the Android APK.
- The APK must eventually call a protected MYAPP backend, which will call this Space using a server-side secret. That backend integration is deliberately not enabled until the Space URL and an actual successful test are available.
- No paid hardware, credits, or subscription should be enabled without the owner's explicit approval.

## Model and license

Model: `Wan-AI/Wan2.2-TI2V-5B-Diffusers`

Model card: https://huggingface.co/Wan-AI/Wan2.2-TI2V-5B-Diffusers

The model card states Apache 2.0 licensing. Review the license and model card before commercial distribution.
