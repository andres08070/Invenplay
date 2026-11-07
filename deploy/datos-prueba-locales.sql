-- ============================================================
-- InvenPlay - Datos de prueba: 3 locales con productos y ventas
-- ------------------------------------------------------------
-- Crea los empleados local1/local2/local3@invenplay.test de la
-- empresa empresa@gmail.com, con productos y ventas repartidas en
-- los últimos días. Contraseña de los tres: PruebaLogin2026
-- ============================================================

BEGIN;

-- Empleados (locales) de la empresa de ejemplo
INSERT INTO usuarios (nombre_empresa, nit, correo, contrasena, id_rol,
                      id_estado, id_empresa, fecha_fin_suscripcion)
SELECT 'Local Uno', NULL, 'local1@invenplay.test',
       '$2a$10$sx4GyN34eA6pDhZzsFwem.gbOYwBdI8gZoVtgYO.4gOVapKGEJhiy',
       (SELECT id_rol FROM roles WHERE nombre = 'Empleado'),
       (SELECT id_estado FROM estados WHERE nombre = 'Activo'),
       u.id_usuario, now() + interval '30 days'
FROM usuarios u
WHERE u.correo = 'empresa@gmail.com'
  AND NOT EXISTS (SELECT 1 FROM usuarios x WHERE x.correo = 'local1@invenplay.test');

INSERT INTO usuarios (nombre_empresa, nit, correo, contrasena, id_rol,
                      id_estado, id_empresa, fecha_fin_suscripcion)
SELECT 'Local Dos', NULL, 'local2@invenplay.test',
       '$2a$10$sx4GyN34eA6pDhZzsFwem.gbOYwBdI8gZoVtgYO.4gOVapKGEJhiy',
       (SELECT id_rol FROM roles WHERE nombre = 'Empleado'),
       (SELECT id_estado FROM estados WHERE nombre = 'Activo'),
       u.id_usuario, now() + interval '30 days'
FROM usuarios u
WHERE u.correo = 'empresa@gmail.com'
  AND NOT EXISTS (SELECT 1 FROM usuarios x WHERE x.correo = 'local2@invenplay.test');

INSERT INTO usuarios (nombre_empresa, nit, correo, contrasena, id_rol,
                      id_estado, id_empresa, fecha_fin_suscripcion)
SELECT 'Local Tres', NULL, 'local3@invenplay.test',
       '$2a$10$sx4GyN34eA6pDhZzsFwem.gbOYwBdI8gZoVtgYO.4gOVapKGEJhiy',
       (SELECT id_rol FROM roles WHERE nombre = 'Empleado'),
       (SELECT id_estado FROM estados WHERE nombre = 'Activo'),
       u.id_usuario, now() + interval '30 days'
FROM usuarios u
WHERE u.correo = 'empresa@gmail.com'
  AND NOT EXISTS (SELECT 1 FROM usuarios x WHERE x.correo = 'local3@invenplay.test');

-- Productos del Local Uno
INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, categoria,
                        cantidad, unidad_medida, precio_compra, precio_venta, id_estado)
SELECT e.id_usuario, l.id_usuario, v.codigo, v.nombre, v.categoria,
       v.cantidad, 'Unidad', v.compra, v.venta,
       (SELECT id_estado FROM estados WHERE nombre = 'Activo')
FROM usuarios e
JOIN usuarios l ON l.correo = 'local1@invenplay.test'
JOIN (VALUES
    ('L1-001', 'Arroz 1kg', 'Granos', 30, 2500, 3800),
    ('L1-002', 'Leche 1L', 'Lácteos', 12, 2800, 4200),
    ('L1-003', 'Pan tajado', 'Panadería', 4, 3000, 4800),
    ('L1-004', 'Café 500g', 'Bebidas', 18, 9000, 14500),
    ('L1-005', 'Azúcar 1kg', 'Granos', 25, 2200, 3500),
    ('L1-006', 'Aceite 1L', 'Abarrotes', 9, 8500, 12500)
) AS v(codigo, nombre, categoria, cantidad, compra, venta) ON true
WHERE e.correo = 'empresa@gmail.com'
  AND NOT EXISTS (
      SELECT 1 FROM inventario i
      WHERE i.id_empleado = l.id_usuario AND i.codigo = v.codigo
  );

