package com.jesus.proyecto.chat.chats.controller;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.jesus.proyecto.chat._general.exceptions.MyAuthException;
import com.jesus.proyecto.chat._general.websocket.service.WebSocketRoomService;
import com.jesus.proyecto.chat.chats.dto.ChatListResponse;
import com.jesus.proyecto.chat.chats.dto.ChatRequest;
import com.jesus.proyecto.chat.chats.dto.ChatResponse;
import com.jesus.proyecto.chat.chats.dto.ChatUpdateRequest;
import com.jesus.proyecto.chat.chats.service.ChatQueryService;
import com.jesus.proyecto.chat.chats.service.ChatService;
import com.jesus.proyecto.chat.relacionUsuarioChat.service.UsuarioChatService;
import com.jesus.proyecto.chat.usuarios.entity.Usuario;
import com.jesus.proyecto.chat.usuarios.service.UsuarioService;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;

@RestController
@RequestMapping("/api/chat")
@AllArgsConstructor
public class ChatController {

    private final UsuarioChatService usuarioChatService;
    private final UsuarioService usuarioService;
    private final ChatService chatService;
    private final ChatQueryService chatQueryService;
    private final WebSocketRoomService roomService;

    private static final Logger logger = LoggerFactory.getLogger(ChatController.class);


    @GetMapping({"", "/"})
    public List<ChatListResponse> obtenerTodosUsuario(
        Authentication auth,
        @RequestParam(required = false,name = "id") UUID chaId
    ) {
        Usuario usuario = usuarioService.buscarPorUsuario(auth.getName());

        if (usuarioChatService.usuarioEstaEnGrupo(chaId, usuario.getId())) {
            chatService.obtenerChatPorId(chaId);
        }
        return chatQueryService.obtenerListaChatsUsuario(usuario.getId());
    }

    @GetMapping("/all")
    public List<ChatListResponse> obtenerTodos() {
        return chatQueryService.obtenerTodos();
    }

    @PostMapping({"", "/"})
    public ChatResponse crear(@Valid @RequestBody ChatRequest chatRequest, Authentication auth) {
        String usuario = auth.getName();
        logger.info("El usuario {} intenta crear un {}",
            usuario,
            chatRequest.getTipo().toString().toLowerCase()
        );

        ChatResponse response = chatService.crear(chatRequest, usuario);

        Usuario usuarioCreador = usuarioService.buscarPorUsuario(usuario);
        roomService.unirseUsuarioAlChat(usuarioCreador.getId(), response.getId());

        if (chatRequest.getIdParticipante() != null) {
            roomService.unirseUsuarioAlChat(chatRequest.getIdParticipante(), response.getId());
        }

        return response;
    }


    @PutMapping({"", "/"})
    public ChatResponse actualizar(@Valid @RequestBody ChatUpdateRequest request, Authentication auth) {

        Usuario usuario = usuarioService.buscarPorUsuario(auth.getName());

        if (!usuarioChatService.esAdmin(usuario.getId(), request.getId())) {
            throw new MyAuthException("No puedes hacer esto");
        }

        return chatService.actualizar(request);
    }

    @PostMapping("/{chatId}")
    public void agregarUsuarioAlGrupo(
            @PathVariable UUID chatId,
            @RequestParam UUID usuarioId,
            Authentication auth
    ) {
        Usuario usuario = usuarioService.buscarPorUsuario(auth.getName());

        if (!usuarioChatService.esAdmin(usuario.getId(), chatId)) {
            throw new MyAuthException("No tienes permisos para añadir usuarios");
        }

        usuarioChatService.añadirMiembroGrupo(chatId, usuarioId);
        roomService.unirseUsuarioAlChat(usuarioId, chatId);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> salir(@PathVariable UUID id, Authentication auth) {
        Usuario usuario = usuarioService.buscarPorUsuario(auth.getName());

        usuarioChatService.quitarMiembroGrupo(id, usuario.getId());
        roomService.salirUsuarioDelChat(usuario.getId(), id);

        return ResponseEntity.ok().build();
    }
}
