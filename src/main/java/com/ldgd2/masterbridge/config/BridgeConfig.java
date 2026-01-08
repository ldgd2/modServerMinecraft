package com.ldgd2.masterbridge.config;

import net.fabricmc.loader.api.FabricLoader;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class BridgeConfig {

    // ==========================================
    // CONFIGURACIÓN DEL MOD (Local)
    // ==========================================
    // Dónde escuchará el servidor HTTP interno del Mod
    public static String MOD_IP = "0.0.0.0";
    public static int MOD_PORT = 8081;

    // ==========================================
    // CONFIGURACIÓN DEL SERVER (Remoto)
    // ==========================================
    // A dónde se enviarán los eventos (API externa)
    public static String SERVER_IP = "0.0.0.0";
    public static int SERVER_PORT = 8080;
    
    // Ruta específica de la API (puedes cambiarla si tu API usa otra ruta)
    private static final String SERVER_ENDPOINT = "/api/receive";

    // Ruta del archivo de configuración
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("masterbridge.ini");

    public static void load() {
        Properties props = new Properties();

        // 1. Si no existe la config, creamos una por defecto con las claves pedidas
        if (!Files.exists(CONFIG_PATH)) {
            // Configuración del MOD (Local)
            props.setProperty("ipmod", "0.0.0.0");
            props.setProperty("portmod", "8081");

            // Configuración del SERVER (Remoto)
            props.setProperty("ipserver", "0.0.0.0"); // O la IP de tu PC/Servidor
            props.setProperty("portserver", "8080");

            save(props);
        }

        // 2. Cargamos la configuración existente
        try (InputStream input = Files.newInputStream(CONFIG_PATH)) {
            props.load(input);

            // Leer variables del MOD
            MOD_IP = props.getProperty("ipmod", "0.0.0.0");
            MOD_PORT = Integer.parseInt(props.getProperty("portmod", "8080"));

            // Leer variables del SERVER
            SERVER_IP = props.getProperty("ipserver", "localhost");
            SERVER_PORT = Integer.parseInt(props.getProperty("portserver", "3000"));

            System.out.println("[MasterBridge] Config cargada: Mod en " + MOD_IP + ":" + MOD_PORT + " -> Enviando a " + SERVER_IP + ":" + SERVER_PORT);

        } catch (IOException | NumberFormatException e) {
            System.err.println("[MasterBridge] Error cargando config, usando valores por defecto.");
            e.printStackTrace();
        }
    }

    private static void save(Properties props) {
        try (OutputStream output = Files.newOutputStream(CONFIG_PATH)) {
            props.store(output, "Configuracion MasterBridge: ipmod/portmod (Local) - ipserver/portserver (Destino)");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Método de utilidad para reconstruir la URL completa a donde enviar los datos.
     * Úsalo en tu cliente HTTP.
     * Resultado ejemplo: http://localhost:3000/api/receive
     */
    public static String getFullWebhookUrl() {
        // Si la IP del server empieza con http, la usamos tal cual, si no, le agregamos el protocolo
        String protocol = SERVER_IP.startsWith("http") ? "" : "http://";
        return String.format("%s%s:%d%s", protocol, SERVER_IP, SERVER_PORT, SERVER_ENDPOINT);
    }
}