package com.mcjar.serverinfo.paper;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

final class ServerInfoHttpServer {
    private final ServerInfoConfig config;
    private HttpServer httpServer;

    ServerInfoHttpServer(ServerInfoConfig config) {
        this.config = config;
    }

    void start() {
        if (!config.webApiEnabled) {
            return;
        }
        try {
            httpServer = HttpServer.create(new InetSocketAddress(config.webApiHost, config.webApiPort), 0);
            httpServer.createContext("/serverinfo", this::handleServerInfo);
            httpServer.setExecutor(Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "server-info-webapi");
                thread.setDaemon(true);
                return thread;
            }));
            httpServer.start();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to start server info web api", exception);
        }
    }

    void stop() {
        if (httpServer != null) {
            httpServer.stop(0);
            httpServer = null;
        }
    }

    private void handleServerInfo(HttpExchange exchange) throws IOException {
        try {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJson(exchange, 405, jsonError("Method not allowed"));
                return;
            }
            URI uri = exchange.getRequestURI();
            Map<String, String> query = parseQuery(uri.getRawQuery());
            if (!config.webApiToken.equals(query.getOrDefault("token", ""))) {
                sendJson(exchange, 401, jsonError("Unauthorized"));
                return;
            }

            if (query.containsKey("ping")) {
                sendJson(exchange, 200, jsonStatus());
                return;
            }

            String path = uri.getPath().toLowerCase(Locale.ROOT);
            if (path.endsWith("/players")) {
                sendJson(exchange, 200, jsonPlayers());
                return;
            }
            if (path.endsWith("/deaths")) {
                sendJson(exchange, 200, jsonDeaths());
                return;
            }
            if (path.endsWith("/plugins")) {
                sendJson(exchange, 200, jsonPlugins());
                return;
            }
            sendJson(exchange, 200, jsonSummary());
        } finally {
            exchange.close();
        }
    }

    private String jsonSummary() {
        return "{" +
                "\"status\":\"ok\"," +
                "\"webApiEnabled\":" + config.webApiEnabled + "," +
                "\"webApiHost\":\"" + escape(config.webApiHost) + "\"," +
                "\"webApiPort\":" + config.webApiPort + "," +
                "\"onlinePlayers\":" + jsonPlayersList() + "," +
                "\"deaths\":" + jsonDeathsList() + "," +
                "\"plugins\":" + jsonPluginsList() +
                "}";
    }

    private String jsonStatus() {
        return "{" +
                "\"status\":\"ok\"," +
                "\"webApiEnabled\":" + config.webApiEnabled + "," +
                "\"webApiHost\":\"" + escape(config.webApiHost) + "\"," +
                "\"webApiPort\":" + config.webApiPort + "," +
                "\"players\":" + onlinePlayers().size() + "," +
                "\"plugins\":" + Bukkit.getPluginManager().getPlugins().length +
                "}";
    }

    private String jsonPlayers() {
        return "{" +
                "\"online\":" + onlinePlayers().size() + "," +
                "\"max\":" + Bukkit.getMaxPlayers() + "," +
                "\"players\":" + jsonPlayersList() +
                "}";
    }

    private String jsonDeaths() {
        return "{" +
                "\"players\":" + jsonDeathsList() +
                "}";
    }

    private String jsonPlugins() {
        return "{" +
                "\"count\":" + Bukkit.getPluginManager().getPlugins().length + "," +
                "\"plugins\":" + jsonPluginsList() +
                "}";
    }

    private List<? extends Player> onlinePlayers() {
        return Bukkit.getOnlinePlayers().stream()
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private String jsonPlayersList() {
        return onlinePlayers().stream()
                .map(player -> "{\"name\":\"" + escape(player.getName()) + "\"}")
                .collect(Collectors.joining(",", "[", "]"));
    }

    private String jsonDeathsList() {
        return onlinePlayers().stream()
                .map(player -> "{\"name\":\"" + escape(player.getName()) + "\",\"deaths\":" + player.getStatistic(Statistic.DEATHS) + "}")
                .collect(Collectors.joining(",", "[", "]"));
    }

    private String jsonPluginsList() {
        return Arrays.stream(Bukkit.getPluginManager().getPlugins())
                .sorted(Comparator.comparing(plugin -> plugin.getName().toLowerCase(Locale.ROOT)))
                .map(plugin -> "{\"name\":\"" + escape(plugin.getName()) + "\",\"version\":\"" + escape(plugin.getDescription().getVersion()) + "\"}")
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static void sendJson(HttpExchange exchange, int code, String body) throws IOException {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(code, data.length);
        try (OutputStream outputStream = exchange.getResponseBody()) {
            outputStream.write(data);
        }
    }

    private static String jsonError(String message) {
        return "{\"error\":\"" + escape(message) + "\"}";
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return Map.of();
        }
        return Arrays.stream(rawQuery.split("&"))
                .map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(
                        pair -> decode(pair[0]),
                        pair -> pair.length > 1 ? decode(pair[1]) : "",
                        (left, right) -> left
                ));
    }

    private static String decode(String value) {
        return java.net.URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}