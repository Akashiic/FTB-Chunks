package dev.ftb.mods.ftbchunks.command;

import static dev.ftb.mods.ftbchunks.command.FTBChunksCommands.dimArg;
import static dev.ftb.mods.ftbchunks.command.FTBChunksCommands.getDimArg;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.commands.CommandSourceStack;
import dev.ftb.mods.ftblibrary.modern.commands.Commands;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.server.permissions.Permissions;
import dev.ftb.mods.ftblibrary.modern.util.UndashedUuid;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;

public class InfoCommand {

    public static LiteralArgumentBuilder<CommandSourceStack> register() {
        return Commands.literal("info")
            .executes(
                context -> info(
                    context.getSource(),
                    new ChunkDimPos(
                        context.getSource()
                            .getLevel(),
                        BlockPos.containing(
                            context.getSource()
                                .getPosition()
                                .x(),
                            context.getSource()
                                .getPosition()
                                .y(),
                            context.getSource()
                                .getPosition()
                                .z()))))
            .then(
                Commands.argument("x", IntegerArgumentType.integer())
                    .then(
                        Commands.argument("z", IntegerArgumentType.integer())
                            .executes(
                                context -> info(
                                    context.getSource(),
                                    new ChunkDimPos(
                                        context.getSource()
                                            .getLevel(),
                                        new BlockPos(
                                            IntegerArgumentType.getInteger(context, "x"),
                                            0,
                                            IntegerArgumentType.getInteger(context, "z")))))
                            .then(
                                dimArg().executes(
                                    context -> info(
                                        context.getSource(),
                                        new ChunkDimPos(
                                            Level.dimension(getDimArg(context)),
                                            IntegerArgumentType.getInteger(context, "x") >> 4,
                                            IntegerArgumentType.getInteger(context, "z") >> 4))))));
    }

    @SuppressWarnings("SameReturnValue")
    static int info(CommandSourceStack source, ChunkDimPos pos) throws CommandSyntaxException {
        ClaimedChunk chunk = FTBChunksCommands.claimManager()
            .getChunk(pos);

        boolean canKnowChunkStatus = source.permissions()
            .hasPermission(Permissions.COMMANDS_GAMEMASTER)
            || (source.isPlayer() || (chunk != null && chunk.getTeamData()
                .canPlayerUse(source.getPlayerOrException(), FTBChunksProperties.CLAIM_VISIBILITY)));

        if (canKnowChunkStatus) {
            if (chunk == null) {
                source.sendSuccess(() -> Component.translatable("ftbchunks.commands.not_claimed"), false);
                return Command.SINGLE_SUCCESS;
            }

            source.sendSuccess(() -> {
                Component owner = chunk.getTeamData()
                    .getTeam()
                    .getColoredName()
                    .copy()
                    .append(
                        " / " + UndashedUuid.toString(
                            chunk.getTeamData()
                                .getTeam()
                                .getId()));
                String location = pos.dimension()
                    .identifier()
                    .toString() + " ["
                    + pos.x()
                    + ", "
                    + pos.z()
                    + "]";
                return Component.translatable("ftbchunks.commands.location", location)
                    .append(Component.literal("\n"))
                    .append(
                        Component.translatable("ftbchunks.commands.owner")
                            .append(owner.getString()))
                    .append(Component.literal("\n"))
                    .append(Component.translatable("ftbchunks.commands.is_force_loaded", chunk.isForceLoaded()));
            }, true);

            return Command.SINGLE_SUCCESS;
        }

        source.sendSuccess(() -> Component.translatable("ftbchunks.commands.cant_determined"), false);

        return Command.SINGLE_SUCCESS;
    }
}
