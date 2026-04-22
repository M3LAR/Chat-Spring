package com.jesus.proyecto.chat._general.websocket.utils;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.jesus.proyecto.chat.archivoMensaje.dto.ArchivoRequest;
import com.jesus.proyecto.chat.archivoMensaje.utils.ArchivoUtils;
import com.jesus.proyecto.chat.mensajes.dto.SessionMessageState;
import com.jesus.proyecto.chat.mensajes.utils.TipoMensaje;

@Component
public class WebSocketUtils {

    public TipoMensaje calcularTipoMensaje(SessionMessageState state) {
        if (state.getExpectedFiles() == 0) {
            return TipoMensaje.TEXTO;
        }

        List<ArchivoRequest> archivos = state.getRequest().getArchivos();

        if (archivos == null || archivos.isEmpty()) {
            return TipoMensaje.OTROS;
        }

        Set<TipoMensaje> tipos = EnumSet.noneOf(TipoMensaje.class);

        for (ArchivoRequest archivo : archivos) {
            tipos.add(ArchivoUtils.detectarTipo(archivo.getTipo(), archivo.getNombre()));
        }

        if (tipos.size() == 1) {
            return tipos.iterator().next();
        }

        // El tipo global se guarda como OTROS por compatibilidad con la
        // constraint antigua de PostgreSQL. El tipo real de cada archivo
        // se guarda en ArchivoMensaje.tipo y es el que usa el frontend.
        return TipoMensaje.OTROS;
    }
}
