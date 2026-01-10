package com.ldgd2.masterbridge.utils;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ResourcePackManager {

    private static final String PACK_DIR = "world/datapack/resource/admin/";
    private static final String OUTPUT_PACK = "admin_skin_pack.zip";
    private static byte[] currentHash = null;
    private static String currentUrl = "";

    public static void init(int port) {
        // 1. Verificar directorio
        File sourceDir = new File(PACK_DIR);
        if (!sourceDir.exists()) {
            if (sourceDir.mkdirs()) {
                System.out.println("[MasterBridge] Directorio de skins creado en: " + sourceDir.getAbsolutePath());
            } else {
                System.err.println("[MasterBridge] ERROR: No se pudo crear el directorio de skins: " + sourceDir.getAbsolutePath());
            }
        }
        
        // Ensure README exists
        File readme = new File(sourceDir, "README.txt");
        if (!readme.exists()) {
             try (java.io.FileWriter fw = new java.io.FileWriter(readme)) {
                 fw.write("=== MasterBridge Custom Skins ===\n");
                 fw.write("Coloca tu skin (archivo .png) en esta carpeta.\n");
                 fw.write("Ejemplo: mi_skin.png\n");
                 fw.write("El mod seleccionará una skin aleatoria de esta carpeta para el Administrator NPC.\n");
             } catch (IOException e) {
                 e.printStackTrace();
             }
        }
        
        regeneratePack(port);
    }

    public static void regeneratePack(int port) {
         // 2. Buscar PNGs
        File sourceDir = new File(PACK_DIR);
        File[] files = sourceDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".png"));
        
        if (files == null || files.length == 0) {
            System.out.println("[MasterBridge] ⚠ No se encontraron skins (.png) en " + sourceDir.getAbsolutePath());
            System.out.println("[MasterBridge] El Resource Pack no se generará por ahora.");
            return;
        }

        // 3. Elegir Skin Random
        File selectedSkin = files[new Random().nextInt(files.length)];
        System.out.println("[MasterBridge] Skin seleccionada para el pack: " + selectedSkin.getName());

        // 4. Crear ZIP
        try {
            createResourcePack(selectedSkin);
            currentUrl = "http://127.0.0.1:" + port + "/pack.zip"; 
            System.out.println("[MasterBridge] Resource Pack generado y listo en: " + currentUrl);
        } catch (Exception e) {
            System.err.println("[MasterBridge] ERROR CRÍTICO generando Resource Pack:");
            e.printStackTrace();
        }
    }

    public static void sendPack(ServerPlayerEntity player) {
        if (currentUrl.isEmpty()) {
            // No pack available, don't spam error but maybe log once
            return;
        }
        
        String hashStr = "";
        if (currentHash != null) {
            StringBuilder sb = new StringBuilder();
            for (byte b : currentHash) sb.append(String.format("%02x", b));
            hashStr = sb.toString();
        }

        // 1.21.1: Usamos el paquete directo para asegurar compatibilidad
        try {
            java.util.UUID packId = java.util.UUID.nameUUIDFromBytes("masterbridge_skins".getBytes());
            
            // ResourcePackSendS2CPacket(UUID id, String url, String hash, boolean required, Optional<Text> prompt)
            net.minecraft.network.packet.s2c.common.ResourcePackSendS2CPacket packet = 
                new net.minecraft.network.packet.s2c.common.ResourcePackSendS2CPacket(
                    packId, 
                    currentUrl, 
                    hashStr, 
                    true, // Required = true fuerza la descarga o kick (cuidado con esto en production)
                    java.util.Optional.of(Text.literal("§c⚠ §lDESCARGANDO RECURSOS DEL EVENTO §c⚠\n§7Se aplicarán texturas personalizadas."))
                );
            
            player.networkHandler.sendPacket(packet);
            
        } catch (Exception e) {
             System.out.println("Error enviando ResourcePack: " + e.getMessage());
             e.printStackTrace();
        }
    }

    private static void createResourcePack(File skinFile) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(OUTPUT_PACK))) {
            // A. pack.mcmeta
            ZipEntry metaEntry = new ZipEntry("pack.mcmeta");
            zos.putNextEntry(metaEntry);
            // UPDATE: pack_format 34 para 1.21
            String meta = "{\"pack\":{\"pack_format\":34,\"description\":\"MasterBridge Custom Event Skins\"}}";
            zos.write(meta.getBytes());
            zos.closeEntry();

            // B. La textura (Reemplazando a Steve - default skin)
            // Path: assets/minecraft/textures/entity/player/wide/steve.png
            ZipEntry skinEntry = new ZipEntry("assets/minecraft/textures/entity/player/wide/steve.png");
            zos.putNextEntry(skinEntry);
            Files.copy(skinFile.toPath(), zos);
            zos.closeEntry();
        }
        
        // Calcular Hash (SHA-1)
        try {
            byte[] data = Files.readAllBytes(Paths.get(OUTPUT_PACK));
            currentHash = MessageDigest.getInstance("SHA-1").digest(data);
            System.out.println("[MasterBridge] Hash SHA-1 calculado: " + bytesToHex(currentHash));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
    
    public static File getPackFile() {
        return new File(OUTPUT_PACK);
    }
}
