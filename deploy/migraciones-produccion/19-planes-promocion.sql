-- ============================================================
-- InvenPlay - Planes en promoción
-- ------------------------------------------------------------
-- Agrega la marca "promocion" a los planes de suscripción. Cuando está en
-- true, la tarjeta se resalta con un borde especial y el distintivo
-- "En promoción" en la página de inicio, en el panel de la empresa y en la
-- administración.
--
-- Es idempotente: se puede ejecutar más de una vez sin efectos.
--
--   psql -U invenplay -d invenplay -f 19-planes-promocion.sql
-- ============================================================

BEGIN;

ALTER TABLE public.planes_suscripcion
    ADD COLUMN IF NOT EXISTS promocion boolean DEFAULT false NOT NULL;

COMMENT ON COLUMN public.planes_suscripcion.promocion IS
    'Marca la tarjeta del plan con el distintivo "En promoción".';

COMMIT;

-- Verificación -------------------------------------------------
SELECT id_plan, dias, descripcion, promocion, activo
FROM public.planes_suscripcion
ORDER BY orden, dias;