-- Productos del Local Dos
INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, categoria,
                        cantidad, unidad_medida, precio_compra, precio_venta, id_estado)
SELECT e.id_usuario, l.id_usuario, v.codigo, v.nombre, v.categoria,
       v.cantidad, 'Unidad', v.compra, v.venta,
       (SELECT id_estado FROM estados WHERE nombre = 'Activo')
FROM usuarios e
JOIN usuarios l ON l.correo = 'local2@invenplay.test'
JOIN (VALUES
    ('L2-001', 'Agua 600ml', 'Bebidas', 40, 800, 2000),
    ('L2-002', 'Gaseosa 1.5L', 'Bebidas', 22, 3500, 5500),
    ('L2-003', 'Jugo 1L', 'Bebidas', 15, 4000, 6500),
    ('L2-004', 'Papas 150g', 'Snacks', 3, 1800, 3500),
    ('L2-005', 'Galletas', 'Snacks', 30, 1200, 2500),
    ('L2-006', 'Chocolate', 'Snacks', 20, 2500, 4500)
) AS v(codigo, nombre, categoria, cantidad, compra, venta) ON true
WHERE e.correo = 'empresa@gmail.com'
  AND NOT EXISTS (
      SELECT 1 FROM inventario i
      WHERE i.id_empleado = l.id_usuario AND i.codigo = v.codigo
  );

-- Productos del Local Tres
INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, categoria,
                        cantidad, unidad_medida, precio_compra, precio_venta, id_estado)
SELECT e.id_usuario, l.id_usuario, v.codigo, v.nombre, v.categoria,
       v.cantidad, 'Unidad', v.compra, v.venta,
       (SELECT id_estado FROM estados WHERE nombre = 'Activo')
FROM usuarios e
JOIN usuarios l ON l.correo = 'local3@invenplay.test'
JOIN (VALUES
    ('L3-001', 'Jabón', 'Aseo', 18, 1500, 3000),
    ('L3-002', 'Detergente 1kg', 'Aseo', 10, 6500, 10500),
    ('L3-003', 'Papel higiénico x4', 'Aseo', 4, 4500, 7500),
    ('L3-004', 'Limpiador 1L', 'Aseo', 12, 3800, 6500),
    ('L3-005', 'Bolsas x50', 'Aseo', 25, 2000, 4000),
    ('L3-006', 'Esponja', 'Aseo', 35, 800, 2000)
) AS v(codigo, nombre, categoria, cantidad, compra, venta) ON true
WHERE e.correo = 'empresa@gmail.com'
  AND NOT EXISTS (
      SELECT 1 FROM inventario i
      WHERE i.id_empleado = l.id_usuario AND i.codigo = v.codigo
  );

-- Venta 1 del Local Uno (hace 2 días)
INSERT INTO ventas (id_usuario, id_empleado, total, fecha)
SELECT u.id_empresa, u.id_usuario, 11800, now() - interval '2 days'
FROM usuarios u
WHERE u.correo = 'local1@invenplay.test';

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       2, i.precio_venta, i.precio_compra, i.precio_venta * 2
FROM inventario i
WHERE i.codigo = 'L1-001'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local1@invenplay.test');

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       1, i.precio_venta, i.precio_compra, i.precio_venta
FROM inventario i
WHERE i.codigo = 'L1-002'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local1@invenplay.test');

