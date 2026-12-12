package dev.ftb.mods.ftbchunks.forge;

import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;
import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.FTBChunksAPIImpl;
import dev.ftb.mods.ftbchunks.Tags;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.api.Protection;
import dev.ftb.mods.ftbchunks.api.event.ChunkChangeEvent;
import dev.ftb.mods.ftbchunks.api.event.CustomMinYEvent;
import dev.ftb.mods.ftbchunks.api.forge.FTBChunksEvent;
import dev.ftb.mods.ftbchunks.command.FTBChunksCommands;
import dev.ftb.mods.ftbchunks.util.FTBCUtils;
import dev.ftb.mods.ftbchunks.util.platform.PlatformProtections;
import dev.ftb.mods.ftblibrary.modern.commands.BrigadierCommands;
import dev.ftb.mods.ftblibrary.platform.event.NativeEventPosting;
import dev.ftb.mods.ftblibrary.util.result.DataOutcome;

/// FTB Chunks for Forge 1.7.10: upstream's `FTBChunksNeoForge`. The mod logic is `FTBChunks`; Forge and FML events
/// reach it through `ForgeEventListeners`, force-loading goes through `ForceLoading`, the client through
/// `FTBChunksForgeClient`.
@Mod(
    modid = FTBChunks.MOD_ID,
    name = "FTB Chunks",
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required-after:ftblibrary;required-after:ftbteams")
public class FTBChunksForge {

    @Mod.Instance(FTBChunks.MOD_ID)
    public static FTBChunksForge instance;

    private FTBChunks ftbChunks;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ftbChunks = new FTBChunks();

        ForgeEventListeners listeners = new ForgeEventListeners(ftbChunks);
        MinecraftForge.EVENT_BUS.register(listeners);
        FMLCommonHandler.instance()
            .bus()
            .register(listeners);

        ForceLoading.init(this);

        // as NeoForge: separate block break/place and interact protections
        FTBChunksAPIImpl.INSTANCE.setPlatformProtections(
            new PlatformProtections.Impl(Protection.EDIT_BLOCK, Protection.INTERACT_BLOCK, Protection.EDIT_BLOCK));

        BrigadierCommands.register(FTBChunksCommands::registerCommands);

        registerEventPosters();

        if (event.getSide()
            .isClient()) {
            FTBChunksForgeClient.init();
        }
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        if (FMLCommonHandler.instance()
            .getSide()
            .isClient()) {
            FTBChunksForgeClient.onClientStarted();
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        FTBCUtils.postMinYEvent(false);
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        ForceLoading.clear();
    }

    private static void registerEventPosters() {
        NativeEventPosting.INSTANCE.registerEvent(
            CustomMinYEvent.Data.class,
            data -> MinecraftForge.EVENT_BUS.post(new FTBChunksEvent.RegisterCustomMinYCalculator(data)));

        NativeEventPosting.INSTANCE.registerEventWithResult(ChunkChangeEvent.Pre.TYPE, data -> {
            FTBChunksEvent.ChunkChange.Pre event = new FTBChunksEvent.ChunkChange.Pre(data);
            MinecraftForge.EVENT_BUS.post(event);
            ClaimResult result = event.getClaimResult();
            return result.isSuccess() && !event.isCanceled() ? DataOutcome.success()
                : DataOutcome
                    .fail(result.isSuccess() ? ClaimResult.customProblem("ftbchunks.event_cancelled") : result);
        });

        NativeEventPosting.INSTANCE.registerEvent(
            ChunkChangeEvent.Post.Data.class,
            data -> MinecraftForge.EVENT_BUS.post(new FTBChunksEvent.ChunkChange.Post(data)));
    }
}
