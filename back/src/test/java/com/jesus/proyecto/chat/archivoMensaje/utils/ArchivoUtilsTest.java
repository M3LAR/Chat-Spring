package com.jesus.proyecto.chat.archivoMensaje.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.jesus.proyecto.chat.mensajes.utils.TipoMensaje;

class ArchivoUtilsTest {

    @Test
    void detectaImagenPorMime() {
        assertEquals(
                TipoMensaje.IMAGEN,
                ArchivoUtils.detectarTipo("image/png", "foto.sin-extension")
        );
    }

    @Test
    void detectaVideoPorExtension() {
        assertEquals(
                TipoMensaje.VIDEO,
                ArchivoUtils.detectarTipo("application/octet-stream", "clip.mp4")
        );
    }

    @Test
    void detectaAudioPorMime() {
        assertEquals(
                TipoMensaje.AUDIO,
                ArchivoUtils.detectarTipo("audio/mpeg", "voz.mp3")
        );
    }

    @Test
    void detectaArchivoDesconocido() {
        assertEquals(
                TipoMensaje.OTROS,
                ArchivoUtils.detectarTipo("application/pdf", "documento.pdf")
        );
    }

    @Test
    void extensionSeguraQuitaRutasYCaracteresRaros() {
        assertEquals("png", ArchivoUtils.extensionSegura("../../foto.PNG"));
        assertEquals("mp4", ArchivoUtils.extensionSegura("C:\\videos\\clip.mp4"));
        assertEquals("", ArchivoUtils.extensionSegura("sin-extension"));
    }

    @Test
    void extensionGuardadaSanitizaElValor() {
        assertEquals("jpg", ArchivoUtils.extensionGuardada(" .JPG "));
        assertEquals("", ArchivoUtils.extensionGuardada("../"));
    }

    @Test
    void esImagenNoDependeDeLaIA() {
        assertTrue(ArchivoUtils.esImagen(null, "foto.webp"));
        assertFalse(ArchivoUtils.esImagen(null, "video.mp4"));
    }
}
