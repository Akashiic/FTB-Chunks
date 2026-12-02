package dev.ftb.mods.ftbchunks.core.mixin;

/// Mob griefing in claims (upstream: NeoForge's `EntityMobGriefingEvent`; Fabric only covers endermen). 1.7.10 has no
/// event: each mob that changes blocks reads the `mobGriefing` game rule, and these mixins make that read false for a
/// mob in the mob griefing blacklist standing in a claim that does not allow mob griefing. Explosions are handled by
/// the explosion event, not here.
final class MobGriefingMixins {

    private MobGriefingMixins() {}
}
