-- ============================================================
-- InvenPlay - Reactivación de locales al comprar licencias
-- ------------------------------------------------------------
-- Marca los locales que se inactivaron porque su licencia venció. Así,
-- cuando la empresa compra locales otra vez, se pueden reactivar en orden
-- (del más antiguo al más nuevo) sin tocar los que el administrador
-- desactivó a mano.
--
-- Es idempotente.
--
--   psql -U invenplay -d invenplay -f 17-locales-reactivacion.sql
-- ============================================================

BEGIN;

ALTER TABLE public.usuarios
    ADD COLUMN IF NOT EXISTS bloqueado_por_licencia boolean DEFAULT false NOT NULL;

COMMIT;

-- Verificación -------------------------------------------------
SELECT COUNT(*) AS locales_bloqueados
FROM public.usuarios
WHERE bloqueado_por_licencia = true;
