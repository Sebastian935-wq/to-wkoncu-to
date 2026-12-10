package pl.novarynek;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Comparator;
import java.util.Locale;
import net.minecraft.registry.Registries;

/** Zwykły Screen, a nie HandledScreen: nie posiada synchronizowanych slotów. */
public final class MarketScreen extends Screen {
    private static final Identifier CHEST = Identifier.ofVanilla("textures/gui/container/generic_54.png");
    private static final int GUI_WIDTH = 176;
    private static final int GUI_HEIGHT = 222;
    private static final int SLOTS = 54;
    private static final int OWN = 45, EXPIRED = 46, SEARCH = 47, PREV = 48,
        CLOSE = 49, NEXT = 50, HELP = 52, SORT = 53;
    private static final int PAGE_SIZE = 28;
    private static final String[] CATEGORY_NAMES = {"NARZĘDZI", "UZBROJENIA", "KSIĄG", "SPECJALNE"};
    private static final Formatting[] CATEGORY_COLORS = {Formatting.DARK_AQUA, Formatting.GOLD, Formatting.DARK_PURPLE, Formatting.DARK_RED};
    private static final String[][] SUB = {
        {"Wszystko", "Miecze", "Kilofy", "Łopaty", "Siekiery", "Motyki", "Łuki", "Trójzęby"},
        {"Wszystko", "Hełmy", "Napierśniki", "Spodnie", "Buty", "Elytry", "Kostiumy"},
        {"Wszystko", "Otrucie przeciwnika", "Niepodpalania", "Pośpiechu", "Regeneracja", "Szybkości", "Spowolnienia", "Wampiryzmu", "Vouchery", "Uniku", "Obrażenia krytycznego", "Ukąszenia", "Wytrzymałości"},
        {"Wszystko", "Serca", "Eventówki (stałe)", "Eventówki (zużywalne)", "Przydatne", "Klucze", "Pety", "Potki"}
    };
    private static final String[] SORT_NAMES = {"Brak motywu", "Najwyższej ceny", "Najniższej ceny", "Najnowsze", "Najstarsze"};
    private final MinecraftClient mc;
    private final ItemStack[] icons = new ItemStack[SLOTS];
    private final MarketOffer[] mappedOffers = new MarketOffer[SLOTS];
    private List<MarketOffer> offers = List.of();
    private int page, pages = 1, category = -1, sub, sort;
    private boolean ownOnly, expiredOnly, searching;
    private String query = "";
    private int left;
    private int top;
    private Text status = Text.empty();

    public MarketScreen(MinecraftClient mc) {
        super(Text.literal("Rynek lokalny"));
        this.mc = mc;
        reload();
    }

    @Override
    protected void init() {
        left = (width - GUI_WIDTH) / 2;
        top = (height - GUI_HEIGHT) / 2;
    }

    private void reload() {
        try {
            List<MarketOffer> synced = MarketSync.load(mc);
            if (!synced.isEmpty()) {
                offers = synced;
                status = Text.literal("Kopia ofert /ah - DEMO");
                rebuildIcons();
                return;
            }
            MarketConfig.Loaded loaded = MarketConfig.load(mc);
            offers = loaded.offers();
            status = Text.empty();
            if (loaded.skipped() > 0 || loaded.overflow() > 0) {
                status = MarketText.part("Pominięto: " + (loaded.skipped() + loaded.overflow()) + " ofert", Formatting.YELLOW);
                NovaRynekClient.LOGGER.warn("Pominięto {} błędnych i {} nadmiarowych ofert", loaded.skipped(), loaded.overflow());
            }
        } catch (Exception e) {
            NovaRynekClient.LOGGER.warn("Nie udało się wczytać rynku", e);
            status = MarketText.part("Błąd config/fakerynek.json", Formatting.RED);
            NovaRynekClient.chat(mc, MarketText.error("Nie wczytano konfiguracji: " + e.getMessage()));
        }
        rebuildIcons();
    }

    private static String id(MarketOffer offer) {
        return Registries.ITEM.getId(offer.stack().getItem()).getPath();
    }

