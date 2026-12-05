const togglePassword = document.getElementById('togglePassword');
const passwordInput = document.getElementById('password');
const eyeIcon = document.getElementById('eyeIcon');
const loginForm = document.getElementById('loginForm');
const toast = document.getElementById('toast');
const toastMessage = document.getElementById('toastMessage');

// El enlace arranca apuntando al archivo (funciona con Live Server, donde no
// existen las rutas limpias). Cuando la página la sirve el backend o el sitio
// en producción, se cambia a la ruta canónica /registro.
if (!(typeof ES_DESARROLLO === 'boolean' && ES_DESARROLLO)) {
    const enlaceRegistro = document.getElementById('registroLink');

    if (enlaceRegistro) {
        enlaceRegistro.setAttribute('href', '/registro');
    }

    const enlaceRecuperar = document.getElementById('recuperarLink');

    if (enlaceRecuperar) {
        enlaceRecuperar.setAttribute('href', '/recuperar');
    }

    const enlaceInicio = document.getElementById('homeLink');

    if (enlaceInicio) {
        enlaceInicio.setAttribute('href', '/');
    }
}

/** Indica si la página se abrió con Live Server (puerto distinto al backend). */
function enDesarrollo() {
    return typeof ES_DESARROLLO === 'boolean' && ES_DESARROLLO;
}

/** Archivo HTML equivalente a cada ruta limpia, para Live Server. */
function archivoDelPanel(ruta) {
    if (ruta === '/empresa') return 'Dashboar-empresa.html';
    if (ruta === '/administracion') return 'Dashboard-admin.html';
    return 'Dashboar-inicio.html';
}

// Mostrar / ocultar contraseña
togglePassword.addEventListener('click', function () {

    const type = passwordInput.getAttribute('type') === 'password'
        ? 'text'
        : 'password';

    passwordInput.setAttribute('type', type);

});

// Mostrar mensajes
function showToast(message, type = 'success') {

    toastMessage.textContent = message;

    toast.className = 'toast ' + type + ' show';

    setTimeout(() => {
        toast.classList.remove('show');
    }, 4500);

}

// Prepara el token CSRF antes de que el usuario envíe el formulario.
Api.obtenerTokenCsrf().catch(error => {
    console.error('No se pudo preparar el formulario de acceso:', error);
});

// Login
loginForm.addEventListener('submit', async function (e) {

    e.preventDefault();

    const email = document.getElementById('email').value.trim();
    const password = document.getElementById('password').value.trim();

    if (!email || !password) {

        showToast(
            'Por favor completa todos los campos',
            'error'
        );

        return;
    }

    const btn = document.querySelector('.login-btn');

    btn.textContent = 'Conectando...';
    btn.disabled = true;

    try {
        const data = await Api.json('/api/auth/login', {
            method: 'POST',
            redirigir401: false,
            body: {
                email: email,
                password: password
            }
        });

        // La sesión real vive en una cookie HttpOnly del servidor. No se
        // guarda ninguna prueba de identidad en localStorage.
        Api.limpiarDatosLocales();

        showToast(
            data.message || '¡Inicio de sesión exitoso!',
            'success'
        );

        // Cada rol entra a su panel: la empresa al suyo, el administrador a
        // la administración y el empleado/vendedor al panel operativo.
        // Con Live Server las rutas limpias no existen: se abre el archivo.
        const destino = data.rol === 'Empresa'
            ? '/empresa'
            : data.rol === 'Administrador'
                ? '/administracion'
                : '/dashboard';

        window.location.href = enDesarrollo()
            ? archivoDelPanel(destino)
            : destino;

    } catch (error) {

        console.error('Error:', error);

        showToast(
            error.message || 'Error al conectar con Spring Boot',
            'error'
        );

    } finally {

        btn.textContent = 'Iniciar sesión';
        btn.disabled = false;

    }

});