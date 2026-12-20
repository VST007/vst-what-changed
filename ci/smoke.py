#!/usr/bin/env python3
"""Uses the real app on an emulated phone: first snapshot, the same phone twice, a made-up update after a restart, and files."""
import datetime, json, os, re, subprocess, sys, time

PKG = "com.vst.whatchanged.debug"
ACTIVITY = f"{PKG}/com.vst.whatchanged.MainActivity"
os.makedirs("out", exist_ok=True)


def adb(*args, check=True, binary=False):
    r = subprocess.run(["adb", *args], capture_output=True, timeout=300)
    if check and r.returncode:
        sys.exit(f"adb {args} failed: {r.stdout[-500:]} {r.stderr[-500:]}")
    return r.stdout if binary else r.stdout.decode(errors="replace")


def sh(command, check=True):
    return adb("shell", command, check=check)


def app(command, check=True):
    """Runs inside the app's own folder."""
    return sh(f"run-as {PKG} sh -c '{command}'", check)


def read(path):
    for attempt in range(3):
        data = adb("exec-out", f"run-as {PKG} cat files/{path}", binary=True)
        try:
            return json.loads(data)
        except ValueError:
            # Says what came instead, to tell a broken file from a broken connection to the emulator.
            print("not readable:", path, len(data), data[:200], app("ls -la files files/snapshots", check=False))
            time.sleep(5)
    fail(f"{path} is not a good file")


def read_saved(name):
    """A file in Downloads. The connection sometimes gives nothing back, but a file that is really empty still fails."""
    for attempt in range(3):
        data = adb("exec-out", f"cat /sdcard/Download/{name}", binary=True)
        try:
            return json.loads(data)
        except ValueError:
            print("not readable:", name, len(data), data[:200], sh(f"ls -l /sdcard/Download/{name}", check=False))
            time.sleep(5)
    fail(f"{name} is not a good file")


def shot(name):
    time.sleep(1.5)
    with open(f"out/{name}.png", "wb") as f:
        f.write(adb("exec-out", "screencap -p", binary=True))


def fail(why):
    shot("failed")
    print(adb("logcat", "-d", "-b", "crash")[-4000:], adb("logcat", "-d", "-s", "WhatChanged")[-3000:])
    sys.exit(why)


