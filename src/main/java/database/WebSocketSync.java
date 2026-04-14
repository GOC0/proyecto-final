package database;
import io.javalin.websocket.WsConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import dev.morphia.Datastore;
import io.javalin.websocket.WsMessageContext;
import logic.Formulario;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class WebSocketSync {

    private static final ObjectMapper mapper = new ObjectMapper();
    private static final Map<String, WsMessageContext> sessions = new ConcurrentHashMap<>();

    public static void configure(WsConfig ws, Datastore datastore) {

        ws.onConnect(ctx ->
                System.out.println("[WS] Cliente conectado: " + ctx.sessionId())
        );
        ws.onMessage(ctx -> {

            sessions.put(ctx.sessionId(), ctx);

            try {
                JsonNode msg = mapper.readTree(ctx.message());
                String type = msg.get("type").asText();

                if ("SYNC".equals(type)) {

                    JsonNode payload = msg.get("payload");

                    long localId = payload.has("localId")
                            ? payload.get("localId").asLong()
                            : -1L;

                    String sessionId = ctx.sessionId();

                    // 🔥 GUARDAR EN THREAD SEPARADO
                    new Thread(() -> {
                        try {

                            Formulario formulario = mapper.treeToValue(payload, Formulario.class);
                            datastore.save(formulario);

                            String ack = mapper.writeValueAsString(
                                    Map.of("type", "ACK", "localId", localId)
                            );

                            // 🔥 RECUPERAR SESIÓN SEGURA
                            WsMessageContext client = sessions.get(sessionId);

                            if (client != null) {
                                client.send(ack);
                            }

                            System.out.println("[WS] Guardado + ACK " + localId);

                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }).start();
                }

            } catch (Exception e) {
                e.printStackTrace();
            }
        });
        ws.onClose(ctx -> {
            sessions.remove(ctx.sessionId());
            // BUG 2: ctx.status() en WsCloseContext devuelve int (código de cierre WebSocket),
            // NO un HttpStatus — hay que usar ctx.status() directamente como int
            System.out.println("[WS] Desconectado: " + ctx.sessionId()
                    + " — código: " + ctx.status());
        });

        ws.onError(ctx -> {
            // BUG 3: ctx.error() puede ser null — protegido correctamente aquí
            String msg = ctx.error() != null ? ctx.error().getMessage() : "sin detalle";
            System.err.println("[WS] Error en sesión " + ctx.sessionId() + ": " + msg);
            sessions.remove(ctx.sessionId());
        });
    }
}