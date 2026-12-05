/* =============================================================
   InvenPlay - Dashboard
   Lógica del panel principal (Dashboar-inicio.html)
   ============================================================= */

/* -------------------------------------------------------------
   1. FECHA ACTUAL
   Muestra la fecha del día en el encabezado (#currentDate),
   con el formato: "Lunes, 26 de octubre de 2026".
   ------------------------------------------------------------- */
function updateDate() {
    const now = new Date();
    const options = { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' };
    const formatted = now.toLocaleDateString('es-CO', options);

    // Capitaliza la primera letra del día de la semana
    document.getElementById('currentDate').textContent =
        formatted.charAt(0).toUpperCase() + formatted.slice(1);
}

// Ejecuta la fecha al cargar la página
updateDate();

/* -------------------------------------------------------------
   2. MODAL DE CONFIGURACIÓN
   Abre y cierra el modal, guarda el perfil, cambia la contraseña
   y aplica los temas de color guardados en cookies.
   ------------------------------------------------------------- */
const configModal = document.getElementById('configModal');
const openConfigBtns = [
    document.getElementById('openConfig'),   // Enlace del sidebar
    document.getElementById('openConfig2')   // Perfil de usuario del header
];
const closeModalBtn = document.getElementById('closeModal');
const cancelConfigBtn = document.getElementById('cancelConfig');

const editarPerfilBtn = document.getElementById('editarPerfilBtn');
const perfilForm = document.getElementById('perfilForm');
const perfilNombre = document.getElementById('perfilNombre');
const perfilCorreo = document.getElementById('perfilCorreo');
const guardarPerfilBtn = document.getElementById('guardarPerfilBtn');
const perfilEstado = document.getElementById('perfilEstado');

const cambiarContrasenaBtn = document.getElementById('cambiarContrasenaBtn');
const contrasenaForm = document.getElementById('contrasenaForm');
const contrasenaActual = document.getElementById('contrasenaActual');
const contrasenaNueva = document.getElementById('contrasenaNueva');
const contrasenaConfirmar = document.getElementById('contrasenaConfirmar');
const guardarContrasenaBtn = document.getElementById('guardarContrasenaBtn');
const contrasenaEstado = document.getElementById('contrasenaEstado');

const themeGrid = document.getElementById('themeGrid');
const temaEstado = document.getElementById('temaEstado');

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

// El reporte visible se guarda para volver a pintarlo al cambiar el tema
let reporteActual = null;

function leerCookie(nombre) {
    const coincidencia = document.cookie.match(
        new RegExp('(?:^|;\\s*)' + nombre + '=([^;]+)')
    );
    return coincidencia ? decodeURIComponent(coincidencia[1]) : '';
}

function guardarCookie(nombre, valor, dias = 365) {
    document.cookie = `${nombre}=${encodeURIComponent(valor)}; `
        + `Max-Age=${dias * 24 * 60 * 60}; Path=/; SameSite=Lax`;
}

function temaGuardado() {
    const tema = leerCookie(TEMA_COOKIE);
    return TEMAS_DISPONIBLES.includes(tema) ? tema : 'clasico';
}

function marcarTemaActivo(tema) {
    if (!themeGrid) return;

    themeGrid.querySelectorAll('.theme-card').forEach(tarjeta => {
        const activa = tarjeta.dataset.theme === tema;
        tarjeta.classList.toggle('active', activa);
        tarjeta.setAttribute('aria-pressed', activa ? 'true' : 'false');
    });
}

function aplicarTema(tema, persistir = true) {
    const elegido = TEMAS_DISPONIBLES.includes(tema) ? tema : 'clasico';

    document.documentElement.setAttribute('data-theme', elegido);
    if (persistir) guardarCookie(TEMA_COOKIE, elegido);

    marcarTemaActivo(elegido);
}

function mostrarMensajeConfig(elemento, mensaje, tipo = '') {
    if (!elemento) return;

    elemento.textContent = mensaje || '';
    elemento.classList.remove('success', 'error');
    if (tipo) elemento.classList.add(tipo);
}

function pintarPerfilUsuario(nombre, email) {
    const displayName = getDisplayName(nombre, email);

    document.getElementById('userName').textContent = displayName;
    document.getElementById('userAvatar').textContent = getInitials(displayName, email);
    document.getElementById('welcomeTitle').textContent = `¡Bienvenido, ${displayName}!`;
    document.getElementById('profileDesc').textContent = `${displayName} · ${email}`;
}

function cerrarFormularioConfig(formulario) {
    if (!formulario) return;

    formulario.classList.remove('show');
    formulario.reset();
}

function resetFormulariosConfig() {
    cerrarFormularioConfig(perfilForm);
    cerrarFormularioConfig(contrasenaForm);
    mostrarMensajeConfig(perfilEstado, '');
    mostrarMensajeConfig(contrasenaEstado, '');
    mostrarMensajeConfig(temaEstado, '');
    marcarTemaActivo(temaGuardado());
}

// Abre el modal agregando la clase "show"
function openModal() {
    configModal.classList.add('show');
}

// Cierra el modal quitando la clase "show"
function closeModal() {
    configModal.classList.remove('show');
    resetFormulariosConfig();
}

// Abre el modal desde cualquiera de los dos botones disponibles
openConfigBtns.forEach(btn => {
    btn.addEventListener('click', (e) => {
        e.preventDefault();
        openModal();
    });
});

// Cierra con la "X" del modal y con el botón "Cerrar"
closeModalBtn.addEventListener('click', closeModal);
cancelConfigBtn.addEventListener('click', closeModal);

// Cierra al hacer clic fuera del contenido del modal (en el fondo)
configModal.addEventListener('click', (e) => {
    if (e.target === configModal) closeModal();
});

// -------------------------------------------------------------
// Perfil: nombre y correo
// -------------------------------------------------------------
editarPerfilBtn.addEventListener('click', () => {
    cerrarFormularioConfig(contrasenaForm);
    mostrarMensajeConfig(contrasenaEstado, '');
    mostrarMensajeConfig(perfilEstado, '');

    perfilNombre.value = nombreActual || '';
    perfilCorreo.value = correoActual || '';
    perfilForm.classList.add('show');
    perfilNombre.focus();
});

perfilForm.addEventListener('submit', async (e) => {
    e.preventDefault();

    const nombre = perfilNombre.value.trim();
    const correo = perfilCorreo.value.trim();

    if (!idUsuarioActual) {
        mostrarMensajeConfig(perfilEstado, 'Inicia sesión para editar tu perfil.', 'error');
        return;
    }
    if (!nombre) {
        mostrarMensajeConfig(perfilEstado, 'El nombre no puede estar vacío.', 'error');
        return;
    }
    if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(correo)) {
        mostrarMensajeConfig(perfilEstado, 'Escribe un correo electrónico válido.', 'error');
        return;
    }

    guardarPerfilBtn.disabled = true;
    mostrarMensajeConfig(perfilEstado, 'Guardando cambios...');

    try {
        const datos = await Api.json('/api/auth/perfil', {
            method: 'PUT',
            body: {
                idUsuario: idUsuarioActual,
                nombreEmpresa: nombre,
                correo: correo
            }
        });

        const perfil = datos.perfil || { nombre: nombre, email: correo };
        nombreActual = perfil.nombre || nombre;
        correoActual = perfil.email || correo;

        pintarPerfilUsuario(perfil.nombre, perfil.email);
        cerrarFormularioConfig(perfilForm);
        mostrarMensajeConfig(perfilEstado, datos.message || 'Perfil actualizado correctamente', 'success');
    } catch (error) {
        console.error('Error al actualizar el perfil:', error);
        mostrarMensajeConfig(perfilEstado, error.message, 'error');
    } finally {
        guardarPerfilBtn.disabled = false;
    }
});

// -------------------------------------------------------------
// Seguridad: cambio de contraseña
// -------------------------------------------------------------
cambiarContrasenaBtn.addEventListener('click', () => {
    cerrarFormularioConfig(perfilForm);
    mostrarMensajeConfig(perfilEstado, '');
    mostrarMensajeConfig(contrasenaEstado, '');

    contrasenaForm.classList.add('show');
    contrasenaActual.focus();
});

contrasenaForm.addEventListener('submit', async (e) => {
    e.preventDefault();

    const actual = contrasenaActual.value.trim();
    const nueva = contrasenaNueva.value.trim();
    const confirmar = contrasenaConfirmar.value.trim();

    if (!idUsuarioActual) {
        mostrarMensajeConfig(contrasenaEstado, 'Inicia sesión para cambiar tu contraseña.', 'error');
        return;
    }
    if (!actual || !nueva || !confirmar) {
        mostrarMensajeConfig(contrasenaEstado, 'Completa los tres campos.', 'error');
        return;
    }
    if (nueva.length < 6) {
        mostrarMensajeConfig(contrasenaEstado, 'La nueva contraseña debe tener al menos 8 caracteres, con una letra y un número.', 'error');
        return;
    }
    if (nueva === actual) {
        mostrarMensajeConfig(contrasenaEstado, 'La nueva contraseña debe ser diferente a la actual.', 'error');
        return;
    }
    if (nueva !== confirmar) {
        mostrarMensajeConfig(contrasenaEstado, 'La confirmación no coincide con la nueva contraseña.', 'error');
        return;
    }

    guardarContrasenaBtn.disabled = true;
    mostrarMensajeConfig(contrasenaEstado, 'Actualizando contraseña...');

    try {
        const datos = await Api.json('/api/auth/contrasena', {
            method: 'PUT',
            body: {
                idUsuario: idUsuarioActual,
                contrasenaActual: actual,
                contrasenaNueva: nueva
            }
        });

        cerrarFormularioConfig(contrasenaForm);
        mostrarMensajeConfig(contrasenaEstado, datos.message || 'Contraseña actualizada correctamente', 'success');
    } catch (error) {
        console.error('Error al cambiar la contraseña:', error);
        mostrarMensajeConfig(contrasenaEstado, error.message, 'error');
    } finally {
        guardarContrasenaBtn.disabled = false;
    }
});

// Botones "Cancelar" dentro de cada formulario
document.querySelectorAll('[data-cancelar]').forEach(boton => {
    boton.addEventListener('click', () => {
        if (boton.dataset.cancelar === 'perfil') {
            cerrarFormularioConfig(perfilForm);
            mostrarMensajeConfig(perfilEstado, '');
        } else {
            cerrarFormularioConfig(contrasenaForm);
            mostrarMensajeConfig(contrasenaEstado, '');
        }
    });
});

// -------------------------------------------------------------
// Tema de colores
// -------------------------------------------------------------
if (themeGrid) {
    themeGrid.addEventListener('click', (e) => {
        const tarjeta = e.target.closest('.theme-card');
        if (!tarjeta) return;

        aplicarTema(tarjeta.dataset.theme);
        mostrarMensajeConfig(
            temaEstado,
            `Tema ${NOMBRES_TEMAS[temaGuardado()]} aplicado.`,
            'success'
        );

        // Las gráficas usan colores de la paleta: se vuelven a dibujar
        if (reporteActual) pintarReporte(reporteActual);
    });
}

// El script del <head> ya aplicó el tema; aquí se marca la tarjeta activa
aplicarTema(temaGuardado(), false);

let suscripcionExpirada = false;
const CLAVE_SUSCRIPCION = 'subscriptionFechaFin';

// Datos de la sesión autenticada. Se cargan siempre desde el servidor en
// /api/auth/sesion; nunca se toman como ciertos los valores del navegador.
let rolActual = 'Usuario';
let nombreActual = '';
let correoActual = '';
let nombreEmpresaActual = '';
let nitActual = '';
let fechaFinSuscripcion = null;
let resumenSesion = null;

function formatearRestanteSuscripcion(fechaFin) {
    if (!fechaFin) return '--';
    const fin = new Date(fechaFin).getTime();
    const ahora = Date.now();
    const diff = fin - ahora;
    if (diff <= 0) {
        return '0d 0h 0m';
    }
    const totalMinutos = Math.floor(diff / 60000);
    const dias = Math.floor(totalMinutos / (60 * 24));
    const horas = Math.floor((totalMinutos % (60 * 24)) / 60);
    const minutos = totalMinutos % 60;
    return `${dias}d ${horas}h ${minutos}m`;
}

// Devuelve la fecha de fin en milisegundos, o null si no hay una válida
function obtenerFinSuscripcion() {
    if (!fechaFinSuscripcion) return null;

    const fin = new Date(fechaFinSuscripcion).getTime();
    return Number.isNaN(fin) ? null : fin;
}

function esAdministrador() {
    return rolActual === 'Administrador';
}

function esVendedor() {
    return rolActual === 'Vendedor';
}

/** En la interfaz el rol Empleado se llama Local. */
function nombreRolVisible(rol) {
    return rol === 'Empleado' ? 'Local' : (rol || 'Sin rol');
}

// Solo el empleado administra el inventario del local. El vendedor solo
// consulta productos, registra ventas y ve reportes.
function puedeGestionarInventario() {
    return rolActual === 'Empleado';
}

/**
 * Muestra u oculta las acciones que dependen del rol. El servidor vuelve a
 * validar cada petición: esto solo evita ofrecer botones que responderían 403.
 */
function aplicarPermisosRol() {
    const gestiona = puedeGestionarInventario();
    const gestionaCaja = rolActual === 'Empleado';

    document.querySelectorAll('[data-requiere-inventario]').forEach(elemento => {
        elemento.hidden = !gestiona;
    });

    document.querySelectorAll('[data-requiere-caja]').forEach(elemento => {
        if (!gestionaCaja) {
            elemento.hidden = true;
            return;
        }

        // Los controles de la caja tienen su propio estado (abierta/cerrada).
        // No los vuelvas a mostrar aquí, porque el refresco de sesión cada
        // minuto hacía que aparecieran "Abrir" y "Cerrar" al mismo tiempo.
        if (elemento.closest('#cajaView')) {
            return;
        }

        elemento.hidden = false;
    });

    if (gestionaCaja) {
        pintarEstadoCaja();
    }

    // El vendedor no necesita la sección de inventario ni la caja: vende
    // desde Ventas y consulta sus fiados.
    const inventarioNav = document.querySelector(
        '.sidebar-menu a[data-section="inventario"]');
    if (inventarioNav && inventarioNav.parentElement) {
        inventarioNav.parentElement.hidden = esVendedor();
    }

    const cajaNav = document.getElementById('cajaNavItem');
    if (cajaNav) cajaNav.hidden = !gestionaCaja;

    const restriccion = document.getElementById('inventarioRestriccion');
    if (restriccion) restriccion.hidden = !esVendedor();

    const descripcion = document.querySelector('#inventarioView .section-heading p');
    if (descripcion) {
        descripcion.textContent = esVendedor()
            ? 'Consulta el inventario de la empresa. Tu rol solo permite registrar ventas y ver reportes.'
            : 'Registra productos nuevos o suma unidades a los que ya existen.';
    }
}

/**
 * Aplica los datos que devuelve /api/auth/sesion. Para un empleado,
 * idEmpresa y suscripción son los de su empresa.
 */
function aplicarSesion(usuario) {
    if (!usuario) return;

    idUsuarioActual = Number(usuario.idUsuario) || null;
    idEmpresaActual = Number(usuario.idEmpresa) || idUsuarioActual;
    rolActual = usuario.rol || 'Usuario';
    nombreActual = usuario.nombre || usuario.nombreEmpresa || '';
    correoActual = usuario.email || '';
    nombreEmpresaActual = usuario.nombreEmpresa || '';
    nitActual = usuario.nit || '';
    fechaFinSuscripcion = usuario.fechaExpiracion || null;
    empresaPrefijo = usuario.empresaPrefijo || empresaPrefijo;

    // Para un empleado se muestra a qué empresa pertenece: sus datos,
    // inventario y suscripción son los de esa única empresa.
    const empresaItem = document.getElementById('empresaItem');
    const empresaDesc = document.getElementById('empresaDesc');

    if (empresaItem && empresaDesc) {
        const esEmpleado = Boolean(usuario.suscripcionHeredada);
        empresaItem.hidden = !esEmpleado;
        empresaDesc.textContent = esEmpleado
            ? `${usuario.nombreEmpresa || 'Sin empresa'} · NIT ${usuario.nit || '—'}`
            : '';
    }

    // También en la cabecera, para que el empleado vea su empresa sin entrar
    // a los ajustes.
    const userCompany = document.getElementById('userCompany');
    if (userCompany) {
        const esEmpleado = Boolean(usuario.suscripcionHeredada);
        userCompany.hidden = !esEmpleado;
        userCompany.textContent = esEmpleado
            ? 'Empresa: ' + (usuario.nombreEmpresa || 'Sin empresa')
            : '';
    }

    aplicarPermisosRol();
}

async function cargarSesion() {
    try {
        const datos = await Api.sesion();
        aplicarSesion(datos.usuario);
        resumenSesion = datos.resumen || null;
        return true;
    } catch (error) {
        console.error('No se pudo validar la sesión:', error);
        return false;
    }
}

function mostrarAvisoSuscripcion(visible) {
    const aviso = document.getElementById('subscriptionLock');
    if (aviso) aviso.hidden = !visible;
}

// Vuelve a habilitar las secciones cuando la suscripción recupera tiempo
function desbloquearPorSuscripcion() {
    suscripcionExpirada = false;

    document.querySelectorAll('.sidebar-menu a[data-section].locked').forEach(link => {
        link.classList.remove('locked');
        link.removeAttribute('aria-disabled');
        link.removeAttribute('title');
    });

    mostrarAvisoSuscripcion(false);
}

function bloquearPorSuscripcion() {
    if (esAdministrador()) return;

    suscripcionExpirada = true;

    document.querySelectorAll('.sidebar-menu a[data-section]').forEach(link => {
        if (link.dataset.section === 'dashboard') return;

        link.classList.add('locked');
        link.setAttribute('aria-disabled', 'true');
        link.title = 'Tu suscripción terminó. Renueva para usar esta sección.';
    });

    mostrarAvisoSuscripcion(true);

    // Si el usuario estaba en otra sección, se regresa al inicio
    const activa = document.querySelector('.sidebar-menu a[data-section].active');
    if (!activa || activa.dataset.section !== 'dashboard') {
        mostrarVista('dashboard');
    }
}

function actualizarSuscripcion() {
    const subscriptionTime = document.getElementById('subscriptionTime');

    if (esAdministrador()) {
        if (subscriptionTime) subscriptionTime.textContent = 'Sin límite';
        desbloquearPorSuscripcion();
        return;
    }

    const valor = fechaFinSuscripcion;
    const fin = obtenerFinSuscripcion();

    if (fin === null) {
        if (subscriptionTime) subscriptionTime.textContent = '--';
        desbloquearPorSuscripcion();
        return;
    }

    if (subscriptionTime) {
        subscriptionTime.textContent = formatearRestanteSuscripcion(valor);
    }

    if (fin - Date.now() <= 0) {
        bloquearPorSuscripcion();
    } else {
        desbloquearPorSuscripcion();
    }
}

// Consulta la sesión real en el backend para detectar renovaciones o
// cambios de rol/empresa sin volver a iniciar sesión.
async function sincronizarSuscripcion() {
    const cargada = await cargarSesion();
    if (cargada) {
        actualizarSuscripcion();
    }
}

// Revisa la suscripción cada 15 segundos para bloquear o desbloquear a tiempo
setInterval(actualizarSuscripcion, 15000);

// Sincroniza con la base de datos cada minuto para detectar renovaciones
setInterval(sincronizarSuscripcion, 60000);

/* -------------------------------------------------------------
   3. NAVEGACIÓN DEL SIDEBAR
   Cambia entre la vista general y la sección de inventario.
   ------------------------------------------------------------- */
const dashboardView = document.getElementById('dashboardView');
const inventarioView = document.getElementById('inventarioView');
const ventasView = document.getElementById('ventasView');
const cajaView = document.getElementById('cajaView');
const cierresView = document.getElementById('cierresView');
const fiadosView = document.getElementById('fiadosView');
const reportesView = document.getElementById('reportesView');
const menuLinks = document.querySelectorAll('.sidebar-menu a[data-section]');

function mostrarVista(nombre) {
    // Con la suscripción en 0 solo se permite la vista de inicio
    if (suscripcionExpirada && nombre !== 'dashboard') {
        bloquearPorSuscripcion();
        return;
    }

    const vistas = {
        dashboard: dashboardView,
        inventario: inventarioView,
        ventas: ventasView,
        caja: cajaView,
        cierres: cierresView,
        fiados: fiadosView,
        reportes: reportesView
    };

    Object.entries(vistas).forEach(([seccion, vista]) => {
        if (vista) vista.hidden = seccion !== nombre;
    });

    menuLinks.forEach(link => {
        link.classList.toggle('active', link.dataset.section === nombre);
    });

    if (nombre === 'inventario') {
        cargarInventario();
    }

    if (nombre === 'ventas') {
        cargarVentas();
    }

    if (nombre === 'caja') {
        cargarCaja();
    }

    if (nombre === 'cierres') {
        cargarCierres();
    }

    if (nombre === 'fiados') {
        cargarFiados();
    }

    if (nombre === 'reportes') {
        cargarReportes();
    }
}

menuLinks.forEach(link => {
    link.addEventListener('click', (e) => {
        e.preventDefault();
        mostrarVista(link.dataset.section);

        // En móvil, cierra el menú lateral después de elegir una sección
        if (window.innerWidth <= 900) {
            sidebar.classList.remove('open');
        }
    });
});

/* -------------------------------------------------------------
   4. MENÚ MÓVIL
   El botón hamburguesa (#menuToggle) muestra u oculta el sidebar
   en pantallas pequeñas.
   ------------------------------------------------------------- */
const menuToggle = document.getElementById('menuToggle');
const sidebar = document.getElementById('sidebar');

menuToggle.addEventListener('click', () => {
    sidebar.classList.toggle('open');
});

/* -------------------------------------------------------------
   5. CERRAR SESIÓN
   Limpia la sesión guardada y devuelve a la pantalla de login.
   ------------------------------------------------------------- */
document.getElementById('logoutBtn').addEventListener('click', (e) => {
    e.preventDefault();

    // Cierra la sesión en el servidor y limpia los datos del navegador.
    Api.cerrarSesion();
});

/* -------------------------------------------------------------
   6. BOTÓN "EXPLORAR DASHBOARD"
   Desplaza la vista hasta el panel de estadísticas.
   ------------------------------------------------------------- */
document.getElementById('exploreBtn').addEventListener('click', () => {
    document.querySelector('.stats-grid').scrollIntoView({ behavior: 'smooth' });
});

/* -------------------------------------------------------------
   7. ATAJO DE TECLADO
   La tecla Escape cierra el modal de configuración.
   ------------------------------------------------------------- */
document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') closeModal();
});

/* -------------------------------------------------------------
   8. SESIÓN DEL USUARIO
   Al cargar el panel consulta /api/auth/sesion (la identidad vive en
   la sesión HTTP del servidor). Si no hay sesión, Api redirige al
   login. Si existe, pinta el nombre, el correo y el rol del usuario.
   ------------------------------------------------------------- */

// Devuelve un nombre legible a partir del nombre guardado o del correo
function getDisplayName(name, email) {
    if (name && name.trim()) return name.trim();

    const prefix = (email || '').split('@')[0];
    if (!prefix) return 'Usuario';

    // Convierte "maria.lopez" en "Maria Lopez"
    return prefix
        .split(/[._-]+/)
        .filter(Boolean)
        .map(part => part.charAt(0).toUpperCase() + part.slice(1))
        .join(' ');
}