def nodes():
    sh("uiautomator dump /sdcard/ui.xml >/dev/null 2>&1", check=False)
    text = adb("exec-out", "cat /sdcard/ui.xml", check=False)
    out = []
    for n in re.findall(r"<node [^>]*>", text):
        a = dict(re.findall(r'([\w-]+)="([^"]*)"', n))
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", a["bounds"]))
        out.append((a.get("text", ""), a.get("content-desc", ""), (x1 + x2) // 2, (y1 + y2) // 2))
    return out


def find(label, seconds=60):
    """Waits for a text or description that is the label, or starts with it."""
    end = time.time() + seconds
    seen = []
    while time.time() < end:
        seen = nodes()
        # The exact words first: "Save a snapshot" is also how a sentence starts.
        for match in (str.__eq__, str.startswith):
            for t, d, x, y in seen:
                if match(t.lower(), label.lower()) or match(d.lower(), label.lower()):
                    return x, y
        # A slow emulator can show its own "isn't responding" message first.
        for t, _, x, y in seen:
            if t == "Wait":
                sh(f"input tap {x} {y}")
        time.sleep(2)
    fail(f"'{label}' is not on the screen: {[t or d for t, d, _, _ in seen if t or d]}")


def tap(label, seconds=60):
    x, y = find(label, seconds)
    sh(f"input tap {x} {y}")
    time.sleep(1)


def swipe(up=True):
    sh("input swipe 500 1600 500 500" if up else "input swipe 500 500 500 1600")
    time.sleep(1)


def scroll_to(label, tries=8):
    """Goes down the page until the label is well inside the screen."""
    for _ in range(tries):
        seen = nodes()
        for t, d, x, y in seen:
            if label.lower() in (t.lower(), d.lower()) and 200 < y < 2150:
                return x, y
        # Something of the emulator's own "isn't responding".
        for t, _, x, y in seen:
            if t == "Wait":
                sh(f"input tap {x} {y}")
                time.sleep(2)
        sh("input swipe 500 1500 500 900 600")
        time.sleep(1)
    fail(f"'{label}' is not on the page: {[t or d for t, d, _, _ in nodes() if t or d]}")


def open_section(label, name):
    x, y = scroll_to(label)
    sh(f"input tap {x} {y}")
    find("Back")
    shot(name)


def wait_file(path, seconds=420):
    end = time.time() + seconds
    while time.time() < end:
        if "yes" in app(f"test -f files/{path} && echo yes", check=False):
            return
        time.sleep(2)
    fail(f"{path} never came")


def share(name, bottom=False):
    """Opens the share screen with the icon at the top, or the button at the end of the page, and takes the real picture out of the app."""
    for _ in range(6):
        swipe(up=bottom)
    tap("Share")
    find("Share picture")
    time.sleep(3)
    shot(f"14-share-{name}")
    app("rm -rf cache/share")
    tap("Share picture")
    time.sleep(6)
    shot(f"14-sent-{name}")
    sh("input keyevent BACK")
    time.sleep(2)
    file = app("ls cache/share").split()[0]
    with open(f"out/picture-{name}.png", "wb") as f:
        f.write(adb("exec-out", f"run-as {PKG} cat cache/share/{file}", binary=True))
    print("picture", name, file)


def launch():
    sh(f"am start -W -n {ACTIVITY}")


def files(path):
    return app(f"ls files/{path}", check=False).split()


def put(data, path):
    """Puts a made-up file into the app's own folder."""
    with open("out/put.json", "w") as f:
        json.dump(data, f)
    adb("push", "out/put.json", "/data/local/tmp/put.json")
    sh("chmod 644 /data/local/tmp/put.json")
    app(f"cat /data/local/tmp/put.json > files/{path}")


def wait_until(check, what, seconds=420):
    end = time.time() + seconds
    while time.time() < end:
        if check():
            return
        time.sleep(3)
    fail(what)


def restarted():
    """What the phone tells the app after a restart."""
    sh("input keyevent HOME")
    time.sleep(2)
    sh(f"am kill {PKG}")
    # 32: also when the app was stopped, which only this test does.
    print(sh(f"am broadcast -f 32 -a android.intent.action.BOOT_COMPLETED -n {PKG}/com.vst.whatchanged.BootReceiver"))


# The size of a normal phone. The emulator's own screen is tiny.
sh("wm size 1080x2340; wm density 440")
adb("root")
time.sleep(4)
adb("wait-for-device")

print("0. An update from the first public version keeps everything")
adb("install", "first-version/app/build/outputs/apk/debug/app-debug.apk")
sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
launch()
tap("Save a snapshot", 120)
wait_file("phone.json")
find("Home and system")
sh(f"am force-stop {PKG}")
now_file = files("snapshots")[0]
old = read(f"snapshots/{now_file}")
assert old["createdBy"] == "1.0-beta1"
here = old["probes"]["incremental"]["value"]
old["probes"]["incremental"]["value"] = "1111111"
old["probes"]["securityPatch"]["value"] = "2024-07-05"
put(old, "snapshots/1111111.json")
launch()
wait_file("result.json")
sh(f"am force-stop {PKG}")
print("files of the first version, in kB:", app("du -k files/snapshots/* files/*.json"))
saved = app("md5sum files/snapshots/* files/*.json")
adb("install", "-r", "app/build/outputs/apk/debug/app-debug.apk")
assert app("md5sum files/snapshots/* files/*.json") == saved, "the update changed files"
# The system is updated before the new version was opened even once. Its first work is the job after the restart.
r = read("result.json")
assert (r["from"]["incremental"], r["to"]["incremental"]) == ("1111111", here)
r["to"]["incremental"] = "2222222"
put(r, "result.json")
old["probes"]["incremental"]["value"] = "2222222"
put(old, "snapshots/2222222.json")
app(f"rm files/snapshots/{now_file} files/phone.json")
restarted()
wait_until(lambda: len([f for f in files("results") if f.endswith(".json")]) == 2, "the result of the first version is not in the history")
kept = {(k["report"]["from"]["incremental"], k["report"]["to"]["incremental"]) for k in (read(f"results/{f}") for f in files("results") if f.endswith(".json"))}
assert kept == {("1111111", "2222222"), ("2222222", here)}, kept
wait_until(lambda: read("result.json")["from"]["incremental"] == "2222222", "no new result")
assert len(files("snapshots")) == 3
launch()
find("Looks like")
shot("0-updated-from-the-first-version")
tap("More")
tap("Update history")
find("2 updates on this phone")
find("1111111 to 2222222")
assert any("on the phone now" in n[0] for n in nodes())
shot("0-history")
tap("1111111 to 2222222")
find("Older update")
find("This is how the phone was then")
shot("0-older")
texts = [n[0] for n in nodes()]
assert not [t for t in texts if "One square each" in t] and "Share" not in texts
x, y = scroll_to("Under the hood")
sh(f"input tap {x} {y}")
time.sleep(3)
find("Security patch")
shot("0-older-hood")
assert not [n for n in nodes() if n[0] in ("Not changed", "Kernel", "GPU driver")], "something from today"
for _ in range(2):
    sh("input keyevent BACK")
    time.sleep(1)
tap(f"2222222 to {here}")
find("Latest update")
shot("0-latest")
sh(f"pm clear {PKG}")

adb("install", "-r", "app/build/outputs/apk/debug/app-debug.apk")
assert "android.permission.INTERNET" not in sh(f"dumpsys package {PKG}"), "INTERNET permission found"
sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")

print("1. First snapshot")
launch()
find("Save a snapshot", 120)
shot("1-start")
tap("Save a snapshot")
time.sleep(14)
shot("2-scanning")
wait_file("phone.json")
find("Home and system")
shot("3-now")
# A message from the emulator itself can swallow a swipe, so this goes on until the end is there.
scroll_to("Ready for your next update")
shot("3-now-end")
for _ in range(3):
    swipe(up=False)
for i, section in enumerate(("Home and system", "Camera and media", "Network and calls", "Under the hood", "Other system apps")):
    open_section(section, f"3-{i}-{section}")
    if section == "Other system apps":
        swipe()
        tap("Show 1")
        shot("3-4-all")
    sh("input keyevent BACK")
    time.sleep(2)
share("now")
find("For the curious")
tap("HTML report")
time.sleep(6)
sh("input keyevent BACK")
time.sleep(1)
page = [f for f in app("ls cache/share").split() if f.endswith(".html")][0]
assert page.startswith("my-phone-"), page
html = adb("exec-out", f"run-as {PKG} cat cache/share/{page}", binary=True).decode()
with open("out/report-now.html", "w") as f:
    f.write(html)
assert PKG not in html and "{{" not in html and "hanged: " not in html and html.rstrip().endswith("</html>"), "report of the phone"
assert "One square each." in html and "com.android.settings" in html and "Allowed" not in html
print("report", page, len(html))
sh("input keyevent BACK")
find("Home and system")
print("1b. Search, one app and an empty history")
tap("More")
tap("Update history")
find("No updates yet")
shot("3-history-empty")
sh("input keyevent BACK")


def search_for(words):
    for _ in range(6):
        swipe(up=False)
    tap("Search")
    find("Search field")
    sh(f"input text {words}")
    time.sleep(2)


search_for("settings")
find("System apps")
shot("3-search")
sh("input keyevent ENTER")  # closes the keyboard
time.sleep(1)
tap("The Settings app")
find("About this app")
shot("3-app")
for _ in range(5):
    swipe()
find("Open app")
shot("3-app-end")
assert [n for n in nodes() if n[0] in ("Allowed", "Not allowed")], "no permissions"
sh("input keyevent BACK")
find("The Settings app")
shot("3-search-again")
tap("Clear")
sh("input text hotspot")
sh("input keyevent ENTER")
for _ in range(8):
    if any(n[0] == "Hidden texts" for n in nodes()):
        break
    swipe()
find("Found inside the apps")
shot("3-search-hidden")
for _ in range(2):
    swipe()
x, y = [(n[2], n[3]) for n in nodes() if re.fullmatch(r"\d+ texts.*", n[0])][0]
sh(f"input tap {x} {y}")
find("Found inside the app")
find("Texts")
shot("3-hidden-app")
sh("input keyevent BACK")
for _ in range(10):
    swipe(up=False)
tap("Clear")
sh("input text zzzz")
find("Nothing found.")
shot("3-search-nothing")
tap("Back")
find("Home and system")
x, y = scroll_to("Camera and media")
sh(f"input tap {x} {y}")
find("Version")
x, y = [(n[2], n[3]) for n in nodes() if 500 < n[3] < 2000 and n[0]][0]
sh(f"input tap {x} {y}")
find("About this app")
for _ in range(2):
    sh("input keyevent BACK")
    time.sleep(1)
name = app("ls files/snapshots").split()[0]
s = read(f"snapshots/{name}")
assert s["formatVersion"] == 3 and len(s["apps"]) > 100
system = [a for a in s["apps"] if a["system"] and a["installed"]]
opened = [a for a in system if "code" in a]
hashed = [a for a in system if "textHashes" in a]
print("system apps", len(system), "opened", len(opened), "texts", len(hashed), "flags", len(s["flags"]))
assert len(opened) > 0.95 * len(system) and len(hashed) > 0.9 * len(system)
assert len(s["texts"]["com.android.settings"]["strings"]) > 2000
for k in ("flags", "files", "opened", "textsRead", "default.home", "kernel", "gpuDriver", "securityPatch", "permissions"):
    assert s["probes"][k]["ok"], (k, s["probes"][k])
now = read("phone.json")
assert now["facts"]["systemApps"] == len(now["apps"]) == len(system)
assert {"Android", "Security patch", "Kernel", "GPU driver", "Build"} <= {d[0] for d in now["details"]}, now["details"]
print("details", now["details"])

print("2. The same phone, scanned twice, must show no changes at all")
sh(f"am force-stop {PKG}")
app(f"mv files/snapshots/{name} files/snapshots/old.json; rm files/phone.json")
launch()
wait_file("result.json")
r = read("result.json")
assert r["changes"] == [] and r["warnings"] == [], r["changes"]
find("None of the")
shot("4-nothing")

print("3. A made-up older system, found after a restart without opening the app")
p = s["probes"]
p["securityPatch"]["value"] = "2024-08-05"
p["build"]["value"] = "AE3A.240806.005"
p["incremental"]["value"] = "1234567"
p["kernelUname"]["value"] = p["kernel"]["value"] + " #1 SMP PREEMPT Tue Aug  6 10:00:00 UTC 2024"
by = {a["package"]: a for a in s["apps"]}
texts = s["texts"]["com.android.settings"]
texts["strings"] = [x for x in texts["strings"] if not x[0].startswith(("wifi_hotspot", "private_space"))]
by["com.android.settings"]["textHashes"] = ""
wanted = ("apps.messaging", ".dialer", "android.vending", "android.gms", "android.contacts", "google.android.calendar", "google.android.deskclock")
changed = [a for a in system if a["package"].endswith(wanted)]
assert len(changed) > 3
for a in changed:
    a["versionCode"] -= 1
    a["versionName"] = "1.2.3"
    a["code"] = "old"
for a in [a for a in system if "code" in a and a not in changed][:30]:
    a["code"] = "old"
changed[0]["enabledSetting"], changed[0]["enabled"] = 3, False
s["apps"] = [a for a in s["apps"] if a["package"] != "com.google.android.apps.photos"]
s["flags"] = dict(list(s["flags"].items())[20:])
# A list of apps inside Android: in the older system one app was not in it yet, and another one still was.
strings = s["texts"]["android"]["strings"]
lists = [x for x in strings if x[0].startswith("config_") and len(re.findall(r"[a-z]\w*(?:\.\w+)+", x[1])) >= 3 and " " not in x[1]]
print("lists of apps", [x[0] for x in lists])
made_up = not lists
if not made_up:
    parts = re.split(r"([:;,|])", lists[0][1])
    lists[0][1] = "".join(parts[2:] + [parts[1], "com.example.gone"])
    by["android"]["textHashes"] = ""
with open("out/old.json", "w") as f:
    json.dump(s, f)
sh("input keyevent HOME")
time.sleep(2)
adb("push", "out/old.json", "/data/local/tmp/old.json")
sh("chmod 644 /data/local/tmp/old.json")
app(f"cat /data/local/tmp/old.json > files/snapshots/old.json; rm files/result.json files/phone.json files/snapshots/{name}")
sh(f"am kill {PKG}")
print(sh(f"am broadcast -a android.intent.action.BOOT_COMPLETED -n {PKG}/com.vst.whatchanged.BootReceiver"))
wait_file("result.json")
time.sleep(4)
if "Your phone was updated" not in sh("dumpsys notification --noredact"):
    fail("no notification")
sh("cmd statusbar expand-notifications")
shot("5-notification")
tap("Your phone was updated")
find("Uninvited.")
shot("6-updated")
r = read("result.json")
for c in r["changes"][:60]:
    print(c["group"], "|", c["title"], "|", c.get("before"), "|", c.get("after"), "|", c["minor"])
titles = {c["title"] for c in r["changes"]}
assert "Security patch" in titles and "Kernel" in titles and any("switched on again" in t for t in titles)
tap("Uninvited.")
find("Surprises")
shot("7-surprises")
tap("Clues")
shot("7-surprises-clues")
if not made_up:
    change = [c for c in r["changes"] if c["list"]][0]
    assert sorted(x[2] for x in change["list"] if x[2] != "STILL") == ["NEW", "REMOVED"], change
    for _ in range(12):
        if any(n[0] == change["title"] for n in nodes()):
            break
        swipe()
    tap(change["title"])
    find("com.example.gone")
    shot("7-list-of-apps")
    sh("input keyevent BACK")
    find("Surprises")
sh("input keyevent BACK")
find("More")
for i, section in enumerate(("Home and system", "Camera and media", "Network and calls", "Under the hood", "Other system apps")):
    open_section(section, f"8-{i}-{section}")
    if section == "Under the hood":
        tap("Kernel")
        shot("8-3-kernel")
        tap("Security patch")
        shot("8-3-patch")
    if section == "Other system apps":
        swipe()
        shot("8-4-more")
    sh("input keyevent BACK")
    time.sleep(1)
    if i == 3:
        shot("8-back-where-it-was")

print("3b. Search after an update")
search_for("security")
find("Changed in the last update")
shot("8-search")
tap("Clear")
sh("input text calendar")
sh("input keyevent ENTER")
time.sleep(2)
x, y = [(n[2], n[3]) for n in nodes() if n[0] == "Calendar"][0]
sh(f"input tap {x} {y}")
find("About this app")
assert any(n[0] == "Changed in the last update" for n in nodes())
shot("8-app")
sh("input keyevent BACK")
tap("Back")
find("More")

print("4. Saving a file, and opening one")
for _ in range(4):
    swipe(up=False)
tap("More")
find("Version 1.")
shot("9-menu")
tap("Check for updates")
find("This app has no internet permission")
find("You have 1.")
shot("9-updates")
tap("Close")
tap("More")
tap("Your phone now")
find("Home and system")
shot("9-now-after-update")
sh("input keyevent BACK")
tap("More")
tap("Save as file")
find("Which snapshot?")
shot("10-which-snapshot")
before_files = app("ls -l files/snapshots")
for i, (choice, patch) in enumerate((("This phone now", None), ("Before the update", "2024-08-05"))):
    if i:
        tap("More")
        tap("Save as file")
    tap(choice)
    # The window has to be gone, or "Save" is found there again.
    time.sleep(6)
    tap("SAVE")
    find("Saved. Your own apps")
    shot(f"10-file-saved-{i}")
    tap("OK")
    newest = sh("ls -t /sdcard/Download/").split()[0]
    print("saved", newest)
    assert newest.startswith("vst-snapshot-") and ("AE3A-240806-005" in newest) == bool(patch), newest
    shared = read_saved(newest)
    assert (shared["probes"]["securityPatch"]["value"] == patch) == bool(patch)
    assert all(a["system"] and "permissionsOn" not in a for a in shared["apps"])
    assert PKG not in json.dumps(shared["apps"]) and "default.browser" not in shared["probes"]
assert app("ls -l files/snapshots") == before_files, "saving changed a snapshot"
# A file from a newer released version proves that there is one.
s["createdBy"] = "1.7"
with open("out/old.json", "w") as f:
    json.dump(s, f)
adb("push", "out/old.json", "/sdcard/Download/before.json")
tap("More")
tap("Open a snapshot file")
time.sleep(4)
shot("11-picker")
tap("before.json")
find("This file says", 120)
find("Open the page")
shot("12-newer-version")
tap("OK")
find("Compared with a file", 120)
shot("12-from-file")
tap("Settings: Private space")
tap("Uninvited")
find("Not compared")
shot("13-from-file-uninvited")

print("5. The picture and the report")
sh("input keyevent BACK")
time.sleep(1)
for _ in range(4):
    swipe(up=False)


share("file", bottom=True)
tap("Save to Gallery")
find("Saved to your gallery")
tap("OK")
assert "what-changed-" in sh("ls '/sdcard/Pictures/VST What Changed/'")
tap("HTML report")
time.sleep(6)
sh("input keyevent BACK")
time.sleep(1)
page = [f for f in app("ls cache/share").split() if f.endswith(".html")][0]
with open("out/report.html", "wb") as f:
    f.write(adb("exec-out", f"run-as {PKG} cat cache/share/{page}", binary=True))
html = open("out/report.html", encoding="utf-8").read()
# Nothing from the person's own apps. This app itself is the only one on the emulated phone.
assert PKG not in html and "{{" not in html and html.rstrip().endswith("</html>"), "report"
print("report", page, len(html))

print("6. A small Samsung update, made up, for the look of the picture")
sh(f"am force-stop {PKG}")
r = read("result.json")
pkgs = [a[0] for a in read("phone.json")["apps"]]
r["from"].update(model="samsung SM-S000X", incremental="S000XXXU1ZK4", android="17", skin="One UI 9.0", oneUi="9.0", patch="2026-11-05")
r["to"].update(model="samsung SM-S000X", android="17", skin="One UI 9.0", oneUi="9.0", patch="2026-12-05")


def change(group, title, before, after, score, pkg=None):
    label = "Came with the update" if pkg else None
    return dict(group=group, title=title, before=before, after=after, seen=[], label=label, score=score, personal=False, pkg=pkg, minor=False, names=[])


r["changes"] = [change("SYSTEM", "Security patch", "2026-11-05", "2026-12-05", 70)] + [
    change("APPS", t, a, b, 12, pkgs[i * 31 + 9]) for i, (t, a, b) in enumerate((
        ("Parental controls", "2.9.10.14", "2.9.12.0"), ("Smart View", "8.2.28.21", "8.2.28.23"),
        ("Filter Provider", "9.6.11", "9.6.13"), ("IMS Service", "6.0.261106.0", "6.0.261204.0")))
] + [change("SYSTEM", "Kernel", "6.6.127", "6.6.127", 10)]
r["missing"] = ["Modem", "GPU driver"]
with open("out/small.json", "w") as f:
    json.dump(r, f)
adb("push", "out/small.json", "/data/local/tmp/small.json")
sh("chmod 644 /data/local/tmp/small.json")
app("cat /data/local/tmp/small.json > files/result.json")
launch()
find("More")
swipe()
shot("15-missing")
share("small")
crashes = adb("logcat", "-d", "-b", "crash")
assert PKG not in crashes, crashes[-3000:]

print("7. A new version was planned")
gradle = open("app/build.gradle.kts").read()
planned = datetime.date.fromisoformat(re.search(r'nextVersionPlanned = "(.*)"', gradle)[1])


def day(date):
    sh("settings put global auto_time 0")
    sh(date.strftime("date %m%d1200%Y.00"))
    time.sleep(2)
    assert sh("date +%F").strip() == date.isoformat(), "the clock did not move"


def weekly():
    sh("input keyevent HOME")
    time.sleep(2)
    print(sh(f"cmd jobscheduler run -f {PKG} 2", check=False))
    time.sleep(12)
    # The same job also makes a new snapshot when the old one is from another day.
    today = sh("date +%F").strip()
    wait_until(lambda: read("phone.json")["facts"]["createdAt"].startswith(today), "the weekly work did not finish")
    return f"{PKG}|2|" in sh("cmd notification list")


real = datetime.date.fromisoformat(sh("date +%F").strip())
day(planned - datetime.timedelta(1))
assert not weekly(), "too early"
day(planned + datetime.timedelta(1))
if not weekly():
    fail("no notification about the planned version")
sh("cmd statusbar expand-notifications")
shot("17-planned")
adb("logcat", "-c")
tap("A new version was planned")
time.sleep(4)
shot("17-page")
started = adb("logcat", "-d", "-b", "all")
assert "vst007.github.io" in started, "the page was not opened"
assert not weekly(), "said twice"
# From the beginning, because the share screen is still open.
sh(f"am force-stop {PKG}")
launch()
find("More")
# Both lines: first the one after a system update, then the planned one, and only after 30 days.
scroll_to("A new system is a good moment to check for a newer version of this app.")
shot("17-line-after-update")
swipe()  # the cross can still be below the edge
tap("Dismiss")
time.sleep(2)
assert not [n for n in nodes() if "good moment" in n[0] or "was planned" in n[0]], "a line too much"
day(planned + datetime.timedelta(31))
sh("input keyevent HOME")
time.sleep(2)
launch()
scroll_to("A new version was planned for about now. Take a look.")
shot("17-line-planned")
swipe()  # the cross can still be below the edge
tap("Dismiss")
time.sleep(2)
assert not [n for n in nodes() if "was planned" in n[0]], "the line stayed"
day(real)
crashes = adb("logcat", "-d", "-b", "crash")
assert PKG not in crashes, crashes[-3000:]

print("8. The release version, next to the test version")
sh(f"am force-stop {PKG}")
PKG = "com.vst.whatchanged"
adb("install", "app/build/outputs/apk/release/app-release.apk")
about = sh(f"dumpsys package {PKG}")
assert "android.permission.INTERNET" not in about and "DEBUGGABLE" not in about, "not a release build"
sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
sh(f"am start -W -n {PKG}/.MainActivity")
tap("Save a snapshot", 120)
find("Home and system", 420)
shot("16-release")
tap("Share")
find("Share picture")
tap("Share picture")
time.sleep(6)
shot("16-release-sent")
crashes = adb("logcat", "-d", "-b", "crash")
assert PKG not in crashes, crashes[-3000:]
print("All good")
