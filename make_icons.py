import re, cairosvg, io
from PIL import Image, ImageDraw
svg = open("icon.svg").read()  # run from repo root
bg_re = r'<rect width="512" height="512"[^>]*/>\s*<circle cx="256" cy="270" r="215"[^>]*/>'
bg = re.search(bg_re, svg).group(0)
art = re.sub(bg_re, "", svg.split(">", 1)[1].rsplit("</svg>", 1)[0], count=1)
head = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">'
fg = head + '<g transform="translate(81.92 87.92) scale(0.68)">' + art + "</g></svg>"
bgs = head + bg + "</svg>"
def render(s, px):
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=s.encode(), output_width=px, output_height=px))).convert("RGBA")
for d, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
    out = f"app/src/main/res/mipmap-{d}"
    import os; os.makedirs(out, exist_ok=True)
    a = px * 108 // 48
    render(fg, a).save(f"{out}/ic_launcher_foreground.png")
    render(bgs, a).save(f"{out}/ic_launcher_background.png")
    ic = render(svg, px); m = Image.new("L", (px, px), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, px - 1, px - 1], px * 0.22, fill=255)
    o = Image.new("RGBA", (px, px), (0, 0, 0, 0)); o.paste(ic, (0, 0), m); o.save(f"{out}/ic_launcher.png")
print("icons ok")
