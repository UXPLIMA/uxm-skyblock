package com.uxplima.uxmskyblock.core.application.discord;

import java.util.concurrent.CompletableFuture;

import com.uxplima.uxmskyblock.core.domain.discord.DiscordWebhookPayload;

@FunctionalInterface
public interface DiscordWebhookClientPort {

    CompletableFuture<Boolean> sendWebhook(String webhookUrl, DiscordWebhookPayload payload);
}
