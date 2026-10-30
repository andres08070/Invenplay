-- =============================================================
-- InvenPlay - Cantidades con 2 decimales
-- Ejecutar una sola vez sobre la base de datos "invenplay".
-- El script es idempotente: se puede volver a ejecutar sin error.
--
-- Reduce la precisión de las cantidades de 3 a 2 decimales y
-- redondea los valores existentes para no perder datos.
-- =============================================================

-- Cantidad del inventario (por ejemplo 2,5 kg)
UPDATE inventario
   SET cantidad = ROUND(cantidad, 2)
 WHERE cantidad <> ROUND(cantidad, 2);

ALTER TABLE inventario
    ALTER COLUMN cantidad TYPE NUMERIC(12,2) USING cantidad::NUMERIC(12,2);

-- Cantidad registrada en el detalle de cada venta
UPDATE venta_detalle
   SET cantidad = ROUND(cantidad, 2)
 WHERE cantidad <> ROUND(cantidad, 2);

ALTER TABLE venta_detalle
    ALTER COLUMN cantidad TYPE NUMERIC(12,2) USING cantidad::NUMERIC(12,2);
