package com.invenplay.demo.BD;

import java.util.List;

/** Pagos filtrados y su resumen, para el panel del administrador. */
public record PagosAdminDto(ResumenPagosDto resumen, List<PagoDto> pagos) {
}
