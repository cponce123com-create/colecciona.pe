# Fotos para evaluar el reconocimiento

Coloca imágenes propias reales en `eval/<id_moneda>/` (por ejemplo `eval/rop-01/`).
Guarda imágenes de objetos que no sean monedas en `eval/non_coin/`.

No uses las mismas imágenes como referencia y prueba: para cada evaluación se reserva una foto distinta y se dejan las restantes como referencias. Una moneda necesita al menos dos fotos. Mantén además fotos tomadas bajo luz, fondos, ángulos y dispositivos diferentes. No se incluyen fotos personales en el repositorio.

Estas fotos se utilizan solamente para experimentos locales; no se suben a ningún servicio.

## Muestra inicial

`fau-07/suri-captura-usuario-01.png` es un recorte de una captura de pantalla que el usuario compartió al reportar un error del escáner. La moneda visible corresponde al Suri. El recorte excluye la interfaz y la barra de estado; no es el archivo original de la cámara. Solo existe una toma de este ejemplar, por lo que no permite calcular precisión ni debe dividirse artificialmente en entrenamiento y prueba. Se necesitan fotos independientes de distintos ejemplares, condiciones y objetos que no sean monedas antes de calibrar umbrales.

`con-07/luna-pizarro-captura-usuario-01.png` es un recorte de una captura compartida por el usuario y autorizada expresamente para este repositorio. Muestra el reverso de Francisco Xavier de Luna Pizarro. Es una sola toma, derivada de una captura de pantalla, no del archivo original. No debe duplicarse ni dividirse artificialmente para simular muestras independientes.
