const form = document.getElementById('resetForm');
const nueva = document.getElementById('nueva');
const confirmar = document.getElementById('confirmar');
const toast = document.getElementById('toast');
const toastMessage = document.getElementById('toastMessage');

function showToast(message, type = 'success') {
    toastMessage.textContent = message;
    toast.className = 'toast ' + type + ' show';
    setTimeout(() => {
        toast.classList.remove('show');
    }, 3000);
}

function getToken() {
    const params = new URLSearchParams(window.location.search);
    return params.get('token') || '';
}

form.addEventListener('submit', async function (e) {
    e.preventDefault();

    const token = getToken();
    const pass1 = nueva.value.trim();
    const pass2 = confirmar.value.trim();

    if (!token) {
        showToast('Token inválido o faltante', 'error');
        return;
    }
    if (!pass1 || !pass2) {
        showToast('Completa ambos campos', 'error');
        return;
    }
    if (pass1.length < 6) {
        showToast('La contraseña debe tener al menos 6 caracteres', 'error');
        return;
    }
    if (pass1 !== pass2) {
        showToast('Las contraseñas no coinciden', 'error');
        return;
    }

    const btn = form.querySelector('.login-btn');
    btn.textContent = 'Restableciendo...';
    btn.disabled = true;

    try {
        const respuesta = await fetch(`${BASE_URL}/api/auth/restablecer`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ token: token, nuevaContrasena: pass1 })
        });

        const datos = await respuesta.json().catch(() => ({}));

        if (!respuesta.ok || !datos.success) {
            throw new Error(datos.message || 'No se pudo restablecer la contraseña');
        }

        showToast(datos.message || 'Contraseña restablecida correctamente', 'success');
        setTimeout(() => {
            window.location.href = 'Index.html';
        }, 1500);
    } catch (error) {
        console.error('Error al restablecer:', error);
        showToast(error.message, 'error');
    } finally {
        btn.textContent = 'Restablecer';
        btn.disabled = false;
    }
});
