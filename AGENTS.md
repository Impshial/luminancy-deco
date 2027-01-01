# Content

Block designs are developed separately. Only add blocks, artwork or recipes when explicitly supplied or requested.

# Versioning

Luminancy, Luminancy Deco, Luminancy Automatons and Luminancy Chimera have independent versions. Give each changed mod a new version, including small fixes and changes limited to models, textures, recipes or text. Before building, increment that mod's `mod_version` in `gradle.properties` by one patch unless the user specifies a higher version.

Once a build is delivered or pushed, use a new version for any further mod change. Keep unchanged mods at their current versions when rebuilding for compatibility tests.

# Git workflow

Always commit and push tested changes to `main`. Verify that the remote branch matches the local commit before reporting completion. If a push fails, report which changes remain local.

# CurseForge delivery

After every tested Luminancy Deco release, update the Luminancy instance at
`%USERPROFILE%\curseforge\minecraft\Instances\Luminancy`. Leave other profiles and mods alone.

Record the SHA-256 of the tested production JAR and run
`./tools/install_release.ps1 -TestedHash <sha256>`. The installer backs up old
Deco JARs and verifies that exactly one matching JAR is installed. If the game
is open, leave it running. Report the update as pending until the background
installer's log confirms the tested hash. Use disposable profiles for gameplay
tests.
