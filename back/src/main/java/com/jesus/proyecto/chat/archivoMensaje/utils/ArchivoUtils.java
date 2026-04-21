package com.jesus.proyecto.chat.archivoMensaje.utils;

import java.util.Locale;
import java.util.Set;

import com.jesus.proyecto.chat.mensajes.utils.TipoMensaje;

/**
 * Utilidades para clasificar archivos sin depender de la IA.
 * La IA se reserva para las funciones de resumen, respuesta y transcripción.
 */
public abstract class ArchivoUtils {

    private static final Set<String> EXTENSIONES_IMAGEN = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "avif", "heic", "heif"
    );

    private static final Set<String> EXTENSIONES_VIDEO = Set.of(
            "mp4", "webm", "mov", "mkv", "avi", "m4v", "ogv"
    );

    private static final Set<String> EXTENSIONES_AUDIO = Set.of(
            "mp3", "wav", "ogg", "oga", "m4a", "aac", "flac", "opus", "weba"
    );

    public static TipoMensaje detectarTipo(String tipoMime, String nombre) {
        String mime = tipoMime != null ? tipoMime.toLowerCase(Locale.ROOT) : "";

        if (mime.startsWith("image/")) return TipoMensaje.IMAGEN;
        if (mime.startsWith("video/")) return TipoMensaje.VIDEO;
        if (mime.startsWith("audio/")) return TipoMensaje.AUDIO;

        // Si el navegador ya nos dice que es un PDF, un ZIP, etc., no
        // intentamos convertirlo en imagen solo porque la extensión lo parezca.
        if (!mime.isBlank()
                && !mime.equals("application/octet-stream")
                && !mime.equals("binary/octet-stream")) {
            return TipoMensaje.OTROS;
        }

        String extension = extensionSegura(nombre);

        if (EXTENSIONES_IMAGEN.contains(extension)) return TipoMensaje.IMAGEN;
        if (EXTENSIONES_VIDEO.contains(extension)) return TipoMensaje.VIDEO;
        if (EXTENSIONES_AUDIO.contains(extension)) return TipoMensaje.AUDIO;

        return TipoMensaje.OTROS;
    }

    public static boolean esImagen(String tipoMime, String nombre) {
        return detectarTipo(tipoMime, nombre) == TipoMensaje.IMAGEN;
    }

    /**
     * Devuelve una extensión segura (sin puntos, barras ni caracteres raros).
     */
    public static String extensionSegura(String nombre) {
        if (nombre == null || nombre.isBlank()) return "";

        String nombreLimpio = nombre
                .replace("\\", "/")
                .substring(nombre.replace("\\", "/").lastIndexOf('/') + 1);

        int punto = nombreLimpio.lastIndexOf('.');

        if (punto <= 0 || punto == nombreLimpio.length() - 1) return "";

        String extension = nombreLimpio.substring(punto + 1)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");

        if (extension.length() > 8) {
            extension = extension.substring(0, 8);
        }

        return extension;
    }

    /**
     * Sanitiza una extensión que ya está guardada sin punto (por ejemplo "jpg").
     */
    public static String extensionGuardada(String extension) {
        if (extension == null || extension.isBlank()) return "";

        String limpia = extension.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");

        if (limpia.length() > 8) {
            limpia = limpia.substring(0, 8);
        }

        return limpia;
    }

    public static String nombreSeguro(String nombre, String nombrePorDefecto) {
        if (nombre == null || nombre.isBlank()) return nombrePorDefecto;

        String limpio = nombre
                .replace("\\", "/")
                .substring(nombre.replace("\\", "/").lastIndexOf('/') + 1)
                .replaceAll("[\\r\\n\\t]", " ")
                .trim();

        if (limpio.isBlank()) return nombrePorDefecto;

        return limpio.length() > 120 ? limpio.substring(0, 120) : limpio;
    }

    public static String tipoMimeSeguro(String tipoMime, String nombre) {
        if (tipoMime != null && !tipoMime.isBlank()) {
            return tipoMime.toLowerCase(Locale.ROOT);
        }

        return switch (extensionSegura(nombre)) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            case "mp4" -> "video/mp4";
            case "webm" -> "video/webm";
            case "mp3" -> "audio/mpeg";
            case "wav" -> "audio/wav";
            case "ogg", "oga" -> "audio/ogg";
            default -> "application/octet-stream";
        };
    }
}
