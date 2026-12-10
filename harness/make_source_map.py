#!/usr/bin/env python3
"""Writes harness/SOURCE-MAP.json (where every harness file came from), or checks it.

python3 harness/make_source_map.py [--check]
"""
import hashlib, json, pathlib, sys

HERE = pathlib.Path(__file__).resolve().parent
REPO = HERE.parent
COMMIT = "a4789afc8c7b94a713e70ac88808907b1607a2d4"
RAW = "https://raw.githubusercontent.com/hneemann/Digital/" + COMMIT + "/"


def sha(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()


def build():
    files = []
    base = HERE / "digital-a4789afc"
    for p in sorted(base.rglob("*.java")):
        rel = p.relative_to(base).as_posix()
        files.append({"harness_path": p.relative_to(REPO).as_posix(),
                      "upstream_path": rel, "upstream_commit": COMMIT,
                      "status": "unmodified copy", "sha256": sha(p),
                      "verify_url": RAW + rel})
    for p in sorted((HERE / "stub").rglob("*.java")):
        rel = p.relative_to(HERE / "stub").as_posix()
        files.append({"harness_path": p.relative_to(REPO).as_posix(),
                      "upstream_path": "src/main/java/" + rel, "upstream_commit": COMMIT,
                      "status": "stub (the real one needs XStream), returns the key",
                      "sha256": sha(p)})
    for name in ("Add", "Sub"):
        p = REPO / "reference" / "baseline" / (name + ".java")
        rel = "src/main/java/de/neemann/digital/core/arithmetic/" + name + ".java"
        files.append({"harness_path": p.relative_to(REPO).as_posix(), "upstream_path": rel,
                      "upstream_commit": COMMIT, "status": "baseline copy",
                      "sha256": sha(p), "verify_url": RAW + rel})
    after = REPO / "reference" / "upstream-after"
    if after.is_dir():
        for p in sorted(after.glob("*.java")):
            rel = "src/main/java/de/neemann/digital/core/arithmetic/" + p.name
            c = "31cd0d1b4b6cc5009f681dea692c17ed9303464a"
            files.append({"harness_path": p.relative_to(REPO).as_posix(), "upstream_path": rel,
                          "upstream_commit": c, "status": "upstream after copy",
                          "sha256": sha(p),
                          "verify_url": "https://raw.githubusercontent.com/hneemann/Digital/" + c + "/" + rel})
    return {"repository": "https://github.com/hneemann/Digital", "files": files}


if __name__ == "__main__":
    target = HERE / "SOURCE-MAP.json"
    data = build()
    if "--check" in sys.argv:
        old = json.loads(target.read_text())
        bad = [f["harness_path"] for f in data["files"] if f not in old["files"]]
        bad += [f["harness_path"] for f in old["files"] if f not in data["files"]]
        if bad:
            print("SOURCE-MAP mismatch: " + ", ".join(sorted(set(bad))))
            sys.exit(1)
        print("harness sources match SOURCE-MAP.json (%d files)" % len(data["files"]))
    else:
        target.write_text(json.dumps(data, indent=2) + "\n")
        print("wrote", target.relative_to(REPO), len(data["files"]), "files")
