/* =============================================================
   InvenPlay - Panel Empresa
   La empresa solo consulta: locales (empleados), el inventario de
   cada local y las ventas por local. No vende ni guarda productos.
   ============================================================= */
(function () {
    'use strict';

    const TITULOS = {
        dashboard: 'Dashboard',
        locales: 'Locales',
        ventas: 'Ventas',
        config: 'Configuración'
    };

    const TEMA_COOKIE = 'invenplay_tema';
    const TEMAS_DISPONIBLES = ['clasico', 'oceano', 'bosque', 'atardecer', 'lavanda'];
    const NOMBRES_TEMAS = {
        clasico: 'Clásico',
        oceano: 'Océano',
        bosque: 'Bosque',
        atardecer: 'Atardecer',
        lavanda: 'Lavanda'
    };

    const MONEDA = new Intl.NumberFormat('es-CO', {
        style: 'currency',
        currency: 'COP',
        maximumFractionDigits: 0
    });
    const NUMERO = new Intl.NumberFormat('es-CO');
    const CANTIDAD = new Intl.NumberFormat('es-CO', {
        maximumFractionDigits: 2
    });
    const FECHA = new Intl.DateTimeFormat('es-CO', {
        day: '2-digit',
        month: 'short',
        year: 'numeric'
    });
    const FECHA_HORA = new Intl.DateTimeFormat('es-CO', {
        day: '2-digit',
        month: 'short',
        hour: '2-digit',
        minute: '2-digit'
    });

    let usuario = null;
    let locales = [];
    let ventasPorLocal = null;
    let ventasEmpresa = null;
    let ventasDias = 30;
    let ventasLocal = '';
    let localActual = null;
    let inventarioLocal = [];
    let umbralLocal = 5;
    let busquedaLocal = '';
    let busquedaInventario = '';

    const $ = id => document.getElementById(id);

    /* ---------------------------------------------------------
       1. Utilidades
       --------------------------------------------------------- */
    function escapar(texto) {
        return String(texto === null || texto === undefined ? '' : texto)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    function iniciales(nombre, correo) {
        const partes = String(nombre || correo || 'IP')
            .trim()
            .split(/[\s._-]+/)
            .filter(Boolean);

        if (partes.length >= 2) {
            return (partes[0].charAt(0) + partes[1].charAt(0)).toUpperCase();
        }

        return (partes[0] || 'IP').slice(0, 2).toUpperCase();
    }

    function numero(valor) {
        const n = Number(valor);
        return Number.isFinite(n) ? n : 0;
    }

    function dinero(valor) {
        return MONEDA.format(numero(valor));
    }

    function dineroCorto(valor) {
        const n = numero(valor);
        if (n >= 1000000) return '$' + (n / 1000000).toFixed(1) + 'M';
        if (n >= 1000) return '$' + (n / 1000).toFixed(1) + 'k';
        return '$' + Math.round(n);
    }

    function cantidad(valor) {
        return CANTIDAD.format(numero(valor));
    }

    function fecha(valor) {
        if (!valor) return '—';
        const d = new Date(valor);
        return Number.isNaN(d.getTime()) ? '—' : FECHA.format(d);
    }

    function fechaHora(valor) {
        if (!valor) return '—';
        const d = new Date(valor);
        return Number.isNaN(d.getTime()) ? '—' : FECHA_HORA.format(d);
    }

    /** Texto del tiempo que le queda a la suscripción. */
    function formatearRestante(fechaFin) {
        if (!fechaFin) return 'Suscripción: sin fecha';

        const fin = new Date(fechaFin).getTime();
        if (Number.isNaN(fin)) return 'Suscripción: sin fecha';

        const diff = fin - Date.now();
        if (diff <= 0) return 'Suscripción vencida';

        const minutosTotales = Math.floor(diff / 60000);
        const dias = Math.floor(minutosTotales / (60 * 24));
        const horas = Math.floor((minutosTotales % (60 * 24)) / 60);
        const minutos = minutosTotales % 60;

        return 'Suscripción: ' + dias + 'd ' + horas + 'h ' + minutos + 'm';
    }

    function actualizarSuscripcion() {
        const chip = $('suscripcionChip');
        const texto = $('suscripcionRestante');

        if (!chip || !texto || !usuario) return;

        const fin = usuario.fechaExpiracion
            ? new Date(usuario.fechaExpiracion).getTime()
            : NaN;
        const sinFecha = Number.isNaN(fin);
        const vencida = !sinFecha && fin <= Date.now();

        texto.textContent = sinFecha
            ? 'Suscripción: sin fecha'
            : formatearRestante(usuario.fechaExpiracion);

        chip.classList.toggle('expired', vencida);
        chip.classList.toggle('warn',
            !sinFecha && !vencida && fin - Date.now() < 7 * 86400000);

        if (vencida) {
            const aviso = $('suscripcionAviso');
            if (aviso) aviso.hidden = false;
        }
    }

    function mostrarToast(mensaje, tipo = 'success') {
        const toast = $('toast');
        $('toastMessage').textContent = mensaje;
        toast.className = 'toast ' + tipo + ' show';

        clearTimeout(mostrarToast.temporizador);
        mostrarToast.temporizador = setTimeout(() => {
            toast.classList.remove('show');
        }, 3200);
    }

    function mensajeConfig(elemento, texto, tipo = '') {
        if (!elemento) return;
        elemento.textContent = texto || '';
        elemento.className = 'config-message' + (tipo ? ' ' + tipo : '');
    }

    /* ---------------------------------------------------------
       2. Temas
       --------------------------------------------------------- */
    function leerCookie(nombre) {
        const coincidencia = document.cookie.match(
            new RegExp('(?:^|;\\s*)' + nombre + '=([^;]+)')
        );
        return coincidencia ? decodeURIComponent(coincidencia[1]) : null;
    }

    function guardarCookie(nombre, valor, dias) {
        const fechaFin = new Date();
        fechaFin.setTime(fechaFin.getTime() + dias * 86400000);
        document.cookie = nombre + '=' + encodeURIComponent(valor)
            + '; expires=' + fechaFin.toUTCString()
            + '; path=/; SameSite=Lax';
    }

    function temaGuardado() {
        const tema = leerCookie(TEMA_COOKIE);
        return TEMAS_DISPONIBLES.includes(tema) ? tema : 'clasico';
    }

    function marcarTemaActivo(tema) {
        document.querySelectorAll('.theme-card').forEach(tarjeta => {
            const activo = tarjeta.dataset.theme === tema;
            tarjeta.classList.toggle('active', activo);
            tarjeta.setAttribute('aria-pressed', String(activo));
        });
    }

    function aplicarTema(tema, persistir = true) {
        if (!TEMAS_DISPONIBLES.includes(tema)) tema = 'clasico';

        document.documentElement.setAttribute('data-theme', tema);
        marcarTemaActivo(tema);

        if (persistir) {
            guardarCookie(TEMA_COOKIE, tema, 365);
            const estado = $('temaEstado');
            if (estado) {
                estado.textContent = 'Tema aplicado: ' + NOMBRES_TEMAS[tema];
                estado.className = 'config-message success';
            }
        }
    }

    /* ---------------------------------------------------------
       3. Navegación
       --------------------------------------------------------- */
    function actualizarFecha() {
        const ahora = new Date();
        const texto = ahora.toLocaleDateString('es-ES', {
            weekday: 'long',
            year: 'numeric',
            month: 'long',
            day: 'numeric'
        });
        $('currentDate').textContent = texto.charAt(0).toUpperCase() + texto.slice(1);
    }

    function mostrarSeccion(nombre) {
        const seccion = $('section-' + nombre);
        if (!seccion) return;

        document.querySelectorAll('.sidebar-menu a[data-section]').forEach(enlace => {
            enlace.classList.toggle('active', enlace.dataset.section === nombre);
        });

        document.querySelectorAll('.section').forEach(bloque => {
            bloque.classList.toggle('active', bloque.id === 'section-' + nombre);
        });

        $('pageTitle').textContent = TITULOS[nombre] || 'Dashboard';
        $('sidebar').classList.remove('open');

        if (nombre === 'ventas' && !ventasEmpresa) {
            cargarVentasEmpresa().then(pintarVentas);
        }
    }

    function enlazarEventos() {
        document.querySelectorAll('.sidebar-menu a[data-section]').forEach(enlace => {
            enlace.addEventListener('click', evento => {
                evento.preventDefault();
                mostrarSeccion(enlace.dataset.section);
            });
        });

        $('openConfig2').addEventListener('click', () => mostrarSeccion('config'));
        $('menuToggle').addEventListener('click', () => $('sidebar').classList.toggle('open'));

        $('logoutBtn').addEventListener('click', evento => {
            evento.preventDefault();
            Api.cerrarSesion();
        });
        $('cerrarSesionBtn').addEventListener('click', () => Api.cerrarSesion());

        $('verLocalesBtn').addEventListener('click', evento => {
            evento.preventDefault();
            mostrarSeccion('locales');
        });

        $('localSearch').addEventListener('input', evento => {
            busquedaLocal = evento.target.value;
            pintarCardsLocales();
        });

        $('ventasDias').addEventListener('change', evento => {
            ventasDias = Number(evento.target.value) || 30;
            cargarVentasEmpresa().then(pintarVentas);
        });

        $('ventasLocal').addEventListener('change', evento => {
            ventasLocal = evento.target.value;
            cargarVentasEmpresa().then(pintarVentas);
        });

        $('empresaForm').addEventListener('submit', guardarEmpresa);
        $('contrasenaForm').addEventListener('submit', cambiarContrasena);

        $('localModalClose').addEventListener('click', cerrarLocal);
        $('localModal').addEventListener('click', evento => {
            if (evento.target === $('localModal')) cerrarLocal();
        });
        $('localInvSearch').addEventListener('input', evento => {
            busquedaInventario = evento.target.value;
            pintarInventarioLocal();
        });
        document.addEventListener('keydown', evento => {
            if (evento.key === 'Escape') cerrarLocal();
        });

        const themeGrid = $('themeGrid');
        if (themeGrid) {
            themeGrid.addEventListener('click', evento => {
                const tarjeta = evento.target.closest('.theme-card');
                if (!tarjeta) return;
                aplicarTema(tarjeta.dataset.theme);
            });
        }
    }

    /* ---------------------------------------------------------
       4. Sesión
       --------------------------------------------------------- */
    function redirigirPorRol(rol) {
        const destino = rol === 'Administrador'
            ? 'Dashboard-admin.html'
            : rol === 'Empleado'
                ? 'Dashboar-inicio.html'
                : 'Index.html';

        window.location.replace(destino);
    }

    function aplicarSesion() {
        const nombre = usuario.nombre || usuario.nombreEmpresa || 'Empresa';

        $('userName').textContent = nombre;
        $('userRole').textContent = usuario.rol || 'Empresa';
        $('userAvatar').textContent = iniciales(nombre, usuario.email);
        $('welcomeTitle').textContent = '¡Bienvenido, ' + nombre + '!';
        $('welcomeSubtitle').textContent = usuario.nit
            ? 'NIT ' + usuario.nit
            : 'Resumen de tus locales';

        $('empresaNombre').value = usuario.nombreEmpresa || nombre;
        $('empresaCorreo').value = usuario.email || '';
        $('empresaNit').value = usuario.nit || 'Sin NIT';

        if (usuario.suscripcionVigente === false) {
            $('suscripcionAviso').hidden = false;
        }

        $('suscripcionEstado').textContent = usuario.suscripcionVigente === false
            ? 'Vencida'
            : 'Vigente';
        $('suscripcionFecha').textContent = usuario.fechaExpiracion
            ? fecha(usuario.fechaExpiracion)
            : 'Sin fecha de vencimiento';

        actualizarSuscripcion();
    }

    /* ---------------------------------------------------------
       5. Datos
       --------------------------------------------------------- */
    async function cargarLocales() {
        try {
            const datos = await Api.json('/api/empresa/locales');
            locales = datos.locales || [];
        } catch (error) {
            console.error('Error al cargar los locales:', error);
            locales = [];
            mostrarToast('No se pudieron cargar los locales.', 'error');
        }
    }

    async function cargarVentas() {
        try {
            ventasPorLocal = await Api.json('/api/empresa/ventas-por-local?dias=30');
        } catch (error) {
            console.error('Error al cargar las ventas por local:', error);
            ventasPorLocal = { total: 0, locales: [] };
        }
    }

    async function cargarVentasEmpresa() {
        try {
            const consulta = '?dias=' + ventasDias
                + (ventasLocal
                    ? '&idEmpleado=' + encodeURIComponent(ventasLocal)
                    : '');

            ventasEmpresa = await Api.json('/api/empresa/ventas' + consulta);
        } catch (error) {
            console.error('Error al cargar las ventas:', error);
            ventasEmpresa = {
                total: 0,
                cantidad: 0,
                ticketPromedio: 0,
                ventas: []
            };
        }
    }

    /* ---------------------------------------------------------
       6. Dashboard
       --------------------------------------------------------- */
    function pintarResumen() {
        const totalProductos = locales.reduce(
            (suma, local) => suma + numero(local.productos), 0);
        const stockBajo = locales.reduce(
            (suma, local) => suma + numero(local.stockBajo), 0);
        const ventas30 = numero(ventasPorLocal && ventasPorLocal.total);
        const ganancia30 = numero(ventasPorLocal && ventasPorLocal.ganancia);

        $('statLocales').textContent = NUMERO.format(locales.length);
        $('statProductos').textContent = NUMERO.format(totalProductos);
        $('statVentas30').textContent = dineroCorto(ventas30);
        $('statGanancia').textContent = dineroCorto(ganancia30);
        $('statStockBajo').textContent = NUMERO.format(stockBajo);

        $('welcomeLocales').textContent = NUMERO.format(locales.length);
        $('welcomeProductos').textContent = NUMERO.format(totalProductos);
        $('welcomeVentas').textContent = dineroCorto(ventas30);
    }

    function pintarTablaLocales() {
        const cuerpo = $('localesTableBody');
        cuerpo.innerHTML = '';

        if (!locales.length) {
            const fila = document.createElement('tr');
            const celda = document.createElement('td');
            celda.colSpan = 7;
            celda.className = 'empty-row';
            celda.textContent = 'Aún no hay locales. El administrador debe crear empleados y asignarlos a tu empresa.';
            fila.appendChild(celda);
            cuerpo.appendChild(fila);
            return;
        }

        locales.forEach(local => {
            const fila = document.createElement('tr');

            const celdaLocal = document.createElement('td');
            const nombre = document.createElement('strong');
            nombre.textContent = local.nombre;
            const correo = document.createElement('div');
            correo.className = 'code-cell';
            correo.textContent = local.correo || '';
            celdaLocal.append(nombre, correo);
            fila.appendChild(celdaLocal);

            fila.appendChild(celdaTexto(NUMERO.format(numero(local.productos))));
            fila.appendChild(celdaTexto(cantidad(local.stock)));

            const celdaBajo = document.createElement('td');
            const badge = document.createElement('span');
            const bajo = numero(local.stockBajo);
            badge.className = 'status-badge ' + (bajo > 0 ? 'inactive' : 'active');
            badge.textContent = NUMERO.format(bajo);
            celdaBajo.appendChild(badge);
            fila.appendChild(celdaBajo);

            fila.appendChild(celdaTexto(dinero(local.ventasPeriodo)));
            fila.appendChild(celdaTexto(dinero(local.gananciaPeriodo)));

            const celdaAccion = document.createElement('td');
            const boton = document.createElement('button');
            boton.type = 'button';
            boton.className = 'btn btn-secondary btn-sm';
            boton.textContent = 'Ver inventario';
            boton.addEventListener('click', () => abrirLocal(local));
            celdaAccion.appendChild(boton);
            fila.appendChild(celdaAccion);

            cuerpo.appendChild(fila);
        });
    }

    function celdaTexto(texto) {
        const celda = document.createElement('td');
        celda.textContent = texto;
        return celda;
    }

    function pintarGrafico() {
        const contenedor = $('localesChart');
        contenedor.innerHTML = '';

        const datos = (ventasPorLocal && ventasPorLocal.locales) || [];

        if (!datos.length) {
            const vacio = document.createElement('p');
            vacio.className = 'empty-state';
            vacio.innerHTML = '<strong>Sin locales todavía</strong>'
                + 'Crea empleados desde el panel del administrador para ver sus ventas.';
            contenedor.appendChild(vacio);
            return;
        }

        const maximo = Math.max(...datos.map(local => numero(local.total)), 1);
        const total = datos.reduce((suma, local) => suma + numero(local.total), 0);

        datos.forEach(local => {
            const fila = document.createElement('div');
            fila.className = 'bar-row';

            const nombre = document.createElement('span');
            nombre.className = 'bar-name';
            nombre.textContent = local.nombre;
            nombre.title = local.nombre;

            const pista = document.createElement('div');
            pista.className = 'bar-track';
            const barra = document.createElement('div');
            barra.className = 'bar-fill';
            barra.style.width = (numero(local.total) > 0
                ? Math.max(2, (numero(local.total) / maximo) * 100)
                : 0) + '%';
            pista.appendChild(barra);

            const valor = document.createElement('span');
            valor.className = 'bar-value';
            valor.textContent = dinero(local.total);

            fila.append(nombre, pista, valor);
            contenedor.appendChild(fila);
        });

        if (total === 0) {
            const nota = document.createElement('p');
            nota.className = 'bar-note';
            nota.textContent = 'Sin ventas registradas en los últimos 30 días.';
            contenedor.appendChild(nota);
        }
    }

    /* ---------------------------------------------------------
       7. Locales (tarjetas)
       --------------------------------------------------------- */
    function pintarCardsLocales() {
        const grid = $('localesGrid');
        grid.innerHTML = '';

        const busqueda = busquedaLocal.trim().toLowerCase();
        const filtrados = locales.filter(local => {
            if (!busqueda) return true;
            return String(local.nombre || '').toLowerCase().includes(busqueda)
                || String(local.correo || '').toLowerCase().includes(busqueda);
        });

        if (!filtrados.length) {
            const vacio = document.createElement('p');
            vacio.className = 'empty-state';
            vacio.textContent = locales.length
                ? 'No hay locales que coincidan con la búsqueda.'
                : 'Aún no hay locales asignados a tu empresa.';
            grid.appendChild(vacio);
            return;
        }

        filtrados.forEach(local => {
            const tarjeta = document.createElement('div');
            tarjeta.className = 'local-card';

            const cabecera = document.createElement('div');
            cabecera.className = 'local-card-head';

            const avatar = document.createElement('div');
            avatar.className = 'local-avatar';
            avatar.textContent = iniciales(local.nombre, local.correo);

            const datos = document.createElement('div');
            datos.className = 'local-card-title';
            const nombre = document.createElement('strong');
            nombre.textContent = local.nombre;
            const correo = document.createElement('span');
            correo.textContent = local.correo || '';
            datos.append(nombre, correo);

            const estado = document.createElement('span');
            estado.className = 'status-badge '
                + (local.estado === 'Activo' ? 'active' : 'inactive');
            estado.textContent = local.estado || 'Sin estado';

            cabecera.append(avatar, datos, estado);

            const stats = document.createElement('div');
            stats.className = 'local-stats';
            stats.append(
                statLocal(numero(local.productos), 'Productos'),
                statLocal(cantidad(local.stock), 'Stock'),
                statLocal(dineroCorto(local.ventasPeriodo), 'Ventas 30d')
            );

            const boton = document.createElement('button');
            boton.type = 'button';
            boton.className = 'btn btn-primary btn-sm local-btn';
            boton.textContent = 'Ver inventario';
            boton.addEventListener('click', () => abrirLocal(local));

            tarjeta.append(cabecera, stats, boton);
            grid.appendChild(tarjeta);
        });
    }

    function statLocal(valor, etiqueta) {
        const bloque = document.createElement('div');
        const val = document.createElement('span');
        val.className = 'val';
        val.textContent = valor;
        const lbl = document.createElement('span');
        lbl.className = 'lbl';
        lbl.textContent = etiqueta;
        bloque.append(val, lbl);
        return bloque;
    }

    /* ---------------------------------------------------------
       7b. Ventas generales
       --------------------------------------------------------- */
    function pintarOpcionesVentasLocal() {
        const select = $('ventasLocal');
        if (!select) return;

        const actual = select.value;
        select.innerHTML = '';

        const opcionTodos = document.createElement('option');
        opcionTodos.value = '';
        opcionTodos.textContent = 'Todos los locales';
        select.appendChild(opcionTodos);

        locales.forEach(local => {
            const opcion = document.createElement('option');
            opcion.value = String(local.idEmpleado);
            opcion.textContent = local.nombre;
            select.appendChild(opcion);
        });

        select.value = locales.some(
            local => String(local.idEmpleado) === actual) ? actual : '';
        ventasLocal = select.value;
    }

    function pintarVentas() {
        const datos = ventasEmpresa || {};

        $('ventasTotal').textContent = dinero(datos.total);
        $('ventasGanancia').textContent = dinero(datos.ganancia);
        $('ventasCantidad').textContent = NUMERO.format(numero(datos.cantidad));
        $('ventasTicket').textContent = dinero(datos.ticketPromedio);
        $('ventasCount').textContent = NUMERO.format(numero(datos.cantidad));

        const cuerpo = $('ventasBody');
        cuerpo.innerHTML = '';

        const ventas = datos.ventas || [];

        if (!ventas.length) {
            const fila = document.createElement('tr');
            const celda = document.createElement('td');
            celda.colSpan = 5;
            celda.className = 'empty-row';
            celda.textContent = 'No hay ventas en este periodo.';
            fila.appendChild(celda);
            cuerpo.appendChild(fila);
            return;
        }

        ventas.forEach(venta => {
            const fila = document.createElement('tr');
            fila.appendChild(celdaTexto(fechaHora(venta.fecha)));
            fila.appendChild(celdaTexto(venta.local || '—'));

            const celdaProductos = document.createElement('td');
            celdaProductos.className = 'venta-detalle';
            celdaProductos.textContent = (venta.detalles || [])
                .map(item => cantidad(item.cantidad) + ' × ' + item.nombre)
                .join(', ') || '—';
            fila.appendChild(celdaProductos);

            fila.appendChild(celdaTexto(dinero(venta.total)));
            fila.appendChild(celdaTexto(dinero(venta.ganancia)));
            cuerpo.appendChild(fila);
        });
    }

    /* ---------------------------------------------------------
       8. Inventario del local (modal)
       --------------------------------------------------------- */
    async function abrirLocal(local) {
        localActual = local;
        inventarioLocal = [];
        busquedaInventario = '';
        umbralLocal = 5;

        $('localModalTitle').textContent = local.nombre;
        $('localModalSubtitle').textContent =
            (local.correo || '') + ' · ' + (local.estado || 'Sin estado');
        $('localModalStats').innerHTML = '';
        $('localInvSearch').value = '';
        $('localInvBody').innerHTML =
            '<tr><td colspan="6" class="empty-row">Cargando inventario...</td></tr>';

        $('localModal').classList.add('show');
        $('localModal').setAttribute('aria-hidden', 'false');
        document.body.style.overflow = 'hidden';

        try {
            const datos = await Api.json(
                '/api/empresa/locales/' + local.idEmpleado + '/inventario');

            localActual = datos.local || local;
            inventarioLocal = datos.productos || [];
            umbralLocal = numero(datos.umbralStockBajo) || 5;

            pintarStatsModal(localActual);
            pintarInventarioLocal();
        } catch (error) {
            console.error('Error al cargar el inventario del local:', error);
            $('localInvBody').innerHTML =
                '<tr><td colspan="6" class="empty-row">No se pudo cargar el inventario.</td></tr>';
        }
    }

    function cerrarLocal() {
        $('localModal').classList.remove('show');
        $('localModal').setAttribute('aria-hidden', 'true');
        document.body.style.overflow = '';
    }

    function pintarStatsModal(local) {
        $('localModalStats').innerHTML =
            '<div class="local-modal-stat"><strong>' + NUMERO.format(numero(local.productos))
            + '</strong><span>Productos</span></div>'
            + '<div class="local-modal-stat"><strong>' + cantidad(local.stock)
            + '</strong><span>Stock total</span></div>'
            + '<div class="local-modal-stat"><strong>' + NUMERO.format(numero(local.stockBajo))
            + '</strong><span>Stock bajo</span></div>'
            + '<div class="local-modal-stat"><strong>' + dinero(local.ventasPeriodo)
            + '</strong><span>Ventas 30 días</span></div>';
    }

    function pintarInventarioLocal() {
        const cuerpo = $('localInvBody');
        cuerpo.innerHTML = '';

        const busqueda = busquedaInventario.trim().toLowerCase();
        const productos = inventarioLocal.filter(producto => {
            if (!busqueda) return true;
            const texto = [
                producto.nombre,
                producto.codigo,
                producto.codigoBarras,
                producto.categoria
            ].filter(Boolean).join(' ').toLowerCase();
            return texto.includes(busqueda);
        });

        if (!productos.length) {
            const fila = document.createElement('tr');
            const celda = document.createElement('td');
            celda.colSpan = 6;
            celda.className = 'empty-row';
            celda.textContent = inventarioLocal.length
                ? 'No hay productos que coincidan con la búsqueda.'
                : 'Este local todavía no tiene productos registrados.';
            fila.appendChild(celda);
            cuerpo.appendChild(fila);
            return;
        }

        productos.forEach(producto => {
            const fila = document.createElement('tr');

            const celdaCodigo = document.createElement('td');
            const codigo = document.createElement('span');
            codigo.className = 'code-cell';
            codigo.textContent = producto.codigo;
            celdaCodigo.appendChild(codigo);

            if (producto.codigoBarras) {
                const barras = document.createElement('div');
                barras.className = 'code-cell';
                barras.textContent = producto.codigoBarras;
                celdaCodigo.appendChild(barras);
            }

            fila.appendChild(celdaCodigo);
            fila.appendChild(celdaTexto(producto.nombre));
            fila.appendChild(celdaTexto(producto.categoria || '—'));

            const celdaStock = document.createElement('td');
            celdaStock.textContent = cantidad(producto.cantidad)
                + (producto.unidadMedida ? ' ' + producto.unidadMedida : '');
            if (numero(producto.cantidad) <= umbralLocal) {
                celdaStock.classList.add('low-stock');
                celdaStock.title = 'Stock bajo (mínimo ' + umbralLocal + ')';
            }
            fila.appendChild(celdaStock);

            fila.appendChild(celdaTexto(dinero(producto.precioVenta)));

            const celdaEstado = document.createElement('td');
            const badge = document.createElement('span');
            badge.className = 'status-badge '
                + (producto.estado === 'Activo' ? 'active' : 'inactive');
            badge.textContent = producto.estado || 'Sin estado';
            celdaEstado.appendChild(badge);
            fila.appendChild(celdaEstado);

            cuerpo.appendChild(fila);
        });
    }

    /* ---------------------------------------------------------
       9. Configuración
       --------------------------------------------------------- */
    async function guardarEmpresa(evento) {
        evento.preventDefault();

        const nombre = $('empresaNombre').value.trim();
        const correo = $('empresaCorreo').value.trim();
        const boton = $('guardarEmpresaBtn');
        const mensaje = $('empresaMensaje');

        if (!nombre) {
            mensajeConfig(mensaje, 'El nombre no puede estar vacío.', 'error');
            return;
        }
        if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(correo)) {
            mensajeConfig(mensaje, 'Ingresa un correo válido.', 'error');
            return;
        }

        boton.disabled = true;
        mensajeConfig(mensaje, 'Guardando...');

        try {
            const datos = await Api.json('/api/auth/perfil', {
                method: 'PUT',
                body: {
                    idUsuario: usuario.idUsuario,
                    nombreEmpresa: nombre,
                    correo: correo
                }
            });

            usuario.nombreEmpresa = nombre;
            usuario.nombre = nombre;
            usuario.email = correo;

            $('userName').textContent = nombre;
            $('welcomeTitle').textContent = '¡Bienvenido, ' + nombre + '!';

            mensajeConfig(mensaje, datos.message || 'Datos guardados.', 'success');
        } catch (error) {
            mensajeConfig(mensaje, error.message || 'No se pudo guardar.', 'error');
        } finally {
            boton.disabled = false;
        }
    }

    async function cambiarContrasena(evento) {
        evento.preventDefault();

        const actual = $('contrasenaActual').value;
        const nueva = $('contrasenaNueva').value;
        const repetida = $('contrasenaConfirmar').value;
        const boton = $('guardarContrasenaBtn');
        const mensaje = $('contrasenaMensaje');

        if (!actual || !nueva || !repetida) {
            mensajeConfig(mensaje, 'Completa los tres campos.', 'error');
            return;
        }
        if (nueva.length < 6) {
            mensajeConfig(mensaje, 'La nueva contraseña debe tener al menos 6 caracteres.', 'error');
            return;
        }
        if (nueva !== repetida) {
            mensajeConfig(mensaje, 'La nueva contraseña y su confirmación no coinciden.', 'error');
            return;
        }

        boton.disabled = true;
        mensajeConfig(mensaje, 'Cambiando...');

        try {
            const datos = await Api.json('/api/auth/contrasena', {
                method: 'PUT',
                body: {
                    contrasenaActual: actual,
                    contrasenaNueva: nueva
                }
            });

            $('contrasenaForm').reset();
            mensajeConfig(mensaje, datos.message || 'Contraseña actualizada.', 'success');
        } catch (error) {
            mensajeConfig(mensaje, error.message || 'No se pudo cambiar.', 'error');
        } finally {
            boton.disabled = false;
        }
    }

    /* ---------------------------------------------------------
       10. Arranque
       --------------------------------------------------------- */
    async function iniciar() {
        aplicarTema(temaGuardado(), false);
        actualizarFecha();
        enlazarEventos();

        let datos;
        try {
            datos = await Api.sesion();
        } catch (error) {
            console.error('No se pudo cargar la sesión:', error);
            return;
        }

        usuario = datos.usuario || {};

        if (usuario.rol !== 'Empresa') {
            redirigirPorRol(usuario.rol);
            return;
        }

        aplicarSesion();

        await Promise.allSettled([cargarLocales(), cargarVentas()]);

        pintarOpcionesVentasLocal();
        await cargarVentasEmpresa();

        pintarResumen();
        pintarTablaLocales();
        pintarCardsLocales();
        pintarGrafico();
        pintarVentas();

        // Mantiene el contador de la suscripción al día.
        setInterval(actualizarSuscripcion, 30000);
    }

    document.addEventListener('DOMContentLoaded', iniciar);
})();
