"""Build a self-contained app image on the target OS using a JDK, Python and curl."""
import hashlib
import os
import platform
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BUILD = ROOT / "build"
NAME = "SITLostFound"
# Azul Zulu Community OpenJDK 17.0.21.1 with JavaFX. SHA-256 from Azul package metadata.
RUNTIMES = {
    "linux-x64": ("linux_x64.tar.gz", "3a51dfea250fc65398f0141ad832b3a483f77bb410ad1475345d9910d9335a7d"),
    "windows-x64": ("win_x64.zip", "38fce7ddb4675657d07b945448b6fd7382731330c479df8adc51693d18205618"),
    "macos-arm64": ("macosx_aarch64.tar.gz", "e223f787805f7c4f24645dacb81d4bc0cc75a6959de0843664b535bbfd1daa56"),
    "macos-x64": ("macosx_x64.tar.gz", "4bc195e6d617c54d9e9ed4ac8e46d317214e27f10bbf5a4164290de4ef53413c"),
}


def run(*args):
    subprocess.run([str(a) for a in args], check=True, cwd=ROOT)


def digest(path):
    result = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            result.update(chunk)
    return result.hexdigest()


def runtime(target, work):
    suffix, checksum = RUNTIMES[target]
    filename = "zulu17.70.201-ca-fx-jre17.0.21.1-" + suffix
    archive = BUILD / "distcache" / filename
    archive.parent.mkdir(exist_ok=True)
    if not archive.exists() or digest(archive) != checksum:
        run("curl", "--fail", "--location", "--retry", "3", "--output", archive,
            "https://cdn.azul.com/zulu/bin/" + filename)
    if digest(archive) != checksum:
        raise SystemExit("Runtime checksum mismatch")
    destination = work / "runtime"
    destination.mkdir()
    if filename.endswith(".zip"):
        shutil.unpack_archive(archive, destination)
    else:
        run("tar", "-xzf", archive, "-C", destination)
    home, = destination.iterdir()
    return home / "Contents/Home" if target.startswith("macos") else home


def build(home, work):
    classes = work / "classes"
    inputs = work / "input"
    inputs.mkdir()
    java = home / "bin" / ("java.exe" if os.name == "nt" else "java")
    sources = sorted((ROOT / "core").glob("*/*.java"))
    run("javac", "-encoding", "UTF-8", "--system", home, "-source", "17", "-target", "17",
        "--add-modules", "javafx.controls", "-cp", ROOT / "lib/*", "-d", classes, *sources)
    for asset in ("core/app/app.css", "core/reportui/demo-items.png"):
        shutil.copy2(ROOT / asset, classes / asset)
    driver, = (ROOT / "lib").glob("postgresql-*.jar")
    gson, = (ROOT / "lib").glob("gson-*.jar")
    shutil.copy2(gson, inputs)
    shutil.copy2(driver, inputs)
    manifest = work / "MANIFEST.MF"
    manifest.write_text(f"Main-Class: core.app.Launcher\nClass-Path: {driver.name} {gson.name}\n", encoding="ascii")
    jar = inputs / "SITLostFound.jar"
    run("jar", "--create", "--file", jar, "--manifest", manifest, "-C", classes, ".")
    checks = work / "checks"
    run("javac", "--release", "17", "-encoding", "UTF-8", "-cp", jar, "-d", checks,
        *sorted((ROOT / "testing").glob("*.java")))
    for test in ("testing.StudentTest", "testing.ReportTest", "core.reports.PhotoFileTest", "core.app.DemoTest"):
        run(java, "-ea", "-cp", os.pathsep.join(map(str, (checks, jar, driver))), test)
    return inputs


def main():
    os_name = {"darwin": "macos", "win32": "windows"}.get(sys.platform, sys.platform)
    arch = {"amd64": "x64", "x86_64": "x64", "aarch64": "arm64"}.get(
        platform.machine().lower(), platform.machine().lower())
    target = os_name + "-" + arch
    if target not in RUNTIMES:
        raise SystemExit("No bundled runtime for " + target + ". Use the source instructions.")
    BUILD.mkdir(exist_ok=True)
    out = ROOT / "dist"
    out.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=BUILD) as tmp:
        work = Path(tmp)
        home = runtime(target, work)
        inputs = build(home, work)
        bundle = work / "bundle"
        bundle.mkdir()
        run("jpackage", "--type", "app-image", "--dest", bundle, "--name", NAME,
            "--app-version", "1.1.0", "--vendor", "SIT Group 7", "--runtime-image", home,
            "--input", inputs, "--main-jar", NAME + ".jar", "--main-class", "core.app.Launcher",
            "--java-options", "--add-modules=javafx.controls")
        shutil.copy2(ROOT / "packaging/START-HERE.txt", bundle)
        shutil.copy2(ROOT / "lib/GSON-LICENSE.txt", bundle)
        filename = NAME + "-" + target
        if os_name == "windows":
            result = Path(shutil.make_archive(str(out / filename), "zip", bundle))
        else:
            result = out / (filename + ".tar.gz")
            run("tar", "-czf", result, "-C", bundle, ".")
        print(digest(result), result.name)


if __name__ == "__main__":
    main()
