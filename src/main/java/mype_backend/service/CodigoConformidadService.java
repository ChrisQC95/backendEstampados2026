package mype_backend.service;

import mype_backend.repository.PedidoTiendaRepository;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
public class CodigoConformidadService {
    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();
    private final PedidoTiendaRepository pedidos;

    public CodigoConformidadService(PedidoTiendaRepository pedidos) {
        this.pedidos = pedidos;
    }

    public String generar() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder code = new StringBuilder(8);
            for (int i = 0; i < 8; i++) code.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
            String candidate = code.toString();
            if (!pedidos.existsByCodigoConformidad(candidate)) return candidate;
        }
        throw new IllegalStateException("No se pudo generar un código de entrega único.");
    }
}
