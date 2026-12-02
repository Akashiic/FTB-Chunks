package dev.ftb.mods.ftbchunks.core;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.launchwrapper.Launch;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Picks the piston mixins (port addition): Et Futurum Requiem's "better pistons" overwrite
 * {@code BlockPistonBase#onBlockEventReceived}, which vanilla's sticky check injects into, so with them on the
 * protection goes through {@code compat.EtFuturumPistonMixin} instead (a crash at start in the TEOF modpack
 * otherwise). Et Futurum turns them on with {@code B:betterPistons} in {@code config/etfuturum/mixins.cfg}, default
 * true; this reads the same setting.
 */
public class FTBChunksMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LogManager.getLogger("FTB Chunks");
    private static final Pattern BETTER_PISTONS = Pattern
        .compile("^\\s*B:betterPistons\\s*=\\s*(\\w+)", Pattern.MULTILINE);

    private boolean etFuturumPistons;

    @Override
    public void onLoad(String mixinPackage) {
        etFuturumPistons = etFuturumPistonsOn();
        if (etFuturumPistons) {
            LOGGER.info("Et Futurum Requiem's pistons are on: piston claim protection follows them");
        }
    }

    private static boolean etFuturumPistonsOn() {
        if (Launch.classLoader.getResource("ganymedes01/etfuturum/mixins/early/backinslime/MixinBlockPistonBase.class")
            == null) {
            return false;
        }
        File home = Launch.minecraftHome != null ? Launch.minecraftHome : new File(".");
        File cfg = new File(home, "config/etfuturum/mixins.cfg");
        if (!cfg.isFile()) {
            return true;
        }
        try {
            Matcher m = BETTER_PISTONS.matcher(new String(Files.readAllBytes(cfg.toPath()), StandardCharsets.UTF_8));
            return !m.find() || Boolean.parseBoolean(m.group(1));
        } catch (IOException e) {
            return true;
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".BlockPistonBasePullMixin")) {
            return !etFuturumPistons;
        }
        if (mixinClassName.endsWith(".compat.EtFuturumPistonMixin")) {
            return etFuturumPistons;
        }
        return true;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
