# Dependency and compatibility audit

Checked: 2026-11-10. Target: **Minecraft 1.20.1, Forge, Java 17**. Versions for other Minecraft releases/loaders are not upgrade candidates.

## Build dependencies

| Component | Previous | Selected | Reason / evidence |
| --- | --- | --- | --- |
| Forge | 47.4.10 | 47.4.29 | Latest 1.20.1 promotion; 47.4.28 is recommended, not a demonstrated requirement to downgrade. |
| Mekanism | 10.4.16.80 | unchanged | Latest artifact on its 1.20.1 line. Mandatory mod now also appears on the development runtime classpath. |
| JEI | 15.20.0.126 | **15.20.0.135** | Highest release before the known 1.20.1 dedicated-server tag-sync regression, not the numerically newest release. |
| Curios | 5.3.2+1.20.1 | 5.14.1+1.20.1 | Latest 1.20.1 line. Existing helper and slot-registration APIs remain present (deprecated, not removed). |
| ForgeGradle | dynamic [6.0.16,6.2) | 6.0.54 | Pin current release for reproducible resolution. |
| Librarian | dynamic 1.+ | 1.2.0 | Latest stable release; avoid development snapshots. |
| Parchment | 2023.09.03-1.20.1 | unchanged | Retain the mappings for this Minecraft release. |
| Gradle wrapper | 8.8 | unchanged | Working ForgeGradle 6 build; do not blindly jump to Gradle 9. |
| Mixin annotation processor | 0.8.5 | unchanged | Keep the known-working Forge 1.20.1 toolchain; changing AP alone does not update the loader's runtime. |

Coordinates remain `net.minecraftforge:forge`, `mekanism:Mekanism`, `mezz.jei:jei-1.20.1-{common-api,forge-api,forge}`, and `top.theillusivec4.curios:curios-forge:<version>:api`.

Official metadata:

