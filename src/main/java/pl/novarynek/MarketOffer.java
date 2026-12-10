package pl.novarynek;

import net.minecraft.item.ItemStack;

public record MarketOffer(String seller, long price, ItemStack stack, boolean captured) {
    public MarketOffer(String seller, long price, ItemStack stack) { this(seller, price, stack, false); }
}
