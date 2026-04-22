package com.jesus.proyecto.chat.archivoMensaje.utils;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

public abstract class PathValidations {

    public static final String BASE_UPLOAD = "uploads";
    public static final String CARPETA_CHATS = "chats";
    public static final String CARPETA_USRS = "usrs";

    public static Path resolverArchivoChat(UUID chatId, String archivo) {
        Path base = Paths.get(BASE_UPLOAD, CARPETA_CHATS, chatId.toString())
                .toAbsolutePath()
                .normalize();

        Path file = base.resolve(archivo).normalize();

        if (!file.startsWith(base)) {
            throw new IllegalArgumentException("Ruta de archivo inválida");
        }

        return file;
    }

    public static Path resolverArchivoUsuario(String nombreArchivo) {
        Path base = Paths.get(BASE_UPLOAD, CARPETA_USRS)
                .toAbsolutePath()
                .normalize();

        Path file = base.resolve(nombreArchivo).normalize();

        if (!file.startsWith(base)) {
            throw new IllegalArgumentException("Ruta de archivo inválida");
        }

        return file;
    }
}
