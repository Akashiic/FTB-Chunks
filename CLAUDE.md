# FTB Chunks 1.7.10 port: context for whoever works here

Port of FTB Chunks (upstream, MC 26.1.2) to Forge 1.7.10, on the FTB Library and FTB Teams ports
(Akashiic/FTB-Library, Akashiic/FTB-Teams), for **private tests** in the TEOF modpack (upstream is All Rights
Reserved). Read `docs/PORT-1.7.10.md` first, then FTB Library's.

* Work on the session branch, PR into `1.7.10`; no force-push.
* FTB Library and FTB Teams from mavenLocal: `VERSION=0.1.0-port ./gradlew publishToMavenLocal` in each, after any
  change there.
* `./gradlew spotlessApply build`, then `scripts/check-jvmdg-stubs.sh`. Checkstyle refuses star imports: FTB Library's
  `scripts/expand_star_imports.py` expands them (pass `java.base.jmod`, `java.desktop.jmod` and the two mods' jars).
* Common classes must never name client-only types (the JVM verifier loads them on a dedicated server): client
  branches go in `client/` (see `client/ClientChunkQueries`).
* Dev client test: `touch run/client/ftbchunks-harness`, build, then run the client on a virtual display (Xvfb with
  `xrandr` installed, LWJGL 2 reads its modes); screenshots in `run/client/screenshots`, report in
  `run/client/ftbchunks-harness.txt`. `dev/` is stripped from the release jar (`build.gradle.kts`);
  `./gradlew reobfJar --rerun -PkeepDevHarness` keeps it, for a test jar run in the real modpack.
* Keep upstream names, structure and behaviour; change only what 1.7.10 forces, and say why in a comment when it is
  not obvious. Missing modern calls go into FTB Library's `modern` tree.
* The real client is the TEOF modpack (216 mods, Java 8, LWJGL 2, Angelica). What is not verified in game is written
  as "to be checked" in the docs.
