package com.mrdavid.aichat;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AiConfigAndMemory {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve("mrdavid_ai_chat");
    private static final Path CONFIG_FILE = CONFIG_DIR.resolve("config.json");
    private static final Path HISTORY_FILE = CONFIG_DIR.resolve("history.json");

    public static ConfigData config = new ConfigData();
    public static List<ChatMessage> history = new ArrayList<>();

    public static class ConfigData {
        public String apiKey = "ВСТАВЬ_СЮДА_API_КЛЮЧ";
        public String apiUrl = "https://groq.com";
        public String model = "llama-3.1-8b-instant";
        public int windowX = 16;
        public int windowY = 16;
    }

    public static class ChatMessage {
        public String role;
        public String content;

        public ChatMessage(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    public static void load() {
        try {
            Files.createDirectories(CONFIG_DIR);
            if (Files.exists(CONFIG_FILE)) {
                config = GSON.fromJson(Files.readString(CONFIG_FILE, StandardCharsets.UTF_8), ConfigData.class);
            } else {
                saveConfig();
            }

            if (Files.exists(HISTORY_FILE)) {
                JsonArray arr = JsonParser.parseString(Files.readString(HISTORY_FILE, StandardCharsets.UTF_8)).getAsJsonArray();
                history.clear();
                for (JsonElement el : arr) {
                    history.add(GSON.fromJson(el, ChatMessage.class));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void saveConfig() {
        try {
            Files.createDirectories(CONFIG_DIR);
            Files.writeString(CONFIG_FILE, GSON.toJson(config), StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void saveHistory() {
        try {
            Files.createDirectories(CONFIG_DIR);
            if (history.size() > 20) {
                history = new ArrayList<>(history.subList(history.size() - 20, history.size()));
            }
            Files.writeString(HISTORY_FILE, GSON.toJson(history), StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void clearHistory() {
        history.clear();
        saveHistory();
    }

    private static String getContextInfo() {
        MinecraftClient client = MinecraftClient.getInstance();
        String serverInfo = "Одиночная игра (Singleplayer)";
        if (client.getCurrentServerEntry() != null) {
            serverInfo = client.getCurrentServerEntry().name + " (IP: " + client.getCurrentServerEntry().address + ")";
        }
        String playerName = client.getSession() != null ? client.getSession().getUsername() : "Игрок";
        return "Текущий сервер игрока: " + serverInfo + ". Ник игрока: " + playerName + ".";
    }

    public static CompletableFuture<String> askAi(String userText) {
        load();
        history.add(new ChatMessage("user", userText));
        saveHistory();

        return CompletableFuture.supplyAsync(() -> {
            try {
                if (config.apiKey == null || config.apiKey.isEmpty() || config.apiKey.equals("ВСТАВЬ_СЮДА_API_КЛЮЧ")) {
                    String err = "Ошибка: вставь API-ключ в config.json!";
                    history.add(new ChatMessage("assistant", err));
                    return err;
                }

                JsonObject root = new JsonObject();
                root.addProperty("model", config.model);

                JsonArray messages = new JsonArray();

                JsonObject systemMsg = new JsonObject();
                systemMsg.addProperty("role", "system");
                systemMsg.addProperty("content",
                        "Ты — умный ИИ-помощник внутри игры Minecraft. " +
                        "Тебя создал Давид (ник: david625514, YouTube-канал: @MrDavid_main). " +
                        "Если спрашивают, кто тебя создал, отвечай, что Давид (@MrDavid_main). " +
                        "Отвечай строго на русском языке, кратко и понятно. " +
                        "Если игрок просит выполнить действие, добавь в конец ответа команду: " +
                        "[CMD:MINE_DIAMOND], [CMD:MINE_IRON], [CMD:MINE_GOLD], [CMD:MINE_COAL], [CMD:MINE_WOOD], [CMD:WALK_FORWARD], [CMD:JUMP], [CMD:STOP]. " +
                        getContextInfo()
                );
                messages.add(systemMsg);

                for (ChatMessage msg : history) {
                    JsonObject obj = new JsonObject();
                    obj.addProperty("role", msg.role);
                    obj.addProperty("content", msg.content);
                    messages.add(obj);
                }

                root.add("messages", messages);

                HttpClient client = HttpClient.newHttpClient();
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(config.apiUrl.trim()))
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "Mozilla/5.0")
                        .header("Authorization", "Bearer " + config.apiKey.trim())
                        .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(root), StandardCharsets.UTF_8))
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                JsonObject jsonResponse = JsonParser.parseString(response.body()).getAsJsonObject();

                if (jsonResponse.has("choices")) {
                    String rawReply = jsonResponse.getAsJsonArray("choices")
                            .get(0).getAsJsonObject()
                            .getAsJsonObject("message")
                            .get("content").getAsString().trim();

                    Matcher matcher = Pattern.compile("\\[CMD:([A-Z_]+)\\]").matcher(rawReply);
                    if (matcher.find()) {
                        String cmd = matcher.group(1);
                        MinecraftClient.getInstance().execute(() -> AiAgentController.executeCommand(cmd));
                        rawReply = rawReply.replace(matcher.group(0), "").trim();
                    }

                    history.add(new ChatMessage("assistant", rawReply));
                    saveHistory();
                    return rawReply;
                } else {
                    String err = "Ошибка API (" + response.statusCode() + "): " + response.body();
                    history.add(new ChatMessage("assistant", err));
                    return err;
                }
            } catch (Exception e) {
                String err = "Ошибка сети: " + e.getMessage();
                history.add(new ChatMessage("assistant", err));
                return err;
            }
        });
    }
}
