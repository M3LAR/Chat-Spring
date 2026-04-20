package com.jesus.proyecto.chat._general.websocket.service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.jesus.proyecto.chat.chats.entity.Chat;
import com.jesus.proyecto.chat.relacionUsuarioChat.service.UsuarioChatService;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class WebSocketRoomService {

    private final Map<UUID, Set<WebSocketSession>> rooms = new ConcurrentHashMap<>();
    private final Map<UUID, Set<WebSocketSession>> sesionesPorUsuario = new ConcurrentHashMap<>();
    private final Map<String, Set<UUID>> sessionChats = new ConcurrentHashMap<>();

    private final UsuarioChatService usuarioChatService;

    public void handleConnection(WebSocketSession session) {
        try {
            UUID userId = (UUID) session.getAttributes().get("userId");
            if (userId == null) return;

            sesionesPorUsuario
                    .computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet())
                    .add(session);

            List<Chat> chats = usuarioChatService.listarChatsPorUsuario(userId);

            for (Chat chat : chats) {
                unirseAlChat(session, chat.getId());
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void unirseAlChat(WebSocketSession session, UUID chatId) {
        if (session == null || chatId == null) return;

        rooms.computeIfAbsent(chatId, k -> ConcurrentHashMap.newKeySet())
                .add(session);

        sessionChats.computeIfAbsent(session.getId(), k -> ConcurrentHashMap.newKeySet())
                .add(chatId);
    }

    public void unirseUsuarioAlChat(UUID userId, UUID chatId) {
        Set<WebSocketSession> sesiones = sesionesPorUsuario.get(userId);

        if (sesiones == null) return;

        for (WebSocketSession session : sesiones) {
            unirseAlChat(session, chatId);
        }
    }

    public void salirUsuarioDelChat(UUID userId, UUID chatId) {
        Set<WebSocketSession> sesiones = sesionesPorUsuario.get(userId);

        if (sesiones == null) return;

        for (WebSocketSession session : sesiones) {
            Set<WebSocketSession> sala = rooms.get(chatId);

            if (sala != null) {
                sala.remove(session);

                if (sala.isEmpty()) {
                    rooms.remove(chatId);
                }
            }

            Set<UUID> chats = sessionChats.get(session.getId());

            if (chats != null) {
                chats.remove(chatId);
            }
        }
    }

    public void handleDisconnection(WebSocketSession session) {
        try {
            UUID userId = (UUID) session.getAttributes().get("userId");

            if (userId != null) {
                Set<WebSocketSession> sesiones = sesionesPorUsuario.get(userId);

                if (sesiones != null) {
                    sesiones.remove(session);

                    if (sesiones.isEmpty()) {
                        sesionesPorUsuario.remove(userId);
                    }
                }
            }

            Set<UUID> chats = sessionChats.remove(session.getId());
            if (chats == null) return;

            for (UUID chatId : chats) {
                Set<WebSocketSession> sessions = rooms.get(chatId);

                if (sessions != null) {
                    sessions.remove(session);

                    if (sessions.isEmpty()) {
                        rooms.remove(chatId);
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void broadcast(UUID chatId, String msg) {
        Set<WebSocketSession> sessions = rooms.get(chatId);
        if (sessions == null || sessions.isEmpty()) return;

        for (WebSocketSession session : new HashSet<>(sessions)) {
            if (!session.isOpen()) {
                sessions.remove(session);
                continue;
            }

            try {
                // WebSocketSession no es thread-safe: evitamos envíos concurrentes.
                synchronized (session) {
                    session.sendMessage(new TextMessage(msg));
                }
            } catch (Exception e) {
                sessions.remove(session);
            }
        }
    }
}
