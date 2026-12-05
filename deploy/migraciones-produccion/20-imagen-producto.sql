-- ============================================================
-- 20 - Fotografía optimizada del producto
-- ------------------------------------------------------------
-- Añade a inventario la referencia al archivo WebP que se guarda
-- en el disco del servidor. NO se guarda la imagen ni su Base64:
-- solo la ruta relativa <empresa>/<local>/<archivo>.webp.
--
-- La columna es opcional, por lo que los productos que ya existen
-- siguen funcionando sin fotografía.
--
-- Uso:
--   sudo -u postgres psql -d invenplay -f 20-imagen-producto.sql
--
-- Es idempotente: se puede ejecutar dos veces sin error.
-- ============================================================

BEGIN;

ALTER TABLE public.inventario
    ADD COLUMN IF NOT EXISTS imagen_ruta character varying(255);

COMMENT ON COLUMN public.inventario.imagen_ruta IS
    'Ruta relativa del WebP optimizado dentro del directorio de fotografías (empresa/local/archivo.webp). NULL si el producto no tiene fotografía.';

COMMIT;

-- ------------------------------------------------------------
-- Verificación posterior
-- ------------------------------------------------------------
-- SELECT column_name, data_type, character_maximum_length
--   FROM information_schema.columns
--  WHERE table_schema = 'public'
--    AND table_name   = 'inventario'
--    AND column_name  = 'imagen_ruta';
--
-- SELECT COUNT(*) AS productos
--   FROM public.inventario;
--
-- SELECT COUNT(*) AS con_fotografia
--   FROM public.inventario
--  WHERE imagen_ruta IS NOT NULL;