    private static String searchable(MarketOffer offer) {
        return (id(offer) + " " + offer.stack().getName().getString() + " " + offer.seller()).toLowerCase(Locale.ROOT);
    }

    private static int categoryOf(MarketOffer offer) {
        String id = id(offer);
        if (id.matches(".*_(sword|pickaxe|shovel|axe|hoe)$") || id.equals("bow") || id.equals("crossbow") || id.equals("trident") || id.equals("mace")) return 0;
        if (id.matches(".*_(helmet|chestplate|leggings|boots)$") || id.equals("elytra")) return 1;
        if (id.equals("enchanted_book") || id.equals("book")) return 2;
        return 3;
    }

    private static boolean subMatches(MarketOffer offer, int category, int sub) {
        if (sub == 0) return true;
        String id = id(offer), text = searchable(offer);
        return switch (category) {
            case 0 -> switch (sub) {
                case 1 -> id.endsWith("_sword"); case 2 -> id.endsWith("_pickaxe");
                case 3 -> id.endsWith("_shovel"); case 4 -> id.endsWith("_axe");
                case 5 -> id.endsWith("_hoe"); case 6 -> id.equals("bow") || id.equals("crossbow");
                case 7 -> id.equals("trident"); default -> false;
            };
            case 1 -> switch (sub) {
                case 1 -> id.endsWith("_helmet"); case 2 -> id.endsWith("_chestplate");
                case 3 -> id.endsWith("_leggings"); case 4 -> id.endsWith("_boots");
                case 5 -> id.equals("elytra"); case 6 -> text.contains("kostium"); default -> false;
            };
            case 2 -> text.contains(SUB[category][sub].toLowerCase(Locale.ROOT));
            case 3 -> switch (sub) {
                case 1 -> text.contains("serc"); case 2 -> text.contains("event") && !text.contains("zuży");
                case 3 -> text.contains("event") && text.contains("zuży");
                case 4 -> id.equals("totem_of_undying") || id.contains("golden_apple") || id.contains("ender_pearl");
                case 5 -> text.contains("klucz") || id.equals("tripwire_hook");
                case 6 -> text.contains("pet") || id.endsWith("_spawn_egg"); case 7 -> id.contains("potion"); default -> false;
            };
            default -> true;
        };
    }

