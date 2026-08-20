package com.mcjar.serverinfo.fabric;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardObjective;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

final class ServerInfoHttpServer {
    private final MinecraftServer server;
    private final ServerInfoConfig config;
    private HttpServer httpServer;

    ServerInfoHttpServer(MinecraftServer server, ServerInfoConfig config) {
        this.server = server;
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
            if (path.endsWith("/mods")) {
                sendJson(exchange, 200, jsonMods());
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
                "\"mods\":" + jsonModsList() +
                "}";
    }

    private String jsonStatus() {
        return "{" +
                "\"status\":\"ok\"," +
                "\"webApiEnabled\":" + config.webApiEnabled + "," +
                "\"webApiHost\":\"" + escape(config.webApiHost) + "\"," +
                "\"webApiPort\":" + config.webApiPort + "," +
                "\"players\":" + onlinePlayers().size() + "," +
                "\"mods\":" + allMods().size() +
                "}";
    }

    private String jsonPlayers() {
        return "{" +
                "\"online\":" + onlinePlayers().size() + "," +
                "\"max\":" + server.getMaxPlayerCount() + "," +
                "\"players\":" + jsonPlayersList() +
                "}";
    }

    private String jsonDeaths() {
        return "{" +
                "\"players\":" + jsonDeathsList() +
                "}";
    }

    private String jsonMods() {
        return "{" +
                "\"count\":" + allMods().size() + "," +
                "\"mods\":" + jsonModsList() +
                "}";
    }

    private List<ServerPlayerEntity> onlinePlayers() {
        return server.getPlayerManager().getPlayerList().stream()
                .sorted(Comparator.comparing(player -> player.getGameProfile().getName(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private List<ModContainer> allMods() {
        return FabricLoader.getInstance().getAllMods().stream()
                .sorted(Comparator.comparing(mod -> mod.getMetadata().getName(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private String jsonPlayersList() {
        return onlinePlayers().stream()
                .map(player -> "{\"name\":\"" + escape(player.getGameProfile().getName()) + "\"}")
                .collect(Collectors.joining(",", "[", "]"));
    }

    private String jsonDeathsList() {
        Scoreboard scoreboard = server.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjective("serverinfo_deaths");
        if (objective == null) {
            objective = scoreboard.addObjective("serverinfo_deaths", ScoreboardCriterion.DEATH_COUNT, net.minecraft.text.Text.literal("Deaths"), ScoreboardCriterion.RenderType.INTEGER);
        }
        ScoreboardObjective finalObjective = objective;
        return onlinePlayers().stream()
                .map(player -> "{\"name\":\"" + escape(player.getGameProfile().getName()) + "\",\"deaths\":" + scoreboard.getPlayerScore(player.getGameProfile().getName(), finalObjective).getScore() + "}")
                .collect(Collectors.joining(",", "[", "]"));
    }

    private String jsonModsList() {
        return allMods().stream()
                .map(mod -> "{\"name\":\"" + escape(mod.getMetadata().getName()) + "\",\"id\":\"" + escape(mod.getMetadata().getId()) + "\",\"version\":\"" + escape(mod.getMetadata().getVersion().getFriendlyString()) + "\"}")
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
        return java.util.Arrays.stream(rawQuery.split("&"))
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