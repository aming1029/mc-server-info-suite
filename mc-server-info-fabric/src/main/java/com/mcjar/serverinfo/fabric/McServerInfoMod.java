package com.mcjar.serverinfo.fabric;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public final class McServerInfoMod implements ModInitializer {
    public static final String MOD_ID = "mc_server_info";
    private static ServerInfoHttpServer httpServer;
    private static ServerInfoConfig config;

    @Override
    public void onInitialize() {
        config = ServerInfoConfig.load(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            httpServer = new ServerInfoHttpServer(server, config);
            httpServer.start();
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (httpServer != null) {
                httpServer.stop();
                httpServer = null;
            }
        });
    }

    private static void registerCommands(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("serverinfo")
                .requires(source -> source.hasPermissionLevel(2))
                .executes(context -> showAll(context.getSource()))
                .then(CommandManager.literal("players").executes(context -> showPlayers(context.getSource())))
                .then(CommandManager.literal("deaths").executes(context -> showDeaths(context.getSource())))
                .then(CommandManager.literal("mods").executes(context -> showMods(context.getSource())))
                .then(CommandManager.literal("webapi").executes(context -> showWebApi(context.getSource())))
                .then(CommandManager.literal("all").executes(context -> showAll(context.getSource()))));
    }

    private static int showAll(ServerCommandSource source) {
        showPlayers(source);
        showDeaths(source);
        showMods(source);
        showWebApi(source);
        return 1;
    }

    private static int showPlayers(ServerCommandSource source) {
        MinecraftServer server = source.getServer();
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
        int online = players.size();
        int max = server.getMaxPlayerCount();

        source.sendFeedback(() -> header("在线玩家 " + online + "/" + max), false);
        if (players.isEmpty()) {
            source.sendFeedback(() -> Text.literal("当前没有在线玩家。").formatted(Formatting.GRAY), false);
            return 1;
        }

        String names = players.stream()
                .map(player -> player.getGameProfile().getName())
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.joining(", "));
        source.sendFeedback(() -> Text.literal(names).formatted(Formatting.WHITE), false);
        return online;
    }

    private static int showDeaths(ServerCommandSource source) {
        MinecraftServer server = source.getServer();
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
        Scoreboard scoreboard = server.getScoreboard();
        ScoreboardObjective deathObjective = getOrCreateDeathObjective(scoreboard);

        source.sendFeedback(() -> header("在线玩家死亡次数"), false);
        if (players.isEmpty()) {
            source.sendFeedback(() -> Text.literal("当前没有在线玩家。").formatted(Formatting.GRAY), false);
            return 1;
        }

        players.stream()
                .sorted(Comparator.comparing(player -> player.getGameProfile().getName(), String.CASE_INSENSITIVE_ORDER))
                .forEach(player -> {
                    String name = player.getGameProfile().getName();
                    int deaths = scoreboard.getPlayerScore(name, deathObjective).getScore();
                    source.sendFeedback(() -> Text.literal(name + ": " + deaths).formatted(Formatting.WHITE), false);
                });
        return players.size();
    }

    private static ScoreboardObjective getOrCreateDeathObjective(Scoreboard scoreboard) {
        ScoreboardObjective objective = scoreboard.getObjective("serverinfo_deaths");
        if (objective != null) {
            return objective;
        }
        return scoreboard.addObjective(
                "serverinfo_deaths",
                ScoreboardCriterion.DEATH_COUNT,
                Text.literal("Deaths"),
                ScoreboardCriterion.RenderType.INTEGER
        );
    }

    private static int showMods(ServerCommandSource source) {
        List<ModContainer> mods = FabricLoader.getInstance().getAllMods().stream()
                .sorted(Comparator.comparing(mod -> mod.getMetadata().getName(), String.CASE_INSENSITIVE_ORDER))
                .toList();

        source.sendFeedback(() -> header("已加载模组 " + mods.size() + " 个"), false);
        String modNames = mods.stream()
                .map(mod -> mod.getMetadata().getName() + " (" + mod.getMetadata().getId() + " " + mod.getMetadata().getVersion().getFriendlyString() + ")")
                .collect(Collectors.joining(", "));
        source.sendFeedback(() -> Text.literal(modNames).formatted(Formatting.WHITE), false);
        return mods.size();
    }

    private static int showWebApi(ServerCommandSource source) {
        if (config == null) {
            source.sendFeedback(() -> Text.literal("配置尚未加载。").formatted(Formatting.RED), false);
            return 0;
        }
        source.sendFeedback(() -> header("Web API"), false);
        source.sendFeedback(() -> Text.literal("状态: " + (config.webApiEnabled ? "开启" : "关闭")).formatted(Formatting.WHITE), false);
        source.sendFeedback(() -> Text.literal("地址: http://" + config.webApiHost + ":" + config.webApiPort + "/serverinfo?token=" + config.webApiToken).formatted(Formatting.WHITE), false);
        return 1;
    }

    private static MutableText header(String title) {
        return Text.literal("[ServerInfo] ").formatted(Formatting.AQUA)
                .append(Text.literal(title).formatted(Formatting.GOLD));
    }
}