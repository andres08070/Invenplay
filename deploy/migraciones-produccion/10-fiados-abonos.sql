-- ============================================================
-- InvenPlay - Abonos a fiados
-- ------------------------------------------------------------
-- Agrega el monto ya pagado de cada fiado para permitir cobros
-- parciales. El saldo es monto - monto_pagado.
--
-- Es idempotente.
--
--   psql -U invenplay -d invenplay -f 10-fiados-abonos.sql
-- ============================================================

BEGIN;

ALTER TABLE public.fiados
    ADD COLUMN IF NOT EXISTS monto_pagado numeric(14,2) DEFAULT 0 NOT NULL;

-- Los fiados que ya estaban pagados cuentan con el total abonado.
UPDATE public.fiados
SET monto_pagado = monto
WHERE estado = 'PAGADO'
  AND monto_pagado = 0;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'fiados_monto_pagado_check'
          AND conrelid = 'public.fiados'::regclass
    ) THEN
        ALTER TABLE public.fiados
            ADD CONSTRAINT fiados_monto_pagado_check
            CHECK (monto_pagado >= 0 AND monto_pagado <= monto);
    END IF;
END $$;

COMMIT;

-- Verificacion -------------------------------------------------
SELECT id_fiado, deudor_nombre, monto, monto_pagado,
       (monto - monto_pagado) AS saldo, estado
FROM public.fiados
ORDER BY id_fiado DESC
LIMIT 20;
