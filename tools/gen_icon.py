"""
Pocket PDF icon: one geometry source -> SVG master + Android adaptive-icon layers.

Generates:
  - design/pocketpdf-icon.svg           (1024x1024 rounded tile icon)
  - design/pocketpdf-icon-fullbleed.svg (512x512 square full-bleed icon)
  - app/src/main/res/drawable/ic_launcher_background.xml
  - app/src/main/res/drawable/ic_launcher_foreground.xml
  - app/src/main/res/drawable/ic_launcher_monochrome.xml
  - app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml

All geometry is built from standard SVG/VectorDrawable path commands (M/L/C/Q/A/Z,
evenOdd fills, explicit dashes and clipped stripes) so it renders identically in
both SVG viewers and Android's VectorDrawable subset without <clipPath> or dashes.
"""
import math
import os
import sys

INK = "#181615"
CREAM = "#EFE6D5"
DOT = "#D8CFC0"
PAPER = "#FFFDF8"
GREEN = "#74B092"
GREEN_STRIPE = "#689D83"
CORAL = "#E85D4A"
CORAL_HI = "#F4ADA1"
GOLD = "#F2C14E"
BLUE = "#4F74B8"
BLUE_DARK = "#3A5A98"
STITCH = "#F1F2F3"


def fmt(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return s if s else "0"


def fmt_pt(x, y):
    return f"{fmt(x)},{fmt(y)}"


def pt_fn(scale=1.0, dx=0.0, dy=0.0):
    def t(x, y):
        return (x * scale + dx, y * scale + dy)
    return t


def poly_d(pts, t, close=True):
    d = "M" + " L".join(fmt_pt(*t(px, py)) for px, py in pts)
    return d + (" Z" if close else "")


def round_rect_d(x, y, w, h, r, t):
    r = min(r, w / 2.0, h / 2.0)
    k = 0.5522847498 * r
    x0, y0 = x, y
    x1, y1 = x + w, y + h
    cmds = [
        f"M{fmt_pt(*t(x0 + r, y0))}",
        f"L{fmt_pt(*t(x1 - r, y0))}",
        f"C{fmt_pt(*t(x1 - r + k, y0))} {fmt_pt(*t(x1, y0 + r - k))} {fmt_pt(*t(x1, y0 + r))}",
        f"L{fmt_pt(*t(x1, y1 - r))}",
        f"C{fmt_pt(*t(x1, y1 - r + k))} {fmt_pt(*t(x1 - r + k, y1))} {fmt_pt(*t(x1 - r, y1))}",
        f"L{fmt_pt(*t(x0 + r, y1))}",
        f"C{fmt_pt(*t(x0 + r - k, y1))} {fmt_pt(*t(x0, y1 - r + k))} {fmt_pt(*t(x0, y1 - r))}",
        f"L{fmt_pt(*t(x0, y0 + r))}",
        f"C{fmt_pt(*t(x0, y0 + r - k))} {fmt_pt(*t(x0 + r - k, y0))} {fmt_pt(*t(x0 + r, y0))}",
        "Z",
    ]
    return " ".join(cmds)


def circle_d(cx, cy, r, t):
    x0, y0 = t(cx - r, cy)
    x1, y1 = t(cx + r, cy)
    rs = fmt(abs(t(cx + r, cy)[0] - t(cx, cy)[0]))
    return f"M{fmt(x0)},{fmt(y0)} A{rs},{rs} 0 1 0 {fmt(x1)},{fmt(y1)} A{rs},{rs} 0 1 0 {fmt(x0)},{fmt(y0)} Z"


# ---- Polygon clipping (Sutherland-Hodgman) for diagonal stripes on green card ----
def clip_poly_to_convex(subject, clip):
    def inside(p, a, b):
        return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0]) >= 0

    def intersect(p1, p2, a, b):
        dc = (a[0] - b[0], a[1] - b[1])
        dp = (p1[0] - p2[0], p1[1] - p2[1])
        n1 = a[0] * b[1] - a[1] * b[0]
        n2 = p1[0] * p2[1] - p1[1] * p2[0]
        denom = dc[0] * dp[1] - dc[1] * dp[0]
        if abs(denom) < 1e-9:
            return p2
        return ((n1 * dp[0] - n2 * dc[0]) / denom, (n1 * dp[1] - n2 * dc[1]) / denom)

    out = list(subject)
    for i in range(len(clip)):
        a = clip[i]
        b = clip[(i + 1) % len(clip)]
        inp = out
        out = []
        if not inp:
            break
        s = inp[-1]
        for e in inp:
            if inside(e, a, b):
                if not inside(s, a, b):
                    out.append(intersect(s, e, a, b))
                out.append(e)
            elif inside(s, a, b):
                out.append(intersect(s, e, a, b))
            s = e
    return out


