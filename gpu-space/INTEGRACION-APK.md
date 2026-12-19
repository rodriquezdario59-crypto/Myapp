# Integración futura con MYAPP AI STUDIO

## Estado
La APK actual conserva su generación de imágenes FLUX. Este Space es un prototipo separado para probar animación con Wan 2.2 TI2V-5B.

## Arquitectura prevista
1. La APK carga o selecciona una fotografía y escribe la instrucción de movimiento.
2. La APK envía la tarea al backend de MYAPP.
3. El backend guarda la tarea y llama al Space usando credenciales guardadas como secretos del servidor.
4. El backend conserva el estado y el resultado del vídeo.
5. La APK consulta el estado y descarga el MP4 terminado.

## Seguridad
- Nunca incluir un token hf_... en Kotlin, HTML, APK, repositorio o JavaScript del navegador.
- No publicar secretos en GitHub.
- No conectar la APK directamente a un Space privado con una credencial incrustada.
- La integración de producción requiere un proxy autenticado y control de límites.

## Criterio para activar
No habilitar el botón de producción ni afirmar que el motor funciona hasta que:
- El Space compile con ZeroGPU.
- Una fotografía de prueba produzca un MP4 real.
- Se mida el tiempo de GPU consumido y se confirme que cabe en la cuota disponible.
- El backend pueda entregar el MP4 a la APK.
