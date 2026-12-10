package pl.novarynek;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.NumberFormat;
import java.util.Locale;

/** Independent local demonstration budget. Never reads server economy or EasyCzek. */
public final class WalletConfig {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("novarynek-wallet.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final long DEFAULT_LIMIT = 1_000_000L;
    public static final long MAX_LIMIT = 999_999_999_999L;
    private static Wallet cached;
    private static boolean fakeScoreboard;
    public static boolean fakeScoreboard() { return fakeScoreboard; }

    public static Wallet toggleScoreboard() throws IOException {
        Wallet wallet = load();
        boolean before = fakeScoreboard;
        fakeScoreboard = !before;
        try { save(wallet); }
        catch (IOException | RuntimeException e) { fakeScoreboard = before; throw e; }
        return wallet;
    }
    private WalletConfig() {}
    public static Wallet cached() { return cached; }

    public record Wallet(long limit, long spent) {
        public Wallet {
            if (limit < 0 || limit > MAX_LIMIT || spent < 0 || spent > limit) {
                throw new IllegalArgumentException("Nieprawidłowy budżet lub wydatki.");
            }
        }
        public long available() { return limit - spent; }
    }

    public static Wallet load() throws IOException {
        cached = null;
        fakeScoreboard = false;
        if (Files.notExists(FILE)) {
            Wallet initial = new Wallet(DEFAULT_LIMIT, 0);
            save(initial);
            return initial;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
            Wallet wallet = new Wallet(root.get("limit").getAsBigDecimal().longValueExact(),
                root.get("spent").getAsBigDecimal().longValueExact());
            fakeScoreboard = root.has("fakeScoreboard") && root.get("fakeScoreboard").getAsBoolean();
            return cached = wallet;
        } catch (RuntimeException e) {
            throw new IOException("Nieprawidłowy novarynek-wallet.json", e);
        }
    }

    public static void setLimit(long value) throws IOException {
        load(); // Preserve the saved scoreboard setting.
        save(new Wallet(value, 0));
    }

    public static Wallet deposit(long amount) throws IOException {
        Wallet before = load();
        if (amount <= 0 || amount > MAX_LIMIT - before.limit())
            throw new IllegalArgumentException("Kwota poza zakresem.");
        Wallet after = new Wallet(before.limit() + amount, before.spent());
        save(after);
        return after;
    }

    /** null means insufficient funds; IO failure must never be treated as a purchase. */
    public static Wallet purchase(long price) throws IOException {
        if (price <= 0) throw new IllegalArgumentException("Cena musi być dodatnia.");
        Wallet before = load();
        if (price > before.available()) return null;
        Wallet after = new Wallet(before.limit(), before.spent() + price);
        save(after);
        return after;
    }

    private static void save(Wallet wallet) throws IOException {
        Files.createDirectories(FILE.getParent());
        JsonObject root = new JsonObject();
        root.addProperty("limit", wallet.limit());
        root.addProperty("spent", wallet.spent());
        root.addProperty("fakeScoreboard", fakeScoreboard);
        Path tmp = Files.createTempFile(FILE.getParent(), "novarynek-wallet-", ".tmp");
        try {
            Files.writeString(tmp, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
            try {
                Files.move(tmp, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(tmp); }
        cached = wallet;
    }

    public static String money(long value) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("pl-PL")).format(value) + " $";
    }
}
