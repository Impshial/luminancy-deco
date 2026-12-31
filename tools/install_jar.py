"""Install the Deco release selected by install_release.ps1. Requires Python 3.11+."""

import argparse
import hashlib
import json
import shutil
import sys
import tempfile
import tomllib
import zipfile
from pathlib import Path

DECO = "luminancy_deco"
PARENT = "luminancy"


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def metadata(archive):
    name = "META-INF/mods.toml"
    return tomllib.loads(archive.read(name).decode("utf-8-sig")) if name in archive.namelist() else {}


def installed(mods):
    deco, parents = [], []
    for jar in mods.glob("*.jar"):
        with zipfile.ZipFile(jar) as archive:
            entries = metadata(archive).get("mods", [])
        for mod in entries:
            if mod["modId"] == DECO:
                if len(entries) != 1 or jar.is_symlink():
                    raise ValueError(f"Cannot replace a linked or multi-mod JAR: {jar}")
                deco.append(jar)
            if mod["modId"] == PARENT:
                parents.append(mod["version"])
    return deco, parents


def check_profile(instance, artifact, parents):
    with zipfile.ZipFile(artifact) as archive:
        info = metadata(archive)
        [mod] = info["mods"]
        if mod["modId"] != DECO or artifact.name != f"{DECO}-{mod['version']}.jar":
            raise ValueError("Expected the Luminancy Deco production JAR.")
        if archive.testzip() or "dev/luminancy/deco/LuminancyDeco.class" not in archive.namelist():
            raise ValueError("Invalid Deco JAR.")
        deps = {d["modId"]: d["versionRange"] for d in info["dependencies"][DECO]}
    profile = json.loads((instance / "minecraftinstance.json").read_text(encoding="utf-8-sig"))
    loader = profile["baseModLoader"]
    if (profile["gameVersion"] != loader["minecraftVersion"]
            or deps["minecraft"] != f"[{profile['gameVersion']}]"
            or deps["forge"] != f"[{loader['forgeVersion']}]"
            or loader["name"] != f"forge-{loader['forgeVersion']}"):
        raise ValueError(f"Expected Minecraft {deps['minecraft']} and Forge {deps['forge']}.")
    minimum = deps[PARENT].removeprefix("[").removesuffix(",)")
    if len(parents) != 1 or tuple(map(int, parents[0].split("."))) < tuple(map(int, minimum.split("."))):
        raise ValueError(f"Expected one Luminancy installation matching {deps[PARENT]}. Found {parents}.")


def install(instance, artifact, digest, *, check_only=False):
    mods = instance / "mods"
    backups = instance / ".luminancy-backups"
    if not mods.is_dir() or mods.resolve() != mods or backups.resolve() != backups:
        raise ValueError("Expected local mods and backup directories.")
    if sha256(artifact) != digest:
        raise ValueError("JAR differs from the tested build.")
    previous, parents = installed(mods)
    check_profile(instance, artifact, parents)
    target = mods / artifact.name
    if target.exists() and target not in previous:
        raise ValueError(f"Destination belongs to another mod: {target}")
    if previous == [target] and sha256(target) == digest:
        print(f"Already installed: {target}\nSHA-256: {digest}")
        return
    if check_only:
        return 3  # Safe to queue. Do not change a running profile.

    # Keep staging and backups on the instance volume for atomic renames and rollback.
    with tempfile.TemporaryDirectory(prefix=".deco-stage-", dir=instance) as directory:
        staged = Path(directory) / artifact.name
        shutil.copyfile(artifact, staged)
        if sha256(staged) != digest:
            raise ValueError("Staged JAR differs from the tested build.")
        moved = []
        published = False
        try:
            if previous:
                backups.mkdir(exist_ok=True)
                backup = Path(tempfile.mkdtemp(prefix=f"{target.stem}-", dir=backups))
                print(f"Backup: {backup}", flush=True)
                for old in previous:
                    moved.append((old, old.rename(backup / old.name)))
            staged.rename(target)
            published = True
            if installed(mods) != ([target], parents) or sha256(target) != digest:
                raise ValueError("Installed mod count or SHA-256 differs from the tested build.")
        except BaseException:
            if published:
                target.rename(staged)
            for original, saved in reversed(moved):
                saved.rename(original)
            raise
    print(f"Installed: {target}\nSHA-256: {digest}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("instance", type=Path)
    parser.add_argument("artifact", type=Path)
    parser.add_argument("digest")
    parser.add_argument("--check-only", action="store_true")
    args = parser.parse_args()
    try:
        sys.exit(install(args.instance.resolve(), args.artifact, args.digest.lower(), check_only=args.check_only))
    except Exception as error:
        sys.exit(str(error))
