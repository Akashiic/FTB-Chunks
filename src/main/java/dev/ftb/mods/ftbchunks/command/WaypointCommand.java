package dev.ftb.mods.ftbchunks.command;

import net.minecraft.world.WorldServer;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import dev.ftb.mods.ftbchunks.net.AddWaypointPacket;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.commands.CommandSourceStack;
import dev.ftb.mods.ftblibrary.modern.commands.Commands;
import dev.ftb.mods.ftblibrary.modern.commands.arguments.BlockPosArgument;
import dev.ftb.mods.ftblibrary.modern.commands.arguments.ColorArgument;
import dev.ftb.mods.ftblibrary.modern.commands.arguments.DimensionArgument;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.core.GlobalPos;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.network.Server2PlayNetworking;

public class WaypointCommand {

    static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("waypoint")
            .then(
                Commands.literal("add")
                    .then(
                        Commands.argument("name", StringArgumentType.string())
                            .then(
                                Commands.argument("position", BlockPosArgument.blockPos())
                                    .executes(
                                        context -> addWaypoint(
                                            context.getSource(),
                                            StringArgumentType.getString(context, "name"),
                                            BlockPosArgument.getBlockPos(context, "position")))
                                    .then(
                                        Commands.argument("dimension", DimensionArgument.dimension())
                                            .executes(
                                                context -> addWaypoint(
                                                    context.getSource(),
                                                    StringArgumentType.getString(context, "name"),
                                                    DimensionArgument.getDimension(context, "dimension"),
                                                    BlockPosArgument.getBlockPos(context, "position")))
                                            .then(
                                                Commands.argument("color", ColorArgument.color())
                                                    .executes(
                                                        context -> addWaypoint(
                                                            context.getSource(),
                                                            StringArgumentType.getString(context, "name"),
                                                            DimensionArgument.getDimension(context, "dimension"),
                                                            BlockPosArgument.getBlockPos(context, "position"),
                                                            ColorArgument.getColor(context, "color")))
                                                    .then(
                                                        Commands.argument("gui", BoolArgumentType.bool())
                                                            .executes(
                                                                context -> addWaypoint(
                                                                    context.getSource(),
                                                                    StringArgumentType.getString(context, "name"),
                                                                    DimensionArgument
                                                                        .getDimension(context, "dimension"),
                                                                    BlockPosArgument.getBlockPos(context, "position"),
                                                                    ColorArgument.getColor(context, "color"),
                                                                    BoolArgumentType.getBool(context, "gui")))))))));
    }

    static int addWaypoint(CommandSourceStack source, String name, WorldServer level, BlockPos position,
        ChatFormatting color, boolean useGui) throws CommandSyntaxException {
        if (color.getColor() != null) {
            Server2PlayNetworking.send(
                source.getPlayerOrException(),
                new AddWaypointPacket(name, new GlobalPos(Level.dimension(level), position), color.getColor(), useGui));
            source.sendSuccess(() -> Component.translatable("ftbchunks.command.waypoint_added", name), true);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int addWaypoint(CommandSourceStack source, String name, WorldServer level, BlockPos position,
        ChatFormatting color) throws CommandSyntaxException {
        return addWaypoint(source, name, level, position, color, false);
    }

    private static int addWaypoint(CommandSourceStack source, String name, BlockPos position)
        throws CommandSyntaxException {
        int idx = source.getPlayerOrException()
            .getRNG()
            .nextInt(ChatFormatting.values().length);
        return addWaypoint(source, name, source.getLevel(), position, ChatFormatting.values()[idx], false);
    }

    private static int addWaypoint(CommandSourceStack source, String name, WorldServer level, BlockPos position)
        throws CommandSyntaxException {
        int idx = source.getPlayerOrException()
            .getRNG()
            .nextInt(ChatFormatting.values().length);
        return addWaypoint(source, name, level, position, ChatFormatting.values()[idx], false);
    }
}
