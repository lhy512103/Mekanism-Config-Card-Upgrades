# AE2 material bridge contract tests

Run from the repository root with PowerShell and a JDK (17 or newer) on PATH:

```powershell
pwsh -File tools/tests/run-ae2-bridge-contract.ps1
```

The runner invokes `javac --release 17` and `java -ea`. It compiles the **current production** `Ae2MaterialBridge.java` and `Ae2Request.java` directly alongside the test and minimal dependency doubles. It does not copy or reimplement bridge methods, invoke Gradle, change the production build, or require `run/mods` / a running game. A source SHA256 is printed and checked after execution to detect concurrent bridge edits.

Each run creates a unique `mekcc-bridge-contract-*` directory under the system temporary directory. It retains generated doubles and compiled classes for diagnosis; no workspace output is created or deleted.

## Covered scenarios

- Actual partial extraction across inventory, bags, and AE versus inflated advertised stock.
- Failed all-or-nothing consumption refunds exactly the extracted amount; successful consumption does not refund.
- AE zero extraction (a stand-in for permission/power failure) and negative responses.
- Tag-sensitive matching, preserving tags on rollback and overflow.
- Refused bag extraction is not credited as successful extraction.
- Survival and creative full-inventory overflow is dropped rather than deleted.
- Empty offhand capacity, bag-first refunds, stack-size limits, and oversized refunds.
- Accessible count saturation and empty/nonpositive requests.
- A fixture self-check reproduces vanilla creative `Inventory.add` overflow deletion, ensuring the fixture can expose the former refund regression.

## Verification boundary

These are **production bridge contract tests with fake dependencies**, not Minecraft/Forge/AE2 integration tests. The doubles model only exercised behavior: inventory has three main slots and one offhand slot; bags are a list of slots; NBT equality is represented by a string value. AE stock/extraction is controlled by the test rather than a real ME network. Exact CompoundTag serialization, capabilities, Curios, AE security/energy, event callbacks, drop cancellation, Forge mappings, mixin application, and synchronization are not tested. Predicate-based factory-material methods and crafting UI methods compile but are not covered by this suite.

The helper's reservation, upgrade installation/removal, exception compensation, and output-slot draining are **not** exercised here. Those require separate tests and an eventual Forge runtime with the exact Mekanism dependency present; a successful contract run must not be described as a game integration pass.

Initial verification: Java 21.0.11 with `--release 17`, 15/15 scenarios passed. The runner prints the production source hash for each actual run; rerun after production edits.

## Reproducible isolated build

```powershell
.\gradlew.bat -I tools/tests/verification.init.gradle build compileBagRegression --console=plain
```

This writes artifacts to `build/verification` instead of sharing the IDE's normal build directory. `compileBagRegression` compiles the bag integration assertions against the actual dependency classpath; it does **not** execute them or start a game. A normal Gradle `test NO-SOURCE` result is not a passing gameplay test.

## Batch-coordinate boundaries

```powershell
pwsh -File tools/tests/run-limits-contract.ps1
```

This separately compiles the real `OperationLimits` class and checks ten cases, including reversed corners, negative coordinates, volume/edge limits and integer-extreme coordinates. It does not test player permissions, loaded chunks, packet handling or server tick timings.

## Optional-mod release signatures

```powershell
pwsh -File tools/tests/check-compat-signatures.ps1 -Javap "$env:JAVA_HOME/bin/javap.exe" -Download
```

`compat-artifacts.json` pins exact Minecraft 1.20.1 Forge release URLs and SHA-1 values; `-Download` is opt-in and files stay under ignored `build/compat-audit`. The script checks 28 selected signatures in seven actual published JARs using `javap`, without loading their classes. A second run can omit `-Download`. The recorded MoreMachine release is beta. Evolved's registry check is intentionally narrower than a tier-upgrade behavior test. This does not install mods or verify Mixin application/gameplay; see `docs/dependency-audit.md` for the tested scope and upstream JEI pin rationale.
