package mype_backend.controller;

import mype_backend.service.StorageService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/storage")
public class StorageController {

    private static final Set<String> INTERNAL_ROLE_AUTHORITIES = Set.of(
            "ROLE_ADMIN", "ROLE_CONTABILIDAD", "ROLE_VENTAS", "ROLE_MARKETING", "ROLE_LECTURA", "ROLE_USUARIO");

    private final StorageService storageService;

    public StorageController(StorageService storageService) {
        this.storageService = storageService;
    }

    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "folder", defaultValue = "general") String folder,
            Authentication authentication) {

        boolean clienteTienda = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_CLIENTE_TIENDA".equals(authority.getAuthority()));
        boolean personalInterno = authentication.getAuthorities().stream()
                .anyMatch(authority -> INTERNAL_ROLE_AUTHORITIES.contains(authority.getAuthority()));

        // A store customer may upload only the design attached to their checkout.
        // Company logos and other shared folders remain available to internal staff.
        if (clienteTienda && !"checkout".equals(folder.trim())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Los clientes de tienda solo pueden cargar diseños para sus pedidos.");
        }
        if (!clienteTienda && !personalInterno) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para cargar archivos.");
        }
        
        String url = storageService.uploadFile(file, folder);
        
        Map<String, String> response = new HashMap<>();
        response.put("url", url);
        
        return ResponseEntity.ok(response);
    }
}

