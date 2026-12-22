#!/usr/bin/env python3
"""Rebuilds app/src/main/assets/standins.txt: the SHA-256 of every stand-in (redirect) file that
uBlock Origin and AdGuard serve instead of an ad. AdBait counts an answer that is one of these files as
blocked. Run it now and then (needs network and npm):  python3 tools/update_standins.py"""
import hashlib, json, os, re, subprocess, sys, tarfile, tempfile, urllib.request

UBO = "https://raw.githubusercontent.com/gorhill/uBlock/master/src/"
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "standins.txt")

def get(url):
    with urllib.request.urlopen(url, timeout=30) as r:
        return r.read()

def main():
    rows = {}
    names = re.findall(r"\[\s*'([\w.\-]+)'\s*,\s*\{", get(UBO + "js/redirect-resources.js").decode())
    for n in sorted(set(names)):
        try:
            rows.setdefault(hashlib.sha256(get(UBO + "web_accessible_resources/" + n)).hexdigest(), "ubo/" + n)
        except Exception as e:
            print("skip uBO", n, e, file=sys.stderr)
    with tempfile.TemporaryDirectory() as tmp:
        tgz = subprocess.check_output(["npm", "pack", "@adguard/scriptlets", "--silent"], cwd=tmp, text=True).strip()
        with tarfile.open(os.path.join(tmp, tgz)) as t:
            t.extractall(tmp)
        d = os.path.join(tmp, "package", "dist", "redirect-files")
        for n in sorted(os.listdir(d)):
            with open(os.path.join(d, n), "rb") as f:
                rows.setdefault(hashlib.sha256(f.read()).hexdigest(), "adguard/" + n)
    with open(OUT, "w") as f:
        f.write("# SHA-256 of uBlock Origin and AdGuard stand-in files (tools/update_standins.py)\n")
        for h, n in sorted(rows.items(), key=lambda x: x[1]):
            f.write(f"{h} {n}\n")
    print(len(rows), "stand-ins ->", OUT)

if __name__ == "__main__":
    main()
