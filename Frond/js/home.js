/* =============================================================
   InvenPlay · Página de inicio
   -------------------------------------------------------------
   Cuatro cosas:

   1. En producción cambia los enlaces .html por las rutas limpias
      del backend (/inicio, /registro, /terminos...). Con Live
      Server o un servidor estático se quedan como archivos.
   2. Marca la barra superior cuando la página se desplaza.
   3. Abre y cierra el menú en pantallas pequeñas.
   4. Pide los planes de suscripción activos a /api/planes y pinta
      las tarjetas (la promoción se resalta con un borde especial).

   El revelado al hacer scroll lo hace js/motion.js.
   ============================================================= */
(function () {
    'use strict';

    const DESARROLLO = typeof ES_DESARROLLO === 'boolean' && ES_DESARROLLO;

    /** Archivo equivalente a cada ruta limpia cuando no hay backend. */
    const ARCHIVOS = {
        '/inicio': 'Inicio.html',
        '/registro': 'Registro.html',
        '/recuperar': 'Recuperar.html',
        '/contacto': 'Contacto.html',
        '/terminos': 'Terminos.html',
        '/privacidad': 'Privacidad.html',
        '/cookies': 'Cookies.html'
    };

    function destino(ruta) {
        if (!DESARROLLO) return ruta;
        return ARCHIVOS[ruta] || ruta;
    }

    /* ---------------------------------------------------------
       Rutas limpias
       --------------------------------------------------------- */
    if (!DESARROLLO) {
        document.querySelectorAll('[data-ruta]').forEach(enlace => {
            const ruta = enlace.getAttribute('data-ruta');

            if (ruta) {
                enlace.setAttribute('href', ruta);
            }
        });
    }

    /* ---------------------------------------------------------
       Barra superior con sombra al desplazarse
       --------------------------------------------------------- */
    const barra = document.getElementById('topbar');

    function actualizarBarra() {
        if (!barra) return;
        barra.classList.toggle('is-scrolled', window.scrollY > 8);
    }

    actualizarBarra();
    window.addEventListener('scroll', actualizarBarra, { passive: true });

    /* ---------------------------------------------------------
       Menú móvil
       --------------------------------------------------------- */
    const boton = document.getElementById('navToggle');
    const menu = document.getElementById('nav');

    function menuAbierto() {
        return document.body.classList.contains('nav-open');
    }

    function abrirMenu() {
        document.body.classList.add('nav-open');
        if (boton) boton.setAttribute('aria-expanded', 'true');
    }

    function cerrarMenu() {
        document.body.classList.remove('nav-open');
        if (boton) boton.setAttribute('aria-expanded', 'false');
    }

    if (boton) {
        boton.addEventListener('click', () => {
            if (menuAbierto()) {
                cerrarMenu();
            } else {
                abrirMenu();
            }
        });
    }

    if (menu) {
        menu.addEventListener('click', evento => {
            if (evento.target.closest('a')) {
                cerrarMenu();
            }
        });
    }

    document.addEventListener('keydown', evento => {
        if (evento.key === 'Escape' && menuAbierto()) {
            cerrarMenu();
            if (boton) boton.focus();
        }
    });

    document.addEventListener('click', evento => {
        if (!menuAbierto()) return;
        if (menu && menu.contains(evento.target)) return;
        if (boton && boton.contains(evento.target)) return;
        cerrarMenu();
    });

    // Al pasar a escritorio el menú desplegable deja de existir.
    const escritorio = window.matchMedia('(min-width: 1200px)');

    function alCambiarAncho(evento) {
        if (evento.matches) {
            cerrarMenu();
        }
    }

    if (typeof escritorio.addEventListener === 'function') {
        escritorio.addEventListener('change', alCambiarAncho);
    } else if (typeof escritorio.addListener === 'function') {
        escritorio.addListener(alCambiarAncho);
    }

    /* ---------------------------------------------------------
       Año del pie de página
       --------------------------------------------------------- */
    const anio = document.getElementById('year');

    if (anio) {
        anio.textContent = String(new Date().getFullYear());
    }

    /* ---------------------------------------------------------
       Planes de suscripción
       --------------------------------------------------------- */
    const API = typeof BASE_URL === 'string' ? BASE_URL : '';

    const DINERO = new Intl.NumberFormat('es-CO', {
        style: 'currency',
        currency: 'COP',
        maximumFractionDigits: 0
    });

    const DINERO_CENTAVOS = new Intl.NumberFormat('es-CO', {
        style: 'currency',
        currency: 'COP',
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });

    const ESTRELLA = '<svg viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">'
        + '<path d="M10 2.5l1.9 4.6 5 .4-3.8 3.3 1.1 4.9L10 13l-4.2 2.7 '
        + '1.1-4.9L3.1 7.5l5-.4z"/></svg>';

    const FLECHA = '<svg viewBox="0 0 20 20" fill="none" stroke="currentColor"'
        + ' stroke-width="1.8" aria-hidden="true">'
        + '<path d="M4 10h11M11 5.5L15.5 10 11 14.5" stroke-linecap="round"'
        + ' stroke-linejoin="round"/></svg>';

    function dinero(valor) {
        return DINERO.format(Number(valor) || 0);
    }

    /** Igual que dinero(), pero conserva centavos cuando el valor es menor que 1. */
    function dineroDia(valor) {
        const numero = Number(valor) || 0;

        if (numero > 0 && numero < 1) {
            return DINERO_CENTAVOS.format(numero);
        }

        return DINERO.format(numero);
    }

    function textoDias(dias) {
        return Number(dias) === 1 ? '1 día' : dias + ' días';
    }

    function duracion(plan) {
        const descripcion = (plan.descripcion || '').trim();

        if (descripcion) return descripcion;

        const dias = Number(plan.dias) || 0;

        if (dias === 30) return '1 mes';
        if (dias === 365) return '1 año';
        if (dias > 0 && dias % 30 === 0) return (dias / 30) + ' meses';

        return textoDias(dias);
    }

    function estadoPlanes(contenedor, titulo, detalle) {

        contenedor.innerHTML = '';
        contenedor.setAttribute('aria-busy', 'false');

        const caja = document.createElement('div');
        caja.className = 'plans-estado';

        const encabezado = document.createElement('strong');
        encabezado.textContent = titulo;

        const texto = document.createElement('p');
        texto.textContent = detalle;

        const boton = document.createElement('a');
        boton.className = 'btn btn-outline';
        boton.href = 'https://wa.me/573243100882?text='
            + encodeURIComponent('Hola, quiero conocer los planes de InvenPlay.');
        boton.target = '_blank';
        boton.rel = 'noopener';
        boton.textContent = 'Escribir por WhatsApp';

        caja.appendChild(encabezado);
        caja.appendChild(texto);
        caja.appendChild(boton);
        contenedor.appendChild(caja);
    }

    function tarjetaPlan(plan) {

        const tarjeta = document.createElement('article');
        tarjeta.className = 'home-plan' + (plan.promocion ? ' is-promo' : '');

        const superior = document.createElement('div');
        superior.className = 'home-plan-top';

        if (plan.promocion) {
            const promo = document.createElement('span');
            promo.className = 'home-plan-promo';
            promo.innerHTML = ESTRELLA + '<span>En promoción</span>';
            superior.appendChild(promo);
        }

        if (plan.etiqueta) {
            const etiqueta = document.createElement('span');
            etiqueta.className = 'home-plan-badge';
            etiqueta.textContent = plan.etiqueta;
            superior.appendChild(etiqueta);
        }

        tarjeta.appendChild(superior);

        const nombre = document.createElement('h3');
        nombre.className = 'home-plan-nombre';
        nombre.textContent = duracion(plan);
        tarjeta.appendChild(nombre);

        const precio = document.createElement('p');
        precio.className = 'home-plan-precio';
        precio.textContent = dinero(plan.precio);
        tarjeta.appendChild(precio);

        const detalle = document.createElement('p');
        detalle.className = 'home-plan-detalle';
        detalle.textContent = textoDias(plan.dias) + ' · '
            + dineroDia(plan.precioDia) + ' por día';
        tarjeta.appendChild(detalle);

        if (Number(plan.ivaPorcentaje) > 0) {
            const iva = document.createElement('p');
            iva.className = 'home-plan-iva';
            iva.textContent = 'IVA incluido (' + Number(plan.ivaPorcentaje) + '%)';
            tarjeta.appendChild(iva);
        }

        const acciones = document.createElement('div');
        acciones.className = 'home-plan-acciones';

        const boton = document.createElement('a');
        boton.className = 'btn ' + (plan.promocion ? 'btn-solid' : 'btn-outline')
            + ' home-plan-btn';
        boton.href = destino('/registro');
        boton.innerHTML = '<span>Elegir plan</span>' + FLECHA;
        boton.setAttribute('aria-label',
            'Elegir el plan de ' + duracion(plan) + ' por ' + dinero(plan.precio));

        acciones.appendChild(boton);
        tarjeta.appendChild(acciones);

        return tarjeta;
    }

    function pintarPlanes(contenedor, planes) {

        contenedor.innerHTML = '';
        contenedor.setAttribute('aria-busy', 'false');

        if (!planes.length) {
            estadoPlanes(contenedor,
                'Todavía no hay planes publicados.',
                'Escríbenos por WhatsApp y te contamos las tarifas vigentes.');
            return;
        }

        planes.forEach(plan => contenedor.appendChild(tarjetaPlan(plan)));
    }

    async function cargarPlanes() {

        const contenedor = document.getElementById('planesGrid');
        if (!contenedor) return;

        try {
            const respuesta = await fetch(API + '/api/planes', {
                method: 'GET',
                cache: 'no-store',
                headers: { 'Accept': 'application/json' }
            });

            if (!respuesta.ok) {
                throw new Error('HTTP ' + respuesta.status);
            }

            const datos = await respuesta.json();
            const planes = Array.isArray(datos.planes) ? datos.planes : [];

            pintarPlanes(contenedor, planes);

        } catch (error) {
            console.error('No se pudieron cargar los planes:', error);
            estadoPlanes(contenedor,
                'No pudimos cargar los planes en este momento.',
                'Escríbenos por WhatsApp y te contamos las tarifas vigentes.');
        }
    }

    cargarPlanes();
})();
