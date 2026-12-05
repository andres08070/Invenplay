/* =============================================================
   InvenPlay - Panel de administración
   Lógica de Dashboard-admin.html: usuarios, roles, estados y
   ajuste manual del tiempo de suscripción.
   ============================================================= */

/* -------------------------------------------------------------
   1. SESIÓN Y ELEMENTOS
   La identidad se carga desde /api/auth/sesion. Los valores de
   localStorage no se usan para autorizar ni para decidir el rol.
   ------------------------------------------------------------- */
let idUsuarioActual = null;
let emailActual = '';
let rolActual = 'Usuario';
let nombreActual = '';

const menuToggle = document.getElementById('menuToggle');
const sidebar = document.getElementById('sidebar');

const searchInput = document.getElementById('searchInput');
const roleFilter = document.getElementById('roleFilter');
const estadoFilter = document.getElementById('estadoFilter');
const incluirInactivos = document.getElementById('incluirInactivos');
const refreshBtn = document.getElementById('refreshBtn');
const addUserBtn = document.getElementById('addUserBtn');

const usersTableBody = document.getElementById('usersTableBody');
const usersCount = document.getElementById('usersCount');
const emptyState = document.getElementById('emptyState');
const tableInfo = document.getElementById('tableInfo');

const statTotalUsuarios = document.getElementById('statTotalUsuarios');
const statUsuariosActivos = document.getElementById('statUsuariosActivos');
const statPorVencer = document.getElementById('statPorVencer');
const statVencidas = document.getElementById('statVencidas');

const userModal = document.getElementById('userModal');
const userForm = document.getElementById('userForm');
const userModalTitleText = document.getElementById('userModalTitleText');
const closeUserModalBtn = document.getElementById('closeUserModal');
const cancelUserBtn = document.getElementById('cancelUser');
const saveUserBtn = document.getElementById('saveUser');
const userFormMessage = document.getElementById('userFormMessage');

const userId = document.getElementById('userId');
const userNombre = document.getElementById('userNombre');
const userNombreLabel = document.getElementById('userNombreLabel');
const userNit = document.getElementById('userNit');
const userNitField = document.getElementById('userNitField');
const userEmpresaField = document.getElementById('userEmpresaField');
const userEmpresa = document.getElementById('userEmpresa');
const userEmpleadoField = document.getElementById('userEmpleadoField');
const userEmpleado = document.getElementById('userEmpleado');
const userCorreo = document.getElementById('userCorreo');
const userContrasena = document.getElementById('userContrasena');
const userTelefono = document.getElementById('userTelefono');
const userDireccion = document.getElementById('userDireccion');
const userRol = document.getElementById('userRol');
const userEstado = document.getElementById('userEstado');
const userDiasField = document.getElementById('userDiasField');
const userDias = document.getElementById('userDias');
const userDiasHelp = document.getElementById('userDiasHelp');
const passwordRequired = document.getElementById('passwordRequired');
const passwordHelp = document.getElementById('passwordHelp');
const roleHelp = document.getElementById('roleHelp');

const subModal = document.getElementById('subModal');
const closeSubModalBtn = document.getElementById('closeSubModal');
const cancelSubBtn = document.getElementById('cancelSub');
const saveSubBtn = document.getElementById('saveSub');
const subUserId = document.getElementById('subUserId');
const subUserAvatar = document.getElementById('subUserAvatar');
const subUserName = document.getElementById('subUserName');
const subUserEmail = document.getElementById('subUserEmail');
const subCurrentDate = document.getElementById('subCurrentDate');
const subDias = document.getElementById('subDias');
const subPreview = document.getElementById('subPreview');
const subPreviewDetalle = document.getElementById('subPreviewDetalle');
const subMensaje = document.getElementById('subMensaje');

const configModal = document.getElementById('configModal');
const closeConfigBtn = document.getElementById('closeModal');
const cancelConfigBtn = document.getElementById('cancelConfig');
const themeGrid = document.getElementById('themeGrid');
const temaEstado = document.getElementById('temaEstado');
const configUserName = document.getElementById('configUserName');
const configUserEmail = document.getElementById('configUserEmail');

const toast = document.getElementById('toast');
const toastMessage = document.getElementById('toastMessage');

/* -------------------------------------------------------------
   2. ESTADO
   ------------------------------------------------------------- */
let usuarios = [];
let roles = [];
let estados = [];
let empresas = [];
let usuarioEditando = null;
let usuarioSuscripcion = null;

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

/* -------------------------------------------------------------
   3. UTILIDADES
   ------------------------------------------------------------- */
function mostrarToast(mensaje, tipo = 'success') {
    if (!mensaje) {
        toast.classList.remove('show');
        return;
    }

    toastMessage.textContent = mensaje;
    toast.className = 'toast ' + tipo + ' show';

    clearTimeout(mostrarToast.temporizador);
    mostrarToast.temporizador = setTimeout(() => {
        toast.classList.remove('show');
    }, 4500);
}

function normalizar(texto) {
    return String(texto || '')
        .normalize('NFD')
        .replace(/[\u0300-\u036f]/g, '')
        .toLowerCase()
        .trim();
}

