-- ============================================================
-- InvenPlay - 02. Inventario por local (estructura)
-- ============================================================
-- Qué hace:
--   1. Agrega inventario.id_empleado (NULL = producto sin local).
--   2. Retira la unicidad antigua "por empresa" del código y del
--      código de barras, sin importar cómo se llame en esta base.
--   3. Crea la unicidad nueva "por local".
--   4. Agrega la llave foránea y el índice por local.
--
-- NO borra productos, NO borra columnas y NO asigna todavía los
-- productos existentes (eso lo hace 03, aparte y revisable).
--
-- Es idempotente: se puede volver a ejecutar sin efecto.
--
-- Ejecutar después de 01:
--   psql -U invenplay -d invenplay -f 02-inventario-local-estructura.sql
-- ============================================================

BEGIN;

-- 1. Columna del local dueño del producto.
ALTER TABLE public.inventario
    ADD COLUMN IF NOT EXISTS id_empleado integer;

-- 2. Verificación previa: si la columna ya existía con datos, todos
--    los id_empleado deben existir en usuarios.
DO $$
DECLARE
    huerfanos bigint;
BEGIN
    SELECT count(*) INTO huerfanos
    FROM public.inventario i
    WHERE i.id_empleado IS NOT NULL
      AND NOT EXISTS (SELECT 1 FROM public.usuarios u
                       WHERE u.id_usuario = i.id_empleado);

    IF huerfanos > 0 THEN
        RAISE EXCEPTION
            'Hay % productos con id_empleado inexistente. Corrígelos antes de continuar.',
            huerfanos;
    END IF;
END
$$;

-- 3. Quitar la unicidad antigua por empresa. Puede venir como
--    restricción (uq_codigo_empresa) o como índice (otro nombre),
--    así que se buscan las unicidades por sus columnas exactas:
--      (id_usuario, codigo)          -> ya no aplica
--      (id_usuario, codigo_barras)   -> ya no aplica
DO $$
DECLARE
    r          record;
    pendientes text[] := ARRAY[]::text[];
    cmd        text;
BEGIN
    FOR r IN
        SELECT ic.relname AS indice,
               n.nspname  AS esquema,
               c.conname  AS restriccion,
               (SELECT array_agg(a.attname::text ORDER BY a.attname)
                  FROM unnest(string_to_array(i.indkey::text, ' ')::int2[]) AS k(attnum)
                  JOIN pg_attribute a
                    ON a.attrelid = i.indrelid
                   AND a.attnum   = k.attnum) AS columnas
        FROM pg_index i
        JOIN pg_class ic      ON ic.oid = i.indexrelid
        JOIN pg_namespace n    ON n.oid = ic.relnamespace
        LEFT JOIN pg_constraint c ON c.conindid = i.indexrelid
        WHERE i.indrelid = 'public.inventario'::regclass
          AND i.indisunique
          AND NOT i.indisprimary
          AND i.indexprs IS NULL
    LOOP
        IF r.columnas = ARRAY['codigo', 'id_usuario']::text[]
           OR r.columnas = ARRAY['codigo_barras', 'id_usuario']::text[] THEN
            IF r.restriccion IS NOT NULL THEN
                pendientes := pendientes || format(
                    'ALTER TABLE public.inventario DROP CONSTRAINT %I', r.restriccion);
            ELSE
                pendientes := pendientes || format(
                    'DROP INDEX %I.%I', r.esquema, r.indice);
            END IF;
        END IF;
    END LOOP;

    FOREACH cmd IN ARRAY pendientes
    LOOP
        EXECUTE cmd;
        RAISE NOTICE 'Ejecutado: %', cmd;
    END LOOP;
END
$$;

-- 4. Verificación previa: no puede haber triples repetidos
--    (empresa, local, código) antes de crear la restricción única.
DO $$
DECLARE
    repetidos bigint;
BEGIN
    SELECT count(*) INTO repetidos
    FROM (SELECT 1
            FROM public.inventario
           GROUP BY id_usuario, id_empleado, codigo
          HAVING count(*) > 1) d;

    IF repetidos > 0 THEN
        RAISE EXCEPTION
            'Hay % combinaciones (id_usuario, id_empleado, codigo) repetidas. Revísalas antes de continuar.',
            repetidos;
    END IF;
END
$$;

-- 5. Unicidad nueva: el código es único dentro de cada local.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conname = 'uq_codigo_local'
                      AND conrelid = 'public.inventario'::regclass) THEN
        ALTER TABLE public.inventario
            ADD CONSTRAINT uq_codigo_local
            UNIQUE (id_usuario, id_empleado, codigo);
    END IF;
END
$$;

-- 6. Código de barras único dentro de cada local (opcional por fila).
CREATE UNIQUE INDEX IF NOT EXISTS uq_barras_local
    ON public.inventario (id_usuario, id_empleado, codigo_barras)
    WHERE codigo_barras IS NOT NULL;

-- 7. Llave foránea del local. ON DELETE SET NULL conserva el producto
--    si algún día se elimina la cuenta del local (queda sin local).
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conname = 'fk_inventario_empleado'
                      AND conrelid = 'public.inventario'::regclass) THEN
        ALTER TABLE public.inventario
            ADD CONSTRAINT fk_inventario_empleado
            FOREIGN KEY (id_empleado)
            REFERENCES public.usuarios (id_usuario)
            ON DELETE SET NULL;
    END IF;
END
$$;

-- 8. Índice para las consultas y los conteos por local.
CREATE INDEX IF NOT EXISTS idx_inventario_empleado
    ON public.inventario (id_empleado);

COMMENT ON COLUMN public.inventario.id_empleado IS
    'Local (usuario con rol Empleado) dueño del producto. NULL = producto antiguo sin local asignado.';

COMMIT;

-- ============================================================
-- Verificación rápida
-- ============================================================
SELECT column_name, is_nullable, data_type
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'inventario'
  AND column_name = 'id_empleado';

SELECT conname, pg_get_constraintdef(oid) AS definicion
FROM pg_constraint
WHERE conrelid = 'public.inventario'::regclass
  AND conname IN ('uq_codigo_local', 'fk_inventario_empleado')
ORDER BY conname;

SELECT indexname, indexdef
FROM pg_indexes
WHERE schemaname = 'public' AND tablename = 'inventario'
ORDER BY indexname;