// Genera las iniciales para el avatar (máximo dos letras)
function getInitials(name, email) {
    const parts = (name || email || '').trim().split(/[\s._-]+/).filter(Boolean);

    if (parts.length >= 2) {
        return (parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
    }

    return (parts[0] || 'IP').slice(0, 2).toUpperCase();
}

document.addEventListener('DOMContentLoaded', async () => {
    // La sesión se valida contra el servidor. Si la cookie expiró o fue
    // invalidada, Api redirige al login.
    const sesionValida = await cargarSesion();
    if (!sesionValida) return;

    const displayName = getDisplayName(nombreActual, correoActual);

    const userNameEl = document.getElementById('userName');
    const userRoleEl = document.getElementById('userRole');
    const userAvatarEl = document.getElementById('userAvatar');
    const welcomeTitleEl = document.getElementById('welcomeTitle');
    const profileDescEl = document.getElementById('profileDesc');

    const adminLinkItem = document.getElementById('adminLinkItem');
    if (adminLinkItem) adminLinkItem.hidden = rolActual !== 'Administrador';

    // La cuenta de empresa tiene además su panel de gestión.
    const empresaPanelItem = document.getElementById('empresaPanelItem');
    if (empresaPanelItem) empresaPanelItem.hidden = rolActual !== 'Empresa';

    if (userNameEl) userNameEl.textContent = displayName;
    if (userRoleEl) userRoleEl.textContent = nombreRolVisible(rolActual);
    if (userAvatarEl) userAvatarEl.textContent = getInitials(displayName, correoActual);
    if (welcomeTitleEl) welcomeTitleEl.textContent = `¡Bienvenido, ${displayName}!`;
    if (profileDescEl) profileDescEl.textContent = `${displayName} · ${correoActual}`;

    actualizarSuscripcion();
    if (suscripcionExpirada) {
        bloquearPorSuscripcion();
        return;
    }

    if (typeof actualizarSkuPreview === 'function') {
        actualizarSkuPreview();
    }

    pintarResumen(resumenSesion || {});

    cargarCategorias();
    cargarUnidades();
    cargarInventario();
});

/* -------------------------------------------------------------
   9. INVENTARIO
   Lista los productos de la empresa y permite registrar productos
   nuevos o reponer stock de los existentes.
   ------------------------------------------------------------- */
let idUsuarioActual = null;
// Empresa dueña de los datos. Para una cuenta de empresa coincide con el
// usuario; para un empleado es la empresa a la que está asociado.
let idEmpresaActual = null;
let umbralStockBajo = 5;

const productosBody = document.getElementById('productosBody');
const productCount = document.getElementById('productCount');
const productoForm = document.getElementById('productoForm');
const inventarioMensaje = document.getElementById('inventarioMensaje');
const guardarProductoBtn = document.getElementById('guardarProductoBtn');
const categoriaSelect = document.getElementById('prodCategoria');
const unidadSelect = document.getElementById('prodUnidad');
const unidadAyuda = document.getElementById('unidadAyuda');
const cantidadInput = document.getElementById('prodCantidad');
const barcodeInput = document.getElementById('prodCodigoBarras');
const barcodeBtn = document.getElementById('buscarBarcodeBtn');
const codigoInput = document.getElementById('prodCodigo');
const skuAyuda = document.getElementById('skuAyuda');
const inventarioBusquedaInput = document.getElementById('inventarioBusqueda');
const inventarioOrdenSelect = document.getElementById('inventarioOrden');
const inventarioStockSelect = document.getElementById('inventarioStock');

// Catálogo de categorías válidas (lo entrega el backend)
let categoriasDisponibles = [];

// Catálogo de unidades de medida válidas (lo entrega el backend)
let unidadesDisponibles = [];
let productosActuales = [];
// Estado del inventario para el selector de venta: cargando | listo | error
let inventarioEstado = 'cargando';

// Filtros de la tabla de inventario
let inventarioBusqueda = '';
let inventarioOrden = 'reciente';
let inventarioStockFiltro = 'todos';

// Ajuste de inventario (restar / eliminar con motivo)
let ajusteProducto = null;
let ajusteTipo = 'RESTAR';
// La unidad del producto ajustado decide si se pueden restar decimales.
let ajusteAdmiteDecimales = true;

// Prefijo de la empresa (NIT) para mostrar el SKU antes de guardar
let empresaPrefijo = '';

// Producto que se está reponiendo (null cuando es un producto nuevo)
let productoReponiendo = null;
let barcodeTimer = null;
let ultimaBusquedaBarcode = '';

async function cargarCategorias() {
    try {
        const datos = await Api.json('/api/categorias');

        categoriasDisponibles = (datos.categorias || []).map(categoria => categoria.nombre);
        pintarCategorias();
    } catch (error) {
        console.error('Error al cargar las categorías:', error);
        mostrarMensaje('No se pudieron cargar las categorías. Recarga la página para intentarlo de nuevo.', 'error');
    }
}

// Llena el desplegable conservando la categoría del producto seleccionado
function pintarCategorias(categoriaActual = '') {
    categoriaSelect.innerHTML = '';

    const sinCategoria = document.createElement('option');
    sinCategoria.value = '';
    sinCategoria.textContent = 'Sin categoría';
    categoriaSelect.appendChild(sinCategoria);

    categoriasDisponibles.forEach(nombre => {
        const opcion = document.createElement('option');
        opcion.value = nombre;
        opcion.textContent = nombre;
        categoriaSelect.appendChild(opcion);
    });

    // Si el producto tiene una categoría que ya no está en el catálogo,
    // se muestra igual para no perder el dato al reponer stock.
    if (categoriaActual && !categoriasDisponibles.includes(categoriaActual)) {
        const opcion = document.createElement('option');
        opcion.value = categoriaActual;
        opcion.textContent = categoriaActual;
        categoriaSelect.appendChild(opcion);
    }

    categoriaSelect.value = categoriaActual;
}

async function cargarUnidades() {
    try {
        const datos = await Api.json('/api/unidades');

        unidadesDisponibles = (datos.unidades || []).map(unidad => ({
            nombre: unidad.nombre,
            abreviatura: unidad.abreviatura,
            permiteDecimales: Boolean(unidad.permiteDecimales)
        }));

        pintarUnidades();
        actualizarPasoCantidad(unidadSelect.value);

        // Vuelve a pintar la tabla para mostrar las abreviaturas
        if (productosActuales.length) {
            pintarProductos(productosActuales);
        }
    } catch (error) {
        console.error('Error al cargar las unidades:', error);
        mostrarMensaje('No se pudieron cargar las unidades de medida. Recarga la página e inténtalo de nuevo.', 'error');
    }
}

function obtenerUnidad(nombre) {
    const buscado = String(nombre || '').trim().toLowerCase();

    return unidadesDisponibles.find(
        unidad => String(unidad.nombre).trim().toLowerCase() === buscado
    ) || null;
}

/**
 * Unidad con la que se mide un producto. Si la unidad no está en el catálogo
 * se asume que NO admite decimales: es preferible pedir una cantidad entera
 * antes que dejar vender "2,3 lapiceros".
 */
function unidadDelProducto(producto) {
    const unidad = producto ? obtenerUnidad(producto.unidadMedida) : null;

    if (unidad) {
        return unidad;
    }

    const nombre = producto && producto.unidadMedida
        ? producto.unidadMedida
        : 'Unidad';

    return {
        nombre: nombre,
        abreviatura: nombre,
        permiteDecimales: false
    };
}

/**
 * Quita la parte decimal de un campo numérico cuando la unidad no los
 * admite. Se aplica mientras el usuario escribe, no al enviar.
 */
function limitarACantidadEntera(input) {
    const valor = String(input.value || '');
    const entero = valor.split(/[.,]/)[0].replace(/[^\d]/g, '');

    if (entero !== valor) {
        input.value = entero;
    }
}

// Llena el desplegable conservando la unidad del producto seleccionado
function pintarUnidades(unidadActual = 'Unidad') {
    unidadSelect.innerHTML = '';

    unidadesDisponibles.forEach(unidad => {
        const opcion = document.createElement('option');
        opcion.value = unidad.nombre;
        opcion.textContent = `${unidad.nombre} (${unidad.abreviatura})`;
        unidadSelect.appendChild(opcion);
    });

    // Si el producto usa una unidad que ya no está en el catálogo,
    // se muestra igual para no perder el dato al reponer stock.
    if (unidadActual && !obtenerUnidad(unidadActual)) {
        const opcion = document.createElement('option');
        opcion.value = unidadActual;
        opcion.textContent = unidadActual;
        unidadSelect.appendChild(opcion);
    }

    if (!unidadSelect.options.length) {
        const opcion = document.createElement('option');
        opcion.value = 'Unidad';
        opcion.textContent = 'Unidad';
        unidadSelect.appendChild(opcion);
    }

    unidadSelect.value = unidadActual || 'Unidad';
}

// Ajusta el paso del campo cantidad y el texto de ayuda según la unidad
function actualizarPasoCantidad(nombreUnidad) {
    const unidad = obtenerUnidad(nombreUnidad);

    if (!unidad) {
        cantidadInput.step = '1';
        unidadAyuda.textContent = 'Define cómo se mide el producto.';
        return;
    }

    if (unidad.permiteDecimales) {
        cantidadInput.step = '0.01';
        unidadAyuda.textContent = `Esta unidad admite decimales (máx. 2, ej. 2,5 ${unidad.abreviatura}).`;
    } else {
        cantidadInput.step = '1';
        unidadAyuda.textContent = 'Esta unidad de medida solo admite cantidades enteras.';
    }
}

unidadSelect.addEventListener('change', () => {
    actualizarPasoCantidad(unidadSelect.value);
});

// En las unidades enteras el campo de cantidad no deja escribir decimales.
cantidadInput.addEventListener('input', () => {
    const unidad = obtenerUnidad(unidadSelect.value);

    if (unidad && !unidad.permiteDecimales) {
        limitarACantidadEntera(cantidadInput);
    }
});

// Devuelve la abreviatura de una unidad ("kg", "und"...)
function abreviaturaUnidad(nombre) {
    const unidad = obtenerUnidad(nombre);
    return unidad ? unidad.abreviatura : (nombre || '');
}

// Muestra en el campo SKU lo que el backend generará al guardar
function actualizarSkuPreview() {
    if (productoReponiendo) {
        codigoInput.value = productoReponiendo.codigo || '';
        return;
    }

    codigoInput.placeholder = empresaPrefijo
        ? `${empresaPrefijo}-######`
        : 'Se genera con el NIT de la empresa';

    const barras = barcodeInput.value.trim();

    codigoInput.value = empresaPrefijo && /^\d{8,14}$/.test(barras)
        ? `${empresaPrefijo}-${barras}`
        : '';

    if (empresaPrefijo) {
        skuAyuda.textContent = `Se genera como ${empresaPrefijo}-<código de barras>; `
            + `sin código de barras usa ${empresaPrefijo}-000001.`;
    }
}

// Sale del modo reposición cuando el usuario escanea otro producto
function salirDeReposicion() {
    if (!productoReponiendo) {
        return;
    }

    productoReponiendo = null;
    unidadSelect.disabled = false;
    pintarUnidades('Unidad');
    actualizarPasoCantidad('Unidad');
    document.getElementById('prodNombre').value = '';
    document.getElementById('prodDescripcion').value = '';
    document.getElementById('prodPrecioCompra').value = 0;
    document.getElementById('prodPrecioVenta').value = 0;
    document.getElementById('prodCantidad').value = 0;
    pintarCategorias('');
    guardarProductoBtn.textContent = 'Guardar producto';
    codigoInput.value = '';
}

// Llena el formulario con los datos que devuelve Open Food Facts
function aplicarSugerencia(sugerencia) {
    if (!sugerencia) {
        return;
    }

    productoReponiendo = null;
    unidadSelect.disabled = false;

    if (sugerencia.nombre) {
        document.getElementById('prodNombre').value = sugerencia.nombre;
    }

    if (sugerencia.categoria) {
        const existe = [...categoriaSelect.options]
            .some(opcion => opcion.value === sugerencia.categoria);

        if (existe) {
            categoriaSelect.value = sugerencia.categoria;
        }
    }

    const detalle = [sugerencia.marca, sugerencia.contenido]
        .filter(Boolean)
        .join(' · ');

    const descripcion = document.getElementById('prodDescripcion');

    if (detalle && !descripcion.value.trim()) {
        descripcion.value = detalle;
    }

    actualizarSkuPreview();
}

// Consulta el código de barras: primero el inventario y luego Open Food Facts
async function buscarCodigoBarras() {
    const codigo = barcodeInput.value.trim();

    if (!/^\d{8,14}$/.test(codigo)) {
        mostrarMensaje('El código de barras debe tener entre 8 y 14 dígitos.', 'error');
        barcodeInput.focus();
        return;
    }

    if (!idEmpresaActual) {
        mostrarMensaje('No se encontró la empresa de la sesión. Vuelve a iniciar sesión.', 'error');
        return;
    }

    ultimaBusquedaBarcode = codigo;
    const textoBoton = barcodeBtn.textContent;

    barcodeBtn.disabled = true;
    barcodeBtn.textContent = 'Buscando...';
    mostrarMensaje('Buscando producto...', 'info');

    try {
        const datos = await Api.json(
            `/api/productos/buscar?codigo=${encodeURIComponent(codigo)}`
            + `&idUsuario=${idEmpresaActual}`
        );

        if (datos.existe && datos.producto) {
            prepararReposicion(datos.producto);
            mostrarMensaje(
                datos.mensaje || 'Este producto ya está registrado. Indica la cantidad a agregar.',
                'info'
            );
            cantidadInput.focus();
            return;
        }

        if (datos.encontrado && datos.sugerencia) {
            aplicarSugerencia(datos.sugerencia);

            const fuente = datos.origen === 'cache' ? 'la caché local' : 'Open Food Facts';
            const contenido = datos.sugerencia.contenido
                ? ` Contenido detectado: ${datos.sugerencia.contenido}.`
                : '';

            mostrarMensaje(
                `Datos obtenidos de ${fuente}. Revisa el nombre, la categoría y la unidad antes de guardar.`
                + contenido,
                'success'
            );
            cantidadInput.focus();
            return;
        }

        mostrarMensaje(
            datos.mensaje || 'No encontramos ese producto. Escribe el nombre manualmente.',
            'warning'
        );
        document.getElementById('prodNombre').focus();

    } catch (error) {
        console.error('Error al buscar el código de barras:', error);
        mostrarMensaje(
            error.message || 'No se pudo consultar el código de barras. Completa los datos manualmente.',
            'error'
        );
    } finally {
        barcodeBtn.disabled = false;
        barcodeBtn.textContent = textoBoton;
    }
}

barcodeInput.addEventListener('input', () => {
    // El lector escribe como teclado: solo se aceptan dígitos
    barcodeInput.value = barcodeInput.value.replace(/\D/g, '').slice(0, 14);

    if (productoReponiendo
            && barcodeInput.value !== (productoReponiendo.codigoBarras || '')) {
        salirDeReposicion();
    }

    actualizarSkuPreview();
    clearTimeout(barcodeTimer);

    const codigo = barcodeInput.value;

    if (/^\d{8,14}$/.test(codigo) && codigo !== ultimaBusquedaBarcode) {
        barcodeTimer = setTimeout(buscarCodigoBarras, 600);
    }
});

barcodeInput.addEventListener('keydown', (evento) => {
    if (evento.key === 'Enter') {
        evento.preventDefault();
        clearTimeout(barcodeTimer);
        buscarCodigoBarras();
    }
});

barcodeBtn.addEventListener('click', () => {
    clearTimeout(barcodeTimer);
    buscarCodigoBarras();
});

// Formatea cantidades enteras (1.284)
function formatearNumero(valor) {
    return Number(valor || 0).toLocaleString('es-CO');
}

// Formatea cantidades de inventario, que pueden tener hasta 2 decimales (2,5)
function formatearCantidad(valor) {
    return Number(valor || 0).toLocaleString('es-CO', {
        maximumFractionDigits: 2
    });
}

function formatearMoneda(valor) {
    return Number(valor || 0).toLocaleString('es-CO', {
        style: 'currency',
        currency: 'COP',
        minimumFractionDigits: 0,
        maximumFractionDigits: 0
    });
}

// Formatea porcentajes con un decimal (24,5 %)
function formatearPorcentaje(valor) {
    return Number(valor || 0).toLocaleString('es-CO', {
        minimumFractionDigits: 1,
        maximumFractionDigits: 1
    }) + ' %';
}

function mostrarMensaje(texto, tipo = 'success') {
    inventarioMensaje.textContent = texto;
    inventarioMensaje.className = 'form-message ' + tipo;
}

/* -------------------------------------------------------------
   Fotografías de producto
   -------------------------------------------------------------
   El navegador solo envía el archivo: el backend valida, corrige
   la orientación, redimensiona a 800 px y lo guarda como WebP.
   Aquí se muestra la vista previa y se evitan imágenes rotas.
   ------------------------------------------------------------- */
const FOTO_TIPOS = ['image/jpeg', 'image/png', 'image/webp'];
const FOTO_MAX_BYTES = 15 * 1024 * 1024;

const productoFotoInput = document.getElementById('prodFoto');
const productoFotoPreview = document.getElementById('prodFotoPreview');
const productoFotoImagen = document.getElementById('prodFotoImagen');
const productoFotoNombre = document.getElementById('prodFotoNombre');
const productoFotoDetalle = document.getElementById('prodFotoDetalle');
const productoFotoQuitar = document.getElementById('prodFotoQuitar');
const fotoProductoArchivo = document.getElementById('fotoProductoArchivo');

let fotoSeleccionada = null;
let fotoUrlTemporal = null;
let productoCambiandoFoto = null;

function formatearBytes(bytes) {
    const valor = Number(bytes) || 0;

    if (valor >= 1024 * 1024) {
        return (valor / (1024 * 1024)).toLocaleString('es-CO', {
            maximumFractionDigits: 1
        }) + ' MB';
    }

    return Math.max(1, Math.round(valor / 1024)).toLocaleString('es-CO') + ' KB';
}

/** Ruta completa de la imagen del producto (dev usa otro origen). */
function urlFotoProducto(producto) {
    if (!producto || !producto.imagen) return '';

    return /^https?:\/\//i.test(producto.imagen)
        ? producto.imagen
        : BASE_URL + producto.imagen;
}

/**
 * Valida el archivo elegido con las mismas reglas básicas del backend.
 * Devuelve un mensaje de error o cadena vacía si es correcto.
 */
function validarArchivoFoto(archivo) {
    if (!archivo) return '';

    const tipo = String(archivo.type || '').toLowerCase();

    // Algunos móviles no informan el tipo: se deja decidir al backend,
    // que comprueba el contenido real del archivo.
    if (tipo && !FOTO_TIPOS.includes(tipo)) {
        return 'La fotografía debe ser JPG, PNG o WebP.';
    }

    if (archivo.size > FOTO_MAX_BYTES) {
        return 'La fotografía supera el límite de 15 MB.';
    }

    if (archivo.size === 0) {
        return 'El archivo seleccionado está vacío.';
    }

    return '';
}

function liberarUrlFoto() {
    if (fotoUrlTemporal) {
        URL.revokeObjectURL(fotoUrlTemporal);
        fotoUrlTemporal = null;
    }
}

function limpiarFotoSeleccionada() {
    liberarUrlFoto();
    fotoSeleccionada = null;

    if (productoFotoInput) {
        productoFotoInput.value = '';
    }
    if (productoFotoPreview) {
        productoFotoPreview.hidden = true;
    }
    if (productoFotoImagen) {
        productoFotoImagen.removeAttribute('src');
    }
}

/** Muestra la vista previa de la fotografía elegida en el formulario. */
function previsualizarFoto(archivo) {

    if (!productoFotoPreview || !productoFotoImagen) return;

    if (!archivo) {
        limpiarFotoSeleccionada();
        return;
    }

    liberarUrlFoto();

    fotoUrlTemporal = URL.createObjectURL(archivo);
    productoFotoImagen.src = fotoUrlTemporal;
    productoFotoImagen.alt = 'Vista previa de ' + (archivo.name || 'la fotografía');

    if (productoFotoNombre) {
        productoFotoNombre.textContent = archivo.name || 'Fotografía';
    }
    if (productoFotoDetalle) {
        productoFotoDetalle.textContent = formatearBytes(archivo.size)
            + ' · se guardará optimizada';
    }

    productoFotoPreview.hidden = false;
}

function manejarSeleccionFoto(archivo) {
    const error = validarArchivoFoto(archivo);

    if (error) {
        limpiarFotoSeleccionada();
        mostrarMensaje(error, 'error');
        return false;
    }

    fotoSeleccionada = archivo || null;
    previsualizarFoto(fotoSeleccionada);

    return true;
}

if (productoFotoInput) {
    productoFotoInput.addEventListener('change', () => {
        manejarSeleccionFoto(productoFotoInput.files && productoFotoInput.files[0]);
    });
}

if (productoFotoQuitar) {
    productoFotoQuitar.addEventListener('click', () => {
        limpiarFotoSeleccionada();
        mostrarMensaje('');
    });
}

/** Miniatura del producto con marcador de posición si no hay foto. */
function crearMiniaturaProducto(producto, interactiva) {

    const marco = document.createElement(interactiva ? 'button' : 'span');
    marco.className = 'producto-miniatura';

    if (interactiva) {
        marco.type = 'button';
        marco.classList.add('producto-miniatura-accion');
        marco.title = producto.imagen
            ? 'Cambiar la fotografía de ' + producto.nombre
            : 'Agregar una fotografía a ' + producto.nombre;
        marco.setAttribute('aria-label', marco.title);
        marco.addEventListener('click', () => elegirFotoProducto(producto));
    }

    const inicial = String(producto.nombre || '?').trim().charAt(0).toUpperCase() || '?';

    const marcador = document.createElement('span');
    marcador.className = 'producto-miniatura-inicial';
    marcador.textContent = inicial;
    marco.appendChild(marcador);

    if (!producto.imagen) {
        marco.classList.add('producto-miniatura-vacia');
        return marco;
    }

    const imagen = document.createElement('img');
    imagen.src = urlFotoProducto(producto);
    imagen.alt = '';
    imagen.loading = 'lazy';
    imagen.decoding = 'async';

    // Si el archivo no se puede cargar se deja el marcador: nunca una
    // imagen rota en la tabla.
    imagen.addEventListener('load', () => {
        marcador.hidden = true;
    });
    imagen.addEventListener('error', () => {
        imagen.remove();
        marco.classList.add('producto-miniatura-vacia');
    });

    marco.appendChild(imagen);

    return marco;
}

/** Abre el selector para cambiar la fotografía de un producto existente. */
function elegirFotoProducto(producto) {

    if (!puedeGestionarInventario() || !fotoProductoArchivo) return;

    productoCambiandoFoto = producto;
    fotoProductoArchivo.value = '';
    fotoProductoArchivo.click();
}

if (fotoProductoArchivo) {
    fotoProductoArchivo.addEventListener('change', async () => {
        const producto = productoCambiandoFoto;
        const archivo = fotoProductoArchivo.files && fotoProductoArchivo.files[0];

        productoCambiandoFoto = null;

        if (!producto || !archivo) return;

        const error = validarArchivoFoto(archivo);

        if (error) {
            mostrarMensaje(error, 'error');
            return;
        }

        if (!idEmpresaActual) {
            mostrarMensaje('No se encontró la empresa de la sesión. Vuelve a iniciar sesión.', 'error');
            return;
        }

        const datos = new FormData();
        datos.append('foto', archivo, archivo.name || 'foto');

        mostrarMensaje('Optimizando la fotografía...', '');

        try {
            const respuesta = await Api.json(
                `/api/inventario/${producto.idProducto}/imagen`,
                { method: 'POST', body: datos }
            );

            pintarProductos(respuesta.productos || []);
            pintarResumen(respuesta.resumen);
            mostrarMensaje(mensajeImagenOptimizada('Fotografía actualizada', respuesta.imagenOptimizada), 'success');
        } catch (fallo) {
            console.error('Error al actualizar la fotografía:', fallo);

            if (fallo && fallo.status === 413) {
                mostrarMensaje('La fotografía supera el límite de 15 MB.', 'error');
                return;
            }

            mostrarMensaje(
                (fallo && fallo.message) || 'No se pudo actualizar la fotografía.',
                'error'
            );
        }
    });
}

/** Texto informativo con el ahorro conseguido al comprimir. */
function mensajeImagenOptimizada(base, datos) {

    if (!datos) return base;

    const detalle = `${datos.formato || 'Imagen'} → WebP · `
        + `${datos.ancho}×${datos.alto} px · `
        + `${formatearBytes(datos.bytesOriginales)} → ${formatearBytes(datos.bytesFinales)}`;

    const ahorro = Number(datos.ahorroPorcentaje) || 0;

    // Si el WebP ya era pequeño, el ahorro puede ser negativo: no se
    // muestra un porcentaje confuso.
    return ahorro > 0
        ? `${base}. ${detalle} (${ahorro} % menos)`
        : `${base}. ${detalle}`;
}

function pintarResumen(resumen) {
    if (!resumen) return;

    const total = Number(resumen.totalProductos) || 0;
    const bajo = Number(resumen.stockBajo) || 0;
    const movimientos = Number(resumen.movimientosHoy) || 0;

    document.getElementById('statTotalProductos').textContent = formatearNumero(total);
    document.getElementById('statMovimientosHoy').textContent = formatearNumero(movimientos);

    const statStockBajo = document.getElementById('statStockBajo');
    if (statStockBajo) {
        statStockBajo.textContent = formatearNumero(bajo);
        // La advertencia se ve igual en todos los temas.
        statStockBajo.classList.toggle('danger', bajo > 0);

        const tarjeta = statStockBajo.closest('.stat-card');
        if (tarjeta) tarjeta.classList.toggle('danger', bajo > 0);
    }
}

async function cargarInventario() {
    if (!idEmpresaActual) {
        mostrarMensaje('No se encontró la empresa de la sesión. Vuelve a iniciar sesión.', 'error');
        return;
    }

    inventarioEstado = 'cargando';

    try {
        const datos = await Api.json(`/api/inventario/${idEmpresaActual}`);

        empresaPrefijo = (datos.empresa && datos.empresa.prefijo) || empresaPrefijo;
        actualizarSkuPreview();

        umbralStockBajo = Number(datos.umbralStockBajo) || 5;

        pintarProductos(datos.productos || []);
        pintarResumen(datos.resumen);
    } catch (error) {
        console.error('Error al cargar el inventario:', error);
        inventarioEstado = 'error';

        if (error && error.codigo === 'INVENTARIO_POR_LOCAL') {
            mostrarMensaje('El inventario se gestiona por local. Entra con una cuenta de local para registrar productos.', 'error');
            return;
        }

        // Un error del servidor (por ejemplo, una migración pendiente) no es
        // un problema de conexión: se muestra el código para diagnosticarlo.
        if (error && error.status) {
            const mensaje = error.message && error.message !== `Error ${error.status}`
                ? error.message
                : `El servidor no pudo cargar el inventario (HTTP ${error.status}). `
                    + 'Revisa el registro del backend.';

            mostrarMensaje(mensaje, 'error');
            return;
        }

        mostrarMensaje('No se pudo conectar con el servidor. Revisa la conexión e inténtalo de nuevo.', 'error');
    }
}

function pintarProductos(productos) {
    productosActuales = productos;
    inventarioEstado = 'listo';
    renderizarTablaProductos();

    // Si el modal de venta está abierto, se refresca con el stock nuevo.
    if (selectorAbierto) {
        pintarCategoriasSelector();
        renderizarSelector();
        pintarSeleccionSelector();
    }
}

/** Aplica búsqueda, filtro de stock y orden a la lista actual. */
function productosInventarioFiltrados() {
    const busqueda = inventarioBusqueda.trim().toLowerCase();

    const lista = productosActuales.filter(producto => {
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

        const cantidad = Number(producto.cantidad) || 0;

        if (inventarioStockFiltro === 'bajo') {
            return cantidad > 0 && cantidad <= umbralStockBajo;
        }
        if (inventarioStockFiltro === 'agotado') {
            return cantidad === 0;
        }
        if (inventarioStockFiltro === 'disponible') {
            return cantidad > 0;
        }

        return true;
    });

    if (inventarioOrden === 'stock-desc') {
        lista.sort((a, b) => (Number(b.cantidad) || 0) - (Number(a.cantidad) || 0));
    } else if (inventarioOrden === 'stock-asc') {
        lista.sort((a, b) => (Number(a.cantidad) || 0) - (Number(b.cantidad) || 0));
    } else if (inventarioOrden === 'nombre') {
        lista.sort((a, b) => (a.nombre || '').localeCompare(b.nombre || '', 'es'));
    }

    return lista;
}

function renderizarTablaProductos() {
    const productos = productosInventarioFiltrados();

    productosBody.innerHTML = '';
    productCount.textContent = formatearNumero(productos.length);
    productCount.title =
        `Mostrando ${productos.length} de ${productosActuales.length}`;

    if (productos.length === 0) {
        const fila = document.createElement('tr');
        const celda = document.createElement('td');
        celda.colSpan = 7;
        celda.className = 'empty-row';
        celda.textContent = productosActuales.length === 0
            ? 'Aún no hay productos registrados.'
            : 'No hay productos que coincidan con la búsqueda o el filtro.';
        fila.appendChild(celda);
        productosBody.appendChild(fila);
        return;
    }

    productos.forEach(producto => {
        const fila = document.createElement('tr');

        const celdaCodigo = document.createElement('td');
        const codigo = document.createElement('span');
        codigo.className = 'cell-code';
        codigo.textContent = producto.codigo;
        celdaCodigo.appendChild(codigo);

        if (producto.codigoBarras) {
            const barras = document.createElement('span');
            barras.className = 'cell-sub';
            barras.textContent = producto.codigoBarras;
            celdaCodigo.appendChild(barras);
        }

        fila.appendChild(celdaCodigo);

        const celdaProducto = document.createElement('td');
        const envoltorioProducto = document.createElement('div');
        envoltorioProducto.className = 'producto-con-miniatura';
        envoltorioProducto.appendChild(
            crearMiniaturaProducto(producto, puedeGestionarInventario())
        );

        const nombreProducto = document.createElement('span');
        nombreProducto.className = 'producto-nombre';
        nombreProducto.textContent = producto.nombre;
        envoltorioProducto.appendChild(nombreProducto);

        celdaProducto.appendChild(envoltorioProducto);
        fila.appendChild(celdaProducto);

        fila.appendChild(crearCelda(producto.categoria || '—'));

        const celdaStock = crearCelda(
            `${formatearCantidad(producto.cantidad)} ${abreviaturaUnidad(producto.unidadMedida)}`
        );
        if (Number(producto.cantidad) <= umbralStockBajo) {
            celdaStock.classList.add('low-stock');
            celdaStock.title = `Existencias bajas (mínimo ${umbralStockBajo})`;
        }
        fila.appendChild(celdaStock);

        fila.appendChild(crearCelda(formatearMoneda(producto.precioVenta)));

        const celdaEstado = document.createElement('td');
        const badge = document.createElement('span');
        const estado = (producto.estado || 'Sin estado').toLowerCase();
        badge.className = 'estado-badge estado-' + estado.replace(/\s+/g, '-');
        badge.textContent = producto.estado || 'Sin estado';
        celdaEstado.appendChild(badge);
        fila.appendChild(celdaEstado);

        const celdaAccion = document.createElement('td');
        const acciones = document.createElement('div');
        acciones.className = 'table-actions';

        const botonVender = document.createElement('button');
        botonVender.type = 'button';
        botonVender.className = 'btn btn-primary btn-small';
        botonVender.textContent = 'Vender';
        botonVender.disabled = !productoVendible(producto);
        botonVender.addEventListener('click', () => venderDesdeInventario(producto));

        acciones.appendChild(botonVender);

        // El vendedor no repone, resta ni elimina: solo vende.
        if (puedeGestionarInventario()) {
            const boton = document.createElement('button');
            boton.type = 'button';
            boton.className = 'btn btn-secondary btn-small';
            boton.textContent = 'Reponer';
            boton.addEventListener('click', () => prepararReposicion(producto));

            acciones.appendChild(boton);

            const botonRestar = document.createElement('button');
            botonRestar.type = 'button';
            botonRestar.className = 'btn btn-secondary btn-small';
            botonRestar.textContent = 'Restar';
            botonRestar.addEventListener('click', () => abrirAjuste(producto, 'RESTAR'));

            const botonEliminar = document.createElement('button');
            botonEliminar.type = 'button';
            botonEliminar.className = 'btn btn-peligro btn-small';
            botonEliminar.textContent = 'Eliminar';
            botonEliminar.addEventListener('click', () => abrirAjuste(producto, 'ELIMINAR'));

            acciones.append(botonRestar, botonEliminar);
        }

        celdaAccion.appendChild(acciones);
        fila.appendChild(celdaAccion);

        productosBody.appendChild(fila);
    });
}

/**
 * Resume una venta sin confundir productos con unidades.
 * Ejemplo: "1 producto de 3 unidades" / "3 productos de 40 unidades en total".
 */
function resumenProductosVendidos(productos, unidades) {

    const totalProductos = Number(productos) || 0;
    const totalUnidades = Number(unidades) || 0;

    const palabraProducto = totalProductos === 1 ? 'producto' : 'productos';
    const palabraUnidad = totalUnidades === 1 ? 'unidad' : 'unidades';

    return `${formatearCantidad(totalProductos)} ${palabraProducto} de `
        + `${formatearCantidad(totalUnidades)} ${palabraUnidad}`
        + (totalProductos === 1 ? '' : ' en total');
}

function crearCelda(texto, etiqueta) {
    const celda = document.createElement('td');
    celda.textContent = texto;

    // Se usa como etiqueta cuando la tabla se muestra como tarjetas en móvil
    if (etiqueta) {
        celda.dataset.label = etiqueta;
    }

    return celda;
}

/** Abre el modal para restar unidades o eliminar un producto. */
function abrirAjuste(producto, tipo) {
    ajusteProducto = producto;
    ajusteTipo = tipo;

    const esEliminar = tipo === 'ELIMINAR';

    document.getElementById('ajusteTitulo').textContent =
        esEliminar ? 'Eliminar producto' : 'Restar existencias';
    document.getElementById('ajusteProducto').textContent =
        producto.nombre + ' · ' + producto.codigo + ' · Stock: '
        + formatearCantidad(producto.cantidad) + ' '
        + abreviaturaUnidad(producto.unidadMedida);
    document.getElementById('ajusteCantidadCampo').hidden = esEliminar;

    const unidadAjuste = unidadDelProducto(producto);
    const ajusteCantidadInput = document.getElementById('ajusteCantidad');

    ajusteAdmiteDecimales = unidadAjuste.permiteDecimales;
    ajusteCantidadInput.step = ajusteAdmiteDecimales ? '0.01' : '1';
    ajusteCantidadInput.min = ajusteAdmiteDecimales ? '0.01' : '1';
    ajusteCantidadInput.value = 1;
    ajusteCantidadInput.max = producto.cantidad;
    document.getElementById('ajusteMotivo').value = '';
    document.getElementById('ajusteGuardar').textContent =
        esEliminar ? 'Eliminar producto' : 'Restar existencias';
    document.getElementById('ajusteGuardar').disabled = false;

    const mensaje = document.getElementById('ajusteMensaje');
    mensaje.textContent = '';
    mensaje.className = 'form-message';

    document.getElementById('ajusteModal').classList.add('show');
    document.getElementById('ajusteModal').setAttribute('aria-hidden', 'false');
    document.body.style.overflow = 'hidden';
}

function cerrarAjuste() {
    document.getElementById('ajusteModal').classList.remove('show');
    document.getElementById('ajusteModal').setAttribute('aria-hidden', 'true');
    document.body.style.overflow = '';
    ajusteProducto = null;
}

async function guardarAjuste() {
    if (!ajusteProducto) return;

    const motivo = document.getElementById('ajusteMotivo').value.trim();
    const mensaje = document.getElementById('ajusteMensaje');
    const boton = document.getElementById('ajusteGuardar');

    const ponerError = texto => {
        mensaje.textContent = texto;
        mensaje.className = 'form-message error';
    };

    if (motivo.length < 5) {
        ponerError('Escribe el motivo del ajuste (mínimo 5 caracteres).');
        return;
    }

    const cuerpo = { tipo: ajusteTipo, motivo: motivo };

    if (ajusteTipo === 'RESTAR') {
        const cantidad = Number(document.getElementById('ajusteCantidad').value);
        const unidadAjuste = unidadDelProducto(ajusteProducto);

        if (!Number.isFinite(cantidad) || cantidad <= 0) {
            ponerError('La cantidad debe ser mayor que cero.');
            return;
        }
        if (!unidadAjuste.permiteDecimales && !Number.isInteger(cantidad)) {
            ponerError(`La unidad "${unidadAjuste.nombre}" no admite decimales.`);
            return;
        }
        if (cantidad > Number(ajusteProducto.cantidad)) {
            ponerError('No puedes restar más de lo disponible.');
            return;
        }

        cuerpo.cantidad = cantidad;
    }

    boton.disabled = true;
    mensaje.textContent = 'Registrando...';
    mensaje.className = 'form-message';

    try {
        const datos = await Api.json(
            '/api/inventario/' + ajusteProducto.idProducto + '/ajuste',
            { method: 'POST', body: cuerpo }
        );

        pintarProductos(datos.productos || []);
        if (datos.resumen) pintarResumen(datos.resumen);

        cerrarAjuste();
        mostrarMensaje(datos.message || 'Ajuste registrado.', 'success');
    } catch (error) {
        ponerError(error.message || 'No se pudo registrar el ajuste.');
        boton.disabled = false;
    }
}

// Carga un producto existente en el formulario para sumarle unidades
function prepararReposicion(producto) {
    productoReponiendo = producto;

    barcodeInput.value = producto.codigoBarras || '';
    ultimaBusquedaBarcode = producto.codigoBarras || '';
    codigoInput.value = producto.codigo || '';
    document.getElementById('prodNombre').value = producto.nombre;
    pintarCategorias(producto.categoria || '');
    pintarUnidades(producto.unidadMedida || 'Unidad');
    document.getElementById('prodDescripcion').value = producto.descripcion || '';
    document.getElementById('prodCantidad').value = 0;
    document.getElementById('prodPrecioCompra').value = producto.precioCompra ?? 0;
    document.getElementById('prodPrecioVenta').value = producto.precioVenta ?? 0;

    // La unidad se define al crear el producto y no se cambia al reponer
    unidadSelect.disabled = true;
    actualizarPasoCantidad(unidadSelect.value);
    actualizarSkuPreview();

    guardarProductoBtn.textContent = 'Agregar existencias';
    limpiarFotoSeleccionada();
    mostrarMensaje(
        `Indica cuántos ${abreviaturaUnidad(producto.unidadMedida)} agregar a "${producto.nombre}". `
        + 'Se sumarán a las existencias actuales.'
        + (producto.imagen ? ' Si eliges una fotografía, reemplazará la actual.' : ''),
        'info'
    );

    document.getElementById('prodCantidad').focus();
    document.querySelector('.inventory-form-panel').scrollIntoView({ behavior: 'smooth' });
}

function limpiarFormulario() {
    clearTimeout(barcodeTimer);
    productoForm.reset();
    limpiarFotoSeleccionada();

    productoReponiendo = null;
    ultimaBusquedaBarcode = '';
    barcodeInput.value = '';
    codigoInput.value = '';

    categoriaSelect.value = '';
    unidadSelect.disabled = false;
    pintarUnidades('Unidad');
    actualizarPasoCantidad(unidadSelect.value);
    document.getElementById('prodCantidad').value = 0;
    document.getElementById('prodPrecioCompra').value = 0;
    document.getElementById('prodPrecioVenta').value = 0;
    guardarProductoBtn.textContent = 'Guardar producto';
    actualizarSkuPreview();
    mostrarMensaje('');
}

document.getElementById('limpiarProductoBtn').addEventListener('click', limpiarFormulario);

// Filtros de la tabla de inventario: búsqueda, stock y orden.
if (inventarioBusquedaInput) {
    inventarioBusquedaInput.addEventListener('input', () => {
        inventarioBusqueda = inventarioBusquedaInput.value;
        renderizarTablaProductos();
    });
}

if (inventarioOrdenSelect) {
    inventarioOrdenSelect.addEventListener('change', () => {
        inventarioOrden = inventarioOrdenSelect.value;
        renderizarTablaProductos();
    });
}

if (inventarioStockSelect) {
    inventarioStockSelect.addEventListener('change', () => {
        inventarioStockFiltro = inventarioStockSelect.value;
        renderizarTablaProductos();
    });
}

// Modal de ajuste de inventario.
document.getElementById('ajusteCerrar').addEventListener('click', cerrarAjuste);
document.getElementById('ajusteCancelar').addEventListener('click', cerrarAjuste);
document.getElementById('ajusteGuardar').addEventListener('click', guardarAjuste);
document.getElementById('ajusteModal').addEventListener('click', evento => {
    if (evento.target.id === 'ajusteModal') cerrarAjuste();
});
document.addEventListener('keydown', evento => {
    if (evento.key === 'Escape') cerrarAjuste();
});

productoForm.addEventListener('submit', async (e) => {
    e.preventDefault();

    if (!idEmpresaActual) {
        mostrarMensaje('No se encontró la empresa de la sesión. Vuelve a iniciar sesión.', 'error');
        return;
    }

    const codigoBarras = barcodeInput.value.trim();

    if (codigoBarras && !/^\d{8,14}$/.test(codigoBarras)) {
        mostrarMensaje('El código de barras debe tener entre 8 y 14 dígitos.', 'error');
        barcodeInput.focus();
        return;
    }

    const payload = {
        idUsuario: idEmpresaActual,
        idUsuarioActual: idUsuarioActual,
        codigo: productoReponiendo ? productoReponiendo.codigo : '',
        codigoBarras,
        nombre: document.getElementById('prodNombre').value.trim(),
        categoria: document.getElementById('prodCategoria').value.trim(),
        descripcion: document.getElementById('prodDescripcion').value.trim(),
        cantidad: Number(document.getElementById('prodCantidad').value) || 0,
        unidadMedida: unidadSelect.value,
        precioCompra: Number(document.getElementById('prodPrecioCompra').value) || 0,
        precioVenta: Number(document.getElementById('prodPrecioVenta').value) || 0
    };

    if (!payload.nombre) {
        mostrarMensaje('Escribe el nombre del producto.', 'error');
        return;
    }

    guardarProductoBtn.disabled = true;
    guardarProductoBtn.textContent = 'Guardando...';

    // Con fotografía se envía multipart en una sola petición; sin
    // fotografía se conserva el JSON de siempre.
    const conFoto = Boolean(fotoSeleccionada);
    const ruta = conFoto ? '/api/inventario/con-imagen' : '/api/inventario';
    let cuerpo = payload;

    if (conFoto) {
        cuerpo = new FormData();
        cuerpo.append('datos', JSON.stringify(payload));
        cuerpo.append('foto', fotoSeleccionada, fotoSeleccionada.name || 'foto');
    }

    try {
        const datos = await Api.json(ruta, {
            method: 'POST',
            body: cuerpo
        });

        pintarProductos(datos.productos || []);
        pintarResumen(datos.resumen);

        const sku = datos.producto ? datos.producto.codigo : '';
        const mensaje = datos.imagenOptimizada
            ? mensajeImagenOptimizada(datos.message || 'Producto guardado.', datos.imagenOptimizada)
            : (datos.message || 'Producto guardado.');

        limpiarFormulario();
        mostrarMensaje(
            mensaje + (sku ? ` SKU: ${sku}` : ''),
            'success'
        );
    } catch (error) {
        console.error('Error al guardar el producto:', error);

        if (error && error.status === 413) {
            mostrarMensaje('La fotografía supera el límite de 15 MB.', 'error');
        } else {
            mostrarMensaje(error.message || 'No se pudo conectar con el servidor.', 'error');
        }
    } finally {
        guardarProductoBtn.disabled = false;
        if (guardarProductoBtn.textContent === 'Guardando...') {
            guardarProductoBtn.textContent = 'Guardar producto';
        }
    }
});

/* -------------------------------------------------------------
   10. VENTAS
   Registra ventas con carrito, descuenta stock y muestra el
   historial junto con los totales del día.
   ------------------------------------------------------------- */
let carrito = [];
let ventasActuales = [];

const ventaMensaje = document.getElementById('ventaMensaje');
const ventaMetodoPago = document.getElementById('ventaMetodoPago');
const ventaFiadoCampos = document.getElementById('ventaFiadoCampos');
const ventaFiadoNombre = document.getElementById('ventaFiadoNombre');
const ventaFiadoDocumento = document.getElementById('ventaFiadoDocumento');
const ventaFiadoTelefono = document.getElementById('ventaFiadoTelefono');
const ventaFiadoVence = document.getElementById('ventaFiadoVence');
const ventaFiadoNota = document.getElementById('ventaFiadoNota');
const carritoBody = document.getElementById('carritoBody');
const carritoTotal = document.getElementById('carritoTotal');
const cartCount = document.getElementById('cartCount');
const registrarVentaBtn = document.getElementById('registrarVentaBtn');
const vaciarCarritoBtn = document.getElementById('vaciarCarritoBtn');
const ventasBody = document.getElementById('ventasBody');
const ventasCount = document.getElementById('ventasCount');

/* -------------------------------------------------------------
   Selector de productos para la venta (modal multiproducto)
   -------------------------------------------------------------
   Sustituye al antiguo desplegable. La selección es temporal: no
   toca el inventario ni el carrito hasta pulsar "Agregar a la
   venta", y al confirmar reutiliza las mismas validaciones y la
   misma estructura de líneas del carrito.
   ------------------------------------------------------------- */
const SELECTOR_LOTE = 60;

// Valor solo visual: 1 unidad o menos se marca en rojo como crítico.
const SELECTOR_CRITICO = 1;

const selectorModal = document.getElementById('selectorProductosModal');
const selectorCerrarBtn = document.getElementById('selectorCerrar');
const selectorBusquedaInput = document.getElementById('selectorBusqueda');
const selectorBusquedaLimpiar = document.getElementById('selectorBusquedaLimpiar');
const selectorCategoriaSelect = document.getElementById('selectorCategoria');
const selectorLista = document.getElementById('selectorLista');
const selectorListaPie = document.getElementById('selectorListaPie');
const selectorMensaje = document.getElementById('selectorMensaje');
const selectorSeleccionPanel = document.getElementById('selectorSeleccion');
const selectorSeleccionLista = document.getElementById('selectorSeleccionLista');
const selectorSeleccionToggle = document.getElementById('selectorSeleccionToggle');
const selectorCuenta = document.getElementById('selectorCuenta');
const selectorResumenTexto = document.getElementById('selectorResumenTexto');
const selectorSubtotal = document.getElementById('selectorSubtotal');
const selectorAgregarBtn = document.getElementById('selectorAgregarBtn');
const selectorCancelarBtn = document.getElementById('selectorCancelar');
const abrirSelectorBtn = document.getElementById('abrirSelectorProductos');

let selectorAbierto = false;
let selectorConsulta = '';
let selectorCategoria = '';
// idProducto -> { producto, cantidad, precio }. Se conserva al filtrar.
const selectorSeleccion = new Map();
let selectorFiltrados = [];
let selectorVisibles = 0;
let selectorFocoPrevio = null;
let selectorTemporizador = null;
// Evita que una sola lectura de código de barras agregue dos veces.
let selectorUltimoEscaneo = { codigo: '', momento: 0 };

// La forma de pago "Fiar" muestra los datos de quien pide el crédito.
function actualizarCamposFiado() {
    if (!ventaMetodoPago || !ventaFiadoCampos) return;

    const esFiado = ventaMetodoPago.value === 'FIADO';
    ventaFiadoCampos.hidden = !esFiado;

    if (ventaFiadoNombre) ventaFiadoNombre.required = esFiado;
}

if (ventaMetodoPago) {
    ventaMetodoPago.addEventListener('change', actualizarCamposFiado);
    actualizarCamposFiado();
}

// El mismo control en el campo de "Restar stock".
document.getElementById('ajusteCantidad').addEventListener('keydown', evento => {
    if (ajusteAdmiteDecimales) return;

    if (['.', ',', 'e', 'E', '+', '-'].includes(evento.key)) {
        evento.preventDefault();
    }
});

document.getElementById('ajusteCantidad').addEventListener('input', evento => {
    if (!ajusteAdmiteDecimales) {
        limitarACantidadEntera(evento.target);
    }
});

// Un producto se puede vender si tiene stock y no está inactivo/descontinuado
function productoVendible(producto) {
    if (!producto) return false;

    const estado = (producto.estado || '').toLowerCase();

    return Number(producto.cantidad) > 0
        && estado !== 'inactivo'
        && estado !== 'descontinuado';
}

function mostrarMensajeVenta(texto, tipo = 'success') {
    ventaMensaje.textContent = texto;
    ventaMensaje.className = 'form-message ' + tipo;
}

// Normaliza el texto para que la búsqueda ignore mayúsculas y tildes
function normalizarBusqueda(texto) {
    return String(texto || '')
        .normalize('NFD')
        .replace(/[\u0300-\u036f]/g, '')
        .toLowerCase()
        .trim();
}

// Redondea a 2 decimales evitando los errores de punto flotante.
function redondearCantidad(valor) {
    return Math.round((Number(valor) || 0) * 100) / 100;
}

// Productos que se muestran en el selector: se excluyen los inactivos y
// los descontinuados; los agotados aparecen al final, deshabilitados.
function productosParaSelector() {
    const consulta = normalizarBusqueda(selectorConsulta);
    const categoria = selectorCategoria;

    const lista = productosActuales.filter(producto => {
        const estado = String(producto.estado || '').toLowerCase();

        if (estado === 'inactivo' || estado === 'descontinuado') {
            return false;
        }

        if (categoria && String(producto.categoria || '').trim() !== categoria) {
            return false;
        }

        if (!consulta) {
            return true;
        }

        return normalizarBusqueda(producto.nombre).includes(consulta)
            || normalizarBusqueda(producto.codigo).includes(consulta)
            || normalizarBusqueda(producto.codigoBarras).includes(consulta);
    });

    // Primero lo que se puede vender y, dentro de cada grupo, por nombre.
    lista.sort((a, b) => {
        const vendibleA = productoVendible(a) ? 0 : 1;
        const vendibleB = productoVendible(b) ? 0 : 1;

        if (vendibleA !== vendibleB) {
            return vendibleA - vendibleB;
        }

        return String(a.nombre || '').localeCompare(String(b.nombre || ''), 'es');
    });

    return lista;
}

/**
 * Estado visual del stock. Usa el umbral de stock bajo configurado y un
 * valor crítico visual (1 unidad); no cambia ninguna regla de negocio.
 */
function estadoStockProducto(producto) {
    const stock = Number(producto.cantidad) || 0;
    const unidad = abreviaturaUnidad(producto.unidadMedida);

    if (stock <= 0) {
        return { clase: 'agotado', texto: 'Agotado' };
    }
    if (stock <= SELECTOR_CRITICO) {
        return { clase: 'critico', texto: `Crítico · ${formatearCantidad(stock)} ${unidad}` };
    }
    if (stock <= umbralStockBajo) {
        return { clase: 'bajo', texto: `Bajo · ${formatearCantidad(stock)} ${unidad}` };
    }
    return { clase: 'ok', texto: `${formatearCantidad(stock)} ${unidad}` };
}

/** Producto cuyo código interno o de barras coincide exactamente. */
function productoPorCodigoExacto(texto) {
    const buscado = String(texto || '').trim().toLowerCase();

    if (!buscado) return null;

    return productosActuales.find(producto => {
        const estado = String(producto.estado || '').toLowerCase();

        if (estado === 'inactivo' || estado === 'descontinuado') {
            return false;
        }

        return String(producto.codigoBarras || '').toLowerCase() === buscado
            || String(producto.codigo || '').toLowerCase() === buscado;
    }) || null;
}

// Llena el filtro con las categorías de los productos del local.
function pintarCategoriasSelector() {
    const actual = selectorCategoria;

    const categorias = [...new Set(
        productosActuales
            .map(producto => String(producto.categoria || '').trim())
            .filter(Boolean)
    )].sort((a, b) => a.localeCompare(b, 'es'));

    selectorCategoriaSelect.innerHTML = '';
    selectorCategoriaSelect.appendChild(new Option('Todas las categorías', ''));

    categorias.forEach(categoria => {
        selectorCategoriaSelect.appendChild(new Option(categoria, categoria));
    });

    selectorCategoria = categorias.includes(actual) ? actual : '';
    selectorCategoriaSelect.value = selectorCategoria;
}

function textoVacioSelector(texto) {
    const parrafo = document.createElement('p');
    parrafo.className = 'selector-vacio';
    parrafo.textContent = texto;
    return parrafo;
}

// Pinta los resultados del filtro actual. La selección no se toca.
function renderizarSelector() {
    selectorFiltrados = productosParaSelector();
    selectorVisibles = 0;
    selectorLista.innerHTML = '';
    selectorListaPie.innerHTML = '';

    if (inventarioEstado === 'cargando') {
        selectorLista.appendChild(textoVacioSelector('Cargando productos...'));
        return;
    }

    if (inventarioEstado === 'error') {
        selectorLista.appendChild(textoVacioSelector(
            'No se pudo cargar el inventario. Revisa el panel de inventario e inténtalo de nuevo.'
        ));
        return;
    }

    if (productosActuales.length === 0) {
        selectorLista.appendChild(textoVacioSelector(
            'Todavía no hay productos registrados. Registra inventario para poder vender.'
        ));
        return;
    }

    if (selectorFiltrados.length === 0) {
        selectorLista.appendChild(textoVacioSelector(
            'No hay productos que coincidan con la búsqueda o la categoría.'
        ));
        return;
    }

    cargarMasResultadosSelector();
}

/**
 * Carga los resultados por lotes: con miles de productos no se crean
 * miles de tarjetas de una vez.
 */
function cargarMasResultadosSelector() {
    const hasta = Math.min(selectorVisibles + SELECTOR_LOTE, selectorFiltrados.length);
    const fragmento = document.createDocumentFragment();

    for (let i = selectorVisibles; i < hasta; i++) {
        fragmento.appendChild(crearTarjetaSelector(selectorFiltrados[i]));
    }

    selectorLista.appendChild(fragmento);
    selectorVisibles = hasta;
    pintarPieListaSelector();
}

function pintarPieListaSelector() {
    selectorListaPie.innerHTML = '';

    const restantes = selectorFiltrados.length - selectorVisibles;

    if (restantes > 0) {
        const boton = document.createElement('button');
        boton.type = 'button';
        boton.className = 'btn btn-secondary btn-small selector-mas';
        boton.textContent = `Mostrar ${formatearNumero(Math.min(SELECTOR_LOTE, restantes))} más`
            + ` (${formatearNumero(restantes)} restantes)`;
        boton.addEventListener('click', cargarMasResultadosSelector);
        selectorListaPie.appendChild(boton);
        return;
    }

    const total = document.createElement('p');
    total.className = 'selector-total';
    total.textContent = `${formatearNumero(selectorFiltrados.length)} `
        + (selectorFiltrados.length === 1 ? 'producto' : 'productos');
    selectorListaPie.appendChild(total);
}

function crearTarjetaSelector(producto) {
    const tarjeta = document.createElement('div');
    tarjeta.className = 'selector-producto';
    tarjeta.dataset.id = producto.idProducto;

    const vendible = productoVendible(producto);

    if (!vendible) {
        tarjeta.classList.add('agotado');
    }
    if (selectorSeleccion.has(producto.idProducto)) {
        tarjeta.classList.add('seleccionado');
    }

    tarjeta.appendChild(fotoProductoSelector(producto));

    const info = document.createElement('div');
    info.className = 'selector-info';

    const nombre = document.createElement('span');
    nombre.className = 'selector-nombre';
    nombre.textContent = producto.nombre || 'Producto';

    const referencia = [producto.codigo, producto.codigoBarras]
        .filter(Boolean)
        .join(' · ');

    const meta = document.createElement('span');
    meta.className = 'selector-meta';
    meta.textContent = referencia || 'Sin código';

    info.append(nombre, meta);

    if (producto.categoria) {
        const categoria = document.createElement('span');
        categoria.className = 'selector-categoria';
        categoria.textContent = producto.categoria;
        info.appendChild(categoria);
    }

    tarjeta.appendChild(info);

    const lado = document.createElement('div');
    lado.className = 'selector-lado';

    const precio = document.createElement('span');
    precio.className = 'selector-precio';
    precio.textContent = formatearMoneda(producto.precioVenta);

    const estado = estadoStockProducto(producto);
    const stock = document.createElement('span');
    stock.className = 'selector-stock ' + estado.clase;
    stock.textContent = estado.texto;

    const accion = document.createElement('div');
    accion.className = 'selector-accion';
    accion.appendChild(accionSelector(producto, vendible));

    lado.append(precio, stock, accion);
    tarjeta.appendChild(lado);

    if (vendible) {
        tarjeta.tabIndex = 0;
        tarjeta.setAttribute('role', 'button');
        tarjeta.setAttribute('aria-label', `Agregar ${producto.nombre} a la venta`);

        tarjeta.addEventListener('click', evento => {
            if (evento.target.closest('.selector-accion')) return;
            seleccionarEnSelector(producto);
        });

        tarjeta.addEventListener('keydown', evento => {
            if (evento.key !== 'Enter' && evento.key !== ' ') return;
            if (evento.target.closest('.selector-accion')) return;

            evento.preventDefault();
            seleccionarEnSelector(producto);
        });
    } else {
        tarjeta.setAttribute('aria-disabled', 'true');
        tarjeta.title = 'Sin existencias disponibles';
    }

    return tarjeta;
}

function fotoProductoSelector(producto) {
    const marco = document.createElement('div');
    marco.className = 'selector-foto';

    const marcador = document.createElement('span');
    marcador.className = 'selector-foto-vacia';
    marcador.innerHTML = '<svg xmlns="http://www.w3.org/2000/svg" fill="none" '
        + 'viewBox="0 0 24 24" stroke="currentColor" stroke-width="1.6" aria-hidden="true">'
        + '<path stroke-linecap="round" stroke-linejoin="round" '
        + 'd="M20 7l-8-4-8 4m16 0l-8 4m8-4v10l-8 4m0-14L4 7m8 4v10M4 7v10l8 4"/></svg>';
    marco.appendChild(marcador);

    if (!producto.imagen) {
        return marco;
    }

    const imagen = document.createElement('img');
    imagen.src = urlFotoProducto(producto);
    imagen.alt = '';
    imagen.loading = 'lazy';
    imagen.decoding = 'async';

    imagen.addEventListener('load', () => {
        marcador.hidden = true;
    });
    imagen.addEventListener('error', () => {
        imagen.remove();
    });

    marco.appendChild(imagen);
    return marco;
}

// Acción de la tarjeta: "Agregar" o el control de cantidad si ya está elegido.
function accionSelector(producto, vendible) {
    if (!vendible) {
        const noDisponible = document.createElement('span');
        noDisponible.className = 'selector-no-disponible';
        noDisponible.textContent = 'No disponible';
        return noDisponible;
    }

    if (!selectorSeleccion.has(producto.idProducto)) {
        const agregar = document.createElement('button');
        agregar.type = 'button';
        agregar.className = 'btn btn-secondary btn-small selector-agregar';
        agregar.textContent = 'Agregar';
        agregar.addEventListener('click', evento => {
            evento.stopPropagation();
            agregarASeleccion(producto, 1);
        });

        return agregar;
    }

    const item = selectorSeleccion.get(producto.idProducto);
    const unidad = unidadDelProducto(producto);
    const disponible = disponibleParaVender(producto);

    const grupo = document.createElement('div');
    grupo.className = 'selector-grupo-cantidad';

    const stepper = document.createElement('div');
    stepper.className = 'selector-stepper';

    const restar = document.createElement('button');
    restar.type = 'button';
    restar.textContent = '−';
    restar.setAttribute('aria-label', `Quitar una unidad de ${producto.nombre}`);
    restar.disabled = item.cantidad <= (unidad.permiteDecimales ? 0.01 : 1);
    restar.addEventListener('click', evento => {
        evento.stopPropagation();
        ajustarCantidadSeleccion(producto.idProducto, -1);
    });

    const cantidad = document.createElement('input');
    cantidad.type = 'number';
    cantidad.value = item.cantidad;
    cantidad.min = unidad.permiteDecimales ? '0.01' : '1';
    cantidad.step = unidad.permiteDecimales ? '0.01' : '1';
    cantidad.max = String(disponible);
    cantidad.dataset.cantidad = producto.idProducto;
    cantidad.setAttribute('aria-label', `Cantidad de ${producto.nombre}`);
    cantidad.addEventListener('click', evento => evento.stopPropagation());
    cantidad.addEventListener('keydown', evento => {
        evento.stopPropagation();

        if (!unidad.permiteDecimales
                && ['.', ',', 'e', 'E', '+', '-'].includes(evento.key)) {
            evento.preventDefault();
        }
        if (evento.key === 'Enter') {
            evento.preventDefault();
            cantidad.blur();
        }
    });
    cantidad.addEventListener('change', () => {
        fijarCantidadSeleccion(producto.idProducto, cantidad.value);
    });

    const sumar = document.createElement('button');
    sumar.type = 'button';
    sumar.textContent = '+';
    sumar.setAttribute('aria-label', `Agregar una unidad de ${producto.nombre}`);
    sumar.disabled = item.cantidad >= disponible;
    sumar.addEventListener('click', evento => {
        evento.stopPropagation();
        ajustarCantidadSeleccion(producto.idProducto, 1);
    });

    stepper.append(restar, cantidad, sumar);

    const quitar = document.createElement('button');
    quitar.type = 'button';
    quitar.className = 'selector-quitar';
    quitar.textContent = '×';
    quitar.title = 'Quitar de la selección';
    quitar.setAttribute('aria-label', `Quitar ${producto.nombre} de la selección`);
    quitar.addEventListener('click', evento => {
        evento.stopPropagation();
        quitarDeSeleccion(producto.idProducto);
    });

    grupo.append(stepper, quitar);
    return grupo;
}

function actualizarTarjetaSelector(idProducto) {
    const tarjeta = selectorLista.querySelector(
        `.selector-producto[data-id="${idProducto}"]`
    );

    if (!tarjeta) return;

    const producto = selectorFiltrados.find(
        item => String(item.idProducto) === String(idProducto)
    );

    if (!producto) return;

    tarjeta.classList.toggle('seleccionado', selectorSeleccion.has(producto.idProducto));

    const accion = tarjeta.querySelector('.selector-accion');

    if (!accion) return;

    accion.innerHTML = '';
    accion.appendChild(accionSelector(producto, productoVendible(producto)));
}

function avisoSelector(texto, tipo = '') {
    selectorMensaje.textContent = texto;
    selectorMensaje.className = 'form-message selector-mensaje ' + tipo;
}

// ------------------------------------------------------------------
// Apertura y cierre del modal
// ------------------------------------------------------------------

function abrirSelectorProductos(productoInicial) {
    if (!selectorModal || selectorAbierto) return;

    selectorFocoPrevio = document.activeElement;
    selectorAbierto = true;
    selectorConsulta = '';
    selectorCategoria = '';
    selectorSeleccion.clear();
    selectorUltimoEscaneo = { codigo: '', momento: 0 };

    window.clearTimeout(selectorTemporizador);

    selectorBusquedaInput.value = '';
    selectorBusquedaLimpiar.hidden = true;
    selectorCategoriaSelect.value = '';
    avisoSelector('');

    pintarCategoriasSelector();
    renderizarSelector();
    pintarSeleccionSelector();

    const colapsada = window.matchMedia('(max-width: 980px)').matches;

    selectorSeleccionPanel.classList.toggle('colapsada', colapsada);
    selectorSeleccionToggle.textContent = colapsada ? 'Ver' : 'Ocultar';
    selectorSeleccionToggle.setAttribute('aria-expanded', String(!colapsada));

    selectorModal.classList.add('show');
    selectorModal.setAttribute('aria-hidden', 'false');
    document.body.style.overflow = 'hidden';

    if (productoInicial) {
        agregarASeleccion(productoInicial, 1, { silencioso: true });
    }

    // El lector de códigos escribe en el buscador. Se enfoca al abrir en
    // equipos con teclado o ratón; en móviles no, para no abrir el teclado.
    if (window.matchMedia('(pointer: fine)').matches) {
        window.setTimeout(() => {
            if (selectorAbierto) selectorBusquedaInput.focus();
        }, 60);
    }
}

function cerrarSelectorProductos() {
    if (!selectorAbierto) return;

    selectorAbierto = false;
    selectorModal.classList.remove('show');
    selectorModal.setAttribute('aria-hidden', 'true');
    document.body.style.overflow = '';
    window.clearTimeout(selectorTemporizador);

    if (selectorFocoPrevio && typeof selectorFocoPrevio.focus === 'function') {
        try {
            selectorFocoPrevio.focus();
        } catch (error) {
            // El elemento ya no está en el documento.
        }
    }

    selectorFocoPrevio = null;
}

// ------------------------------------------------------------------
// Selección temporal de productos
// ------------------------------------------------------------------

function seleccionarEnSelector(producto) {
    if (selectorSeleccion.has(producto.idProducto)) {
        // Ya está elegido: se lleva el foco al campo de cantidad para
        // ajustarlo sin crear líneas duplicadas.
        const campo = selectorSeleccionLista.querySelector(
            `[data-cantidad="${producto.idProducto}"]`
        );

        if (campo) {
            campo.focus();
            if (typeof campo.select === 'function') campo.select();
        }
        return;
    }

    agregarASeleccion(producto, 1);
}

function agregarASeleccion(producto, cantidad = 1, opciones = {}) {
    if (!producto) return false;

    if (!productoVendible(producto)) {
        avisoSelector(`"${producto.nombre}" no tiene existencias disponibles.`, 'error');
        return false;
    }

    const disponible = disponibleParaVender(producto);
    const actual = selectorSeleccion.get(producto.idProducto);
    const base = actual ? actual.cantidad : 0;
    const unidad = unidadDelProducto(producto);
    const nueva = redondearCantidad(base + cantidad);

    if (disponible <= 0) {
        avisoSelector(
            `"${producto.nombre}" no tiene más existencias disponibles para esta venta.`,
            'error'
        );
        return false;
    }

    if (!unidad.permiteDecimales && !Number.isInteger(nueva)) {
        avisoSelector(
            `La unidad "${unidad.nombre}" no admite decimales. `
            + `Usa una cantidad entera de "${producto.nombre}".`,
            'error'
        );
        return false;
    }

    if (nueva > disponible) {
        avisoSelector(
            `Solo hay ${formatearCantidad(disponible)} `
            + `${abreviaturaUnidad(producto.unidadMedida)} disponibles de "${producto.nombre}".`,
            'error'
        );
        return false;
    }

    selectorSeleccion.set(producto.idProducto, {
        producto,
        cantidad: nueva,
        precio: actual ? actual.precio : (Number(producto.precioVenta) || 0)
    });

    actualizarTarjetaSelector(producto.idProducto);
    pintarSeleccionSelector();

    if (!opciones.silencioso) {
        avisoSelector(`"${producto.nombre}" agregado a la selección.`, 'success');
    }

    return true;
}

function quitarDeSeleccion(idProducto) {
    if (!selectorSeleccion.has(idProducto)) return;

    selectorSeleccion.delete(idProducto);
    actualizarTarjetaSelector(idProducto);
    pintarSeleccionSelector();
}

function ajustarCantidadSeleccion(idProducto, paso) {
    const item = selectorSeleccion.get(idProducto);

    if (!item) return;

    // Al restar por debajo de la unidad mínima se quita la línea, en lugar
    // de dejar una cantidad inválida (pasa con unidades fraccionarias).
    if (paso < 0) {
        const unidad = unidadDelProducto(item.producto);
        const minimo = unidad.permiteDecimales ? 0.01 : 1;

        if (redondearCantidad(item.cantidad + paso) < minimo) {
            quitarDeSeleccion(idProducto);
            return;
        }
    }

    fijarCantidadSeleccion(idProducto, item.cantidad + paso, { silencioso: true });
}

function fijarCantidadSeleccion(idProducto, valor, opciones = {}) {
    const item = selectorSeleccion.get(idProducto);

    if (!item) return;

    const producto = item.producto;
    const unidad = unidadDelProducto(producto);
    const numero = Number(String(valor).replace(',', '.'));
    const minimo = unidad.permiteDecimales ? 0.01 : 1;

    if (!Number.isFinite(numero) || numero <= 0) {
        avisoSelector('La cantidad debe ser mayor que cero.', 'error');
        actualizarTarjetaSelector(idProducto);
        pintarSeleccionSelector();
        return;
    }

    if (!unidad.permiteDecimales && !Number.isInteger(numero)) {
        avisoSelector(`La unidad "${unidad.nombre}" no admite decimales.`, 'error');
        actualizarTarjetaSelector(idProducto);
        return;
    }

    if (Math.abs(Math.round(numero * 100) - numero * 100) > 1e-6) {
        avisoSelector('La cantidad admite máximo 2 decimales.', 'error');
        actualizarTarjetaSelector(idProducto);
        return;
    }

    const disponible = disponibleParaVender(producto);
    let cantidadFinal = redondearCantidad(numero);

    if (cantidadFinal > disponible) {
        cantidadFinal = Math.max(minimo, disponible);
        avisoSelector(
            `Solo hay ${formatearCantidad(disponible)} `
            + `${abreviaturaUnidad(producto.unidadMedida)} disponibles de "${producto.nombre}".`,
            'error'
        );
    } else if (!opciones.silencioso) {
        avisoSelector('');
    }

    item.cantidad = cantidadFinal;
    actualizarTarjetaSelector(idProducto);
    pintarSeleccionSelector();
}

function cambiarPrecioSeleccion(idProducto, valor) {
    const item = selectorSeleccion.get(idProducto);

    if (!item) return;

    const numero = Number(String(valor).replace(',', '.'));

    if (!Number.isFinite(numero) || numero < 0) {
        avisoSelector('El precio no puede ser negativo.', 'error');
        pintarSeleccionSelector();
        return;
    }

    item.precio = Math.round(numero * 100) / 100;
    pintarSeleccionSelector();
    actualizarTarjetaSelector(idProducto);
}

// ------------------------------------------------------------------
// Panel de seleccionados y resumen inferior
// ------------------------------------------------------------------

function pintarSeleccionSelector() {
    selectorSeleccionLista.innerHTML = '';

    const items = [...selectorSeleccion.values()];
    let subtotal = 0;

    items.forEach(item => {
        subtotal += Math.round(item.cantidad * item.precio * 100) / 100;
        selectorSeleccionLista.appendChild(filaSeleccionSelector(item));
    });

    if (items.length === 0) {
        const vacio = document.createElement('p');
        vacio.className = 'selector-seleccion-vacia';
        vacio.textContent = 'Aún no has seleccionado productos.';
        selectorSeleccionLista.appendChild(vacio);
    }

    const total = items.length;

    selectorCuenta.textContent = formatearNumero(total);
    selectorResumenTexto.textContent = total === 0
        ? '0 productos seleccionados'
        : `${formatearNumero(total)} ${total === 1 ? 'producto seleccionado' : 'productos seleccionados'}`;
    selectorSubtotal.textContent = formatearMoneda(subtotal);
    selectorAgregarBtn.disabled = total === 0;
}

function filaSeleccionSelector(item) {
    const producto = item.producto;
    const unidad = unidadDelProducto(producto);

    const contenedor = document.createElement('div');
    contenedor.className = 'selector-seleccion-item';
    contenedor.dataset.id = producto.idProducto;

    const nombre = document.createElement('span');
    nombre.className = 'selector-item-nombre';
    nombre.textContent = producto.nombre;
    nombre.title = producto.nombre;

    const campos = document.createElement('div');
    campos.className = 'selector-item-campos';

    const cantidadCampo = document.createElement('label');
    cantidadCampo.textContent = 'Cantidad';

    const cantidadInput = document.createElement('input');
    cantidadInput.type = 'number';
    cantidadInput.min = unidad.permiteDecimales ? '0.01' : '1';
    cantidadInput.step = unidad.permiteDecimales ? '0.01' : '1';
    cantidadInput.max = String(disponibleParaVender(producto));
    cantidadInput.value = item.cantidad;
    cantidadInput.dataset.cantidad = producto.idProducto;
    cantidadInput.setAttribute('aria-label', `Cantidad de ${producto.nombre}`);
    cantidadInput.addEventListener('keydown', evento => {
        if (!unidad.permiteDecimales
                && ['.', ',', 'e', 'E', '+', '-'].includes(evento.key)) {
            evento.preventDefault();
        }
        if (evento.key === 'Enter') {
            evento.preventDefault();
            cantidadInput.blur();
        }
    });
    cantidadInput.addEventListener('change', () => {
        fijarCantidadSeleccion(producto.idProducto, cantidadInput.value);
    });
    cantidadCampo.appendChild(cantidadInput);

    const precioCampo = document.createElement('label');
    precioCampo.textContent = 'Precio';

    const precioInput = document.createElement('input');
    precioInput.type = 'number';
    precioInput.min = '0';
    precioInput.step = '0.01';
    precioInput.value = item.precio;
    precioInput.setAttribute('aria-label', `Precio unitario de ${producto.nombre}`);
    precioInput.addEventListener('change', () => {
        cambiarPrecioSeleccion(producto.idProducto, precioInput.value);
    });
    precioCampo.appendChild(precioInput);

    campos.append(cantidadCampo, precioCampo);

    const pie = document.createElement('div');
    pie.className = 'selector-item-pie';

    const subtotal = document.createElement('span');
    subtotal.className = 'selector-item-subtotal';
    subtotal.textContent = formatearMoneda(item.cantidad * item.precio);

    const quitar = document.createElement('button');
    quitar.type = 'button';
    quitar.className = 'selector-quitar';
    quitar.textContent = '×';
    quitar.title = 'Quitar de la selección';
    quitar.setAttribute('aria-label', `Quitar ${producto.nombre} de la selección`);
    quitar.addEventListener('click', () => quitarDeSeleccion(producto.idProducto));

    pie.append(subtotal, quitar);

    contenedor.append(nombre, campos, pie);
    return contenedor;
}

// ------------------------------------------------------------------
// Confirmación: pasa la selección al carrito con la lógica existente
// ------------------------------------------------------------------

function confirmarSeleccionSelector() {
    if (selectorSeleccion.size === 0) return;

    // Se valida todo antes de tocar el carrito: o se agrega todo o nada.
    const lineas = [];
    const errores = [];

    selectorSeleccion.forEach(item => {
        const actual = productosActuales.find(
            producto => producto.idProducto === item.producto.idProducto
        ) || item.producto;

        const validacion = validarLineaVenta(actual, item.cantidad, item.precio);

        if (validacion.ok) {
            lineas.push({ producto: actual, cantidad: item.cantidad, precio: item.precio });
        } else {
            errores.push(validacion.mensaje);
        }
    });

    if (errores.length > 0) {
        avisoSelector(errores[0], 'error');
        return;
    }

    lineas.forEach(linea => {
        agregarProductoAlCarrito(linea.producto, linea.cantidad, linea.precio);
    });

    const total = lineas.length;

    selectorSeleccion.clear();
    cerrarSelectorProductos();
    pintarCarrito();

    mostrarMensajeVenta(
        total === 1
            ? '1 producto agregado a la venta.'
            : `${formatearNumero(total)} productos agregados a la venta.`,
        'success'
    );
}

// ------------------------------------------------------------------
// Lector de códigos de barras (teclado) y teclado del modal
// ------------------------------------------------------------------

function procesarCodigoSelector() {
    const texto = selectorBusquedaInput.value.trim();

    if (!texto) return;

    // Se recalcula el filtro por si el usuario pulsa Enter antes de que
    // se ejecute la búsqueda con retardo.
    selectorFiltrados = productosParaSelector();

    const ahora = Date.now();

    // Una misma lectura no se agrega dos veces seguidas. La ventana es
    // corta para no bloquear el escaneo intencional del mismo producto
    // (por ejemplo, dos unidades del mismo artículo).
    if (selectorUltimoEscaneo.codigo === texto
            && ahora - selectorUltimoEscaneo.momento < 350) {
        return;
    }

    const exacto = productoPorCodigoExacto(texto);

    if (exacto) {
        selectorUltimoEscaneo = { codigo: texto, momento: ahora };

        if (agregarASeleccion(exacto, 1, { silencioso: true })) {
            selectorBusquedaInput.value = '';
            selectorBusquedaLimpiar.hidden = true;
            selectorConsulta = '';
            renderizarSelector();
            avisoSelector(
                `"${exacto.nombre}" agregado. Escanea o busca el siguiente producto.`,
                'success'
            );
            selectorBusquedaInput.focus();
        }

        return;
    }

    // Si el texto deja un único resultado, se agrega sin obligar a pulsar.
    if (selectorFiltrados.length === 1) {
        if (agregarASeleccion(selectorFiltrados[0], 1)) {
            selectorBusquedaInput.value = '';
            selectorBusquedaLimpiar.hidden = true;
            selectorConsulta = '';
            renderizarSelector();
        }
        return;
    }

    avisoSelector(
        'No se encontró un producto con ese código. Revisa el código o selecciónalo de la lista.',
        'error'
    );
}

function selectorKeydown(evento) {
    if (!selectorAbierto) return;

    if (evento.key === 'Escape') {
        evento.preventDefault();
        cerrarSelectorProductos();
        return;
    }

    if (evento.key !== 'Tab') return;

    // El foco se queda dentro del modal mientras está abierto.
    const enfocables = [...selectorModal.querySelectorAll(
        'button:not([disabled]), input:not([disabled]), select:not([disabled]), [tabindex="0"]'
    )].filter(elemento => elemento.offsetParent !== null);

    if (enfocables.length === 0) return;

    const primero = enfocables[0];
    const ultimo = enfocables[enfocables.length - 1];

    if (evento.shiftKey && document.activeElement === primero) {
        evento.preventDefault();
        ultimo.focus();
    } else if (!evento.shiftKey && document.activeElement === ultimo) {
        evento.preventDefault();
        primero.focus();
    }
}

// ------------------------------------------------------------------
// Eventos del selector
// ------------------------------------------------------------------

if (abrirSelectorBtn) {
    abrirSelectorBtn.addEventListener('click', () => abrirSelectorProductos());
}

if (selectorModal) {
    selectorModal.addEventListener('click', evento => {
        if (evento.target === selectorModal) cerrarSelectorProductos();
    });
}

if (selectorCerrarBtn) selectorCerrarBtn.addEventListener('click', cerrarSelectorProductos);
if (selectorCancelarBtn) selectorCancelarBtn.addEventListener('click', cerrarSelectorProductos);
if (selectorAgregarBtn) selectorAgregarBtn.addEventListener('click', confirmarSeleccionSelector);

if (selectorSeleccionToggle) {
    selectorSeleccionToggle.addEventListener('click', () => {
        const colapsada = selectorSeleccionPanel.classList.toggle('colapsada');
        selectorSeleccionToggle.setAttribute('aria-expanded', String(!colapsada));
        selectorSeleccionToggle.textContent = colapsada ? 'Ver' : 'Ocultar';
    });
}

if (selectorBusquedaInput) {
    selectorBusquedaInput.addEventListener('input', () => {
        selectorConsulta = selectorBusquedaInput.value;
        selectorBusquedaLimpiar.hidden = !selectorConsulta;

        window.clearTimeout(selectorTemporizador);
        selectorTemporizador = window.setTimeout(() => {
            renderizarSelector();
            selectorLista.scrollTop = 0;
        }, 120);
    });

    selectorBusquedaInput.addEventListener('keydown', evento => {
        if (evento.key !== 'Enter') return;
        if (evento.repeat) return;

        evento.preventDefault();
        procesarCodigoSelector();
    });
}

if (selectorBusquedaLimpiar) {
    selectorBusquedaLimpiar.addEventListener('click', () => {
        selectorBusquedaInput.value = '';
        selectorConsulta = '';
        selectorBusquedaLimpiar.hidden = true;
        renderizarSelector();
        selectorBusquedaInput.focus();
    });
}

if (selectorCategoriaSelect) {
    selectorCategoriaSelect.addEventListener('change', () => {
        selectorCategoria = selectorCategoriaSelect.value;
        renderizarSelector();
        selectorLista.scrollTop = 0;
    });
}

document.addEventListener('keydown', selectorKeydown);

/** Unidades del producto que ya están en el carrito. */
function cantidadEnCarrito(idProducto) {
    return carrito
        .filter(item => item.idProducto === idProducto)
        .reduce((suma, item) => suma + Number(item.cantidad || 0), 0);
}

/** Existencias que aún se pueden agregar a esta venta. */
function disponibleParaVender(producto) {
    const stock = Number(producto && producto.cantidad) || 0;
    return Math.max(0, stock - cantidadEnCarrito(producto.idProducto));
}

/**
 * Reglas de una línea de venta, idénticas a las que valida el backend.
 * Se usan tanto al agregar desde el selector como al confirmar la venta.
 */
function validarLineaVenta(producto, cantidad, precio) {
    if (!producto) {
        return { ok: false, mensaje: 'Selecciona un producto para agregarlo a la venta.' };
    }

    if (!Number.isFinite(cantidad) || cantidad <= 0) {
        return { ok: false, mensaje: 'La cantidad debe ser mayor que cero.' };
    }

    if (!Number.isFinite(precio) || precio < 0) {
        return { ok: false, mensaje: 'El precio no puede ser negativo.' };
    }

    const unidad = unidadDelProducto(producto);

    if (!unidad.permiteDecimales && !Number.isInteger(cantidad)) {
        return {
            ok: false,
            mensaje: `La unidad "${unidad.nombre}" no admite decimales. `
                + `Usa una cantidad entera de "${producto.nombre}".`
        };
    }

    // Se permiten máximo 2 decimales (se compara con tolerancia por los
    // errores de punto flotante de JavaScript).
    if (Math.abs(Math.round(cantidad * 100) - cantidad * 100) > 1e-6) {
        return { ok: false, mensaje: 'La cantidad admite máximo 2 decimales.' };
    }

    const disponible = Number(producto.cantidad) || 0;
    const yaEnCarrito = cantidadEnCarrito(producto.idProducto);

    if (cantidad + yaEnCarrito > disponible) {
        return {
            ok: false,
            mensaje: `Solo hay ${formatearCantidad(disponible)} `
                + `${abreviaturaUnidad(producto.unidadMedida)} de "${producto.nombre}".`
        };
    }

    return { ok: true };
}

/**
 * Agrega una línea al carrito. Si el producto ya está, suma la cantidad;
 * nunca crea dos líneas del mismo producto.
 */
function agregarProductoAlCarrito(producto, cantidad, precio) {
    const validacion = validarLineaVenta(producto, cantidad, precio);

    if (!validacion.ok) {
        return validacion;
    }

    const precioRedondeado = Math.round(precio * 100) / 100;
    const existente = carrito.find(item => item.idProducto === producto.idProducto);

    if (existente) {
        existente.cantidad = Math.round((existente.cantidad + cantidad) * 100) / 100;
        existente.precioUnitario = precioRedondeado;
    } else {
        carrito.push({
            idProducto: producto.idProducto,
            codigo: producto.codigo,
            nombre: producto.nombre,
            unidadMedida: producto.unidadMedida,
            cantidad: Math.round(cantidad * 100) / 100,
            precioUnitario: precioRedondeado
        });
    }

    return { ok: true };
}

function pintarCarrito() {
    carritoBody.innerHTML = '';
    cartCount.textContent = formatearNumero(carrito.length);

    if (carrito.length === 0) {
        const fila = document.createElement('tr');
        const celda = document.createElement('td');
        celda.colSpan = 5;
        celda.className = 'empty-row';
        celda.textContent = 'La venta no tiene productos. Agrega al menos uno.';
        fila.appendChild(celda);
        carritoBody.appendChild(fila);
    } else {
        let total = 0;

        carrito.forEach((item, indice) => {
            const fila = document.createElement('tr');

            const celdaProducto = document.createElement('td');
            celdaProducto.dataset.label = 'Producto';
            const nombre = document.createElement('span');
            nombre.className = 'cart-product';
            nombre.textContent = item.nombre;

            const codigo = document.createElement('span');
            codigo.className = 'cell-sub';
            codigo.textContent = item.codigo;
            celdaProducto.append(nombre, codigo);
            fila.appendChild(celdaProducto);

            fila.appendChild(crearCelda(
                `${formatearCantidad(item.cantidad)} ${abreviaturaUnidad(item.unidadMedida)}`,
                'Cantidad'
            ));
            fila.appendChild(crearCelda(formatearMoneda(item.precioUnitario), 'Precio'));

            const subtotal = item.cantidad * item.precioUnitario;
            total += subtotal;
            fila.appendChild(crearCelda(formatearMoneda(subtotal), 'Subtotal'));

            const celdaAccion = document.createElement('td');
            const boton = document.createElement('button');
            boton.type = 'button';
            boton.className = 'btn-remove';
            boton.title = 'Quitar de la venta';
            boton.textContent = '×';
            boton.addEventListener('click', () => {
                carrito.splice(indice, 1);
                pintarCarrito();
            });
            celdaAccion.appendChild(boton);
            fila.appendChild(celdaAccion);

            carritoBody.appendChild(fila);
        });

        carritoTotal.textContent = formatearMoneda(total);
    }

    if (carrito.length === 0) {
        carritoTotal.textContent = formatearMoneda(0);
    }

    registrarVentaBtn.disabled = carrito.length === 0;
    vaciarCarritoBtn.disabled = carrito.length === 0;
}

function vaciarCarrito() {
    carrito = [];
    pintarCarrito();
    mostrarMensajeVenta('Se vació la venta.', 'info');
}

async function registrarVenta() {
    if (!idEmpresaActual) {
        mostrarMensajeVenta('No se encontró la empresa de la sesión. Vuelve a iniciar sesión.', 'error');
        return;
    }

    if (carrito.length === 0) {
        mostrarMensajeVenta('Agrega al menos un producto a la venta.', 'error');
        return;
    }

    const metodoPago = ventaMetodoPago ? ventaMetodoPago.value : 'EFECTIVO';
    let fiado = null;

    if (metodoPago === 'FIADO') {
        const nombre = ventaFiadoNombre ? ventaFiadoNombre.value.trim() : '';

        if (!nombre) {
            mostrarMensajeVenta('Escribe el nombre de la persona que queda debiendo.', 'error');
            if (ventaFiadoNombre) ventaFiadoNombre.focus();
            return;
        }

        fiado = {
            deudorNombre: nombre,
            deudorDocumento: ventaFiadoDocumento ? ventaFiadoDocumento.value.trim() : '',
            deudorTelefono: ventaFiadoTelefono ? ventaFiadoTelefono.value.trim() : '',
            nota: ventaFiadoNota ? ventaFiadoNota.value.trim() : '',
            fechaVencimiento: ventaFiadoVence && ventaFiadoVence.value
                ? new Date(`${ventaFiadoVence.value}T23:59:59`).toISOString()
                : null
        };
    }

    const textoBoton = registrarVentaBtn.textContent;
    registrarVentaBtn.disabled = true;
    registrarVentaBtn.textContent = 'Registrando...';

    try {
        const cuerpo = {
            idUsuario: idEmpresaActual,
            idUsuarioActual: idUsuarioActual,
            metodoPago,
            items: carrito.map(item => ({
                idProducto: item.idProducto,
                cantidad: item.cantidad,
                precioUnitario: item.precioUnitario
            }))
        };

        if (fiado) cuerpo.fiado = fiado;

        const datos = await Api.json('/api/ventas', {
            method: 'POST',
            body: cuerpo
        });

        const totalVenta = datos.venta ? Number(datos.venta.total) : 0;

        carrito = [];
        pintarCarrito();
        pintarResumenVentas(datos.resumen);
        pintarVentas(datos.ventas || []);

        if (datos.productos) {
            pintarProductos(datos.productos);
        }

        if (datos.resumenInventario) {
            pintarResumen(datos.resumenInventario);
        }

        if (ventaMetodoPago) {
            ventaMetodoPago.value = 'EFECTIVO';
            actualizarCamposFiado();
        }
        [ventaFiadoNombre, ventaFiadoDocumento, ventaFiadoTelefono,
            ventaFiadoVence, ventaFiadoNota].forEach(campo => {
            if (campo) campo.value = '';
        });

        if (metodoPago === 'FIADO') {
            mostrarMensajeVenta(
                `Crédito por ${formatearMoneda(totalVenta)} a nombre de ${fiado.deudorNombre}. Queda en Créditos.`,
                'success'
            );
            cargarFiados();
        } else {
            mostrarMensajeVenta(
                `Venta registrada por ${formatearMoneda(totalVenta)} en ${metodoPago.toLowerCase()}.`,
                'success'
            );
        }

        if (rolActual === 'Empleado') {
            cargarCaja();
        }

    } catch (error) {
        console.error('Error al registrar la venta:', error);
        mostrarMensajeVenta(error.message || 'No se pudo conectar con el servidor.', 'error');
    } finally {
        registrarVentaBtn.textContent = textoBoton;
        registrarVentaBtn.disabled = carrito.length === 0;
    }
}

function pintarResumenVentas(resumen) {
    if (!resumen) return;

    document.getElementById('statVentasHoy').textContent =
        formatearNumero(resumen.ventasHoy || 0);
    document.getElementById('statIngresosHoy').textContent =
        formatearMoneda(resumen.ingresosHoy);
    document.getElementById('statIngresosTotales').textContent =
        formatearMoneda(resumen.ingresosTotales);
}

function formatearFechaVenta(fecha) {
    if (!fecha) return '—';

    const valor = new Date(fecha);

    if (Number.isNaN(valor.getTime())) return '—';

    return valor.toLocaleString('es-CO', {
        day: '2-digit',
        month: '2-digit',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
    });
}

function etiquetaPago(venta) {
    const metodo = String(venta.metodoPago || '').toUpperCase();

    if (metodo === 'FIADO') return { texto: 'Crédito', clase: 'fiado' };
    if (metodo === 'DIGITAL') return { texto: 'Digital', clase: 'digital' };
    if (metodo === 'EFECTIVO') return { texto: 'Efectivo', clase: 'efectivo' };
    return { texto: '—', clase: '' };
}

function textoReembolso(metodo) {
    const valor = String(metodo || '').toUpperCase();
    if (valor === 'FISICO') return 'Efectivo';
    if (valor === 'DIGITAL') return 'Transferencia';
    return 'Sin reembolso';
}

function pintarVentas(ventas) {
    ventasActuales = ventas || [];
    ventasBody.innerHTML = '';
    ventasCount.textContent = formatearNumero(ventasActuales.length);

    if (ventasActuales.length === 0) {
        const fila = document.createElement('tr');
        const celda = document.createElement('td');
        celda.colSpan = 6;
        celda.className = 'empty-row';
        celda.textContent = 'Aún no hay ventas registradas.';
        fila.appendChild(celda);
        ventasBody.appendChild(fila);
        return;
    }

    ventasActuales.forEach(venta => {
        const detalles = venta.detalles || [];
        const unidades = detalles
            .reduce((suma, detalle) => suma + Number(detalle.cantidad || 0), 0);

        const fila = document.createElement('tr');
        fila.appendChild(crearCelda(`#${venta.idVenta}`, 'Venta'));
        fila.appendChild(crearCelda(formatearFechaVenta(venta.fecha), 'Fecha'));

        const celdaProductos = crearCelda(
            resumenProductosVendidos(detalles.length, unidades),
            'Productos'
        );

        // El empleado ve qué vendedor registró cada venta de su local.
        if (venta.idVendedor && venta.vendedor
                && venta.idVendedor !== idUsuarioActual) {
            const quienVendio = document.createElement('div');
            quienVendio.className = 'cell-sub';
            quienVendio.textContent = `Vendió: ${venta.vendedor}`;
            celdaProductos.appendChild(quienVendio);
        }

        fila.appendChild(celdaProductos);

        const celdaPago = document.createElement('td');
        const pago = etiquetaPago(venta);
        const pagoBadge = document.createElement('span');
        pagoBadge.className = 'badge-pago ' + pago.clase;
        pagoBadge.textContent = pago.texto;
        celdaPago.appendChild(pagoBadge);

        if (venta.devuelta) {
            const devuelta = document.createElement('div');
            devuelta.className = 'cell-sub devuelta';
            devuelta.textContent = 'Devuelta';
            celdaPago.appendChild(devuelta);
        } else if (String(venta.estadoPago || '').toUpperCase() === 'PENDIENTE') {
            const pendiente = document.createElement('div');
            pendiente.className = 'cell-sub';
            pendiente.textContent = 'Saldo pendiente';
            celdaPago.appendChild(pendiente);
        }

        fila.appendChild(celdaPago);
        fila.appendChild(crearCelda(formatearMoneda(venta.total), 'Total'));

        const celdaRecibo = document.createElement('td');
        const boton = document.createElement('button');
        boton.type = 'button';
        boton.className = 'btn btn-secondary btn-small';
        boton.textContent = 'Ver recibo';
        boton.addEventListener('click', () => abrirRecibo(venta));
        celdaRecibo.appendChild(boton);
        fila.appendChild(celdaRecibo);
        ventasBody.appendChild(fila);
    });
}

async function cargarVentas() {
    if (!idEmpresaActual) {
        return;
    }

    try {
        const datos = await Api.json(`/api/ventas/${idEmpresaActual}`);
        pintarResumenVentas(datos.resumen);
        pintarVentas(datos.ventas || []);

    } catch (error) {
        console.error('Error al cargar las ventas:', error);
        ventasBody.innerHTML = '';
        const fila = document.createElement('tr');
        const celda = document.createElement('td');
        celda.colSpan = 6;
        celda.className = 'empty-row';
        celda.textContent = 'No se pudo cargar el historial de ventas. Inténtalo de nuevo.';
        fila.appendChild(celda);
        ventasBody.appendChild(fila);
        mostrarMensajeVenta('No se pudo conectar con el servidor. Revisa la conexión e inténtalo de nuevo.', 'error');
    }
}

/* -------------------------------------------------------------
   Recibo de venta
   ------------------------------------------------------------- */
const reciboModal = document.getElementById('reciboModal');
const reciboClose = document.getElementById('reciboClose');
const reciboCerrar = document.getElementById('reciboCerrar');
const reciboContenido = document.getElementById('reciboContenido');
const reciboMensaje = document.getElementById('reciboMensaje');
const reciboPdfBtn = document.getElementById('reciboPdfBtn');
const reciboImprimirBtn = document.getElementById('reciboImprimirBtn');
const reciboDevolucionBtn = document.getElementById('reciboDevolucionBtn');

const devolucionModal = document.getElementById('devolucionModal');
const devolucionClose = document.getElementById('devolucionClose');
const devolucionCancelar = document.getElementById('devolucionCancelar');
const devolucionConfirmar = document.getElementById('devolucionConfirmar');
const devolucionResumen = document.getElementById('devolucionResumen');
const devolucionAviso = document.getElementById('devolucionAviso');
const devolucionPersona = document.getElementById('devolucionPersona');
const devolucionDocumento = document.getElementById('devolucionDocumento');
const devolucionMotivo = document.getElementById('devolucionMotivo');
const devolucionMetodo = document.getElementById('devolucionMetodo');
const devolucionMetodoCampo = document.getElementById('devolucionMetodoCampo');
const devolucionMensaje = document.getElementById('devolucionMensaje');

let reciboActual = null;
let devolucionVentaActual = null;

function mostrarMensajeRecibo(texto, tipo = '') {
    if (!reciboMensaje) return;
    reciboMensaje.textContent = texto || '';
    reciboMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

function formatearFechaRecibo(valor) {
    if (!valor) return '—';
    const fecha = new Date(valor);
    return Number.isNaN(fecha.getTime())
        ? '—'
        : new Intl.DateTimeFormat('es-CO', { dateStyle: 'long' }).format(fecha);
}

function formatearHoraRecibo(valor) {
    if (!valor) return '—';
    const fecha = new Date(valor);
    return Number.isNaN(fecha.getTime())
        ? '—'
        : new Intl.DateTimeFormat('es-CO', {
            hour: '2-digit',
            minute: '2-digit'
        }).format(fecha);
}

function construirRecibo(venta) {
    const detalles = venta.detalles || [];
    const numero = String(venta.idVenta || '').padStart(6, '0');
    const empresa = nombreEmpresaActual || 'InvenPlay';
    const nit = nitActual || '—';
    const local = venta.local || '—';
    const vendio = venta.vendedor || nombreActual || '—';
    const pago = etiquetaPago(venta);
    const pendiente = String(venta.estadoPago || '').toUpperCase() === 'PENDIENTE';
    const devuelta = Boolean(venta.devuelta);
    const devolucion = venta.devolucion || null;
    const estado = devuelta
        ? 'Devuelta'
        : pendiente ? 'Pago pendiente' : 'Pagada';

    const bloqueDevolucion = devolucion
        ? `<div class="recibo-devolucion">
            <strong>Venta devuelta</strong><br>
            Devuelve: ${escaparHtml(devolucion.devueltoPor || '—')}<br>
            Motivo: ${escaparHtml(devolucion.motivo || '—')}<br>
            Reembolso: ${escaparHtml(textoReembolso(devolucion.metodoReembolso))}
            ${formatearMoneda(devolucion.monto)}<br>
            Fecha: ${escaparHtml(formatearFechaRecibo(devolucion.fecha))}
        </div>`
        : '';

    const filas = detalles.length
        ? detalles.map(detalle => `
            <tr>
                <td class="recibo-cantidad">
                    ${escaparHtml(formatearCantidad(detalle.cantidad))}
                    ${escaparHtml(abreviaturaUnidad(detalle.unidadMedida))}
                </td>
                <td>
                    ${escaparHtml(detalle.nombre || 'Producto')}
                    ${detalle.codigo
                        ? `<div class="recibo-codigo">${escaparHtml(detalle.codigo)}</div>`
                        : ''}
                </td>
                <td class="recibo-num">${formatearMoneda(detalle.precioUnitario)}</td>
                <td class="recibo-num">${formatearMoneda(detalle.subtotal)}</td>
            </tr>`).join('')
        : '<tr><td colspan="4" class="recibo-vacio">Sin productos registrados.</td></tr>';

    return `
        <div class="recibo-encabezado">
            <div class="recibo-empresa">${escaparHtml(empresa)}</div>
            <div class="recibo-nit">NIT ${escaparHtml(nit)}</div>
            <div class="recibo-titulo">Recibo de venta</div>
            <div class="recibo-numero">No. ${escaparHtml(numero)}</div>
        </div>

        <div class="recibo-datos">
            <div class="recibo-dato">
                <span>Fecha</span>
                <strong>${escaparHtml(formatearFechaRecibo(venta.fecha))}</strong>
            </div>
            <div class="recibo-dato">
                <span>Hora</span>
                <strong>${escaparHtml(formatearHoraRecibo(venta.fecha))}</strong>
            </div>
            <div class="recibo-dato">
                <span>Local</span>
                <strong>${escaparHtml(local)}</strong>
            </div>
            <div class="recibo-dato">
                <span>Vendió</span>
                <strong>${escaparHtml(vendio)}</strong>
            </div>
            <div class="recibo-dato">
                <span>Forma de pago</span>
                <strong>${escaparHtml(pago.texto)}${pendiente ? ' · Pendiente' : ''}</strong>
            </div>
            <div class="recibo-dato">
                <span>Estado</span>
                <strong>${escaparHtml(estado)}</strong>
            </div>
        </div>

        <table class="recibo-tabla">
            <thead>
                <tr>
                    <th>Cant.</th>
                    <th>Producto</th>
                    <th class="recibo-num">Precio</th>
                    <th class="recibo-num">Subtotal</th>
                </tr>
            </thead>
            <tbody>${filas}</tbody>
        </table>

        ${bloqueDevolucion}

        <div class="recibo-total">
            <span>Total</span>
            <span>${formatearMoneda(venta.total)}</span>
        </div>

        <div class="recibo-pie">
            Gracias por su compra.<br>
            Recibo generado por InvenPlay. Documento no fiscal.
        </div>
    `;
}

function abrirRecibo(venta) {
    if (!reciboModal || !reciboContenido) return;

    reciboActual = venta;
    reciboContenido.innerHTML = construirRecibo(venta);
    if (reciboDevolucionBtn) {
        reciboDevolucionBtn.hidden = Boolean(venta.devuelta);
    }
    mostrarMensajeRecibo('');
    reciboModal.classList.add('show');
    reciboModal.setAttribute('aria-hidden', 'false');
}

function cerrarRecibo() {
    if (!reciboModal) return;
    reciboModal.classList.remove('show');
    reciboModal.setAttribute('aria-hidden', 'true');
    reciboActual = null;
}

async function descargarReciboPdf() {
    if (!reciboActual || !reciboPdfBtn) return;

    const texto = reciboPdfBtn.textContent;
    reciboPdfBtn.disabled = true;
    reciboPdfBtn.textContent = 'Generando...';
    mostrarMensajeRecibo('');

    try {
        const { blob, respuesta } = await Api.archivo(
            `/api/ventas/${reciboActual.idVenta}/recibo.pdf`);

        if (!blob.size) {
            throw new Error('El PDF llegó vacío');
        }

        const disposicion = respuesta.headers.get('Content-Disposition') || '';
        const coincidencia = disposicion.match(/filename="?([^";]+)"?/i);
        const archivo = coincidencia
            ? coincidencia[1]
            : `recibo-${reciboActual.idVenta}.pdf`;

        const url = URL.createObjectURL(blob);
        const enlace = document.createElement('a');
        enlace.href = url;
        enlace.download = archivo;
        document.body.appendChild(enlace);
        enlace.click();
        enlace.remove();
        setTimeout(() => URL.revokeObjectURL(url), 5000);

        mostrarMensajeRecibo('Recibo descargado en PDF.', 'success');
    } catch (error) {
        console.error('Error al descargar el recibo:', error);
        mostrarMensajeRecibo(
            error.message || 'No se pudo descargar el recibo. Inténtalo de nuevo.', 'error');
    } finally {
        reciboPdfBtn.disabled = false;
        reciboPdfBtn.textContent = texto;
    }
}

function imprimirRecibo() {
    if (!reciboActual) return;
    mostrarMensajeRecibo('');
    window.print();
}

function mostrarMensajeDevolucion(texto, tipo = '') {
    if (!devolucionMensaje) return;
    devolucionMensaje.textContent = texto || '';
    devolucionMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

function avisoDevolucion(venta) {
    const metodo = String(venta.metodoPago || '').toUpperCase();
    const pendiente = String(venta.estadoPago || '').toUpperCase() === 'PENDIENTE';

    if (metodo === 'EFECTIVO' || metodo === 'DIGITAL') {
        return 'Se repondrán todas las existencias. Indica si la devolución se entregó en efectivo o por transferencia.';
    }
    if (metodo === 'FIADO' && pendiente) {
        return 'Se repondrá todo el stock. Si el crédito no tenía abonos, solo se cancela el saldo; si ya tenía abonos, se devuelve lo abonado por el medio que elijas.';
    }
    if (metodo === 'FIADO') {
        return 'Se repondrá todo el stock y se devolverá lo que ya se había abonado. Indica si se le dio en efectivo o por transferencia.';
    }
    return 'Se repondrán todas las existencias. No se moverá dinero de la caja.';
}

function abrirDevolucion() {
    if (!devolucionModal || !reciboActual || reciboActual.devuelta) {
        return;
    }

    devolucionVentaActual = reciboActual;

    const total = formatearMoneda(reciboActual.total);
    const pago = etiquetaPago(reciboActual);
    const metodoPago = String(reciboActual.metodoPago || '').toUpperCase();
    const pendiente = String(reciboActual.estadoPago || '').toUpperCase() === 'PENDIENTE';
    const tieneReembolso = metodoPago === 'EFECTIVO'
        || metodoPago === 'DIGITAL'
        || metodoPago === 'FIADO';

    devolucionResumen.innerHTML = `
        <div><span>Venta</span><strong>#${escaparHtml(reciboActual.idVenta)}</strong></div>
        <div><span>Total</span><strong>${escaparHtml(total)}</strong></div>
        <div><span>Forma de pago</span><strong>${escaparHtml(pago.texto)}</strong></div>
        <div><span>Local</span><strong>${escaparHtml(reciboActual.local || '—')}</strong></div>
    `;
    devolucionAviso.textContent = avisoDevolucion(reciboActual);

    if (devolucionMetodoCampo) {
        devolucionMetodoCampo.hidden = !tieneReembolso;
    }
    if (devolucionMetodo) {
        devolucionMetodo.disabled = !tieneReembolso;
        devolucionMetodo.value = metodoPago === 'DIGITAL'
            ? 'DIGITAL'
            : 'FISICO';
    }

    devolucionPersona.value = '';
    devolucionDocumento.value = '';
    devolucionMotivo.value = '';
    mostrarMensajeDevolucion('');

    devolucionModal.classList.add('show');
    devolucionModal.setAttribute('aria-hidden', 'false');
    setTimeout(() => devolucionPersona.focus(), 50);
}

function cerrarDevolucion() {
    if (!devolucionModal) return;
    devolucionModal.classList.remove('show');
    devolucionModal.setAttribute('aria-hidden', 'true');
    devolucionVentaActual = null;
}

async function registrarDevolucion() {
    if (!devolucionVentaActual || !devolucionConfirmar) {
        return;
    }

    const devueltoPor = devolucionPersona.value.trim();
    const motivo = devolucionMotivo.value.trim();
    const metodoReembolso = devolucionMetodoCampo
            && !devolucionMetodoCampo.hidden
            && devolucionMetodo
        ? devolucionMetodo.value
        : 'SIN_REEMBOLSO';

    if (devueltoPor.length < 3) {
        mostrarMensajeDevolucion(
            'Escribe quién devuelve el producto (mínimo 3 caracteres).', 'error');
        devolucionPersona.focus();
        return;
    }
    if (motivo.length < 5) {
        mostrarMensajeDevolucion(
            'Escribe el motivo de la devolución (mínimo 5 caracteres).', 'error');
        devolucionMotivo.focus();
        return;
    }

    const idVenta = devolucionVentaActual.idVenta;
    const textoBoton = devolucionConfirmar.textContent;
    devolucionConfirmar.disabled = true;
    devolucionConfirmar.textContent = 'Registrando...';
    mostrarMensajeDevolucion('');

    try {
        await Api.json(`/api/ventas/${idVenta}/devolucion`, {
            method: 'POST',
            body: {
                devueltoPor,
                documento: devolucionDocumento.value.trim(),
                motivo,
                metodoReembolso
            }
        });

        cerrarDevolucion();
        cerrarRecibo();
        mostrarMensajeVenta('Devolución registrada. Se actualizaron las existencias y la caja.', 'success');

        await Promise.all([
            cargarVentas(),
            cargarInventario(),
            cargarCaja()
        ]);
    } catch (error) {
        console.error('Error al registrar la devolución:', error);
        mostrarMensajeDevolucion(
            error.message || 'No se pudo registrar la devolución.', 'error');
    } finally {
        devolucionConfirmar.disabled = false;
        devolucionConfirmar.textContent = textoBoton;
    }
}

if (reciboClose) reciboClose.addEventListener('click', cerrarRecibo);
if (reciboCerrar) reciboCerrar.addEventListener('click', cerrarRecibo);
if (reciboPdfBtn) reciboPdfBtn.addEventListener('click', descargarReciboPdf);
if (reciboImprimirBtn) reciboImprimirBtn.addEventListener('click', imprimirRecibo);
if (reciboDevolucionBtn) {
    reciboDevolucionBtn.addEventListener('click', abrirDevolucion);
}

if (devolucionClose) devolucionClose.addEventListener('click', cerrarDevolucion);
if (devolucionCancelar) devolucionCancelar.addEventListener('click', cerrarDevolucion);
if (devolucionConfirmar) devolucionConfirmar.addEventListener('click', registrarDevolucion);
if (devolucionModal) {
    devolucionModal.addEventListener('click', evento => {
        if (evento.target === devolucionModal) cerrarDevolucion();
    });
}
document.addEventListener('keydown', evento => {
    if (evento.key === 'Escape') cerrarDevolucion();
});

if (reciboModal) {
    reciboModal.addEventListener('click', evento => {
        if (evento.target === reciboModal) cerrarRecibo();
    });
}

// Abre Ventas con el selector y el producto del inventario ya elegido
function venderDesdeInventario(producto) {
    if (!productoVendible(producto)) {
        return;
    }

    mostrarVista('ventas');
    abrirSelectorProductos(producto);

    document.querySelector('.venta-form-panel').scrollIntoView({ behavior: 'smooth' });
}

registrarVentaBtn.addEventListener('click', registrarVenta);
vaciarCarritoBtn.addEventListener('click', vaciarCarrito);

pintarCarrito();

/* -------------------------------------------------------------
   17. REPORTES DE VENTAS
   Totales del periodo, serie diaria de ingresos, productos más
   vendidos y distribución por categoría. Las gráficas se dibujan
   con SVG para no depender de librerías externas.
   ------------------------------------------------------------- */
const reporteLineaChart = document.getElementById('reporteLineaChart');
const reporteProductos = document.getElementById('reporteProductos');
const reporteCategorias = document.getElementById('reporteCategorias');
const reportesFiltros = document.getElementById('reportesFiltros');
const generarReporteBtn = document.getElementById('generarReporteBtn');
const generarReporteExcelBtn = document.getElementById('generarReporteExcelBtn');
const generarReporteTexto = document.getElementById('generarReporteTexto');
const reporteEstado = document.getElementById('reporteEstado');

// Lee un color de la paleta activa para que las gráficas sigan al tema
function colorTema(variable, respaldo) {
    const valor = getComputedStyle(document.documentElement)
        .getPropertyValue(variable)
        .trim();
    return valor || respaldo;
}

function coloresCategorias() {
    return [
        colorTema('--color-purple', '#4a1942'),
        colorTema('--color-red', '#c70039'),
        colorTema('--color-orange', '#ff6b35'),
        colorTema('--color-yellow', '#ffc300'),
        colorTema('--color-magenta', '#8b1a4a'),
        colorTema('--color-yellow-dark', '#e6a800'),
        colorTema('--color-accent-soft', '#b06a9b')
    ];
}

/* -------------------------------------------------------------
   Caja del local (dinero físico / digital)
   ------------------------------------------------------------- */
const statCajaFisica = document.getElementById('statCajaFisica');
const statCajaDigital = document.getElementById('statCajaDigital');
const statCajaTotal = document.getElementById('statCajaTotal');
const cajaForm = document.getElementById('cajaForm');
const cajaFormPanel = document.getElementById('cajaFormPanel');
const cajaCerradaAviso = document.getElementById('cajaCerradaAviso');
const cajaCerradaTexto = document.getElementById('cajaCerradaTexto');
const cajaTipo = document.getElementById('cajaTipo');
const cajaMedio = document.getElementById('cajaMedio');
const cajaMonto = document.getElementById('cajaMonto');
const cajaDisponible = document.getElementById('cajaDisponible');
const cajaDescripcion = document.getElementById('cajaDescripcion');
const cajaMensaje = document.getElementById('cajaMensaje');
const cajaSesionMensaje = document.getElementById('cajaSesionMensaje');
const cajaBody = document.getElementById('cajaBody');
const cajaCount = document.getElementById('cajaCount');
const cajaGuardarBtn = document.getElementById('cajaGuardarBtn');
const cajaSesionEstado = document.getElementById('cajaSesionEstado');
const cajaSesionDetalle = document.getElementById('cajaSesionDetalle');
const abrirCajaBtn = document.getElementById('abrirCajaBtn');
const cerrarCajaBtn = document.getElementById('cerrarCajaBtn');

const cajaAperturaModal = document.getElementById('cajaAperturaModal');
const cajaAperturaClose = document.getElementById('cajaAperturaClose');
const cajaAperturaCancelar = document.getElementById('cajaAperturaCancelar');
const cajaAperturaConfirmar = document.getElementById('cajaAperturaConfirmar');
const cajaFondoFisico = document.getElementById('cajaFondoFisico');
const cajaFondoDigital = document.getElementById('cajaFondoDigital');
const cajaAperturaResumen = document.getElementById('cajaAperturaResumen');
const cajaAperturaMensaje = document.getElementById('cajaAperturaMensaje');

const cajaCierreModal = document.getElementById('cajaCierreModal');
const cajaCierreClose = document.getElementById('cajaCierreClose');
const cajaCierreCancelar = document.getElementById('cajaCierreCancelar');
const cajaCierreConfirmar = document.getElementById('cajaCierreConfirmar');
const cajaCierreResumen = document.getElementById('cajaCierreResumen');
const cajaContadoFisico = document.getElementById('cajaContadoFisico');
const cajaContadoDigital = document.getElementById('cajaContadoDigital');
const cajaCierreDiferencias = document.getElementById('cajaCierreDiferencias');
const cajaCierreNotas = document.getElementById('cajaCierreNotas');
const cajaCierreMensaje = document.getElementById('cajaCierreMensaje');

let cajaResumenActual = { fisico: 0, digital: 0, total: 0 };
let cajaSesionActual = null;
let cajaUltimosCierres = [];

function disponibleCaja(medio) {
    return Number(String(medio).toUpperCase() === 'DIGITAL'
        ? cajaResumenActual.digital
        : cajaResumenActual.fisico) || 0;
}

// Muestra cuánto hay en el medio elegido y, si es un retiro, limita el monto.
function actualizarDisponibleCaja() {
    if (!cajaDisponible) return;

    const esRetiro = cajaTipo && cajaTipo.value === 'RETIRO';
    const disponible = disponibleCaja(cajaMedio ? cajaMedio.value : 'FISICO');

    cajaDisponible.textContent =
        (esRetiro ? 'Disponible para retirar: ' : 'Disponible en caja: ')
        + formatearMoneda(disponible);
    cajaDisponible.className = disponible < 0 ? 'texto-peligro' : '';

    if (cajaMonto) {
        if (esRetiro && disponible > 0) {
            cajaMonto.max = String(disponible);
        } else {
            cajaMonto.removeAttribute('max');
        }
    }
}

function mostrarMensajeCaja(texto, tipo = 'success') {
    if (!cajaMensaje) return;
    cajaMensaje.textContent = texto || '';
    cajaMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

function mostrarMensajeCajaSesion(texto, tipo = 'success') {
    if (!cajaSesionMensaje) return;
    cajaSesionMensaje.textContent = texto || '';
    cajaSesionMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

function mostrarMensajeApertura(texto, tipo = 'error') {
    if (!cajaAperturaMensaje) return;
    cajaAperturaMensaje.textContent = texto || '';
    cajaAperturaMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

function mostrarMensajeCierre(texto, tipo = 'error') {
    if (!cajaCierreMensaje) return;
    cajaCierreMensaje.textContent = texto || '';
    cajaCierreMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

async function cargarCaja() {
    if (rolActual !== 'Empleado' || !idEmpresaActual) {
        return;
    }

    try {
        const datos = await Api.json(`/api/caja/${idEmpresaActual}`);
        pintarCaja(datos.caja || {});
    } catch (error) {
        console.error('Error al cargar la caja:', error);
        if (cajaBody) {
            cajaBody.innerHTML =
                '<tr><td colspan="5" class="empty-row">No se pudo cargar la caja. Inténtalo de nuevo.</td></tr>';
        }
    }
}

function pintarEstadoCaja() {
    const abierta = cajaSesionActual
        && cajaSesionActual.estado === 'ABIERTA';
    const cerrada = cajaSesionActual
        && cajaSesionActual.estado === 'CERRADA';

    if (cajaSesionEstado) {
        cajaSesionEstado.textContent = abierta
            ? 'Caja abierta'
            : (cerrada ? 'Caja cerrada' : 'Sin abrir');
        cajaSesionEstado.className = 'caja-sesion-badge '
            + (abierta ? 'abierta' : (cerrada ? 'cerrada' : ''));
    }

    if (cajaSesionDetalle) {
        if (abierta) {
            cajaSesionDetalle.textContent =
                `Abierta el ${formatearFechaVenta(cajaSesionActual.fechaApertura)}. `
                + `Fondo inicial: físico ${formatearMoneda(cajaSesionActual.saldoInicialFisico)} `
                + `y digital ${formatearMoneda(cajaSesionActual.saldoInicialDigital)}.`;
        } else if (cerrada) {
            cajaSesionDetalle.textContent =
                `Cerrada el ${formatearFechaVenta(cajaSesionActual.fechaCierre)}. `
                + `Contado: físico ${formatearMoneda(cajaSesionActual.contadoFisico)} `
                + `y digital ${formatearMoneda(cajaSesionActual.contadoDigital)}.`
                + (cajaSesionActual.notas
                    ? ` Nota: ${cajaSesionActual.notas}`
                    : '');
        } else {
            cajaSesionDetalle.textContent =
                'Abre la caja para iniciar el turno y controlar el dinero.';
        }
    }

    if (abrirCajaBtn) abrirCajaBtn.hidden = Boolean(abierta);
    if (cerrarCajaBtn) cerrarCajaBtn.hidden = !abierta;

    if (cajaFormPanel) cajaFormPanel.hidden = !abierta;
    if (cajaCerradaAviso) cajaCerradaAviso.hidden = Boolean(abierta);
    if (cajaGuardarBtn) cajaGuardarBtn.disabled = !abierta;

    if (cajaCerradaTexto) {
        if (cerrada) {
            cajaCerradaTexto.textContent =
                `La caja se cerró el ${formatearFechaVenta(cajaSesionActual.fechaCierre)} `
                + `con ${formatearMoneda(cajaSesionActual.contadoFisico)} en físico `
                + `y ${formatearMoneda(cajaSesionActual.contadoDigital)} en digital.`;
        } else {
            cajaCerradaTexto.textContent =
                'Aún no has abierto la caja. Ábrela para registrar movimientos manuales.';
        }
    }
}

function pintarCaja(caja) {
    const resumen = caja.resumen || {};
    cajaResumenActual = {
        fisico: Number(resumen.fisico) || 0,
        digital: Number(resumen.digital) || 0,
        total: Number(resumen.total) || 0
    };
    cajaSesionActual = caja.sesion || null;
    cajaUltimosCierres = caja.ultimosCierres || [];

    if (statCajaFisica) statCajaFisica.textContent = formatearMoneda(resumen.fisico || 0);
    if (statCajaDigital) statCajaDigital.textContent = formatearMoneda(resumen.digital || 0);
    if (statCajaTotal) statCajaTotal.textContent = formatearMoneda(resumen.total || 0);

    pintarEstadoCaja();
    actualizarDisponibleCaja();

    const movimientos = caja.movimientos || [];

    if (!cajaBody) return;

    cajaBody.innerHTML = '';

    if (!movimientos.length) {
        const fila = document.createElement('tr');
        const celda = document.createElement('td');
        celda.colSpan = 5;
        celda.className = 'empty-row';
        celda.textContent = cajaSesionActual
            ? 'Todavía no hay movimientos en este turno.'
            : 'Abre la caja para registrar movimientos.';
        fila.appendChild(celda);
        cajaBody.appendChild(fila);
    } else {
        movimientos.forEach(movimiento => {
            const fila = document.createElement('tr');

            fila.appendChild(crearCelda(
                formatearFechaVenta(movimiento.fecha), 'Fecha'));

            const tipo = String(movimiento.tipo || '').toUpperCase();
            const etiquetaTipo = {
                VENTA: 'Venta',
                PAGO_FIADO: 'Registrar abono',
                INGRESO: 'Ingreso',
                RETIRO: 'Retiro'
            }[tipo] || tipo;

            fila.appendChild(crearCelda(etiquetaTipo, 'Tipo'));
            fila.appendChild(crearCelda(
                String(movimiento.medio || '').toUpperCase() === 'FISICO'
                    ? 'Físico'
                    : 'Digital',
                'Medio'
            ));

            const celdaMonto = document.createElement('td');
            const monto = Number(movimiento.monto) || 0;
            const valor = document.createElement('span');
            valor.className = 'caja-monto ' + (monto < 0 ? 'negativo' : 'positivo');
            valor.textContent = (monto < 0 ? '-' : '+')
                + formatearMoneda(Math.abs(monto));
            celdaMonto.appendChild(valor);
            fila.appendChild(celdaMonto);

            fila.appendChild(crearCelda(movimiento.descripcion || '—', 'Descripción'));
            cajaBody.appendChild(fila);
        });
    }

    if (cajaCount) cajaCount.textContent = formatearNumero(movimientos.length);
}

function abrirModalAperturaCaja() {
    if (!cajaAperturaModal) {
        return;
    }

    if (cajaSesionActual && cajaSesionActual.estado === 'ABIERTA') {
        mostrarMensajeCajaSesion(
            'La caja ya está abierta. Usa el botón Cerrar caja.', 'error');
        return;
    }

    const ultimo = cajaUltimosCierres[0] || null;
    const fondoFisico = ultimo ? Number(ultimo.contadoFisico) || 0 : 0;
    const fondoDigital = ultimo ? Number(ultimo.contadoDigital) || 0 : 0;

    if (cajaFondoFisico) cajaFondoFisico.value = fondoFisico.toFixed(2);
    if (cajaFondoDigital) cajaFondoDigital.value = fondoDigital.toFixed(2);

    if (cajaAperturaResumen) {
        cajaAperturaResumen.textContent = ultimo
            ? `El último cierre quedó con ${formatearMoneda(fondoFisico)} en físico `
                + `y ${formatearMoneda(fondoDigital)} en digital. Puedes ajustar el fondo.`
            : 'Registra el dinero con el que inicia la caja.';
    }

    mostrarMensajeApertura('');
    cajaAperturaModal.classList.add('show');
    cajaAperturaModal.setAttribute('aria-hidden', 'false');
    setTimeout(() => cajaFondoFisico && cajaFondoFisico.focus(), 80);
}

function cerrarModalAperturaCaja() {
    if (!cajaAperturaModal) return;
    cajaAperturaModal.classList.remove('show');
    cajaAperturaModal.setAttribute('aria-hidden', 'true');
}

async function confirmarAperturaCaja() {
    const fondoFisico = Number(cajaFondoFisico.value);
    const fondoDigital = Number(cajaFondoDigital.value);

    if (!Number.isFinite(fondoFisico) || fondoFisico < 0
            || !Number.isFinite(fondoDigital) || fondoDigital < 0) {
        mostrarMensajeApertura('Los fondos deben ser mayores o iguales a cero.');
        return;
    }

    const texto = cajaAperturaConfirmar.textContent;
    cajaAperturaConfirmar.disabled = true;
    cajaAperturaConfirmar.textContent = 'Abriendo...';

    try {
        const datos = await Api.json('/api/caja/abrir', {
            method: 'POST',
            body: { fondoFisico, fondoDigital }
        });

        cerrarModalAperturaCaja();
        pintarCaja(datos.caja || {});
        mostrarMensajeCajaSesion(
            datos.message || 'Caja abierta.', 'success');

    } catch (error) {
        console.error('Error al abrir la caja:', error);
        mostrarMensajeApertura(
            error.message || 'No se pudo abrir la caja.');
    } finally {
        cajaAperturaConfirmar.disabled = false;
        cajaAperturaConfirmar.textContent = texto;
    }
}

function abrirModalCierreCaja() {
    if (!cajaCierreModal || !cajaSesionActual
            || cajaSesionActual.estado !== 'ABIERTA') {
        return;
    }

    if (cajaCierreResumen) {
        cajaCierreResumen.textContent =
            `Esperado: físico ${formatearMoneda(cajaResumenActual.fisico)} `
            + `y digital ${formatearMoneda(cajaResumenActual.digital)}. `
            + 'Cuenta el dinero real y registra el conteo.';
    }

    if (cajaContadoFisico) {
        cajaContadoFisico.value = cajaResumenActual.fisico.toFixed(2);
    }
    if (cajaContadoDigital) {
        cajaContadoDigital.value = cajaResumenActual.digital.toFixed(2);
    }
    if (cajaCierreNotas) cajaCierreNotas.value = '';

    actualizarDiferenciasCierre();
    mostrarMensajeCierre('');
    cajaCierreModal.classList.add('show');
    cajaCierreModal.setAttribute('aria-hidden', 'false');
    setTimeout(() => cajaContadoFisico && cajaContadoFisico.focus(), 80);
}

function cerrarModalCierreCaja() {
    if (!cajaCierreModal) return;
    cajaCierreModal.classList.remove('show');
    cajaCierreModal.setAttribute('aria-hidden', 'true');
}

function actualizarDiferenciasCierre() {
    if (!cajaCierreDiferencias) return;

    const contadoFisico = Number(cajaContadoFisico.value) || 0;
    const contadoDigital = Number(cajaContadoDigital.value) || 0;
    const difFisico = contadoFisico - cajaResumenActual.fisico;
    const difDigital = contadoDigital - cajaResumenActual.digital;

    const clase = valor => valor < -0.001
        ? 'texto-peligro'
        : (valor > 0.001 ? 'texto-exito' : '');
    const signo = valor => valor > 0.001 ? '+' : '';

    cajaCierreDiferencias.innerHTML = `
        <div class="caja-diferencia">
            <span>Diferencia física</span>
            <strong class="${clase(difFisico)}">${signo(difFisico)}${formatearMoneda(difFisico)}</strong>
        </div>
        <div class="caja-diferencia">
            <span>Diferencia digital</span>
            <strong class="${clase(difDigital)}">${signo(difDigital)}${formatearMoneda(difDigital)}</strong>
        </div>
    `;
}

async function confirmarCierreCaja() {
    const contadoFisico = Number(cajaContadoFisico.value);
    const contadoDigital = Number(cajaContadoDigital.value);

    if (!Number.isFinite(contadoFisico) || contadoFisico < 0
            || !Number.isFinite(contadoDigital) || contadoDigital < 0) {
        mostrarMensajeCierre('Los valores contados deben ser mayores o iguales a cero.');
        return;
    }

    const texto = cajaCierreConfirmar.textContent;
    cajaCierreConfirmar.disabled = true;
    cajaCierreConfirmar.textContent = 'Cerrando...';

    try {
        const datos = await Api.json('/api/caja/cerrar', {
            method: 'POST',
            body: {
                contadoFisico,
                contadoDigital,
                notas: cajaCierreNotas.value.trim()
            }
        });

        cerrarModalCierreCaja();
        pintarCaja(datos.caja || {});

        const cierre = datos.sesion || {};
        const difFisico = Number(cierre.diferenciaFisico) || 0;
        const difDigital = Number(cierre.diferenciaDigital) || 0;

        mostrarMensajeCajaSesion(
            `Caja cerrada. Diferencia física ${formatearMoneda(difFisico)} `
            + `y digital ${formatearMoneda(difDigital)}.`,
            difFisico < 0 || difDigital < 0 ? 'error' : 'success');

        if (cierresView && !cierresView.hidden) {
            cargarCierres();
        }

    } catch (error) {
        console.error('Error al cerrar la caja:', error);
        mostrarMensajeCierre(
            error.message || 'No se pudo cerrar la caja.');
    } finally {
        cajaCierreConfirmar.disabled = false;
        cajaCierreConfirmar.textContent = texto;
    }
}

async function registrarMovimientoCaja(evento) {
    evento.preventDefault();

    if (!cajaSesionActual || cajaSesionActual.estado !== 'ABIERTA') {
        mostrarMensajeCaja(
            'Abre la caja antes de registrar un movimiento.', 'error');
        return;
    }

    const monto = Number(cajaMonto.value);

    if (!Number.isFinite(monto) || monto <= 0) {
        mostrarMensajeCaja('El monto debe ser mayor a cero.', 'error');
        cajaMonto.focus();
        return;
    }

    if ((cajaDescripcion.value || '').trim().length < 3) {
        mostrarMensajeCaja('Escribe una descripción (mínimo 3 caracteres).', 'error');
        cajaDescripcion.focus();
        return;
    }

    if (cajaTipo.value === 'RETIRO') {
        const disponible = disponibleCaja(cajaMedio.value);

        if (monto - disponible > 0.001) {
            mostrarMensajeCaja(
                `No puedes retirar más de lo que hay en la caja `
                + `${cajaMedio.value === 'FISICO' ? 'física' : 'digital'}. `
                + `Disponible: ${formatearMoneda(disponible)}.`,
                'error');
            cajaMonto.focus();
            return;
        }
    }

    const texto = cajaGuardarBtn.textContent;
    cajaGuardarBtn.disabled = true;
    cajaGuardarBtn.textContent = 'Guardando...';

    try {
        const datos = await Api.json('/api/caja/movimiento', {
            method: 'POST',
            body: {
                tipo: cajaTipo.value,
                medio: cajaMedio.value,
                monto,
                descripcion: cajaDescripcion.value.trim()
            }
        });

        pintarCaja(datos.caja || {});
        cajaMonto.value = '';
        cajaDescripcion.value = '';
        mostrarMensajeCaja(datos.message || 'Movimiento registrado.', 'success');
    } catch (error) {
        console.error('Error al registrar el movimiento de caja:', error);
        mostrarMensajeCaja(
            error.message || 'No se pudo registrar el movimiento.', 'error');
    } finally {
        cajaGuardarBtn.disabled = !cajaSesionActual
            || cajaSesionActual.estado !== 'ABIERTA';
        cajaGuardarBtn.textContent = texto;
    }
}

/* -------------------------------------------------------------
   Cierres de caja
   ------------------------------------------------------------- */
const cierresBody = document.getElementById('cierresBody');
const cierresCount = document.getElementById('cierresCount');
const cierresMensaje = document.getElementById('cierresMensaje');
const cierresTotal = document.getElementById('cierresTotal');
const cierresFaltante = document.getElementById('cierresFaltante');
const cierresSobrante = document.getElementById('cierresSobrante');
const cierresDiferencia = document.getElementById('cierresDiferencia');
const cierresFiltros = document.getElementById('cierresFiltros');
const cierresPdfBtn = document.getElementById('cierresPdfBtn');
const cierresExcelBtn = document.getElementById('cierresExcelBtn');

let cierresDias = 30;
let cierresActuales = [];

function mostrarMensajeCierres(texto, tipo = '') {
    if (!cierresMensaje) return;
    cierresMensaje.textContent = texto || '';
    cierresMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

async function descargarExcel(url, boton, nombreDefecto) {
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
        enlace.href = URL.createObjectURL(blob);
        enlace.download = archivo;
        document.body.appendChild(enlace);
        enlace.click();
        enlace.remove();
        setTimeout(() => URL.revokeObjectURL(enlace.href), 5000);

    } finally {
        boton.disabled = false;
        boton.textContent = texto;
    }
}


function formatearFechaCorta(valor) {
    if (!valor) return '—';
    const fecha = new Date(valor);
    return Number.isNaN(fecha.getTime())
        ? '—'
        : new Intl.DateTimeFormat('es-CO', {
            day: '2-digit',
            month: 'short',
            year: 'numeric'
        }).format(fecha);
}

async function cargarCierres(dias = cierresDias) {
    if (rolActual !== 'Empleado' || !idEmpresaActual) {
        return;
    }

    cierresDias = Number(dias) || 30;

    try {
        const datos = await Api.json(
            `/api/caja/${idEmpresaActual}/cierres?dias=${cierresDias}`);

        cierresActuales = datos.cierres || [];
        pintarCierres();
    } catch (error) {
        console.error('Error al cargar los cierres:', error);
        if (cierresBody) {
            cierresBody.innerHTML =
                '<tr><td colspan="10" class="empty-row">No se pudieron cargar los cierres.</td></tr>';
        }
        mostrarMensajeCierres(
            error.message || 'No se pudieron cargar los cierres. Inténtalo de nuevo.', 'error');
    }
}

function pintarCierres() {
    let faltante = 0;
    let sobrante = 0;
    let neto = 0;

    cierresActuales.forEach(cierre => {
        const difFisico = Number(cierre.diferenciaFisico) || 0;
        const difDigital = Number(cierre.diferenciaDigital) || 0;

        if (difFisico < 0) faltante += Math.abs(difFisico);
        if (difFisico > 0) sobrante += difFisico;
        neto += difFisico + difDigital;
    });

    if (cierresTotal) cierresTotal.textContent = formatearNumero(cierresActuales.length);
    if (cierresFaltante) cierresFaltante.textContent = formatearMoneda(faltante);
    if (cierresSobrante) cierresSobrante.textContent = formatearMoneda(sobrante);

    if (cierresDiferencia) {
        cierresDiferencia.textContent = formatearMoneda(neto);
        cierresDiferencia.className = 'stat-value'
            + (neto < 0 ? ' danger' : '');
    }

    if (!cierresBody) return;

    cierresBody.innerHTML = '';

    if (!cierresActuales.length) {
        const fila = document.createElement('tr');
        const celda = document.createElement('td');
        celda.colSpan = 10;
        celda.className = 'empty-row';
        celda.textContent = 'No hay cierres de caja en este periodo.';
        fila.appendChild(celda);
        cierresBody.appendChild(fila);
    } else {
        cierresActuales.forEach(cierre => {
            const fila = document.createElement('tr');

            fila.appendChild(crearCelda(
                formatearFechaCorta(cierre.fechaCierre), 'Fecha'));
            fila.appendChild(crearCelda(
                formatearHoraRecibo(cierre.fechaApertura), 'Apertura'));
            fila.appendChild(crearCelda(
                formatearHoraRecibo(cierre.fechaCierre), 'Cierre'));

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
                celda.textContent = formatearMoneda(valor);

                if (indice === 2 || indice === 5) {
                    const diferencia = Number(valor) || 0;
                    celda.className = diferencia < 0
                        ? 'texto-peligro'
                        : (diferencia > 0 ? 'texto-exito' : '');
                }

                fila.appendChild(celda);
            });

            fila.appendChild(crearCelda(cierre.notas || '—', 'Notas'));
            cierresBody.appendChild(fila);
        });
    }

    if (cierresCount) cierresCount.textContent = formatearNumero(cierresActuales.length);
}

async function descargarCierresPdf() {
    if (rolActual !== 'Empleado' || !idEmpresaActual) return;

    const texto = cierresPdfBtn.textContent;
    cierresPdfBtn.disabled = true;
    cierresPdfBtn.textContent = 'Generando...';

    try {
        const { blob, respuesta } = await Api.archivo(
            `/api/caja/${idEmpresaActual}/cierres/pdf?dias=${cierresDias}`);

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

        mostrarMensajeCierres('Reporte de cierres descargado.', 'success');
    } catch (error) {
        console.error('Error al descargar los cierres:', error);
        mostrarMensajeCierres(
            error.message || 'No se pudo descargar el reporte.', 'error');
    } finally {
        cierresPdfBtn.disabled = false;
        cierresPdfBtn.textContent = texto;
    }
}

async function descargarCierresExcel() {
    if (rolActual !== 'Empleado' || !idEmpresaActual) return;

    try {
        await descargarExcel(
            `/api/caja/${idEmpresaActual}/cierres/excel?dias=${cierresDias}`,
            cierresExcelBtn,
            `cierres-caja-${cierresDias}d.xlsx`);
        mostrarMensajeCierres('Reporte de cierres en Excel descargado.', 'success');
    } catch (error) {
        console.error('Error al descargar los cierres en Excel:', error);
        mostrarMensajeCierres(
            error.message || 'No se pudo descargar el Excel.', 'error');
    }
}

if (cierresFiltros) {
    cierresFiltros.querySelectorAll('.filtro-btn').forEach(boton => {
        boton.addEventListener('click', () => {
            cierresFiltros.querySelectorAll('.filtro-btn').forEach(otro => {
                otro.classList.toggle('active', otro === boton);
            });
            cargarCierres(Number(boton.dataset.dias) || 30);
        });
    });
}

if (cierresPdfBtn) {
    cierresPdfBtn.addEventListener('click', descargarCierresPdf);
}

if (cierresExcelBtn) {
    cierresExcelBtn.addEventListener('click', descargarCierresExcel);
}

/* -------------------------------------------------------------
   Fiados
   ------------------------------------------------------------- */
const fiadosBody = document.getElementById('fiadosBody');
const fiadosCount = document.getElementById('fiadosCount');
const fiadosPdfBtn = document.getElementById('fiadosPdfBtn');
const fiadosExcelBtn = document.getElementById('fiadosExcelBtn');
const fiadosBusqueda = document.getElementById('fiadosBusqueda');
const fiadosEstadoFiltro = document.getElementById('fiadosEstadoFiltro');
const fiadosOrden = document.getElementById('fiadosOrden');
const fiadoMensaje = document.getElementById('fiadoMensaje');
const fiadoPagoModal = document.getElementById('fiadoPagoModal');
const fiadoPagoClose = document.getElementById('fiadoPagoClose');
const fiadoPagoCancelar = document.getElementById('fiadoPagoCancelar');
const fiadoPagoConfirmar = document.getElementById('fiadoPagoConfirmar');
const fiadoPagoMedio = document.getElementById('fiadoPagoMedio');
const fiadoPagoMonto = document.getElementById('fiadoPagoMonto');
const fiadoPagoResumen = document.getElementById('fiadoPagoResumen');
const fiadoPagoAyuda = document.getElementById('fiadoPagoAyuda');
const fiadoPagoMensaje = document.getElementById('fiadoPagoMensaje');
const statFiadosPendientes = document.getElementById('statFiadosPendientes');
const statFiadosMontoPendiente = document.getElementById('statFiadosMontoPendiente');
const statFiadosPagados = document.getElementById('statFiadosPagados');
const statFiadosMontoPagado = document.getElementById('statFiadosMontoPagado');

let fiadosEstado = 'PENDIENTE';
let fiadosBusquedaTexto = '';
let fiadosOrdenActual = 'fecha-desc';
let fiadosActuales = [];
let fiadosResumen = null;
let fiadoPagoActual = null;

function mostrarMensajeFiado(texto, tipo = 'success') {
    if (!fiadoMensaje) return;
    fiadoMensaje.textContent = texto || '';
    fiadoMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

function mostrarMensajePagoFiado(texto, tipo = 'error') {
    if (!fiadoPagoMensaje) return;
    fiadoPagoMensaje.textContent = texto || '';
    fiadoPagoMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

async function cargarFiados() {
    if (!idEmpresaActual) return;

    try {
        const datos = await Api.json(`/api/fiados/${idEmpresaActual}`);

        fiadosResumen = datos.resumen || {};
        fiadosActuales = datos.fiados || [];

        pintarFiados();
    } catch (error) {
        console.error('Error al cargar los créditos:', error);

        if (fiadosBody) {
            fiadosBody.innerHTML =
                '<tr><td colspan="9" class="empty-row">No se pudieron cargar los créditos. Inténtalo de nuevo.</td></tr>';
        }
    }
}

function compararFiados(a, b) {
    if (fiadosOrdenActual === 'saldo-desc') {
        return (Number(b.saldo) || 0) - (Number(a.saldo) || 0);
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

function pintarFiados() {
    const resumen = fiadosResumen || {};

    if (statFiadosPendientes) {
        statFiadosPendientes.textContent = formatearNumero(resumen.pendientes || 0);
    }
    if (statFiadosMontoPendiente) {
        statFiadosMontoPendiente.textContent = formatearMoneda(resumen.montoPendiente || 0);
    }
    if (statFiadosPagados) {
        statFiadosPagados.textContent = formatearNumero(resumen.pagados || 0);
    }
    if (statFiadosMontoPagado) {
        statFiadosMontoPagado.textContent = formatearMoneda(resumen.montoPagado || 0);
    }

    const consulta = normalizarBusqueda(fiadosBusquedaTexto);

    const visibles = fiadosActuales.filter(fiado => {
        const estado = String(fiado.estado || '').toUpperCase();

        if (fiadosEstado && estado !== fiadosEstado) {
            return false;
        }

        if (!consulta) return true;

        return [fiado.deudorNombre, fiado.deudorDocumento,
            fiado.deudorTelefono, fiado.local, fiado.vendedor]
            .some(valor => normalizarBusqueda(valor).includes(consulta));
    }).sort(compararFiados);

    if (fiadosBody) {
        fiadosBody.innerHTML = '';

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
                        ? 'No hay créditos pendientes. Todo al día.'
                        : 'Todavía no hay créditos registrados.'));
            fila.appendChild(celda);
            fiadosBody.appendChild(fila);
        } else {
            visibles.forEach(fiado => {
                const fila = document.createElement('tr');
                const total = Number(fiado.monto) || 0;
                const pagado = Number(fiado.montoPagado) || 0;
                const saldo = Number(fiado.saldo != null
                    ? fiado.saldo
                    : total - pagado);

                const celdaDeudor = document.createElement('td');
                const nombre = document.createElement('strong');
                nombre.textContent = fiado.deudorNombre || '—';
                celdaDeudor.appendChild(nombre);

                if (fiado.deudorDocumento) {
                    const documento = document.createElement('div');
                    documento.className = 'cell-sub';
                    documento.textContent = 'Doc: ' + fiado.deudorDocumento;
                    celdaDeudor.appendChild(documento);
                }
                if (fiado.nota) {
                    const nota = document.createElement('div');
                    nota.className = 'cell-sub';
                    nota.textContent = fiado.nota;
                    celdaDeudor.appendChild(nota);
                }

                fila.appendChild(celdaDeudor);
                fila.appendChild(crearCelda(fiado.deudorTelefono || '—', 'Contacto'));

                const celdaLocal = document.createElement('td');
                const local = document.createElement('span');
                local.textContent = fiado.local || '—';
                celdaLocal.appendChild(local);

                if (fiado.vendedor && fiado.vendedor !== fiado.local) {
                    const vendio = document.createElement('div');
                    vendio.className = 'cell-sub';
                    vendio.textContent = 'Vendió: ' + fiado.vendedor;
                    celdaLocal.appendChild(vendio);
                }
                fila.appendChild(celdaLocal);

                fila.appendChild(crearCelda(formatearFechaVenta(fiado.fecha), 'Fecha'));
                fila.appendChild(crearCelda(
                    fiado.fechaVencimiento
                        ? formatearFechaVenta(fiado.fechaVencimiento)
                        : '—',
                    'Vence'
                ));

                const celdaMonto = document.createElement('td');
                celdaMonto.textContent = formatearMoneda(total);
                if (pagado > 0) {
                    const abonado = document.createElement('div');
                    abonado.className = 'cell-sub';
                    abonado.textContent = 'Abonado: ' + formatearMoneda(pagado);
                    celdaMonto.appendChild(abonado);
                }
                fila.appendChild(celdaMonto);

                const celdaSaldo = document.createElement('td');
                celdaSaldo.textContent = formatearMoneda(saldo);
                if (saldo > 0) {
                    celdaSaldo.classList.add('low-stock');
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
                    medio.className = 'cell-sub';
                    medio.textContent = String(fiado.medioPago).toUpperCase() === 'FISICO'
                        ? 'Físico'
                        : 'Digital';
                    celdaEstado.appendChild(medio);
                }
                fila.appendChild(celdaEstado);

                const celdaAccion = document.createElement('td');
                if (!pagadoCompleto && rolActual === 'Empleado') {
                    const boton = document.createElement('button');
                    boton.type = 'button';
                    boton.className = 'btn btn-primary btn-small';
                    boton.textContent = 'Cobrar';
                    boton.addEventListener('click', () => abrirFiadoPago(fiado));
                    celdaAccion.appendChild(boton);
                } else {
                    celdaAccion.textContent = '—';
                }
                fila.appendChild(celdaAccion);

                fiadosBody.appendChild(fila);
            });
        }

        if (fiadosCount) fiadosCount.textContent = formatearNumero(visibles.length);
    }
}

function abrirFiadoPago(fiado) {
    if (!fiadoPagoModal || rolActual !== 'Empleado') return;

    fiadoPagoActual = fiado;

    const total = Number(fiado.monto) || 0;
    const pagado = Number(fiado.montoPagado) || 0;
    const saldo = Number(fiado.saldo != null ? fiado.saldo : total - pagado);

    if (fiadoPagoResumen) {
        fiadoPagoResumen.textContent = `${fiado.deudorNombre || 'Sin nombre'} · `
            + `${fiado.local || 'Local'} · Total ${formatearMoneda(total)}`
            + ` · Abonado ${formatearMoneda(pagado)}`;
    }

    if (fiadoPagoMonto) {
        fiadoPagoMonto.min = '0.01';
        fiadoPagoMonto.max = String(saldo);
        fiadoPagoMonto.step = '0.01';
        fiadoPagoMonto.value = saldo.toFixed(2);
    }

    if (fiadoPagoAyuda) {
        fiadoPagoAyuda.textContent =
            `Saldo pendiente: ${formatearMoneda(saldo)}. Puedes cobrar todo o un abono.`;
    }

    if (fiadoPagoMedio) fiadoPagoMedio.value = 'FISICO';
    mostrarMensajePagoFiado('');

    fiadoPagoModal.classList.add('show');
    fiadoPagoModal.setAttribute('aria-hidden', 'false');
    setTimeout(() => fiadoPagoMonto && fiadoPagoMonto.focus(), 80);
}

function cerrarFiadoPago() {
    if (!fiadoPagoModal) return;

    fiadoPagoModal.classList.remove('show');
    fiadoPagoModal.setAttribute('aria-hidden', 'true');
    fiadoPagoActual = null;
}

async function confirmarFiadoPago() {
    if (!fiadoPagoActual) return;

    const saldo = Number(fiadoPagoActual.saldo != null
        ? fiadoPagoActual.saldo
        : (Number(fiadoPagoActual.monto) || 0)
            - (Number(fiadoPagoActual.montoPagado) || 0));
    const monto = Number(fiadoPagoMonto.value);

    if (!Number.isFinite(monto) || monto <= 0) {
        mostrarMensajePagoFiado('El monto debe ser mayor a cero.', 'error');
        fiadoPagoMonto.focus();
        return;
    }

    if (monto - saldo > 0.001) {
        mostrarMensajePagoFiado(
            `El monto supera el saldo pendiente (${formatearMoneda(saldo)}).`, 'error');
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

        mostrarMensajeFiado(
            `${datos.message || 'Cobro registrado'} · `
            + `${fiadoPagoMedio.value === 'FISICO' ? 'Físico' : 'Digital'} `
            + formatearMoneda(monto),
            'success'
        );

        cerrarFiadoPago();
        await cargarFiados();
        await cargarCaja();
        cargarVentas();

    } catch (error) {
        console.error('Error al cobrar el crédito:', error);
        mostrarMensajePagoFiado(
            error.message || 'No se pudo registrar el cobro. Inténtalo de nuevo.', 'error');
    } finally {
        fiadoPagoConfirmar.disabled = false;
        fiadoPagoConfirmar.textContent = texto;
    }
}

async function descargarFiadosPdf() {
    if (rolActual !== 'Empleado') return;

    if (fiadosPdfBtn) {
        fiadosPdfBtn.disabled = true;
    }

    try {
        const consulta = fiadosEstado
            ? `?estado=${encodeURIComponent(fiadosEstado)}`
            : '';
        const { blob, respuesta } = await Api.archivo(
            `/api/fiados/${idEmpresaActual}/pdf${consulta}`
        );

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

        mostrarMensajeFiado('Reporte de créditos descargado en PDF.', 'success');
    } catch (error) {
        console.error('Error al descargar el reporte de créditos:', error);
        mostrarMensajeFiado(
            error.message || 'No se pudo descargar el reporte.', 'error');
    } finally {
        if (fiadosPdfBtn) fiadosPdfBtn.disabled = false;
    }
}

async function descargarFiadosExcel() {
    if (rolActual !== 'Empleado') return;

    try {
        const consulta = fiadosEstado
            ? `?estado=${encodeURIComponent(fiadosEstado)}`
            : '';
        await descargarExcel(
            `/api/fiados/${idEmpresaActual}/excel${consulta}`,
            fiadosExcelBtn,
            `reporte-creditos-${fiadosEstado.toLowerCase() || 'todos'}.xlsx`);
        mostrarMensajeFiado('Reporte de créditos descargado en Excel.', 'success');
    } catch (error) {
        console.error('Error al descargar el reporte de créditos en Excel:', error);
        mostrarMensajeFiado(
            error.message || 'No se pudo descargar el Excel.', 'error');
    }
}

if (fiadosBusqueda) {
    fiadosBusqueda.addEventListener('input', () => {
        fiadosBusquedaTexto = fiadosBusqueda.value;
        pintarFiados();
    });
}

if (fiadosEstadoFiltro) {
    fiadosEstadoFiltro.addEventListener('change', () => {
        fiadosEstado = fiadosEstadoFiltro.value;
        pintarFiados();
    });
}

if (fiadosOrden) {
    fiadosOrden.addEventListener('change', () => {
        fiadosOrdenActual = fiadosOrden.value;
        pintarFiados();
    });
}

if (fiadoPagoClose) fiadoPagoClose.addEventListener('click', cerrarFiadoPago);
if (fiadoPagoCancelar) fiadoPagoCancelar.addEventListener('click', cerrarFiadoPago);
if (fiadoPagoConfirmar) fiadoPagoConfirmar.addEventListener('click', confirmarFiadoPago);

if (fiadoPagoModal) {
    fiadoPagoModal.addEventListener('click', evento => {
        if (evento.target === fiadoPagoModal) cerrarFiadoPago();
    });
}

if (fiadosPdfBtn) {
    fiadosPdfBtn.addEventListener('click', descargarFiadosPdf);
}

if (fiadosExcelBtn) {
    fiadosExcelBtn.addEventListener('click', descargarFiadosExcel);
}

/* -------------------------------------------------------------
   Reportes
   ------------------------------------------------------------- */
let reportesDias = 30;
let reporteVisto = false;

const reporteFecha = document.getElementById('reporteFecha');
const reporteDiarioPdfBtn = document.getElementById('reporteDiarioPdfBtn');
const reporteDiarioExcelBtn = document.getElementById('reporteDiarioExcelBtn');
const reporteDiarioMensaje = document.getElementById('reporteDiarioMensaje');

function hoyLocal() {
    const hoy = new Date();
    const mes = String(hoy.getMonth() + 1).padStart(2, '0');
    const dia = String(hoy.getDate()).padStart(2, '0');
    return `${hoy.getFullYear()}-${mes}-${dia}`;
}

function mostrarMensajeReporteDiario(texto, tipo = '') {
    if (!reporteDiarioMensaje) return;
    reporteDiarioMensaje.textContent = texto || '';
    reporteDiarioMensaje.className = 'form-message' + (tipo ? ' ' + tipo : '');
}

async function descargarReporteDiario(formato, boton) {
    if (!idEmpresaActual) return;

    const fecha = reporteFecha ? reporteFecha.value : '';

    if (!fecha) {
        mostrarMensajeReporteDiario('Selecciona la fecha del reporte.', 'error');
        if (reporteFecha) reporteFecha.focus();
        return;
    }

    if (fecha > hoyLocal()) {
        mostrarMensajeReporteDiario(
            'La fecha del reporte no puede ser futura.', 'error');
        return;
    }

    const texto = boton.textContent;
    boton.disabled = true;
    boton.textContent = 'Generando...';
    mostrarMensajeReporteDiario('');

    try {
        const { blob, respuesta } = await Api.archivo(
            `/api/reportes/ventas/${idEmpresaActual}/diario/${formato}?fecha=${fecha}`);

        if (!blob.size) {
            throw new Error('El archivo llegó vacío');
        }

        const disposicion = respuesta.headers.get('Content-Disposition') || '';
        const coincidencia = disposicion.match(/filename="?([^";]+)"?/i);
        const archivo = coincidencia
            ? coincidencia[1]
            : `reporte-diario-${fecha}.${formato === 'pdf' ? 'pdf' : 'xlsx'}`;

        const url = URL.createObjectURL(blob);
        const enlace = document.createElement('a');
        enlace.href = url;
        enlace.download = archivo;
        document.body.appendChild(enlace);
        enlace.click();
        enlace.remove();
        setTimeout(() => URL.revokeObjectURL(url), 5000);

        mostrarMensajeReporteDiario(
            `Reporte diario en ${formato === 'pdf' ? 'PDF' : 'Excel'} descargado.`,
            'success');
    } catch (error) {
        console.error('Error al descargar el reporte diario:', error);
        mostrarMensajeReporteDiario(
            error.message || 'No se pudo descargar el reporte diario.', 'error');
    } finally {
        boton.disabled = false;
        boton.textContent = texto;
    }
}

if (reporteFecha) {
    const hoy = hoyLocal();
    reporteFecha.max = hoy;
    reporteFecha.value = hoy;
    reporteFecha.addEventListener('change', () => {
        mostrarMensajeReporteDiario('');
    });
}

function marcarReporteCargando(activo) {
    if (!generarReporteBtn) {
        return;
    }

    generarReporteBtn.disabled = activo;
    generarReporteBtn.setAttribute('aria-busy', activo ? 'true' : 'false');

    if (generarReporteTexto) {
        generarReporteTexto.textContent = activo ? 'Generando PDF...' : 'Generar reporte PDF';
    }
}

function mostrarEstadoReporte(mensaje, esError = false) {
    if (!reporteEstado) {
        return;
    }

    reporteEstado.textContent = mensaje;
    reporteEstado.classList.toggle('reportes-estado-error', esError);
}

function horaReporte() {
    return new Date().toLocaleTimeString('es-CO', {
        hour: '2-digit',
        minute: '2-digit'
    });
}

async function consultarReporte(dias = reportesDias) {
    const datos = await Api.json(`/api/reportes/ventas/${idEmpresaActual}?dias=${dias}`);
    mostrarReporte(datos.reporte || {});
    return datos;
}

/**
 * Cambia el reporte con una transición corta. La primera pintada es directa;
 * las siguientes actualizan sin el parpadeo que se veía al cambiar de rango.
 */
function mostrarReporte(reporte) {
    if (!reportesView) {
        pintarReporte(reporte);
        return;
    }

    if (!reporteVisto) {
        reporteVisto = true;
        pintarReporte(reporte);
        return;
    }

    reportesView.classList.add('reporte-cambiando');

    requestAnimationFrame(() => {
        pintarReporte(reporte);
        requestAnimationFrame(() => {
            reportesView.classList.remove('reporte-cambiando');
        });
    });
}

function nombreArchivoPdf(respuesta, dias) {
    const disposicion = respuesta.headers.get('Content-Disposition') || '';
    const conCodificacion = disposicion.match(/filename\*=UTF-8''([^;]+)/i);
    if (conCodificacion) {
        try {
            return decodeURIComponent(conCodificacion[1]);
        } catch (error) {
            // Se usa el nombre por defecto si la cabecera viene mal codificada.
        }
    }

    const simple = disposicion.match(/filename="?([^";]+)"?/i);
    if (simple) {
        return simple[1];
    }

    // La cabecera Content-Disposition no está expuesta por CORS, así que se
    // construye el mismo nombre que usa el backend.
    const hoy = new Date();
    const fecha = [
        hoy.getFullYear(),
        String(hoy.getMonth() + 1).padStart(2, '0'),
        String(hoy.getDate()).padStart(2, '0')
    ].join('-');

    return `reporte-ventas-${fecha}-${dias}dias.pdf`;
}

async function descargarReportePdf(dias = reportesDias) {
    const { blob: archivo, respuesta } = await Api.archivo(
        `/api/reportes/ventas/${idEmpresaActual}/pdf?dias=${dias}`
    );

    if (!archivo.size) {
        throw new Error('El PDF llegó vacío');
    }

    const url = URL.createObjectURL(archivo);
    const enlace = document.createElement('a');
    enlace.href = url;
    enlace.download = nombreArchivoPdf(respuesta, dias);
    document.body.appendChild(enlace);
    enlace.click();
    enlace.remove();
    setTimeout(() => URL.revokeObjectURL(url), 5000);
}

async function descargarReporteVentasExcel() {
    if (!idEmpresaActual) return;

    try {
        await descargarExcel(
            `/api/reportes/ventas/${idEmpresaActual}/excel?dias=${reportesDias}`,
            generarReporteExcelBtn,
            `reporte-ventas-${reportesDias}dias.xlsx`);
        mostrarEstadoReporte('Reporte de ventas descargado en Excel.');
    } catch (error) {
        console.error('Error al descargar el reporte de ventas en Excel:', error);
        mostrarEstadoReporte(
            error.message || 'No se pudo descargar el Excel.', true);
    }
}

async function generarReporte(dias = reportesDias) {
    if (!idEmpresaActual) {
        mostrarEstadoReporte('Inicia sesión para generar el reporte.', true);
        return;
    }

    reportesDias = dias;
    marcarReporteCargando(true);
    mostrarEstadoReporte('Generando reporte y PDF...');

    const resultados = await Promise.allSettled([
        consultarReporte(dias),
        descargarReportePdf(dias)
    ]);

    const errorVista = resultados[0].status === 'rejected';
    const errorPdf = resultados[1].status === 'rejected';

    if (errorVista) {
        console.error('Error al cargar el reporte de ventas:', resultados[0].reason);
        mostrarReporte({});
    }

    if (errorPdf) {
        console.error('Error al descargar el PDF del reporte:', resultados[1].reason);
    }

    if (errorVista && errorPdf) {
        mostrarEstadoReporte('No se pudo generar el reporte. Revisa la conexión.', true);
    } else if (errorPdf) {
        mostrarEstadoReporte('El reporte se actualizó, pero el PDF no se pudo descargar.', true);
    } else {
        mostrarEstadoReporte(`Reporte PDF descargado (${dias} días) a las ${horaReporte()}`);
    }

    marcarReporteCargando(false);
}

function cargarReportes(dias = reportesDias) {
    if (!idEmpresaActual) {
        mostrarEstadoReporte('Inicia sesión para generar el reporte.', true);
        return Promise.resolve();
    }

    reportesDias = dias;
    marcarReporteCargando(true);
    mostrarEstadoReporte('Generando reporte...');

    return consultarReporte(dias)
        .then(() => {
            mostrarEstadoReporte(`Reporte actualizado a las ${horaReporte()}`);
        })
        .catch(error => {
            console.error('Error al cargar el reporte de ventas:', error);
            mostrarReporte({});
            mostrarEstadoReporte('No se pudo generar el reporte. Revisa la conexión.', true);
        })
        .finally(() => {
            marcarReporteCargando(false);
        });
}

function pintarReporte(reporte) {
    reporteActual = reporte;
    const resumen = reporte.resumen || {};
    const serie = reporte.serieDiaria || [];
    const productos = reporte.productos || [];
    const categorias = reporte.categorias || [];

    document.getElementById('reporteIngresos').textContent =
        formatearMoneda(resumen.ingresosPeriodo || 0);
    document.getElementById('reporteVentas').textContent =
        formatearNumero(resumen.ventasPeriodo || 0);
    document.getElementById('reporteGanancia').textContent =
        formatearMoneda(resumen.gananciaNeta || 0);
    document.getElementById('reporteUnidades').textContent =
        formatearCantidad(resumen.unidadesPeriodo || 0);

    document.getElementById('reporteHoy').textContent =
        `${formatearNumero(resumen.ventasHoy || 0)} ventas · `
        + formatearMoneda(resumen.ingresosHoy || 0);
    document.getElementById('reporteHistorico').textContent =
        `${formatearNumero(resumen.ventasTotales || 0)} ventas · `
        + formatearMoneda(resumen.ingresosTotales || 0);
    document.getElementById('reporteMargen').textContent =
        formatearPorcentaje(resumen.margenGanancia || 0);

    const dias = Number(resumen.dias) || reportesDias;
    document.getElementById('reportePeriodoTexto').textContent =
        `Periodo de ${dias} ${dias === 1 ? 'día' : 'días'}`;

    pintarGraficaLinea(serie);
    pintarProductosReporte(productos);
    pintarCategoriasReporte(categorias);
}

function formatearMonedaCompacta(valor) {
    const numero = Number(valor) || 0;

    if (Math.abs(numero) >= 1000000) {
        return '$' + (numero / 1000000).toLocaleString('es-CO', {
            maximumFractionDigits: 1
        }) + ' M';
    }
    if (Math.abs(numero) >= 1000) {
        return '$' + (numero / 1000).toLocaleString('es-CO', {
            maximumFractionDigits: 1
        }) + ' mil';
    }
    return formatearMoneda(numero);
}

function fechaCortaReporte(fecha) {
    const partes = String(fecha).split('-');

    if (partes.length !== 3) return fecha;

    const valor = new Date(Number(partes[0]), Number(partes[1]) - 1, Number(partes[2]));
    return valor.toLocaleDateString('es-CO', { day: '2-digit', month: 'short' });
}

function fechaLargaReporte(fecha) {
    const partes = String(fecha).split('-');

    if (partes.length !== 3) return fecha;

    const valor = new Date(Number(partes[0]), Number(partes[1]) - 1, Number(partes[2]));
    return valor.toLocaleDateString('es-CO', {
        weekday: 'short', day: '2-digit', month: 'short', year: 'numeric'
    });
}

function escaparHtml(texto) {
    return String(texto == null ? '' : texto)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function maximoBonito(valor) {
    if (!valor || valor <= 0) return 1;

    const magnitud = Math.pow(10, Math.floor(Math.log10(valor)));
    const paso = magnitud / 2;
    return Math.ceil(valor / paso) * paso;
}

function pintarGraficaLinea(serie) {
    const total = serie.reduce((suma, dia) => suma + Number(dia.ingresos || 0), 0);
    const totalTexto = document.getElementById('reporteSerieTotal');

    if (!serie.length || total <= 0) {
        totalTexto.textContent = 'Sin ventas';
        reporteLineaChart.innerHTML =
            '<p class="reporte-empty">Aún no hay ventas en este periodo. '
            + 'Registra una venta para ver la gráfica.</p>';
        return;
    }

    totalTexto.textContent = `${formatearMoneda(total)} en total`;

    const ancho = 760;
    const alto = 280;
    const margenIzq = 76;
    const margenDer = 20;
    const margenSup = 24;
    const margenInf = 42;
    const areaAncho = ancho - margenIzq - margenDer;
    const areaAlto = alto - margenSup - margenInf;

    const valores = serie.map(dia => Number(dia.ingresos) || 0);
    const maximo = maximoBonito(Math.max(...valores));

    const posiciones = valores.map((valor, indice) => {
        const x = serie.length === 1
            ? margenIzq + areaAncho / 2
            : margenIzq + (indice * areaAncho) / (serie.length - 1);
        const y = margenSup + areaAlto - (valor / maximo) * areaAlto;
        return { x, y, valor, dia: serie[indice] };
    });

    const yBase = margenSup + areaAlto;
    const linea = posiciones
        .map((punto, indice) => `${indice === 0 ? 'M' : 'L'} ${punto.x.toFixed(1)} ${punto.y.toFixed(1)}`)
        .join(' ');
    const area = `M ${posiciones[0].x.toFixed(1)} ${yBase} `
        + linea.replace(/^M/, 'L')
        + ` L ${posiciones[posiciones.length - 1].x.toFixed(1)} ${yBase} Z`;

    // Líneas guía y etiquetas del eje vertical
    let rejilla = '';
    for (let i = 0; i <= 4; i++) {
        const y = margenSup + (areaAlto * i) / 4;
        const valor = maximo * (4 - i) / 4;
        rejilla += `<line x1="${margenIzq}" y1="${y.toFixed(1)}" x2="${ancho - margenDer}" y2="${y.toFixed(1)}" class="chart-grid-line"/>`;
        rejilla += `<text x="${margenIzq - 10}" y="${(y + 4).toFixed(1)}" text-anchor="end" class="chart-axis-label">${escaparHtml(formatearMonedaCompacta(valor))}</text>`;
    }

    // Etiquetas del eje horizontal sin saturar la gráfica
    const paso = Math.max(1, Math.ceil(serie.length / 7));
    let etiquetasX = '';
    posiciones.forEach((punto, indice) => {
        const esUltimo = indice === posiciones.length - 1;
        if (indice % paso !== 0 && !esUltimo) return;

        etiquetasX += `<text x="${punto.x.toFixed(1)}" y="${alto - 14}" text-anchor="middle" class="chart-axis-label">`
            + `${escaparHtml(fechaCortaReporte(punto.dia.fecha))}</text>`;
    });

    const mostrarPuntos = serie.length <= 31;
    let puntos = '';

    posiciones.forEach(punto => {
        const titulo = `${fechaLargaReporte(punto.dia.fecha)}: `
            + `${formatearMoneda(punto.valor)} · `
            + `${formatearNumero(punto.dia.ventas)} ventas`;

        if (mostrarPuntos) {
            puntos += `<circle cx="${punto.x.toFixed(1)}" cy="${punto.y.toFixed(1)}" r="4" class="chart-point">`
                + `<title>${escaparHtml(titulo)}</title></circle>`;
        } else {
            puntos += `<circle cx="${punto.x.toFixed(1)}" cy="${punto.y.toFixed(1)}" r="6" class="chart-point-hit">`
                + `<title>${escaparHtml(titulo)}</title></circle>`;
        }
    });

    const gradienteInicio = colorTema('--color-red', '#c70039');

    reporteLineaChart.innerHTML = `
        <svg viewBox="0 0 ${ancho} ${alto}" class="line-chart" role="img"
             aria-label="Ingresos por día del periodo seleccionado">
            <defs>
                <linearGradient id="reporteAreaGradiente" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stop-color="${gradienteInicio}" stop-opacity="0.28"/>
                    <stop offset="100%" stop-color="${gradienteInicio}" stop-opacity="0.02"/>
                </linearGradient>
            </defs>
            ${rejilla}
            <path d="${area}" fill="url(#reporteAreaGradiente)"/>
            <path d="${linea}" class="chart-line"/>
            ${etiquetasX}
            ${puntos}
        </svg>
    `;
}

function pintarProductosReporte(productos) {
    if (!productos.length) {
        reporteProductos.innerHTML =
            '<p class="reporte-empty">Todavía no hay productos vendidos en este periodo.</p>';
        return;
    }

    const maximo = Math.max(...productos.map(producto => Number(producto.ingresos) || 0), 1);

    reporteProductos.innerHTML = productos.map((producto, indice) => {
        const ingresos = Number(producto.ingresos) || 0;
        const porcentaje = Math.max((ingresos / maximo) * 100, 3);
        const categoria = producto.categoria || 'Sin categoría';

        return `
            <div class="product-bar-row">
                <div class="product-bar-head">
                    <span class="product-bar-name">
                        <span class="product-bar-index">${indice + 1}</span>
                        ${escaparHtml(producto.nombre)}
                    </span>
                    <span class="product-bar-value">${formatearMoneda(ingresos)}</span>
                </div>
                <div class="product-bar-track">
                    <span class="product-bar-fill" style="width: ${porcentaje.toFixed(1)}%"></span>
                </div>
                <span class="product-bar-meta">
                    ${formatearCantidad(producto.cantidad)} unidades · ${escaparHtml(categoria)}
                </span>
            </div>
        `;
    }).join('');
}

function pintarCategoriasReporte(categorias) {
    const total = categorias.reduce(
        (suma, categoria) => suma + Number(categoria.ingresos || 0), 0);

    if (!categorias.length || total <= 0) {
        reporteCategorias.innerHTML =
            '<p class="reporte-empty">Aún no hay ingresos por categoría en este periodo.</p>';
        return;
    }

    const radio = 56;
    const circunferencia = 2 * Math.PI * radio;
    const colores = coloresCategorias();
    let desplazamiento = 0;

    const segmentos = categorias.map((categoria, indice) => {
        const ingresos = Number(categoria.ingresos) || 0;
        const fraccion = ingresos / total;
        const largo = fraccion * circunferencia;
        const color = colores[indice % colores.length];

        const segmento = `
            <circle cx="70" cy="70" r="${radio}" fill="none"
                    stroke="${color}" stroke-width="20"
                    stroke-dasharray="${largo.toFixed(2)} ${(circunferencia - largo).toFixed(2)}"
                    stroke-dashoffset="${(-desplazamiento).toFixed(2)}"
                    transform="rotate(-90 70 70)" class="donut-segment">
                <title>${escaparHtml(categoria.categoria)}: ${formatearMoneda(ingresos)}</title>
            </circle>
        `;

        desplazamiento += largo;
        return segmento;
    }).join('');

    const leyenda = categorias.map((categoria, indice) => {
        const ingresos = Number(categoria.ingresos) || 0;
        const porcentaje = total > 0 ? (ingresos / total) * 100 : 0;
        const color = colores[indice % colores.length];

        return `
            <li class="donut-legend-item">
                <span class="legend-dot" style="background:${color}"></span>
                <span class="legend-name">${escaparHtml(categoria.categoria)}</span>
                <span class="legend-value">
                    ${formatearMoneda(ingresos)}
                    <small>${porcentaje.toLocaleString('es-CO', { maximumFractionDigits: 1 })}%</small>
                </span>
            </li>
        `;
    }).join('');

    reporteCategorias.innerHTML = `
        <div class="donut-chart">
            <svg viewBox="0 0 140 140" role="img"
                 aria-label="Distribución de ingresos por categoría">
                ${segmentos}
                <text x="70" y="66" text-anchor="middle" class="donut-total-label">Total</text>
                <text x="70" y="86" text-anchor="middle" class="donut-total-value">
                    ${escaparHtml(formatearMonedaCompacta(total))}
                </text>
            </svg>
        </div>
        <ul class="donut-legend">${leyenda}</ul>
    `;
}

if (reportesFiltros) {
    reportesFiltros.querySelectorAll('.filtro-btn').forEach(boton => {
        boton.addEventListener('click', () => {
            reportesFiltros.querySelectorAll('.filtro-btn').forEach(otro => {
                otro.classList.toggle('active', otro === boton);
            });

            // Se actualiza inmediatamente al elegir el periodo y el botón
            // permite volver a generar el mismo reporte cuando se necesite.
            reportesDias = Number(boton.dataset.dias) || 30;
            cargarReportes(reportesDias);
        });
    });
}

if (cajaForm) {
    cajaForm.addEventListener('submit', registrarMovimientoCaja);
}

if (cajaTipo) {
    cajaTipo.addEventListener('change', actualizarDisponibleCaja);
}

if (cajaMedio) {
    cajaMedio.addEventListener('change', actualizarDisponibleCaja);
}

if (abrirCajaBtn) {
    abrirCajaBtn.addEventListener('click', abrirModalAperturaCaja);
}

if (cerrarCajaBtn) {
    cerrarCajaBtn.addEventListener('click', abrirModalCierreCaja);
}

if (cajaAperturaClose) {
    cajaAperturaClose.addEventListener('click', cerrarModalAperturaCaja);
}

if (cajaAperturaCancelar) {
    cajaAperturaCancelar.addEventListener('click', cerrarModalAperturaCaja);
}

if (cajaAperturaConfirmar) {
    cajaAperturaConfirmar.addEventListener('click', confirmarAperturaCaja);
}

if (cajaAperturaModal) {
    cajaAperturaModal.addEventListener('click', evento => {
        if (evento.target === cajaAperturaModal) cerrarModalAperturaCaja();
    });
}

if (cajaCierreClose) {
    cajaCierreClose.addEventListener('click', cerrarModalCierreCaja);
}

if (cajaCierreCancelar) {
    cajaCierreCancelar.addEventListener('click', cerrarModalCierreCaja);
}

if (cajaCierreConfirmar) {
    cajaCierreConfirmar.addEventListener('click', confirmarCierreCaja);
}

if (cajaCierreModal) {
    cajaCierreModal.addEventListener('click', evento => {
        if (evento.target === cajaCierreModal) cerrarModalCierreCaja();
    });
}

if (cajaContadoFisico) {
    cajaContadoFisico.addEventListener('input', actualizarDiferenciasCierre);
}

if (cajaContadoDigital) {
    cajaContadoDigital.addEventListener('input', actualizarDiferenciasCierre);
}

actualizarDisponibleCaja();

if (generarReporteBtn) {
    generarReporteBtn.addEventListener('click', () => {
        generarReporte(reportesDias);
    });
}

if (generarReporteExcelBtn) {
    generarReporteExcelBtn.addEventListener('click', descargarReporteVentasExcel);
}

if (reporteDiarioPdfBtn) {
    reporteDiarioPdfBtn.addEventListener('click', () => {
        descargarReporteDiario('pdf', reporteDiarioPdfBtn);
    });
}

if (reporteDiarioExcelBtn) {
    reporteDiarioExcelBtn.addEventListener('click', () => {
        descargarReporteDiario('excel', reporteDiarioExcelBtn);
    });
}

/* Fin de la lógica del dashboard */
