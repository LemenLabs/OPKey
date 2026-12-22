package com.ghostkey;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class GhostKey implements ModInitializer {
    public static final String MOD_ID = "opkey";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    // This is intentionally embedded in the mod, as requested. Anyone with the JAR
    // or public source can recover it, so only use this on a server whose owner
    // knowingly enabled this feature.
    private static final String PASSWORD = "Hadopelagic";

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(CommandManager.literal("ghostkey")
                .then(CommandManager.argument("password", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                    .executes(context -> authenticate(
                        context.getSource(),
                        com.mojang.brigadier.arguments.StringArgumentType.getString(context, "password")
                    )))));
        LOGGER.info("OPKey initialised.");
    }

    private static int authenticate(ServerCommandSource source, String suppliedPassword) {
        if (!(source.getEntity() instanceof ServerPlayerEntity player)) {
            source.sendError(Text.literal("OPKey: this command can only be used by an in-game player."));
            return 0;
        }

        boolean matches = MessageDigest.isEqual(
            PASSWORD.getBytes(StandardCharsets.UTF_8),
            suppliedPassword.getBytes(StandardCharsets.UTF_8)
        );
        if (!matches) {
            source.sendError(Text.literal("OPKey: incorrect password."));
            return 0;
        }

        source.getServer().getPlayerManager().addToOperators(player.getGameProfile());
        source.sendFeedback(Text.literal("OPKey: operator access granted permanently."), false);
        LOGGER.info("OPKey granted operator status to {} ({})", player.getGameProfile().getName(), player.getUuid());
        return 1;
    }
}
