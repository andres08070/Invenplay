const togglePassword = document.getElementById('togglePassword');
const passwordInput = document.getElementById('password');
const eyeIcon = document.getElementById('eyeIcon');
const loginForm = document.getElementById('loginForm');
const forgotLink = document.getElementById('forgotLink');
const toast = document.getElementById('toast');
const toastMessage = document.getElementById('toastMessage');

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
    }, 3000);

}

// Aviso al volver desde Restablecer.html después de cambiar la contraseña
const paramsLogin = new URLSearchParams(window.location.search);
if (paramsLogin.get('reset') === '1') {
    showToast('Contraseña restablecida. Inicia sesión con tu nueva contraseña.', 'success');
    window.history.replaceState({}, document.title, window.location.pathname);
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
    const role = document.querySelector('input[name="role"]:checked').value;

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
                password: password,
                rol: role
            }
        });

        // La sesión real vive en una cookie HttpOnly del servidor. No se
        // guarda ninguna prueba de identidad en localStorage.
        Api.limpiarDatosLocales();

        showToast(
            data.message || '¡Inicio de sesión exitoso!',
            'success'
        );

        // La cuenta de empresa entra a su panel de gestión; el empleado y
        // el administrador siguen usando el panel operativo.
        const destino = data.rol === 'Empresa'
            ? 'Dashboar-empresa.html'
            : 'Dashboar-inicio.html';

        window.location.href = destino;

    } catch (error) {

        console.error('Error:', error);

        showToast(
            error.message || 'Error al conectar con Spring Boot',
            'error'
        );

    } finally {

        btn.textContent = 'Iniciar Sesión';
        btn.disabled = false;

    }

});

// Recuperar contraseña
forgotLink.addEventListener('click', async function (e) {

    e.preventDefault();

    const email = document.getElementById('email').value.trim();

    if (!email) {
        showToast('Ingresa tu correo primero', 'error');
        return;
    }

    forgotLink.style.pointerEvents = 'none';
    forgotLink.textContent = 'Enviando...';

    try {
        const datos = await Api.json('/api/auth/recuperar', {
            method: 'POST',
            redirigir401: false,
            body: { correo: email }
        });

        showToast(datos.message || 'Si el correo está registrado, recibirás un enlace de recuperación', 'success');
    } catch (error) {
        console.error('Error al recuperar contraseña:', error);
        showToast(error.message || 'No se pudo enviar el correo', 'error');
    } finally {
        forgotLink.style.pointerEvents = 'auto';
        forgotLink.textContent = '¿Olvidaste tu contraseña?';
    }

});