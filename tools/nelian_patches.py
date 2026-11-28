#!/usr/bin/env python3
"""
Nelian porting tool: every change to Minecraft's decompiled source lives in patches/, one
unified diff per file, made against the untouched MCP-Reborn decompile
(build/srg2mcp/output.zip, written by ./gradlew setup). Nelian's own code is not here; it is
in src/nelian and does not depend on the decompile.

  python tools/nelian_patches.py make       write patches/ from src/main/java (run after every hook change)
  python tools/nelian_patches.py check      show files whose patch is missing or stale
  python tools/nelian_patches.py apply      reset the patched files to pristine and apply patches/
                                            (--src DIR / --pristine ZIP to target another tree, e.g. a
                                            newer MCP-Reborn branch; failed hunks go to *.rej)
  python tools/nelian_patches.py hooks      list every call into client.Nelian (file:line)

Porting to another Minecraft version:
  1. clone MCP-Reborn's branch for that version, ./gradlew setup
  2. copy src/nelian, tools, patches, build.gradle's Nelian blocks into it
  3. python tools/nelian_patches.py apply   -> fix the .rej hunks by hand (method names move)
  4. ./gradlew compileJava, fix src/nelian against the new APIs, then `make` again
"""
import argparse
import difflib
import io
import os
import re
import subprocess
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "src", "main", "java")
PATCHES = os.path.join(ROOT, "patches")
PRISTINE = os.path.join(ROOT, "build", "srg2mcp", "output.zip")


def read_text(data: bytes) -> str:
    return data.decode("utf-8").replace("\r\n", "\n")


def pristine_files(zip_path):
    with zipfile.ZipFile(zip_path) as z:
        return {n: read_text(z.read(n)) for n in z.namelist() if n.endswith(".java")}


def source_files(src):
    out = {}
    for base, _, files in os.walk(src):
        for f in files:
            if f.endswith(".java"):
                p = os.path.join(base, f)
                rel = os.path.relpath(p, src).replace(os.sep, "/")
                with open(p, "rb") as fh:
                    out[rel] = read_text(fh.read())
    return out


def make_patch(rel, old, new):
    lines = difflib.unified_diff(old.splitlines(keepends=True), new.splitlines(keepends=True),
                                 fromfile="a/" + rel, tofile="b/" + rel, n=3)
    text = "".join(l if l.endswith("\n") else l + "\n\\ No newline at end of file\n" for l in lines)
    return text


def patch_path(rel):
    return os.path.join(PATCHES, rel + ".patch")


def cmd_make(args):
    pristine = pristine_files(args.pristine)
    src = source_files(args.src)
    written, removed = 0, 0
    wanted = set()
    for rel, new in sorted(src.items()):
        old = pristine.get(rel)
        if old is None:
            print("not in the decompile (new file, keep it in src/nelian instead):", rel)
            continue
        if old == new:
            continue
        wanted.add(rel)
        text = make_patch(rel, old, new)
        path = patch_path(rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        previous = open(path, encoding="utf-8").read() if os.path.exists(path) else None
        if previous != text:
            with open(path, "w", encoding="utf-8", newline="\n") as fh:
                fh.write(text)
            written += 1
    for base, _, files in os.walk(PATCHES):
        for f in files:
            if f.endswith(".patch"):
                rel = os.path.relpath(os.path.join(base, f), PATCHES).replace(os.sep, "/")[:-len(".patch")]
                if rel not in wanted:
                    os.remove(os.path.join(base, f))
                    removed += 1
    print(f"{len(wanted)} patched files; {written} patches written, {removed} removed")


def cmd_check(args):
    pristine = pristine_files(args.pristine)
    src = source_files(args.src)
    bad = 0
    for rel, new in sorted(src.items()):
        old = pristine.get(rel)
        if old is None or old == new:
            continue
        path = patch_path(rel)
        if not os.path.exists(path) or open(path, encoding="utf-8").read() != make_patch(rel, old, new):
            print("stale or missing:", rel)
            bad += 1
    print("patches are up to date" if bad == 0 else f"{bad} files need `make`")
    return 1 if bad else 0


def cmd_apply(args):
    pristine = pristine_files(args.pristine)
    patches = []
    for base, _, files in os.walk(PATCHES):
        for f in files:
            if f.endswith(".patch"):
                patches.append(os.path.join(base, f))
    patches.sort()
    ok, failed = 0, []
    for p in patches:
        rel = os.path.relpath(p, PATCHES).replace(os.sep, "/")[:-len(".patch")]
        target = os.path.join(args.src, rel)
        if rel not in pristine:
            failed.append((rel, "file does not exist in this decompile"))
            continue
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with open(target, "w", encoding="utf-8", newline="\n") as fh:
            fh.write(pristine[rel])
        r = subprocess.run(["git", "apply", "--reject", "--whitespace=nowarn", "--unsafe-paths",
                            "--directory=" + os.path.relpath(args.src, ROOT).replace(os.sep, "/"), p],
                           cwd=ROOT, capture_output=True, text=True)
        if r.returncode == 0:
            ok += 1
        else:
            failed.append((rel, (r.stderr or r.stdout).strip().splitlines()[-1] if (r.stderr or r.stdout).strip() else "failed"))
    print(f"{ok} patches applied")
    for rel, why in failed:
        print("FAILED", rel, "-", why)
    return 1 if failed else 0


HOOK = re.compile(r"client\.Nelian\.")


def cmd_hooks(args):
    src = source_files(args.src)
    pristine = pristine_files(args.pristine)
    count = 0
    for rel, text in sorted(src.items()):
        if pristine.get(rel) == text:
            continue
        for i, line in enumerate(text.split("\n"), 1):
            if HOOK.search(line):
                print(f"{rel}:{i}: {line.strip()[:140]}")
                count += 1
    print(f"{count} hook lines")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("command", choices=["make", "check", "apply", "hooks"])
    ap.add_argument("--src", default=SRC)
    ap.add_argument("--pristine", default=PRISTINE)
    args = ap.parse_args()
    args.src = os.path.abspath(args.src)
    if not os.path.exists(args.pristine):
        sys.exit("no pristine decompile at " + args.pristine + " (run ./gradlew setup)")
    sys.exit({"make": cmd_make, "check": cmd_check, "apply": cmd_apply, "hooks": cmd_hooks}[args.command](args) or 0)


if __name__ == "__main__":
    main()
