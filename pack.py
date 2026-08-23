import sys, zipfile

apk_path, dex_path = sys.argv[1], sys.argv[2]
with open(dex_path, "rb") as f:
    dex_bytes = f.read()
with zipfile.ZipFile(apk_path, "a", zipfile.ZIP_DEFLATED) as z:
    if "classes.dex" in z.namelist():
        raise SystemExit("classes.dex already present")
    z.writestr("classes.dex", dex_bytes)
print("injected classes.dex ->", apk_path)
