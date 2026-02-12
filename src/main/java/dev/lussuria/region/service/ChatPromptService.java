package dev.lussuria.region.service;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class ChatPromptService {
    private final Plugin plugin;
    private final Map<UUID, Consumer<String>> prompts = new ConcurrentHashMap<>();

    public ChatPromptService(Plugin plugin) {
        this.plugin = plugin;
    }

    public void prompt(Player player, String promptText, Consumer<String> callback) {
        prompts.put(player.getUniqueId(), callback);
        player.closeInventory();
        player.sendMessage(promptText);
        player.sendMessage("Type 'cancel' to cancel.");
    }

    public boolean hasPrompt(UUID playerId) {
        return prompts.containsKey(playerId);
    }

    public void consume(UUID playerId, String message) {
        Consumer<String> callback = prompts.remove(playerId);
        if (callback == null) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> callback.accept(message));
    }

    public void clear(UUID playerId) {
        prompts.remove(playerId);
    }
}
