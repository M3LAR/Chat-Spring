package com.jesus.proyecto.chat._general.websocket.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.jesus.proyecto.chat.archivoMensaje.dto.ArchivoRequest;
import com.jesus.proyecto.chat.mensajes.dto.CrearMensajeRequest;
import com.jesus.proyecto.chat.mensajes.dto.SessionMessageState;
import com.jesus.proyecto.chat.mensajes.utils.TipoMensaje;

class WebSocketUtilsTest {

    private final WebSocketUtils webSocketUtils = new WebSocketUtils();

    @Test
    void unMensajeSinArchivosEsTexto() {
        SessionMessageState state = new SessionMessageState();
        state.setExpectedFiles(0);

        assertEquals(TipoMensaje.TEXTO, webSocketUtils.calcularTipoMensaje(state));
    }

    @Test
    void variosArchivosDelMismoTipoMantienenElTipo() {
        SessionMessageState state = estadoConArchivos(
                archivo("foto1.png", "image/png"),
                archivo("foto2.jpg", "image/jpeg")
        );

        assertEquals(TipoMensaje.IMAGEN, webSocketUtils.calcularTipoMensaje(state));
    }

    @Test
    void imagenYVideoJuntosSeGuardanComoOtros() {
        SessionMessageState state = estadoConArchivos(
                archivo("foto.png", "image/png"),
                archivo("clip.mp4", "video/mp4")
        );

        // El detalle por archivo vive en ArchivoMensaje.tipo.
        assertEquals(TipoMensaje.OTROS, webSocketUtils.calcularTipoMensaje(state));
    }

    private SessionMessageState estadoConArchivos(ArchivoRequest... archivos) {
        CrearMensajeRequest request = new CrearMensajeRequest();
        request.setArchivos(List.of(archivos));

        SessionMessageState state = new SessionMessageState();
        state.setRequest(request);
        state.setExpectedFiles(archivos.length);

        return state;
    }

    private ArchivoRequest archivo(String nombre, String tipo) {
        ArchivoRequest archivo = new ArchivoRequest();
        archivo.setNombre(nombre);
        archivo.setTipo(tipo);

        return archivo;
    }
}
