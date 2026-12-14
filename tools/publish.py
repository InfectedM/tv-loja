#!/usr/bin/env python3
"""Builds the add-ons and packs the themes of a CleanYourTV checkout into a store release.

    python3 tools/publish.py --source ../cleanyourtv            # fill dist/
    python3 tools/publish.py --release v1                       # upload dist/ as that release
"""
import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import zipfile
from pathlib import Path

REPO = "InfectedM/tv-loja"
ROOT = Path(__file__).resolve().parent.parent
DIST = ROOT / "dist"
SDK = Path(os.environ.get("ANDROID_HOME", Path.home() / "Android/Sdk"))
IMAGES = (".jpg", ".jpeg", ".png", ".webp")


def plain(markdown):
    return re.sub(r"\[([^\]]*)\]\([^)]*\)", r"\1", markdown).replace("`", "").replace("**", "").strip()


def parse_addons(text):
    rows = re.findall(r"^\| \[([^\]]+)\]\(([\w-]+)/\) \| (.*?) \|", text, re.M)
    return {folder: (name, plain(desc)) for name, folder, desc in rows}


def parse_themes(text):
    return {folder: plain(desc) for folder, desc in re.findall(r"^\| `([\w-]+)/` \| (.*?) \|", text, re.M)}


def needs_pc(script):
    return bool(re.search(r"pm grant|appops set|cmd notification|settings put", script))


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def entry(path, image, **extra):
    return dict(extra, sha256=sha256(path), size=path.stat().st_size, image=image)


def picture(folder, name):
    shot = folder / "screenshot.jpg"
    if shot.exists():
        shutil.copy(shot, DIST / name)
    return name


def badging(apk):
    aapt = sorted(SDK.glob("build-tools/*/aapt2"))[-1]
    out = subprocess.run([aapt, "dump", "badging", apk], check=True, capture_output=True, text=True).stdout
    m = re.search(r"^package: name='([^']+)' versionCode='(\d+)'", out, re.M)
    return m[1], int(m[2])


def build_addon(folder):
    # tv-hub signs its release only with a keystore named in the environment: the same debug key as the rest.
    env = dict(os.environ, ANDROID_HOME=str(SDK),
               TVHUB_KEYSTORE=str(Path.home() / ".android/debug.keystore"), TVHUB_KEYSTORE_PASSWORD="android",
               TVHUB_KEY_ALIAS="androiddebugkey", TVHUB_KEY_PASSWORD="android")
    run = subprocess.run(["./gradlew", "assembleRelease", "-q", "--console=plain"], cwd=folder, env=env,
                         capture_output=True, text=True, timeout=900)
    apks = list((folder / "app/build/outputs/apk/release").glob("*.apk"))
    if run.returncode or len(apks) != 1:
        lines = (run.stderr or run.stdout).strip().splitlines()
        raise RuntimeError(lines[0] if lines else "no APK")
    return apks[0]


def signer(apk):
    tool = sorted(SDK.glob("build-tools/*/apksigner"))[-1]
    out = subprocess.run([tool, "verify", "--print-certs", apk], check=True, capture_output=True, text=True).stdout
    return re.search(r"SHA-256 digest: (\w+)", out)[1]


def build(source):
    shutil.rmtree(DIST, ignore_errors=True)
    DIST.mkdir()
    catalog = {"base": "", "addons": [], "themes": []}
    failed = []

    # The store itself, whose signing key every add-on has to match.
    store = build_addon(ROOT)
    shutil.copy(store, DIST / "tvloja.apk")
    key = signer(store)

    names = parse_addons((source / "addons/README.md").read_text())
    for folder in sorted(p for p in (source / "addons").iterdir() if (p / "gradlew").exists()):
        ident = folder.name
        try:
            apk = build_addon(folder)
            if signer(apk) != key:
                raise RuntimeError("signed with another key")
            target = DIST / f"addon-{ident}.apk"
            shutil.copy(apk, target)
            package, version = badging(target)
            name, desc = names.get(ident, (ident, ""))
            scripts = "".join(p.read_text() for p in folder.glob("*.sh"))
            catalog["addons"].append(entry(
                target, picture(folder, f"img-addon-{ident}.jpg"), id=ident, name=name, desc=desc,
                package=package, versionCode=version, apk=target.name, needsPc=needs_pc(scripts)))
            print("ok  ", ident, flush=True)
        except (RuntimeError, subprocess.SubprocessError) as error:
            failed.append((ident, str(error)))
            print("FAIL", ident, error, flush=True)

    descriptions = parse_themes((source / "themes/README.md").read_text())
    for folder in sorted(p for p in (source / "themes").iterdir() if (p / "config.json").exists()):
        ident = folder.name
        target = DIST / f"theme-{ident}.zip"
        files = [folder / "config.json", folder / "wallpaper.jpg", folder / "wallpapers/captions.txt"]
        files += sorted(p for p in folder.glob("wallpapers/*") if p.suffix.lower() in IMAGES)
        with zipfile.ZipFile(target, "w") as z:
            for f in files:
                if f.exists():
                    z.write(f, f.relative_to(folder).as_posix())
        credits = folder / "CREDITS.md"
        if credits.exists():
            shutil.copy(credits, DIST / f"credits-{ident}.md")
        catalog["themes"].append(entry(
            target, picture(folder, f"img-theme-{ident}.jpg"), id=ident, name=ident.replace("-", " ").replace("_", " ").title(),
            desc=descriptions.get(ident, ""), zip=target.name))

    shutil.copy(source / "LICENSE", DIST / "LICENSE-CleanYourTV.txt")
    (DIST / "catalog.json").write_text(json.dumps(catalog, indent=1, ensure_ascii=False))
    print(f"\n{len(catalog['addons'])} add-ons, {len(catalog['themes'])} themes, {len(failed)} failed")
    for ident, error in failed:
        print(" -", ident, error)


def release(tag):
    path = DIST / "catalog.json"
    catalog = json.loads(path.read_text())
    catalog["base"] = f"https://github.com/{REPO}/releases/download/{tag}/"
    path.write_text(json.dumps(catalog, indent=1, ensure_ascii=False))
    subprocess.run(["gh", "release", "create", tag, "--repo", REPO, "--title", tag,
                    "--notes", "Add-ons and themes built from Gathin23/cleanyourtv (MIT).",
                    *sorted(str(p) for p in DIST.iterdir())], check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=Path)
    parser.add_argument("--release")
    args = parser.parse_args()
    if args.source:
        build(args.source.resolve())
    if args.release:
        release(args.release)
