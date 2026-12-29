"""Validate the Hammerhead listing and optionally compare its APK or live assets."""
import argparse, hashlib, json, re, subprocess, urllib.request, zipfile, io
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
REPO = "heroseloi/karoo-track-guard"
RAW = "https://raw.githubusercontent.com/" + REPO + "/main/"
URL = RAW + "manifest.json"
ANDROID = "{http://schemas.android.com/apk/res/android}"

def check(condition, message):
    if not condition:
        raise SystemExit(message)

def verify():
    m = json.loads((ROOT / "manifest.json").read_text(encoding="utf-8"))
    gradle = (ROOT / "app/build.gradle.kts").read_text()
    for name in ("applicationId", "versionName", "versionCode"):
        value = re.search(r'^\s*' + name + r'\s*=\s*"?([^"\s]+)', gradle, re.M)[1]
        field = dict(applicationId="packageName", versionName="latestVersion", versionCode="latestVersionCode")[name]
        check(m[field] == (int(value) if name=="versionCode" else value), field + " differs from Gradle")
    check(type(m["latestVersionCode"]) is int and m["latestVersionCode"]>0, "Invalid version code")
    main = ROOT / "app/src/main"
    label = ET.parse(main / "res/values/strings.xml").find("./string[@name='app_name']").text
    check(m["label"] == label, "App label mismatch")
    meta = ET.parse(main / "AndroidManifest.xml").findall("application/meta-data")
    check(any(e.get(ANDROID+"name")=="io.hammerhead.karooext.MANIFEST_URL" and
              e.get(ANDROID+"value")==URL for e in meta), "Embedded manifest link mismatch")
    check(m["iconUrl"] == RAW+"docs/icon.png", "Unexpected icon URL")
    check((ROOT/"docs/icon.png").read_bytes().startswith(bytes.fromhex("89504e470d0a1a0a")), "Invalid icon")
    ver = re.escape(m["latestVersion"])
    check(re.fullmatch("https://github[.]com/"+REPO+"/releases/download/v"+ver+"(?:-beta)?/TrackGuard-"+ver+"[.]apk",m["latestApkUrl"]), "Unexpected APK link")
    return m

def get(url):
    with urllib.request.urlopen(url,timeout=45) as response:
        return response.read(32*1024*1024)

if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--apk", type=Path)
    p.add_argument("--aapt",default="aapt")
    p.add_argument("--live",action="store_true")
    args = p.parse_args()
    m = verify()
    if args.apk:
        badging = subprocess.check_output([args.aapt,"dump","badging",str(args.apk)],text=True)
        for key, field in [("name","packageName"),("versionCode","latestVersionCode"),("versionName","latestVersion")]:
            check(key+"='"+str(m[field])+"'" in badging.splitlines()[0], "APK mismatch for "+field)
        tree = subprocess.check_output([args.aapt,"dump","xmltree",str(args.apk),"AndroidManifest.xml"],text=True)
        check(URL in tree and "io.hammerhead.karooext.KAROO_EXTENSION" in tree, "APK missing extension metadata")
    if args.live:
        check(json.loads(get(URL))==m, "Live listing differs from local manifest")
        check(get(m["iconUrl"])==(ROOT/"docs/icon.png").read_bytes(), "Live icon mismatch")
        apk=get(m["latestApkUrl"])
        with zipfile.ZipFile(io.BytesIO(apk)) as z:
            check({"classes.dex","AndroidManifest.xml"}<=set(z.namelist()) and z.testzip() is None, "Broken download")
        if args.apk:
            check(args.apk.read_bytes()==apk, "Downloaded APK differs from local release")
        print("Downloaded APK SHA-256",hashlib.sha256(apk).hexdigest())
    print("Checks passed for",m["packageName"],m["latestVersion"],"code",m["latestVersionCode"])
