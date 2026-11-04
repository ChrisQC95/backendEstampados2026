package mype_backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mype_backend.dto.DespachoEstadoRequest;
import mype_backend.dto.DespachoCandidatoDTO;
import mype_backend.dto.DespachoUbicacionRequest;
import mype_backend.dto.DespachoPlanRequest;
import mype_backend.dto.DespachoRutaDTO;
import mype_backend.dto.TransportistaKpiDTO;
import mype_backend.entity.Conductor;
import mype_backend.entity.DespachoEvento;
import mype_backend.entity.DespachoRuta;
import mype_backend.entity.DespachoRutaPedido;
import mype_backend.entity.PedidoTienda;
import mype_backend.entity.Usuario;
import mype_backend.entity.Vehiculo;
import mype_backend.repository.ConductorRepository;
import mype_backend.repository.DespachoRutaRepository;
import mype_backend.repository.DespachoRutaPedidoRepository;
import mype_backend.repository.PedidoTiendaRepository;
import mype_backend.repository.ProductoServicioRepository;
import mype_backend.repository.UsuarioRepository;
import mype_backend.repository.VehiculoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DespachoService {
    private static final List<String> RUTAS_ABIERTAS = List.of("PLANIFICADA", "EN_RUTA");
    private static final Set<String> ESTADOS_PARADA_CERRADOS = Set.of("ENTREGADO", "INCIDENCIA", "REPROGRAMADO");

    private final DespachoRutaRepository rutas;
    private final PedidoTiendaRepository pedidos;
    private final ProductoServicioRepository productos;
    private final VehiculoRepository vehiculos;
    private final ConductorRepository conductores;
    private final UsuarioRepository usuarios;
    private final EmpresaCompartidaService empresa;
    private final CodigoConformidadService codigoConformidadService;
    private final TransportistaKpiService transportistaKpis;
    private final ObjectMapper mapper = new ObjectMapper();
    private final RestClient routingClient;
    private final String routingBaseUrl;

    public DespachoService(
            DespachoRutaRepository rutas,
            PedidoTiendaRepository pedidos,
            ProductoServicioRepository productos,
            VehiculoRepository vehiculos,
            ConductorRepository conductores,
            UsuarioRepository usuarios,
            EmpresaCompartidaService empresa,
            CodigoConformidadService codigoConformidadService,
            TransportistaKpiService transportistaKpis,
            @Value("${app.routing.osrm-base-url:http://localhost:5000}") String routingBaseUrl) {
        this.rutas = rutas;
        this.pedidos = pedidos;
        this.productos = productos;
        this.vehiculos = vehiculos;
        this.conductores = conductores;
        this.usuarios = usuarios;
        this.empresa = empresa;
        this.codigoConformidadService = codigoConformidadService;
        this.transportistaKpis = transportistaKpis;
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(20));
        this.routingClient = RestClient.builder().requestFactory(requestFactory).build();
        this.routingBaseUrl = routingBaseUrl.replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public List<DespachoCandidatoDTO> candidatos(Jwt jwt) {
        validarPersonal(usuario(jwt));
        return pedidos.findCandidatosDespacho().stream()
                .map(p -> {
                    BigDecimal weight = pesoPedidoSiCompleto(p);
                    String reason = p.getLatitudEntrega() == null || p.getLongitudEntrega() == null
                            ? "Falta registrar la ubicación exacta de entrega."
                            : weight == null ? "Falta registrar el peso de uno o más productos del pedido." : null;
                    return new DespachoCandidatoDTO(p.getId(), p.getCodigo(), p.getEstadoEntrega(), p.getNombreCliente(),
                            p.getTelefonoCliente(), p.getDireccionEntrega(), p.getUbigeoEntrega(), p.getLatitudEntrega(),
                            p.getLongitudEntrega(), weight, reason == null, reason);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DespachoRutaDTO> listarRutas(Jwt jwt) {
        validarPersonal(usuario(jwt));
        Long usuarioEmpresaId = empresa.getUsuarioEmpresaId();
        return rutas.findByUsuarioIdOrderByPlanificadaEnDesc(usuarioEmpresaId).stream().map(this::toDto).toList();
    }

    @Transactional
    public DespachoRutaDTO planificar(Jwt jwt, DespachoPlanRequest request) {
        Usuario actor = usuario(jwt);
        validarPersonal(actor);
        Long tenantId = empresa.getUsuarioEmpresaId();
        if (request.pedidoIds().stream().distinct().count() != request.pedidoIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La selección contiene pedidos duplicados.");
        }
        Vehiculo vehiculo = vehiculos.findById(request.vehiculoId())
                .filter(v -> tenantId.equals(v.getUsuarioId()) && Boolean.TRUE.equals(v.getActivo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "El vehículo no existe, no está activo o no pertenece a la empresa."));
        if (vehiculo.getCapacidadCargaKg() == null || vehiculo.getCapacidadCargaKg().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registra una capacidad máxima en kg para el vehículo antes de asignar pedidos.");
        }
        Conductor conductor = conductores.findById(request.conductorId())
                .filter(c -> tenantId.equals(c.getUsuarioId()) && Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "El conductor no existe, no está activo o no pertenece a la empresa."));
        validarCuentaTransportistaVinculada(conductor);
        if (rutas.existsByUsuarioIdAndVehiculoIdAndEstadoIn(tenantId, vehiculo.getId(), RUTAS_ABIERTAS)
                || rutas.existsByUsuarioIdAndConductorIdAndEstadoIn(tenantId, conductor.getId(), RUTAS_ABIERTAS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El vehículo o el conductor ya tiene una ruta planificada o en curso.");
        }

        List<PedidoTienda> seleccion = new ArrayList<>();
        for (Long id : request.pedidoIds()) {
            PedidoTienda pedido = pedidos.findByIdForUpdate(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró uno de los pedidos seleccionados."));
            if (pedido.getVentaId() == null || !Set.of("TERMINADO", "FACTURADO").contains(upper(pedido.getEstadoFacturacion()))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se pueden despachar pedidos ya facturados.");
            }
            if (!Set.of("PENDIENTE_DESPACHO", "INCIDENCIA", "REPROGRAMADO").contains(upper(pedido.getEstadoEntrega()))
                    || pedido.getDespachoActualId() != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El pedido " + pedido.getCodigo() + " ya está asignado o no está disponible para despacho.");
            }
            if (pedido.getLatitudEntrega() == null || pedido.getLongitudEntrega() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El pedido " + pedido.getCodigo() + " no tiene ubicación exacta de entrega.");
            }
            if (pedido.getPago() == null || !"APROBADO".equals(upper(pedido.getPago().getEstado()))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El pedido " + pedido.getCodigo() + " no tiene el pago aprobado.");
            }
            if (pedido.getCodigoConformidad() == null || pedido.getCodigoConformidad().isBlank()) {
                pedido.setCodigoConformidad(codigoConformidadService.generar());
            }
            pesoPedido(pedido);
            seleccion.add(pedido);
        }

        BigDecimal pesoTotal = seleccion.stream().map(this::pesoPedido).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(3, RoundingMode.HALF_UP);
        if (pesoTotal.compareTo(vehiculo.getCapacidadCargaKg()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La carga estimada (" + pesoTotal + " kg) supera la capacidad del vehículo (" + vehiculo.getCapacidadCargaKg() + " kg).");
        }

        OrdenRuta optimizada = optimizar(request, seleccion);
        DespachoRuta ruta = DespachoRuta.builder()
                .usuarioId(tenantId)
                .vehiculoId(vehiculo.getId())
                .conductorId(conductor.getId())
                .estado("PLANIFICADA")
                .origenDireccion(request.origenDireccion().trim())
                .origenLatitud(request.origenLatitud())
                .origenLongitud(request.origenLongitud())
                .pesoTotalKg(pesoTotal)
                .distanciaMetros(optimizada.distanciaMetros())
                .duracionSegundos(optimizada.duracionSegundos())
                .rutaGeojson(optimizada.geoJson())
                .proveedorRuteo("OSRM")
                .build();

        for (int index = 0; index < optimizada.pedidoIdsOrdenados().size(); index++) {
            Long pedidoOrdenadoId = optimizada.pedidoIdsOrdenados().get(index);
            PedidoTienda pedido = seleccion.stream().filter(p -> p.getId().equals(pedidoOrdenadoId)).findFirst().orElseThrow();
            ruta.agregarParada(DespachoRutaPedido.builder()
                    .pedidoTiendaId(pedido.getId())
                    .secuencia(index + 1)
                    .estado("ASIGNADO")
                    .build());
            pedido.setEstadoEntrega("ASIGNADO");
            pedido.setDespachoActualId(null); // se vincula después de persistir y obtener el ID de la ruta
        }
        ruta.registrarEvento(evento(actor.getId(), "RUTA_PLANIFICADA", null, null, "PLANIFICADA",
                "Ruta creada con " + seleccion.size() + " pedidos; peso estimado " + pesoTotal + " kg."));
        DespachoRuta saved = rutas.saveAndFlush(ruta);
        for (PedidoTienda pedido : seleccion) pedido.setDespachoActualId(saved.getId());
        pedidos.saveAll(seleccion);
        return toDto(saved);
    }

    @Transactional
    public DespachoRutaDTO iniciar(Long id, Jwt jwt) {
        Usuario actor = usuario(jwt);
        validarPersonal(actor);
        DespachoRuta ruta = rutaForUpdate(id);
        return iniciarRuta(ruta, actor.getId());
    }

    @Transactional(readOnly = true)
    public List<DespachoRutaDTO> listarRutasTransportista(Jwt jwt) {
        TransportistaContext context = transportista(jwt);
        return rutas.findByConductorIdOrderByPlanificadaEnDesc(context.conductor().getId()).stream()
                .filter(ruta -> context.conductor().getUsuarioId().equals(ruta.getUsuarioId()))
                .map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public TransportistaKpiDTO kpisTransportista(Jwt jwt) {
        TransportistaContext context = transportista(jwt);
        return transportistaKpis.obtener(context.conductor().getId());
    }

    @Transactional
    public DespachoRutaDTO iniciarTransportista(Long id, Jwt jwt) {
        TransportistaContext context = transportista(jwt);
        DespachoRuta ruta = rutaForTransportistaUpdate(id, context.conductor());
        return iniciarRuta(ruta, context.usuario().getId());
    }

    private DespachoRutaDTO iniciarRuta(DespachoRuta ruta, Long actorId) {
        if (!"PLANIFICADA".equals(ruta.getEstado())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se puede iniciar una ruta planificada.");
        ruta.setEstado("EN_RUTA");
        ruta.setInicioEn(OffsetDateTime.now());
        for (DespachoRutaPedido parada : ruta.getParadas()) {
            PedidoTienda pedido = pedidoAsignado(parada, ruta);
            parada.setEstado("EN_RUTA");
            pedido.setEstadoEntrega("EN_RUTA");
            pedidos.save(pedido);
        }
        ruta.registrarEvento(evento(actorId, "SALIDA_ALMACEN", null, "PLANIFICADA", "EN_RUTA", "Inicio de ruta registrado."));
        return toDto(ruta);
    }

    @Transactional
    public DespachoRutaDTO actualizarParada(Long rutaId, Long pedidoId, Jwt jwt, DespachoEstadoRequest request) {
        Usuario actor = usuario(jwt);
        validarPersonal(actor);
        DespachoRuta ruta = rutaForUpdate(rutaId);
        return actualizarParada(ruta, pedidoId, actor.getId(), request, false);
    }

    @Transactional
    public DespachoRutaDTO actualizarParadaTransportista(Long rutaId, Long pedidoId, Jwt jwt, DespachoEstadoRequest request) {
        TransportistaContext context = transportista(jwt);
        DespachoRuta ruta = rutaForTransportistaUpdate(rutaId, context.conductor());
        return actualizarParada(ruta, pedidoId, context.usuario().getId(), request, true);
    }

    private DespachoRutaDTO actualizarParada(DespachoRuta ruta, Long pedidoId, Long actorId,
            DespachoEstadoRequest request, boolean requireConformityCode) {
        if (!"EN_RUTA".equals(ruta.getEstado())) throw new ResponseStatusException(HttpStatus.CONFLICT, "La ruta no está en curso.");
        String nuevoEstado = upper(request.estado());
        if (!Set.of("ENTREGADO", "INCIDENCIA", "REPROGRAMADO").contains(nuevoEstado)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El estado de parada debe ser ENTREGADO, INCIDENCIA o REPROGRAMADO.");
        }
        DespachoRutaPedido parada = ruta.getParadas().stream().filter(s -> s.getPedidoTiendaId().equals(pedidoId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El pedido no pertenece a esta ruta."));
        if (ESTADOS_PARADA_CERRADOS.contains(upper(parada.getEstado()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La parada ya fue cerrada; crea una nueva ruta si debe reprogramarse.");
        }
        PedidoTienda pedido = pedidoAsignado(parada, ruta);
        if (requireConformityCode && "ENTREGADO".equals(nuevoEstado)
                && !coincideCodigoConformidad(pedido.getCodigoConformidad(), request.codigoConformidad())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código de conformidad no coincide con el pedido.");
        }
        String anterior = parada.getEstado();
        parada.setEstado(nuevoEstado);
        parada.setObservacion(blankToNull(request.observacion()));
        if ("ENTREGADO".equals(nuevoEstado)) parada.setEntregadoEn(OffsetDateTime.now());
        pedido.setEstadoEntrega(nuevoEstado);
        ruta.registrarEvento(evento(actorId, "ESTADO_PARADA", pedidoId, anterior, nuevoEstado, request.observacion()));
        if ("ENTREGADO".equals(nuevoEstado)) transportistaKpis.recalcular(ruta.getConductorId());
        cerrarRutaSiCorresponde(ruta, actorId);
        return toDto(ruta);
    }

    @Transactional
    public DespachoRutaDTO cancelar(Long id, Jwt jwt, String motivo) {
        Usuario actor = usuario(jwt);
        validarPersonal(actor);
        DespachoRuta ruta = rutaForUpdate(id);
        if (!"PLANIFICADA".equals(ruta.getEstado())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Una ruta en curso o ya finalizada no se puede cancelar desde la bandeja.");
        ruta.setEstado("CANCELADA");
        for (DespachoRutaPedido parada : ruta.getParadas()) {
            parada.setEstado("CANCELADA");
            PedidoTienda pedido = pedidoAsignado(parada, ruta);
            pedido.setEstadoEntrega("PENDIENTE_DESPACHO");
            pedido.setDespachoActualId(null);
            pedidos.save(pedido);
        }
        ruta.registrarEvento(evento(actor.getId(), "RUTA_CANCELADA", null, "PLANIFICADA", "CANCELADA", motivo));
        return toDto(ruta);
    }

    @Transactional
    public DespachoCandidatoDTO actualizarUbicacion(Long pedidoId, Jwt jwt, DespachoUbicacionRequest request) {
        validarPersonal(usuario(jwt));
        PedidoTienda pedido = pedidoDisponibleParaCorreccion(pedidoId);
        if (request.latitud() == null || request.longitud() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Marca el punto exacto del almacén o destino en el mapa.");
        }
        pedido.setDireccionEntrega(request.direccion().trim());
        pedido.setUbigeoEntrega(request.ubigeo());
        pedido.setReferenciaEntrega(blankToNull(request.referencia()));
        pedido.setLatitudEntrega(request.latitud());
        pedido.setLongitudEntrega(request.longitud());
        if (pedido.getVentaId() != null) pedido.setEstadoEntrega("PENDIENTE_DESPACHO");
        return candidato(pedido);
    }

    @Transactional
    public DespachoCandidatoDTO completarPesos(Long pedidoId, Jwt jwt) {
        validarPersonal(usuario(jwt));
        PedidoTienda pedido = pedidoDisponibleParaCorreccion(pedidoId);
        for (var item : pedido.getItems()) {
            if (item.getPesoUnitarioKgSnapshot() != null) continue;
            if (item.getProductoServicioId() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "No se pudo vincular el producto del pedido " + pedido.getCodigo() + " con el catálogo.");
            }
            var producto = productos.findById(item.getProductoServicioId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "No existe el producto del pedido " + pedido.getCodigo() + " en el catálogo."));
            if (producto.getPesoUnitarioKg() == null || producto.getPesoUnitarioKg().signum() <= 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Registra primero el peso en el producto " + producto.getNombre() + ".");
            }
            item.setPesoUnitarioKgSnapshot(producto.getPesoUnitarioKg());
        }
        return candidato(pedido);
    }

    private DespachoCandidatoDTO candidato(PedidoTienda pedido) {
        BigDecimal weight = pesoPedidoSiCompleto(pedido);
        String reason = pedido.getLatitudEntrega() == null || pedido.getLongitudEntrega() == null
                ? "Falta registrar la ubicación exacta de entrega."
                : weight == null ? "Falta registrar el peso de uno o más productos del pedido." : null;
        return new DespachoCandidatoDTO(pedido.getId(), pedido.getCodigo(), pedido.getEstadoEntrega(),
                pedido.getNombreCliente(), pedido.getTelefonoCliente(), pedido.getDireccionEntrega(), pedido.getUbigeoEntrega(),
                pedido.getLatitudEntrega(), pedido.getLongitudEntrega(), weight, reason == null, reason);
    }

    private PedidoTienda pedidoDisponibleParaCorreccion(Long id) {
        PedidoTienda pedido = pedidos.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró el pedido."));
        if (pedido.getVentaId() == null || pedido.getDespachoActualId() != null
                || !Set.of("DATOS_INCOMPLETOS", "PENDIENTE_DESPACHO", "INCIDENCIA", "REPROGRAMADO").contains(upper(pedido.getEstadoEntrega()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El pedido no está disponible para corregir datos de despacho.");
        }
        return pedido;
    }

    private void cerrarRutaSiCorresponde(DespachoRuta ruta, Long actorId) {
        if (ruta.getParadas().stream().allMatch(p -> ESTADOS_PARADA_CERRADOS.contains(upper(p.getEstado())))) {
            boolean todasEntregadas = ruta.getParadas().stream().allMatch(p -> "ENTREGADO".equals(upper(p.getEstado())));
            String nuevoEstadoRuta = todasEntregadas ? "COMPLETADA" : "CON_INCIDENCIAS";
            String anterior = ruta.getEstado();
            ruta.setEstado(nuevoEstadoRuta);
            ruta.setFinEn(OffsetDateTime.now());
            for (DespachoRutaPedido parada : ruta.getParadas()) {
                if (!"ENTREGADO".equals(upper(parada.getEstado()))) {
                    PedidoTienda pedido = pedidoAsignado(parada, ruta);
                    pedido.setDespachoActualId(null);
                    pedidos.save(pedido);
                }
            }
            ruta.registrarEvento(evento(actorId, "FIN_RUTA", null, anterior, nuevoEstadoRuta,
                    todasEntregadas ? "Todas las entregas fueron conformadas." : "Ruta cerrada con pedidos pendientes de reprogramación."));
        }
    }

    private OrdenRuta optimizar(DespachoPlanRequest request, List<PedidoTienda> ordenes) {
        List<PedidoTienda> entrada = new ArrayList<>(ordenes);
        entrada.sort(Comparator.comparing(PedidoTienda::getId));
        List<String> coordinates = new ArrayList<>();
        coordinates.add(coord(request.origenLongitud(), request.origenLatitud()));
        for (PedidoTienda pedido : entrada) coordinates.add(coord(pedido.getLongitudEntrega(), pedido.getLatitudEntrega()));
        String path = String.join(";", coordinates);
        JsonNode matrixResult;
        try {
            String response = routingClient.get().uri(URI.create(routingBaseUrl + "/table/v1/driving/" + path + "?annotations=distance"))
                    .retrieve().body(String.class);
            matrixResult = mapper.readTree(response);
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "El proveedor de rutas respondió HTTP " + ex.getStatusCode().value() + " al calcular las distancias. Revisa las coordenadas de entrega y el servicio OSRM.", ex);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo conectar con OSRM para calcular las distancias (" + ex.getClass().getSimpleName() + "). Verifica la conexión del backend o configura OSRM_BASE_URL.", ex);
        }
        JsonNode matrix = matrixResult == null ? null : matrixResult.path("distances");
        if (matrix == null || !matrix.isArray() || matrix.size() != coordinates.size()
                || !"Ok".equals(matrixResult.path("code").asText())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "El servicio de rutas no encontró una ruta vial para todos los puntos seleccionados.");
        }
        double[][] distances = new double[coordinates.size()][coordinates.size()];
        for (int row = 0; row < coordinates.size(); row++) {
            JsonNode values = matrix.get(row);
            if (!values.isArray() || values.size() != coordinates.size()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "El servicio de rutas devolvió una matriz de distancias incompleta.");
            }
            for (int column = 0; column < coordinates.size(); column++) {
                distances[row][column] = values.get(column).isNumber() ? values.get(column).asDouble() : Double.POSITIVE_INFINITY;
            }
        }

        List<Integer> stopIndexes = orderShortestDistance(distances);
        List<Long> orderIds = stopIndexes.stream().map(index -> entrada.get(index - 1).getId()).toList();
        List<String> orderedCoordinates = new ArrayList<>();
        orderedCoordinates.add(coordinates.get(0));
        stopIndexes.forEach(index -> orderedCoordinates.add(coordinates.get(index)));
        orderedCoordinates.add(coordinates.get(0));
        String routeCoordinates = String.join(";", orderedCoordinates);
        JsonNode routeResult;
        try {
            String response = routingClient.get().uri(URI.create(routingBaseUrl + "/route/v1/driving/" + routeCoordinates
                    + "?overview=full&geometries=geojson&steps=false")).retrieve().body(String.class);
            routeResult = mapper.readTree(response);
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "El proveedor de rutas respondió HTTP " + ex.getStatusCode().value() + " al dibujar el recorrido. Revisa las coordenadas de entrega y el servicio OSRM.", ex);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo conectar con OSRM para dibujar el recorrido (" + ex.getClass().getSimpleName() + "). Verifica la conexión del backend o configura OSRM_BASE_URL.", ex);
        }
        JsonNode routeList = routeResult == null ? null : routeResult.path("routes");
        if (routeList == null || !routeList.isArray() || routeList.isEmpty() || !"Ok".equals(routeResult.path("code").asText())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "El servicio de rutas no pudo conectar todos los puntos seleccionados.");
        }
        JsonNode route = routeList.get(0);
        JsonNode geometry = route.path("geometry");
        if (geometry.isMissingNode() || !geometry.has("coordinates")) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "El servicio de rutas no devolvió la geometría vial.");
        }
        return new OrdenRuta(orderIds, route.path("distance").asLong(), route.path("duration").asLong(), geometry.toString());
    }

    /** Exact shortest permutation through <= 8 stops; nearest-neighbour + 2-opt above that size. */
    private List<Integer> orderShortestDistance(double[][] distance) {
        int stops = distance.length - 1;
        if (stops <= 8) {
            BestOrder best = new BestOrder(Double.POSITIVE_INFINITY, List.of());
            shortestPermutation(distance, 0, new boolean[distance.length], new ArrayList<>(), 0d, best);
            if (best.order().size() != stops) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "No se pudo construir una secuencia de entregas conectada.");
            return best.order();
        }

        List<Integer> order = new ArrayList<>();
        boolean[] visited = new boolean[distance.length];
        int current = 0;
        for (int n = 0; n < stops; n++) {
            int nearest = -1;
            double min = Double.POSITIVE_INFINITY;
            for (int candidate = 1; candidate < distance.length; candidate++) {
                if (!visited[candidate] && distance[current][candidate] < min) {
                    nearest = candidate;
                    min = distance[current][candidate];
                }
            }
            if (nearest < 0 || !Double.isFinite(min)) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Uno de los destinos no se puede conectar por carretera.");
            order.add(nearest);
            visited[nearest] = true;
            current = nearest;
        }
        improveTwoOpt(distance, order);
        return order;
    }

    private void shortestPermutation(double[][] d, int current, boolean[] visited, List<Integer> order, double length, BestOrder best) {
        if (order.size() == d.length - 1) {
            double total = length + d[current][0];
            if (total < best.distance()) {
                best.distance = total;
                best.order = List.copyOf(order);
            }
            return;
        }
        if (length >= best.distance()) return;
        for (int next = 1; next < d.length; next++) {
            double leg = d[current][next];
            if (visited[next] || !Double.isFinite(leg)) continue;
            visited[next] = true;
            order.add(next);
            shortestPermutation(d, next, visited, order, length + leg, best);
            order.remove(order.size() - 1);
            visited[next] = false;
        }
    }

    private void improveTwoOpt(double[][] d, List<Integer> order) {
        boolean improved = true;
        int passes = 0;
        while (improved && passes++ < 100) {
            improved = false;
            for (int left = 0; left < order.size() - 1; left++) {
                for (int right = left + 1; right < order.size(); right++) {
                    int before = left == 0 ? 0 : order.get(left - 1);
                    int first = order.get(left);
                    int last = order.get(right);
                    int after = right == order.size() - 1 ? 0 : order.get(right + 1);
                    double oldEdges = d[before][first] + d[last][after];
                    double newEdges = d[before][last] + d[first][after];
                    if (Double.isFinite(newEdges) && newEdges + 0.001 < oldEdges) {
                        java.util.Collections.reverse(order.subList(left, right + 1));
                        improved = true;
                    }
                }
            }
        }
    }

    private BigDecimal pesoPedido(PedidoTienda pedido) {
        if (pedido.getItems() == null || pedido.getItems().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El pedido " + pedido.getCodigo() + " no tiene detalle de productos.");
        }
        BigDecimal weight = BigDecimal.ZERO;
        for (var item : pedido.getItems()) {
            if (item.getPesoUnitarioKgSnapshot() == null || item.getPesoUnitarioKgSnapshot().signum() <= 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Registra el peso de cada producto del pedido " + pedido.getCodigo() + " y actualiza el catálogo antes de asignarlo.");
            }
            weight = weight.add(item.getPesoUnitarioKgSnapshot().multiply(BigDecimal.valueOf(item.getCantidad())));
        }
        return weight.setScale(3, RoundingMode.HALF_UP);
    }

    private BigDecimal pesoPedidoSiCompleto(PedidoTienda pedido) {
        if (pedido.getItems() == null || pedido.getItems().isEmpty()) return null;
        BigDecimal weight = BigDecimal.ZERO;
        for (var item : pedido.getItems()) {
            if (item.getPesoUnitarioKgSnapshot() == null || item.getPesoUnitarioKgSnapshot().signum() <= 0) return null;
            weight = weight.add(item.getPesoUnitarioKgSnapshot().multiply(BigDecimal.valueOf(item.getCantidad())));
        }
        return weight.setScale(3, RoundingMode.HALF_UP);
    }

    private DespachoRutaDTO toDto(DespachoRuta ruta) {
        Vehiculo vehiculo = vehiculos.findById(ruta.getVehiculoId()).orElse(null);
        Conductor conductor = conductores.findById(ruta.getConductorId()).orElse(null);
        Map<Long, DespachoRutaPedido> uniqueStops = new LinkedHashMap<>();
        ruta.getParadas().stream()
                .sorted(Comparator.comparing(DespachoRutaPedido::getSecuencia,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(stop -> uniqueStops.putIfAbsent(stop.getPedidoTiendaId(), stop));
        List<DespachoRutaDTO.Parada> stops = uniqueStops.values().stream()
                .map(s -> pedidos.findById(s.getPedidoTiendaId()).map(p -> new DespachoRutaDTO.Parada(
                        p.getId(), p.getCodigo(), s.getSecuencia(), s.getEstado(), p.getNombreCliente(),
                        p.getTelefonoCliente(), p.getDireccionEntrega(), p.getUbigeoEntrega(), p.getLatitudEntrega(),
                        p.getLongitudEntrega(), pesoPedido(p), s.getObservacion(), s.getEntregadoEn())).orElse(null))
                .filter(java.util.Objects::nonNull).toList();
        List<DespachoRutaDTO.Evento> events = ruta.getEventos().stream()
                .sorted(Comparator.comparing(DespachoEvento::getCreadoEn,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(e -> new DespachoRutaDTO.Evento(e.getId(), e.getPedidoTiendaId(), e.getTipoEvento(),
                        e.getEstadoAnterior(), e.getEstadoNuevo(), e.getDetalle(), e.getCreadoEn())).toList();
        return new DespachoRutaDTO(ruta.getId(), ruta.getEstado(), ruta.getVehiculoId(), vehiculo == null ? "—" : vehiculo.getPlaca(),
                ruta.getConductorId(), conductor == null ? "—" : conductor.getNombreCompleto(), ruta.getOrigenDireccion(),
                ruta.getOrigenLatitud(), ruta.getOrigenLongitud(), ruta.getPesoTotalKg(), ruta.getDistanciaMetros(),
                ruta.getDuracionSegundos(), ruta.getProveedorRuteo(), ruta.getRutaGeojson(), ruta.getPlanificadaEn(),
                ruta.getInicioEn(), ruta.getFinEn(), stops, events);
    }

    private PedidoTienda pedidoAsignado(DespachoRutaPedido parada, DespachoRuta ruta) {
        PedidoTienda pedido = pedidos.findByIdForUpdate(parada.getPedidoTiendaId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El pedido asociado a la parada ya no existe."));
        if (!ruta.getId().equals(pedido.getDespachoActualId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La asignación del pedido cambió; actualiza la vista.");
        }
        return pedido;
    }

    private DespachoRuta rutaForUpdate(Long id) {
        DespachoRuta ruta = rutas.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la ruta."));
        if (!empresa.getUsuarioEmpresaId().equals(ruta.getUsuarioId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la ruta.");
        return ruta;
    }

    private DespachoRuta rutaForTransportistaUpdate(Long id, Conductor conductor) {
        DespachoRuta ruta = rutas.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la ruta."));
        if (!conductor.getId().equals(ruta.getConductorId()) || !conductor.getUsuarioId().equals(ruta.getUsuarioId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la ruta asignada a este transportista.");
        }
        return ruta;
    }

    private TransportistaContext transportista(Jwt jwt) {
        Usuario actor = usuario(jwt);
        if (actor.getRol() == null || !"TRANSPORTISTA".equals(actor.getRol().getCodigo())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El portal está reservado para usuarios TRANSPORTISTA.");
        }
        Conductor conductor = conductores.findByTransportistaUsuarioId(actor.getId())
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Tu cuenta aún no está vinculada a un conductor activo. Contacta al administrador."));
        return new TransportistaContext(actor, conductor);
    }

    private void validarCuentaTransportistaVinculada(Conductor conductor) {
        if (conductor.getTransportistaUsuarioId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vincula una cuenta activa con rol TRANSPORTISTA al conductor antes de asignarle una ruta.");
        }
        usuarios.findById(conductor.getTransportistaUsuarioId())
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .filter(u -> u.getRol() != null && "TRANSPORTISTA".equals(u.getRol().getCodigo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "La cuenta vinculada al conductor está inactiva o ya no tiene el rol TRANSPORTISTA."));
    }

    private boolean coincideCodigoConformidad(String almacenado, String ingresado) {
        if (almacenado == null || ingresado == null || ingresado.isBlank()) return false;
        return MessageDigest.isEqual(almacenado.getBytes(StandardCharsets.UTF_8),
                ingresado.trim().toUpperCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }

    private Usuario usuario(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token inválido.");
        return usuarios.findByFirebaseUid(jwt.getSubject()).filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuario no autorizado."));
    }

    private void validarPersonal(Usuario actor) {
        Integer roleId = actor.getRol() == null ? null : actor.getRol().getId();
        if (roleId == null || roleId < 1 || roleId > 6) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo el personal interno puede gestionar despachos.");
    }

    private DespachoEvento evento(Long actorId, String type, Long pedidoId, String anterior, String nuevo, String detail) {
        return DespachoEvento.builder().actorUsuarioId(actorId).tipoEvento(type).pedidoTiendaId(pedidoId)
                .estadoAnterior(anterior).estadoNuevo(nuevo).detalle(blankToNull(detail)).build();
    }

    private static String coord(BigDecimal longitude, BigDecimal latitude) { return longitude.toPlainString() + "," + latitude.toPlainString(); }
    private static String upper(String value) { return value == null ? "" : value.toUpperCase(java.util.Locale.ROOT); }
    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private record OrdenRuta(List<Long> pedidoIdsOrdenados, Long distanciaMetros, Long duracionSegundos, String geoJson) {}
    private record TransportistaContext(Usuario usuario, Conductor conductor) {}
    private static final class BestOrder {
        private double distance;
        private List<Integer> order;
        private BestOrder(double distance, List<Integer> order) { this.distance = distance; this.order = order; }
        private double distance() { return distance; }
        private List<Integer> order() { return order; }
    }
}
