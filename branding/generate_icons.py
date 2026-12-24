"""Genera cat2-icon-*.png y cat2.ico a partir de la misma geometría que cat2-logo.svg."""
from pathlib import Path
from PIL import Image, ImageDraw

HERE = Path(__file__).parent
N = 1024                      # lienzo de trabajo
SS = 2                        # supermuestreo para bordes suaves
S = N * SS / 96.0
BG = (0x10, 0x18, 0x27, 255)
C1 = (0x55, 0xD9, 0xDC)
C2 = (0x66, 0x8C, 0xFF)


def quad(p0, p1, p2, steps=24):
    return [((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0],
             (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1])
            for t in (i / steps for i in range(1, steps + 1))]


def head_polygon():
    pts = [(24, 60), (24, 24), (40, 36), (56, 36), (72, 24), (72, 60)]
    pts += quad((72, 60), (72, 74), (48, 74))
    pts += quad((48, 74), (24, 74), (24, 60))
    return [(x * S, y * S) for x, y in pts]


def render():
    size = N * SS
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(img).rounded_rectangle([0, 0, size - 1, size - 1], radius=22 * S, fill=BG)
    # degradado diagonal en el área de la cabeza
    grad = Image.new("RGBA", (size, size))
    gp = grad.load()
    x0, y0, x1, y1 = 24 * S, 24 * S, 72 * S, 74 * S
    dx, dy = x1 - x0, y1 - y0
    den = dx * dx + dy * dy
    for y in range(int(20 * S), int(78 * S)):
        for x in range(int(20 * S), int(76 * S)):
            t = max(0.0, min(1.0, ((x - x0) * dx + (y - y0) * dy) / den))
            gp[x, y] = tuple(int(C1[i] + (C2[i] - C1[i]) * t) for i in range(3)) + (255,)
    mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(mask)
    poly = head_polygon()
    md.polygon(poly, fill=255)
    md.line(poly + [poly[0]], fill=255, width=int(4 * S), joint="curve")
    img.paste(grad, (0, 0), mask)
    d = ImageDraw.Draw(img)
    w = int(5 * S)
    r = w / 2
    for a, b in [((48, 44), (48, 62)), ((41, 55), (48, 62)), ((55, 55), (48, 62))]:
        pa, pb = (a[0] * S, a[1] * S), (b[0] * S, b[1] * S)
        d.line([pa, pb], fill=BG, width=w)
        for p in (pa, pb):
            d.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=BG)
    return img.resize((N, N), Image.LANCZOS)


if __name__ == "__main__":
    big = render()
    big.save(HERE / "cat2-icon-1024.png")
    big.resize((512, 512), Image.LANCZOS).save(HERE / "cat2-icon-512.png")
    sizes = [(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)]
    big.save(HERE / "cat2.ico", sizes=sizes)
    print("iconos generados")