# ---- Canonical 512x512 geometry ----------------------------------------------------
# Tilted green card behind the main page (clockwise vertex order for clipping)
GREEN_CARD = [(79.0, 102.0), (144.0, 93.0), (168.0, 278.0), (103.0, 287.0)]

def green_stripes():
    # Diagonal stripes parallel to slope dy/dx = -1.25 (vector (1, -1.25))
    ux, uy = 1.0, -1.25
    norm = math.hypot(ux, uy)
    ux, uy = ux / norm, uy / norm
    nx, ny = -uy, ux  # perpendicular unit vector
    cx, cy = 115.0, 185.0
    half_w = 2.1
    paths = []
    for offset in range(-120, 140, 16):
        px = cx + nx * offset
        py = cy + ny * offset
        dx, dy = ux * 200.0, uy * 200.0
        wx, wy = nx * half_w, ny * half_w
        strip = [
            (px - dx - wx, py - dy - wy),
            (px + dx - wx, py + dy - wy),
            (px + dx + wx, py + dy + wy),
            (px - dx + wx, py - dy + wy),
        ]
        clipped = clip_poly_to_convex(strip, GREEN_CARD)
        if len(clipped) >= 3:
            paths.append(clipped)
    return paths

# Main white page & folded corner
PAGE = [(122, 60), (326, 60), (393, 127), (393, 278), (122, 278)]
FOLD = [(326, 60), (393, 127), (326, 127)]

# Coral "P" on page (smooth outer bowl + inner counter hole)
def p_letter_d(t, dx=0.0, dy=0.0):
    def p(x, y):
        return fmt_pt(*t(x + dx, y + dy))
    outer = " ".join([
        f"M{p(159, 101)}",
        f"L{p(222, 101)}",
        f"C{p(258, 101)} {p(277, 118)} {p(277, 144)}",
        f"C{p(277, 170)} {p(258, 187)} {p(222, 187)}",
        f"L{p(196, 187)}",
        f"L{p(196, 248)}",
        f"L{p(159, 248)}",
        "Z",
    ])
    hole = " ".join([
        f"M{p(211, 135)}",
        f"L{p(232, 135)}",
        f"C{p(246, 135)} {p(251, 141)} {p(251, 150)}",
        f"C{p(251, 159)} {p(246, 165)} {p(232, 165)}",
        f"L{p(211, 165)}",
        "Z",
    ])
    return outer + " " + hole

# Sparkle 4-point star + dot
def sparkle_d(t):
    cx, cy, r, k = 441.5, 95.5, 23.0, 2.8
    pts = [
        f"M{fmt_pt(*t(cx, cy - r))}",
        f"Q{fmt_pt(*t(cx + k, cy - k))} {fmt_pt(*t(cx + r, cy))}",
        f"Q{fmt_pt(*t(cx + k, cy + k))} {fmt_pt(*t(cx, cy + r))}",
        f"Q{fmt_pt(*t(cx - k, cy + k))} {fmt_pt(*t(cx - r, cy))}",
        f"Q{fmt_pt(*t(cx - k, cy - k))} {fmt_pt(*t(cx, cy - r))}",
        "Z",
    ]
    return " ".join(pts)

