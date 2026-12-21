# Floty

Un navegador flotante para celulares.

## Funciones

- Minimiza el navegador en una burbuja con icono de navegador.
- Permite elegir archivos desde páginas web que admiten cargas, como Gemini.

## Juegos WebGL en la ventana flotante

Floty habilita aceleración por hardware, almacenamiento web, audio y el WebGL disponible en Android System WebView. El botón `●`/`○` de la barra alterna entre modo interactivo (teclado y controles del juego) y modo solo ver; `□` maximiza/restaura y `—` minimiza/restaura la burbuja. La ventana también se puede redimensionar desde la esquina inferior.

El botón `PC` cambia el agente de usuario a Chrome para escritorio y recarga la página. Después vuelve a `Móvil` para restaurar la vista táctil predeterminada.

La compatibilidad depende de la versión de Android System WebView y de cómo el sitio aloje el juego. Algunos juegos con hilos WebAssembly necesitan encabezados especiales del servidor y no funcionan en cualquier WebView. El modo de contenido mixto permite recursos HTTP dentro de páginas HTTPS: úsalo solo con sitios en los que confíes.
