/* =============================================================
   InvenPlay - Panel Empresa
   Lógica de Dashboar-empresa.html para la cuenta con rol Empresa.

   Toda la información sale de la API y de la sesión del servidor:
   /api/auth/sesion, /api/inventario, /api/ventas,
   /api/reportes/ventas y /api/empresa/empleados.
   ============================================================= */
(function () {
    'use strict';

    const TITULOS = {
        dashboard: 'Dashboard',
        employees: 'Empleados',
        inventory: 'Inventario',
        sales: 'Ventas',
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
    const DIA_CORTO = new Intl.DateTimeFormat('es-CO', { weekday: 'short' });

    let usuario = null;
    let empresaId = null;
    let umbralStockBajo = 5;
    let inventario = [];
    let ventas = [];
    let resumenVentas = null;
    let reporte = null;
    let empleados = [];
    let errorEmpleados = false;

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

    function fechaLocal(valor) {
        if (!valor) return null;
        const d = new Date(String(valor) + 'T00:00:00');
        return Number.isNaN(d.getTime()) ? null : d;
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
       1.1 Temas de color
       --------------------------------------------------------- */
    function leerCookie(nombre) {
        const coincidencia = document.cookie.match(
            new RegExp('(?:^|;\\s*)' + nombre + '=([^;]+)')
        );
        return coincidencia ? decodeURIComponent(coincidencia[1]) : '';
    }

    function guardarCookie(nombre, valor, dias) {
        document.cookie = nombre + '=' + encodeURIComponent(valor)
            + '; Max-Age=' + (dias * 86400) + '; Path=/; SameSite=Lax';
    }

    function temaGuardado() {
        const tema = leerCookie(TEMA_COOKIE);
        return TEMAS_DISPONIBLES.includes(tema) ? tema : 'clasico';
    }

    function marcarTemaActivo(tema) {
        const grid = $('themeGrid');
        if (!grid) return;

        grid.querySelectorAll('.theme-card').forEach(tarjeta => {
            const activa = tarjeta.dataset.theme === tema;
            tarjeta.classList.toggle('active', activa);
            tarjeta.setAttribute('aria-pressed', activa ? 'true' : 'false');
        });
    }

    function aplicarTema(tema, persistir = true) {
        const elegido = TEMAS_DISPONIBLES.includes(tema) ? tema : 'clasico';

        document.documentElement.setAttribute('data-theme', elegido);
        if (persistir) guardarCookie(TEMA_COOKIE, elegido, 365);

        marcarTemaActivo(elegido);

        const estado = $('temaEstado');
        if (estado && persistir) {
            estado.textContent = 'Tema ' + NOMBRES_TEMAS[elegido] + ' aplicado.';
            estado.className = 'config-message success';
        }
    }

    /* ---------------------------------------------------------
       2. Navegación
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

        $('empSearch').addEventListener('input', pintarEmpleados);
        $('empFilter').addEventListener('change', pintarEmpleados);
        $('invSearch').addEventListener('input', pintarInventario);
        $('stockFilter').addEventListener('change', pintarInventario);

        $('empresaForm').addEventListener('submit', guardarEmpresa);
        $('contrasenaForm').addEventListener('submit', cambiarContrasena);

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
       3. Sesión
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
            : 'Resumen de tu empresa';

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

        empresaId = numero(usuario.idEmpresa) || numero(usuario.idUsuario) || null;
        aplicarSesion();

        await Promise.allSettled([
            cargarInventario(),
            cargarVentas(),
            cargarReporte(),
            cargarEmpleados()
        ]);

        pintarInventario();
        pintarVentas();
        pintarEmpleados();
        pintarGraficos();

        // Mantiene el contador de la suscripción al día.
        setInterval(actualizarSuscripcion, 30000);
    }

    /* ---------------------------------------------------------
       4. Datos
       --------------------------------------------------------- */
    function manejarError(error, contexto) {
        console.error('Error al cargar ' + contexto + ':', error);

        if (error && error.codigo === 'SUSCRIPCION_VENCIDA') {
            $('suscripcionAviso').hidden = false;
            return;
        }

        const detalle = error && error.datos && error.datos.message;
        mostrarToast(detalle || 'No se pudo cargar ' + contexto, 'error');
    }

    async function cargarInventario() {
        if (!empresaId) return;

        try {
            const datos = await Api.json('/api/inventario/' + empresaId);

            inventario = datos.productos || [];
            umbralStockBajo = numero(datos.umbralStockBajo) || 5;

            const resumen = datos.resumen || {};
            const categorias = new Set(
                inventario.map(p => p.categoria).filter(Boolean)
            );

            $('statProductos').textContent = NUMERO.format(numero(resumen.totalProductos));
            $('statStockBajo').textContent = NUMERO.format(numero(resumen.stockBajo));
            $('statInvProductos').textContent = NUMERO.format(numero(resumen.totalProductos));
            $('statInvStockBajo').textContent = NUMERO.format(numero(resumen.stockBajo));
            $('statInvCategorias').textContent = NUMERO.format(categorias.size);
            $('welcomeProductos').textContent = NUMERO.format(numero(resumen.totalProductos));
        } catch (error) {
            manejarError(error, 'el inventario');
        }
    }

    async function cargarVentas() {
        if (!empresaId) return;

        try {
            const datos = await Api.json('/api/ventas/' + empresaId);

            ventas = datos.ventas || [];
            resumenVentas = datos.resumen || {};

            const ingresosTotales = numero(resumenVentas.ingresosTotales);
            const ticket = ventas.length ? ingresosTotales / ventas.length : 0;

            $('statVentasHoy').textContent = NUMERO.format(numero(resumenVentas.ventasHoy));
            $('statIngresosHoy').textContent = dinero(resumenVentas.ingresosHoy);
            $('welcomeVentasHoy').textContent = NUMERO.format(numero(resumenVentas.ventasHoy));
            $('statIngresosTotales').textContent = dinero(ingresosTotales);
            $('statVentasCantidad').textContent = NUMERO.format(ventas.length);
            $('statTicketPromedio').textContent = dinero(ticket);
        } catch (error) {
            manejarError(error, 'las ventas');
        }
    }

    async function cargarReporte() {
        if (!empresaId) return;

        try {
            const datos = await Api.json(
                '/api/reportes/ventas/' + empresaId + '?dias=30'
            );
            reporte = datos.reporte || null;
        } catch (error) {
            manejarError(error, 'el reporte');
        }
    }

    async function cargarEmpleados() {
        errorEmpleados = false;

        try {
            const datos = await Api.json('/api/empresa/empleados');
            empleados = datos.empleados || [];

            const activos = empleados.filter(e => e.estado === 'Activo').length;
            $('welcomeEmpleados').textContent = NUMERO.format(activos);
        } catch (error) {
            errorEmpleados = true;
            manejarError(error, 'los empleados');
        }
    }

    /* ---------------------------------------------------------
       5. Empleados
       --------------------------------------------------------- */
    function pintarEmpleados() {
        const contenedor = $('employeesGrid');
        if (!contenedor) return;

        if (errorEmpleados) {
            contenedor.innerHTML = `<div class="empty-state">
                <strong>No se pudo cargar la lista</strong>
                Revisa la conexión con el servidor e inténtalo de nuevo.
            </div>`;
            return;
        }

        const busqueda = ($('empSearch').value || '').trim().toLowerCase();
        const estado = $('empFilter').value;

        const filtrados = empleados.filter(empleado => {
            const coincideEstado = estado === 'all' || empleado.estado === estado;
            const coincideTexto = !busqueda
                || String(empleado.nombre || '').toLowerCase().includes(busqueda)
                || String(empleado.correo || '').toLowerCase().includes(busqueda);

            return coincideEstado && coincideTexto;
        });

        if (filtrados.length === 0) {
            contenedor.innerHTML = empleados.length === 0
                ? `<div class="empty-state">
                       <strong>Sin empleados todavía</strong>
                       El administrador puede crear empleados y asignarlos a tu empresa.
                   </div>`
                : `<div class="empty-state">
                       <strong>Sin resultados</strong>
                       Cambia la búsqueda o el filtro para ver otros empleados.
                   </div>`;
            return;
        }

        contenedor.innerHTML = filtrados.map(empleado => {
            const activo = empleado.estado === 'Activo';

            return `<div class="employee-card">
                <div class="employee-header">
                    <div class="employee-avatar">${iniciales(empleado.nombre, empleado.correo)}</div>
                    <div class="employee-info">
                        <div class="ename">${escapar(empleado.nombre)}</div>
                        <div class="elocal">${escapar(empleado.correo)}</div>
                    </div>
                </div>
                <div class="employee-stats">
                    <div class="emp-stat">
                        <div class="val">${fecha(empleado.fechaRegistro)}</div>
                        <div class="lbl">Alta</div>
                    </div>
                    <div class="emp-stat">
                        <div class="val">${escapar(empleado.rol || 'Empleado')}</div>
                        <div class="lbl">Rol</div>
                    </div>
                </div>
                <span class="status-badge ${activo ? 'active' : 'inactive'}">
                    <span class="status-dot"></span>
                    ${escapar(empleado.estado || 'Sin estado')}
                </span>
            </div>`;
        }).join('');
    }

    /* ---------------------------------------------------------
       6. Inventario
       --------------------------------------------------------- */
    function claseStock(producto) {
        const cantidad = numero(producto.cantidad);

        if (cantidad <= 0) return 'low';
        if (cantidad <= umbralStockBajo) return 'low';
        if (cantidad <= umbralStockBajo * 2) return 'medium';
        return 'high';
    }

    function pintarInventario() {
        const cuerpo = $('inventoryBody');
        if (!cuerpo) return;

        const busqueda = ($('invSearch').value || '').trim().toLowerCase();
        const filtro = $('stockFilter').value;

        const filtrados = inventario.filter(producto => {
            const cantidad = numero(producto.cantidad);
            const coincideTexto = !busqueda
                || String(producto.nombre || '').toLowerCase().includes(busqueda)
                || String(producto.codigo || '').toLowerCase().includes(busqueda)
                || String(producto.categoria || '').toLowerCase().includes(busqueda);

            let coincideStock = true;
            if (filtro === 'low') coincideStock = cantidad > 0 && cantidad <= umbralStockBajo;
            if (filtro === 'out') coincideStock = cantidad <= 0;
            if (filtro === 'ok') coincideStock = cantidad > umbralStockBajo;

            return coincideTexto && coincideStock;
        });

        if (filtrados.length === 0) {
            cuerpo.innerHTML = `<tr class="empty-row"><td colspan="6">
                <div class="empty-state">
                    <strong>${inventario.length === 0 ? 'Sin productos' : 'Sin resultados'}</strong>
                    ${inventario.length === 0
                        ? 'Registra el primer producto desde el panel operativo.'
                        : 'Cambia la búsqueda o el filtro.'}
                </div>
            </td></tr>`;
            return;
        }

        cuerpo.innerHTML = filtrados.map(producto => `<tr>
            <td class="code-cell">${escapar(producto.codigo)}</td>
            <td><strong>${escapar(producto.nombre)}</strong></td>
            <td>${escapar(producto.categoria || '—')}</td>
            <td>${NUMERO.format(numero(producto.cantidad))} ${escapar(producto.unidadMedida || '')}</td>
            <td>${dinero(producto.precioVenta)}</td>
            <td>
                <span class="stock-badge ${claseStock(producto)}">
                    <span class="stock-dot"></span>
                    ${escapar(producto.estado || 'Sin estado')}
                </span>
            </td>
        </tr>`).join('');
    }

    /* ---------------------------------------------------------
       7. Ventas
       --------------------------------------------------------- */
    function pintarVenta(venta) {
        const detalles = venta.detalles || [];
        const unidades = detalles.reduce((suma, d) => suma + numero(d.cantidad), 0);
        const productos = detalles.length;
        const texto = `${productos} ${productos === 1 ? 'producto' : 'productos'}`
            + ` · ${NUMERO.format(unidades)} ${unidades === 1 ? 'unidad' : 'unidades'}`;

        return `<li class="sale-item">
            <div class="sale-icon success">
                <svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M5 13l4 4L19 7"/>
                </svg>
            </div>
            <div class="sale-content">
                <div class="stitle">Venta #${escapar(venta.idVenta)}</div>
                <div class="sdesc">${texto} · ${fechaHora(venta.fecha)}</div>
            </div>
            <div class="sale-amount positive">${dinero(venta.total)}</div>
        </li>`;
    }

    function pintarVentas() {
        const recientes = $('salesList');
        const historial = $('salesHistory');

        const vacio = `<li><div class="empty-state">
            <strong>Sin ventas registradas</strong>
            Cuando registres una venta aparecerá aquí.
        </div></li>`;

        const ordenadas = ventas.slice().sort(
            (a, b) => new Date(b.fecha) - new Date(a.fecha)
        );

        if (recientes) {
            recientes.innerHTML = ordenadas.length
                ? ordenadas.slice(0, 5).map(pintarVenta).join('')
                : vacio;
        }

        if (historial) {
            historial.innerHTML = ordenadas.length
                ? ordenadas.slice(0, 20).map(pintarVenta).join('')
                : vacio;
        }
    }

    /* ---------------------------------------------------------
       8. Gráficos
       --------------------------------------------------------- */
    function barras(datos, etiqueta, valor, contenedor) {
        if (!contenedor) return;

        if (!datos.length) {
            contenedor.innerHTML = `<div class="empty-state">
                <strong>Sin datos</strong>
                Todavía no hay ventas en este periodo.
            </div>`;
            return;
        }

        const maximo = Math.max(...datos.map(d => numero(valor(d))), 1);

        contenedor.innerHTML = datos.map(d => {
            const alto = Math.max(4, (numero(valor(d)) / maximo) * 100);
            return `<div class="chart-bar-wrapper">
                <div class="chart-bar" style="height: ${alto}%">
                    <span class="bar-value">${dineroCorto(valor(d))}</span>
                </div>
                <div class="chart-label">${escapar(etiqueta(d))}</div>
            </div>`;
        }).join('');
    }

    function pintarGraficos() {
        const serie = (reporte && reporte.serieDiaria) || [];
        const categorias = ((reporte && reporte.categorias) || [])
            .slice()
            .sort((a, b) => numero(b.ingresos) - numero(a.ingresos))
            .slice(0, 8);

        const ultimos = serie.slice(-7);

        barras(
            ultimos,
            d => {
                const fechaDia = fechaLocal(d.fecha);
                return fechaDia
                    ? DIA_CORTO.format(fechaDia).replace('.', '')
                    : '';
            },
            d => d.ingresos,
            $('salesChart')
        );

        barras(
            categorias,
            d => d.categoria || 'Sin categoría',
            d => d.ingresos,
            $('salesByCategoryChart')
        );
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
    document.addEventListener('DOMContentLoaded', iniciar);
})();
