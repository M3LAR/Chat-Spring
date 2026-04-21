package com.jesus.proyecto.chat._general.websocket.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.jesus.proyecto.chat._general.websocket.utils.WebSocketUtils;
import com.jesus.proyecto.chat.archivoMensaje.dto.ArchivoRequest;
import com.jesus.proyecto.chat.archivoMensaje.entity.ArchivoMensaje;
import com.jesus.proyecto.chat.archivoMensaje.entity.I_ArchivoMensajeId;
import com.jesus.proyecto.chat.archivoMensaje.repository.ArchivoMensajeRepository;
import com.jesus.proyecto.chat.archivoMensaje.utils.ArchivoUtils;
import com.jesus.proyecto.chat.mensajes.dto.CrearMensajeRequest;
import com.jesus.proyecto.chat.mensajes.dto.MensajeResponse;
import com.jesus.proyecto.chat.mensajes.dto.SessionMessageState;
import com.jesus.proyecto.chat.mensajes.entity.Mensaje;
import com.jesus.proyecto.chat.mensajes.mapper.MensajeMapper;
import com.jesus.proyecto.chat.mensajes.service.MensajeService;
import com.jesus.proyecto.chat.mensajes.utils.TipoMensaje;
import com.jesus.proyecto.chat.relacionUsuarioChat.service.UsuarioChatService;
import com.jesus.proyecto.chat.usuarios.service.UsuarioService;

import lombok.AllArgsConstructor;
import tools.jackson.databind.ObjectMapper;

@Service
@AllArgsConstructor
public class WebSocketMessageService {

    private final ObjectMapper objectMapper;
    private final MensajeService mensajeService;
    private final MensajeMapper mensajeMapper;
    private final UsuarioService usuarioService;
    private final UsuarioChatService usuarioChatService;
    private final ArchivoMensajeRepository archivoMensajeRepository;

    private final WebSocketRoomService roomService;
    private final WebSocketUtils webSocketUtils;

    public void handleText(WebSocketSession session, String payload) {
        try {
            if (payload == null || payload.isEmpty()) {
                mandarError(session, "Mensaje vacío");
                return;
            }

            CrearMensajeRequest req = objectMapper.readValue(payload, CrearMensajeRequest.class);

            UUID userId = (UUID) session.getAttributes().get("userId");

            if (userId == null) {
                mandarError(session, "Autenticación requerida");
                return;
            }

            if (req.getChatId() == null || !usuarioChatService.usuarioEstaEnGrupo(req.getChatId(), userId)) {
                mandarError(session, "No perteneces a este chat");
                return;
            }

            if ((req.getMensaje() == null || req.getMensaje().isBlank()) &&
                    (req.getArchivos() == null || req.getArchivos().isEmpty())) {
                mandarError(session, "El mensaje está vacío");
                return;
            }

            // El usuario acaba de crear o abrir el chat: nos aseguramos de que
            // esta sesión reciba también los mensajes de esa sala.
            roomService.unirseAlChat(session, req.getChatId());

            UUID messageId = UUID.randomUUID();

            SessionMessageState state = new SessionMessageState();
            state.setMessageId(messageId);
            state.setUsuarioId(userId);
            state.setChatId(req.getChatId());
            state.setRequest(req);
            state.setMessageRespuestaId(req.getMensajeRespuestaId());

            int fileCount = req.getArchivos() != null ? req.getArchivos().size() : 0;
            state.setExpectedFiles(fileCount);

            if (fileCount == 0) {
                finalizarMensaje(session, state);
                return;
            }

            state.setRutasArchivos(new TreeMap<>());

            session.getAttributes().put("messageState", state);

            Map<String, Object> response = new HashMap<>();
            response.put("type", "MESSAGE_READY");
            response.put("messageId", messageId.toString());
            response.put("clientId", req.getClientId());

            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(response)));

        } catch (Exception e) {
            session.getAttributes().remove("messageState");
            mandarError(session, "Error procesando mensaje: " + e.getMessage());
        }
    }

    public void finalizarMensaje(WebSocketSession session, SessionMessageState state) {
        UUID userId = (UUID) session.getAttributes().get("userId");

        if (userId == null) {
            throw new RuntimeException("Usuario no autenticado");
        }

        CrearMensajeRequest req = state.getRequest();

        TipoMensaje tipo = webSocketUtils.calcularTipoMensaje(state);
        req.setTipo(tipo);

        Mensaje mensaje = mensajeMapper.toEntity(req);
        mensaje.setUsuario(usuarioService.buscarPorId(userId));
        mensaje.setFechaEnvio(Instant.now());

        if (req.getMensajeRespuestaId() != null) {
            Mensaje respuesta = mensajeService.obtenerMensaje(req.getMensajeRespuestaId());
            mensaje.setMensajeRespuesta(respuesta);
        }

        Mensaje guardado = mensajeService.guardar(mensaje);

        List<ArchivoMensaje> archivosGuardados = new ArrayList<>();

        if (state.getRutasArchivos() != null) {
            List<ArchivoRequest> metadatos = req.getArchivos();

            for (Map.Entry<Integer, String> entry : state.getRutasArchivos().entrySet()) {
                ArchivoRequest meta = metadatos != null && entry.getKey() < metadatos.size()
                        ? metadatos.get(entry.getKey())
                        : null;

                ArchivoMensaje archivo = new ArchivoMensaje();

                I_ArchivoMensajeId id = new I_ArchivoMensajeId();
                id.setMsgId(guardado.getId());
                id.setIndice(entry.getKey());

                archivo.setId(id);
                archivo.setUrl(entry.getValue());
                archivo.setMensaje(guardado);

                if (meta != null) {
                    archivo.setNombre(ArchivoUtils.nombreSeguro(meta.getNombre(), entry.getValue()));
                    archivo.setTipo(ArchivoUtils.tipoMimeSeguro(meta.getTipo(), meta.getNombre()));
                } else {
                    archivo.setNombre(entry.getValue());
                    archivo.setTipo("application/octet-stream");
                }

                ArchivoMensaje archivoGuardado = archivoMensajeRepository.save(archivo);
                archivosGuardados.add(archivoGuardado);
            }
        }

        // Para que MapStruct pueda rellenar tanto urls como archivos sin
        // depender de volver a consultar la base de datos.
        guardado.setArchivos(archivosGuardados);

        session.getAttributes().remove("messageState");

        MensajeResponse msgRespuesta = mensajeMapper.toResponse(guardado);
        msgRespuesta.setClientId(req.getClientId());

        Map<String, Object> response = new HashMap<>();
        response.put("type", "NEW_MESSAGE");
        response.put("message", msgRespuesta);

        roomService.broadcast(
                state.getChatId(),
                objectMapper.writeValueAsString(response)
        );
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
