"""Prints small versions of the screenshots into the build log, for whoever can't download files."""
import base64, glob, io
from PIL import Image

for f in sorted(glob.glob("out/*.png")):
    try:
        image = Image.open(f).convert("RGB")
    except OSError as e:
        # A screenshot can break off on its way out of the emulator. That says nothing about the app.
        print("not readable:", f, e)
        continue
    image.thumbnail((1280, 720) if "picture-" in f else (480, 1100))
    data = io.BytesIO()
    image.save(data, "WEBP", quality=70)
    print("PICTURE", f[4:-4], base64.b64encode(data.getvalue()).decode())

# The report as one packed line, without its big font.
if glob.glob("out/report.html"):
    import re, zlib
    page = re.sub(r"base64,[A-Za-z0-9+/=]+", "base64,", open("out/report.html", encoding="utf-8").read())
    print("REPORT", base64.b64encode(zlib.compress(page.encode(), 9)).decode())
