/* =============================================================
   InvenPlay - Movimiento con intención
   -------------------------------------------------------------
   Capa opcional sobre el CSS. Hace tres cosas y nada más:

   1. Revela los bloques marcados con [data-reveal] al entrar en
      pantalla (una sola vez, con retardo escalonado).
   2. Cuenta hacia arriba las cifras de los indicadores, para que
      los números se lean como datos y no como texto.
   3. Usa GSAP si está cargado (misma animación, más fina); si no,
      deja que el CSS haga el trabajo.

   Todo se apaga con prefers-reduced-motion.
   ============================================================= */
(function () {
    'use strict';

    const reducido = window.matchMedia
        && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    const tieneGsap = typeof window.gsap === 'object' && window.gsap !== null;

    const FORMATO = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 0 });

    document.documentElement.classList.add('is-installed');

    /* ---------------------------------------------------------
       Revelado al hacer scroll
       --------------------------------------------------------- */
    function revelar() {

        const bloques = Array.from(document.querySelectorAll('[data-reveal]'))
            .filter(bloque => !bloque.dataset.revelado);

        if (!bloques.length) return;

        if (reducido || !('IntersectionObserver' in window)) {
            bloques.forEach(bloque => {
                bloque.dataset.revelado = '1';
                bloque.classList.add('is-visible');
            });
            return;
        }

        const observador = new IntersectionObserver((entradas, obs) => {

            entradas.forEach(entrada => {

                if (!entrada.isIntersecting) return;

                const bloque = entrada.target;
                bloque.dataset.revelado = '1';
                obs.unobserve(bloque);

                // Retardo según el orden dentro de su grupo, no global.
                const grupo = bloque.parentElement
                    ? Array.from(bloque.parentElement.children)
                        .filter(hijo => hijo.hasAttribute('data-reveal'))
                    : [bloque];

                const indice = Math.max(0, grupo.indexOf(bloque));
                const retardo = Math.min(indice, 6) * 45;

                if (tieneGsap) {
                    window.gsap.fromTo(bloque,
                        { y: 12, opacity: 0 },
                        {
                            y: 0,
                            opacity: 1,
                            duration: 0.42,
                            delay: retardo / 1000,
                            ease: 'power2.out',
                            overwrite: true,
                            clearProps: 'transform'
                        });
                } else {
                    setTimeout(() => bloque.classList.add('is-visible'), retardo);
                }
            });

        }, { rootMargin: '0px 0px -8% 0px', threshold: 0.08 });

        bloques.forEach(bloque => observador.observe(bloque));
    }

    /* ---------------------------------------------------------
       Cifras que cuentan hacia su valor
       --------------------------------------------------------- */
    const vistos = new WeakSet();

    function animarCifra(elemento) {

        if (reducido || vistos.has(elemento)) return;

        const texto = (elemento.textContent || '').trim();

        // Solo importes y conteos: "$ 50.000", "1.234", "12".
        if (!/^[^\d]*\d[\d.,]*[^\d]*$/.test(texto)) return;

        const cifra = texto.match(/\d[\d.,]*/);

        if (!cifra) return;

        const digitos = Number(cifra[0].replace(/[^\d]/g, ''));

        if (!Number.isFinite(digitos) || digitos === 0 || digitos > 99999999) return;

        const antes = texto.slice(0, cifra.index);
        const despues = texto.slice(cifra.index + cifra[0].length);

        vistos.add(elemento);

        const pintar = valor => {
            elemento.textContent = antes + FORMATO.format(valor) + despues;
        };

        // Con GSAP el conteo usa la misma curva que el resto de la app.
        if (tieneGsap) {
            const estado = { valor: 0 };

            window.gsap.to(estado, {
                valor: digitos,
                duration: 0.7,
                ease: 'power2.out',
                onUpdate: () => pintar(Math.round(estado.valor)),
                onComplete: () => { elemento.textContent = texto; }
            });

            return;
        }

        const duracion = 620;
        const inicio = performance.now();

        function paso(ahora) {
            const avance = Math.min(1, (ahora - inicio) / duracion);
            const curva = 1 - Math.pow(1 - avance, 3);
            const valor = Math.round(digitos * curva);

            pintar(valor);

            if (avance < 1) {
                requestAnimationFrame(paso);
            } else {
                elemento.textContent = texto;
            }
        }

        requestAnimationFrame(paso);
    }

    function animarCifras() {
        document
            .querySelectorAll('.stat-value, [data-countup]')
            .forEach(animarCifra);
    }

    /* ---------------------------------------------------------
       Los paneles repintan sus cifras al cargar datos: se
       observan los cambios para animar solo las nuevas.
       --------------------------------------------------------- */
    function observarCifras() {

        if (!('MutationObserver' in window)) return;

        const observador = new MutationObserver(() => animarCifras());

        observador.observe(document.body, {
            childList: true,
            subtree: true,
            characterData: true
        });
    }

    function iniciar() {
        revelar();
        animarCifras();
        observarCifras();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', iniciar);
    } else {
        iniciar();
    }

    // Para las vistas que se pintan por JS (empresa, administración).
    window.Craft = {
        revelar,
        cifras: animarCifras,
        reducido,
        gsap: tieneGsap
    };
})();
