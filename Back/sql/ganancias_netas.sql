-- Ganancias netas del reporte de ventas
-- Guarda el costo unitario del producto en el momento de la venta para que
-- la utilidad histórica no cambie si luego se actualiza el precio de compra.

ALTER TABLE venta_detalle
    ADD COLUMN IF NOT EXISTS costo_unitario NUMERIC(12,2) NOT NULL DEFAULT 0;

ALTER TABLE venta_detalle
    DROP CONSTRAINT IF EXISTS venta_detalle_costo_unitario_check;

ALTER TABLE venta_detalle
    ADD CONSTRAINT venta_detalle_costo_unitario_check CHECK (costo_unitario >= 0);

-- Rellena las ventas anteriores con el costo actual del producto.
UPDATE venta_detalle d
SET costo_unitario = p.precio_compra
FROM inventario p
WHERE d.id_producto = p.id_producto
  AND d.costo_unitario = 0
  AND p.precio_compra > 0;
