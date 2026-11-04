package mype_backend.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Configuration
public class DataInitializer implements CommandLineRunner {

        private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Override
        public void run(String... args) throws Exception {
                log.info("Inicializando catálogos básicos si no existen...");

                try {
                        jdbcTemplate.execute(
                                        "INSERT INTO tipos_pago (id, descripcion, dias_credito, activo) " +
                                                        "VALUES (1, 'Contado', 0, true) " +
                                                        "ON CONFLICT (id) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO tipos_pago (id, descripcion, dias_credito, activo) " +
                                                        "VALUES (2, 'Crédito a 30 días', 30, true) " +
                                                        "ON CONFLICT (id) DO NOTHING");

                        jdbcTemplate.execute(
                                        "INSERT INTO tipos_operacion (id, codigo_sunat, descripcion) VALUES (1, '0101', 'Venta Interna') ON CONFLICT (id) DO NOTHING");

                        jdbcTemplate.execute(
                                        "INSERT INTO tipos_comprobante (id, codigo_sunat, descripcion, requiere_cliente_ruc) VALUES (1, '01', 'Factura Electrónica', true) ON CONFLICT (id) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO tipos_comprobante (id, codigo_sunat, descripcion, requiere_cliente_ruc) VALUES (2, '03', 'Boleta de Venta Electrónica', false) ON CONFLICT (id) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO tipos_comprobante (id, codigo_sunat, descripcion, requiere_cliente_ruc) VALUES (3, 'NV', 'Nota de Venta', false) ON CONFLICT (id) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO tipos_comprobante (id, codigo_sunat, descripcion, requiere_cliente_ruc) VALUES (4, '07', 'Nota de Crédito', false) ON CONFLICT (id) DO NOTHING");

                        jdbcTemplate.execute(
                                        "INSERT INTO monedas (id, codigo_sunat, descripcion, simbolo) VALUES (1, 'PEN', 'Soles', 'S/') ON CONFLICT (id) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO monedas (id, codigo_sunat, descripcion, simbolo) VALUES (2, 'USD', 'Dólares', '$') ON CONFLICT (id) DO NOTHING");

                        jdbcTemplate.execute(
                                        "INSERT INTO roles (codigo, nombre, descripcion, activo) VALUES ('ADMIN', 'Administrador', 'Acceso total al sistema', true) ON CONFLICT (codigo) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO roles (codigo, nombre, descripcion, activo) VALUES ('CONTABILIDAD', 'Contabilidad', 'Acceso a facturación, reportes y cuentas', true) ON CONFLICT (codigo) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO roles (codigo, nombre, descripcion, activo) VALUES ('VENTAS', 'Ventas', 'Acceso a clientes, cotizaciones y ventas', true) ON CONFLICT (codigo) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO roles (codigo, nombre, descripcion, activo) VALUES ('MARKETING', 'Marketing', 'Acceso a campañas, mockups y contenido', true) ON CONFLICT (codigo) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO roles (codigo, nombre, descripcion, activo) VALUES ('LECTURA', 'Solo lectura', 'Acceso limitado de consulta', true) ON CONFLICT (codigo) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO roles (codigo, nombre, descripcion, activo) VALUES ('USUARIO', 'Usuario', 'Usuario estándar del sistema', true) ON CONFLICT (codigo) DO NOTHING");
                        jdbcTemplate.execute(
                                        "INSERT INTO roles (codigo, nombre, descripcion, activo) VALUES ('TRANSPORTISTA', 'Transportista', 'Acceso exclusivo al portal móvil de entregas', true) ON CONFLICT (codigo) DO NOTHING");
                        jdbcTemplate.execute(
                                        "UPDATE roles SET activo = true WHERE codigo = 'TRANSPORTISTA'");

                        // Asegurar el catálogo de motivos de traslado
                        try {
                                jdbcTemplate.execute(
                                                "CREATE TABLE IF NOT EXISTS motivos_traslado (codigo VARCHAR(2) PRIMARY KEY, descripcion VARCHAR(255))");
                                jdbcTemplate.execute(
                                                "INSERT INTO motivos_traslado (codigo, descripcion) VALUES ('01', 'Venta') ON CONFLICT (codigo) DO NOTHING");
                        } catch (Exception e) {
                                log.warn("No se pudo crear/poblar motivos_traslado, posiblemente la estructura sea distinta: {}", e.getMessage());
                        }

                        log.info("Catálogos básicos inicializados correctamente.");
                } catch (Exception e) {
                        log.warn(
                                        "Ocurrió un error inicializando los catálogos (probablemente las tablas aún no existen o ya están pobladas): {}",
                                        e.getMessage());
                }
        }
}


