package com.ldgd2.masterbridge.http;

import com.ldgd2.masterbridge.config.BridgeConfig;
import com.google.gson.Gson;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class WebhookClient {
    // Cliente HTTP optimizado para Java 21
    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    
    private static final Gson gson = new Gson();

    public static void sendEvent(String eventType, Map<String, Object> data) {
        // Obtener la URL del webhook desde la configuración
        String webhookUrl = BridgeConfig.getFullWebhookUrl();
        
        // Verificar que la URL no esté vacía
        if (webhookUrl == null || webhookUrl.isEmpty()) return;

        // Añadir metadatos
        data.put("event_type", eventType);
        data.put("timestamp", System.currentTimeMillis());

        // Convertir mapa a JSON string
        String jsonBody = gson.toJson(data);

        // Construir la petición POST
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(webhookUrl))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        // Enviar de forma asíncrona (sin detener el servidor)
        CompletableFuture.runAsync(() -> {
            try {
                client.send(request, HttpResponse.BodyHandlers.ofString());
            } catch (Exception e) {
                System.err.println("[MasterBridge] Error enviando webhook: " + e.getMessage());
            }
        });
    }
}