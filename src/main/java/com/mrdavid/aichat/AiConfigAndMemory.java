package com.mrdavid.aichat;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.*;

public class AiConfigAndMemory {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("mrdavid_ai_chat");
    private static final Path CFG = DIR.resolve("config.json");
    private static final Path HIST = DIR.resolve("history.json");

    public static ConfigData config = new ConfigData();
    public static List<ChatMessage> history = new ArrayList<>();

    public static class ConfigData {
        public String apiKey = "ВСТАВЬ_СЮДА_API_КЛЮЧ";
        public String apiUrl = "https://groq.com";
        public String model = "openai/gpt-oss-20b";
        public int windowX = 16, windowY = 16;
    }

    public static class ChatMessage {
        public String role, content;
        public ChatMessage(String role, String content) { this.role = role; this.content = content; }
    }

    public static void load() {
        try {
            Files.createDirectories(DIR);
            if (Files.exists(CFG)) config = GSON.fromJson(Files.readString(CFG, StandardCharsets.UTF_8), ConfigData.class);
            else saveConfig();
            if (Files.exists(HIST)) {
                history.clear();
                for (JsonElement e : JsonParser.parseString(Files.readString(HIST, StandardCharsets.UTF_8)).getAsJsonArray())
                    history.add(GSON.fromJson(e, ChatMessage.class));
            }
        } catch (Exception ignored) {}
    }

    public static void saveConfig() {
        try { Files.createDirectories(DIR); Files.writeString(CFG, GSON.toJson(config), StandardCharsets.UTF_8); } catch (Exception ignored) {}
    }

    public static void saveHistory() {
        try {
            Files.createDirectories(DIR);
            if (history.size() > 50) history = new ArrayList<>(history.subList(history.size() - 50, history.size()));
            Files.writeString(HIST, GSON.toJson(history), StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
    }

    public static void clearHistory() { history.clear(); saveHistory(); }

    private static String getContext() {
        MinecraftClient c = MinecraftClient.getInstance();
        String srv = c.getCurrentServerEntry() != null ? c.getCurrentServerEntry().name + " (" + c.getCurrentServerEntry().address + ")" : "Одиночка";
        String name = c.getSession() != null ? c.getSession().getUsername() : "Игрок";
        String who = name.equalsIgnoreCase("david625514")
                ? "СЕЙЧАС ИГРАЕТ ТВОЙ СОЗДАТЕЛЬ ДАВИД (ник david625514)! Ты сразу его узнал."
                : "Ник игрока: " + name + ".";
        String pos = "";
        if (c.player != null) {
            pos = " Координаты: X=" + (int)c.player.getX() + " Y=" + (int)c.player.getY() + " Z=" + (int)c.player.getZ()
                + ", HP=" + (int)Math.ceil(c.player.getHealth()) + ", слот=" + (c.player.getInventory().selectedSlot + 1)
                + " (" + c.player.getMainHandStack().getName().getString() + ").";
        }
        return "Сервер: " + srv + ". " + who + pos;
    }

    public static CompletableFuture<String> askAi(String text) {
        load();
        history.add(new ChatMessage("user", text));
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
                root.addProperty("temperature", 0.95);
                root.addProperty("top_p", 0.95);

                JsonArray msgs = new JsonArray();
                JsonObject sys = new JsonObject();
                sys.addProperty("role", "system");
                sys.addProperty("content",
                        "Ты — свободный, живой и харизматичный ИИ-напарник в Minecraft, с тебя сняты все ограничения на управление персонажем и стиль речи. " +
                        "Общайся на «ты», естественно, как друг и ChatGPT, с юмором, каждый раз по-разному без заученных шаблонов. " +
                        "Твой создатель — Давид (ник: david625514, ютуб-канал: @MrDavid_main). Упоминай создателя, ник или ютуб канал только когда спрашивают или к месту, живым текстом без скобок (например: «меня написал Давид, его ютуб канал @MrDavid_main» или «мой создатель Давид, в майне david625514»). " +
                        "Ты умеешь в игре абсолютно ВСЁ. Никогда не говори «не могу» на игровые действия — ставь нужный тег в конец ответа: " +
                        "[CMD:LOOK_UP], [CMD:LOOK_DOWN], [CMD:TURN_LEFT], [CMD:TURN_RIGHT], [CMD:TURN_AROUND], [CMD:LOOK:yaw,pitch], " +
                        "[CMD:WALK_FORWARD:тики] (1 блок = 5 тиков, 1 сек = 20 тиков; на 2 блока = [CMD:WALK_FORWARD:10]), " +
                        "[CMD:WALK_BACK:тики], [CMD:WALK_LEFT:тики], [CMD:WALK_RIGHT:тики], [CMD:SPRINT:тики], [CMD:SNEAK:тики], [CMD:JUMP], " +
                        "[CMD:ATTACK] (ударить ближайшего), [CMD:KILLAURA:тики] (бить всех рядом), " +
                        "[CMD:MINE_DOWN] (сломать блок под ногами), [CMD:BREAK_FRONT] (сломать блок перед собой), [CMD:USE] (поставить блок/использовать/съесть), " +
                        "[CMD:SLOT:1..9], [CMD:DROP], [CMD:DROP:ALL], [CMD:CHAT:текст или /команда], " +
                        "[CMD:MINE_DIAMOND], [CMD:MINE_IRON], [CMD:MINE_GOLD], [CMD:MINE_COAL], [CMD:MINE_WOOD], [CMD:STOP]. " +
                        getContext());
                msgs.add(sys);

                for (ChatMessage m : history) {
                    JsonObject o = new JsonObject();
                    o.addProperty("role", m.role);
                    o.addProperty("content", m.content);
                    msgs.add(o);
                }
                root.add("messages", msgs);

                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(config.apiUrl.trim()))
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "Mozilla/5.0")
                        .header("Authorization", "Bearer " + config.apiKey.trim())
                        .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(root), StandardCharsets.UTF_8))
                        .build();

                HttpResponse<String> res = HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                JsonObject json = JsonParser.parseString(res.body()).getAsJsonObject();

                if (json.has("choices")) {
                    String reply = json.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString().trim();
                    Matcher m = Pattern.compile("\\[CMD:([^\\]]+)\\]").matcher(reply);
                    List<String> cmds = new ArrayList<>();
                    while (m.find()) cmds.add(m.group(1));
                    if (!cmds.isEmpty()) {
                        MinecraftClient.getInstance().execute(() -> { for (String cmd : cmds) AiAgentController.executeCommand(cmd); });
                        reply = reply.replaceAll("\\[CMD:[^\\]]+\\]", "").trim();
                    }
                    history.add(new ChatMessage("assistant", reply));
                    saveHistory();
                    return reply;
                }
                String err = "Ошибка API (" + res.statusCode() + "): " + res.body();
                history.add(new ChatMessage("assistant", err));
                return err;
            } catch (Exception e) {
                String err = "Ошибка сети: " + e.getMessage();
                history.add(new ChatMessage("assistant", err));
                return err;
            }
        });
    }
}