# Pocket & cuff
POCKET = [(82, 278), (429, 278), (429, 384), (368, 445), (143, 445), (82, 384)]
POCKET_CUFF = [(82, 278), (429, 278), (429, 312), (82, 312)]
POCKET_BODY = [(82, 312), (429, 312), (429, 384), (368, 445), (143, 445), (82, 384)]

# Dashed stitches along inner pocket edge (explicit rectangles/polygons so VectorDrawable supports them)
def stitch_segments():
    segs = []
    # Vertical left & right dashes
    for y0 in (326, 350):
        segs.append([(100, y0), (104, y0), (104, y0 + 16), (100, y0 + 16)])
        segs.append([(407, y0), (411, y0), (411, y0 + 16), (407, y0 + 16)])
    # Left & right 45-degree chamfer dashes
    def diag_dash(x, y, sx, length=14, half_t=2.0):
        # direction (sx, 1)/sqrt(2), normal (-1, sx)/sqrt(2)
        d = length / math.sqrt(2)
        nx, ny = -1.0 * half_t / math.sqrt(2), sx * half_t / math.sqrt(2)
        return [
            (x - nx, y - ny),
            (x + sx * d - nx, y + d - ny),
            (x + sx * d + nx, y + d + ny),
            (x + nx, y + ny),
        ]
    for k in range(3):
        segs.append(diag_dash(101 + k * 17, 376 + k * 17, 1.0))
        segs.append(diag_dash(410 - k * 17, 376 + k * 17, -1.0))
    # Bottom horizontal dashes
    for x0 in range(150, 350, 24):
        segs.append([(x0, 423.5), (x0 + 15, 423.5), (x0 + 15, 427.5), (x0, 427.5)])
    return segs

# Badge P D F letters (bold geometric shapes matching y=358..393)
def badge_pdf_d(t):
    def p(x, y):
        return fmt_pt(*t(x, y))
    # P: x=192..223, y=358..393
    p_outer = " ".join([
        f"M{p(192, 358)} L{p(211, 358)}",
        f"C{p(219, 358)} {p(223, 362)} {p(223, 369)}",
        f"C{p(223, 376)} {p(219, 380)} {p(211, 380)}",
        f"L{p(202, 380)} L{p(202, 393)} L{p(192, 393)} Z",
    ])
    p_hole = f"M{p(202, 365)} L{p(210, 365)} C{p(213, 365)} {p(214, 366.5)} {p(214, 369)} C{p(214, 371.5)} {p(213, 373)} {p(210, 373)} L{p(202, 373)} Z"
    # D: x=240..273, y=358..393
    d_outer = " ".join([
        f"M{p(240, 358)} L{p(256, 358)}",
        f"C{p(267, 358)} {p(273, 364)} {p(273, 375.5)}",
        f"C{p(273, 387)} {p(267, 393)} {p(256, 393)}",
        f"L{p(240, 393)} Z",
    ])
    d_hole = " ".join([
        f"M{p(250, 366)} L{p(255, 366)}",
        f"C{p(261, 366)} {p(263, 369)} {p(263, 375.5)}",
        f"C{p(263, 382)} {p(261, 385)} {p(255, 385)}",
        f"L{p(250, 385)} Z",
    ])
    # F: x=290..319, y=358..393
    f_outer = (
        f"M{p(290, 358)} L{p(319, 358)} L{p(319, 366)} L{p(300, 366)} "
        f"L{p(300, 372)} L{p(315, 372)} L{p(315, 380)} L{p(300, 380)} "
        f"L{p(300, 393)} L{p(290, 393)} Z"
    )
    return " ".join([p_outer, p_hole, d_outer, d_hole, f_outer])


def dot_centers(rounded=False):
    pts = []
    for y in range(36, 496, 24):
        for x in range(36, 496, 24):
            if rounded:
                # Keep dots strictly inside the inner rounded rect (16..496, rx=96)
                cx0, cy0 = max(112, min(400, x)), max(112, min(400, y))
                if math.hypot(x - cx0, y - cy0) > 90:
                    continue
            pts.append((x, y))
    return pts


