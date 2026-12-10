package pl.novarynek;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryOps;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Read-only snapshot of slots already delivered to the client. No network actions. */
public final class MarketSync {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("novarynek-sync.json");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Pattern TITLE = Pattern.compile("(?iu)^\\s*rynek\\s*\\(\\s*(\\d+)\\s*/\\s*(\\d+)\\s*\\)\\s*$");
    private static final Pattern SELLER = Pattern.compile("(?iu)(?:wystawił|sprzedawca)\\s*:\\s*(.+)");
    private static final Pattern PRICE = Pattern.compile("(?iu)(?:koszt|cena)\\s*:\\s*\\$?\\s*([0-9][0-9 ,.\\u00a0\\u202f]*)\\s*\\$?\\s*$");
    private static final int CAP = 500;
    private static JsonObject root;
    private static GenericContainerScreen lastScreen;
    private static String lastTitle = "";
    private static List<ItemStack> lastStacks = List.of();
    private static int stable;
    private static boolean captured;
    private MarketSync() {}

    private static JsonObject data() {
        if (root == null) {
            root = new JsonObject();
            root.addProperty("enabled", false);
            root.add("pages", new JsonObject());
            if (Files.exists(FILE)) try {
                JsonObject saved = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
                if (saved.has("enabled") && saved.get("enabled").isJsonPrimitive() && saved.has("pages") && saved.get("pages").isJsonObject()) root = saved;
            } catch (Exception e) { NovaRynekClient.LOGGER.warn("Nie odczytano cache synchronizacji", e); }
        }
        return root;
    }
    public static boolean enabled() { return data().get("enabled").getAsBoolean(); }
    private static JsonObject pages() { return data().getAsJsonObject("pages"); }
    public static int pageCount() { return pages().size(); }
    public static void toggle() throws IOException {
        boolean before = enabled();
        data().addProperty("enabled", !before);
        try { save(); } catch (IOException e) { data().addProperty("enabled", before); throw e; }
        reset();
    }
    private static void save() throws IOException {
        Files.createDirectories(FILE.getParent());
        Path tmp = Files.createTempFile(FILE.getParent(), "novarynek-sync-", ".tmp");
        try {
            Files.writeString(tmp, GSON.toJson(data()), StandardCharsets.UTF_8);
            try { Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(tmp); }
    }
    private static void reset() {
        lastScreen = null; lastTitle = ""; lastStacks = List.of(); stable = 0; captured = false;
    }
    private static boolean target(MinecraftClient mc) {
        if (mc.getCurrentServerEntry() == null) return false;
        String host = mc.getCurrentServerEntry().address.toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "");
        return host.equals("anarchia.gg") || host.endsWith(".anarchia.gg");
    }
    public static void tick(MinecraftClient mc) {
        if (!enabled() || mc.world == null || !target(mc) || !(mc.currentScreen instanceof GenericContainerScreen screen)) { reset(); return; }
        String title = screen.getTitle().getString().replaceAll("§.", "");
        Matcher matcher = TITLE.matcher(title);
        if (!matcher.matches() || screen.getScreenHandler().getRows() != 6) { reset(); return; }
        int page;
        try { page = Integer.parseInt(matcher.group(1)); } catch (NumberFormatException e) { reset(); return; }
        if (page < 1 || page > CAP) { reset(); return; }
        List<ItemStack> stacks = new ArrayList<>(28);
        for (int i = 0; i < 28; i++) stacks.add(screen.getScreenHandler().getSlot((i / 7) * 9 + 2 + i % 7).getStack());
        boolean changed = screen != lastScreen || !title.equals(lastTitle) || lastStacks.size() != stacks.size();
        if (!changed) for (int i = 0; i < stacks.size(); i++) if (!ItemStack.areEqual(stacks.get(i), lastStacks.get(i))) { changed = true; break; }
        if (changed) {
            lastScreen = screen; lastTitle = title; lastStacks = stacks.stream().map(ItemStack::copy).toList(); stable = 0; captured = false; return;
        }
        if (captured || ++stable < 10) return;
        captured = true;
        try { capture(mc, page, lastStacks); }
        catch (Exception e) { NovaRynekClient.LOGGER.warn("Błąd zapisu strony rynku", e); }
    }
    private static MarketOffer readOffer(ItemStack stack) {
        if (stack.isEmpty()) return null;
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return null;
        String seller = null;
        long price = 0;
        for (Text t : lore.lines()) {
            String line = t.getString().replaceAll("§.", "").strip();
            Matcher s = SELLER.matcher(line);
            if (s.find()) seller = s.group(1).strip();
            Matcher p = PRICE.matcher(line);
            if (p.find()) {
                String number = p.group(1).replaceAll("[\\s\\u00a0\\u202f]", "");
                // Accept integers, grouped thousands, and exact whole-dollar decimal amounts only.
                try {
                    if (number.matches("[0-9]{1,3}(,[0-9]{3})+")) number = number.replace(",", "");
                    else if (number.matches("[0-9]{1,3}(\\.[0-9]{3})+")) number = number.replace(".", "");
                    else if (number.matches("[0-9]+[.,]0{1,2}")) number = number.substring(0, number.length() - (number.endsWith("00") ? 3 : 2));
                    if (number.matches("[0-9]+")) price = Long.parseLong(number);
                } catch (NumberFormatException ignored) { price = 0; }
            }
        }
        return seller != null && !seller.isBlank() && price > 0 && price <= WalletConfig.MAX_LIMIT ? new MarketOffer(seller, price, stack.copy(), true) : null;
    }
    private static void capture(MinecraftClient mc, int page, List<ItemStack> stacks) throws IOException {
        var ops = RegistryOps.of(JsonOps.INSTANCE, mc.world.getRegistryManager());
        JsonArray rows = new JsonArray();
        for (ItemStack stack : stacks) {
            MarketOffer offer = readOffer(stack);
            if (offer == null) continue;
            try {
                JsonObject row = new JsonObject();
                row.addProperty("seller", offer.seller()); row.addProperty("price", offer.price());
                row.add("stack", ItemStack.CODEC.encodeStart(ops, offer.stack()).getOrThrow());
                rows.add(row);
            } catch (RuntimeException e) { NovaRynekClient.LOGGER.debug("Pominięto przedmiot rynku", e); }
        }
        if (rows.isEmpty()) return; // Do not replace good cache with a loading placeholder.
        String key = Integer.toString(page);
        JsonElement previous = pages().get(key);
        if (rows.equals(previous)) return;
        pages().add(key, rows);
        try { save(); } catch (IOException e) { if (previous == null) pages().remove(key); else pages().add(key, previous); throw e; }
    }
    public static List<MarketOffer> load(MinecraftClient mc) {
        if (mc.world == null || !enabled()) return List.of();
        var ops = RegistryOps.of(JsonOps.INSTANCE, mc.world.getRegistryManager());
        List<MarketOffer> list = new ArrayList<>();
        for (int i = 1; i <= CAP; i++) {
            JsonElement page = pages().get(Integer.toString(i));
            if (page == null || !page.isJsonArray()) continue;
            for (JsonElement element : page.getAsJsonArray()) try {
                JsonObject row = element.getAsJsonObject();
                long price = row.get("price").getAsLong();
                ItemStack stack = ItemStack.CODEC.parse(ops, row.get("stack")).getOrThrow();
                if (!stack.isEmpty() && price > 0 && price <= WalletConfig.MAX_LIMIT) list.add(new MarketOffer(row.get("seller").getAsString(), price, stack, true));
            } catch (RuntimeException e) { NovaRynekClient.LOGGER.debug("Pominięto zapisaną ofertę", e); }
        }
        return List.copyOf(list);
    }
}
