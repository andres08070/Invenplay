/* ============================================================
   InvenPlay - Comportamiento compartido del shell
   ------------------------------------------------------------
   - Móvil (<= 900px): abre/cierra el menú lateral con fondo
     oscuro, bloqueo del scroll, Escape y botón de cierre.
   - Escritorio: no toca el menú; el CSS lo recoge a una barra
     de iconos y lo expande al pasar el cursor o al enfocar.
   - Tablas de empresa: copia el encabezado de cada columna a
     cada celda (data-label) para mostrarlas como tarjetas.

   No reemplaza la lógica de cada página: observa la clase
   .open que ya alternan dashboard.js, empresa.js y admin.js.
   ============================================================ */
(function () {
    'use strict';

    function iniciar() {
        prepararMenu();
        prepararTablas();
    }

    /* --------------------------------------------------------
       Menú lateral
       -------------------------------------------------------- */
    function prepararMenu() {
        var sidebar = document.getElementById('sidebar');
        var toggle = document.getElementById('menuToggle');

        if (!sidebar || !toggle) {
            return;
        }

        var movil = window.matchMedia('(max-width: 900px)');
        var abiertoAntes = false;

        // Fondo oscuro que cierra el menú al tocarlo.
        var fondo = document.createElement('div');
        fondo.className = 'sidebar-backdrop';
        fondo.setAttribute('aria-hidden', 'true');
        document.body.appendChild(fondo);

        // Botón de cierre dentro del menú, solo visible en móvil.
        var cerrarBtn = document.createElement('button');
        cerrarBtn.type = 'button';
        cerrarBtn.className = 'sidebar-close';
        cerrarBtn.setAttribute('aria-label', 'Cerrar menú');
        cerrarBtn.innerHTML =
            '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" ' +
            'stroke="currentColor" stroke-width="2" aria-hidden="true">' +
            '<path stroke-linecap="round" stroke-linejoin="round" d="M6 6l12 12M18 6L6 18"/>' +
            '</svg>';
        sidebar.insertBefore(cerrarBtn, sidebar.firstChild);

        toggle.setAttribute('aria-controls', 'sidebar');
        if (!toggle.hasAttribute('aria-label')) {
            toggle.setAttribute('aria-label', 'Abrir menú');
        }
        if (!sidebar.hasAttribute('aria-label')) {
            sidebar.setAttribute('aria-label', 'Menú principal');
        }

        function estaAbierto() {
            return sidebar.classList.contains('open');
        }

        function elementosEnfocables() {
            var lista = sidebar.querySelectorAll('a[href], button:not([disabled])');
            return Array.prototype.filter.call(lista, function (elemento) {
                return elemento.offsetParent !== null;
            });
        }

        function sincronizar() {
            var visible = estaAbierto() && movil.matches;

            document.body.classList.toggle('menu-open', visible);
            fondo.classList.toggle('show', visible);
            toggle.setAttribute('aria-expanded', visible ? 'true' : 'false');

            if (movil.matches) {
                sidebar.setAttribute('aria-hidden', visible ? 'false' : 'true');
            } else {
                sidebar.removeAttribute('aria-hidden');
            }

            return visible;
        }

        function cerrar(devolverFoco) {
            if (!estaAbierto()) {
                return;
            }

            sidebar.classList.remove('open');
            sincronizar();

            if (devolverFoco) {
                toggle.focus({ preventScroll: true });
            }
        }

        // La página agrega o quita .open; aquí solo se sincroniza el resto.
        new MutationObserver(function () {
            var visible = sincronizar();

            if (visible && !abiertoAntes) {
                // Fuerza el recálculo de estilos y lleva el foco al botón
                // de cierre; si aún no es visible, reintenta en 50 ms.
                void sidebar.offsetWidth;
                cerrarBtn.focus({ preventScroll: true });

                if (document.activeElement !== cerrarBtn) {
                    window.setTimeout(function () {
                        cerrarBtn.focus({ preventScroll: true });
                    }, 50);
                }
            }
            abiertoAntes = visible;
        }).observe(sidebar, { attributes: true, attributeFilter: ['class'] });

        fondo.addEventListener('click', function () {
            cerrar(true);
        });

        cerrarBtn.addEventListener('click', function () {
            cerrar(true);
        });

        // Un enlace del menú en móvil cierra el panel antes de navegar.
        sidebar.addEventListener('click', function (evento) {
            var enlace = evento.target.closest('a');

            if (enlace && movil.matches) {
                cerrar(false);
            }
        });

        document.addEventListener('keydown', function (evento) {
            if (!estaAbierto() || !movil.matches) {
                return;
            }

            if (evento.key === 'Escape') {
                evento.preventDefault();
                cerrar(true);
                return;
            }

            if (evento.key !== 'Tab') {
                return;
            }

            var enfocables = elementosEnfocables();

            if (!enfocables.length) {
                return;
            }

            var primero = enfocables[0];
            var ultimo = enfocables[enfocables.length - 1];

            if (evento.shiftKey && document.activeElement === primero) {
                evento.preventDefault();
                ultimo.focus();
            } else if (!evento.shiftKey && document.activeElement === ultimo) {
                evento.preventDefault();
                primero.focus();
            }
        });

        movil.addEventListener('change', function () {
            if (!movil.matches) {
                cerrar(false);
            }
            sincronizar();
        });

        sincronizar();
    }

    /* --------------------------------------------------------
       Tablas: etiquetas para la vista de tarjetas
       --------------------------------------------------------
       Se aplica a todas las tablas con encabezado, no solo a
       .data-table: inventario, caja, cierres y créditos también
       se muestran como tarjetas en el celular.
       -------------------------------------------------------- */
    function prepararTablas() {
        var tablas = document.querySelectorAll('table');

        if (!tablas.length) {
            return;
        }

        var programado = false;

        function etiquetar() {
            for (var t = 0; t < tablas.length; t++) {
                var tabla = tablas[t];
                var encabezados = [];
                var celdasCabecera = tabla.querySelectorAll('thead th');

                for (var h = 0; h < celdasCabecera.length; h++) {
                    encabezados.push((celdasCabecera[h].textContent || '').trim());
                }

                if (!encabezados.length) {
                    continue;
                }

                var filas = tabla.querySelectorAll('tbody tr');

                for (var f = 0; f < filas.length; f++) {
                    var celdas = filas[f].children;

                    for (var c = 0; c < celdas.length; c++) {
                        var celda = celdas[c];

                        if (celda.tagName !== 'TD' || celda.hasAttribute('colspan')) {
                            continue;
                        }

                        var etiqueta = encabezados[celda.cellIndex] || '';

                        if (etiqueta && celda.getAttribute('data-label') !== etiqueta) {
                            celda.setAttribute('data-label', etiqueta);
                        }
                    }
                }
            }
        }

        function programarEtiquetado() {
            if (programado) {
                return;
            }

            programado = true;
            window.requestAnimationFrame(function () {
                programado = false;
                etiquetar();
            });
        }

        for (var i = 0; i < tablas.length; i++) {
            new MutationObserver(programarEtiquetado).observe(tablas[i], {
                childList: true,
                subtree: true
            });
        }

        etiquetar();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', iniciar);
    } else {
        iniciar();
    }
})();
