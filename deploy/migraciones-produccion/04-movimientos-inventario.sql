-- ============================================================
-- InvenPlay - 04. Movimientos de inventario
-- ============================================================
-- Crea la tabla donde se guarda el motivo de cada ajuste (restar
-- unidades o eliminar un producto). Sin esta tabla, el botón de
-- ajuste del inventario falla con un error de SQL.
--
-- No borra nada. Es idempotente. Si la tabla ya existe, solo agrega
-- las columnas que falten (nunca elimina ni cambia tipos).
--
--   psql -U invenplay -d invenplay -f 04-movimientos-inventario.sql
-- ============================================================

BEGIN;

CREATE TABLE IF NOT EXISTS public.movimientos_inventario (
    id_movimiento    serial PRIMARY KEY,
    id_producto      integer,
    producto_codigo  varchar(60),
    producto_nombre  varchar(120),
    id_usuario       integer NOT NULL,
    id_empleado      integer NOT NULL,
    tipo             varchar(20) NOT NULL,
    cantidad         numeric(12,2) NOT NULL DEFAULT 0,
    motivo           varchar(300) NOT NULL,
    fecha            timestamp with time zone NOT NULL DEFAULT now()
);

-- Refuerzo por si la tabla existía incompleta.
ALTER TABLE public.movimientos_inventario
    ADD COLUMN IF NOT EXISTS id_producto     integer,
    ADD COLUMN IF NOT EXISTS producto_codigo varchar(60),
    ADD COLUMN IF NOT EXISTS producto_nombre varchar(120),
    ADD COLUMN IF NOT EXISTS id_usuario      integer,
    ADD COLUMN IF NOT EXISTS id_empleado     integer,
    ADD COLUMN IF NOT EXISTS tipo            varchar(20),
    ADD COLUMN IF NOT EXISTS cantidad        numeric(12,2),
    ADD COLUMN IF NOT EXISTS motivo          varchar(300),
    ADD COLUMN IF NOT EXISTS fecha           timestamp with time zone;

-- Índice que usan las consultas por local y fecha.
CREATE INDEX IF NOT EXISTS idx_mov_inventario_empleado
    ON public.movimientos_inventario (id_empleado, fecha DESC);

COMMENT ON TABLE public.movimientos_inventario IS
    'Ajustes de inventario (restar/eliminar) con el motivo indicado por el local.';

COMMIT;

-- ============================================================
-- Verificación rápida
-- ============================================================
SELECT column_name, data_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'movimientos_inventario'
ORDER BY ordinal_position;

SELECT count(*) AS movimientos_registrados
FROM public.movimientos_inventario;
