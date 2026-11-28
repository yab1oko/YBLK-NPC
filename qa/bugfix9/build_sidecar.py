"""Build only the optional production-runtime QA mod in an isolated directory."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import zipfile


def build(workspace: Path, fixture_name: str = "bugfix9") -> Path:
    project = Path(__file__).resolve().parents[2]
    fixture = project / "qa" / fixture_name
    mod_id, namespace, display = {
        "bugfix9": ("npcqa9", "qa9", "NPC playback QA"),
        "path102": ("navqa102", "navqa", "NPC navigation fixture"),
        "r3": ("r3routeqa", "r3qa", "NPC straight route QA"),
        "attacks-r3": ("npcattackqa", "attackqa", "NPC attack selection fixture"),
        "journal-r3": ("r3journalqa", "r3journalqa", "NPC journal layout fixture"),
    }[fixture_name]
    workspace = workspace.resolve()
    if project in workspace.parents or project == workspace:
        raise ValueError("Use an external empty scratch directory")
    workspace.mkdir(parents=True, exist_ok=True)
    if any(workspace.iterdir()):
        raise ValueError("The scratch directory must be empty")
    for name in ("gradle", "src"):
        shutil.copytree(project / name, workspace / name)
    for name in ("gradlew.bat", "gradlew", "build.gradle", "settings.gradle", "gradle.properties"):
        shutil.copy2(project / name, workspace / name)
    shutil.copytree(fixture / "src/main/java", workspace / "src/main/java", dirs_exist_ok=True)
    metadata = workspace / "src/main/resources/META-INF/mods.toml"
    metadata.write_text(
        'modLoader="javafml"\nloaderVersion="[47,)"\nlicense="All Rights Reserved"\n'
        f'[[mods]]\nmodId="{mod_id}"\nversion="1.0"\ndisplayName="{display}"\n',
        encoding="utf-8",
    )
    wrapper = workspace / ("gradlew.bat" if os.name == "nt" else "gradlew")
    # The full namespace must participate in reobfuscation so inherited Minecraft methods
    # invoked via NpcEntity get their production names. Extract only the fixture afterward.
    subprocess.run([str(wrapper), "jar", "--console=plain"], cwd=workspace, check=True)
    built, = (workspace / "build/libs").glob("*.jar")
    result = workspace / f"{mod_id}.jar"
    with zipfile.ZipFile(built) as source, zipfile.ZipFile(result, "w", zipfile.ZIP_DEFLATED) as output:
        for name in source.namelist():
            if name.startswith(f"com/ksorgh/yblknpc/{namespace}/") or name in {"META-INF/mods.toml", "pack.mcmeta"}:
                output.writestr(name, source.read(name))
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scratch", type=Path)
    parser.add_argument("--fixture", choices=("bugfix9", "path102", "r3", "attacks-r3", "journal-r3"), default="bugfix9")
    args = parser.parse_args()
    print(build(args.scratch, args.fixture))
