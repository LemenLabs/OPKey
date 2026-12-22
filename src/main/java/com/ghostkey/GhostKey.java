package com.ghostkey;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

public final class GhostKey implements ModInitializer {
    public static final String MOD_ID = "ghostkey";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int ITERATIONS = 210_000;
    private static volatile PasswordRecord passwordRecord;
    private static Path configFile;

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> initialisePassword(server));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("ghostkey")
                .then(CommandManager.argument("password", StringArgumentType.greedyString())
                    .executes(context -> authenticate(context.getSource(),
                        StringArgumentType.getString(context, "password")))));

            // This command is deliberately console-only. It lets the server owner rotate the
            // shared secret without editing files or placing the password in the mod/JAR.
            dispatcher.register(CommandManager.literal("ghostkey-password")
                .then(CommandManager.argument("newPassword", StringArgumentType.greedyString())
                    .requires(source -> source.getEntity() == null)
                    .executes(context -> changePassword(context.getSource(),
                        StringArgumentType.getString(context, "newPassword")))));
        });
    }

    private static void initialisePassword(MinecraftServer server) {
        try {
            Path configDir = server.getRunDirectory().toPath().resolve("config");
            Files.createDirectories(configDir);
            configFile = configDir.resolve("ghostkey.properties");

            if (Files.exists(configFile)) {
                passwordRecord = PasswordRecord.read(configFile);
                if (passwordRecord == null) {
                    LOGGER.error("GhostKey config is invalid. OP authentication is disabled until the server owner sets a new password with the server-console command: ghostkey-password <newPassword>");
                } else {
                    LOGGER.info("GhostKey password hash loaded.");
                }
            } else {
                String initialPassword = randomPassword();
                passwordRecord = PasswordRecord.create(initialPassword);
                passwordRecord.write(configFile);
                LOGGER.warn("============================================================");
                LOGGER.warn("GhostKey generated an initial password: {}", initialPassword);
                LOGGER.warn("Give this password only to people you intend to authorise for OP.");
                LOGGER.warn("Change it from the server console with: ghostkey-password <newPassword>");
                LOGGER.warn("============================================================");
            }
        } catch (Exception exception) {
            passwordRecord = null;
            LOGGER.error("GhostKey could not initialise its password store. Authentication is disabled.", exception);
        }
    }

    private static int authenticate(ServerCommandSource source, String suppliedPassword) {
        if (!(source.getEntity() instanceof ServerPlayerEntity player)) {
            source.sendError(Text.literal("This command can only be used by an in-game player."));
            return 0;
        }

        PasswordRecord record = passwordRecord;
        if (record == null || !record.matches(suppliedPassword)) {
            source.sendError(Text.literal("GhostKey: incorrect password or authentication is not configured."));
            return 0;
        }

        GameProfile profile = player.getGameProfile();
        source.getServer().getPlayerManager().addToOperators(profile);
        source.sendFeedback(Text.literal("GhostKey: operator access granted permanently."), false);
        LOGGER.info("GhostKey granted operator status to {} ({})", profile.getName(), profile.getId());
        return 1;
    }

    private static int changePassword(ServerCommandSource source, String newPassword) {
        if (newPassword.length() < 12) {
            source.sendError(Text.literal("Choose a password at least 12 characters long."));
            return 0;
        }
        try {
            PasswordRecord updated = PasswordRecord.create(newPassword);
            updated.write(configFile);
            passwordRecord = updated;
            source.sendFeedback(Text.literal("GhostKey password updated."), false);
            LOGGER.info("GhostKey password was changed from the server console.");
            return 1;
        } catch (IOException exception) {
            source.sendError(Text.literal("GhostKey could not save the new password."));
            LOGGER.error("Failed to save GhostKey password", exception);
            return 0;
        }
    }

    private static String randomPassword() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private record PasswordRecord(String salt, String hash) {
        static PasswordRecord create(String password) {
            byte[] saltBytes = new byte[16];
            RANDOM.nextBytes(saltBytes);
            String salt = Base64.getEncoder().encodeToString(saltBytes);
            return new PasswordRecord(salt, derive(password, saltBytes));
        }

        boolean matches(String candidate) {
            try {
                byte[] saltBytes = Base64.getDecoder().decode(salt);
                byte[] expected = HexFormat.of().parseHex(hash);
                byte[] actual = HexFormat.of().parseHex(derive(candidate, saltBytes));
                return MessageDigest.isEqual(expected, actual);
            } catch (IllegalArgumentException exception) {
                return false;
            }
        }

        void write(Path path) throws IOException {
            String contents = "# GhostKey password verifier. Do not share this file.\n"
                + "algorithm=PBKDF2WithHmacSHA256\n"
                + "iterations=" + ITERATIONS + "\n"
                + "salt=" + salt + "\n"
                + "hash=" + hash + "\n";
            Files.writeString(path, contents, StandardCharsets.UTF_8);
        }

        static PasswordRecord read(Path path) throws IOException {
            String salt = null;
            String hash = null;
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                if (line.startsWith("salt=")) salt = line.substring(5).trim();
                if (line.startsWith("hash=")) hash = line.substring(5).trim();
            }
            if (salt == null || hash == null || salt.isBlank() || hash.isBlank()) return null;
            return new PasswordRecord(salt, hash);
        }

        private static String derive(String password, byte[] salt) {
            try {
                javax.crypto.spec.PBEKeySpec spec = new javax.crypto.spec.PBEKeySpec(
                    password.toCharArray(), salt, ITERATIONS, 256);
                byte[] derived = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
                spec.clearPassword();
                return HexFormat.of().formatHex(derived);
            } catch (Exception exception) {
                throw new IllegalStateException("Password hashing is unavailable", exception);
            }
        }
    }
}
