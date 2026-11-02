const togglePassword = document.getElementById('togglePassword');
const passwordInput = document.getElementById('password');
const eyeIcon = document.getElementById('eyeIcon');
const registerForm = document.getElementById('registerForm');
const toast = document.getElementById('toast');
const toastMessage = document.getElementById('toastMessage');
const aceptaTerminos = document.getElementById('aceptaTerminos');
const aceptaPrivacidad = document.getElementById('aceptaPrivacidad');

// Mostrar / ocultar contraseña
togglePassword.addEventListener('click', function () {
    const type = passwordInput.getAttribute('type') === 'password' ? 'text' : 'password';
    passwordInput.setAttribute('type', type);

    if (type === 'text') {
        eyeIcon.innerHTML = '<path stroke-linecap="round" stroke-linejoin="round" d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M9.88 9.88l-3.29-3.29m7.532 7.532l3.29 3.29M3 3l3.59 3.59m0 0A9.953 9.953 0 0112 5c4.478 0 8.268 2.943 9.543 7a10.025 10.025 0 01-4.132 5.411m0 0L21 21"/>';
    } else {
        eyeIcon.innerHTML = '<path stroke-linecap="round" stroke-linejoin="round" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/><path stroke-linecap="round" stroke-linejoin="round" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"/>';
    }
});

// Indicador de fortaleza de la contraseña
passwordInput.addEventListener('input', function () {
    const pwd = this.value;
    const bars = [
        document.getElementById('bar1'),
        document.getElementById('bar2'),
        document.getElementById('bar3'),
        document.getElementById('bar4')
    ];
    const strengthText = document.getElementById('strengthText');

    let strength = 0;
    if (pwd.length >= 6) strength++;
    if (pwd.length >= 10) strength++;
    if (/[A-Z]/.test(pwd) && /[0-9]/.test(pwd)) strength++;
    if (/[^A-Za-z0-9]/.test(pwd)) strength++;

    let level = 'weak';
    let label = 'Débil';
    if (strength >= 3) { level = 'medium'; label = 'Media'; }
    if (strength >= 4) { level = 'strong'; label = 'Fuerte'; }
    if (pwd.length === 0) { level = ''; label = 'Fortaleza de la contraseña'; }

    bars.forEach((bar, i) => {
        bar.className = 'strength-bar';
        if (i < strength) {
            bar.classList.add('active', level);
        }
    });

    strengthText.textContent = label;
});

// Notificaciones
function showToast(message, type = 'success') {
    toastMessage.textContent = message;
    toast.className = 'toast ' + type + ' show';
    setTimeout(() => {
        toast.classList.remove('show');
    }, 3500);
}

// Registro
registerForm.addEventListener('submit', function (e) {
    e.preventDefault();

    const codigo = document.getElementById('codigo').value.trim();
    const nombre = document.getElementById('nombre').value.trim();
    const email = document.getElementById('email').value.trim();
    const password = document.getElementById('password').value;
    const role = document.querySelector('input[name="role"]:checked').value;

    if (!codigo || !nombre || !email || !password) {
        showToast('Por favor completa todos los campos', 'error');
        return;
    }

    if (password.length < 6) {
        showToast('La contraseña debe tener al menos 6 caracteres', 'error');
        return;
    }

    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailRegex.test(email)) {
        showToast('Ingresa un correo electrónico válido', 'error');
        return;
    }

    // La aceptación de los documentos legales es obligatoria y separada.
    if (!aceptaTerminos.checked || !aceptaPrivacidad.checked) {
        showToast('Debes aceptar los Términos y Condiciones y la Política de Tratamiento de Datos', 'error');
        return;
    }

    const btn = document.querySelector('.register-btn');
    btn.textContent = 'Registrando...';
    btn.disabled = true;

    // Evidencia local de la aceptación. En producción, el backend debe
    // guardar la fecha, la versión de los documentos y la IP del usuario.
    const aceptacion = {
        fecha: new Date().toISOString(),
        versionTerminos: '2026-11-01',
        versionPrivacidad: '2026-11-01',
        correo: email
    };
    localStorage.setItem('invenplayAceptacionLegal', JSON.stringify(aceptacion));

    setTimeout(() => {
        showToast(`¡Cuenta creada exitosamente! Bienvenido ${nombre}`, 'success');
        btn.textContent = 'Registrarse';
        btn.disabled = false;
        console.log('Registro:', { codigo, nombre, email, role, aceptacion });
    }, 1500);
});
