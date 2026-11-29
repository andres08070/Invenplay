const togglePassword = document.getElementById('togglePassword');
const passwordInput = document.getElementById('password');
const eyeIcon = document.getElementById('eyeIcon');
const loginForm = document.getElementById('loginForm');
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
        const destino = data.rol === 'Empresa'
            ? '/empresa'
            : data.rol === 'Administrador'
                ? '/administracion'
                : '/dashboard';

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