    private void rebuildIcons() {
        Arrays.fill(icons, ItemStack.EMPTY);
        Arrays.fill(mappedOffers, null);
        String nick = mc.player == null ? "" : mc.player.getGameProfile().getName();
        List<MarketOffer> visible = new ArrayList<>();
        for (MarketOffer offer : offers) {
            if (expiredOnly || (ownOnly && !offer.seller().equalsIgnoreCase(nick))) continue;
            if (category >= 0 && (categoryOf(offer) != category || !subMatches(offer, category, sub))) continue;
            if (!searchable(offer).contains(query.toLowerCase(Locale.ROOT))) continue;
            visible.add(offer);
        }
        if (sort == 1) visible.sort(Comparator.comparingLong(MarketOffer::price).reversed());
        if (sort == 2) visible.sort(Comparator.comparingLong(MarketOffer::price));
        if (sort == 3) java.util.Collections.reverse(visible);
        pages = Math.max(1, (visible.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < PAGE_SIZE && page * PAGE_SIZE + i < visible.size(); i++) {
            int slot = (i / 7) * 9 + 2 + i % 7;
            MarketOffer offer = visible.get(page * PAGE_SIZE + i);
            mappedOffers[slot] = offer;
            icons[slot] = withMarketLore(offer);
        }
        for (int i = 0; i < 4; i++) icons[i * 9 + 1] = named(Items.GRAY_STAINED_GLASS_PANE, Text.empty());
        for (int i = 36; i < 45; i++) icons[i] = named(Items.GRAY_STAINED_GLASS_PANE, Text.empty());
        Item[] items = {Items.IRON_AXE, Items.DIAMOND_HELMET, Items.ENCHANTED_BOOK, Items.RED_DYE};
        for (int i = 0; i < 4; i++) {
            final int cat = i;
            long count = offers.stream().filter(o -> categoryOf(o) == cat).count();
            List<Text> lore = new ArrayList<>();
            lore.add(line("» Produktów w tej kategorii: " + count, Formatting.GRAY));
            lore.add(Text.empty()); lore.add(line("» Dostępne kategorie:", CATEGORY_COLORS[i]));
            for (int j = 0; j < SUB[i].length; j++) lore.add(line((category == i && sub == j ? "➤ " : "➤ ") + SUB[i][j], category == i && sub == j ? Formatting.YELLOW : Formatting.WHITE));
            lore.add(Text.empty()); lore.add(line("» Kliknij, aby wybrać ten filtr!", Formatting.GREEN));
            lore.add(line("PPM: następny podfiltr; LPM: reset", Formatting.GRAY));
            icons[i * 9] = control(items[i], Text.empty().append(line("Filtruj według ", Formatting.GRAY)).append(line(CATEGORY_NAMES[i], CATEGORY_COLORS[i])), lore);
        }
        icons[OWN] = control(Items.ENDER_CHEST, line("Twoje aktywne przedmioty", Formatting.GOLD), List.of(line("» Kliknij lewym, aby przejść!", Formatting.GREEN)));
        icons[EXPIRED] = control(Items.CHEST, line("Przedmioty, które wygasły", Formatting.GOLD), List.of(line("» Posiadasz 0 wygaśniętych przedmiotów!", Formatting.GRAY), line("» Kliknij lewym, aby przejść!", Formatting.GREEN)));
        icons[SEARCH] = control(Items.OAK_SIGN, line("Wyszukaj produkt", Formatting.YELLOW), List.of(line("» Kliknij lewym, aby przejść!", Formatting.GREEN), line("PPM: wyczyść wyszukiwanie", Formatting.GRAY)));
        if (page > 0) icons[PREV] = control(Items.RED_DYE, line("Poprzednia strona", Formatting.RED), List.of(line("» LPM: strona " + page, Formatting.GRAY), line("» Shift + LPM: pierwsza strona", Formatting.GRAY)));
        else icons[PREV] = control(Items.RED_DYE, line("Pierwsza strona", Formatting.GRAY), List.of(line("Nie ma poprzedniej strony", Formatting.GRAY)));
        icons[CLOSE] = named(Items.BARRIER, line("Zamknij!", Formatting.RED));
        if (page + 1 < pages) icons[NEXT] = control(Items.LIME_DYE, line("Następna strona", Formatting.GREEN), List.of(line("» LPM: strona " + (page + 2), Formatting.GRAY), line("» Shift + LPM: ostatnia strona", Formatting.GRAY)));
        else icons[NEXT] = control(Items.LIME_DYE, line("Ostatnia strona", Formatting.GRAY), List.of(line("Nie ma następnej strony", Formatting.GRAY)));
        icons[HELP] = control(Items.BOOK, line("Jak wystawić przedmiot?!", Formatting.GREEN), List.of(line("» Symulacja lokalna – bez prowizji", Formatting.GRAY), Text.empty(), line("» Aby wystawić przedmiot użyj", Formatting.GRAY), line("/fakerynek add <cena>", Formatting.WHITE)));
        List<Text> sortLore = new ArrayList<>(); sortLore.add(line("» Wyświetlaj według:", Formatting.GRAY));
        for (int i = 0; i < SORT_NAMES.length; i++) sortLore.add(line("➤ " + SORT_NAMES[i], sort == i ? Formatting.YELLOW : Formatting.WHITE));
        sortLore.add(Text.empty()); sortLore.add(line("» Kliknij PRAWYM, aby przełączyć!", Formatting.GREEN));
        icons[SORT] = control(Items.REPEATER, line("Sortowanie", Formatting.GOLD), sortLore);
    }

    private static Text line(String value, Formatting color) { return MarketText.part(value, color); }
    private static ItemStack control(Item item, Text name, List<Text> lore) {
        ItemStack stack = named(item, name);
        stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
        return stack;
    }

    private static ItemStack named(Item item, Text name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponentTypes.CUSTOM_NAME, name);
        return stack;
    }

