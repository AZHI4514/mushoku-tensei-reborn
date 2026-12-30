"""Exercise the classes dependency with an isolated Gradle cache and no game launch."""
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
WRAPPER = [str(ROOT / "gradlew.bat")] if os.name == "nt" else ["sh", "./gradlew"]


def check(directory: Path) -> None:
    init = directory / "output.gradle"
    init.write_text("allprojects { layout.buildDirectory.set(file(providers.gradleProperty('probeBuild').get())) }\n",
                    encoding="utf-8")
    build = directory / "build"
    command = [*WRAPPER, "--offline", "--console=plain", "--configuration-cache",
               "--project-cache-dir", str(directory / "cache"), "-I", str(init),
               f"-PprobeBuild={build}", "classes", "-x", "compileJava"]

    def run(label: str, code: int, *markers: str) -> None:
        result = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                text=True, encoding="utf-8", errors="replace")
        print(f"{label} (exit {result.returncode})\n{result.stdout}", flush=True)
        missing = [s for s in ("> Task :verifyRuntimeResources", *markers) if s not in result.stdout]
        if result.returncode != code or missing:
            raise SystemExit(f"FAIL {label} expected exit {code}, missing {missing}")

    run("fresh output", 0, "Configuration cache entry stored")
    output = build / "resources/main"
    metadata = (output / "META-INF/neoforge.mods.toml").read_text(encoding="utf-8")
    if 'modId="mushoku_tensei_reborn"' not in metadata or "${modVersion}" in metadata:
        raise SystemExit("Incorrect mod ID or unexpanded version in isolated output")
    extra = "assets/mushoku_tensei_reborn/models/item/obsolete_probe.json"
    stale = output / extra
    with stale.open("x", encoding="utf-8") as handle:
        handle.write("{}\n")
    cached = ("Reusing configuration cache", "> Task :processResources UP-TO-DATE")
    try:
        run("stale output", 1, *cached, "> Task :verifyRuntimeResources FAILED",
            "Runtime resource mismatch", f"Unexpected: [{extra}]")
    finally:
        stale.unlink(missing_ok=True)
    run("restored output", 0, *cached)
    print("PASS classes rejected the extra resource on a cached build and accepted the restored output")


if __name__ == "__main__":
    with TemporaryDirectory(prefix="mtr-resources-") as folder:
        check(Path(folder))
