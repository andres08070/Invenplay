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

// Login
loginForm.addEventListener('submit', function (e) {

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

    // Conectar con Spring Boot
    fetch(`${BASE_URL}/api/auth/login`, {

        method: 'POST',

        headers: {
            'Content-Type': 'application/json'
        },

        body: JSON.stringify({
            email: email,
            password: password,
            rol: role
        })

    })
    .then(async response => {
        // Convertimos la respuesta a JSON (tanto si es éxito 200 como si es error 400/401)
        const data = await response.json();

        // Si la respuesta no es OK, lanzamos el objeto JSON del backend para que lo atrape el catch
        if (!response.ok) {
            throw data;
        }

        return data;
    })
    .then(data => {

        console.log('Respuesta del servidor:', data);

        // ---------------------------------------------------------
        // Persistencia de sesión
        // Guarda los datos del usuario en localStorage para que el
        // dashboard pueda validar la sesión y mostrar su información.
        // Si el backend no devuelve estos campos, se usan los valores
        // ingresados en el formulario.
        // ---------------------------------------------------------
        const usuario = {
            email: data.email || data.correo || email,
            role: data.rol || data.role || role,
            name: data.nombre || data.nombreEmpresa || ''
        };

        // Resumen del inventario enviado por el backend
        const resumen = data.resumen || {};

        localStorage.setItem('isLoggedIn', 'true');
        localStorage.setItem('userId', data.idUsuario || '');
        localStorage.setItem('empresaId', data.idEmpresa || data.idUsuario || '');
        localStorage.setItem('userEmail', usuario.email);
        localStorage.setItem('userRole', usuario.role);
        localStorage.setItem('companyNit', data.nit || '');
        localStorage.setItem('nombreEmpresa', data.nombreEmpresa || data.nombre || '');
        localStorage.setItem('empresaPrefijo', data.empresaPrefijo || '');

        if (usuario.name) {
            localStorage.setItem('userName', usuario.name);
        }

        if (data.fechaExpiracion || data.fecha_expiracion || data.expiracionSuscripcion) {
            localStorage.setItem('subscriptionFechaFin', data.fechaExpiracion || data.fecha_expiracion || data.expiracionSuscripcion);
        } else if (data.suscripcion && (data.suscripcion.fechaFin || data.suscripcion.fecha_expiracion)) {
            localStorage.setItem('subscriptionFechaFin', data.suscripcion.fechaFin || data.suscripcion.fecha_expiracion);
        } else {
            // Si el backend no envía fecha, no se reutiliza una vencida de otra sesión
            localStorage.removeItem('subscriptionFechaFin');
        }

        localStorage.setItem('inventoryTotalProductos', Number(resumen.totalProductos) || 0);
        localStorage.setItem('inventoryStockBajo', Number(resumen.stockBajo) || 0);
        localStorage.setItem('inventoryMovimientosHoy', Number(resumen.movimientosHoy) || 0);

        showToast(
            data.message,
            'success'
        );

        // Redirige al dashboard tras un login exitoso
        window.location.href = 'Dashboar-inicio.html';

    })
    .catch(error => {

        console.error('Error:', error);

        // Si el error viene estructurado desde el backend, mostramos su mensaje exacto (ej. "Contraseña incorrecta")
        if (error && error.message) {
            showToast(error.message, 'error');
        } else {
            showToast('Error al conectar con Spring Boot', 'error');
        }

    })
    .finally(() => {

        btn.textContent = 'Iniciar Sesión';
        btn.disabled = false;

    });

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
        const respuesta = await fetch(`${BASE_URL}/api/auth/recuperar`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({ correo: email })
        });

        const datos = await respuesta.json().catch(() => ({}));

        if (!respuesta.ok || !datos.success) {
            throw new Error(datos.message || 'No se pudo enviar el correo');
        }

        showToast(datos.message || 'Si el correo está registrado, recibirás un enlace de recuperación', 'success');
    } catch (error) {
        console.error('Error al recuperar contraseña:', error);
        showToast(error.message || 'No se pudo enviar el correo', 'error');
    } finally {
        forgotLink.style.pointerEvents = 'auto';
        forgotLink.textContent = '¿Olvidaste tu contraseña?';
    }

});