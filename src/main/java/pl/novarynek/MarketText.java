package pl.novarynek;

import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

final class MarketText {
    private MarketText() {}

    static MutableText part(String value, Formatting color) {
        return Text.literal(value).setStyle(Style.EMPTY.withColor(color).withItalic(false));
    }

    static MutableText title(boolean own) {
        return Text.empty()
            .append(part("RYNEK", Formatting.DARK_GRAY).formatted(Formatting.BOLD))
            .append(part(own ? " (Twoje aukcje)" : " (Strona 1/1)", Formatting.GRAY));
    }

    static MutableText prefix() {
        return Text.empty().append(part("RYNEK", Formatting.GREEN).formatted(Formatting.BOLD))
            .append(part(" » ", Formatting.DARK_GRAY));
    }

    static Text error(String message) {
        return prefix().append(part(message, Formatting.RED));
    }
}