# ---- SVG Builders ------------------------------------------------------------------
def build_svg(rounded=True, px=1024):
    t = pt_fn(1.0, 0.0, 0.0)
    dots_d = " ".join(circle_d(x, y, 2.2, t) for x, y in dot_centers(rounded=rounded))
    stripes_d = " ".join(poly_d(s, t) for s in green_stripes())
    stitches_d = " ".join(poly_d(s, t) for s in stitch_segments())

    bg_block = (
        f'  <path d="{round_rect_d(8, 8, 496, 496, 96, t)}" fill="{CREAM}" stroke="{INK}" stroke-width="16"/>\n'
        if rounded else
        f'  <rect width="512" height="512" fill="{CREAM}"/>\n'
    )

    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="{px}" height="{px}" viewBox="0 0 512 512" role="img" aria-label="Pocket PDF">
  <title>Pocket PDF</title>
{bg_block}  <path d="{dots_d}" fill="{DOT}"/>
  <g stroke-linejoin="miter" stroke-miterlimit="8">
    <!-- tilted green card behind main page -->
    <path d="{poly_d(GREEN_CARD, t)}" fill="{GREEN}"/>
    <path d="{stripes_d}" fill="{GREEN_STRIPE}"/>
    <path d="{poly_d(GREEN_CARD, t)}" fill="none" stroke="{INK}" stroke-width="11"/>
    <!-- main page shadow & sheet -->
    <path d="{poly_d([(x + 12, y + 10) for x, y in PAGE], t)}" fill="{INK}" stroke="{INK}" stroke-width="12"/>
    <path d="{poly_d(PAGE, t)}" fill="{PAPER}" stroke="{INK}" stroke-width="12"/>
    <path d="{poly_d(FOLD, t)}" fill="{GOLD}" stroke="{INK}" stroke-width="11"/>
    <!-- coral P with shadow & highlight -->
    <path d="{p_letter_d(t, 10, 10)}" fill="{INK}" stroke="{INK}" stroke-width="10" fill-rule="evenodd"/>
    <path d="{p_letter_d(t)}" fill="{CORAL}" stroke="{INK}" stroke-width="10" fill-rule="evenodd"/>
    <path d="{round_rect_d(168.5, 114, 4.2, 121, 2.1, t)}" fill="{CORAL_HI}"/>
    <!-- horizontal text bars -->
    <path d="{round_rect_d(290, 168, 73, 13, 6.5, t)}" fill="{INK}"/>
    <path d="{round_rect_d(301, 198, 49, 13, 4.5, t)}" fill="{BLUE}" stroke="{INK}" stroke-width="4.5"/>
    <path d="{round_rect_d(304, 228, 55, 13, 6.5, t)}" fill="{INK}"/>
    <!-- sparkle star & dot -->
    <path d="{sparkle_d(t)}" fill="{CORAL}" stroke="{INK}" stroke-width="5.5" stroke-linejoin="round"/>
    <path d="{circle_d(455.5, 139.5, 7.5, t)}" fill="{INK}"/>
    <!-- pocket shadow, cuff, body, outline -->
    <path d="{poly_d([(x + 10, y + 10) for x, y in POCKET], t)}" fill="{INK}" stroke="{INK}" stroke-width="14"/>
    <path d="{poly_d(POCKET_CUFF, t)}" fill="{BLUE_DARK}"/>
    <path d="{poly_d(POCKET_BODY, t)}" fill="{BLUE}"/>
    <path d="M82,312 L429,312" stroke="{INK}" stroke-width="8"/>
    <path d="{poly_d(POCKET, t)}" fill="none" stroke="{INK}" stroke-width="14"/>
    <!-- pocket rivets & stitches -->
    <path d="{circle_d(109.5, 297.5, 5.5, t)}" fill="{GOLD}" stroke="{INK}" stroke-width="4.5"/>
    <path d="{circle_d(401.5, 297.5, 5.5, t)}" fill="{GOLD}" stroke="{INK}" stroke-width="4.5"/>
    <path d="{stitches_d}" fill="{STITCH}"/>
    <!-- PDF badge shadow, body & wordmark -->
    <path d="{round_rect_d(175, 351, 181, 65, 11, t)}" fill="{INK}"/>
    <path d="{round_rect_d(165, 343, 181, 65, 11, t)}" fill="{GOLD}" stroke="{INK}" stroke-width="8"/>
    <path d="{badge_pdf_d(t)}" fill="{INK}" fill-rule="evenodd"/>
  </g>
