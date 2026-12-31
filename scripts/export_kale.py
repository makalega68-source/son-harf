"""Reproducible Android resource pack. No Android export templates are needed."""
import hashlib, os, pathlib, shutil, subprocess, sys, tempfile, zipfile
ROOT = pathlib.Path(__file__).resolve().parents[1]
GAME = ROOT / "kale/game"
PIN = "02ec53d1cc7dbb9cc6355393c61b9ab43d1244751a124f10248a4802830788cd"
EXE = "Godot_v4.5.1-stable_linux.x86_64"

def engine():
    path = os.environ.get("GODOT_BIN") or shutil.which("godot")
    if path:
        return os.path.abspath(path)
    if os.environ.get("GITHUB_ACTIONS") != "true" or sys.platform != "linux":
        raise SystemExit("Set GODOT_BIN to the Godot 4.5.1 executable.")
    out = pathlib.Path(os.environ["RUNNER_TEMP"]) / "kt-godot"
    out.mkdir(exist_ok=True)
    if not (out / EXE).exists():
        archive = out / (EXE + ".zip")
        subprocess.run(["curl", "--fail", "--retry", "3", "-sSL", "-o", str(archive),
            "https://github.com/godotengine/godot/releases/download/4.5.1-stable/" + archive.name],check=True)
        if hashlib.sha256(archive.read_bytes()).hexdigest() != PIN:
            raise RuntimeError("Godot archive verification failed")
        with zipfile.ZipFile(archive) as z:
            z.extract(EXE, out)
        (out / EXE).chmod(0o755)
    return str(out / EXE)

def run(args):
    result=subprocess.run(args, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=180)
    if result.returncode or "SCRIPT ERROR" in result.stdout or "ERROR:" in result.stdout:
        print(result.stdout)
        raise SystemExit("Kale export or self-test failed")
    for line in result.stdout.splitlines():
        if line.startswith(("PASS", "Godot Engine")): print(line)

def main():
    dest = pathlib.Path(sys.argv[1]).resolve()
    dest.parent.mkdir(parents=True,exist_ok=True)
    binary=engine()
    if not subprocess.check_output([binary, "--version"],text=True).startswith("4.5.1.stable"):
        raise SystemExit("GODOT_BIN must point to Godot 4.5.1 stable")
    with tempfile.TemporaryDirectory(dir=dest.parent.parent) as tmp:
        temp=pathlib.Path(tmp)
        src=temp/"game"
        shutil.copytree(GAME,src,ignore=shutil.ignore_patterns(".godot"))
        file=temp/"meydan.pck"
        cmd=[binary,"--headless","--path",str(src)]
        run(cmd+["--import"])
        run(cmd+["--export-pack","Android",str(file)])
        if file.stat().st_size < 1_000_000:
            raise SystemExit("Unexpectedly short game pack")
        play=[binary,"--headless","--main-pack",str(file)]
        for lang in ([],["--english","--quiet-fx"]):
            run(play+["--","--check"]+lang)
        for test in ("traffic","hareket"):
            run(play+["-s",str(ROOT/"kale/tests"/(test+".gd"))])
        os.replace(file,dest)

if __name__=="__main__":
    main()
