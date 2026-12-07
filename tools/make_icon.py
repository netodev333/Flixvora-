"""Generates the Flixvora launcher icon: aurora-lit film frame with an emerald play mark."""
from PIL import Image, ImageDraw, ImageFilter, ImageOps
import os

S = 3072
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
EMERALD = (56, 224, 123)
MINT = (38, 214, 197)


def radial(size, center, radius, peak=255):
    """White blob at `center` fading to black, as an L-mode mask."""
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    cx, cy = center
    r = radius
    steps = 64
    for i in range(steps, 0, -1):
        t = i / steps
        a = int(peak * (1 - t) ** 2)
        rr = r * t
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=a)
    return mask.filter(ImageFilter.GaussianBlur(size * 0.03))


def gradient(size, c1, c2, diagonal=True):
    img = Image.new("RGBA", (size, size))
    d = ImageDraw.Draw(img)
    n = size
    for i in range(n):
        t = i / (n - 1)
        col = tuple(int(c1[k] + (c2[k] - c1[k]) * t) for k in range(3))
        if diagonal:
            d.line([(i, 0), (i, n)], fill=col + (255,))
        else:
            d.line([(0, i), (n, i)], fill=col + (255,))
    return img


def rounded_polygon(size, points, radius):
    """Polygon with uniformly rounded corners: blur the mask, then re-threshold."""
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).polygon(points, fill=255)
    if radius <= 0:
        return mask
    return mask.filter(ImageFilter.GaussianBlur(radius)).point(lambda v: 255 if v > 120 else 0)


def mark(size, color_fill=True, pad_ratio=0.0):
    """Film frame + sprocket notches + play triangle, drawn into a transparent square."""
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    inset = size * (0.16 + pad_ratio)
    frame = [inset, inset, size - inset, size - inset]
    radius = size * 0.15
    stroke = max(2, int(size * 0.034))

    # soft emerald halo behind the mark
    halo = rounded_polygon(size, [(size * 0.5, size * 0.3), (size * 0.5, size * 0.7), (size * 0.74, size * 0.5)], size * 0.06)
    halo_img = Image.new("RGBA", (size, size), EMERALD + (0,))
    halo_img.putalpha(halo.point(lambda v: int(v * 0.34)))
    layer = Image.alpha_composite(layer, halo_img.filter(ImageFilter.GaussianBlur(size * 0.035)))

    d = ImageDraw.Draw(layer)
    # dark rim first, so the white frame keeps a hard edge over the glow
    d.rounded_rectangle([frame[0] - stroke * 0.5, frame[1] - stroke * 0.5,
                         frame[2] + stroke * 0.5, frame[3] + stroke * 0.5],
                        radius=radius + stroke * 0.5, outline=(2, 12, 8, 210), width=max(2, int(stroke * 0.55)))
    d.rounded_rectangle(frame, radius=radius, outline=(126, 244, 198, 255), width=stroke)

    # three sprocket notches down the left rail, one pair on the right: a film strip
    hole_w, hole_h = size * 0.030, size * 0.052
    x_left = inset + stroke * 2.2
    x_right = size - inset - stroke * 2.2 - hole_w
    ys = [0.34, 0.5, 0.66]
    for y in ys:
        cy = size * y
        d.rounded_rectangle([x_left, cy - hole_h / 2, x_left + hole_w, cy + hole_h / 2],
                            radius=hole_h * 0.4, fill=(236, 255, 245, 105))
        d.rounded_rectangle([x_right, cy - hole_h / 2, x_right + hole_w, cy + hole_h / 2],
                            radius=hole_h * 0.4, fill=(236, 255, 245, 105))

    tri = [(0.43, 0.34), (0.43, 0.66), (0.70, 0.50)]
    pts = [(size * x, size * y) for x, y in tri]
    tri_mask = rounded_polygon(size, pts, size * 0.012)
    fill = gradient(size, (43, 233, 127), (23, 224, 206))
    tri_img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    tri_img.paste(fill, (0, 0), tri_mask)
    layer = Image.alpha_composite(layer, tri_img)
    return layer


