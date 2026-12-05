/* =============================================================
   InvenPlay - Registro público de empresas
   -------------------------------------------------------------
   Valida en el navegador lo mismo que valida el servidor y crea
   la cuenta con POST /api/registro. Al terminar, la sesión ya
   quedó iniciada y se entra directo al panel de empresa.
   ============================================================= */
(function () {
    'use strict';

    const $ = id => document.getElementById(id);

    const formulario = $('registroForm');
    const boton = $('registrarBtn');
    const toast = $('toast');
    const toastMessage = $('toastMessage');

    const CORREO = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
    const TELEFONO = /^[0-9+()\-\s]{7,20}$/;
    const NIT = /^[0-9-]{5,20}$/;

    let temporizadorToast = null;

    /**
     * Aviso flotante, igual que en los paneles ("Local creado",
     * "Membresía creada"...). Reemplaza al texto pequeño que quedaba
     * escondido debajo del formulario.
     */
    function mostrarToast(texto, tipo = 'error') {

        if (!toast || !toastMessage) return;

        toastMessage.textContent = texto || '';
        toast.className = 'toast ' + tipo + ' show';

        clearTimeout(temporizadorToast);
        temporizadorToast = setTimeout(() => {
            toast.classList.remove('show');
        }, 5500);
    }

    function ocultarToast() {
        if (!toast) return;
        clearTimeout(temporizadorToast);
        toast.classList.remove('show');
    }

    function valor(id) {
        return $(id).value.trim();
    }

    function validar() {

        const nombre = valor('nombreEmpresa');
        const correo = valor('correo');
        const telefono = valor('telefono');
        const nit = valor('nit');
        const contrasena = $('contrasena').value;
        const confirmar = $('confirmar').value;

        if (nombre.length < 3) {
            return 'Escribe el nombre de tu empresa (mínimo 3 caracteres).';
        }

        if (!CORREO.test(correo)) {
            return 'Escribe un correo electrónico válido.';
        }

        if (telefono && !TELEFONO.test(telefono)) {
            return 'El teléfono solo admite números, espacios, +, - y paréntesis.';
        }

        if (!nit) {
            return 'El NIT es obligatorio.';
        }

        if (!NIT.test(nit)) {
            return 'El NIT solo admite números y guiones (5 a 20 caracteres).';
        }

        if (contrasena.length < 8) {
            return 'La contraseña debe tener al menos 8 caracteres.';
        }

        if (!/[A-Za-z]/.test(contrasena) || !/[0-9]/.test(contrasena)) {
            return 'La contraseña debe incluir al menos una letra y un número.';
        }

        if (contrasena !== confirmar) {
            return 'Las contraseñas no coinciden.';
        }

        if (!$('aceptaTerminos').checked) {
            return 'Acepta los términos y condiciones.';
        }

        if (!$('aceptaDatos').checked) {
            return 'Autoriza el tratamiento de tus datos personales.';
        }

        return null;
    }

    async function registrar(evento) {

        evento.preventDefault();
        ocultarToast();

        const problema = validar();

        if (problema) {
            mostrarToast(problema, 'error');
            return;
        }

        const cuerpo = {
            nombreEmpresa: valor('nombreEmpresa'),
            correo: valor('correo'),
            telefono: valor('telefono'),
            nit: valor('nit'),
            contrasena: $('contrasena').value,
            aceptaTerminos: $('aceptaTerminos').checked,
            aceptaDatos: $('aceptaDatos').checked
        };

        boton.disabled = true;
        boton.textContent = 'Creando cuenta...';

        try {
            await Api.json('/api/registro', { method: 'POST', body: cuerpo });

            // La sesión ya quedó abierta en el servidor. Con Live Server
            // las rutas limpias no existen: se abre el archivo del panel.
            // Si la página no viene del backend, la ruta /empresa no existe:
            // se abre el archivo del panel directamente.
            const puerto = window.location.port;
            const enDesarrollo = puerto !== '' && puerto !== '8080';

            window.location.replace(
                enDesarrollo ? 'Dashboar-empresa.html' : '/empresa');

        } catch (error) {
            mostrarToast(error.message || 'No se pudo crear la cuenta.', 'error');
            boton.disabled = false;
            boton.textContent = 'Crear cuenta';
        }
    }

    function alternarContrasena() {

        const campo = $('contrasena');
        const mostrar = campo.type === 'password';

        campo.type = mostrar ? 'text' : 'password';
        $('toggleContrasena').setAttribute('aria-label',
            mostrar ? 'Ocultar contraseña' : 'Mostrar contraseña');
    }

    formulario.addEventListener('submit', registrar);
    $('toggleContrasena').addEventListener('click', alternarContrasena);

    // Quita el error en cuanto la persona corrige algo.
    formulario.addEventListener('input', ocultarToast);
})();
