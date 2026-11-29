-- ============================================================
-- InvenPlay - Jerarquia Empresa -> Empleado -> Vendedor
-- ------------------------------------------------------------
-- 1) El vendedor depende de un empleado (local) concreto:
--    usuarios.id_empleado.
-- 2) La venta guarda quien la registro (empleado o vendedor):
--    ventas.id_vendedor. ventas.id_empleado sigue siendo el local
--    dueno del inventario, para que las ventas de los vendedores
--    cuenten en el local del empleado al que pertenecen.
--
-- Es idempotente. No borra registros.
--
--   psql -U invenplay -d invenplay -f 08-jerarquia-vendedor.sql
-- ============================================================

BEGIN;

-- ------------------------------------------------------------
-- 1. Vendedor asociado a un empleado
-- ------------------------------------------------------------
ALTER TABLE public.usuarios
    ADD COLUMN IF NOT EXISTS id_empleado integer;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'usuarios_id_empleado_fkey'
          AND conrelid = 'public.usuarios'::regclass
    ) THEN
        ALTER TABLE public.usuarios
            ADD CONSTRAINT usuarios_id_empleado_fkey
            FOREIGN KEY (id_empleado) REFERENCES public.usuarios(id_usuario)
            ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'usuarios_no_autoempleado_check'
          AND conrelid = 'public.usuarios'::regclass
    ) THEN
        ALTER TABLE public.usuarios
            ADD CONSTRAINT usuarios_no_autoempleado_check
            CHECK (id_empleado IS NULL OR id_empleado <> id_usuario);
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_usuarios_empleado
    ON public.usuarios USING btree (id_empleado);

-- ------------------------------------------------------------
-- 2. Venta registrada por una cuenta concreta
-- ------------------------------------------------------------
ALTER TABLE public.ventas
    ADD COLUMN IF NOT EXISTS id_vendedor integer;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'ventas_id_vendedor_fkey'
          AND conrelid = 'public.ventas'::regclass
    ) THEN
        ALTER TABLE public.ventas
            ADD CONSTRAINT ventas_id_vendedor_fkey
            FOREIGN KEY (id_vendedor) REFERENCES public.usuarios(id_usuario)
            ON DELETE SET NULL;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_ventas_vendedor_fecha
    ON public.ventas USING btree (id_vendedor, fecha DESC);

-- ------------------------------------------------------------
-- 3. Vendedores existentes: asignarles el empleado mas antiguo de
--    su empresa si aun no dependen de ninguno.
-- ------------------------------------------------------------
UPDATE public.usuarios v
SET id_empleado = (
        SELECT e.id_usuario
        FROM public.usuarios e
        JOIN public.roles r ON r.id_rol = e.id_rol
        WHERE r.nombre = 'Empleado'
          AND e.id_empresa = v.id_empresa
          AND e.id_usuario <> v.id_usuario
          AND e.id_estado = (SELECT id_estado FROM public.estados WHERE nombre = 'Activo')
        ORDER BY e.id_usuario
        LIMIT 1
    )
WHERE v.id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Vendedor')
  AND v.id_empleado IS NULL;

-- ------------------------------------------------------------
-- 4. Ventas hechas con el modelo anterior (id_empleado = vendedor):
--    mover el local al empleado del que ahora depende el vendedor.
-- ------------------------------------------------------------
UPDATE public.ventas ve
SET id_empleado = u.id_empleado,
    id_vendedor = u.id_usuario
FROM public.usuarios u
JOIN public.roles r ON r.id_rol = u.id_rol
WHERE ve.id_empleado = u.id_usuario
  AND r.nombre = 'Vendedor'
  AND u.id_empleado IS NOT NULL
  AND u.id_empleado <> ve.id_empleado;

-- ------------------------------------------------------------
-- 5. Completar id_vendedor en las ventas historicas que si tienen
--    local identificado.
-- ------------------------------------------------------------
UPDATE public.ventas
SET id_vendedor = id_empleado
WHERE id_vendedor IS NULL
  AND id_empleado IS NOT NULL;

COMMIT;

-- Verificacion -------------------------------------------------
SELECT u.id_usuario, u.correo, r.nombre AS rol,
       u.id_empresa, u.id_empleado, j.nombre_empresa AS empleado
FROM public.usuarios u
JOIN public.roles r ON r.id_rol = u.id_rol
LEFT JOIN public.usuarios j ON j.id_usuario = u.id_empleado
ORDER BY u.id_usuario;

-- Vendedores sin empleado (deben corregirse desde el panel).
SELECT u.id_usuario, u.correo, u.id_empresa
FROM public.usuarios u
WHERE u.id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Vendedor')
  AND u.id_empleado IS NULL;
