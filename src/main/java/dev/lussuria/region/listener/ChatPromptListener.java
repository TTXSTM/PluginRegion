package dev.lussuria.region.listener;

import dev.lussuria.region.service.ChatPromptService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ChatPromptListener implements Listener {
    private final ChatPromptService promptService;

    public ChatPromptListener(ChatPromptService promptService) {
        this.promptService = promptService;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        if (!promptService.hasPrompt(event.getPlayer().getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        promptService.consume(event.getPlayer().getUniqueId(), event.getMessage());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        promptService.clear(event.getPlayer().getUniqueId());
    }
}
