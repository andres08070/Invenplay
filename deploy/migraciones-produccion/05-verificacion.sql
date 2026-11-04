-- ============================================================
-- InvenPlay - 05. Verificación final
-- ============================================================
-- SOLO LECTURA. Comprueba que la base quedó lista para el código
-- actual de inventario por local. Ejecutar después de 01, 02, 03
-- (y 04 si se usa el ajuste de inventario).
--
--   psql -U invenplay -d invenplay -f 05-verificacion.sql
-- ============================================================

\echo '=========================================================='
\echo ' Estructura'
\echo '=========================================================='

WITH checks (orden, revision, cumple) AS (
    SELECT 1, 'usuarios.id_empresa existe',
           EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = 'usuarios'
                      AND column_name = 'id_empresa')
    UNION ALL
    SELECT 2, 'usuarios.nit admite NULL',
           EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = 'usuarios'
                      AND column_name = 'nit' AND is_nullable = 'YES')
    UNION ALL
    SELECT 3, 'fk usuarios.id_empresa',
           EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conname = 'usuarios_id_empresa_fkey'
                      AND conrelid = 'public.usuarios'::regclass)
    UNION ALL
    SELECT 4, 'inventario.id_empleado existe',
           EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = 'inventario'
                      AND column_name = 'id_empleado')
    UNION ALL
    SELECT 5, 'restricción uq_codigo_local',
           EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conname = 'uq_codigo_local'
                      AND conrelid = 'public.inventario'::regclass)
    UNION ALL
    SELECT 6, 'índice uq_barras_local',
           EXISTS (SELECT 1 FROM pg_indexes
                    WHERE schemaname = 'public' AND tablename = 'inventario'
                      AND indexname = 'uq_barras_local')
    UNION ALL
    SELECT 7, 'fk inventario.id_empleado',
           EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conname = 'fk_inventario_empleado'
                      AND conrelid = 'public.inventario'::regclass)
    UNION ALL
    SELECT 8, 'índice idx_inventario_empleado',
           EXISTS (SELECT 1 FROM pg_indexes
                    WHERE schemaname = 'public' AND tablename = 'inventario'
                      AND indexname = 'idx_inventario_empleado')
    UNION ALL
    SELECT 9, 'tabla movimientos_inventario',
           to_regclass('public.movimientos_inventario') IS NOT NULL
    UNION ALL
    SELECT 10, 'secuencia inventario_sku_seq',
           to_regclass('public.inventario_sku_seq') IS NOT NULL
    UNION ALL
    SELECT 11, 'tabla productos_barcode_cache',
           to_regclass('public.productos_barcode_cache') IS NOT NULL
    UNION ALL
    SELECT 12, 'venta_detalle.costo_unitario',
           EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = 'venta_detalle'
                      AND column_name = 'costo_unitario')
)
SELECT CASE WHEN cumple THEN 'OK' ELSE 'FALTA' END AS resultado,
       revision
FROM checks
ORDER BY orden;

-- Unicidades que quedaron en inventario. No debe aparecer ninguna
-- con solo (id_usuario, codigo) ni (id_usuario, codigo_barras).
SELECT ic.relname AS indice,
       (SELECT string_agg(a.attname, ', ' ORDER BY a.attname)
          FROM unnest(string_to_array(i.indkey::text, ' ')::int2[]) AS k(attnum)
          JOIN pg_attribute a ON a.attrelid = i.indrelid AND a.attnum = k.attnum) AS columnas
FROM pg_index i
JOIN pg_class ic ON ic.oid = i.indexrelid
WHERE i.indrelid = 'public.inventario'::regclass
  AND i.indisunique
ORDER BY ic.relname;

\echo '=========================================================='
\echo ' Datos'
\echo '=========================================================='

SELECT count(*) FILTER (WHERE id_empleado IS NULL) AS productos_sin_local,
       count(*) FILTER (WHERE id_empleado IS NOT NULL) AS productos_con_local,
       count(*) AS productos_totales
FROM public.inventario;

-- Productos cuyo local no existe o es de otra empresa: debe dar 0 filas.
SELECT i.id_producto, i.id_usuario AS id_empresa, i.id_empleado,
       l.id_empresa AS id_empresa_del_local
FROM public.inventario i
LEFT JOIN public.usuarios l ON l.id_usuario = i.id_empleado
WHERE i.id_empleado IS NOT NULL
  AND (l.id_usuario IS NULL OR l.id_empresa IS DISTINCT FROM i.id_usuario);

-- Locales sin empresa: no pueden iniciar sesión.
SELECT count(*) AS locales_sin_empresa
FROM public.usuarios u
WHERE u.id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Empleado')
  AND u.id_empresa IS NULL;

-- Resumen por empresa: productos visibles / invisibles.
SELECT e.id_usuario AS id_empresa,
       e.nombre_empresa,
       count(i.id_producto) FILTER (WHERE i.id_empleado IS NOT NULL) AS visibles,
       count(i.id_producto) FILTER (WHERE i.id_empleado IS NULL)     AS invisibles
FROM public.usuarios e
LEFT JOIN public.inventario i ON i.id_usuario = e.id_usuario
WHERE e.id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Empresa')
GROUP BY e.id_usuario, e.nombre_empresa
ORDER BY e.id_usuario;

\echo '=========================================================='
\echo ' Fin de la verificación (no se modificó nada)'
\echo '=========================================================='
