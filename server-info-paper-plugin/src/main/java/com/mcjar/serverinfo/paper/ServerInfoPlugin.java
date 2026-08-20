package com.mcjar.serverinfo.paper;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Statistic;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class ServerInfoPlugin extends JavaPlugin implements TabExecutor {
    private static final List<String> SUB_COMMANDS = List.of("players", "deaths", "plugins", "webapi", "all");
    private ServerInfoHttpServer httpServer;

    @Override
    public void onEnable() {
        ServerInfoConfig config = ServerInfoConfig.load(getDataFolder().toPath());
        if (getCommand("serverinfo") != null) {
            getCommand("serverinfo").setExecutor(this);
            getCommand("serverinfo").setTabCompleter(this);
        }
        httpServer = new ServerInfoHttpServer(config);
        httpServer.start();
        getLogger().info("ServerInfo Web API started on " + config.webApiHost + ":" + config.webApiPort);
    }

    @Override
    public void onDisable() {
        if (httpServer != null) {
            httpServer.stop();
            httpServer = null;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String subCommand = args.length == 0 ? "all" : args[0].toLowerCase(Locale.ROOT);
        switch (subCommand) {
            case "players" -> showPlayers(sender);
            case "deaths" -> showDeaths(sender);
            case "plugins" -> showPlugins(sender);
            case "webapi" -> showWebApi(sender);
            case "all" -> {
                showPlayers(sender);
                showDeaths(sender);
                showPlugins(sender);
                showWebApi(sender);
            }
            default -> sender.sendMessage(ChatColor.RED + "用法: /" + label + " [players|deaths|plugins|webapi|all]");
        }
        return true;
    }

    private void showPlayers(CommandSender sender) {
        List<? extends Player> players = Bukkit.getOnlinePlayers().stream()
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        sender.sendMessage(header("在线玩家 " + players.size() + "/" + Bukkit.getMaxPlayers()));
        if (players.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "当前没有在线玩家。");
            return;
        }
        sender.sendMessage(ChatColor.WHITE + players.stream().map(Player::getName).collect(Collectors.joining(", ")));
    }

    private void showDeaths(CommandSender sender) {
        List<? extends Player> players = Bukkit.getOnlinePlayers().stream()
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        sender.sendMessage(header("在线玩家死亡次数"));
        if (players.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "当前没有在线玩家。");
            return;
        }
        for (Player player : players) {
            sender.sendMessage(ChatColor.WHITE + player.getName() + ": " + player.getStatistic(Statistic.DEATHS));
        }
    }

    private void showPlugins(CommandSender sender) {
        Plugin[] plugins = Bukkit.getPluginManager().getPlugins();
        sender.sendMessage(header("已加载插件 " + plugins.length + " 个"));
        String names = Arrays.stream(plugins)
                .sorted(Comparator.comparing(plugin -> plugin.getName().toLowerCase(Locale.ROOT)))
                .map(plugin -> plugin.getName() + " " + plugin.getDescription().getVersion())
                .collect(Collectors.joining(", "));
        sender.sendMessage(ChatColor.WHITE + names);
    }

    private void showWebApi(CommandSender sender) {
        ServerInfoConfig config = ServerInfoConfig.load(getDataFolder().toPath());
        sender.sendMessage(header("Web API"));
        sender.sendMessage(ChatColor.WHITE + "状态: " + (config.webApiEnabled ? "开启" : "关闭"));
        sender.sendMessage(ChatColor.WHITE + "地址: http://" + config.webApiHost + ":" + config.webApiPort + "/serverinfo?token=" + config.webApiToken);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return SUB_COMMANDS.stream()
                .filter(value -> value.startsWith(prefix))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private String header(String title) {
        return ChatColor.AQUA + "[ServerInfo] " + ChatColor.GOLD + title;
    }
}