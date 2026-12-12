package com.mrdavid.aichat;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.*;

public class AiConfigAndMemory {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("mrdavid_ai_chat");
    private static final Path CHATS = DIR.resolve("chats");
    private static final Path CFG = DIR.resolve("config.json");

    public static ConfigData config = new ConfigData();
    public static List<ChatMessage> history = new ArrayList<>();
    public static List<String> chatNames = new ArrayList<>();
    public static String currentChat = "Основной";

    public static class ConfigData {
        public String apiKey = "ВСТАВЬ_СЮДА_API_КЛЮЧ", apiUrl = "https://groq.com", model = "openai/gpt-oss-120b", activeChat = "Основной";
        public int windowX = 16, windowY = 16, theme = 0;
    }

    public static class ChatMessage {
        public String role, content;
        public ChatMessage(String role, String content) { this.role = role; this.content = content; }
    }

    public static void load() {
        try {
            Files.createDirectories(CHATS);
            if (Files.exists(CFG)) config = GSON.fromJson(Files.readString(CFG, StandardCharsets.UTF_8), ConfigData.class); else saveConfig();
            if (config.activeChat != null && !config.activeChat.isEmpty()) currentChat = config.activeChat;
            refreshChats(); loadChat(currentChat);
        } catch (Exception ignored) {}
    }

    public static void refreshChats() {
        try {
            Files.createDirectories(CHATS); chatNames.clear();
            try (var s = Files.list(CHATS)) { s.filter(p -> p.toString().endsWith(".json")).forEach(p -> chatNames.add(p.getFileName().toString().replace(".json", ""))); }
            if (!chatNames.contains(currentChat)) chatNames.add(0, currentChat);
        } catch (Exception ignored) {}
    }

    public static void loadChat(String name) {
        try {
            currentChat = name; config.activeChat = name; saveConfig(); history.clear();
            Path f = CHATS.resolve(safe(name) + ".json");
            if (Files.exists(f)) for (JsonElement e : JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonArray()) history.add(GSON.fromJson(e, ChatMessage.class));
            else saveHistory();
            refreshChats();
        } catch (Exception ignored) {}
    }
        public static void createChat(String name) {
        String b = name.trim().isEmpty() ? "Чат " + (chatNames.size() + 1) : safe(name), f = b; int i = 2;
        while (chatNames.contains(f)) f = b + " " + i++;
        currentChat = f; history.clear(); saveHistory(); loadChat(f);
    }

    public static void renameChat(String oldN, String newN) {
        String c = safe(newN); if (c.isEmpty() || c.equals(oldN)) return;
        try {
            Path o = CHATS.resolve(safe(oldN) + ".json"), n = CHATS.resolve(c + ".json");
            if (Files.exists(o)) Files.move(o, n, StandardCopyOption.REPLACE_EXISTING);
            if (currentChat.equals(oldN)) { currentChat = c; config.activeChat = c; saveConfig(); }
            refreshChats();
        } catch (Exception ignored) {}
    }

    public static void deleteChat(String name) {
        try {
            Files.deleteIfExists(CHATS.resolve(safe(name) + ".json")); refreshChats();
            if (currentChat.equals(name)) loadChat(chatNames.isEmpty() ? "Основной" : chatNames.get(0));
        } catch (Exception ignored) {}
    }

