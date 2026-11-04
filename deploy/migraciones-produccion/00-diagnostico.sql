-- ============================================================
-- InvenPlay - Diagnóstico de la estructura de la base de datos
-- ============================================================
-- SOLO LECTURA. No modifica nada. Ejecutar en producción con:
--
--   psql -U invenplay -d invenplay -f 00-diagnostico.sql
--
-- Sirve para confirmar qué le falta a la base antes de aplicar
-- cualquier migración. Todas las consultas son SELECT.
-- ============================================================

\echo '=========================================================='
\echo ' 1. Columnas que el código actual necesita'
\echo '=========================================================='

SELECT c.tabla,
       c.columna,
       CASE WHEN col.column_name IS NULL THEN 'FALTA' ELSE 'OK' END AS estado,
       c.detalle
FROM (VALUES
        ('usuarios',   'id_empresa',             'empresa a la que pertenece un local'),
        ('inventario', 'id_empleado',            'local dueño del producto'),
        ('inventario', 'codigo_barras',          'búsqueda por código de barras'),
        ('venta_detalle', 'costo_unitario',      'ganancia neta de la venta'),
        ('venta_detalle', 'categoria',           'categoría histórica de la venta'),
        ('auditoria',  'id_usuario_resp',        'contador de movimientos por local')
     ) AS c(tabla, columna, detalle)
LEFT JOIN information_schema.columns col
       ON col.table_schema = 'public'
      AND col.table_name   = c.tabla
      AND col.column_name  = c.columna
ORDER BY c.tabla, c.columna;

-- El NIT debe admitir NULL para las cuentas de local (empleado).
SELECT 'usuarios.nit' AS columna,
       CASE WHEN is_nullable = 'YES' THEN 'OK (admite NULL)'
            ELSE 'FALTA: sigue siendo NOT NULL' END AS estado
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'usuarios' AND column_name = 'nit';

-- Longitud del SKU: el código actual genera NIT-XXXXXXXXXXXXXX (hasta 60).
SELECT 'inventario.codigo' AS columna,
       character_maximum_length AS longitud_actual,
       CASE WHEN character_maximum_length >= 60 THEN 'OK' ELSE 'FALTA: menor a 60' END AS estado
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'inventario' AND column_name = 'codigo';


\echo '=========================================================='
\echo ' 2. Tablas, secuencias y funciones'
\echo '=========================================================='

SELECT o.tipo, o.objeto,
       CASE WHEN o.oid IS NULL THEN 'FALTA' ELSE 'OK' END AS estado
FROM (VALUES
        ('tabla',     'movimientos_inventario', to_regclass('public.movimientos_inventario')::oid),
        ('tabla',     'productos_barcode_cache', to_regclass('public.productos_barcode_cache')::oid),
        ('tabla',     'categorias',              to_regclass('public.categorias')::oid),
        ('tabla',     'unidades_medida',         to_regclass('public.unidades_medida')::oid),
        ('tabla',     'ventas',                  to_regclass('public.ventas')::oid),
        ('tabla',     'venta_detalle',           to_regclass('public.venta_detalle')::oid),
        ('tabla',     'auditoria',               to_regclass('public.auditoria')::oid),
        ('secuencia', 'inventario_sku_seq',      to_regclass('public.inventario_sku_seq')::oid),
        ('función',   'fn_auditoria()',          (SELECT p.oid FROM pg_proc p
                                                    JOIN pg_namespace n ON n.oid = p.pronamespace
                                                   WHERE n.nspname = 'public' AND p.proname = 'fn_auditoria') )
     ) AS o(tipo, objeto, oid)
ORDER BY o.tipo, o.objeto;


\echo '=========================================================='
\echo ' 3. Restricciones e índices del inventario'
\echo '=========================================================='

SELECT 'uq_codigo_local' AS objeto,
       CASE WHEN EXISTS (SELECT 1 FROM pg_constraint
                          WHERE conname = 'uq_codigo_local'
                            AND conrelid = 'public.inventario'::regclass)
            THEN 'OK' ELSE 'FALTA' END AS estado
UNION ALL
SELECT 'uq_barras_local',
       CASE WHEN EXISTS (SELECT 1 FROM pg_indexes
                          WHERE schemaname = 'public' AND tablename = 'inventario'
                            AND indexname = 'uq_barras_local')
            THEN 'OK' ELSE 'FALTA' END
UNION ALL
SELECT 'fk_inventario_empleado',
       CASE WHEN EXISTS (SELECT 1 FROM pg_constraint
                          WHERE conname = 'fk_inventario_empleado'
                            AND conrelid = 'public.inventario'::regclass)
            THEN 'OK' ELSE 'FALTA' END
UNION ALL
SELECT 'idx_inventario_empleado',
       CASE WHEN EXISTS (SELECT 1 FROM pg_indexes
                          WHERE schemaname = 'public' AND tablename = 'inventario'
                            AND indexname = 'idx_inventario_empleado')
            THEN 'OK' ELSE 'FALTA' END
UNION ALL
SELECT 'usuarios_id_empresa_fkey',
       CASE WHEN EXISTS (SELECT 1 FROM pg_constraint
                          WHERE conname = 'usuarios_id_empresa_fkey'
                            AND conrelid = 'public.usuarios'::regclass)
            THEN 'OK' ELSE 'FALTA' END
UNION ALL
SELECT 'usuarios_id_empresa_no_self',
       CASE WHEN EXISTS (SELECT 1 FROM pg_constraint
                          WHERE conname = 'usuarios_id_empresa_no_self'
                            AND conrelid = 'public.usuarios'::regclass)
            THEN 'OK' ELSE 'FALTA' END
