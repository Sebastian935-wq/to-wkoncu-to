package pl.novarynek;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextVisitFactory;

/** A render-only preview: no mutation of teams, scores or network state. */
public final class SidebarPreview {
    private static final Pattern MONEY = Pattern.compile(
        "(?iu)stan[\\s\\p{Z}]+konta[\\s\\p{Z}]*:[\\s\\p{Z}]*([+-]?[0-9]+(?:[., \\u00a0\\u202f][0-9]+)*)(?=[\\s\\p{Z}]*\\$)");
    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);
    private SidebarPreview() {}

    public static void begin(Text title) {
        ACTIVE.set(WalletConfig.fakeScoreboard() && title.getString().toUpperCase(java.util.Locale.ROOT).contains("ANARCHIA"));
    }
    public static void end() { ACTIVE.remove(); }

    public static MutableText rewrite(MutableText original) {
        WalletConfig.Wallet wallet = WalletConfig.cached();
        if (!ACTIVE.get() || !WalletConfig.fakeScoreboard() || wallet == null) return original;
        StringBuilder plain = new StringBuilder();
        ArrayList<Style> styles = new ArrayList<>();
        TextVisitFactory.visitFormatted(original, Style.EMPTY, (index, style, codePoint) -> {
            plain.appendCodePoint(codePoint);
            for (int i = 0; i < Character.charCount(codePoint); i++) styles.add(style);
            return true;
        });
        Matcher match = MONEY.matcher(plain);
        if (!match.find()) return original;
        int start = match.start(1), end = match.end(1);
        MutableText result = Text.empty();
        appendRange(result, plain, styles, 0, start);
        result.append(Text.literal(Long.toString(wallet.available())).setStyle(styles.get(start)));
        appendRange(result, plain, styles, end, plain.length());
        return result;
    }

    private static void appendRange(MutableText out, StringBuilder text, ArrayList<Style> styles, int start, int end) {
        for (int i = start; i < end;) {
            Style style = styles.get(i);
            int j = i + 1;
            while (j < end && style.equals(styles.get(j))) j++;
            out.append(Text.literal(text.substring(i, j)).setStyle(style));
            i = j;
        }
    }
}
