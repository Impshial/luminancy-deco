# Luminancy Deco

Forge add-on for Luminancy. Version 0.1.0 sets up mod loading and dependency checks. It contains no blocks or recipes.

## Requirements

| Component | Version |
| --- | --- |
| Minecraft Java Edition | 1.20.1 |
| Forge | 47.4.10 |
| Java | 17 |
| Luminancy | 0.12.3 or later for this Minecraft and Forge version |

Install Luminancy and Luminancy Deco separately on the client and server. Automatons is optional.

## Build

Use the Gradle wrappers in both projects. From this repository in PowerShell, with Luminancy checked out at `../Luminancy`, run

```powershell
..\Luminancy\gradlew.bat -p ..\Luminancy publishToMavenLocal
.\gradlew.bat build
.\gradlew.bat runGameTestServer
```

If ForgeGradle reports a certificate validation error on Windows, retry the Gradle command with `"-Djavax.net.ssl.trustStoreType=Windows-ROOT" "-Djavax.net.ssl.trustStore=NONE"` to use the Windows certificate store for that run.

The build uses the Luminancy version from the adjacent checkout when its Minecraft and Forge versions match. Otherwise it uses `luminancy_version` from `gradle.properties`. The selected version must be available in local Maven as `dev.luminancy:luminancy`.

The distributable JAR is in `build/libs/`. The Forge test runs separately with the test resources under `src/test`. Its classes and empty test structure are excluded from the JAR. Use `-PgameTestDirectory=run/withAutomatons` to run the same test in a separate folder with additional development mods.

## Project layout

- Mod ID and resource namespace — `luminancy_deco`
- Java entry point — `src/main/java/dev/luminancy/deco/LuminancyDeco.java`
- Forge metadata — `src/main/resources/META-INF/mods.toml`
- Client resources — `src/main/resources/assets/luminancy_deco/`
- Server data — `src/main/resources/data/luminancy_deco/`
