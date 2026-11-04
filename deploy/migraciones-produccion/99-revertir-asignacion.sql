-- ============================================================
-- InvenPlay - 99. Revertir la asignación de productos a locales
-- ============================================================
-- Deshace únicamente la asignación hecha por 03 o 03b, usando la
-- tabla de respaldo inventario_asignacion_respaldo. Solo revierte
-- los productos que todavía conservan el local asignado; si un
-- producto ya cambió de local o se eliminó, no se toca.
--
-- No borra productos. No borra el respaldo (así se puede volver a
-- aplicar 03/03b si hace falta).
--
--   psql -U invenplay -d invenplay -f 99-revertir-asignacion.sql
-- ============================================================

BEGIN;

DO $$
DECLARE
    revertidos bigint;
BEGIN
    UPDATE public.inventario i
    SET id_empleado = r.id_empleado_anterior
    FROM public.inventario_asignacion_respaldo r
    WHERE i.id_producto = r.id_producto
      AND i.id_empleado = r.id_empleado_nuevo;

    GET DIAGNOSTICS revertidos = ROW_COUNT;
    RAISE NOTICE 'Productos revertidos a su estado anterior: %', revertidos;
END
$$;

COMMIT;

SELECT count(*) AS productos_sin_local
FROM public.inventario
WHERE id_empleado IS NULL;
