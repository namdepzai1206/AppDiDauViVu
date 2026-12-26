package com.didauvivu.data.remote;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.UUID;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * Lightweight STOMP 1.2 client over pure OkHttp WebSocket.
 * Avoids legacy RxJava/StompProtocolAndroid dependency conflicts on modern Android SDKs.
 */
public class StompWebSocketClient {

    public interface MessageListener {
        void onConnected();
        void onMessage(String destination, String body);
        void onError(String reason);
        void onDisconnected();
    }

    private final OkHttpClient client;
    private final String wsUrl;
    private final MessageListener listener;
    private WebSocket webSocket;

    public StompWebSocketClient(OkHttpClient client, String wsUrl, MessageListener listener) {
        this.client = client;
        this.wsUrl = wsUrl;
        this.listener = listener;
    }

    public void connect(String jwtToken) {
        Request request = new Request.Builder().url(wsUrl).build();
        webSocket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(@NonNull WebSocket ws, @NonNull Response response) {
                String connectFrame = "CONNECT\n"
                        + "accept-version:1.2\n"
                        + "heart-beat:0,0\n"
                        + "Authorization:Bearer " + jwtToken + "\n\n\0";
                ws.send(connectFrame);
            }

            @Override
            public void onMessage(@NonNull WebSocket ws, @NonNull String text) {
                handleStompFrame(text);
            }

            @Override
            public void onFailure(@NonNull WebSocket ws, @NonNull Throwable t, @Nullable Response response) {
                if (listener != null) listener.onError(t.getMessage());
            }

            @Override
            public void onClosed(@NonNull WebSocket ws, int code, @NonNull String reason) {
                if (listener != null) listener.onDisconnected();
            }
        });
    }

    public void subscribe(String destination) {
        if (webSocket == null) return;
        String subFrame = "SUBSCRIBE\n"
                + "id:sub-" + UUID.randomUUID() + "\n"
                + "destination:" + destination + "\n\n\0";
        webSocket.send(subFrame);
    }

    public void disconnect() {
        if (webSocket != null) {
            webSocket.send("DISCONNECT\n\n\0");
            webSocket.close(1000, "Client closed");
            webSocket = null;
        }
    }

    private void handleStompFrame(String raw) {
        if (raw.startsWith("CONNECTED")) {
            if (listener != null) listener.onConnected();
            return;
        }
        if (raw.startsWith("ERROR")) {
            if (listener != null) listener.onError(raw);
            return;
        }
        if (raw.startsWith("MESSAGE")) {
            int splitIdx = raw.indexOf("\n\n");
            if (splitIdx < 0) return;
            String headers = raw.substring(0, splitIdx);
            String body = raw.substring(splitIdx + 2).replace("\0", "");
            String destination = extractHeader(headers, "destination:");
            if (listener != null) listener.onMessage(destination, body);
        }
    }

    private String extractHeader(String headers, String prefix) {
        for (String line : headers.split("\n")) {
            if (line.startsWith(prefix)) {
                return line.substring(prefix.length()).trim();
            }
        }
        return "";
    }
}
