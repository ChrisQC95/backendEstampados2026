package mype_backend.controller;

import jakarta.validation.Valid;
import mype_backend.dto.DespachoEstadoRequest;
import mype_backend.dto.DespachoCandidatoDTO;
import mype_backend.dto.DespachoUbicacionRequest;
import mype_backend.dto.DespachoPlanRequest;
import mype_backend.dto.DespachoRutaDTO;
import mype_backend.service.DespachoService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/logistica/despachos")
public class DespachoController {
    private final DespachoService service;

    public DespachoController(DespachoService service) { this.service = service; }

    @GetMapping("/candidatos")
    public List<DespachoCandidatoDTO> candidatos(@AuthenticationPrincipal Jwt jwt) {
        return service.candidatos(jwt);
    }

    @GetMapping
    public List<DespachoRutaDTO> listar(@AuthenticationPrincipal Jwt jwt) {
        return service.listarRutas(jwt);
    }

    @PostMapping("/planificar")
    public DespachoRutaDTO planificar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DespachoPlanRequest request) {
        return service.planificar(jwt, request);
    }

    @PostMapping("/{rutaId}/iniciar")
    public DespachoRutaDTO iniciar(@PathVariable Long rutaId, @AuthenticationPrincipal Jwt jwt) {
        return service.iniciar(rutaId, jwt);
    }

    @PostMapping("/{rutaId}/paradas/{pedidoId}/estado")
    public DespachoRutaDTO estadoParada(@PathVariable Long rutaId, @PathVariable Long pedidoId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DespachoEstadoRequest request) {
        return service.actualizarParada(rutaId, pedidoId, jwt, request);
    }

    @PostMapping("/{rutaId}/cancelar")
    public DespachoRutaDTO cancelar(@PathVariable Long rutaId, @RequestParam(required = false) String motivo,
            @AuthenticationPrincipal Jwt jwt) {
        return service.cancelar(rutaId, jwt, motivo);
    }

    @PutMapping("/pedidos/{pedidoId}/ubicacion")
    public DespachoCandidatoDTO actualizarUbicacion(@PathVariable Long pedidoId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DespachoUbicacionRequest request) {
        return service.actualizarUbicacion(pedidoId, jwt, request);
    }

    @PostMapping("/pedidos/{pedidoId}/completar-pesos")
    public DespachoCandidatoDTO completarPesos(@PathVariable Long pedidoId, @AuthenticationPrincipal Jwt jwt) {
        return service.completarPesos(pedidoId, jwt);
    }
}