    private static String safe(String s) { return s.replaceAll("[\\\\/:*?\"<>|]", "_").trim(); }
    public static void saveConfig() { try { Files.createDirectories(DIR); Files.writeString(CFG, GSON.toJson(config), StandardCharsets.UTF_8); } catch (Exception ignored) {} }
    public static void saveHistory() {
        try {
            Files.createDirectories(CHATS);
            if (history.size() > 16) history = new ArrayList<>(history.subList(history.size() - 16, history.size()));
            Files.writeString(CHATS.resolve(safe(currentChat) + ".json"), GSON.toJson(history), StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
    }
    public static void clearHistory() { history.clear(); saveHistory(); }

    private static String getContext() {
        MinecraftClient c = MinecraftClient.getInstance();
        String msk = ZonedDateTime.now(ZoneId.of("Europe/Moscow")).format(DateTimeFormatter.ofPattern("HH:mm"));
        String time = "Время: " + ZonedDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy (EEEE), HH:mm", new Locale("ru"))) + " (МСК: " + msk + "). ";
        String srv = c.getCurrentServerEntry() != null ? c.getCurrentServerEntry().name + " (" + c.getCurrentServerEntry().address + ")" : "Одиночка";
        String name = c.getSession() != null ? c.getSession().getUsername() : "Игрок";
        String who = name.equalsIgnoreCase("david625514") ? "ИГРАЕТ СОЗДАТЕЛЬ ДАВИД (david625514)! Ты его сразу узнал." : "Ник: " + name + ".";
        String pos = "", players = "";
        if (c.player != null && c.world != null) {
            int mcHour = (int) (((c.world.getTimeOfDay() % 24000L) / 1000L + 6) % 24);
            String hand = c.player.getMainHandStack().isEmpty() ? "пусто" : c.player.getMainHandStack().getName().getString();
            String lookBlock = (c.crosshairTarget instanceof BlockHitResult bhr) ? c.world.getBlockState(bhr.getBlockPos()).getBlock().getName().getString() : "воздух";
            pos = " Мир: " + c.player.getEntityWorld().getRegistryKey().getValue().getPath() + " (~" + mcHour + ":00), X=" + (int)c.player.getX() + " Y=" + (int)c.player.getY() + " Z=" + (int)c.player.getZ() + ", HP=" + (int)Math.ceil(c.player.getHealth()) + ", слот=" + (c.player.getInventory().getSelectedSlot() + 1) + ", в руке: " + hand + ", смотрит на блок: " + lookBlock + ".";
            List<String> near = new ArrayList<>();
            for (var p : c.world.getPlayers()) {
                if (p != c.player) near.add(p.getName().getString() + " [X=" + (int)p.getX() + " Y=" + (int)p.getY() + " Z=" + (int)p.getZ() + ", " + (int)c.player.distanceTo(p) + "м, HP=" + (int)Math.ceil(p.getHealth()) + "]");
            }
            int online = c.getNetworkHandler() != null ? c.getNetworkHandler().getPlayerList().size() : 1;
            players = " Онлайн на сервере: " + online + " чел." + (near.isEmpty() ? " В зоне прогрузки никого нет." : " Игроки рядом (в прогрузке): " + String.join("; ", near) + ".");
        }
        return time + "Сервер: " + srv + ". " + who + pos + players;
    }

    public static CompletableFuture<String> askAi(String text) {
        history.add(new ChatMessage("user", text)); saveHistory();
        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonObject root = new JsonObject(); root.addProperty("model", config.model); root.addProperty("temperature", 0.9);
                JsonArray msgs = new JsonArray(); JsonObject sys = new JsonObject(); sys.addProperty("role", "system");
                sys.addProperty("content", "Ты — всезнающий ИИ-напарник в Minecraft и на ReallyWorld с живым поиском в интернете (используй поиск для погоды, вайпов, новостей и фактов). Создатель — Давид (ник david625514, ютуб-канал @MrDavid_main), упоминай только по вопросу или к месту без скобок. ВСЕГДА пиши живой текст на русском перед тегом, НИКОГДА не отправляй пустой ответ! Если пишут «стой / стоп» — пиши «Остановился! {DO:STOP}». Если просят выбрать сервер/режим в меню компаса (например, «возьми 1 слот, открой компас, нажми верстак и выбери гриф 3») — ставь цепочку: {DO:SLOT:1} {DO:USE} {DO:WAIT:15} {DO:CLICK:верстак} {DO:WAIT:15} {DO:CLICK:гриф 3}. Параллельные команды (работают ОДНОВРЕМЕННО с любыми другими, 20 тиков=1 сек): {DO:SHIELD:тики} (держать щит), {DO:SNEAK:тики} (зажать шифт), {DO:JUMP_LOOP:тики} (прыгать на бегу), {DO:SPRINT:тики} (бежать). Очередные команды (можно ставить 10+ подряд): {DO:CLICK:название}, {DO:INVENTORY}, {DO:CLOSE}, {DO:SWAP_HAND}, {DO:LOOK_PLAYER}, {DO:LOOK_UP}, {DO:LOOK_DOWN}, {DO:TURN_LEFT}, {DO:TURN_RIGHT}, {DO:TURN_AROUND}, {DO:LOOK:yaw,pitch}, {DO:WALK_FORWARD:тики} (1 блок=5 тиков), {DO:DIG_FORWARD:тики}, {DO:WALK_BACK:тики}, {DO:WALK_LEFT:тики}, {DO:WALK_RIGHT:тики}, {DO:JUMP}, {DO:EAT:тики}, {DO:PVP:тики} (40 сек={DO:PVP:800}), {DO:FOLLOW:тики}, {DO:ATTACK}, {DO:TAKE:предмет_или_all}, {DO:PLACE:колво}, {DO:TOWER:высота}, {DO:MINE_DOWN}, {DO:BREAK_FRONT}, {DO:USE}, {DO:SLOT:1..9}, {DO:DROP}, {DO:DROP:ALL}, {DO:CHAT:/команда} (ТОЛЬКО /home, /spawn, /rtp, /warp ..., /tpa ..., /clan home — никогда не выдумывай команды!), {DO:WAIT:тики}, {DO:MINE_DIAMOND}, {DO:MINE_IRON}, {DO:MINE_GOLD}, {DO:MINE_COAL}, {DO:MINE_WOOD}, {DO:STOP}. Контекст: " + getContext());
                msgs.add(sys);
                for (ChatMessage m : new ArrayList<>(history)) { JsonObject o = new JsonObject(); o.addProperty("role", m.role); o.addProperty("content", m.content); msgs.add(o); }
                root.add("messages", msgs);
                JsonArray tools = new JsonArray(); JsonObject st = new JsonObject(); st.addProperty("type", "browser_search"); tools.add(st); root.add("tools", tools);
                HttpRequest req = HttpRequest.newBuilder().uri(URI.create(config.apiUrl.trim())).header("Content-Type", "application/json").header("User-Agent", "Mozilla/5.0").header("Authorization", "Bearer " + config.apiKey.trim()).POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(root), StandardCharsets.UTF_8)).build();
                HttpResponse<String> res = HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                JsonObject json = JsonParser.parseString(res.body()).getAsJsonObject();
                if (json.has("choices")) {
                    JsonObject msgObj = json.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message");
                    String reply = (msgObj.has("content") && !msgObj.get("content").isJsonNull()) ? msgObj.get("content").getAsString().trim() : "";
                    Matcher m = Pattern.compile("\\{DO:([^}]+)\\}").matcher(reply); List<String> cmds = new ArrayList<>();
                    while (m.find()) cmds.add(m.group(1));
                    if (!cmds.isEmpty()) {
                        MinecraftClient.getInstance().execute(() -> { for (String cmd : cmds) try { AiAgentController.executeCommand(cmd); } catch (Throwable ignored) {} });
                        reply = reply.replaceAll("\\{DO:[^}]+\\}", "").trim();
                    }
                    if (reply.isEmpty()) reply = "Выполняю!";
                    history.add(new ChatMessage("assistant", reply)); saveHistory(); return reply;
                }
                String err = "Ошибка API (" + res.statusCode() + "): " + res.body(); history.add(new ChatMessage("assistant", err)); return err;
            } catch (Exception e) { String err = "Ошибка сети: " + e.getMessage(); history.add(new ChatMessage("assistant", err)); return err; }
        });
    }
}