function formatearFecha(valor) {
    if (!valor) return '—';

    const fecha = new Date(valor);
    if (Number.isNaN(fecha.getTime())) return '—';

    return fecha.toLocaleDateString('es-ES', {
        day: '2-digit',
        month: 'short',
        year: 'numeric'
    });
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

function getDisplayName(nombre, correo) {
    if (nombre && nombre.trim()) return nombre.trim();

    const prefijo = (correo || '').split('@')[0];
    if (!prefijo) return 'Administrador';

    return prefijo
        .split(/[._-]+/)
        .filter(Boolean)
        .map(parte => parte.charAt(0).toUpperCase() + parte.slice(1))
        .join(' ');
}

function diasRestantes(fechaFin) {
    if (!fechaFin) return null;

    const fin = new Date(fechaFin).getTime();
    if (Number.isNaN(fin)) return null;

    return Math.ceil((fin - Date.now()) / 86400000);
}

function estadoSuscripcion(usuario) {
    if (usuario.rol === 'Administrador') {
        return { texto: 'Sin límite', clase: 'none' };
    }

    const dias = diasRestantes(usuario.fechaFinSuscripcion);

    if (dias === null) {
        return { texto: 'Sin suscripción', clase: 'danger' };
    }

    if (dias <= 0) {
        return { texto: 'Vencida', clase: 'danger' };
    }

    if (dias <= 7) {
        return { texto: `Vence en ${dias} d`, clase: 'warn' };
    }

    return { texto: `${dias} días restantes`, clase: 'ok' };
}

function claseRol(rol) {
    switch (normalizar(rol)) {
        case 'administrador': return 'admin';
        case 'empleado': return 'empleado';
        case 'vendedor': return 'vendedor';
        default: return 'empresa';
    }
}

/** En la interfaz el rol Empleado se llama Local; el valor interno no cambia. */
function nombreRolVisible(rol) {
    return rol === 'Empleado' ? 'Local' : (rol || 'Sin rol');
}

// Empleado y vendedor son cuentas de local: se asocian a una empresa y
// heredan de ella el NIT y la suscripción.
function esRolLocal(rol) {
    return rol === 'Empleado' || rol === 'Vendedor';
}

/** Misma regla que el servidor: 8+ caracteres, con al menos una letra y un número. */
function contrasenaValida(valor) {
    return typeof valor === 'string'
        && valor.length >= 8
        && valor.length <= 72
        && /[A-Za-z]/.test(valor)
        && /[0-9]/.test(valor)
        && !/\s/.test(valor);
}

async function peticion(ruta, opciones = {}) {
    try {
        return await Api.json(ruta, opciones);
    } catch (error) {
        if (error.status === 403 && error.codigo === 'ACCESO_DENEGADO') {
            throw new Error('No tienes permisos para realizar esta acción');
        }
        throw error;
    }
}

/* -------------------------------------------------------------
   4. FECHA, PERFIL Y TEMA
   ------------------------------------------------------------- */
function updateDate() {
    const ahora = new Date();
    const opciones = { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' };
    const formateada = ahora.toLocaleDateString('es-ES', opciones);
    document.getElementById('currentDate').textContent =
        formateada.charAt(0).toUpperCase() + formateada.slice(1);
}

function pintarPerfil() {
    const nombre = getDisplayName(nombreActual, emailActual);

    document.getElementById('userName').textContent = nombre;
    document.getElementById('userRole').textContent = nombreRolVisible(rolActual);
    document.getElementById('userAvatar').textContent = iniciales(nombre, emailActual);
    configUserName.textContent = nombre;
    configUserEmail.textContent = emailActual;
}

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

function abrirConfig() {
    configModal.classList.add('show');
    marcarTemaActivo(temaGuardado());
    temaEstado.textContent = '';
}

function cerrarConfig() {
    configModal.classList.remove('show');
    temaEstado.textContent = '';
}

/* -------------------------------------------------------------
   5. CARGA DE DATOS
   ------------------------------------------------------------- */
async function cargarCatalogos() {
    try {
        const [datosRoles, datosEstados] = await Promise.all([
            peticion('/api/admin/roles'),
            peticion('/api/admin/estados')
        ]);

        roles = datosRoles.roles || [];
        estados = datosEstados.estados || [];
        pintarSelects();
    } catch (error) {
        console.error('No se pudieron cargar roles y estados:', error);
        mostrarToast('No se pudieron cargar los roles y estados. Inténtalo de nuevo.', 'error');
    }
}

function pintarSelects() {
    if (roles.length) {
        const filtroRol = roleFilter.value;
        roleFilter.innerHTML = '';
        roleFilter.appendChild(new Option('Todos los roles', ''));
        roles.forEach(rol => roleFilter.appendChild(new Option(nombreRolVisible(rol), rol)));
        roleFilter.value = roles.includes(filtroRol) ? filtroRol : '';

        // La cuenta de administrador está protegida: no se crean ni se
        // editan administradores desde el panel.
        const rolesDisponibles = roles.filter(rol => rol !== 'Administrador');
        const valorRol = userRol.value;

        userRol.innerHTML = '';
        rolesDisponibles.forEach(rol => userRol.appendChild(new Option(nombreRolVisible(rol), rol)));
        userRol.value = rolesDisponibles.includes(valorRol)
            ? valorRol
            : (rolesDisponibles.includes('Empresa') ? 'Empresa' : rolesDisponibles[0]);
    }

    if (estados.length) {
        const filtroEstado = estadoFilter.value;
        estadoFilter.innerHTML = '';
        estadoFilter.appendChild(new Option('Todos los estados', ''));
        estados.forEach(estado => estadoFilter.appendChild(new Option(estado, estado)));
        estadoFilter.value = estados.includes(filtroEstado) ? filtroEstado : '';

        const valorEstado = userEstado.value;
        userEstado.innerHTML = '';
        estados.forEach(estado => userEstado.appendChild(new Option(estado, estado)));
        userEstado.value = estados.includes(valorEstado)
            ? valorEstado
            : (estados.includes('Activo') ? 'Activo' : estados[0]);
    }
}

async function cargarUsuarios() {
    usersTableBody.innerHTML = '<tr><td colspan="7" class="empty-row">Cargando usuarios...</td></tr>';

    try {
        const datos = await peticion('/api/admin/usuarios'
            + (incluirInactivos.checked ? '?incluirInactivos=true' : ''));
        usuarios = datos.usuarios || [];
        await cargarEmpresas();
        pintarResumen();
        pintarUsuarios();
    } catch (error) {
        console.error('No se pudieron cargar los usuarios:', error);
        usersTableBody.innerHTML =
            '<tr><td colspan="7" class="empty-row">No se pudieron cargar los usuarios.</td></tr>';
        tableInfo.textContent = 'Error de conexión';
        mostrarToast(error.message, 'error');
    }
}

/**
 * Empresas a las que se puede asociar un empleado. Si la consulta falla se
 * usa la lista de usuarios ya cargada para no dejar el desplegable vacío.
 */
async function cargarEmpresas() {
    try {
        const datos = await peticion('/api/admin/empresas');
        empresas = datos.empresas || [];
    } catch (error) {
        console.error('No se pudieron cargar las empresas:', error);
        empresas = [];
    }

    pintarEmpresas(userEmpresa.value);
}

function pintarResumen() {
    const total = usuarios.length;
    const activos = usuarios.filter(usuario => usuario.estado === 'Activo').length;
    const noAdministradores = usuarios.filter(usuario =>
        usuario.rol !== 'Administrador' && !usuario.suscripcionHeredada
    );

    const porVencer = noAdministradores.filter(usuario => {
        const dias = diasRestantes(usuario.fechaFinSuscripcion);
        return dias !== null && dias > 0 && dias <= 7;
    }).length;

    const vencidas = noAdministradores.filter(usuario => {
        const dias = diasRestantes(usuario.fechaFinSuscripcion);
        return dias === null || dias <= 0;
    }).length;

    statTotalUsuarios.textContent = total;
    statUsuariosActivos.textContent = activos;
    statPorVencer.textContent = porVencer;
    statVencidas.textContent = vencidas;
}

/* -------------------------------------------------------------
   6. TABLA DE USUARIOS
   ------------------------------------------------------------- */
function filtrarUsuarios() {
    const busqueda = normalizar(searchInput.value);
    const rol = roleFilter.value;
    const estado = estadoFilter.value;

    return usuarios.filter(usuario => {
        if (rol && usuario.rol !== rol) return false;
        if (estado && usuario.estado !== estado) return false;
        if (!busqueda) return true;

        return normalizar(usuario.nombreEmpresa).includes(busqueda)
            || normalizar(usuario.correo).includes(busqueda)
            || normalizar(usuario.nit).includes(busqueda)
            || normalizar(usuario.empresaNombre).includes(busqueda);
    });
}

function crearCelda(etiqueta) {
    const celda = document.createElement('td');
    if (etiqueta) celda.dataset.label = etiqueta;
    return celda;
}

function crearBotonAccion(clase, titulo, svg) {
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = `action-btn ${clase}`;
    boton.title = titulo;
    boton.setAttribute('aria-label', titulo);
    boton.innerHTML = svg;
    return boton;
}

function iconoRol(rol) {
    if (rol === 'Administrador') {
        return '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z"/></svg>';
    }

    if (rol === 'Vendedor') {
        return '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M3 3h2l.4 2M7 13h10l4-8H5.4M7 13L5.4 5M7 13l-2.293 2.293c-.63.63-.184 1.707.707 1.707H17m0 0a2 2 0 100 4 2 2 0 000-4zm-8 2a2 2 0 11-4 0 2 2 0 014 0z"/></svg>';
    }

    return '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z"/></svg>';
}

function pintarUsuarios() {
    const filtrados = filtrarUsuarios();

    usersCount.textContent = filtrados.length;
    usersTableBody.innerHTML = '';

    if (filtrados.length === 0) {
        emptyState.classList.add('show');

        const titulo = emptyState.querySelector('h4');
        const texto = emptyState.querySelector('p');

        if (usuarios.length === 0) {
            titulo.textContent = 'Aún no hay usuarios';
            texto.textContent = 'Crea el primer usuario con el botón "Nuevo usuario".';
        } else {
            titulo.textContent = 'No se encontraron usuarios';
            texto.textContent = 'Cambia la búsqueda o los filtros para ver otros resultados.';
        }
    } else {
        emptyState.classList.remove('show');
    }

    tableInfo.textContent = filtrados.length === usuarios.length
        ? `${usuarios.length} ${usuarios.length === 1 ? 'usuario' : 'usuarios'} en total`
        : `Mostrando ${filtrados.length} de ${usuarios.length} usuarios`;

    filtrados.forEach(usuario => {
        usersTableBody.appendChild(crearFilaUsuario(usuario));
    });
}

function crearFilaUsuario(usuario) {
    const fila = document.createElement('tr');
    const esPropio = usuario.idUsuario === idUsuarioActual;
    const esAdministrador = usuario.rol === 'Administrador';

    // Usuario
    const celdaUsuario = crearCelda('Usuario');
    const userCell = document.createElement('div');
    userCell.className = 'user-cell';

    const avatar = document.createElement('div');
    avatar.className = 'user-cell-avatar';
    avatar.textContent = iniciales(usuario.nombreEmpresa, usuario.correo);

    const info = document.createElement('div');
    info.className = 'user-cell-info';

    const nombre = document.createElement('div');
    nombre.className = 'uname';
    nombre.textContent = usuario.nombreEmpresa || 'Sin nombre';

    const correo = document.createElement('div');
    correo.className = 'uemail';
    correo.textContent = usuario.correo || '';

    info.append(nombre, correo);

    if (usuario.empresaNombre) {
        const empresa = document.createElement('div');
        empresa.className = 'ucompany';
        empresa.textContent = `Empresa: ${usuario.empresaNombre}`;
        info.appendChild(empresa);
    }

    if (usuario.empleadoNombre) {
        const empleado = document.createElement('div');
        empleado.className = 'ucompany';
        empleado.textContent = `Local: ${usuario.empleadoNombre}`;
        info.appendChild(empleado);
    }

    if (usuario.sesionActiva) {
        const enLinea = document.createElement('div');
        enLinea.className = 'usession';
        enLinea.textContent = '● En línea';
        info.appendChild(enLinea);
    }

    userCell.append(avatar, info);
    celdaUsuario.appendChild(userCell);
    fila.appendChild(celdaUsuario);

    // NIT
    const celdaNit = crearCelda('NIT');
    celdaNit.className = 'nit-cell';
    celdaNit.textContent = usuario.nit || '—';
    if (usuario.empresaNombre) {
        celdaNit.title = `NIT de ${usuario.empresaNombre}`;
    }
    fila.appendChild(celdaNit);

    // Rol
    const celdaRol = crearCelda('Rol');
    const rolBadge = document.createElement('span');
    rolBadge.className = `role-badge ${claseRol(usuario.rol)}`;
    rolBadge.innerHTML = iconoRol(usuario.rol);
    rolBadge.appendChild(document.createTextNode(nombreRolVisible(usuario.rol)));
    celdaRol.appendChild(rolBadge);
    fila.appendChild(celdaRol);

    // Estado
    const celdaEstado = crearCelda('Estado');
    const estadoBadge = document.createElement('span');
    estadoBadge.className = `status-badge ${usuario.estado === 'Activo' ? 'active' : 'inactive'}`;

    const punto = document.createElement('span');
    punto.className = 'status-dot';

    estadoBadge.append(punto, document.createTextNode(usuario.estado || 'Sin estado'));
    celdaEstado.appendChild(estadoBadge);
    fila.appendChild(celdaEstado);

    // Suscripción
    const celdaSuscripcion = crearCelda('Suscripción');
    const subCell = document.createElement('div');
    subCell.className = 'sub-cell';

    const fecha = document.createElement('span');
    fecha.className = 'sub-date';
    fecha.textContent = esAdministrador
        ? 'Acceso total'
        : usuario.suscripcionHeredada
            ? `${formatearFecha(usuario.fechaFinSuscripcion)} · empresa`
            : formatearFecha(usuario.fechaFinSuscripcion);

    const estadoSub = estadoSuscripcion(usuario);
    const subBadge = document.createElement('span');
    subBadge.className = `sub-badge ${estadoSub.clase}`;
    subBadge.textContent = estadoSub.texto;

    subCell.append(fecha, subBadge);
    celdaSuscripcion.appendChild(subCell);
    fila.appendChild(celdaSuscripcion);

    // Registro
    const celdaRegistro = crearCelda('Registro');
    celdaRegistro.textContent = formatearFecha(usuario.fechaRegistro);
    fila.appendChild(celdaRegistro);

    // Acciones
    const celdaAcciones = crearCelda('Acciones');
    const acciones = document.createElement('div');
    acciones.className = 'action-btns';

    const btnTiempo = crearBotonAccion(
        'time',
        esAdministrador
            ? 'Los administradores no tienen límite'
            : usuario.suscripcionHeredada
                ? 'La suscripción se gestiona desde la empresa'
                : 'Ajustar suscripción',
        '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z"/></svg>'
    );

    if (esAdministrador || usuario.suscripcionHeredada) {
        btnTiempo.disabled = true;
    } else {
        btnTiempo.addEventListener('click', () => abrirModalSuscripcion(usuario));
    }

    const btnEditar = crearBotonAccion(
        'edit',
        'Editar usuario',
        '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M11 5H6a2 2 0 00-2 2v11a2 2 0 002 2h11a2 2 0 002-2v-5m-1.414-9.414a2 2 0 112.828 2.828L11.828 15H9v-2.828l8.586-8.586z"/></svg>'
    );
    if (esAdministrador) {
        btnEditar.disabled = true;
        btnEditar.title = 'La cuenta de administrador está protegida';
    } else {
        btnEditar.addEventListener('click', () => abrirModalUsuario(usuario));
    }

    const btnEstado = crearBotonAccion(
        'estado',
        usuario.estado === 'Activo' ? 'Desactivar usuario' : 'Activar usuario',
        usuario.estado === 'Activo'
            ? '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M3 3l18 18"/></svg>'
            : '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/><path stroke-linecap="round" stroke-linejoin="round" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"/></svg>'
    );

    if (esPropio || esAdministrador) {
        btnEstado.disabled = true;
        btnEstado.title = esAdministrador
            ? 'La cuenta de administrador está protegida'
            : 'No puedes cambiar el estado de tu propia cuenta';
    } else {
        btnEstado.addEventListener('click', () => alternarEstado(usuario));
    }

    const btnInactivar = crearBotonAccion(
        'sesion',
        'Inactivar cuenta (no borra nada)',
        '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M18.364 18.364A9 9 0 005.636 5.636m12.728 12.728A9 9 0 015.636 5.636m12.728 12.728L5.636 5.636"/></svg>'
    );

    if (esPropio || esAdministrador) {
        btnInactivar.disabled = true;
        btnInactivar.title = esAdministrador
            ? 'La cuenta de administrador está protegida'
            : 'No puedes inactivar tu propia cuenta';
    } else {
        btnInactivar.addEventListener('click', () => eliminarUsuario(usuario));
    }

    const btnEliminar = crearBotonAccion(
        'delete',
        'Eliminar definitivamente (solo limpieza)',
        '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"/></svg>'
    );

    if (esPropio || esAdministrador) {
        btnEliminar.disabled = true;
        btnEliminar.title = esAdministrador
            ? 'La cuenta de administrador está protegida'
            : 'No puedes eliminar tu propia cuenta';
    } else {
        btnEliminar.addEventListener('click', () => eliminarDefinitivo(usuario));
    }

    const btnSesion = crearBotonAccion(
        'sesion',
        'Cerrar la sesión activa',
        '<svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1"/></svg>'
    );

    if (!usuario.sesionActiva || esPropio) {
        btnSesion.disabled = true;
        btnSesion.title = esPropio
            ? 'No puedes cerrar tu propia sesión desde el panel'
            : 'El usuario no tiene una sesión activa';
    } else {
        btnSesion.addEventListener('click', () => cerrarSesionUsuario(usuario));
    }

    acciones.append(btnTiempo, btnSesion, btnEditar, btnEstado, btnEliminar);
    celdaAcciones.appendChild(acciones);
    fila.appendChild(celdaAcciones);

    return fila;
}

/* -------------------------------------------------------------
   7. CREAR / EDITAR USUARIO
   ------------------------------------------------------------- */
function mostrarMensajeUsuario(mensaje, tipo = 'error') {
    userFormMessage.textContent = mensaje || '';
    userFormMessage.className = 'config-message' + (mensaje ? ' ' + tipo : '');
}

function actualizarDiasCreacion() {
    const esAdmin = userRol.value === 'Administrador';
    const esLocal = esRolLocal(userRol.value);

    if (esLocal) {
        userDias.disabled = true;
        userDias.value = 0;
        userDiasHelp.textContent = 'El local hereda la suscripción de su empresa.';
        return;
    }

    userDias.disabled = esAdmin || Boolean(usuarioEditando);
    userDiasHelp.textContent = esAdmin
        ? 'Los administradores tienen acceso sin límite.'
        : 'Se cuentan desde hoy. Puedes ajustarlos después.';

    if (usuarioEditando) return;

    if (esAdmin) {
        userDias.value = 0;
    } else if (Number(userDias.value) === 0) {
        userDias.value = 30;
    }
}

// Muestra u oculta los campos que dependen del rol seleccionado. Un
// empleado o un vendedor siempre va asociado a una empresa y, el vendedor,
// además a un empleado concreto (jerarquía Empresa -> Empleado -> Vendedor).
function actualizarCamposRol() {
    const esLocal = esRolLocal(userRol.value);
    const esVendedor = userRol.value === 'Vendedor';

    userNitField.hidden = esLocal;
    userNit.required = !esLocal;
    userEmpresaField.hidden = !esLocal;
    userEmpresa.required = esLocal;
    userEmpleadoField.hidden = !esVendedor;
    userEmpleado.required = esVendedor;

    if (userNombreLabel) {
        userNombreLabel.textContent = esVendedor
            ? 'Nombre del vendedor *'
            : esLocal
                ? 'Nombre del local *'
                : 'Nombre / empresa *';
    }

    if (esLocal) {
        pintarEmpresas(userEmpresa.value);

        if (esVendedor) {
            pintarEmpleadosDeEmpresa(userEmpleado.value);
        } else {
            userEmpleado.innerHTML = '';
        }
    } else {
        userEmpleado.innerHTML = '';
    }

    actualizarDiasCreacion();
}

// Opciones de empresa para asociar empleados: solo cuentas con rol Empresa
function pintarEmpresas(valorSeleccionado = '') {
    const disponibles = empresas.length
        ? empresas
        : usuarios
            .filter(usuario => usuario.rol === 'Empresa')
            .map(usuario => ({
                idUsuario: usuario.idUsuario,
                nombre: usuario.nombreEmpresa,
                nit: usuario.nit,
                estado: usuario.estado,
                empleados: null
            }));

    const actual = String(valorSeleccionado || '');

    userEmpresa.innerHTML = '';

    if (disponibles.length === 0) {
        userEmpresa.appendChild(
            new Option('No hay empresas registradas. Crea primero una cuenta de empresa.', '')
        );
        return;
    }

    userEmpresa.appendChild(new Option('Selecciona una empresa', ''));

    disponibles.forEach(empresa => {
        const etiqueta = [empresa.nombre || 'Sin nombre'];

        if (empresa.nit) {
            etiqueta.push(`NIT ${empresa.nit}`);
        }
        if (Number(empresa.empleados) > 0) {
            etiqueta.push(`${empresa.empleados} `
                + (Number(empresa.empleados) === 1 ? 'local' : 'locales'));
        }
        if (empresa.estado && empresa.estado !== 'Activo') {
            etiqueta.push(empresa.estado.toLowerCase());
        }

        userEmpresa.appendChild(
            new Option(etiqueta.join(' · '), empresa.idUsuario)
        );
    });

    const existe = disponibles.some(
        empresa => String(empresa.idUsuario) === actual
    );
    userEmpresa.value = existe ? actual : '';

    if (esRolLocal(userRol.value)) {
        pintarEmpleadosDeEmpresa(userEmpleado.value);
    }
}

// Empleados de la empresa seleccionada: son los únicos a los que se puede
// asociar un vendedor.
function pintarEmpleadosDeEmpresa(valorSeleccionado = '') {
    const idEmpresa = userEmpresa.value;
    const actual = String(valorSeleccionado || '');

    userEmpleado.innerHTML = '';

    if (!idEmpresa) {
        userEmpleado.appendChild(new Option('Selecciona primero la empresa', ''));
        return;
    }

    const empleados = usuarios
        .filter(usuario => usuario.rol === 'Empleado'
            && String(usuario.idEmpresa) === String(idEmpresa))
        .sort((a, b) => String(a.nombreEmpresa || '')
            .localeCompare(String(b.nombreEmpresa || ''), 'es'));

    if (!empleados.length) {
        userEmpleado.appendChild(
            new Option('Esa empresa no tiene locales. Crea uno primero.', '')
        );
        return;
    }

    userEmpleado.appendChild(new Option('Selecciona un local', ''));

    empleados.forEach(empleado => {
        const etiqueta = empleado.nombreEmpresa || empleado.correo;
        const estado = empleado.estado && empleado.estado !== 'Activo'
            ? ` · ${empleado.estado}`
            : '';

        userEmpleado.appendChild(
            new Option(etiqueta + estado, empleado.idUsuario)
        );
    });

    userEmpleado.value = empleados.some(
        empleado => String(empleado.idUsuario) === actual
    ) ? actual : '';
}

function abrirModalUsuario(usuario = null) {
    if (usuario && usuario.rol === 'Administrador') {
        mostrarToast('La cuenta de administrador está protegida y no se puede editar', 'error');
        return;
    }

    usuarioEditando = usuario;
    userForm.reset();
    mostrarMensajeUsuario('');

    const esPropio = Boolean(usuario && usuario.idUsuario === idUsuarioActual);

    userModalTitleText.textContent = usuario ? 'Editar usuario' : 'Nuevo usuario';
    saveUserBtn.textContent = usuario ? 'Guardar cambios' : 'Crear usuario';

    passwordRequired.hidden = Boolean(usuario);
    userContrasena.required = !usuario;
    passwordHelp.textContent = usuario
        ? 'Déjala vacía para conservar la contraseña actual.'
        : 'Mínimo 6 caracteres.';

    userDiasField.hidden = Boolean(usuario);

    if (usuario) {
        userId.value = usuario.idUsuario;
        userNombre.value = usuario.nombreEmpresa || '';
        userNit.value = usuario.nit || '';
        userCorreo.value = usuario.correo || '';
        userTelefono.value = usuario.telefono || '';
        userDireccion.value = usuario.direccion || '';
        userRol.value = usuario.rol || 'Empresa';
        userEstado.value = usuario.estado || 'Activo';
        userContrasena.value = '';
    } else {
        userId.value = '';
        userRol.value = 'Empresa';
        userEstado.value = 'Activo';
        userDias.value = 30;
    }

    pintarEmpresas(usuario ? usuario.idEmpresa : '');
    userEmpleado.value = usuario && usuario.idEmpleado
        ? String(usuario.idEmpleado)
        : '';

    userRol.disabled = esPropio;
    userEstado.disabled = esPropio;
    roleHelp.textContent = esPropio
        ? 'No puedes cambiar tu propio rol ni desactivar tu cuenta.'
        : 'El rol define los permisos dentro del panel.';

    actualizarCamposRol();

    userModal.classList.add('show');
    setTimeout(() => userNombre.focus(), 60);
}

function cerrarModalUsuario() {
    userModal.classList.remove('show');
    usuarioEditando = null;
    userForm.reset();
    mostrarMensajeUsuario('');
    userRol.disabled = false;
    userEstado.disabled = false;
}

async function guardarUsuario(evento) {    evento.preventDefault();
    mostrarMensajeUsuario('');

    const id = Number(userId.value) || null;
    const nombre = userNombre.value.trim();
    const nit = userNit.value.trim();
    const correo = userCorreo.value.trim();
    const contrasena = userContrasena.value;
    const telefono = userTelefono.value.trim();
    const direccion = userDireccion.value.trim();
    const rol = userRol.value;
    const estado = userEstado.value;
    const dias = Number(userDias.value);
    const esLocal = esRolLocal(rol);
    const esVendedor = rol === 'Vendedor';
    const idEmpresa = Number(userEmpresa.value) || null;
    const idEmpleado = Number(userEmpleado.value) || null;

    if (!nombre || !correo || (!esLocal && !nit)) {
        mostrarMensajeUsuario(esLocal
            ? 'Completa el nombre y el correo del local.'
            : 'Completa el nombre, el NIT y el correo.');
        return;
    }

    if (esLocal && !idEmpresa) {
        mostrarMensajeUsuario('Selecciona la empresa a la que pertenece el local.');
        return;
    }

    if (esVendedor && !idEmpleado) {
        mostrarMensajeUsuario('Selecciona el local del que depende el vendedor.');
        return;
    }

    if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(correo)) {
        mostrarMensajeUsuario('Escribe un correo electrónico válido.');
        return;
    }

    if (!id && !contrasenaValida(contrasena)) {
        mostrarMensajeUsuario('La contraseña debe tener al menos 8 caracteres '
            + 'con una letra y un número.');
        return;
    }

    if (id && contrasena && !contrasenaValida(contrasena)) {
        mostrarMensajeUsuario('La nueva contraseña debe tener al menos 8 caracteres '
            + 'con una letra y un número.');
        return;
    }

    if (!id && (!Number.isFinite(dias) || dias < 0 || dias > 3650)) {
        mostrarMensajeUsuario('Los días de suscripción deben estar entre 0 y 3650.');
        return;
    }

    const cuerpo = {
        nombreEmpresa: nombre,
        correo,
        telefono,
        direccion,
        rol,
        estado
    };

    if (esLocal) {
        cuerpo.idEmpresa = idEmpresa;

        if (esVendedor) {
            cuerpo.idEmpleado = idEmpleado;
        }
    } else {
        cuerpo.nit = nit;
    }

    if (contrasena) cuerpo.contrasena = contrasena;
    if (!id) cuerpo.diasSuscripcion = esLocal ? 0 : dias;

    saveUserBtn.disabled = true;
    saveUserBtn.textContent = id ? 'Guardando...' : 'Creando...';

    try {
        const datos = await peticion(
            id ? `/api/admin/usuarios/${id}` : '/api/admin/usuarios',
            {
                method: id ? 'PUT' : 'POST',
                body: cuerpo
            }
        );

        cerrarModalUsuario();

        if (!id && esLocal) {
            const empresa = empresas.find(
                item => Number(item.idUsuario) === idEmpresa
            );
            const empleado = usuarios.find(
                item => Number(item.idUsuario) === idEmpleado
            );

            const destino = esVendedor && empleado
                ? `${empleado.nombreEmpresa || empleado.correo}`
                : (empresa ? empresa.nombre : '');

            mostrarToast(
                destino
                    ? `${nombreRolVisible(rol)} creado y asociado a ${destino}`
                    : (datos.message || `${nombreRolVisible(rol)} creado correctamente`),
                'success'
            );
        } else {
            mostrarToast(datos.message || 'Usuario guardado.', 'success');
        }

        await cargarUsuarios();
    } catch (error) {
        mostrarMensajeUsuario(error.message);
    } finally {
        saveUserBtn.disabled = false;
        saveUserBtn.textContent = id ? 'Guardar cambios' : 'Crear usuario';
    }
}

/* -------------------------------------------------------------
   8. ESTADO DEL USUARIO
   ------------------------------------------------------------- */
async function alternarEstado(usuario) {
    if (usuario.idUsuario === idUsuarioActual) {
        mostrarToast('No puedes desactivar tu propia cuenta', 'error');
        return;
    }

    const nuevoEstado = usuario.estado === 'Activo' ? 'Inactivo' : 'Activo';

    try {
        const datos = await peticion(`/api/admin/usuarios/${usuario.idUsuario}/estado`, {
            method: 'PUT',
            body: { estado: nuevoEstado }
        });

        mostrarToast(datos.message || 'Estado actualizado', 'success');
        await cargarUsuarios();
    } catch (error) {
        mostrarToast(error.message, 'error');
    }
}

async function eliminarDefinitivo(usuario) {
    if (usuario.idUsuario === idUsuarioActual) {
        mostrarToast('No puedes eliminar tu propia cuenta', 'error');
        return;
    }

    const primero = confirm(
        `¿Eliminar definitivamente a "${usuario.nombreEmpresa}"?\n\n`
        + 'Se borran la cuenta y todo lo que depende de ella: locales, '
        + 'vendedores, ventas, inventario, fotografías, caja, créditos y pagos.\n\n'
        + 'Esta acción no se puede deshacer.'
    );

    if (!primero) return;

    const segundo = confirm(
        'Última confirmación: no habrá forma de recuperar esta cuenta ni sus datos. ¿Continuar?'
    );

    if (!segundo) return;

    try {
        const datos = await peticion(
            `/api/admin/usuarios/${usuario.idUsuario}/definitivo`,
            { method: 'DELETE' });

        mostrarToast(datos.message || 'Cuenta eliminada', 'success');
        await cargarUsuarios();
    } catch (error) {
        mostrarToast(error.message, 'error');
    }
}

async function eliminarUsuario(usuario) {
    if (usuario.idUsuario === idUsuarioActual) {
        mostrarToast('No puedes inactivar tu propia cuenta', 'error');
        return;
    }

    const confirmado = confirm(
        `¿Inactivar la cuenta de "${usuario.nombreEmpresa}"?\n\n`
        + 'Dejará de tener acceso, se cerrarán sus sesiones y desaparecerá de '
        + 'esta lista. No se borra nada: se puede reactivar cuando quieras.'
    );

    if (!confirmado) return;

    try {
        const datos = await peticion(`/api/admin/usuarios/${usuario.idUsuario}`, {
            method: 'DELETE'
        });

        mostrarToast(datos.message || 'Cuenta inactivada', 'success');
        await cargarUsuarios();
    } catch (error) {
        mostrarToast(error.message, 'error');
    }
}

/* -------------------------------------------------------------
   9. AJUSTE DE SUSCRIPCIÓN
   ------------------------------------------------------------- */
function calcularNuevaFecha(usuario, dias) {
    const ahora = new Date();
    let base = usuario.fechaFinSuscripcion
        ? new Date(usuario.fechaFinSuscripcion)
        : new Date(ahora);

    if (Number.isNaN(base.getTime())) {
        base = new Date(ahora);
    }

    // Al sumar tiempo a una suscripción vencida se parte de hoy,
    // igual que lo hace el backend.
    if (dias > 0 && base.getTime() < ahora.getTime()) {
        base = new Date(ahora);
    }

    base.setDate(base.getDate() + dias);
    return base;
}

function marcarBotonRapido(dias) {
    document.querySelectorAll('.sub-quick-btn').forEach(boton => {
        boton.classList.toggle('active', Number(boton.dataset.dias) === Number(dias));
    });
}

function actualizarVistaPrevia() {
    const dias = Number(subDias.value);

    if (!usuarioSuscripcion || !Number.isFinite(dias) || dias === 0) {
        subPreview.textContent = '—';
        subPreviewDetalle.textContent = 'Indica cuántos días sumar o restar.';
        return;
    }

    const nueva = calcularNuevaFecha(usuarioSuscripcion, dias);
    const restantes = Math.ceil((nueva.getTime() - Date.now()) / 86400000);

    subPreview.textContent = nueva.toLocaleDateString('es-ES', {
        day: '2-digit',
        month: 'long',
        year: 'numeric'
    });

    subPreviewDetalle.textContent = restantes > 0
        ? `Quedarían ${restantes} días de suscripción.`
        : 'La suscripción quedaría vencida.';
}

function abrirModalSuscripcion(usuario) {
    usuarioSuscripcion = usuario;

    subUserId.value = usuario.idUsuario;
    subUserName.textContent = usuario.nombreEmpresa || 'Sin nombre';
    subUserEmail.textContent = usuario.correo || '';
    subUserAvatar.textContent = iniciales(usuario.nombreEmpresa, usuario.correo);
    subCurrentDate.textContent = usuario.fechaFinSuscripcion
        ? formatearFecha(usuario.fechaFinSuscripcion)
        : 'Sin suscripción';

    subDias.value = 30;
    subMensaje.textContent = '';
    subMensaje.className = 'config-message';
    marcarBotonRapido(30);
    actualizarVistaPrevia();

    subModal.classList.add('show');
}

function cerrarModalSuscripcion() {
    subModal.classList.remove('show');
    usuarioSuscripcion = null;
    subMensaje.textContent = '';
    subMensaje.className = 'config-message';
}

async function guardarSuscripcion() {
    if (!usuarioSuscripcion) return;

    const dias = Number(subDias.value);

    if (!Number.isFinite(dias) || dias === 0) {
        subMensaje.textContent = 'Indica cuántos días sumar o restar.';
        subMensaje.className = 'config-message error';
        return;
    }

    if (Math.abs(dias) > 3650) {
        subMensaje.textContent = 'El ajuste no puede superar 3650 días.';
        subMensaje.className = 'config-message error';
        return;
    }

    saveSubBtn.disabled = true;
    saveSubBtn.textContent = 'Aplicando...';
    subMensaje.textContent = '';
    subMensaje.className = 'config-message';

    try {
        const datos = await peticion(
            `/api/admin/usuarios/${usuarioSuscripcion.idUsuario}/suscripcion`,
            {
                method: 'POST',
                body: { dias }
            }
        );

        cerrarModalSuscripcion();
        mostrarToast(datos.message || 'Suscripción actualizada', 'success');
        await cargarUsuarios();
    } catch (error) {
        subMensaje.textContent = error.message;
        subMensaje.className = 'config-message error';
    } finally {
        saveSubBtn.disabled = false;
        saveSubBtn.textContent = 'Aplicar ajuste';
    }
}

/* -------------------------------------------------------------
   10. EVENTOS
   ------------------------------------------------------------- */
function registrarEventos() {
    // Navegación móvil
    menuToggle.addEventListener('click', () => {
        sidebar.classList.toggle('open');
    });

    document.addEventListener('click', (evento) => {
        if (window.innerWidth > 900) return;

        if (!evento.target.closest('.sidebar') && !evento.target.closest('.menu-toggle')) {
            sidebar.classList.remove('open');
        }
    });

    // Búsqueda y filtros
    searchInput.addEventListener('input', pintarUsuarios);
    roleFilter.addEventListener('change', pintarUsuarios);
    estadoFilter.addEventListener('change', pintarUsuarios);

    if (incluirInactivos) {
        incluirInactivos.addEventListener('change', cargarUsuarios);
    }

    refreshBtn.addEventListener('click', async () => {
        refreshBtn.disabled = true;
        await cargarUsuarios();
        refreshBtn.disabled = false;
        mostrarToast('Lista actualizada', 'success');
    });

    // Modal de usuario
    addUserBtn.addEventListener('click', () => abrirModalUsuario());
    closeUserModalBtn.addEventListener('click', cerrarModalUsuario);
    cancelUserBtn.addEventListener('click', cerrarModalUsuario);
    userForm.addEventListener('submit', guardarUsuario);
    userRol.addEventListener('change', actualizarCamposRol);
    userEmpresa.addEventListener('change', () => {
        pintarEmpleadosDeEmpresa('');
    });

    userModal.addEventListener('click', (evento) => {
        if (evento.target === userModal) cerrarModalUsuario();
    });

    // Modal de suscripción
    closeSubModalBtn.addEventListener('click', cerrarModalSuscripcion);
    cancelSubBtn.addEventListener('click', cerrarModalSuscripcion);
    saveSubBtn.addEventListener('click', guardarSuscripcion);

    subDias.addEventListener('input', () => {
        marcarBotonRapido(Number(subDias.value));
        actualizarVistaPrevia();
    });

    document.querySelectorAll('.sub-quick-btn').forEach(boton => {
        boton.addEventListener('click', () => {
            subDias.value = boton.dataset.dias;
            marcarBotonRapido(boton.dataset.dias);
            actualizarVistaPrevia();
        });
    });

    subModal.addEventListener('click', (evento) => {
        if (evento.target === subModal) cerrarModalSuscripcion();
    });

    // Modal de configuración
    document.getElementById('openConfig').addEventListener('click', (evento) => {
        evento.preventDefault();
        abrirConfig();
    });

    document.getElementById('openConfig2').addEventListener('click', abrirConfig);
    closeConfigBtn.addEventListener('click', cerrarConfig);
    cancelConfigBtn.addEventListener('click', cerrarConfig);

    configModal.addEventListener('click', (evento) => {
        if (evento.target === configModal) cerrarConfig();
    });

    themeGrid.addEventListener('click', (evento) => {
        const tarjeta = evento.target.closest('.theme-card');
        if (!tarjeta) return;

        aplicarTema(tarjeta.dataset.theme);
        temaEstado.textContent = `Tema ${NOMBRES_TEMAS[temaGuardado()]} aplicado.`;
        temaEstado.className = 'config-message success';
    });

    // Cerrar sesión (servidor + navegador)
    document.getElementById('logoutBtn').addEventListener('click', (evento) => {
        evento.preventDefault();
        Api.cerrarSesion();
    });

    // Escape cierra los modales
    document.addEventListener('keydown', (evento) => {
        if (evento.key !== 'Escape') return;
        cerrarModalUsuario();
        cerrarModalSuscripcion();
        cerrarConfig();
    });
}

/* -------------------------------------------------------------
   11. INICIO
   ------------------------------------------------------------- */
async function validarSesion() {
    try {
        const datos = await Api.sesion();
        const usuario = datos.usuario || {};

        idUsuarioActual = Number(usuario.idUsuario) || null;
        emailActual = usuario.email || '';
        rolActual = usuario.rol || 'Usuario';
        nombreActual = usuario.nombre || usuario.nombreEmpresa || '';
    } catch (error) {
        console.error('No se pudo validar la sesión:', error);
        return false;
    }

    if (rolActual !== 'Administrador') {
        window.location.replace('/dashboard');
        return false;
    }

    return true;
}

document.addEventListener('DOMContentLoaded', async () => {
    if (!(await validarSesion())) return;

    updateDate();
    pintarPerfil();
    aplicarTema(temaGuardado(), false);
    registrarEventos();
    await cargarCatalogos();
    await cargarUsuarios();
});

/**
 * Cierra la sesión activa de un usuario (por si dejó la sesión abierta en
 * otro dispositivo). El usuario tendrá que iniciar sesión de nuevo.
 */
async function cerrarSesionUsuario(usuario) {
    const confirmado = confirm(
        `¿Cerrar la sesión activa de "${usuario.nombreEmpresa}"?\n\n`
        + 'El usuario tendrá que volver a iniciar sesión.'
    );

    if (!confirmado) return;

    try {
        const datos = await peticion(
            `/api/admin/usuarios/${usuario.idUsuario}/cerrar-sesion`,
            { method: 'POST' }
        );

        mostrarToast(datos.message || 'Sesión cerrada', 'success');
        await cargarUsuarios();
    } catch (error) {
        mostrarToast(error.message, 'error');
    }
}
