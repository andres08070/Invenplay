-- =============================================================
-- InvenPlay - SKU automático y código de barras
-- Ejecutar una sola vez sobre la base de datos "invenplay".
-- El script es idempotente: se puede volver a ejecutar sin error.
-- =============================================================

-- El SKU ahora incluye el NIT de la empresa + código de barras,
-- por eso se amplía el tamaño máximo.
ALTER TABLE inventario
    ALTER COLUMN codigo TYPE VARCHAR(60);

-- Código de barras del producto (opcional, único por empresa)
ALTER TABLE inventario
    ADD COLUMN IF NOT EXISTS codigo_barras VARCHAR(20);

CREATE UNIQUE INDEX IF NOT EXISTS uq_barras_empresa
    ON inventario (id_usuario, codigo_barras)
    WHERE codigo_barras IS NOT NULL;

-- Consecutivo para los productos que no tienen código de barras.
-- El SKU se forma como NIT-000001, NIT-000002, ...
CREATE SEQUENCE IF NOT EXISTS inventario_sku_seq START WITH 1;

-- Caché de consultas a Open Food Facts. Evita repetir llamadas
-- y permite seguir usando los datos si la API no responde.
CREATE TABLE IF NOT EXISTS productos_barcode_cache (
    codigo_barras   VARCHAR(20) PRIMARY KEY,
    encontrado      BOOLEAN NOT NULL,
    nombre          VARCHAR(200),
    marca           VARCHAR(120),
    categoria       VARCHAR(80),
    contenido       VARCHAR(80),
    imagen_url      VARCHAR(500),
    fecha_consulta  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
