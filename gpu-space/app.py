import os
import tempfile
import uuid

import gradio as gr
import spaces
import torch
from PIL import Image
from diffusers import WanImageToVideoPipeline
from diffusers.utils import export_to_video

MODEL_ID = "Wan-AI/Wan2.2-TI2V-5B-Diffusers"
NEGATIVE_PROMPT = (
    "static image, frozen motion, blurry details, flicker, distorted anatomy, "
    "extra limbs, deformed hands, duplicate subjects, subtitles, watermark, "
    "low quality, compression artifacts"
)

# ZeroGPU requires the model to be initialized at module scope.
# The Space must be configured with ZeroGPU hardware before this app can run.
pipe = WanImageToVideoPipeline.from_pretrained(
    MODEL_ID,
    torch_dtype=torch.bfloat16,
)
pipe.to("cuda")


def fit_image(image: Image.Image, max_area: int = 480 * 832):
    image = image.convert("RGB")
    aspect = image.height / image.width
    multiple = pipe.vae_scale_factor_spatial * pipe.transformer.config.patch_size[1]
    height = max(multiple, round((max_area * aspect) ** 0.5) // multiple * multiple)
    width = max(multiple, round((max_area / aspect) ** 0.5) // multiple * multiple)
    return image.resize((width, height)), width, height


@spaces.GPU(duration=300)
def animate_image(image, motion_prompt, seed):
    if image is None:
        raise gr.Error("Primero selecciona una fotografía.")
    if not motion_prompt or len(motion_prompt.strip()) < 8:
        raise gr.Error("Describe el movimiento que quieres ver.")

    source = image if isinstance(image, Image.Image) else Image.open(image)
    source, width, height = fit_image(source)

    generator = torch.Generator(device="cuda").manual_seed(int(seed))
    result = pipe(
        image=source,
        prompt=motion_prompt.strip(),
        negative_prompt=NEGATIVE_PROMPT,
        height=height,
        width=width,
        num_frames=49,
        num_inference_steps=20,
        guidance_scale=5.0,
        generator=generator,
    ).frames[0]

    output_path = os.path.join(tempfile.gettempdir(), f"myapp-motion-{uuid.uuid4().hex}.mp4")
    export_to_video(result, output_path, fps=16)
    return output_path, "Vídeo generado por Wan 2.2 TI2V-5B."


with gr.Blocks(title="MYAPP AI STUDIO — Movimiento", theme=gr.themes.Soft()) as demo:
    gr.Markdown(
        """
        # MYAPP AI STUDIO
        ### Laboratorio propio de movimiento — Wan 2.2
        Convierte una fotografía en un vídeo corto. Esta es una primera prueba experimental.
        """
    )
    with gr.Row():
        with gr.Column():
            input_image = gr.Image(type="pil", label="Fotografía de origen")
            prompt = gr.Textbox(
                label="Movimiento que deseas",
                placeholder="Ej.: El niño camina por la orilla; mueve los brazos de forma natural y las olas avanzan suavemente.",
                lines=4,
                max_lines=6,
            )
            seed = gr.Number(value=12345, precision=0, label="Semilla (opcional)")
            run = gr.Button("🎬 ANIMAR FOTOGRAFÍA", variant="primary")
            status = gr.Textbox(label="Estado", interactive=False)
        with gr.Column():
            video = gr.Video(label="Vídeo generado", format="mp4", autoplay=False)
    run.click(animate_image, inputs=[input_image, prompt, seed], outputs=[video, status])
    gr.Markdown(
        """
        **Aviso:** este espacio usa GPU compartida ZeroGPU y tiene límites diarios.
        La generación puede tardar o quedar en cola. No subas fotografías privadas o sensibles.
        El modelo Wan 2.2 TI2V-5B se distribuye bajo licencia Apache 2.0.
        """
    )

demo.queue(max_size=1).launch()
