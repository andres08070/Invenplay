-- ============================================================
-- InvenPlay - 03b. Asignar TODOS los productos sin local al local más antiguo
-- ============================================================
-- OPCIONAL. Úsalo solo si aceptas esta regla de negocio:
--
--   "Si una empresa tiene varios locales y sus productos antiguos no
--    tienen local, se asignan al local más antiguo (menor id_usuario)."
--
-- Es la misma regla que traía deploy/migracion-inventario-locales.sql.
-- Tiene un costo: el inventario histórico aparece cargado a un solo
-- local. Si la empresa tiene varios locales, lo correcto es repartir
-- los productos a mano; este script deja el respaldo para poder
-- revertir la asignación.
--
-- No borra nada. Solo toca filas con id_empleado NULL.
--
--   psql -U invenplay -d invenplay -f 03b-inventario-local-asignar-todos.sql
-- ============================================================

BEGIN;

CREATE TABLE IF NOT EXISTS public.inventario_asignacion_respaldo (
    id_producto      integer PRIMARY KEY,
    id_usuario       integer NOT NULL,
    id_empleado_anterior integer,
    id_empleado_nuevo    integer NOT NULL,
    fecha            timestamp with time zone NOT NULL DEFAULT now()
);

DO $$
DECLARE
    asignados bigint;
BEGIN
    WITH primero AS (
        SELECT DISTINCT ON (u.id_empresa)
               u.id_empresa,
               u.id_usuario AS id_local
        FROM public.usuarios u
        JOIN public.roles r ON r.id_rol = u.id_rol
        WHERE r.nombre = 'Empleado'
          AND u.id_empresa IS NOT NULL
        ORDER BY u.id_empresa, u.id_usuario
    ),
    objetivo AS (
        SELECT i.id_producto,
               i.id_usuario,
               i.id_empleado AS id_empleado_anterior,
               primero.id_local AS id_empleado_nuevo
        FROM public.inventario i
        JOIN primero ON primero.id_empresa = i.id_usuario
        WHERE i.id_empleado IS NULL
    ),
    respaldo AS (
        INSERT INTO public.inventario_asignacion_respaldo
            (id_producto, id_usuario, id_empleado_anterior, id_empleado_nuevo)
        SELECT o.id_producto, o.id_usuario, o.id_empleado_anterior, o.id_empleado_nuevo
        FROM objetivo o
        ON CONFLICT (id_producto) DO NOTHING
        RETURNING id_producto
    )
    UPDATE public.inventario i
    SET id_empleado = o.id_empleado_nuevo
    FROM objetivo o
    WHERE i.id_producto = o.id_producto
      AND i.id_empleado IS NULL;

    GET DIAGNOSTICS asignados = ROW_COUNT;
    RAISE NOTICE 'Productos asignados al local más antiguo de su empresa: %', asignados;
END
$$;

COMMIT;

-- Estado final: no debería quedar ningún producto sin local, salvo
-- empresas que todavía no tienen ningún local creado.
SELECT count(*) FILTER (WHERE id_empleado IS NULL) AS productos_sin_local,
       count(*)                                    AS productos_totales
FROM public.inventario;

SELECT u.id_usuario, u.nombre_empresa, count(i.id_producto) AS productos_sin_local
FROM public.inventario i
JOIN public.usuarios u ON u.id_usuario = i.id_usuario
WHERE i.id_empleado IS NULL
GROUP BY u.id_usuario, u.nombre_empresa;
