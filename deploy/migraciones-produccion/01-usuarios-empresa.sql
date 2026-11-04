-- ============================================================
-- InvenPlay - 01. Empresa de cada cuenta (usuarios.id_empresa)
-- ============================================================
-- Qué hace:
--   1. Agrega usuarios.id_empresa (NULL = cuenta sin empresa).
--   2. Permite NIT NULL en las cuentas de local (empleado).
--   3. Agrega la restricción de que nadie sea su propia empresa.
--   4. Agrega la llave foránea hacia usuarios y su índice.
--
-- No borra columnas ni registros. Es idempotente: se puede volver a
-- ejecutar sin efecto.
--
-- Ejecutar ANTES de 02 y 03:
--   psql -U invenplay -d invenplay -f 01-usuarios-empresa.sql
-- ============================================================

BEGIN;

-- 1. Columna de empresa del local.
ALTER TABLE public.usuarios
    ADD COLUMN IF NOT EXISTS id_empresa integer;

-- 2. El NIT deja de ser obligatorio para los locales.
ALTER TABLE public.usuarios
    ALTER COLUMN nit DROP NOT NULL;

-- 3. Verificación previa: ningún id_empresa puede apuntar a un usuario
--    inexistente ni a la misma fila.
DO $$
DECLARE
    huerfanos bigint;
    ciclos    bigint;
BEGIN
    SELECT count(*) INTO huerfanos
    FROM public.usuarios u
    WHERE u.id_empresa IS NOT NULL
      AND NOT EXISTS (SELECT 1 FROM public.usuarios e
                       WHERE e.id_usuario = u.id_empresa);

    IF huerfanos > 0 THEN
        RAISE EXCEPTION
            'Hay % usuarios con id_empresa que no existe. Corrígelos antes de continuar.',
            huerfanos;
    END IF;

    SELECT count(*) INTO ciclos
    FROM public.usuarios u
    WHERE u.id_empresa = u.id_usuario;

    IF ciclos > 0 THEN
        RAISE EXCEPTION
            'Hay % usuarios que se apuntan a sí mismos en id_empresa. Corrígelos antes de continuar.',
            ciclos;
    END IF;
END
$$;

-- 4. Un usuario no puede ser su propia empresa.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conname = 'usuarios_id_empresa_no_self'
                      AND conrelid = 'public.usuarios'::regclass) THEN
        ALTER TABLE public.usuarios
            ADD CONSTRAINT usuarios_id_empresa_no_self
            CHECK (id_empresa IS NULL OR id_empresa <> id_usuario);
    END IF;
END
$$;

-- 5. Integridad referencial. RESTRICT evita borrar una empresa que
--    todavía tiene locales asociados.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conname = 'usuarios_id_empresa_fkey'
                      AND conrelid = 'public.usuarios'::regclass) THEN
        ALTER TABLE public.usuarios
            ADD CONSTRAINT usuarios_id_empresa_fkey
            FOREIGN KEY (id_empresa)
            REFERENCES public.usuarios (id_usuario)
            ON DELETE RESTRICT;
    END IF;
END
$$;

-- 6. Índice para listar/validar locales por empresa.
CREATE INDEX IF NOT EXISTS usuarios_id_empresa_idx
    ON public.usuarios (id_empresa);

COMMIT;

-- ============================================================
-- Verificación rápida
-- ============================================================
SELECT column_name, is_nullable, data_type
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'usuarios'
  AND column_name IN ('id_empresa', 'nit');

SELECT conname, pg_get_constraintdef(oid) AS definicion
FROM pg_constraint
WHERE conrelid = 'public.usuarios'::regclass
  AND conname IN ('usuarios_id_empresa_fkey', 'usuarios_id_empresa_no_self')
ORDER BY conname;

-- Locales que quedan sin empresa (hay que asociarlos desde el panel
-- de administración antes de que puedan iniciar sesión y operar).
SELECT id_usuario, correo, nombre_empresa
FROM public.usuarios
WHERE id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Empleado')
  AND id_empresa IS NULL
ORDER BY id_usuario;
