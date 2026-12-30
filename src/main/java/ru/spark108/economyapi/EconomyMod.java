package ru.spark108.economyapi;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import ru.spark108.economyapi.ftbquests.CurrencyReward;
import ru.spark108.economyapi.ftbquests.RewardCurrencies;

@Mod(EconomyMod.ID)
public final class EconomyMod {
    public static final String ID = "spark108_economyapi";
    private final boolean quests = ModList.get().isLoaded("ftbquests");

    public EconomyMod(IEventBus modBus) {
        SparkEconomyApi.reload();
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
        if (quests) {
            modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> CurrencyReward.register()));
            modBus.addListener(RewardCurrencies::register);
            NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) ->
                    RewardCurrencies.sync(event.getRelevantPlayers()));
        }
    }

    private void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("spark108economy")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("reload").executes(context -> {
                    boolean success = SparkEconomyApi.reload();
                    if (quests) RewardCurrencies.sync(context.getSource().getServer().getPlayerList().getPlayers().stream());
                    if (success) context.getSource().sendSuccess(
                            () -> Component.literal("Economy API: " + SparkEconomyApi.provider()), true);
                    else context.getSource().sendFailure(
                            Component.literal("Economy provider unavailable; see server log."));
                    return success ? 1 : 0;
                })));
    }
}
