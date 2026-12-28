package de.highcraft.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import de.highcraft.drug.DrugPayloads;
import de.highcraft.drug.DrugType;
import de.highcraft.drug.PlayerDrugData;
import de.highcraft.phone.Deals;
import de.highcraft.phone.Stranger;
import de.highcraft.registry.ModAttachments;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * /highcraft status [player]           - open the report of the drug test
 * /highcraft reset [player]            - reset everything (OP)
 * /highcraft addiction player type value [minutes] - set addiction, and how long the last dose is ago (OP, for testing)
 */
public final class HighCraftCommand {
    private HighCraftCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("highcraft")
                .then(Commands.literal("status")
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            DrugPayloads.sendReport(p, p);
                            return 1;
                        })
                        .then(Commands.argument("target", EntityArgument.player())
                                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                    if (ctx.getSource().getEntity() instanceof ServerPlayer receiver) DrugPayloads.sendReport(target, receiver);
                                    return 1;
                                })))
                .then(Commands.literal("reset")
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .executes(ctx -> reset(ctx.getSource(), java.util.List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> reset(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))))
                .then(Commands.literal("text")
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("who", StringArgument.word())
                                .suggests(SuggestionProviders.serverOnly((s, c, b) -> SuggestionContext.suggest(Stream.concat(Arrays.stream(Stranger.Kind.values()).map(k -> k.name().toLowerCase(Locale.ROOT)), Stream.of("robber")), b)))
                                .executes(ctx -> text(ctx.getSource(), StringArgument.getString(ctx, "who"), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> text(ctx.getSource(), StringArgument.getString(ctx, "who"), EntityArgument.getPlayer(ctx, "target"))))))
                .then(Commands.literal("addiction")
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("type", StringArgument.word())
                                        .suggests(SuggestionProviders.serverOnly((s, c, b) -> SuggestionContext.suggest(Arrays.stream(DrugType.values()).map(DrugType::id), b)))
                                        .then(Commands.argument("value", FloatArgument.floatArg(0, 100))
                                                .executes(ctx -> addiction(ctx, -1))
                                                .then(Commands.argument("minutes", IntegerArgument.integer(0, 1000))
                                                        .executes(ctx -> addiction(ctx, IntegerArgument.getInteger(ctx, "minutes")))))))));
    }

    /** minutes = how long the last dose is ago, -1 = as it is. */
    private static int addiction(CommandContext<CommandSourceStack> ctx, int minutes) throws CommandSyntaxException {
        DrugType t = DrugType.byId(StringArgument.getString(ctx, "type"));
        if (t == null) {
            ctx.getSource().sendFailure(Component.translatable("command.highcraft.unknown_type"));
            return 0;
        }
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        PlayerDrugData data = target.getAttachedOrCreate(ModAttachments.DRUG_DATA);
        data.setAddiction(t, FloatArgument.getFloat(ctx, "value"));
        // whoever never took it would be past the withdrawal already
        if (minutes >= 0 || data.doses(t) == 0) data.setSober(t, Math.max(0, minutes) * 60);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.highcraft.addiction_set", target.getDisplayName(), t.displayName()), true);
        return 1;
    }

    /** Somebody writes to the player at once, instead of waiting for it. */
    private static int text(CommandSourceStack source, String who, ServerPlayer target) {
        if (who.equals("robber") && Deals.propose(target, Stranger.Kind.JUNKIE, true)) return 1;
        for (Stranger.Kind kind : Stranger.Kind.values()) {
            if (kind.name().equalsIgnoreCase(who) && Deals.propose(target, kind)) return 1;
        }
        source.sendFailure(Component.translatable("command.highcraft.no_text"));
        return 0;
    }

    private static int reset(CommandSourceStack source, Collection<ServerPlayer> targets) {
        for (ServerPlayer p : targets) p.getAttachedOrCreate(ModAttachments.DRUG_DATA).reset();
        source.sendSuccess(() -> Component.translatable("command.highcraft.reset", targets.size()), true);
        return targets.size();
    }
}
