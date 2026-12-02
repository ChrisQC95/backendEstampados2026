package mype_backend.dto;

import java.math.BigDecimal;
import java.util.List;

public record DesempenoEntregasDTO(
        Long pedidosAsignados,
        Long entregasCompletadas,
        Long cantidadCalificaciones,
        BigDecimal satisfaccionPromedio,
        BigDecimal tasaRespuesta,
        Long pedidosConIncidencia,
        BigDecimal porcentajePedidosConIncidencia,
        Long pedidosReprogramados,
        BigDecimal porcentajePedidosReprogramados,
        List<EntregasPorPeriodoDTO> entregasPorPeriodo,
        List<SatisfaccionPorPeriodoDTO> satisfaccionPorPeriodo,
        List<IncidenciasPorPeriodoDTO> excepcionesPorPeriodo
) {}
