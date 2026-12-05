/* =============================================================
   InvenPlay - Recuperación de contraseña
   -------------------------------------------------------------
   Paso 1: pide el correo y el servidor envía un código de 6
   dígitos. Paso 2: canjea el código por una contraseña nueva.
   ============================================================= */
(function () {
    'use strict';

    const $ = id => document.getElementById(id);

    const CORREO = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

    const pasoCorreo = $('pasoCorreo');
    const pasoCodigo = $('pasoCodigo');
    const enviarBtn = $('enviarBtn');
    const cambiarBtn = $('cambiarBtn');
    const reenviarBtn = $('reenviarBtn');
    const errorCorreo = $('errorCorreo');
    const errorCodigo = $('errorCodigo');

    let correoActual = '';

    // En producción la página la sirve el backend: se usa /recuperar.
    if (typeof ES_DESARROLLO === 'boolean' && !ES_DESARROLLO) {
        const volver = $('volverLink');
        if (volver) volver.setAttribute('href', '/inicio');
    }

    function error(caja, texto) {
        caja.textContent = texto || '';
        caja.classList.toggle('visible', Boolean(texto));
    }

    function contrasenaValida(valor) {
        return typeof valor === 'string'
            && valor.length >= 8
            && valor.length <= 72
            && /[A-Za-z]/.test(valor)
            && /[0-9]/.test(valor)
            && !/\s/.test(valor);
    }

    async function pedirCodigo(evento) {

        evento.preventDefault();

        const correo = $('correo').value.trim();

        error(errorCorreo, '');

        if (!CORREO.test(correo)) {
            error(errorCorreo, 'Escribe un correo electrónico válido.');
            return;
        }

        enviarBtn.disabled = true;
        enviarBtn.textContent = 'Enviando...';

        try {
            const datos = await Api.json('/api/recuperacion/solicitar', {
                method: 'POST',
                body: { correo }
            });

            correoActual = correo;

            $('correoEnviado').textContent = datos.message
                || 'Si el correo está registrado, te enviamos un código.';
            $('titulo').textContent = 'Revisa tu correo';
            $('subtitulo').textContent =
                'Escribe el código que llegó a tu correo y tu nueva contraseña.';

            pasoCorreo.hidden = true;
            pasoCodigo.hidden = false;
            $('codigo').focus();

        } catch (fallo) {
            error(errorCorreo, fallo.message);
        } finally {
            enviarBtn.disabled = false;
            enviarBtn.textContent = 'Enviar código';
        }
    }

    async function cambiarContrasena(evento) {

        evento.preventDefault();

        const codigo = $('codigo').value.trim();
        const contrasena = $('contrasena').value;
        const confirmar = $('confirmar').value;

        error(errorCodigo, '');

        if (!/^[0-9]{6}$/.test(codigo)) {
            error(errorCodigo, 'El código tiene 6 dígitos.');
            return;
        }

        if (!contrasenaValida(contrasena)) {
            error(errorCodigo,
                'La contraseña debe tener al menos 8 caracteres, con una letra y un número.');
            return;
        }

        if (contrasena !== confirmar) {
            error(errorCodigo, 'Las contraseñas no coinciden.');
            return;
        }

        cambiarBtn.disabled = true;
        cambiarBtn.textContent = 'Guardando...';

        try {
            const datos = await Api.json('/api/recuperacion/verificar', {
                method: 'POST',
                body: { correo: correoActual, codigo, contrasena }
            });

            $('errorCodigo').classList.remove('visible');
            $('errorCodigo').textContent = '';
            $('errorCodigo').classList.add('exito');
            $('errorCodigo').textContent = datos.message
                || 'Contraseña actualizada. Ya puedes iniciar sesión.';
            $('errorCodigo').classList.add('visible');

            pasoCodigo.hidden = true;
            $('titulo').textContent = 'Listo';
            $('subtitulo').textContent = 'Tu contraseña quedó actualizada.';

            const volver = $('volverLink');
            volver.textContent = 'Ir a iniciar sesión';
            volver.focus();

        } catch (fallo) {
            error(errorCodigo, fallo.message);
        } finally {
            cambiarBtn.disabled = false;
            cambiarBtn.textContent = 'Cambiar contraseña';
        }
    }

    async function reenviar(evento) {

        evento.preventDefault();

        if (!correoActual) return;

        reenviarBtn.disabled = true;

        try {
            const datos = await Api.json('/api/recuperacion/solicitar', {
                method: 'POST',
                body: { correo: correoActual }
            });

            error(errorCodigo, '');
            $('correoEnviado').textContent = datos.message
                || 'Te enviamos un código nuevo.';
            $('codigo').value = '';
            $('codigo').focus();

        } catch (fallo) {
            error(errorCodigo, fallo.message);
        } finally {
            reenviarBtn.disabled = false;
        }
    }

    pasoCorreo.addEventListener('submit', pedirCodigo);
    pasoCodigo.addEventListener('submit', cambiarContrasena);
    reenviarBtn.addEventListener('click', reenviar);
})();