def background(size):
    bg = Image.new("RGBA", (size, size), (4, 9, 8, 255))
    glow_a = radial(size, (size * 0.78, size * 0.82), size * 0.62, peak=210)
    glow_b = radial(size, (size * 0.2, size * 0.16), size * 0.5, peak=120)
    emerald_layer = Image.new("RGBA", (size, size), EMERALD + (0,))
    emerald_layer.putalpha(glow_a.point(lambda v: int(v * 0.42)))
    mint_layer = Image.new("RGBA", (size, size), MINT + (0,))
    mint_layer.putalpha(glow_b.point(lambda v: int(v * 0.20)))
    bg = Image.alpha_composite(bg, mint_layer)
    bg = Image.alpha_composite(bg, emerald_layer)
    return bg


def rounded_mask(size, radius_ratio=0.225):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size - 1, size - 1], radius=size * radius_ratio, fill=255)
    return mask


def circle_mask(size):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size - 1, size - 1], fill=255)
    return mask


def ribbon(size):
    """Thin aurora arc sweeping behind the frame; gives the mark motion and identity."""
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.ellipse([-size * 0.35, size * 0.42, size * 1.30, size * 1.55],
              outline=EMERALD + (150,), width=int(size * 0.022))
    d.ellipse([-size * 0.28, size * 0.49, size * 1.23, size * 1.48],
              outline=MINT + (110,), width=int(size * 0.010))
    layer = layer.filter(ImageFilter.GaussianBlur(size * 0.006))
    tint = gradient(size, EMERALD, MINT)
    tint.putalpha(layer.getchannel("A"))
    return tint


def build():
    full = Image.alpha_composite(background(S), ribbon(S))
    full = Image.alpha_composite(full, mark(S))
    # Legacy icons are full-bleed and opaque: transparent corners let the launcher's white
    # backdrop show through as a white ring around the mark.
    legacy = full.copy()
    legacy_round = full.copy()

    # Adaptive foregrounds are cropped to the middle 72dp of a 108dp canvas, so the white frame
    # has to sit well inside that crop. At the old 0.03 pad the frame edge landed on the crop
    # line and the launcher sliced it into a white border.
    fg = mark(S, pad_ratio=0.085)

    def render(image, px):
        small = image.resize((px, px), Image.LANCZOS)
        # A light unsharp pass keeps the frame edge and the play mark crisp at launcher sizes.
        rgb = small.convert("RGB").filter(ImageFilter.UnsharpMask(radius=0.7, percent=55, threshold=1))
        out = rgb.convert("RGBA")
        out.putalpha(small.getchannel("A"))
        return out

    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for dpi, px in densities.items():
        folder = os.path.join(OUT, f"mipmap-{dpi}")
        os.makedirs(folder, exist_ok=True)
        render(legacy, px).save(os.path.join(folder, "ic_launcher.png"))
        render(legacy_round, px).save(os.path.join(folder, "ic_launcher_round.png"))
        fg_px = int(px * 108 / 48)
        render(fg, fg_px).save(os.path.join(folder, "ic_launcher_fg.png"))
        # A bitmap background is opaque on every device; the vector gradient needed aapt
        # support that some OEM builds skip, which left a white backdrop behind the mark.
        render(background(S), fg_px).save(os.path.join(folder, "ic_launcher_background.png"))

    nodpi = os.path.join(OUT, "drawable-nodpi")
    os.makedirs(nodpi, exist_ok=True)
    render(fg, 512).save(os.path.join(nodpi, "ic_launcher_fg.png"))
    render(background(S), 512).save(os.path.join(nodpi, "ic_launcher_background.png"))
    render(full, 512).save(os.path.join(os.path.dirname(__file__), "..", "..", "demo", "chk-icon.png"))
    print("icon written")


if __name__ == "__main__":
    build()
