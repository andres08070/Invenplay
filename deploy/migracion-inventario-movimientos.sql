-- ============================================================
-- InvenPlay - Movimientos de inventario (restar / eliminar)
-- ------------------------------------------------------------
-- Guarda el motivo de cada ajuste para llevar el control.
--
-- Ejecutar una sola vez:
--   psql -U postgres -d invenplay -f deploy/migracion-inventario-movimientos.sql
-- ============================================================

BEGIN;

CREATE TABLE IF NOT EXISTS movimientos_inventario (
    id_movimiento SERIAL PRIMARY KEY,
    id_producto INTEGER,
    producto_codigo VARCHAR(60),
    producto_nombre VARCHAR(120),
    id_usuario INTEGER NOT NULL,
    id_empleado INTEGER NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    cantidad NUMERIC(12,2) NOT NULL DEFAULT 0,
    motivo VARCHAR(300) NOT NULL,
    fecha TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_mov_inventario_empleado
    ON movimientos_inventario (id_empleado, fecha DESC);

COMMIT;
