-- ============================================================
-- InvenPlay - Rol Vendedor
-- ------------------------------------------------------------
-- Agrega el rol `Vendedor`, que hereda de `Empleado` la relacion con
-- una empresa (id_empresa, NIT y suscripcion) pero solo puede
-- registrar ventas y consultar reportes. No puede crear, reponer,
-- restar ni eliminar productos.
--
-- Es idempotente: se puede ejecutar varias veces sin efecto.
--
--   psql -U invenplay -d invenplay -f 07-rol-vendedor.sql
--
-- No modifica usuarios existentes: el rol se asigna despues desde el
-- panel de administracion o con un UPDATE manual.
-- ============================================================

BEGIN;

INSERT INTO public.roles (nombre, descripcion)
VALUES ('Vendedor', 'Registra ventas y consulta reportes; no gestiona inventario')
ON CONFLICT (nombre) DO UPDATE
    SET descripcion = EXCLUDED.descripcion;

-- La secuencia queda despues del id mas alto para futuras inserciones.
SELECT setval(
    pg_get_serial_sequence('public.roles', 'id_rol'),
    GREATEST((SELECT COALESCE(max(id_rol), 1) FROM public.roles), 1),
    true
);

COMMIT;

-- Verificacion: debe aparecer una fila con nombre 'Vendedor'.
SELECT id_rol, nombre, descripcion FROM public.roles ORDER BY id_rol;

-- Cuentas que ya son vendedoras (vacio la primera vez).
SELECT u.id_usuario, u.nombre_empresa, u.correo, u.id_empresa
FROM public.usuarios u
JOIN public.roles r ON r.id_rol = u.id_rol
WHERE r.nombre = 'Vendedor'
ORDER BY u.id_usuario;
