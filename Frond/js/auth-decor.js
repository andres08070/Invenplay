/* =============================================================
   InvenPlay · Detalles interactivos del acceso
   -------------------------------------------------------------
   Dos gestos, nada más:
   1. Un foco suave que sigue al puntero sobre el panel blanco.
   2. Las escuadras de las esquinas se agrandan y toman el color
      de marca mientras hay un campo enfocado.

   Sin librerías y sin listeners globales: solo el panel y el
   formulario. En pantallas táctiles no se activa el foco.
   ============================================================= */
(function () {
    'use strict';

    const panel = document.querySelector('.auth-panel');
    const formulario = document.getElementById('loginForm');

    if (!panel) {
        return;
    }

    // La pastilla "Conexión cifrada" y la etiqueta TLS solo se muestran
    // si la página se sirve por HTTPS. En local (http) no aplica.
    const esHttps = window.location.protocol === 'https:';

    if (!esHttps) {
        document
            .querySelectorAll('.panel-chip, .edge-label.label-bl')
            .forEach((elemento) => elemento.remove());
    }

    const punteroFino = window.matchMedia
        && window.matchMedia('(hover: hover) and (pointer: fine)').matches;

    if (punteroFino) {
        let pendiente = false;
        let x = 0;
        let y = 0;

        const mover = () => {
            pendiente = false;
            panel.style.setProperty('--mx', x + 'px');
            panel.style.setProperty('--my', y + 'px');
        };

        panel.addEventListener('pointermove', (evento) => {
            const caja = panel.getBoundingClientRect();
            x = evento.clientX - caja.left;
            y = evento.clientY - caja.top;

            if (!pendiente) {
                pendiente = true;
                requestAnimationFrame(mover);
            }
        }, { passive: true });

        panel.addEventListener('pointerenter', () => {
            panel.classList.add('is-pointer');
        });

        panel.addEventListener('pointerleave', () => {
            panel.classList.remove('is-pointer');
        });
    }

    if (formulario) {
        formulario.addEventListener('focusin', () => {
            panel.classList.add('is-focus');
        });

        formulario.addEventListener('focusout', () => {
            // Solo se apaga cuando el foco sale del formulario.
            requestAnimationFrame(() => {
                if (!formulario.contains(document.activeElement)) {
                    panel.classList.remove('is-focus');
                }
            });
        });
    }
})();
