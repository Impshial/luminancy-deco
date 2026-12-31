# Content

Block designs are developed separately. Only add blocks, artwork or recipes when explicitly supplied or requested.

# Git workflow

Push tested changes to `main`.

# CurseForge delivery

After every tested Luminancy Deco release, update the Luminancy instance at
`%USERPROFILE%\curseforge\minecraft\Instances\Luminancy`. This also applies to
replacement builds of the same version. Leave other profiles and mods alone.

Record the SHA-256 of the tested production JAR and run
`./tools/install_release.ps1 -TestedHash <sha256>`. The installer backs up old
Deco JARs and verifies that exactly one matching JAR is installed. If the game
is open, leave it running. Report the update as pending until the background
installer's log confirms the tested hash. Use disposable profiles for gameplay
tests.
