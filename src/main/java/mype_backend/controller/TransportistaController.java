package mype_backend.controller;

import jakarta.validation.Valid;
import mype_backend.dto.DespachoEstadoRequest;
import mype_backend.dto.DespachoRutaDTO;
import mype_backend.dto.TransportistaKpiDTO;
import mype_backend.service.DespachoService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/transportista/rutas")
public class TransportistaController {
    private final DespachoService despachos;

    public TransportistaController(DespachoService despachos) {
        this.despachos = despachos;
    }

    @GetMapping
    public List<DespachoRutaDTO> misRutas(@AuthenticationPrincipal Jwt jwt) {
        return despachos.listarRutasTransportista(jwt);
    }

    @GetMapping("/kpis")
    public TransportistaKpiDTO misKpis(@AuthenticationPrincipal Jwt jwt) {
        return despachos.kpisTransportista(jwt);
    }

    @PostMapping("/{rutaId}/iniciar")
    public DespachoRutaDTO iniciar(@PathVariable Long rutaId, @AuthenticationPrincipal Jwt jwt) {
        return despachos.iniciarTransportista(rutaId, jwt);
    }

    @PostMapping("/{rutaId}/paradas/{pedidoId}/estado")
    public DespachoRutaDTO actualizarParada(@PathVariable Long rutaId, @PathVariable Long pedidoId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DespachoEstadoRequest request) {
        return despachos.actualizarParadaTransportista(rutaId, pedidoId, jwt, request);
    }
}
