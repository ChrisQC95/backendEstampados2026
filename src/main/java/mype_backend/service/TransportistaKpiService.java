package mype_backend.service;

import mype_backend.dto.TransportistaKpiDTO;
import mype_backend.entity.Conductor;
import mype_backend.repository.ConductorRepository;
import mype_backend.repository.DespachoRutaPedidoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class TransportistaKpiService {
    private final ConductorRepository conductores;
    private final DespachoRutaPedidoRepository paradas;

    public TransportistaKpiService(ConductorRepository conductores, DespachoRutaPedidoRepository paradas) {
        this.conductores = conductores;
        this.paradas = paradas;
    }

    @Transactional
    public void recalcular(Long conductorId) {
        paradas.flush();
        Conductor conductor = conductores.findById(conductorId).orElse(null);
        if (conductor == null) return;
        Long entregas = paradas.contarEntregas(conductorId);
        BigDecimal promedio = paradas.promedioSatisfaccion(conductorId);
        conductor.setEntregasRealizadas(entregas == null ? 0L : entregas);
        conductor.setSatisfaccion(promedio == null ? BigDecimal.ZERO : promedio.setScale(2, RoundingMode.HALF_UP));
        conductores.save(conductor);
    }

    @Transactional(readOnly = true)
    public TransportistaKpiDTO obtener(Long conductorId) {
        Conductor conductor = conductores.findById(conductorId).orElseThrow();
        return new TransportistaKpiDTO(conductor.getId(), conductor.getNombreCompleto(),
                conductor.getEntregasRealizadas(), conductor.getSatisfaccion());
    }
}
