package com.jesus.proyecto.chat._general.websocket.service;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.jesus.proyecto.chat.archivoMensaje.dto.ArchivoRequest;
import com.jesus.proyecto.chat.archivoMensaje.utils.ArchivoUtils;
import com.jesus.proyecto.chat.archivoMensaje.utils.PathValidations;
import com.jesus.proyecto.chat.mensajes.dto.SessionMessageState;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class WebSocketFileService {

    private final WebSocketMessageService messageService;
    private final ObjectMapper objectMapper;

    @Value("${file.max-size-mb}")
    private int maxFileSizeMb;

    private int getMaxFileSize() {
        return this.maxFileSizeMb * 1024 * 1024;
    }

    public void handleBinary(WebSocketSession session, BinaryMessage message) {
        SessionMessageState state = (SessionMessageState) session.getAttributes().get("messageState");

        if (state == null) {
            mandarError(session, "No hay una subida de archivos en curso");
            return;
        }

        ByteBuffer buffer = message.getPayload();

        if (buffer.remaining() > getMaxFileSize()) {
            abortarSubida(session);
            mandarError(session, "El archivo supera el máximo permitido");
            return;
        }

        byte[] data = new byte[buffer.remaining()];
        buffer.get(data);

        int index = state.getReceivedFiles();

        if (index >= state.getExpectedFiles()) {
            abortarSubida(session);
            mandarError(session, "Se han recibido más archivos de los esperados");
            return;
        }

        state.getArchivos().put(index, data);
        state.setReceivedFiles(index + 1);

        if (state.getReceivedFiles() == state.getExpectedFiles()) {
            try {
                guardarArchivos(state);
                messageService.finalizarMensaje(session, state);
            } catch (Exception e) {
                abortarSubida(session);
                mandarError(session, "No se pudieron guardar los archivos: " + e.getMessage());
            }
        }
    }

    private void guardarArchivos(SessionMessageState state) {
        for (Map.Entry<Integer, byte[]> entry : state.getArchivos().entrySet()) {

            int index = entry.getKey();
            byte[] data = entry.getValue();
            ArchivoRequest meta = state.getRequest().getArchivos().get(index);

            String nombreOriginal = meta.getNombre();
            String safeFilename = generarNombreSeguro(state, index, nombreOriginal);

            Path path = Paths.get(
                PathValidations.BASE_UPLOAD,
                PathValidations.CARPETA_CHATS,
                state.getChatId().toString(),
                safeFilename
            );

            try {
                Files.createDirectories(path.getParent());
                Files.write(path, data);
                state.getRutasArchivos().put(index, safeFilename);
            } catch (IOException e) {
                throw new RuntimeException("Error escribiendo archivo: " + safeFilename, e);
            }
        }
    }

    private String generarNombreSeguro(SessionMessageState state, int index, String nombreOriginal) {
        String extension = ArchivoUtils.extensionSegura(nombreOriginal);

        if (extension.isEmpty()) {
            extension = "bin";
        }

        String baseId = state.getMessageId().toString();
        String indexStr = String.format("%02d", index);

        return baseId + "_" + indexStr + "." + extension;
    }

    private void abortarSubida(WebSocketSession session) {
        SessionMessageState state = (SessionMessageState) session.getAttributes().remove("messageState");
        if (state != null) {
            state.getArchivos().clear();
        }
    }

    private void mandarError(WebSocketSession session, String msg) {
        try {
            Map<String, Object> error = new HashMap<>();
            error.put("error", msg);

            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(error)));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
