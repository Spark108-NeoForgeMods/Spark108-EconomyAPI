package ru.spark108.economyapi;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod(EconomyMod.ID)
public final class EconomyMod {
    public static final String ID = "spark108_economyapi";

    public EconomyMod(IEventBus modBus) {
        SparkEconomyApi.reload();
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
    }

    private void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("spark108economy")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("reload").executes(context -> {
                    boolean success = SparkEconomyApi.reload();
                    if (success) context.getSource().sendSuccess(
                            () -> Component.literal("Economy API: " + SparkEconomyApi.provider()), true);
                    else context.getSource().sendFailure(
                            Component.literal("Economy provider unavailable; see server log."));
                    return success ? 1 : 0;
                })));
    }
}
