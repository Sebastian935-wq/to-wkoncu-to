package pl.novarynek;

import com.mojang.brigadier.arguments.LongArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Formatting;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class MarketCommands {
    private MarketCommands() {}

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(literal("rynek").executes(context -> open()));
            dispatcher.register(literal("fr").executes(context -> open()));
            dispatcher.register(literal("fakerynek")
                .then(literal("add")
                    .then(argument("cena", LongArgumentType.longArg(1))
                        .executes(context -> add(LongArgumentType.getLong(context, "cena"))))));
            dispatcher.register(literal("novarynekinfo").executes(context -> {
                NovaRynekClient.chat(MinecraftClient.getInstance(),
                    MarketText.part("NovaRynek 1.4.0 aktywny | /novaportfel | /fr | lokalne DEMO", Formatting.GREEN));
                return 1;
            }));
            dispatcher.register(literal("novaportfel")
                .executes(context -> {
                    NovaRynekClient.requestWallet(MinecraftClient.getInstance());
                    return 1;
                })
                .then(literal("ustaw")
                    .then(argument("budzet", LongArgumentType.longArg(0, WalletConfig.MAX_LIMIT))
                        .executes(context -> setWallet(LongArgumentType.getLong(context, "budzet"))))));
            // /ah pozostaje komendą serwera; mod jej nie rejestruje ani nie przechwytuje.
        });
    }

    private static int setWallet(long amount) {
        MinecraftClient client = MinecraftClient.getInstance();
        try {
            WalletConfig.setLimit(amount);
            NovaRynekClient.chat(client, MarketText.part("[DEMO] Ustawiono budżet: " + WalletConfig.money(amount), Formatting.GREEN));
            return 1;
        } catch (Exception e) {
            NovaRynekClient.LOGGER.warn("Błąd zapisu portfela", e);
            NovaRynekClient.chat(client, MarketText.error("Nie zapisano budżetu lokalnego."));
            return 0;
        }
    }

    private static int open() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return 0;
        NovaRynekClient.requestOpen(client);
        return 1;
    }

    private static int add(long price) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return 0;
        ItemStack stack = client.player.getMainHandStack();
        if (stack.isEmpty()) {
            NovaRynekClient.chat(client, MarketText.error("Trzymaj przedmiot w głównej ręce."));
            return 0;
        }
        try {
            MarketConfig.add(client, stack, client.player.getGameProfile().getName(), price);
            NovaRynekClient.chat(client, MarketText.prefix()
                .append(MarketText.part("Zapisano lokalną ofertę: ", Formatting.GRAY))
                .append(MarketText.part(stack.getName().getString(), Formatting.WHITE))
                .append(MarketText.part(" za " + price + "$", Formatting.GREEN)));
            return 1;
        } catch (Exception e) {
            NovaRynekClient.LOGGER.warn("Nie udało się dodać oferty", e);
            NovaRynekClient.chat(client, MarketText.error("Nie zapisano oferty: " + e.getMessage()));
            return 0;
        }
    }
}
