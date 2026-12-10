package pl.novarynek;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NovaRynekClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("NovaRynek");
    private static ClientWorld pendingWorld;
    private static boolean pendingWallet;
    private static int pendingTicks;
    private static KeyBinding walletKey;
    private static boolean previousKeyDown;
    private static ClientWorld walletWorld;

    public static boolean isWalletKey(int key, int scan) {
        return walletKey != null && walletKey.matchesKey(key, scan);
    }

    @Override public void onInitializeClient() {
        walletKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.novarynek.wallet", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.novarynek"));
        MarketCommands.register();
        ClientTickEvents.END_CLIENT_TICK.register(NovaRynekClient::tick);
        LOGGER.info("NovaRynek 1.4.0: client initialized; wallet key and local commands registered");
    }

    private static void tick(MinecraftClient client) {
        MarketSync.tick(client);
        boolean pressed = false;
        while (walletKey.wasPressed()) pressed = true;
        // Poll the configured keyboard key as a fallback if a duplicate binding
        // prevents Minecraft from delivering the standard keybinding event.
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(walletKey);
        long window = client.getWindow().getHandle();
        boolean focused = GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE;
        boolean down = focused && key.getCategory() == InputUtil.Type.KEYSYM
            && key.getCode() >= GLFW.GLFW_KEY_SPACE && key.getCode() <= GLFW.GLFW_KEY_LAST
            && InputUtil.isKeyPressed(window, key.getCode());
        boolean edge = down && !previousKeyDown;
        previousKeyDown = down;
        if (client.player == null || client.world == null) {
            pendingWorld = null;
            walletWorld = null;
            return;
        }
        if (walletWorld != client.world) {
            walletWorld = client.world;
            try { WalletConfig.load(); }
            catch (Exception e) { LOGGER.warn("Nie udało się odczytać salda DEMO", e); }
        }
        if (focused && (pressed || edge) && client.currentScreen == null) {
            open(client, true);
        }
        if (pendingWorld == null) return;
        if (pendingWorld != client.world || --pendingTicks < 0) {
            pendingWorld = null;
            return;
        }
        // Commands are handled after vanilla has actually closed the chat screen.
        if (client.currentScreen instanceof ChatScreen) return;
        boolean wallet = pendingWallet;
        pendingWorld = null;
        if (client.currentScreen == null) open(client, wallet);
        else chat(client, Text.literal("[NovaRynek] Zamknij obecne GUI i ponów komendę."));
    }

    private static void open(MinecraftClient client, boolean wallet) {
        try {
            client.setScreen(wallet ? new WalletScreen(client) : new MarketScreen(client));
        } catch (RuntimeException e) {
            LOGGER.error("NovaRynek: cannot open local screen", e);
            chat(client, Text.literal("[NovaRynek] Błąd otwierania GUI. Sprawdź logs/latest.log."));
        }
    }

    public static void requestOpen(MinecraftClient client) { request(client, false); }
    public static void requestWallet(MinecraftClient client) { request(client, true); }
    private static void request(MinecraftClient client, boolean wallet) {
        pendingWorld = client.world;
        pendingWallet = wallet;
        pendingTicks = 40;
    }

    public static void chat(MinecraftClient client, Text message) {
        client.inGameHud.getChatHud().addMessage(message);
    }
}
