package mype_backend.controller;

import mype_backend.entity.Conductor;
import mype_backend.service.ConductorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import java.util.List;

@RestController
@RequestMapping("/api/conductores")
public class ConductorController {

    @Autowired
    private ConductorService conductorService;

    @GetMapping("/usuario/{usuarioId}")
    public List<Conductor> listar(@PathVariable Long usuarioId, @AuthenticationPrincipal Jwt jwt) {
        return conductorService.listarPorUsuario(usuarioId, jwt);
    }

    @PostMapping
    public Conductor crear(@RequestBody Conductor conductor, @AuthenticationPrincipal Jwt jwt) {
        return conductorService.guardar(conductor, jwt);
    }

    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        conductorService.eliminar(id, jwt);
    }
}