    private static ItemStack withMarketLore(MarketOffer offer) {
        ItemStack icon = offer.stack().copy();
        // Wymuś widoczność lore na kopii do GUI, bez zmiany zapisanej oferty.
        icon.remove(DataComponentTypes.HIDE_TOOLTIP);
        List<Text> lore = new ArrayList<>();
        LoreComponent original = icon.get(DataComponentTypes.LORE);
        if (original != null) lore.addAll(original.lines());
        if (!lore.isEmpty()) lore.add(Text.empty());
        if (offer.captured()) {
            lore.add(MarketText.part("Zapisana oferta /ah - symulacja", Formatting.GRAY));
            icon.set(DataComponentTypes.LORE, new LoreComponent(lore));
            return icon;
        }
        lore.add(Text.empty().append(MarketText.part("» Wystawił: ", Formatting.GRAY))
            .append(MarketText.part(offer.seller(), Formatting.WHITE)));
        lore.add(Text.empty().append(MarketText.part("» Koszt: ", Formatting.GRAY))
            .append(MarketText.part("$" + java.text.NumberFormat.getIntegerInstance(Locale.US).format(offer.price()), Formatting.WHITE)));
        lore.add(Text.empty().append(MarketText.part("» Wygasa za: ", Formatting.GRAY))
            .append(MarketText.part((1 + Math.floorMod(offer.seller().hashCode(), 23)) + "h " + Math.floorMod(offer.price(), 60) + "m", Formatting.WHITE)));
        lore.add(Text.empty());
        lore.add(MarketText.part("Kliknij LEWYM, aby zakupić przedmiot!", Formatting.GREEN));
        lore.add(MarketText.part("Oferta demonstracyjna (lokalna)", Formatting.DARK_GRAY));
        icon.set(DataComponentTypes.LORE, new LoreComponent(lore));
        return icon;
    }

    private int slotX(int slot) { return left + 8 + (slot % 9) * 18; }
    private int slotY(int slot) { return top + 18 + (slot / 9) * 18; }

    private static boolean inside(double mx, double my, int x, int y) {
        return mx >= x && mx < x + 16 && my >= y && my < y + 16;
    }

    private int marketSlot(double mx, double my) {
        for (int i = 0; i < SLOTS; i++) {
            if (inside(mx, my, slotX(i), slotY(i))) return i;
        }
        return -1;
    }

