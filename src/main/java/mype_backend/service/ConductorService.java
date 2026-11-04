package mype_backend.service;

import mype_backend.entity.Conductor;
import mype_backend.entity.Usuario;
import mype_backend.repository.ConductorRepository;
import mype_backend.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;

@Service
public class ConductorService {

    private final ConductorRepository conductorRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmpresaCompartidaService empresaCompartidaService;

    public ConductorService(ConductorRepository conductorRepository, UsuarioRepository usuarioRepository,
            EmpresaCompartidaService empresaCompartidaService) {
        this.conductorRepository = conductorRepository;
        this.usuarioRepository = usuarioRepository;
        this.empresaCompartidaService = empresaCompartidaService;
    }

    public List<Conductor> listarPorUsuario(Long usuarioId, Jwt jwt) {
        validarPersonal(jwt);
        return conductorRepository.findByUsuarioId(empresaCompartidaService.getUsuarioEmpresaId());
    }

    public Conductor guardar(Conductor conductor, Jwt jwt) {
        validarPersonal(jwt);
        if (conductor == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los datos del conductor son obligatorios.");
        Long tenantId = empresaCompartidaService.getUsuarioEmpresaId();
        Conductor existing = null;
        if (conductor.getId() != null) {
            existing = conductorRepository.findById(conductor.getId())
                    .filter(row -> tenantId.equals(row.getUsuarioId()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró el conductor."));
        }
        if (conductor.getTransportistaUsuarioId() != null) {
            Usuario transportista = usuarioRepository.findById(conductor.getTransportistaUsuarioId())
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .filter(u -> u.getRol() != null && "TRANSPORTISTA".equals(u.getRol().getCodigo()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "La cuenta vinculada debe estar activa y tener el rol TRANSPORTISTA."));
            conductorRepository.findByTransportistaUsuarioId(transportista.getId())
                    .filter(existente -> !existente.getId().equals(conductor.getId()))
                    .ifPresent(existente -> { throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "La cuenta transportista ya está vinculada a otro conductor."); });
        }
        conductor.setUsuarioId(tenantId);
        // Los KPI son datos derivados de las entregas/calificaciones y nunca deben
        // sobrescribirse desde el formulario de mantenimiento del conductor.
        conductor.setEntregasRealizadas(existing == null
                ? 0L : existing.getEntregasRealizadas());
        conductor.setSatisfaccion(existing == null || existing.getSatisfaccion() == null
                ? BigDecimal.ZERO : existing.getSatisfaccion());
        return conductorRepository.save(conductor);
    }

    public void eliminar(Long id, Jwt jwt) {
        validarPersonal(jwt);
        Long tenantId = empresaCompartidaService.getUsuarioEmpresaId();
        conductorRepository.findById(id)
                .filter(conductor -> tenantId.equals(conductor.getUsuarioId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró el conductor."));
        conductorRepository.deleteById(id);
    }

    private void validarPersonal(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida.");
        Usuario actor = usuarioRepository.findByFirebaseUid(jwt.getSubject())
                .filter(user -> Boolean.TRUE.equals(user.getActivo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuario no autorizado."));
        Integer roleId = actor.getRol() == null ? null : actor.getRol().getId();
        if (roleId == null || roleId < 1 || roleId > 6) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo el personal interno puede gestionar conductores.");
        }
    }
}

