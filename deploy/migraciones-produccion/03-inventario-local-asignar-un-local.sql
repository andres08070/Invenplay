-- ============================================================
-- InvenPlay - 03. Asignar los productos antiguos a su local (caso seguro)
-- ============================================================
-- Los productos creados antes del cambio tienen id_empleado NULL y el
-- código actual solo los muestra cuando tienen local. Este script los
-- asigna SOLO cuando la empresa tiene un único local, que es el caso en
-- el que la asignación no es ambigua.
--
-- No borra nada. Es idempotente: solo toca filas con id_empleado NULL.
-- Antes de actualizar guarda el estado original en la tabla auxiliar
-- inventario_asignacion_respaldo, para poder revertir la asignación.
--
-- Ejecutar después de 01 y 02:
--   psql -U invenplay -d invenplay -f 03-inventario-local-asignar-un-local.sql
--
-- Para las empresas con varios locales, este script NO decide: revisa
-- el informe final y usa 03b o asígnalos a mano.
-- ============================================================

\echo '=========================================================='
\echo ' ANTES: productos sin local por empresa'
\echo '=========================================================='

SELECT u.id_usuario,
       u.nombre_empresa,
       count(i.id_producto)                     AS productos_sin_local,
       (SELECT count(*) FROM public.usuarios l
         WHERE l.id_empresa = u.id_usuario
           AND l.id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Empleado')) AS locales
FROM public.inventario i
JOIN public.usuarios u ON u.id_usuario = i.id_usuario
WHERE i.id_empleado IS NULL
GROUP BY u.id_usuario, u.nombre_empresa
ORDER BY u.id_usuario;

BEGIN;

-- Tabla auxiliar de respaldo. No la usa la aplicación; sirve para
-- revertir la asignación si algo no cuadra (ver 99-revertir).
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
    WITH unico AS (
        SELECT u.id_empresa,
               min(u.id_usuario) AS id_local
        FROM public.usuarios u
        JOIN public.roles r ON r.id_rol = u.id_rol
        WHERE r.nombre = 'Empleado'
          AND u.id_empresa IS NOT NULL
        GROUP BY u.id_empresa
        HAVING count(*) = 1
    ),
    objetivo AS (
        SELECT i.id_producto,
               i.id_usuario,
               i.id_empleado AS id_empleado_anterior,
               unico.id_local AS id_empleado_nuevo
        FROM public.inventario i
        JOIN unico ON unico.id_empresa = i.id_usuario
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
    RAISE NOTICE 'Productos asignados a su único local: %', asignados;
END
$$;

COMMIT;

\echo '=========================================================='
\echo ' DESPUÉS: productos que siguen sin local'
\echo '=========================================================='

SELECT u.id_usuario,
       u.nombre_empresa,
       count(i.id_producto) AS productos_sin_local,
       (SELECT count(*) FROM public.usuarios l
         WHERE l.id_empresa = u.id_usuario
           AND l.id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Empleado')) AS locales
FROM public.inventario i
JOIN public.usuarios u ON u.id_usuario = i.id_usuario
WHERE i.id_empleado IS NULL
GROUP BY u.id_usuario, u.nombre_empresa
ORDER BY u.id_usuario;

-- Si esta consulta devuelve filas, esos productos todavía no se ven en
-- ningún panel. Son empresas con varios locales (o sin locales):
-- hay que decidir a qué local pertenece cada producto.