    private void drawStack(DrawContext context, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        context.drawItem(stack, x, y);
        context.drawStackOverlay(textRenderer, stack, x, y);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x90000000);
        // Tekstura vanilla: 6 rzędów, następnie standardowy panel ekwipunku.
        context.drawTexture(RenderLayer::getGuiTextured, CHEST, left, top, 0, 0, GUI_WIDTH, 125, 256, 256);
        context.drawTexture(RenderLayer::getGuiTextured, CHEST, left, top + 125, 0, 126, GUI_WIDTH, 96, 256, 256);
        context.drawText(textRenderer, Text.literal((ownOnly ? "Twoje przedmioty" : expiredOnly ? "Wygasłe" : "Rynek") + " (" + (page + 1) + "/" + pages + ")"), left + 8, top + 6, 0xFF404040, false);
        context.drawText(textRenderer, Text.literal("DEMO"), left + 142, top + 6, 0xFF606060, false);
        context.drawText(textRenderer, Text.translatable("container.inventory"), left + 8, top + 128, 0xFF404040, false);
        int hovered = marketSlot(mouseX, mouseY);
        ItemStack tooltip = ItemStack.EMPTY;
        for (int i = 0; i < SLOTS; i++) {
            int x = slotX(i), y = slotY(i);
            if (i == hovered) {
                context.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
                if (!icons[i].isOf(Items.GRAY_STAINED_GLASS_PANE)) tooltip = icons[i];
            }
            drawStack(context, icons[i], x, y);
        }
        // Widoczny ekwipunek jest tylko podglądem. Brak Slot i ScreenHandler.
        if (mc.player != null) {
            for (int i = 0; i < 36; i++) {
                int index = i < 27 ? i + 9 : i - 27;
                int x = left + 8 + i % 9 * 18;
                int y = top + (i < 27 ? 139 + i / 9 * 18 : 197);
                ItemStack stack = mc.player.getInventory().getStack(index);
                if (inside(mouseX, mouseY, x, y)) {
                    context.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
                    tooltip = stack;
                }
                drawStack(context, stack, x, y);
            }
        }
        if (!status.getString().isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, status, width / 2, Math.max(0, top - 12), 0xFFFFFFFF);
        }
        if (searching) {
            context.fill(left, top - 18, left + GUI_WIDTH, top - 2, 0xE0101010);
            context.drawText(textRenderer, Text.literal("Szukaj: " + query + "_"), left + 3, top - 14, 0xFFFFFFFF, false);
        }
        if (!tooltip.isEmpty()) context.drawItemTooltip(textRenderer, tooltip, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int slot = marketSlot(mouseX, mouseY);
        boolean right = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT && !right) return true;
        if (slot == SORT) { sort = (sort + 1) % SORT_NAMES.length; page = 0; rebuildIcons(); return true; }
        if (slot >= 0 && slot <= 27 && slot % 9 == 0) {
            int cat = slot / 9;
            if (right) { if (category != cat) { category = cat; sub = 0; } else sub = (sub + 1) % SUB[cat].length; }
            else if (category == cat) { category = -1; sub = 0; } else { category = cat; sub = 0; }
            ownOnly = false; expiredOnly = false; page = 0; rebuildIcons(); return true;
        }
        if (slot == SEARCH && right) { query = ""; searching = false; page = 0; rebuildIcons(); return true; }
        if (right) return true;
        if (slot == CLOSE) close();
        else if (slot == NEXT) { if (page + 1 < pages) { page = Screen.hasShiftDown() ? pages - 1 : page + 1; rebuildIcons(); } }
        else if (slot == PREV && page > 0) { page = Screen.hasShiftDown() ? 0 : page - 1; rebuildIcons(); }
        else if (slot == OWN || slot == EXPIRED) {
            boolean own = slot == OWN && !ownOnly, expired = slot == EXPIRED && !expiredOnly;
            ownOnly = own; expiredOnly = expired; category = -1; sub = 0; query = ""; page = 0; rebuildIcons();
        } else if (slot == SEARCH) { searching = true; query = ""; page = 0; rebuildIcons(); }
        else if (slot >= 0 && mappedOffers[slot] != null) purchase(mappedOffers[slot]);
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (searching && !Character.isISOControl(chr) && query.length() < 24) { query += chr; page = 0; rebuildIcons(); }
        return true;
    }

    private void purchase(MarketOffer offer) {
        if (mc.player == null || mc.world == null) { close(); return; }
        try {
            if (WalletConfig.purchase(offer.price()) == null) {
                status = MarketText.part("Za mało środków DEMO!", Formatting.RED);
                return;
            }
        } catch (Exception e) {
            NovaRynekClient.LOGGER.warn("Nie zapisano wydatku DEMO", e);
            status = MarketText.part("Błąd zapisu portfela DEMO", Formatting.RED);
            return;
        }
        close();
        mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F));
        // Zmienia się wyłącznie lokalny budżet demonstracyjny; bez zmian stanu serwera.
        // Oferty są statyczne, więc demonstrację można powtórzyć.
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) { return true; }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return true; }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (searching) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) searching = false;
            else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !query.isEmpty()) { query = query.substring(0, query.length() - 1); page = 0; rebuildIcons(); }
            return true;
        }
        if (NovaRynekClient.isWalletKey(keyCode, scanCode)) {
            mc.setScreen(new WalletScreen(mc));
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || mc.options.inventoryKey.matchesKey(keyCode, scanCode)) close();
        return true;
    }

    @Override
    public void close() {
        if (mc.currentScreen == this) mc.setScreen(null);
    }

    @Override
    public boolean shouldPause() { return false; }
}
