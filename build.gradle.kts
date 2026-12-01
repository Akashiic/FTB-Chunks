import java.nio.file.FileSystems
import java.nio.file.Files

plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

tasks.test {
    useJUnitPlatform()
}

// src/upstream holds the not yet ported upstream sources, kept byte for byte (see docs/PORT-1.7.10.md).
spotless {
    java {
        targetExclude("src/upstream/**")
    }
}

// Show every error while porting (javac stops at 100 by default).
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "10000"))
}

// The development test harness (dev.ftb.mods.ftbchunks.dev, a `ftbchunks-harness` file in the dev client's run
// directory) never ships.
// (The dev jar keeps it: the dev client runs from it.)
// Removed from the release jar (the reobfuscated one; the downgraded dev jar keeps it for the dev client).
// `-PkeepDevHarness` keeps it, for a test jar run in the real modpack.
tasks.named("reobfJar") {
    val keepDevHarness = providers.gradleProperty("keepDevHarness").isPresent
    doLast {
        if (keepDevHarness) {
            return@doLast
        }
        val jarFile = outputs.files.singleFile.toPath()
        FileSystems.newFileSystem(jarFile, null as ClassLoader?).use { fs ->
            // the downgraded classes, and the original ones JVM Downgrader keeps under META-INF/versions/<n>
            val dirs = mutableListOf(fs.getPath("dev/ftb/mods/ftbchunks/dev"))
            val versions = fs.getPath("META-INF/versions")
            if (Files.isDirectory(versions)) {
                Files.list(versions).use { vs -> vs.forEach { dirs.add(it.resolve("dev/ftb/mods/ftbchunks/dev")) } }
            }
            for (dir in dirs) {
                if (Files.exists(dir)) {
                    Files.walk(dir).use { paths ->
                        paths.sorted(Comparator.reverseOrder()).forEach { Files.delete(it) }
                    }
                }
            }
        }
    }
}