- [Forge promotions](https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json)
- [Forge 47.4.29 POM](https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.4.29/forge-1.20.1-47.4.29.pom)
- [Mekanism Maven metadata](https://modmaven.dev/mekanism/Mekanism/maven-metadata.xml)
- [JEI Maven metadata](https://maven.blamejared.com/mezz/jei/jei-1.20.1-forge/maven-metadata.xml)
- [Curios Maven metadata](https://maven.theillusivec4.top/top/theillusivec4/curios/curios-forge/maven-metadata.xml)
- [ForgeGradle metadata](https://maven.minecraftforge.net/net/minecraftforge/gradle/ForgeGradle/maven-metadata.xml)
- [Librarian metadata](https://maven.parchmentmc.org/org/parchmentmc/librarian/forgegradle/org.parchmentmc.librarian.forgegradle.gradle.plugin/maven-metadata.xml)

Sponge's repository metadata could not be inspected through the web fetcher (robots restriction). No claim is made that the retained MixinGradle snapshot is the newest release.

## Why JEI is pinned below latest

Latest published candidate found: **15.74.0.234**. JEI's upstream [issue #4621](https://github.com/mezz/JustEnoughItems/issues/4621) reports missing Mekanism recipes on a Forge 1.20.1 dedicated server; [PR #4622](https://github.com/mezz/JustEnoughItems/pull/4622) was not merged when checked. This is an upstream startup-order regression, not a fault in this mod's recipe extension.

Exact published source archives were compared:

- [15.20.0.135](https://maven.blamejared.com/mezz/jei/jei-1.20.1-forge/15.20.0.135/jei-1.20.1-forge-15.20.0.135-sources.jar): startup waits for **TagsUpdatedEvent and RecipesUpdatedEvent**.
- [15.21.0.136](https://maven.blamejared.com/mezz/jei/jei-1.20.1-forge/15.21.0.136/jei-1.20.1-forge-15.21.0.136-sources.jar): tag wait removed.
- 15.74.0.234: tag wait still absent.

The [upstream change](https://github.com/mezz/JustEnoughItems/commit/229d98fbe81ca6518dac976d61d624e5b603fea3) was backported from newer Minecraft, whose login/configuration sequence differs. We avoid patching JEI internals with another Mixin. Re-evaluate this pin after an official fix ships. This choice avoids the known regression; it is not a guarantee of every modpack combination.

## Optional mods: exact published JAR audit

These are **not bundled dependencies**. Updating the mod does not install or update the player's optional mods. Pinned public artifacts, checksums and selected ABI expectations are in [compat-artifacts.json](../tools/tests/compat-artifacts.json).

| Mod | Audited 1.20.1 Forge release | Result |
| --- | --- | --- |
| AE2 | 15.4.12 | Exact JAR confirms `IActionSource.ofPlayer`, `StorageHelper.poweredExtraction`, `CraftAmountMenu.open`, `IGridLinkableHandler`; selected signatures match. GuideME is separately required. |
| Building Gadgets 2 | 1.0.8 | Exact JAR confirms full `addToMap` arguments, `setRealBlock`, and `StatePos.state/pos`. |
| FTB Ultimine | 2001.1.8 | Exact JAR confirms all reflected player-cache methods and `getMaxBlocks`. Requires FTB Library and Architectury. |
| Inventory Profiles Next | 1.10.20 | Exact **Forge 1.20.1** JAR confirms `HintsManagerNG.INSTANCE/getHints` and `setIgnore/setForce`. Requires libIPN and Kotlin for Forge. |
| Mekanism Extras | 1.5.0 | **Project defect fixed:** factory item renamed to `ItemBlockExtraFactory`; old-only pseudo Mixin skipped it. Keep both old and new optional targets. Installer/upgrade attribute signatures remain. |
| Mekanism MoreMachine | 1.2.1 **beta** | Exact JAR confirms both ordinary and advanced factory targets. This is a beta candidate, not a stable recommendation. |
| Evolved Mekanism | 1.3.0-fix2 | Exact archive/checksum and registry class inspected; current source registers Mekanism-native installers. Existing registry-ID fallback remains relevant. Full tier-enum/upgrade behavior needs in-game verification. Requires Iglee's Library. |

Verified Modrinth Maven POM coordinates (repository `https://api.modrinth.com/maven`):

- `maven.modrinth:ae2:QRpVsqDI`
- `maven.modrinth:inventory-profiles-next:CrtAI3P9`
- `maven.modrinth:mekanism_extra:9T6CetkG`
- `maven.modrinth:mekanismmoremachine:PQ3IlR98`
- `maven.modrinth:evolved-mekanism:wbYHsNgU`

Use exact version IDs: `15.4.12` alone is ambiguous between AE2 loaders. These POMs do not declare all mod prerequisites; do not assume transitive resolution creates a usable modpack.

## Verification boundary

- Forge 47.4.29 + Curios 5.14.1 resolved and completed a full build and bag-regression **compilation**.
- Exact optional release JARs are SHA-1 checked against release metadata; `javap` inspects bytecode without loading/executing mod classes.
- Reproducible command: `pwsh -File tools/tests/check-compat-signatures.ps1 -Javap <JDK-javap-path> -Download`.
- Final `build compileBagRegression` passed with Forge 47.4.29, Curios 5.14.1 and JEI 15.20.0.135, including reobfuscation. The existing 15 material and 10 boundary contract cases passed; these use isolated dependencies and are not gameplay tests. All 28 selected ABI checks across seven pinned optional JARs passed.
- No client join, dedicated-server startup, Mixin transformation smoke test, or full optional-mod pack gameplay has been performed. Static ABI checks cannot prove behavior, classloading, menu synchronization or interaction with other mods.
- BG2 compiler stubs remain build-time-only and are excluded from the shipped JAR; their signatures are checked against the pinned actual release, rather than assumed current.
