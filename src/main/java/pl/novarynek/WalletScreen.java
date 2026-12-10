package pl.novarynek;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/** Vanilla-style local GUI with no inventory handler and no network actions. */
public final class WalletScreen extends Screen {
    private static final int W = 240, H = 232;
    private final MinecraftClient mc;
    private WalletConfig.Wallet wallet;
    private int x, y;
    private TextFieldWidget depositField;
    private String feedback = "";
    private int feedbackColor = 0xFF404040;

    public WalletScreen(MinecraftClient mc) {
        super(Text.literal("Portfel DEMO"));
        this.mc = mc;
    }

    @Override protected void init() {
        x = (width - W) / 2;
        y = (height - H) / 2;
        refresh();
        depositField = addDrawableChild(new TextFieldWidget(textRenderer, x+10, y+118, 144, 18, Text.literal("Kwota DEMO")));
        depositField.setMaxLength(12);
        depositField.setTextPredicate(value -> value.matches("[0-9]*"));
    }

    private void deposit() {
        try {
            long amount = Long.parseLong(depositField.getText());
            wallet = WalletConfig.deposit(amount);
            depositField.setText("");
            feedback = "Dodano " + WalletConfig.money(amount);
            feedbackColor = 0xFF006600;
        } catch (IllegalArgumentException e) {
            feedback = "Wpisz poprawną dodatnią kwotę.";
            feedbackColor = 0xFF990000;
        } catch (Exception e) {
            feedback = "Błąd zapisu portfela.";
            feedbackColor = 0xFF990000;
            NovaRynekClient.LOGGER.warn("Błąd dodawania środków DEMO", e);
        }
    }

    private void toggleScoreboard() {
        try {
            wallet = WalletConfig.toggleScoreboard();
            feedback = "Fake scoreboard: " + (WalletConfig.fakeScoreboard() ? "ON" : "OFF");
            feedbackColor = 0xFF006600;
        } catch (Exception e) {
            feedback = "Błąd zapisu ustawienia.";
            feedbackColor = 0xFF990000;
            NovaRynekClient.LOGGER.warn("Błąd przełączania scoreboardu", e);
        }
    }

    private void refresh() {
        try { wallet = WalletConfig.load(); }
        catch (Exception e) {
            wallet = null;
            NovaRynekClient.LOGGER.warn("Nie udało się odczytać portfela", e);
        }
    }

    private static void panel(DrawContext c, int x, int y, int w, int h, boolean inset) {
        int light = inset ? 0xFF373737 : 0xFFFFFFFF;
        int dark = inset ? 0xFFFFFFFF : 0xFF555555;
        c.fill(x, y, x + w, y + h, 0xFF000000);
        c.fill(x+1, y+1, x+w-1, y+h-1, 0xFFC6C6C6);
        c.fill(x+1, y+1, x+w-1, y+3, light);
        c.fill(x+1, y+1, x+3, y+h-1, light);
        c.fill(x+1, y+h-3, x+w-1, y+h-1, dark);
        c.fill(x+w-3, y+1, x+w-1, y+h-1, dark);
    }

    private void line(DrawContext c, ItemStack icon, String label, String value, int color, int dy) {
        panel(c, x+10, y+dy, 20, 20, true);
        c.drawItem(icon, x+12, y+dy+2);
        c.drawText(textRenderer, label, x+36, y+dy+1, 0xFF404040, false);
        c.drawText(textRenderer, value, x+36, y+dy+11, color, false);
    }

    private boolean over(int mx, int my, int bx, int by, int w, int h) {
        return mx >= bx && mx < bx+w && my >= by && my < by+h;
    }

