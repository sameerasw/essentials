#!/usr/bin/env python3
import re
import subprocess
import sys

ENTRY = re.compile(r'(\s*)(<(string|plurals|string-array)\b[^>]*\bname="([^"]+)"[^>]*?(?:/>|>.*?</\3>))', re.S)


def show(stage, path, required=True):
    result = subprocess.run(["git", "show", f":{stage}:{path}"], capture_output=True, text=True, check=required)
    return result.stdout if result.returncode == 0 else ""


def entries(text):
    return {m.group(4): m.group(2) for m in ENTRY.finditer(text)}


def resolve(path):
    base_text = show(2, path)
    before = entries(show(1, path, required=False))
    # Only what this commit changed, since the rest of an old branch can be outdated
    incoming = {k: v for k, v in entries(show(3, path)).items() if v != before.get(k)}
    seen = set()

    def sub(m):
        name = m.group(4)
        seen.add(name)
        return m.group(1) + incoming.get(name, m.group(2))

    out = ENTRY.sub(sub, base_text)
    extra = [v for k, v in incoming.items() if k not in seen]
    if extra:
        idx = out.rfind("</resources>")
        out = out[:idx] + "".join(f"    {e}\n" for e in extra) + out[idx:]
    with open(path, "w", encoding="utf-8") as f:
        f.write(out)
    subprocess.run(["git", "add", path], check=True)


if __name__ == "__main__":
    for p in sys.argv[1:]:
        resolve(p)
