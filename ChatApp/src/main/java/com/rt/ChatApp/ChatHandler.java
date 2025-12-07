package com.rt.ChatApp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class ChatHandler extends TextWebSocketHandler {

    // session -> username
    private static final Map<WebSocketSession, String> userMap =
            Collections.synchronizedMap(new LinkedHashMap<>());

    private static final ObjectMapper mapper = new ObjectMapper();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        System.out.println("Connected: " + session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        ObjectNode node = (ObjectNode) mapper.readTree(payload);
        String type = node.get("type").asText();

        switch (type) {
            case "JOIN":
                String username = node.get("username").asText();
                userMap.put(session, username);
                broadcastNotice(username + " joined the chat");
                break;

            case "MESSAGE":
                // broadcast message object to all (sender will also receive it from server)
                ObjectNode out = mapper.createObjectNode();
                out.put("type", "MESSAGE");
                out.put("username", userMap.get(session));
                out.put("content", node.get("content").asText());
                out.put("messageId", node.get("messageId").asText());
                out.put("timestamp", node.get("timestamp").asLong());
                broadcast(out.toString());
                break;

            case "DELIVERED":
                // forward delivery update to all clients so sender can update tick
                String msgIdD = node.get("messageId").asText();
                broadcastDelivery(msgIdD, "DELIVERED");
                break;

            case "READ":
                String msgIdR = node.get("messageId").asText();
                broadcastDelivery(msgIdR, "READ");
                break;

            case "TYPING":
                boolean typing = node.get("typing").asBoolean();
                ObjectNode t = mapper.createObjectNode();
                t.put("type", "TYPING");
                t.put("username", userMap.get(session));
                t.put("typing", typing);
                // send to all except sender
                synchronized (userMap) {
                    for (WebSocketSession s : userMap.keySet()) {
                        if (s.isOpen() && s != session) {
                            s.sendMessage(new TextMessage(t.toString()));
                        }
                    }
                }
                break;
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String u = userMap.remove(session);
        if (u != null) broadcastNotice(u + " left the chat");
        System.out.println("Disconnected: " + session.getId());
    }

    // broadcast to all
    private void broadcast(String text) {
        synchronized (userMap) {
            for (WebSocketSession s : userMap.keySet()) {
                try {
                    if (s.isOpen()) s.sendMessage(new TextMessage(text));
                } catch (Exception e) { e.printStackTrace(); }
            }
        }
    }

    private void broadcastNotice(String notice) {
        try {
            ObjectNode n = mapper.createObjectNode();
            n.put("type", "NOTICE");
            n.put("content", notice);
            broadcast(n.toString());
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void broadcastDelivery(String messageId, String status) {
        try {
            ObjectNode n = mapper.createObjectNode();
            n.put("type", "DELIVERY_UPDATE");
            n.put("messageId", messageId);
            n.put("status", status);
            broadcast(n.toString());
        } catch (Exception e) { e.printStackTrace(); }
    }
}
