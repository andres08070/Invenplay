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
        fiados: 'Créditos',
        cierres: 'Cierres',
        suscripcion: 'Suscripción',
        config: 'Configuración'
    };

    const TEMA_COOKIE = 'invenplay_tema';
    const TEMAS_DISPONIBLES = [
        'clasico', 'oceano', 'bosque', 'atardecer', 'lavanda',
        'claro', 'grafito', 'menta'
    ];
    const NOMBRES_TEMAS = {
        clasico: 'Clásico',
        oceano: 'Océano',
        bosque: 'Bosque',
        atardecer: 'Atardecer',
        lavanda: 'Lavanda',
        claro: 'Claro',
        grafito: 'Grafito',
        menta: 'Menta'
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
    let ordenInventarioLocal = 'reciente';
    let filtroStockLocal = 'todos';
    let fiadosEmpresa = [];
    let fiadosResumenEmpresa = null;
    let fiadosEstado = 'PENDIENTE';
    let fiadosLocal = '';
    let cierresEmpresa = [];
    let cierresDias = 30;
    let cierresLocal = '';

    /* Pagos de la suscripción con Wompi. */
    let planesSuscripcion = [];
    let pagosHabilitados = true;
    let pagoEnCurso = false;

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

    function normalizar(valor) {
        return String(valor || '')
            .trim()
            .toLowerCase()
            .normalize('NFD')
            .replace(/[\u0300-\u036f]/g, '');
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

        if (chip && texto && usuario) {
            const fin = usuario.fechaExpiracion
                ? new Date(usuario.fechaExpiracion).getTime()
                : NaN;
            const sinFecha = Number.isNaN(fin);
            const vencida = !sinFecha && fin <= Date.now();
            const restantes = sinFecha
                ? null
                : Math.ceil((fin - Date.now()) / 86400000);

            texto.textContent = sinFecha
                ? 'Suscripción: sin fecha'
                : formatearRestante(usuario.fechaExpiracion);

            chip.classList.toggle('expired', vencida);
            chip.classList.toggle('warn',
                !sinFecha && !vencida && fin - Date.now() < 7 * 86400000);

            const avisoVencida = $('suscripcionAviso');
            if (avisoVencida) avisoVencida.hidden = !vencida;

            const avisoPorVencer = $('suscripcionPorVencer');
            const textoPorVencer = $('suscripcionPorVencerTexto');
            const pronto = !sinFecha && !vencida
                && restantes !== null && restantes <= 7;

            if (avisoPorVencer) avisoPorVencer.hidden = !pronto;

            if (textoPorVencer && pronto) {
                textoPorVencer.textContent = restantes <= 1
                    ? 'Vence hoy o mañana. Compra días para no perder el acceso.'
                    : 'Te quedan ' + restantes + ' días. Puedes comprar más cuando quieras.';
            }
        }

        pintarResumenSuscripcion();
    }

    function mostrarToast(mensaje, tipo = 'success') {
        const toast = $('toast');

        if (!mensaje) {
            toast.classList.remove('show');
            return;
        }

        $('toastMessage').textContent = mensaje;
        toast.className = 'toast ' + tipo + ' show';

        clearTimeout(mostrarToast.temporizador);
        mostrarToast.temporizador = setTimeout(() => {
            toast.classList.remove('show');
        }, 4500);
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

        if (nombre === 'fiados') {
            cargarFiadosEmpresa();
        }

        if (nombre === 'cierres') {
            cargarCierresEmpresa();
        }

        if (nombre === 'suscripcion') {
            cargarSuscripcion();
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

        // Accesos directos a la compra de días (aviso del dashboard,
        // aviso de vencimiento y configuración).
        ['renovarBtn', 'renovarBtn2', 'irARenovar'].forEach(id => {
            const boton = $(id);
            if (boton) {
                boton.addEventListener('click', () => mostrarSeccion('suscripcion'));
            }
        });

        // Equipo inicial: primer local y primer vendedor.
        const botonEquipo = $('equipoBoton');
        if (botonEquipo) {
            botonEquipo.addEventListener('click', ejecutarAccionEquipo);
        }

        const avisoEquipo = $('equipoAvisoBtn');
        if (avisoEquipo) {
            avisoEquipo.addEventListener('click', () => mostrarSeccion('locales'));
        }

        $('localEquipoForm').addEventListener('submit', guardarLocalEquipo);
        $('vendedorEquipoForm').addEventListener('submit', guardarVendedorEquipo);

        ['localEquipoClose', 'localEquipoCancelar'].forEach(id => {
            $(id).addEventListener('click', () => cerrarModalEquipo('localEquipoModal'));
        });

        ['vendedorEquipoClose', 'vendedorEquipoCancelar'].forEach(id => {
            $(id).addEventListener('click', () => cerrarModalEquipo('vendedorEquipoModal'));
        });

        ['localEquipoModal', 'vendedorEquipoModal'].forEach(id => {
            const modal = $(id);
            modal.addEventListener('click', evento => {
                if (evento.target === modal) cerrarModalEquipo(id);
            });
        });

        // Locales adicionales
        const crearLocalBtn = $('crearLocalBtn');
        if (crearLocalBtn) {
            crearLocalBtn.addEventListener('click', abrirLocalEquipo);
        }

        const comprarLocalBtn = $('comprarLocalBtn');
        if (comprarLocalBtn) {
            comprarLocalBtn.addEventListener('click', abrirCompraLocal);
        }

        ['compraLocalClose', 'compraLocalCancelar'].forEach(id => {
            const boton = $(id);
            if (boton) {
                boton.addEventListener('click', () => cerrarModalEquipo('compraLocalModal'));
            }
        });

        const modalCompra = $('compraLocalModal');
        if (modalCompra) {
            modalCompra.addEventListener('click', evento => {
                if (evento.target === modalCompra) {
                    cerrarModalEquipo('compraLocalModal');
                }
            });
        }

        // Administrar local
        ['localAdminClose', 'localAdminCerrar'].forEach(id => {
            const boton = $(id);
            if (boton) {
                boton.addEventListener('click', () => cerrarModalEquipo('localAdminModal'));
            }
        });

        const agregarVendedor = $('localAdminAgregar');
        if (agregarVendedor) {
            agregarVendedor.addEventListener('click', abrirVendedorDesdeAdmin);
        }

        const modalAdmin = $('localAdminModal');
        if (modalAdmin) {
            modalAdmin.addEventListener('click', evento => {
                if (evento.target === modalAdmin) {
                    cerrarModalEquipo('localAdminModal');
                }
            });
        }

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

        $('fiadosLocal').addEventListener('change', evento => {
            fiadosLocal = evento.target.value;
            cargarFiadosEmpresa();
        });

        $('fiadosEstadoFiltro').addEventListener('change', evento => {
            fiadosEstado = evento.target.value;
            pintarFiadosEmpresa();
        });

        if (fiadosBusqueda) {
            fiadosBusqueda.addEventListener('input', () => {
                fiadosBusquedaTexto = fiadosBusqueda.value;
                pintarFiadosEmpresa();
            });
        }

        if (fiadosOrden) {
            fiadosOrden.addEventListener('change', () => {
                fiadosOrdenActual = fiadosOrden.value;
                pintarFiadosEmpresa();
            });
        }

        if (fiadoPagoClose) {
            fiadoPagoClose.addEventListener('click', cerrarFiadoPagoEmpresa);
        }

        if (fiadoPagoCancelar) {
            fiadoPagoCancelar.addEventListener('click', cerrarFiadoPagoEmpresa);
        }

        if (fiadoPagoConfirmar) {
            fiadoPagoConfirmar.addEventListener(
                'click', confirmarFiadoPagoEmpresa);
        }

        if (fiadoPagoModal) {
            fiadoPagoModal.addEventListener('click', evento => {
                if (evento.target === fiadoPagoModal) {
                    cerrarFiadoPagoEmpresa();
                }
            });
        }

        $('fiadosPdfBtn').addEventListener('click', descargarFiadosPdfEmpresa);

        if (fiadosExcelBtn) {
            fiadosExcelBtn.addEventListener(
                'click', descargarFiadosExcelEmpresa);
        }

        if (cierresDiasSelect) {
            cierresDiasSelect.addEventListener('change', () => {
                cierresDias = Number(cierresDiasSelect.value) || 30;
                cargarCierresEmpresa();
            });
        }

        if (cierresLocalSelect) {
            cierresLocalSelect.addEventListener('change', () => {
                cierresLocal = cierresLocalSelect.value;
                cargarCierresEmpresa();
            });
        }

        if (cierresPdfBtn) {
            cierresPdfBtn.addEventListener('click', descargarCierresPdfEmpresa);
        }

        if (cierresExcelBtn) {
            cierresExcelBtn.addEventListener(
                'click', descargarCierresExcelEmpresa);
        }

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
        $('localInvOrden').addEventListener('change', evento => {
            ordenInventarioLocal = evento.target.value;
            pintarInventarioLocal();
        });
        $('localInvStock').addEventListener('change', evento => {
            filtroStockLocal = evento.target.value;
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

    /** En la interfaz el rol Empleado se llama Local. */
    function nombreRolVisible(rol) {
        return rol === 'Empleado' ? 'Local' : (rol || 'Sin rol');
    }

    /* ---------------------------------------------------------
       4. Sesion
       --------------------------------------------------------- */
    function redirigirPorRol(rol) {
        const destino = rol === 'Administrador'
            ? '/administracion'
            : rol === 'Empleado' || rol === 'Vendedor'
                ? '/dashboard'
                : '/';

        window.location.replace(destino);
    }

    function aplicarSesion() {
        const nombre = usuario.nombre || usuario.nombreEmpresa || 'Empresa';

        $('userName').textContent = nombre;
        $('userRole').textContent = nombreRolVisible(usuario.rol || 'Empresa');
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

        // Las ventas del periodo se toman del endpoint que incluye todas las
        // cuentas de la empresa, también las ventas de los vendedores. La
        // gráfica y la tabla por local siguen mostrando solo los locales con
        // inventario propio.
        const ventas30 = numero(ventasEmpresa && ventasEmpresa.total);
        const ganancia30 = numero(ventasEmpresa && ventasEmpresa.ganancia);

        $('statLocales').textContent = NUMERO.format(locales.length);
        $('statProductos').textContent = NUMERO.format(totalProductos);
        $('statVentas30').textContent = dineroCorto(ventas30);
        $('statGanancia').textContent = dineroCorto(ganancia30);
        $('statStockBajo').textContent = NUMERO.format(stockBajo);
        $('statStockBajo').classList.toggle('danger', stockBajo > 0);
        const tarjetaStock = $('statStockBajo').closest('.stat-card');
        if (tarjetaStock) tarjetaStock.classList.toggle('danger', stockBajo > 0);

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
            celda.colSpan = 9;
            celda.className = 'empty-row';
            celda.textContent = 'Aún no hay locales. El administrador debe crear locales y asignarlos a tu empresa.';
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

            fila.appendChild(celdaTexto(dinero(local.cajaFisica)));
            fila.appendChild(celdaTexto(dinero(local.cajaDigital)));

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

    /**
     * Miniatura de la fotografía del producto. Si el archivo falta o no se
     * puede cargar se muestra la inicial, nunca una imagen rota.
     */
    function miniaturaProducto(producto) {

        const marco = document.createElement('span');
        marco.className = 'producto-miniatura producto-miniatura-vacia';

        const inicial = document.createElement('span');
        inicial.className = 'producto-miniatura-inicial';
        inicial.textContent = (String(producto.nombre || '?').trim().charAt(0) || '?').toUpperCase();
        marco.appendChild(inicial);

        if (!producto.imagen) {
            return marco;
        }

        const imagen = document.createElement('img');
        imagen.src = /^https?:\/\//i.test(producto.imagen)
            ? producto.imagen
            : BASE_URL + producto.imagen;
        imagen.alt = '';
        imagen.loading = 'lazy';
        imagen.decoding = 'async';

        imagen.addEventListener('load', () => {
            inicial.hidden = true;
            marco.classList.remove('producto-miniatura-vacia');
        });
        imagen.addEventListener('error', () => {
            imagen.remove();
        });

        marco.appendChild(imagen);
        return marco;
    }

    function celdaProducto(producto) {
        const celda = document.createElement('td');
        const envoltorio = document.createElement('div');
        envoltorio.className = 'producto-con-miniatura';
        envoltorio.appendChild(miniaturaProducto(producto));

        const nombre = document.createElement('span');
        nombre.className = 'producto-nombre';
        nombre.textContent = producto.nombre;
        envoltorio.appendChild(nombre);

        celda.appendChild(envoltorio);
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
                + 'Crea locales desde el panel del administrador para ver sus ventas.';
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
                statLocal(numero(local.stockBajo), 'Stock bajo',
                    numero(local.stockBajo) > 0),
                statLocal(dineroCorto(local.cajaFisica), 'Caja física'),
                statLocal(dineroCorto(local.cajaDigital), 'Caja digital'),
                statLocal(dineroCorto(local.ventasPeriodo), 'Ventas 30d')
            );

            const acciones = document.createElement('div');
            acciones.className = 'local-acciones';

            const boton = document.createElement('button');
            boton.type = 'button';
            boton.className = 'btn btn-primary btn-sm local-btn';
            boton.textContent = 'Ver inventario';
            boton.addEventListener('click', () => abrirLocal(local));

            const administrar = document.createElement('button');
            administrar.type = 'button';
            administrar.className = 'btn btn-secondary btn-sm local-btn';
            administrar.textContent = 'Administrar local';
            administrar.addEventListener('click', () => abrirAdminLocal({
                id: local.idEmpleado,
                nombre: local.nombre
            }));

            acciones.append(boton, administrar);
            tarjeta.append(cabecera, stats, acciones);
            grid.appendChild(tarjeta);
        });
    }

    function statLocal(valor, etiqueta, peligro = false) {
        const bloque = document.createElement('div');
        if (peligro) bloque.className = 'danger';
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

            const celdaLocal = document.createElement('td');
            const nombreLocal = document.createElement('span');
            nombreLocal.textContent = venta.local || '—';
            celdaLocal.appendChild(nombreLocal);

            if (venta.vendedor && venta.vendedor !== venta.local) {
                const vendedor = document.createElement('div');
                vendedor.className = 'code-cell';
                vendedor.textContent = 'Vendió: ' + venta.vendedor;
                celdaLocal.appendChild(vendedor);
            }
            fila.appendChild(celdaLocal);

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
       7c. Fiados
       --------------------------------------------------------- */
    const fiadosBusqueda = $('fiadosBusqueda');
    const fiadosEstadoFiltro = $('fiadosEstadoFiltro');
    const fiadosExcelBtn = $('fiadosExcelBtn');
    const fiadosOrden = $('fiadosOrden');
    const fiadoPagoModal = $('fiadoPagoModal');
    const fiadoPagoClose = $('fiadoPagoClose');
    const fiadoPagoCancelar = $('fiadoPagoCancelar');
    const fiadoPagoConfirmar = $('fiadoPagoConfirmar');
    const fiadoPagoMedio = $('fiadoPagoMedio');
    const fiadoPagoMonto = $('fiadoPagoMonto');
    const fiadoPagoResumen = $('fiadoPagoResumen');
    const fiadoPagoAyuda = $('fiadoPagoAyuda');
    const fiadoPagoMensaje = $('fiadoPagoMensaje');

    let fiadosBusquedaTexto = '';
    let fiadosOrdenActual = 'fecha-desc';
    let fiadoPagoActual = null;

    function mostrarMensajeFiadoEmpresa(texto, tipo = '') {
        mensajeConfig($('fiadoMensaje'), texto, tipo);
    }

    function mostrarMensajePagoFiadoEmpresa(texto, tipo = 'error') {
        mensajeConfig(fiadoPagoMensaje, texto, tipo);
    }

    function pintarOpcionesFiadosLocal() {
        const select = $('fiadosLocal');
        if (!select) return;

        const actual = select.value;
        select.innerHTML = '';
        select.appendChild(new Option('Todos los locales', ''));

        locales.forEach(local => {
            select.appendChild(new Option(local.nombre, local.idEmpleado));
        });

        select.value = locales.some(
            local => String(local.idEmpleado) === actual) ? actual : '';
        fiadosLocal = select.value;
    }

    async function cargarFiadosEmpresa() {
        if (!usuario) return;

        try {
            const params = new URLSearchParams();
            if (fiadosLocal) params.set('idEmpleado', fiadosLocal);
            const consulta = params.toString() ? '?' + params.toString() : '';

            const datos = await Api.json(
                `/api/fiados/${usuario.idUsuario}${consulta}`);

            fiadosResumenEmpresa = datos.resumen || {};
            fiadosEmpresa = datos.fiados || [];
            pintarFiadosEmpresa();
        } catch (error) {
            console.error('Error al cargar los créditos:', error);
            $('fiadosBody').innerHTML =
                '<tr><td colspan="9" class="empty-row">No se pudieron cargar los créditos.</td></tr>';
            mostrarMensajeFiadoEmpresa(
                error.message || 'No se pudieron cargar los créditos.', 'error');
        }
    }

    function compararFiadosEmpresa(a, b) {
        if (fiadosOrdenActual === 'saldo-desc') {
            return (numero(b.saldo)) - (numero(a.saldo));
        }

        if (fiadosOrdenActual === 'vence-asc') {
            const fa = a.fechaVencimiento
                ? new Date(a.fechaVencimiento).getTime()
                : Number.POSITIVE_INFINITY;
            const fb = b.fechaVencimiento
                ? new Date(b.fechaVencimiento).getTime()
                : Number.POSITIVE_INFINITY;

            if (fa !== fb) return fa - fb;
        }

        if (fiadosOrdenActual === 'deudor') {
            return String(a.deudorNombre || '')
                .localeCompare(String(b.deudorNombre || ''), 'es');
        }

        return new Date(b.fecha || 0).getTime() - new Date(a.fecha || 0).getTime();
    }

    function pintarFiadosEmpresa() {
        const resumen = fiadosResumenEmpresa || {};

        $('statFiadosPendientes').textContent =
            NUMERO.format(numero(resumen.pendientes));
        $('statFiadosMontoPendiente').textContent =
            dinero(resumen.montoPendiente);
        $('statFiadosPagados').textContent =
            NUMERO.format(numero(resumen.pagados));
        $('statFiadosMontoPagado').textContent =
            dinero(resumen.montoPagado);

        const consulta = normalizar(fiadosBusquedaTexto);

        const visibles = fiadosEmpresa.filter(fiado => {
            const estado = String(fiado.estado || '').toUpperCase();

            if (fiadosEstado && estado !== fiadosEstado) {
                return false;
            }

            if (!consulta) return true;

            return [fiado.deudorNombre, fiado.deudorDocumento,
                fiado.deudorTelefono, fiado.local, fiado.vendedor]
                .some(valor => normalizar(valor).includes(consulta));
        }).sort(compararFiadosEmpresa);

        const cuerpo = $('fiadosBody');
        cuerpo.innerHTML = '';

        if (!visibles.length) {
            const fila = document.createElement('tr');
            const celda = document.createElement('td');
            celda.colSpan = 9;
            celda.className = 'empty-row';
            celda.textContent = consulta
                ? 'No hay créditos que coincidan con la búsqueda.'
                : (fiadosEstado === 'PAGADO'
                    ? 'No hay créditos pagados todavía.'
                    : (fiadosEstado === 'PENDIENTE'
                        ? 'No hay créditos pendientes. ¡Todo al día!'
                        : 'Todavía no hay créditos registrados.'));
            fila.appendChild(celda);
            cuerpo.appendChild(fila);
        } else {
            visibles.forEach(fiado => {
                const fila = document.createElement('tr');
                const total = numero(fiado.monto);
                const pagado = numero(fiado.montoPagado);
                const saldo = fiado.saldo != null
                    ? numero(fiado.saldo)
                    : total - pagado;

                const celdaDeudor = document.createElement('td');
                const nombre = document.createElement('strong');
                nombre.textContent = fiado.deudorNombre || '—';
                celdaDeudor.appendChild(nombre);

                if (fiado.deudorDocumento) {
                    const documento = document.createElement('div');
                    documento.className = 'code-cell';
                    documento.textContent = 'Doc: ' + fiado.deudorDocumento;
                    celdaDeudor.appendChild(documento);
                }
                if (fiado.nota) {
                    const nota = document.createElement('div');
                    nota.className = 'code-cell';
                    nota.textContent = fiado.nota;
                    celdaDeudor.appendChild(nota);
                }
                fila.appendChild(celdaDeudor);

                fila.appendChild(celdaTexto(fiado.deudorTelefono || '—'));

                const celdaLocal = document.createElement('td');
                const local = document.createElement('span');
                local.textContent = fiado.local || '—';
                celdaLocal.appendChild(local);

                if (fiado.vendedor && fiado.vendedor !== fiado.local) {
                    const vendio = document.createElement('div');
                    vendio.className = 'code-cell';
                    vendio.textContent = 'Vendió: ' + fiado.vendedor;
                    celdaLocal.appendChild(vendio);
                }
                fila.appendChild(celdaLocal);

                fila.appendChild(celdaTexto(fecha(fiado.fecha)));
                fila.appendChild(celdaTexto(
                    fiado.fechaVencimiento ? fecha(fiado.fechaVencimiento) : '—'));

                const celdaMonto = document.createElement('td');
                celdaMonto.textContent = dinero(total);
                if (pagado > 0) {
                    const abonado = document.createElement('div');
                    abonado.className = 'code-cell';
                    abonado.textContent = 'Abonado: ' + dinero(pagado);
                    celdaMonto.appendChild(abonado);
                }
                fila.appendChild(celdaMonto);

                const celdaSaldo = document.createElement('td');
                celdaSaldo.textContent = dinero(saldo);
                if (saldo > 0) {
                    celdaSaldo.classList.add('texto-peligro');
                }
                fila.appendChild(celdaSaldo);

                const celdaEstado = document.createElement('td');
                const badge = document.createElement('span');
                const pagadoCompleto = String(fiado.estado || '').toUpperCase() === 'PAGADO'
                    || saldo <= 0;
                badge.className = 'badge-pago ' + (pagadoCompleto ? 'pagado' : 'fiado');
                badge.textContent = pagadoCompleto
                    ? 'Pagado'
                    : (pagado > 0 ? 'Abonando' : 'Pendiente');
                celdaEstado.appendChild(badge);

                if (pagadoCompleto && fiado.medioPago) {
                    const medio = document.createElement('div');
                    medio.className = 'code-cell';
                    medio.textContent = String(fiado.medioPago).toUpperCase() === 'FISICO'
                        ? 'Físico'
                        : 'Digital';
                    celdaEstado.appendChild(medio);
                }
                fila.appendChild(celdaEstado);

                const celdaAccion = document.createElement('td');
                if (!pagadoCompleto) {
                    const boton = document.createElement('button');
                    boton.type = 'button';
                    boton.className = 'btn btn-primary btn-sm';
                    boton.textContent = 'Cobrar';
                    boton.addEventListener('click', () => abrirFiadoPagoEmpresa(fiado));
                    celdaAccion.appendChild(boton);
                } else {
                    celdaAccion.textContent = '—';
                }
                fila.appendChild(celdaAccion);

                cuerpo.appendChild(fila);
            });
        }

        $('fiadosCount').textContent = NUMERO.format(visibles.length);
    }

    function abrirFiadoPagoEmpresa(fiado) {
        if (!fiadoPagoModal) return;

        fiadoPagoActual = fiado;

        const total = numero(fiado.monto);
        const pagado = numero(fiado.montoPagado);
        const saldo = fiado.saldo != null
            ? numero(fiado.saldo)
            : total - pagado;

        fiadoPagoResumen.textContent = `${fiado.deudorNombre || 'Sin nombre'} · `
            + `${fiado.local || 'Local'} · Total ${dinero(total)}`
            + ` · Abonado ${dinero(pagado)}`;

        fiadoPagoMonto.min = '0.01';
        fiadoPagoMonto.max = String(saldo);
        fiadoPagoMonto.step = '0.01';
        fiadoPagoMonto.value = saldo.toFixed(2);

        fiadoPagoAyuda.textContent =
            `Saldo pendiente: ${dinero(saldo)}. Puedes cobrar todo o un abono.`;

        fiadoPagoMedio.value = 'FISICO';
        mostrarMensajePagoFiadoEmpresa('');

        fiadoPagoModal.classList.add('show');
        fiadoPagoModal.setAttribute('aria-hidden', 'false');
        setTimeout(() => fiadoPagoMonto.focus(), 80);
    }

    function cerrarFiadoPagoEmpresa() {
        if (!fiadoPagoModal) return;

        fiadoPagoModal.classList.remove('show');
        fiadoPagoModal.setAttribute('aria-hidden', 'true');
        fiadoPagoActual = null;
    }

    async function confirmarFiadoPagoEmpresa() {
        if (!fiadoPagoActual) return;

        const saldo = fiadoPagoActual.saldo != null
            ? numero(fiadoPagoActual.saldo)
            : numero(fiadoPagoActual.monto) - numero(fiadoPagoActual.montoPagado);
        const monto = Number(fiadoPagoMonto.value);

        if (!Number.isFinite(monto) || monto <= 0) {
            mostrarMensajePagoFiadoEmpresa(
                'El monto debe ser mayor que cero.', 'error');
            fiadoPagoMonto.focus();
            return;
        }

        if (monto - saldo > 0.001) {
            mostrarMensajePagoFiadoEmpresa(
                `El monto supera el saldo pendiente (${dinero(saldo)}).`, 'error');
            fiadoPagoMonto.focus();
            return;
        }

        const texto = fiadoPagoConfirmar.textContent;
        fiadoPagoConfirmar.disabled = true;
        fiadoPagoConfirmar.textContent = 'Cobrando...';

        try {
            const datos = await Api.json(
                `/api/fiados/${fiadoPagoActual.idFiado}/pagar`,
                {
                    method: 'POST',
                    body: {
                        medioPago: fiadoPagoMedio.value,
                        monto
                    }
                }
            );

            mostrarMensajeFiadoEmpresa(
                `${datos.message || 'Cobro registrado'} · `
                + `${fiadoPagoMedio.value === 'FISICO' ? 'Físico' : 'Digital'} `
                + dinero(monto),
                'success');

            cerrarFiadoPagoEmpresa();
            await cargarFiadosEmpresa();

            // La caja del local cambió: se refrescan locales y tarjetas.
            await cargarLocales();
            pintarTablaLocales();
            pintarCardsLocales();
            pintarOpcionesFiadosLocal();

        } catch (error) {
            console.error('Error al cobrar el crédito:', error);
            mostrarMensajePagoFiadoEmpresa(
                error.message || 'No se pudo registrar el cobro.', 'error');
        } finally {
            fiadoPagoConfirmar.disabled = false;
            fiadoPagoConfirmar.textContent = texto;
        }
    }

    async function descargarFiadosPdfEmpresa() {
        if (!usuario) return;

        const boton = $('fiadosPdfBtn');
        const texto = boton.textContent;
        boton.disabled = true;
        boton.textContent = 'Generando...';

        try {
            const params = new URLSearchParams();
            if (fiadosEstado) params.set('estado', fiadosEstado);
            if (fiadosLocal) params.set('idEmpleado', fiadosLocal);
            const consulta = params.toString() ? '?' + params.toString() : '';

            const { blob, respuesta } = await Api.archivo(
                `/api/fiados/${usuario.idUsuario}/pdf${consulta}`);

            if (!blob.size) {
                throw new Error('El PDF llegó vacío');
            }

            const disposicion = respuesta.headers.get('Content-Disposition') || '';
            const coincidencia = disposicion.match(/filename="?([^";]+)"?/i);
            const archivo = coincidencia
                ? coincidencia[1]
                : `reporte-creditos-${fiadosEstado.toLowerCase() || 'todos'}.pdf`;

            const url = URL.createObjectURL(blob);
            const enlace = document.createElement('a');
            enlace.href = url;
            enlace.download = archivo;
            document.body.appendChild(enlace);
            enlace.click();
            enlace.remove();
            setTimeout(() => URL.revokeObjectURL(url), 5000);

            mostrarMensajeFiadoEmpresa(
                'Reporte de créditos descargado.', 'success');
        } catch (error) {
            console.error('Error al descargar el reporte de créditos:', error);
            mostrarMensajeFiadoEmpresa(
                error.message || 'No se pudo descargar el reporte.', 'error');
        } finally {
            boton.disabled = false;
            boton.textContent = texto;
        }
    }

    async function descargarExcelEmpresa(url, boton, nombreDefecto) {
        if (!boton) return;

        const texto = boton.textContent;
        boton.disabled = true;
        boton.textContent = 'Generando...';

        try {
            const { blob, respuesta } = await Api.archivo(url);

            if (!blob.size) {
                throw new Error('El Excel llegó vacío');
            }

            const disposicion = respuesta.headers.get('Content-Disposition') || '';
            const coincidencia = disposicion.match(/filename="?([^";]+)"?/i);
            const archivo = coincidencia ? coincidencia[1] : nombreDefecto;

            const enlace = document.createElement('a');
            const urlArchivo = URL.createObjectURL(blob);
            enlace.href = urlArchivo;
            enlace.download = archivo;
            document.body.appendChild(enlace);
            enlace.click();
            enlace.remove();
            setTimeout(() => URL.revokeObjectURL(urlArchivo), 5000);

        } finally {
            boton.disabled = false;
            boton.textContent = texto;
        }
    }

    async function descargarFiadosExcelEmpresa() {
        if (!usuario) return;

        try {
            const params = new URLSearchParams();
            if (fiadosEstado) params.set('estado', fiadosEstado);
            if (fiadosLocal) params.set('idEmpleado', fiadosLocal);

            await descargarExcelEmpresa(
                `/api/fiados/${usuario.idUsuario}/excel?${params.toString()}`,
                fiadosExcelBtn,
                `reporte-creditos-${fiadosEstado.toLowerCase() || 'todos'}.xlsx`);

            mostrarMensajeFiadoEmpresa(
                'Reporte de créditos en Excel descargado.', 'success');
        } catch (error) {
            console.error('Error al descargar créditos en Excel:', error);
            mostrarMensajeFiadoEmpresa(
                error.message || 'No se pudo descargar el Excel.', 'error');
        }
    }

    /* ---------------------------------------------------------
       7d. Cierres de caja
       --------------------------------------------------------- */
    const cierresBody = $('cierresBody');
    const cierresCount = $('cierresCount');
    const cierresMensaje = $('cierresMensaje');
    const cierresTotal = $('cierresTotal');
    const cierresFaltante = $('cierresFaltante');
    const cierresSobrante = $('cierresSobrante');
    const cierresDiferencia = $('cierresDiferencia');
    const cierresDiasSelect = $('cierresDias');
    const cierresLocalSelect = $('cierresLocal');
    const cierresPdfBtn = $('cierresPdfBtn');
    const cierresExcelBtn = $('cierresExcelBtn');

    function mostrarMensajeCierresEmpresa(texto, tipo = '') {
        mensajeConfig(cierresMensaje, texto, tipo);
    }

    function horaCorta(valor) {
        if (!valor) return '—';
        const fechaHora = new Date(valor);
        return Number.isNaN(fechaHora.getTime())
            ? '—'
            : fechaHora.toLocaleTimeString('es-CO', {
                hour: '2-digit',
                minute: '2-digit'
            });
    }

    function pintarOpcionesCierresLocal() {
        if (!cierresLocalSelect) return;

        const actual = cierresLocalSelect.value;
        cierresLocalSelect.innerHTML = '';
        cierresLocalSelect.appendChild(new Option('Todos los locales', ''));

        locales.forEach(local => {
            cierresLocalSelect.appendChild(
                new Option(local.nombre, local.idEmpleado));
        });

        cierresLocalSelect.value = locales.some(
            local => String(local.idEmpleado) === actual) ? actual : '';
        cierresLocal = cierresLocalSelect.value;
    }

    async function cargarCierresEmpresa() {
        if (!usuario) return;

        try {
            const params = new URLSearchParams();
            params.set('dias', cierresDias);
            if (cierresLocal) params.set('idEmpleado', cierresLocal);

            const datos = await Api.json(
                `/api/caja/${usuario.idUsuario}/cierres?${params.toString()}`);

            cierresEmpresa = datos.cierres || [];
            pintarCierresEmpresa();
        } catch (error) {
            console.error('Error al cargar los cierres:', error);
            cierresBody.innerHTML =
                '<tr><td colspan="11" class="empty-row">No se pudieron cargar los cierres.</td></tr>';
            mostrarMensajeCierresEmpresa(
                error.message || 'No se pudieron cargar los cierres.', 'error');
        }
    }

    function pintarCierresEmpresa() {
        let faltante = 0;
        let sobrante = 0;
        let neto = 0;

        cierresEmpresa.forEach(cierre => {
            const difFisico = numero(cierre.diferenciaFisico);
            const difDigital = numero(cierre.diferenciaDigital);

            if (difFisico < 0) faltante += Math.abs(difFisico);
            if (difFisico > 0) sobrante += difFisico;
            neto += difFisico + difDigital;
        });

        cierresTotal.textContent = NUMERO.format(cierresEmpresa.length);
        cierresFaltante.textContent = dinero(faltante);
        cierresSobrante.textContent = dinero(sobrante);
        cierresDiferencia.textContent = dinero(neto);
        cierresDiferencia.className = 'stat-value'
            + (neto < 0 ? ' danger' : '');

        cierresBody.innerHTML = '';

        if (!cierresEmpresa.length) {
            const fila = document.createElement('tr');
            const celda = document.createElement('td');
            celda.colSpan = 11;
            celda.className = 'empty-row';
            celda.textContent = 'No hay cierres de caja en este periodo.';
            fila.appendChild(celda);
            cierresBody.appendChild(fila);
        } else {
            cierresEmpresa.forEach(cierre => {
                const fila = document.createElement('tr');

                fila.appendChild(celdaTexto(fecha(cierre.fechaCierre)));
                fila.appendChild(celdaTexto(cierre.local || '—'));
                fila.appendChild(celdaTexto(horaCorta(cierre.fechaApertura)));
                fila.appendChild(celdaTexto(horaCorta(cierre.fechaCierre)));

                const celdas = [
                    cierre.esperadoFisico,
                    cierre.contadoFisico,
                    cierre.diferenciaFisico,
                    cierre.esperadoDigital,
                    cierre.contadoDigital,
                    cierre.diferenciaDigital
                ];

                celdas.forEach((valor, indice) => {
                    const celda = document.createElement('td');
                    celda.textContent = dinero(valor);

                    if (indice === 2 || indice === 5) {
                        const diferencia = numero(valor);
                        celda.className = diferencia < 0
                            ? 'texto-peligro'
                            : (diferencia > 0 ? 'texto-exito' : '');
                    }

                    fila.appendChild(celda);
                });

                fila.appendChild(celdaTexto(cierre.notas || '—'));
                cierresBody.appendChild(fila);
            });
        }

        cierresCount.textContent = NUMERO.format(cierresEmpresa.length);
    }

    async function descargarCierresPdfEmpresa() {
        if (!usuario) return;

        const texto = cierresPdfBtn.textContent;
        cierresPdfBtn.disabled = true;
        cierresPdfBtn.textContent = 'Generando...';

        try {
            const params = new URLSearchParams();
            params.set('dias', cierresDias);
            if (cierresLocal) params.set('idEmpleado', cierresLocal);

            const { blob, respuesta } = await Api.archivo(
                `/api/caja/${usuario.idUsuario}/cierres/pdf?${params.toString()}`);

            if (!blob.size) {
                throw new Error('El PDF llegó vacío');
            }

            const disposicion = respuesta.headers.get('Content-Disposition') || '';
            const coincidencia = disposicion.match(/filename="?([^";]+)"?/i);
            const archivo = coincidencia
                ? coincidencia[1]
                : `cierres-caja-${cierresDias}d.pdf`;

            const url = URL.createObjectURL(blob);
            const enlace = document.createElement('a');
            enlace.href = url;
            enlace.download = archivo;
            document.body.appendChild(enlace);
            enlace.click();
            enlace.remove();
            setTimeout(() => URL.revokeObjectURL(url), 5000);

            mostrarMensajeCierresEmpresa(
                'Reporte de cierres descargado.', 'success');
        } catch (error) {
            console.error('Error al descargar los cierres:', error);
            mostrarMensajeCierresEmpresa(
                error.message || 'No se pudo descargar el reporte.', 'error');
        } finally {
            cierresPdfBtn.disabled = false;
            cierresPdfBtn.textContent = texto;
        }
    }

    async function descargarCierresExcelEmpresa() {
        if (!usuario) return;

        try {
            const params = new URLSearchParams();
            params.set('dias', cierresDias);
            if (cierresLocal) params.set('idEmpleado', cierresLocal);

            await descargarExcelEmpresa(
                `/api/caja/${usuario.idUsuario}/cierres/excel?${params.toString()}`,
                cierresExcelBtn,
                `cierres-caja-${cierresDias}d.xlsx`);

            mostrarMensajeCierresEmpresa(
                'Reporte de cierres en Excel descargado.', 'success');
        } catch (error) {
            console.error('Error al descargar cierres en Excel:', error);
            mostrarMensajeCierresEmpresa(
                error.message || 'No se pudo descargar el Excel.', 'error');
        }
    }

    /* ---------------------------------------------------------
       8. Inventario del local (modal)
       --------------------------------------------------------- */
    async function abrirLocal(local) {
        localActual = local;
        inventarioLocal = [];
        busquedaInventario = '';
        ordenInventarioLocal = 'reciente';
        filtroStockLocal = 'todos';
        umbralLocal = 5;

        $('localModalTitle').textContent = local.nombre;
        $('localModalSubtitle').textContent =
            (local.correo || '') + ' · ' + (local.estado || 'Sin estado');
        $('localModalStats').innerHTML = '';
        $('localInvSearch').value = '';
        $('localInvOrden').value = 'reciente';
        $('localInvStock').value = 'todos';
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
        const bajo = numero(local.stockBajo);

        $('localModalStats').innerHTML =
            '<div class="local-modal-stat"><strong>' + NUMERO.format(numero(local.productos))
            + '</strong><span>Productos</span></div>'
            + '<div class="local-modal-stat"><strong>' + cantidad(local.stock)
            + '</strong><span>Stock total</span></div>'
            + '<div class="local-modal-stat' + (bajo > 0 ? ' danger' : '') + '"><strong>'
            + NUMERO.format(bajo)
            + '</strong><span>Stock bajo</span></div>'
            + '<div class="local-modal-stat"><strong>' + dinero(local.ventasPeriodo)
            + '</strong><span>Ventas 30 días</span></div>';
    }

    function pintarInventarioLocal() {
        const cuerpo = $('localInvBody');
        cuerpo.innerHTML = '';

        const busqueda = busquedaInventario.trim().toLowerCase();
        const productos = inventarioLocal.filter(producto => {
            if (busqueda) {
                const texto = [
                    producto.nombre,
                    producto.codigo,
                    producto.codigoBarras,
                    producto.categoria
                ].filter(Boolean).join(' ').toLowerCase();

                if (!texto.includes(busqueda)) {
                    return false;
                }
            }

            const stock = numero(producto.cantidad);

            if (filtroStockLocal === 'bajo') {
                return stock > 0 && stock <= umbralLocal;
            }
            if (filtroStockLocal === 'agotado') {
                return stock === 0;
            }
            if (filtroStockLocal === 'disponible') {
                return stock > 0;
            }

            return true;
        });

        if (ordenInventarioLocal === 'stock-desc') {
            productos.sort((a, b) => numero(b.cantidad) - numero(a.cantidad));
        } else if (ordenInventarioLocal === 'stock-asc') {
            productos.sort((a, b) => numero(a.cantidad) - numero(b.cantidad));
        } else if (ordenInventarioLocal === 'nombre') {
            productos.sort((a, b) =>
                String(a.nombre || '').localeCompare(String(b.nombre || ''), 'es'));
        }

        if (!productos.length) {
            const fila = document.createElement('tr');
            const celda = document.createElement('td');
            celda.colSpan = 6;
            celda.className = 'empty-row';
            const hayFiltros = Boolean(busqueda) || filtroStockLocal !== 'todos';
            celda.textContent = hayFiltros
                ? 'No hay productos que coincidan con la búsqueda o el filtro.'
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
            fila.appendChild(celdaProducto(producto));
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
            mensajeConfig(mensaje, 'Escribe un correo electrónico válido.', 'error');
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
            mensajeConfig(mensaje, 'La nueva contraseña debe tener al menos 8 caracteres, con una letra y un número.', 'error');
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
       9b. Equipo inicial: primer local y primer vendedor
       --------------------------------------------------------- */
    let equipoInicial = null;
    let accionEquipo = 'local';
    let localVendedor = null;
    let planesLocal = [];

    async function cargarEquipo() {
        try {
            const datos = await Api.json('/api/empresa/equipo');
            equipoInicial = datos.equipo || null;
        } catch (error) {
            console.error('No se pudo cargar el equipo inicial:', error);
            equipoInicial = null;
        }

        pintarEquipo();
    }

    function pintarEquipo() {
        const tarjeta = $('equipoInicial');
        const aviso = $('equipoAviso');

        if (!tarjeta) return;

        if (!equipoInicial) {
            tarjeta.hidden = true;
            if (aviso) aviso.hidden = true;
            return;
        }

        if (!equipoInicial.suscripcionVigente) {
            tarjeta.hidden = false;
            $('equipoPaso').textContent = 'Membresía';
            $('equipoTitulo').textContent = 'Activa tu membresía';
            $('equipoDescripcion').textContent =
                'Para crear tu local y tu vendedor necesitas una membresía vigente.';
            $('equipoBoton').textContent = 'Ir a Suscripción';
            accionEquipo = 'suscripcion';

        } else if (!equipoInicial.tieneLocal) {
            tarjeta.hidden = false;
            $('equipoPaso').textContent = 'Paso 1 de 2';
            $('equipoTitulo').textContent = 'Crea tu primer local';
            $('equipoDescripcion').textContent =
                'El local es el punto de venta: tendrá su propio inventario, su caja y sus ventas.';
            $('equipoBoton').textContent = 'Crear local';
            accionEquipo = 'local';

        } else if (!equipoInicial.tieneVendedor) {
            tarjeta.hidden = false;
            $('equipoPaso').textContent = 'Paso 2 de 2';
            $('equipoTitulo').textContent =
                'Crea el primer vendedor de ' + (equipoInicial.nombreLocal || 'tu local');
            $('equipoDescripcion').textContent =
                'El vendedor solo vende: usa el inventario y la caja de ese local.';
            $('equipoBoton').textContent = 'Crear vendedor';
            accionEquipo = 'vendedor';

        } else {
            tarjeta.hidden = true;
        }

        // Contador y botones de locales (los adicionales se compran).
        const contador = $('localesContador');
        if (contador) {
            contador.textContent = equipoInicial.localesUsados + ' de '
                + equipoInicial.localesPermitidos
            + (equipoInicial.localesPermitidos === 1 ? ' local' : ' locales');
        }

        const crearLocal = $('crearLocalBtn');
        if (crearLocal) {
            crearLocal.disabled = !equipoInicial.puedeCrearLocal;
            crearLocal.title = equipoInicial.puedeCrearLocal
                ? 'Crear un local con un cupo disponible'
                : 'No te quedan cupos: compra un local adicional';
        }

        const comprarLocal = $('comprarLocalBtn');
        if (comprarLocal) {
            comprarLocal.disabled = !equipoInicial.suscripcionVigente;
        }

        // El aviso del dashboard solo aparece mientras falte el local.
        if (aviso) {
            aviso.hidden = !(equipoInicial.suscripcionVigente
                && !equipoInicial.tieneLocal);
        }
    }

    function ejecutarAccionEquipo() {
        if (accionEquipo === 'suscripcion') {
            mostrarSeccion('suscripcion');
        } else if (accionEquipo === 'vendedor') {
            abrirVendedorEquipo();
        } else {
            abrirLocalEquipo();
        }
    }

    function abrirModalEquipo(id) {
        const modal = $(id);
        if (modal) modal.classList.add('show');
    }

    function cerrarModalEquipo(id) {
        const modal = $(id);
        if (modal) modal.classList.remove('show');
    }

    function abrirLocalEquipo() {
        $('localEquipoForm').reset();
        mensajeConfig($('localEquipoMensaje'), '');
        abrirModalEquipo('localEquipoModal');
        $('localNombre').focus();
    }

    function abrirVendedorEquipo(local) {

        localVendedor = local || (equipoInicial && equipoInicial.idLocal
            ? { id: equipoInicial.idLocal, nombre: equipoInicial.nombreLocal }
            : null);

        if (!localVendedor) {
            mostrarToast('Primero crea un local para añadirle vendedores.', 'error');
            return;
        }

        $('vendedorEquipoForm').reset();
        mensajeConfig($('vendedorEquipoMensaje'), '');

        const ayuda = $('vendedorEquipoAyuda');
        if (ayuda) {
            ayuda.textContent = 'Trabajará en ' + (localVendedor.nombre || 'tu local')
                + ': usará su inventario y su caja.';
        }

        abrirModalEquipo('vendedorEquipoModal');
        $('vendedorNombre').focus();
    }

    async function guardarLocalEquipo(evento) {
        evento.preventDefault();

        const mensaje = $('localEquipoMensaje');
        const cuerpo = {
            nombre: $('localNombre').value.trim(),
            correo: $('localCorreo').value.trim(),
            telefono: $('localTelefono').value.trim(),
            contrasena: $('localContrasena').value
        };

        if (cuerpo.nombre.length < 3) {
            mensajeConfig(mensaje, 'Escribe el nombre del local.', 'error');
            return;
        }

        if (!cuerpo.correo) {
            mensajeConfig(mensaje, 'Escribe el correo del local.', 'error');
            return;
        }

        if (!contrasenaValida(cuerpo.contrasena)) {
            mensajeConfig(mensaje, 'La contraseña debe tener al menos 8 caracteres, con una letra y un número.', 'error');
            return;
        }

        const boton = $('localEquipoGuardar');
        boton.disabled = true;
        boton.textContent = 'Creando...';
        mensajeConfig(mensaje, '');

        try {
            const datos = await Api.json('/api/empresa/equipo/local',
                { method: 'POST', body: cuerpo });

            mostrarToast(datos.message || 'Local creado', 'success');
            cerrarModalEquipo('localEquipoModal');

            await cargarEquipo();
            await cargarLocales();
            pintarResumen();
            pintarTablaLocales();
            pintarCardsLocales();

        } catch (error) {
            mensajeConfig(mensaje, error.message, 'error');
        } finally {
            boton.disabled = false;
            boton.textContent = 'Crear local';
        }
    }

    async function guardarVendedorEquipo(evento) {
        evento.preventDefault();

        if (!localVendedor) {
            return;
        }

        const mensaje = $('vendedorEquipoMensaje');
        const cuerpo = {
            nombre: $('vendedorNombre').value.trim(),
            correo: $('vendedorCorreo').value.trim(),
            telefono: $('vendedorTelefono').value.trim(),
            contrasena: $('vendedorContrasena').value
        };

        if (cuerpo.nombre.length < 3) {
            mensajeConfig(mensaje, 'Escribe el nombre del vendedor.', 'error');
            return;
        }

        if (!cuerpo.correo) {
            mensajeConfig(mensaje, 'Escribe el correo del vendedor.', 'error');
            return;
        }

        if (!contrasenaValida(cuerpo.contrasena)) {
            mensajeConfig(mensaje, 'La contraseña debe tener al menos 8 caracteres, con una letra y un número.', 'error');
            return;
        }

        const boton = $('vendedorEquipoGuardar');
        boton.disabled = true;
        boton.textContent = 'Creando...';
        mensajeConfig(mensaje, '');

        try {
            const datos = await Api.json(
                '/api/empresa/equipo/locales/' + localVendedor.id + '/vendedor',
                { method: 'POST', body: cuerpo });

            mostrarToast(datos.message || 'Vendedor creado', 'success');
            cerrarModalEquipo('vendedorEquipoModal');

            await cargarEquipo();
            await cargarLocales();
            pintarResumen();
            pintarTablaLocales();
            pintarCardsLocales();

            // Si venía de "Administrar local", se vuelve a abrir para ver la
            // lista actualizada con el vendedor nuevo.
            if (localVendedor) {
                await abrirAdminLocal(localVendedor);
            }

        } catch (error) {
            mensajeConfig(mensaje, error.message, 'error');
        } finally {
            boton.disabled = false;
            boton.textContent = 'Crear vendedor';
        }
    }

    /* ---------------------------------------------------------
       9b-2. Administrar local: ver sus vendedores
       --------------------------------------------------------- */
    let localAdmin = null;

    async function abrirAdminLocal(local) {

        localAdmin = local || null;

        if (!localAdmin) return;

        const modal = $('localAdminModal');

        if (!modal) {
            console.error('Falta el modal localAdminModal en el HTML');
            mostrarToast('Recarga la página (Ctrl + F5) para ver los vendedores.', 'error');
            return;
        }

        $('localAdminTitulo').textContent = 'Local: ' + (localAdmin.nombre || '');
        $('localAdminAyuda').textContent =
            'Estos vendedores entran con este local: venden el mismo inventario y '
            + 'comparten la misma caja.';
        $('localAdminVendedores').innerHTML = '<p class="empty-row">Cargando vendedores...</p>';
        mensajeConfig($('localAdminMensaje'), '');

        abrirModalEquipo('localAdminModal');
        await cargarVendedoresLocal();
    }

    async function cargarVendedoresLocal() {

        if (!localAdmin) return;

        const contenedor = $('localAdminVendedores');
        if (!contenedor) return;

        try {
            const datos = await Api.json('/api/empresa/equipo/locales/'
                + localAdmin.id + '/vendedores');

            pintarVendedoresLocal(datos.vendedores || []);

        } catch (error) {
            contenedor.innerHTML = '';
            contenedor.appendChild(crearNodo('p', 'empty-row',
                error.message || 'No se pudieron cargar los vendedores.'));
        }
    }

    function pintarVendedoresLocal(vendedores) {

        const contenedor = $('localAdminVendedores');
        if (!contenedor) return;

        contenedor.innerHTML = '';

        if (!vendedores.length) {
            contenedor.appendChild(crearNodo('p', 'empty-row',
                'Este local todavía no tiene vendedores. Usa "Añadir vendedor".'));
            return;
        }

        vendedores.forEach(vendedor => {
            const fila = crearNodo('div', 'vendedor-item');

            const datos = crearNodo('div', 'vendedor-datos');
            datos.appendChild(crearNodo('strong', null, vendedor.nombre || 'Sin nombre'));
            datos.appendChild(crearNodo('span', null, vendedor.correo || ''));

            const acciones = crearNodo('div', 'vendedor-acciones');
            acciones.appendChild(crearNodo('span', 'vendedor-rol', vendedor.rol || 'Vendedor'));

            const quitar = crearNodo('button', 'btn btn-peligro btn-small', 'Desactivar');
            quitar.type = 'button';
            quitar.title = 'Desactiva el acceso sin borrar la cuenta';
            quitar.addEventListener('click', () => quitarVendedor(vendedor));
            acciones.appendChild(quitar);

            fila.append(datos, acciones);
            contenedor.appendChild(fila);
        });
    }

    async function quitarVendedor(vendedor) {

        if (!localAdmin) return;

        const confirmado = confirm(
            '¿Desactivar a "' + (vendedor.nombre || 'este vendedor') + '"?\n\n'
            + 'No se borra la cuenta: deja de tener acceso y no aparece más en '
            + 'la lista. Sus ventas y créditos se conservan.');

        if (!confirmado) return;

        const mensaje = $('localAdminMensaje');

        try {
            const datos = await Api.json('/api/empresa/equipo/locales/'
                + localAdmin.id + '/vendedores/' + vendedor.idUsuario,
                { method: 'DELETE' });

            mostrarToast(datos.message || 'Vendedor desactivado', 'success');

            await cargarVendedoresLocal();
            await cargarEquipo();
            await cargarLocales();
            pintarResumen();
            pintarCardsLocales();

        } catch (error) {
            mensajeConfig(mensaje, error.message, 'error');
        }
    }

    function abrirVendedorDesdeAdmin() {

        if (!localAdmin) return;

        const destino = { id: localAdmin.id, nombre: localAdmin.nombre };

        cerrarModalEquipo('localAdminModal');
        abrirVendedorEquipo(destino);
    }

    /* ---------------------------------------------------------
       9c. Comprar locales adicionales
       --------------------------------------------------------- */
    async function abrirCompraLocal() {

        const grid = $('compraLocalPlanes');
        if (grid) {
            grid.innerHTML = '<p class="empty-row">Cargando paquetes...</p>';
        }

        mensajeConfig($('compraLocalMensaje'), '');
        abrirModalEquipo('compraLocalModal');

        try {
            const datos = await Api.json('/api/pagos/planes-local');
            planesLocal = datos.planes || [];
            pintarPlanesLocal(datos.habilitado !== false);

        } catch (error) {
            console.error('No se pudieron cargar los paquetes de locales:', error);
            if (grid) {
                grid.innerHTML = '<p class="empty-row">No se pudieron cargar los paquetes.</p>';
            }
        }
    }

    function pintarPlanesLocal(habilitado) {

        const grid = $('compraLocalPlanes');
        if (!grid) return;

        grid.innerHTML = '';

        if (!planesLocal.length) {
            grid.innerHTML = '<p class="empty-row">No hay paquetes de locales disponibles.</p>';
            return;
        }

        planesLocal.forEach(plan => {
            const tarjeta = crearNodo('article',
                'compra-plan' + (plan.etiqueta ? ' destacado' : ''));

            // La etiqueta es un distintivo; la cantidad de locales va aparte
            // para que siempre se vea cuántos suma el paquete.
            if (plan.etiqueta) {
                tarjeta.appendChild(crearNodo('span', 'compra-plan-etiqueta',
                    plan.etiqueta));
            }

            tarjeta.appendChild(crearNodo('h4', 'compra-plan-titulo',
                plan.locales === 1 ? '1 local' : plan.locales + ' locales'));

            tarjeta.appendChild(crearNodo('small', 'compra-plan-periodo',
                plan.dias === 30 ? 'Mensual (30 días)' : 'Por ' + plan.dias + ' días'));

            tarjeta.appendChild(crearNodo('div', 'compra-plan-precio',
                MONEDA.format(numero(plan.precio))));

            tarjeta.appendChild(crearNodo('small', 'compra-plan-detalle',
                MONEDA.format(numero(plan.precioLocal)) + ' por local'));

            const boton = crearNodo('button', 'btn btn-primary', 'Comprar');
            boton.type = 'button';
            boton.disabled = !habilitado;
            boton.addEventListener('click', () => comprarLocal(plan, boton));

            tarjeta.appendChild(boton);
            grid.appendChild(tarjeta);
        });

        if (!habilitado) {
            mensajeConfig($('compraLocalMensaje'),
                'El pago en línea no está habilitado. Escríbenos por WhatsApp.', 'error');
        }
    }

    async function comprarLocal(plan, boton) {

        const textoOriginal = boton.textContent;
        boton.disabled = true;
        boton.textContent = 'Abriendo Wompi...';
        mensajeConfig($('compraLocalMensaje'), '');

        try {
            const datos = await Api.json('/api/pagos/orden', {
                method: 'POST',
                body: { idPlan: plan.idPlanLocal, tipo: 'LOCALES' }
            });

            const orden = datos.orden;

            if (!orden || !orden.urlCheckout) {
                throw new Error('No se pudo iniciar el pago.');
            }

            try {
                sessionStorage.setItem(PAGO_PENDIENTE, orden.referencia);
            } catch (error) {
                // Sin sessionStorage el retorno se resuelve con el historial.
            }

            window.location.href = orden.urlCheckout;

        } catch (error) {
            mensajeConfig($('compraLocalMensaje'), error.message, 'error');
            boton.disabled = false;
            boton.textContent = textoOriginal;
        }
    }

    /* ---------------------------------------------------------
       10. Suscripción y pagos con Wompi
       --------------------------------------------------------- */
    const PAGO_PENDIENTE = 'invenplay_pago_pendiente';

    function crearNodo(etiqueta, clase, texto) {
        const nodo = document.createElement(etiqueta);
        if (clase) nodo.className = clase;
        if (texto !== undefined && texto !== null) nodo.textContent = texto;
        return nodo;
    }

    /** Misma regla que el servidor: 8+, con al menos una letra y un número. */
    function contrasenaValida(valor) {
        return typeof valor === 'string'
            && valor.length >= 8
            && valor.length <= 72
            && /[A-Za-z]/.test(valor)
            && /[0-9]/.test(valor)
            && !/\s/.test(valor);
    }

    function pintarResumenSuscripcion() {
        const estado = $('planEstado');
        if (!estado) return;

        const vence = $('planVence');
        const restantesEl = $('planRestantes');
        const badge = $('planBadge');

        const fin = usuario && usuario.fechaExpiracion
            ? new Date(usuario.fechaExpiracion).getTime()
            : NaN;
        const sinFecha = Number.isNaN(fin);
        const vencida = !sinFecha && fin <= Date.now();
        const restantes = sinFecha
            ? null
            : Math.ceil((fin - Date.now()) / 86400000);

        estado.textContent = vencida
            ? 'Vencida'
            : (sinFecha ? 'Sin fecha de vencimiento' : 'Activa');

        if (vence) {
            vence.textContent = sinFecha ? 'Sin fecha' : fecha(usuario.fechaExpiracion);
        }

        if (restantesEl) {
            restantesEl.textContent = restantes === null
                ? '—'
                : String(Math.max(0, restantes));
        }

        if (badge) {
            badge.textContent = vencida ? 'Vencida' : 'Activa';
            badge.className = 'estado-suscripcion ' + (vencida ? 'vencida' : 'activa');
        }
    }

    function mostrarMensajePago(texto, tipo = '') {
        const elemento = $('pagoMensaje');
        if (!elemento) return;
        elemento.textContent = texto || '';
        elemento.className = 'config-message' + (tipo ? ' ' + tipo : '');
    }

    async function cargarSuscripcion() {
        pintarResumenSuscripcion();

        try {
            const datos = await Api.json('/api/pagos/planes');
            pagosHabilitados = datos.habilitado !== false;
            planesSuscripcion = datos.planes || [];
            pintarPlanes();
        } catch (error) {
            console.error('No se pudieron cargar los planes:', error);
            planesSuscripcion = [];
            pintarPlanes();
            mostrarMensajePago('No se pudieron cargar los planes de pago.', 'error');
        }

        try {
            const datos = await Api.json('/api/pagos/historial');
            pintarPagos(datos.pagos || []);
        } catch (error) {
            console.error('No se pudo cargar el historial de pagos:', error);
            pintarPagos([]);
        }
    }

    function pintarPlanes() {
        const contenedor = $('planesGrid');
        if (!contenedor) return;

        contenedor.innerHTML = '';

        if (!planesSuscripcion.length) {
            contenedor.appendChild(crearNodo('p', 'empty-row',
                'No hay planes disponibles. Escríbenos por WhatsApp.'));
            return;
        }

        planesSuscripcion.forEach(plan => {
            const tarjeta = crearNodo('article',
                'plan-card'
                + (plan.etiqueta ? ' destacado' : '')
                + (plan.promocion ? ' es-promo' : ''));

            if (plan.promocion) {
                tarjeta.appendChild(crearNodo('span', 'plan-promo-badge',
                    'En promoción'));
            }

            if (plan.etiqueta) {
                tarjeta.appendChild(crearNodo('span', 'plan-etiqueta', plan.etiqueta));
            }

            tarjeta.appendChild(crearNodo('h4', 'plan-titulo',
                plan.descripcion || (plan.dias + ' días')));

            tarjeta.appendChild(crearNodo('div', 'plan-precio',
                MONEDA.format(numero(plan.precio))));

            tarjeta.appendChild(crearNodo('div', 'plan-dia',
                MONEDA.format(numero(plan.precioDia)) + ' por día'));

            if (numero(plan.ivaPorcentaje) > 0) {
                tarjeta.appendChild(crearNodo('small', 'plan-iva',
                    'IVA incluido (' + numero(plan.ivaPorcentaje) + '%)'));
            }

            const boton = crearNodo('button', 'btn btn-primary plan-btn',
                'Pagar ' + MONEDA.format(numero(plan.precio)));
            boton.type = 'button';
            boton.disabled = !pagosHabilitados;
            boton.addEventListener('click', () => comprarPlan(plan, boton));
            tarjeta.appendChild(boton);

            contenedor.appendChild(tarjeta);
        });

        if (!pagosHabilitados) {
            mostrarMensajePago('El pago en línea todavía no está habilitado. '
                + 'Escríbenos por WhatsApp para renovar mientras lo activamos.', 'error');
        }
    }

    async function comprarPlan(plan, boton) {
        if (pagoEnCurso) return;

        pagoEnCurso = true;
        const textoOriginal = boton.textContent;
        boton.disabled = true;
        boton.textContent = 'Abriendo Wompi...';
        mostrarMensajePago('');

        try {
            const datos = await Api.json('/api/pagos/orden', {
                method: 'POST',
                body: { idPlan: plan.idPlan }
            });

            const orden = datos.orden;

            if (!orden || !orden.urlCheckout) {
                throw new Error('No se pudo iniciar el pago.');
            }

            try {
                sessionStorage.setItem(PAGO_PENDIENTE, orden.referencia);
            } catch (error) {
                // Sin sessionStorage el retorno se resuelve con el historial.
            }

            window.location.href = orden.urlCheckout;

        } catch (error) {
            mostrarMensajePago(error.message || 'No se pudo iniciar el pago.', 'error');
            boton.disabled = false;
            boton.textContent = textoOriginal;
            pagoEnCurso = false;
        }
    }

    function pintarPagos(pagos) {
        const cuerpo = $('pagosBody');
        if (!cuerpo) return;

        cuerpo.innerHTML = '';

        if (!pagos.length) {
            const fila = crearNodo('tr');
            const celda = crearNodo('td', 'empty-row', 'Sin pagos registrados.');
            celda.colSpan = 6;
            fila.appendChild(celda);
            cuerpo.appendChild(fila);
            return;
        }

        const ESTADOS = {
            PENDIENTE: 'Pendiente',
            APROBADO: 'Aprobado',
            RECHAZADO: 'Rechazado',
            ANULADO: 'Anulado',
            ERROR: 'Error'
        };

        const MEDIOS = {
            PSE: 'PSE',
            CARD: 'Tarjeta',
            NEQUI: 'Nequi',
            BANCOLOMBIA_TRANSFER: 'Bancolombia',
            BANCOLOMBIA_QR: 'QR Bancolombia',
            BANCOLOMBIA_COLLECT: 'Corresponsal',
            DAVIPLATA: 'Daviplata'
        };

        pagos.forEach(pago => {
            const fila = crearNodo('tr');

            fila.appendChild(celdaTexto(pago.fechaCreacion
                ? fechaHora(pago.fechaCreacion)
                : '—'));
            fila.appendChild(celdaTexto(pago.referencia || '—'));
            fila.appendChild(celdaTexto(String(pago.dias || 0)));
            fila.appendChild(celdaTexto(MONEDA.format(numero(pago.valor))));

            const medio = crearNodo('td');
            medio.appendChild(crearNodo('span', 'badge-pago',
                MEDIOS[pago.metodoPago] || pago.metodoPago || '—'));
            fila.appendChild(medio);

            const estado = crearNodo('td');
            estado.appendChild(crearNodo('span',
                'estado-pago ' + String(pago.estado || '').toLowerCase(),
                ESTADOS[pago.estado] || pago.estado || '—'));
            fila.appendChild(estado);

            cuerpo.appendChild(fila);
        });
    }

    /**
     * Wompi vuelve a la URL de retorno con ?id=<transacción>. La referencia
     * se guardó antes de salir, así que se recupera de ahí.
     */
    function referenciaPagoPendiente() {
        const params = new URLSearchParams(window.location.search || '');
        let referencia = params.get('pago') || '';
        const id = params.get('id') || '';

        if (!referencia) {
            try {
                referencia = sessionStorage.getItem(PAGO_PENDIENTE) || '';
            } catch (error) {
                referencia = '';
            }
        }

        // Si la pasarela pega el id detrás del redirect-url, la referencia
        // puede venir con basura al final.
        referencia = referencia.split('?')[0].split('&')[0].trim();

        return { referencia, id };
    }

    function limpiarUrlPago() {
        try {
            history.replaceState({ invenplay: 'privada' }, '', window.location.pathname);
        } catch (error) {
            // Sin historial disponible la URL queda con ?id= y no pasa nada.
        }
    }

    async function refrescarSesion() {
        try {
            const datos = await Api.sesion();
            usuario = datos.usuario || usuario;
            aplicarSesion();
        } catch (error) {
            console.warn('No se pudo refrescar la sesión:', error);
        }
    }

    /**
     * Al volver de Wompi se consulta el estado de la orden hasta que la
     * pasarela confirme. El evento del webhook puede tardar unos segundos.
     */
    async function revisarRetornoPago() {
        const { referencia, id } = referenciaPagoPendiente();
        if (!referencia) return;

        mostrarSeccion('suscripcion');
        mostrarMensajePago('Confirmando el pago con Wompi...');

        for (let intento = 0; intento < 20; intento++) {
            try {
                const consulta = '/api/pagos/estado/' + encodeURIComponent(referencia)
                    + (id ? '?id=' + encodeURIComponent(id) : '');

                const datos = await Api.json(consulta);
                const pago = datos.pago || {};

                if (pago.aprobado) {
                    try {
                        sessionStorage.removeItem(PAGO_PENDIENTE);
                    } catch (error) {
                        // Sin sessionStorage no hay nada que limpiar.
                    }

                    limpiarUrlPago();
                    mostrarMensajePago(pago.mensaje
                        || 'Pago aprobado. Los días se sumaron a tu suscripción.', 'success');
                    mostrarToast('¡Pago aprobado! Ya tienes más días de suscripción.', 'success');

                    await refrescarSesion();
                    await cargarSuscripcion();
                    // Un pago puede ser de días o de locales: se refresca
                    // todo para que el panel muestre lo que se compró.
                    await cargarEquipo();
                    await cargarLocales();
                    pintarResumen();
                    pintarCardsLocales();
                    return;
                }

                if (['RECHAZADO', 'ANULADO', 'ERROR'].includes(pago.estado)) {
                    try {
                        sessionStorage.removeItem(PAGO_PENDIENTE);
                    } catch (error) {
                        // Sin sessionStorage no hay nada que limpiar.
                    }

                    mostrarMensajePago(pago.mensaje || 'El pago no se completó.', 'error');
                    await cargarSuscripcion();
                    return;
                }

            } catch (error) {
                if (error.status === 404) {
                    return;
                }
                console.warn('No se pudo consultar el pago:', error);
            }

            await new Promise(resolver => setTimeout(resolver, 3000));
        }

        mostrarMensajePago('El pago sigue en proceso. Si ya te debitaron, '
            + 'escríbenos por WhatsApp y lo aplicamos.', 'error');
    }

    /* ---------------------------------------------------------
       11. Arranque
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

        await cargarEquipo();

        await Promise.allSettled([cargarLocales(), cargarVentas()]);

        pintarOpcionesVentasLocal();
        pintarOpcionesFiadosLocal();
        pintarOpcionesCierresLocal();
        await cargarVentasEmpresa();

        pintarResumen();
        pintarTablaLocales();
        pintarCardsLocales();
        pintarGrafico();
        pintarVentas();

        // Mantiene el contador de la suscripción al día.
        setInterval(actualizarSuscripcion, 30000);

        // Si el usuario viene de pagar en Wompi, confirma la orden.
        revisarRetornoPago();
    }

    document.addEventListener('DOMContentLoaded', iniciar);
})();
