package cl.duoc.pedidos_service.service;

import cl.duoc.pedidos_service.client.ClienteClient;
import cl.duoc.pedidos_service.client.ProductoClient;
import cl.duoc.pedidos_service.model.Pedido;
import cl.duoc.pedidos_service.repository.PedidoRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PedidoService {

    private final PedidoRepository repository;
    private final ClienteClient clienteClient;
    private final ProductoClient productoClient;

    public PedidoService(PedidoRepository repository,
                         ClienteClient clienteClient,
                         ProductoClient productoClient) {
        this.repository = repository;
        this.clienteClient = clienteClient;
        this.productoClient = productoClient;
    }

    public List<Pedido> listar() {
        return repository.findAll();
    }

    public Pedido guardar(Pedido pedido) {
        return repository.save(pedido);
    }

    public Pedido buscar(Long id) {
        return repository.findById(id).orElse(null);
    }

    public void eliminar(Long id) {
        repository.deleteById(id);
    }

    /**
     * Retorna el detalle completo de un pedido, combinando los datos del pedido
     * con la información del cliente y del producto obtenidas mediante Feign Client.
     * Si alguno de los servicios remotos (clientes-service o productos-service) no
     * está disponible o responde con error/timeout, se informa un valor de fallback
     * en vez de propagar la falla completa al llamador.
     *
     * @throws IllegalStateException si el pedido con el id dado no existe.
     */
    public Map<String, Object> obtenerDetalle(Long id) {

        // Validación explícita antes de consumir servicios remotos
        Pedido pedido = repository.findById(id)
                .orElseThrow(() -> new IllegalStateException(
                        "Pedido no encontrado con id: " + id));

        Map<String, Object> cliente = obtenerClienteSeguro(pedido.getClienteId());
        Map<String, Object> producto = obtenerProductoSeguro(pedido.getProductoId());

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("pedido",   pedido);
        respuesta.put("cliente",  cliente);
        respuesta.put("producto", producto);

        return respuesta;
    }

    // ── llamadas remotas con manejo de errores/timeout ──────────────────────────

    private Map<String, Object> obtenerClienteSeguro(Long clienteId) {
        try {
            return clienteClient.obtenerCliente(clienteId);
        } catch (Exception ex) {
            // clientes-service no disponible, con timeout o el cliente no existe:
            // se informa el error sin interrumpir la respuesta del pedido.
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("error", "No se pudo obtener el cliente id " + clienteId
                    + ": " + ex.getMessage());
            return fallback;
        }
    }

    private Map<String, Object> obtenerProductoSeguro(Long productoId) {
        try {
            return productoClient.obtenerProducto(productoId);
        } catch (Exception ex) {
            // productos-service no disponible, con timeout o el producto no existe:
            // se informa el error sin interrumpir la respuesta del pedido.
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("error", "No se pudo obtener el producto id " + productoId
                    + ": " + ex.getMessage());
            return fallback;
        }
    }
}