UNION ALL
SELECT 'usuarios_id_empresa_idx',
       CASE WHEN EXISTS (SELECT 1 FROM pg_indexes
                          WHERE schemaname = 'public' AND tablename = 'usuarios'
                            AND indexname = 'usuarios_id_empresa_idx')
            THEN 'OK' ELSE 'FALTA' END;

-- Índices del inventario con sus columnas (indisunique = t son los
-- únicos). Aquí se ve si sigue existiendo la unicidad antigua por
-- empresa (id_usuario, codigo) o (id_usuario, codigo_barras): si
-- aparece alguna, el cambio a "por local" no se completó.
SELECT ic.relname AS indice,
       i.indisunique AS es_unico,
       CASE WHEN i.indpred IS NOT NULL THEN 'parcial' ELSE 'completo' END AS alcance,
       (SELECT string_agg(a.attname, ', ' ORDER BY a.attname)
          FROM unnest(string_to_array(i.indkey::text, ' ')::int2[]) AS k(attnum)
          JOIN pg_attribute a
            ON a.attrelid = i.indrelid
           AND a.attnum   = k.attnum) AS columnas,
       COALESCE(c.conname, '') AS restriccion
FROM pg_index i
JOIN pg_class ic ON ic.oid = i.indexrelid
LEFT JOIN pg_constraint c
       ON c.conindid = i.indexrelid
      AND c.contype IN ('u', 'p')
WHERE i.indrelid = 'public.inventario'::regclass
ORDER BY ic.relname;


\echo '=========================================================='
\echo ' 4. Datos: productos sin local y locales por empresa'
\echo '=========================================================='

SELECT EXISTS (SELECT 1 FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'usuarios'
                  AND column_name = 'id_empresa') AS tiene_empresa,
       EXISTS (SELECT 1 FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'inventario'
                  AND column_name = 'id_empleado') AS tiene_empleado
\gset

\if :tiene_empleado

SELECT count(*)                                          AS productos_totales,
       count(*) FILTER (WHERE id_empleado IS NULL)        AS sin_local,
       count(*) FILTER (WHERE id_empleado IS NOT NULL)    AS con_local
FROM public.inventario;

-- Productos de la empresa que no tienen local asignado (no se ven
-- en ningún panel con el código actual).
SELECT u.id_usuario,
       u.nombre_empresa,
       u.correo,
       count(i.id_producto) AS productos_sin_local
FROM public.inventario i
JOIN public.usuarios u ON u.id_usuario = i.id_usuario
WHERE i.id_empleado IS NULL
GROUP BY u.id_usuario, u.nombre_empresa, u.correo
ORDER BY productos_sin_local DESC;

-- Posibles duplicados lógicos: el código se compara sin distinguir
-- mayúsculas en la aplicación, pero la restricción de la base sí las
-- distingue. Si hay filas aquí, algunas consultas fallarán.
SELECT id_usuario, id_empleado, lower(codigo) AS codigo_normalizado,
       count(*) AS repeticiones,
       string_agg(id_producto::text, ', ' ORDER BY id_producto) AS productos
FROM public.inventario
GROUP BY id_usuario, id_empleado, lower(codigo)
HAVING count(*) > 1
ORDER BY repeticiones DESC;

\else

\echo 'inventario.id_empleado no existe: todavía no hay productos por local.'
\echo 'La sección de datos por local se completa después de 02 y 03.'

\endif

\if :tiene_empresa

-- Locales (empleados) por empresa y productos que ya tienen asignados.
SELECT e.id_usuario AS id_empresa,
       e.nombre_empresa,
       count(DISTINCT l.id_usuario) AS locales,
       count(DISTINCT i.id_producto) AS productos_con_local
FROM public.usuarios e
LEFT JOIN public.usuarios l
       ON l.id_empresa = e.id_usuario
LEFT JOIN public.inventario i
       ON i.id_usuario = e.id_usuario
      AND i.id_empleado = l.id_usuario
WHERE e.id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Empresa')
GROUP BY e.id_usuario, e.nombre_empresa
ORDER BY e.id_usuario;

-- Empleados sin empresa: no pueden iniciar sesión ni recibir productos.
SELECT count(*) AS empleados_sin_empresa
FROM public.usuarios u
WHERE u.id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Empleado')
  AND u.id_empresa IS NULL;

-- Integridad: un producto cuyo local no existe o pertenece a otra empresa.
SELECT i.id_producto,
       i.id_usuario AS id_empresa_producto,
       i.id_empleado,
       l.id_empresa AS id_empresa_del_local
FROM public.inventario i
LEFT JOIN public.usuarios l ON l.id_usuario = i.id_empleado
WHERE i.id_empleado IS NOT NULL
  AND (l.id_usuario IS NULL OR l.id_empresa IS DISTINCT FROM i.id_usuario);

\else

\echo 'usuarios.id_empresa no existe: los locales todavía no están ligados a una empresa.'

\endif


\echo '=========================================================='
\echo ' 5. Ventas históricas que quedaron fuera de los paneles'
\echo '=========================================================='
-- La empresa solo ve las ventas de sus locales actuales. Las ventas
-- antiguas registradas a nombre de la cuenta de empresa no aparecen.
SELECT u.id_usuario,
       u.nombre_empresa,
       count(v.id_venta) AS ventas_de_la_cuenta_empresa,
       min(v.fecha)      AS primera,
       max(v.fecha)      AS ultima
FROM public.ventas v
JOIN public.usuarios u ON u.id_usuario = v.id_usuario
WHERE u.id_rol = (SELECT id_rol FROM public.roles WHERE nombre = 'Empresa')
GROUP BY u.id_usuario, u.nombre_empresa
ORDER BY ventas_de_la_cuenta_empresa DESC;

\echo '=========================================================='
\echo ' Fin del diagnóstico (no se modificó nada)'
\echo '=========================================================='