</svg>
'''


# ---- Android VectorDrawable Builders -----------------------------------------------
VD_HDR = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
'''


def vd_path(d, fill=None, stroke=None, sw=None, evenodd=False, join="miter"):
    a = ["    <path"]
    if fill:
        a.append(f'        android:fillColor="{fill}"')
    if stroke:
        a.append(f'        android:strokeColor="{stroke}"')
        a.append(f'        android:strokeWidth="{fmt(sw)}"')
        a.append(f'        android:strokeLineJoin="{join}"')
        if join == "miter":
            a.append('        android:strokeMiterLimit="8"')
    if evenodd:
        a.append('        android:fillType="evenOdd"')
    a.append(f'        android:pathData="{d}" />')
    return "\n".join(a) + "\n"


def build_background():
    s = 108.0 / 512.0
    t = pt_fn(s, 0.0, 0.0)
    dots_d = " ".join(circle_d(x, y, 2.2, t) for x, y in dot_centers(rounded=False))
    out = VD_HDR
    out += vd_path("M0,0 H108 V108 H0 Z", fill=CREAM)
    out += vd_path(dots_d, fill=DOT)
    return out + "</vector>\n"


def build_foreground():
    # Scale into the 66dp Android adaptive icon safe zone (centered at 54,54)
    art_scale = 0.64
    s = (108.0 / 512.0) * art_scale
    dx = 54.0 - 260.0 * s
    dy = 54.0 - 255.0 * s
    t = pt_fn(s, dx, dy)

    stripes_d = " ".join(poly_d(st, t) for st in green_stripes())
    stitches_d = " ".join(poly_d(st, t) for st in stitch_segments())

    out = VD_HDR
    out += "    <!-- tilted green card -->\n"
    out += vd_path(poly_d(GREEN_CARD, t), fill=GREEN)
    out += vd_path(stripes_d, fill=GREEN_STRIPE)
    out += vd_path(poly_d(GREEN_CARD, t), stroke=INK, sw=11 * s)
    out += "    <!-- main page -->\n"
    out += vd_path(poly_d([(x + 12, y + 10) for x, y in PAGE], t), fill=INK, stroke=INK, sw=12 * s)
    out += vd_path(poly_d(PAGE, t), fill=PAPER, stroke=INK, sw=12 * s)
    out += vd_path(poly_d(FOLD, t), fill=GOLD, stroke=INK, sw=11 * s)
    out += "    <!-- coral P & bars -->\n"
    out += vd_path(p_letter_d(t, 10, 10), fill=INK, stroke=INK, sw=10 * s, evenodd=True)
    out += vd_path(p_letter_d(t), fill=CORAL, stroke=INK, sw=10 * s, evenodd=True)
    out += vd_path(round_rect_d(168.5, 114, 4.2, 121, 2.1, t), fill=CORAL_HI)
    out += vd_path(round_rect_d(290, 168, 73, 13, 6.5, t), fill=INK)
    out += vd_path(round_rect_d(301, 198, 49, 13, 4.5, t), fill=BLUE, stroke=INK, sw=4.5 * s)
    out += vd_path(round_rect_d(304, 228, 55, 13, 6.5, t), fill=INK)
    out += "    <!-- sparkle & dot -->\n"
    out += vd_path(sparkle_d(t), fill=CORAL, stroke=INK, sw=5.5 * s, join="round")
    out += vd_path(circle_d(455.5, 139.5, 7.5, t), fill=INK)
    out += "    <!-- pocket & badge -->\n"
    out += vd_path(poly_d([(x + 10, y + 10) for x, y in POCKET], t), fill=INK, stroke=INK, sw=14 * s)
    out += vd_path(poly_d(POCKET_CUFF, t), fill=BLUE_DARK)
    out += vd_path(poly_d(POCKET_BODY, t), fill=BLUE)
    out += vd_path(f"M{fmt_pt(*t(82, 312))} L{fmt_pt(*t(429, 312))}", stroke=INK, sw=8 * s)
    out += vd_path(poly_d(POCKET, t), stroke=INK, sw=14 * s)
    out += vd_path(circle_d(109.5, 297.5, 5.5, t), fill=GOLD, stroke=INK, sw=4.5 * s)
    out += vd_path(circle_d(401.5, 297.5, 5.5, t), fill=GOLD, stroke=INK, sw=4.5 * s)
    out += vd_path(stitches_d, fill=STITCH)
    out += vd_path(round_rect_d(175, 351, 181, 65, 11, t), fill=INK)
    out += vd_path(round_rect_d(165, 343, 181, 65, 11, t), fill=GOLD, stroke=INK, sw=8 * s)
    out += vd_path(badge_pdf_d(t), fill=INK, evenodd=True)
    return out + "</vector>\n"


