package unknownsignal.arg;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Client-side entry point for ARG:
 * {@code /arg start [port]}, {@code /arg stop}, {@code /arg status}.
 * The server is stopped automatically when the player leaves the world.
 */
@EventBusSubscriber(modid = ArgMod.MODID, value = Dist.CLIENT)
public final class ArgCommand {
    private ArgCommand() {}

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(net.minecraft.commands.Commands.literal("arg")
                .then(net.minecraft.commands.Commands.literal("start")
                        .executes(ctx -> {
                            reply(ctx.getSource(), ArgServer.start(ArgServer.DEFAULT_PORT));
                            return 1;
                        })
                        .then(net.minecraft.commands.Commands.argument("port", IntegerArgumentType.integer(1, 65535))
                                .executes(ctx -> {
                                    reply(ctx.getSource(), ArgServer.start(IntegerArgumentType.getInteger(ctx, "port")));
                                    return 1;
                                })))
                .then(net.minecraft.commands.Commands.literal("stop")
                        .executes(ctx -> {
                            reply(ctx.getSource(), ArgServer.stop());
                            return 1;
                        }))
                .then(net.minecraft.commands.Commands.literal("status")
                        .executes(ctx -> {
                            reply(ctx.getSource(), ArgServer.status());
                            return 1;
                        })));
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (ArgServer.isRunning()) ArgServer.stop();
    }

    private static void reply(CommandSourceStack source, String text) {
        for (String line : text.split("\\R")) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
    }
}