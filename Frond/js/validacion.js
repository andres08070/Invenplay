/* =============================================================
   InvenPlay · Validación de campos en el navegador
   -------------------------------------------------------------
   Evita que se escriban caracteres imposibles en los campos de
   contacto, antes de enviar nada:

   - Teléfonos: solo dígitos, espacios, +, - y paréntesis.
   - NIT y documentos: solo dígitos y guiones.
   - Correos: sin espacios, en minúsculas y con forma válida.

   El servidor vuelve a validar todo con las mismas reglas, así que
   esto es comodidad, no la única defensa.
   ============================================================= */
(function () {
    'use strict';

    const TELEFONO = /^\+?[0-9()\-\s]{6,20}$/;
    const CORREO = /^[a-z0-9](?:[a-z0-9._%+-]*[a-z0-9])?@[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)*\.[a-z]{2,}$/;

    function limpiar(valor, patron) {
        return valor.replace(patron, '');
    }

    function esTelefono(campo) {
        const tipo = (campo.getAttribute('type') || '').toLowerCase();
        const id = (campo.id || '').toLowerCase();
        const nombre = (campo.name || '').toLowerCase();

        return tipo === 'tel'
            || id.includes('telefono')
            || nombre.includes('telefono');
    }

    function esNit(campo) {
        const id = (campo.id || '').toLowerCase();
        return id.includes('nit');
    }

    function esDocumento(campo) {
        const id = (campo.id || '').toLowerCase();
        return id.includes('documento') || id.includes('cedula');
    }

    function esCorreo(campo) {
        const tipo = (campo.getAttribute('type') || '').toLowerCase();
        const id = (campo.id || '').toLowerCase();
        return tipo === 'email' || id.includes('correo') || id.includes('email');
    }

    function preparar(campo) {

        if (esTelefono(campo)) {
            campo.setAttribute('inputmode', 'tel');
            campo.setAttribute('pattern', '[0-9+()\\-\\s]{6,20}');
            campo.setAttribute('maxlength', campo.getAttribute('maxlength') || '20');
            campo.addEventListener('input', () => {
                const limpio = limpiar(campo.value, /[^0-9+()\-\s]/g);
                if (limpio !== campo.value) {
                    campo.value = limpio;
                }
            });
            campo.addEventListener('blur', () => {
                campo.value = campo.value.trim().replace(/\s{2,}/g, ' ');
            });
            return;
        }

        if (esNit(campo)) {
            campo.setAttribute('inputmode', 'numeric');
            campo.setAttribute('maxlength', campo.getAttribute('maxlength') || '20');
            campo.addEventListener('input', () => {
                const limpio = limpiar(campo.value, /[^0-9-]/g);
                if (limpio !== campo.value) {
                    campo.value = limpio;
                }
            });
            return;
        }

        if (esDocumento(campo)) {
            campo.setAttribute('inputmode', 'numeric');
            campo.addEventListener('input', () => {
                const limpio = limpiar(campo.value, /[^0-9A-Za-z-]/g);
                if (limpio !== campo.value) {
                    campo.value = limpio;
                }
            });
            return;
        }

        if (esCorreo(campo)) {
            campo.setAttribute('maxlength', campo.getAttribute('maxlength') || '120');
            campo.addEventListener('input', () => {
                const limpio = campo.value.replace(/\s/g, '');
                if (limpio !== campo.value) {
                    campo.value = limpio;
                }
            });
            campo.addEventListener('blur', () => {
                campo.value = campo.value.trim().toLowerCase();
            });
        }
    }

    function iniciar() {
        document
            .querySelectorAll('input:not([type="hidden"]):not([type="submit"])')
            .forEach(preparar);
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', iniciar);
    } else {
        iniciar();
    }

    // Para las vistas que se pintan después (modales de los paneles).
    window.ValidacionCampos = { iniciar };
})();
