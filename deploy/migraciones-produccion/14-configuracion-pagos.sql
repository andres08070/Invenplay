-- ============================================================
-- InvenPlay - Configuración de pagos (llaves de Wompi desde el panel)
-- ------------------------------------------------------------
-- Guarda en una sola fila el ambiente y las llaves de Wompi que el
-- administrador escribe en el panel, para no tener que editar archivos en el
-- servidor.
--
-- Las llaves se guardan cifradas (AES-GCM) con una clave derivada de la
-- contraseña de la base de datos: un respaldo de la base, por sí solo, no
-- expone los secretos de la pasarela.
--
-- Si la tabla está vacía, la aplicación usa las variables de entorno
-- (WOMPI_PUBLIC_KEY, etc.). Al guardar desde el panel, lo del panel manda.
--
-- Es idempotente.
--
--   psql -U invenplay -d invenplay -f 14-configuracion-pagos.sql
-- ============================================================

BEGIN;

CREATE TABLE IF NOT EXISTS public.configuracion_pagos (
    id_configuracion integer DEFAULT 1 NOT NULL,
    ambiente character varying(10) DEFAULT 'PRUEBAS' NOT NULL,
    llave_publica text,
    secreto_integridad text,
    secreto_eventos text,
    llave_privada text,
    url_retorno character varying(255),
    vigencia_minutos integer DEFAULT 30 NOT NULL,
    actualizado_por integer,
    fecha_actualizacion timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT configuracion_pagos_pkey PRIMARY KEY (id_configuracion),
    CONSTRAINT configuracion_pagos_unica_check CHECK (id_configuracion = 1),
    CONSTRAINT configuracion_pagos_ambiente_check
        CHECK (ambiente IN ('PRUEBAS', 'PRODUCCION')),
    CONSTRAINT configuracion_pagos_vigencia_check
        CHECK (vigencia_minutos >= 1 AND vigencia_minutos <= 240)
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'configuracion_pagos_actualizado_por_fkey'
          AND conrelid = 'public.configuracion_pagos'::regclass
    ) THEN
        ALTER TABLE public.configuracion_pagos
            ADD CONSTRAINT configuracion_pagos_actualizado_por_fkey
            FOREIGN KEY (actualizado_por) REFERENCES public.usuarios(id_usuario)
            ON DELETE SET NULL;
    END IF;
END $$;

COMMIT;

-- Sin fila: la aplicación sigue usando las variables de entorno.
SELECT COUNT(*) AS filas_configuracion FROM public.configuracion_pagos;