    @Override public void render(DrawContext c, int mx, int my, float delta) {
        renderBackground(c, mx, my, delta);
        panel(c, x, y, W, H, false);
        c.drawText(textRenderer, "NovaRynek - portfel", x+10, y+8, 0xFF404040, false);
        c.drawText(textRenderer, "DEMO", x+204, y+8, 0xFF555555, false);
        if (wallet != null) {
            line(c, new ItemStack(Items.EMERALD), "Możesz wydać:", WalletConfig.money(wallet.available()), 0xFF006600, 24);
            line(c, new ItemStack(Items.GOLD_INGOT), "Łączny budżet:", WalletConfig.money(wallet.limit()), 0xFF805000, 48);
            line(c, new ItemStack(Items.PAPER), "Wydano na rynku:", WalletConfig.money(wallet.spent()), 0xFF990000, 72);
            int px = wallet.limit() == 0 ? 0 : (int)(198.0 * wallet.available() / wallet.limit());
            c.fill(x+10, y+97, x+210, y+104, 0xFF373737);
            c.fill(x+11, y+98, x+209, y+103, 0xFF888888);
            if (px > 0) c.fill(x+11, y+98, x+11+px, y+103, 0xFF449944);
        } else {
            c.drawCenteredTextWithShadow(textRenderer, "Błąd pliku portfela", x+W/2, y+43, 0xFFFF5555);
            c.drawCenteredTextWithShadow(textRenderer, "Sprawdź config/novarynek-wallet.json", x+W/2, y+60, 0xFFFFFFFF);
        }
        c.drawText(textRenderer, "Dodaj środki DEMO:", x+10, y+108, 0xFF404040, false);
        button(c, "+ Dodaj", x+160, y+118, 70, 18, mx, my);
        c.drawText(textRenderer, feedback, x+10, y+140, feedbackColor, false);
        button(c, "FAKE SCOREBOARD: " + (WalletConfig.fakeScoreboard() ? "ON" : "OFF"), x+10, y+151, 220, 19, mx, my);
        button(c, "Synchronizacja: " + (MarketSync.enabled() ? "ON" : "OFF") + " (" + MarketSync.pageCount() + " str.)", x+10, y+174, 220, 19, mx, my);
        button(c, "Rynek", x+10, y+198, 107, 19, mx, my);
        button(c, "Zamknij", x+123, y+198, 107, 19, mx, my);
        c.drawText(textRenderer, "Tylko lokalna symulacja", x+10, y+222, 0xFF555555, false);
        super.render(c, mx, my, delta);
    }

    private void button(DrawContext c, String label, int bx, int by, int bw, int bh, int mx, int my) {
        panel(c, bx, by, bw, bh, false);
        if (over(mx, my, bx, by, bw, bh)) c.fill(bx+3, by+3, bx+bw-3, by+bh-3, 0x55FFFFFF);
        c.drawCenteredTextWithShadow(textRenderer, label, bx+bw/2, by+6, 0xFFFFFFFF);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (over((int)mx, (int)my, x+10, y+198, 107, 19) && mc.world != null && mc.player != null) {
                mc.setScreen(new MarketScreen(mc));
            } else if (over((int)mx, (int)my, x+123, y+198, 107, 19)) close();
            else if (over((int)mx, (int)my, x+10, y+174, 220, 19)) {
                try { MarketSync.toggle(); feedback = "Zapis ofert /ah: " + (MarketSync.enabled() ? "ON" : "OFF"); feedbackColor = 0xFF006600; }
                catch (Exception e) { feedback = "Błąd zapisu synchronizacji"; feedbackColor = 0xFF990000; }
            }
            else if (over((int)mx, (int)my, x+10, y+151, 220, 19)) toggleScoreboard();
            else if (over((int)mx, (int)my, x+160, y+118, 70, 18)) deposit();
            else return super.mouseClicked(mx, my, button);
        }
        return true;
    }
    @Override public boolean keyPressed(int code, int scan, int mods) {
        if (code == GLFW.GLFW_KEY_ESCAPE || NovaRynekClient.isWalletKey(code, scan)) { close(); return true; }
        if (code == GLFW.GLFW_KEY_ENTER || code == GLFW.GLFW_KEY_KP_ENTER) { deposit(); return true; }
        return super.keyPressed(code, scan, mods);
    }
    @Override public boolean mouseReleased(double x, double y, int b) { return super.mouseReleased(x, y, b); }
    @Override public boolean mouseDragged(double x, double y, int b, double dx, double dy) { return super.mouseDragged(x, y, b, dx, dy); }
    @Override public boolean charTyped(char chr, int mods) { return super.charTyped(chr, mods); }
    @Override public void close() { if (mc.currentScreen == this) mc.setScreen(null); }
    @Override public boolean shouldPause() { return false; }
}
