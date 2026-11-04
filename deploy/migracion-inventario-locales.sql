-- ============================================================
-- InvenPlay - Inventario por local (empleado)
-- ------------------------------------------------------------
-- Cada producto pertenece a un local (empleado) de la empresa.
-- Los productos antiguos de la empresa se asignan al primer
-- empleado de esa empresa; si no tiene empleados, quedan sin local.
--
-- Ejecutar una sola vez sobre una base existente:
--   psql -U postgres -d invenplay -f deploy/migracion-inventario-locales.sql
-- ============================================================

BEGIN;

ALTER TABLE inventario
    ADD COLUMN IF NOT EXISTS id_empleado INTEGER;

-- Las restricciones de unicidad pasan a ser por local.
ALTER TABLE inventario DROP CONSTRAINT IF EXISTS uq_codigo_empresa;
ALTER TABLE inventario DROP CONSTRAINT IF EXISTS uq_barras_empresa;
DROP INDEX IF EXISTS uq_barras_empresa;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uq_codigo_local'
    ) THEN
        ALTER TABLE inventario
            ADD CONSTRAINT uq_codigo_local UNIQUE (id_usuario, id_empleado, codigo);
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uq_barras_local
    ON inventario (id_usuario, id_empleado, codigo_barras)
    WHERE codigo_barras IS NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_inventario_empleado'
    ) THEN
        ALTER TABLE inventario
            ADD CONSTRAINT fk_inventario_empleado
            FOREIGN KEY (id_empleado) REFERENCES usuarios(id_usuario)
            ON DELETE SET NULL;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_inventario_empleado
    ON inventario (id_empleado);

-- Productos existentes: se asignan al primer empleado de su empresa.
UPDATE inventario i
SET id_empleado = sub.id_usuario
FROM (
    SELECT DISTINCT ON (u.id_empresa) u.id_empresa, u.id_usuario
    FROM usuarios u
    WHERE u.id_rol = (SELECT id_rol FROM roles WHERE nombre = 'Empleado')
      AND u.id_empresa IS NOT NULL
    ORDER BY u.id_empresa, u.id_usuario
) sub
WHERE i.id_empleado IS NULL
  AND i.id_usuario = sub.id_empresa;

COMMIT;