def build_monochrome():
    """Single-colour silhouette for Android 13+ themed icons (system tints by alpha only)."""
    art_scale = 0.64
    s = (108.0 / 512.0) * art_scale
    dx = 54.0 - 260.0 * s
    dy = 54.0 - 255.0 * s
    t = pt_fn(s, dx, dy)

    page_vis = [(122, 60), (326, 60), (393, 127), (393, 270), (122, 270)]
    fold_cut = [(332, 72), (381, 121), (332, 121)]
    page_d = " ".join([
        poly_d(page_vis, t),
        poly_d(fold_cut, t),
        p_letter_d(t),
        round_rect_d(290, 168, 73, 13, 6.5, t),
        round_rect_d(301, 198, 49, 13, 4.5, t),
        round_rect_d(304, 228, 55, 13, 6.5, t),
    ])
    cuff_d = " ".join([
        poly_d([(82, 278), (429, 278), (429, 307), (82, 307)], t),
        circle_d(109.5, 294.5, 5.5, t),
        circle_d(401.5, 294.5, 5.5, t),
    ])
    body_d = " ".join([
        poly_d([(82, 316), (429, 316), (429, 384), (368, 445), (143, 445), (82, 384)], t),
        " ".join(poly_d(st, t) for st in stitch_segments()),
        round_rect_d(165, 343, 181, 65, 11, t),
    ])
    out = VD_HDR
    out += vd_path(poly_d([(79, 102), (115, 97), (115, 270), (103, 270)], t), fill="#FFFFFF")
    out += vd_path(page_d, fill="#FFFFFF", evenodd=True)
    out += vd_path(sparkle_d(t) + " " + circle_d(455.5, 139.5, 7.5, t), fill="#FFFFFF")
    out += vd_path(cuff_d, fill="#FFFFFF", evenodd=True)
    out += vd_path(body_d, fill="#FFFFFF", evenodd=True)
    out += vd_path(badge_pdf_d(t), fill="#FFFFFF", evenodd=True)
    return out + "</vector>\n"


ADAPTIVE = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''

if __name__ == "__main__":
    proj = sys.argv[1] if len(sys.argv) > 1 else os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    res = os.path.join(proj, "app/src/main/res")
    files = {
        os.path.join(res, "drawable/ic_launcher_foreground.xml"): build_foreground(),
        os.path.join(res, "drawable/ic_launcher_background.xml"): build_background(),
        os.path.join(res, "drawable/ic_launcher_monochrome.xml"): build_monochrome(),
        os.path.join(res, "mipmap-anydpi-v26/ic_launcher.xml"): ADAPTIVE,
        os.path.join(proj, "design/pocketpdf-icon.svg"): build_svg(rounded=True, px=1024),
        os.path.join(proj, "design/pocketpdf-icon-fullbleed.svg"): build_svg(rounded=False, px=512),
    }
    for p, c in files.items():
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w") as f:
            f.write(c)
        print("wrote", os.path.relpath(p, proj))
