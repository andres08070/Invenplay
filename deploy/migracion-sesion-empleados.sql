-- ============================================================
-- InvenPlay - Migración de sesión y empleados
-- ============================================================
-- Ejecutar UNA vez sobre la base de datos de producción, con
-- respaldo previo:
--
--   pg_dump -Fc invenplay > invenplay-antes-migracion.dump
--   psql -U invenplay -d invenplay -f deploy/migracion-sesion-empleados.sql
--
-- Impacto:
--   1. Agrega usuarios.id_empresa (nullable). Las cuentas existentes
--      quedan con NULL y siguen funcionando igual.
--   2. Permite nit NULL para las cuentas de empleado. La restricción
--      UNIQUE(nit) se mantiene y PostgreSQL admite varios NULL.
--   3. Agrega la FK usuarios.id_empresa -> usuarios.id_usuario y un
--      índice para las consultas por empresa.
--   4. No borra ni modifica datos existentes.
--
-- IMPORTANTE: los empleados que ya existan en producción quedarán sin
-- empresa (id_empresa NULL) y no podrán iniciar sesión hasta que un
-- administrador los asocie desde el panel. Revisa antes:
--
--   SELECT id_usuario, correo, nombre_empresa
--   FROM usuarios
--   WHERE id_rol = (SELECT id_rol FROM roles WHERE nombre = 'Empleado');
-- ============================================================

BEGIN;

-- 1. Columna de empresa del empleado.
ALTER TABLE public.usuarios
    ADD COLUMN IF NOT EXISTS id_empresa integer;

-- 2. El NIT deja de ser obligatorio para los empleados.
ALTER TABLE public.usuarios
    ALTER COLUMN nit DROP NOT NULL;

-- 3. Un usuario no puede ser su propia empresa.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'usuarios_id_empresa_no_self'
          AND conrelid = 'public.usuarios'::regclass
    ) THEN
        ALTER TABLE public.usuarios
            ADD CONSTRAINT usuarios_id_empresa_no_self
            CHECK (id_empresa IS NULL OR id_empresa <> id_usuario);
    END IF;
END
$$;

-- 4. Integridad referencial. RESTRICT evita borrar una empresa con
--    empleados asociados; la aplicación ya lo valida, pero la base de
--    datos también debe protegerlo.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'usuarios_id_empresa_fkey'
          AND conrelid = 'public.usuarios'::regclass
    ) THEN
        ALTER TABLE public.usuarios
            ADD CONSTRAINT usuarios_id_empresa_fkey
            FOREIGN KEY (id_empresa)
            REFERENCES public.usuarios(id_usuario)
            ON DELETE RESTRICT;
    END IF;
END
$$;

-- 5. Índice para listar/validar empleados por empresa.
CREATE INDEX IF NOT EXISTS usuarios_id_empresa_idx
    ON public.usuarios (id_empresa);

COMMIT;

-- ============================================================
-- Verificación posterior
-- ============================================================
-- \d+ public.usuarios
-- SELECT conname, pg_get_constraintdef(oid)
-- FROM pg_constraint
-- WHERE conrelid = 'public.usuarios'::regclass
-- ORDER BY conname;
--
-- Empleados sin empresa (deben asociarse desde el panel):
-- SELECT id_usuario, correo, nombre_empresa
-- FROM usuarios
-- WHERE id_rol = (SELECT id_rol FROM roles WHERE nombre = 'Empleado')
--   AND id_empresa IS NULL;