-- Venta 2 del Local Uno (hace 9 días)
INSERT INTO ventas (id_usuario, id_empleado, total, fecha)
SELECT u.id_empresa, u.id_usuario, 19300, now() - interval '9 days'
FROM usuarios u
WHERE u.correo = 'local1@invenplay.test';

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       1, i.precio_venta, i.precio_compra, i.precio_venta
FROM inventario i
WHERE i.codigo = 'L1-003'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local1@invenplay.test');

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       1, i.precio_venta, i.precio_compra, i.precio_venta
FROM inventario i
WHERE i.codigo = 'L1-004'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local1@invenplay.test');

-- Venta 1 del Local Dos (hace 1 día)
INSERT INTO ventas (id_usuario, id_empleado, total, fecha)
SELECT u.id_empresa, u.id_usuario, 21000, now() - interval '1 day'
FROM usuarios u
WHERE u.correo = 'local2@invenplay.test';

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       5, i.precio_venta, i.precio_compra, i.precio_venta * 5
FROM inventario i
WHERE i.codigo = 'L2-001'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local2@invenplay.test');

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       2, i.precio_venta, i.precio_compra, i.precio_venta * 2
FROM inventario i
WHERE i.codigo = 'L2-002'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local2@invenplay.test');

-- Venta 2 del Local Dos (hace 12 días)
INSERT INTO ventas (id_usuario, id_empleado, total, fecha)
SELECT u.id_empresa, u.id_usuario, 11000, now() - interval '12 days'
FROM usuarios u
WHERE u.correo = 'local2@invenplay.test';

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       1, i.precio_venta, i.precio_compra, i.precio_venta
FROM inventario i
WHERE i.codigo = 'L2-004'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local2@invenplay.test');

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       3, i.precio_venta, i.precio_compra, i.precio_venta * 3
FROM inventario i
WHERE i.codigo = 'L2-005'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local2@invenplay.test');

-- Venta 1 del Local Tres (hace 3 días)
INSERT INTO ventas (id_usuario, id_empleado, total, fecha)
SELECT u.id_empresa, u.id_usuario, 19500, now() - interval '3 days'
FROM usuarios u
WHERE u.correo = 'local3@invenplay.test';

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       3, i.precio_venta, i.precio_compra, i.precio_venta * 3
FROM inventario i
WHERE i.codigo = 'L3-001'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local3@invenplay.test');

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       1, i.precio_venta, i.precio_compra, i.precio_venta
FROM inventario i
WHERE i.codigo = 'L3-002'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local3@invenplay.test');

-- Venta 2 del Local Tres (hace 18 días)
INSERT INTO ventas (id_usuario, id_empleado, total, fecha)
SELECT u.id_empresa, u.id_usuario, 21500, now() - interval '18 days'
FROM usuarios u
WHERE u.correo = 'local3@invenplay.test';

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       2, i.precio_venta, i.precio_compra, i.precio_venta * 2
FROM inventario i
WHERE i.codigo = 'L3-003'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local3@invenplay.test');

INSERT INTO venta_detalle (id_venta, id_producto, codigo, nombre, unidad_medida,
                           categoria, cantidad, precio_unitario, costo_unitario, subtotal)
SELECT currval(pg_get_serial_sequence('ventas', 'id_venta')),
       i.id_producto, i.codigo, i.nombre, i.unidad_medida, i.categoria,
       1, i.precio_venta, i.precio_compra, i.precio_venta
FROM inventario i
WHERE i.codigo = 'L3-004'
  AND i.id_empleado = (SELECT id_usuario FROM usuarios WHERE correo = 'local3@invenplay.test');

-- Descontar del stock lo vendido en estas pruebas
UPDATE inventario i
SET cantidad = i.cantidad - s.cantidad
FROM (
    SELECT id_producto, SUM(cantidad) AS cantidad
    FROM venta_detalle
    GROUP BY id_producto
) s
WHERE i.id_producto = s.id_producto
  AND i.id_empleado IN (
      SELECT id_usuario FROM usuarios
      WHERE correo IN ('local1@invenplay.test', 'local2@invenplay.test',
                       'local3@invenplay.test')
  );

COMMIT;
