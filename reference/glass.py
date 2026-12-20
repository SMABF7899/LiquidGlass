import numpy as np, cv2

P = dict(intensity=0.85, transparency=0.30, refraction=0.60, highlight=0.70, blur=0.40, light=315.0, corner=0.26)

def sstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)

def prepare(src):
    n = src.shape[0]
    a = src[..., 3]
    if a.mean() >= 0.97:
        return src.copy(), None
    s = 0.70
    m = np.float32([[s, 0, n * (1 - s) / 2], [0, s, n * (1 - s) / 2]])
    prem = src.copy()
    prem[..., :3] *= a[..., None]
    fitted = cv2.warpAffine(prem, m, (n, n), flags=cv2.INTER_AREA, borderValue=(0, 0, 0, 0))
    w = fitted[..., 3]
    tot = max(w.sum(), 1e-6)
    avg = (fitted[..., :3].sum(axis=(0, 1)) / tot)
    return fitted, avg

def render(src, p=P):
    n = src.shape[0]
    k = p['intensity']
    content, avg = prepare(src)
    ys, xs = np.mgrid[0:n, 0:n].astype(np.float32)
    px, py = xs + 0.5 - n / 2, ys + 0.5 - n / 2
    half = n / 2 - 1.0
    r = p['corner'] * n
    qx, qy = np.abs(px) - (half - r), np.abs(py) - (half - r)
    outside = np.hypot(np.maximum(qx, 0), np.maximum(qy, 0))
    d = outside + np.minimum(np.maximum(qx, qy), 0) - r
    mask = np.clip(0.5 - d, 0, 1)
    both = (qx > 0) & (qy > 0)
    ox = np.where(both, np.sign(px) * qx / np.maximum(outside, 1e-6), np.where(qx > qy, np.sign(px), 0.0))
    oy = np.where(both, np.sign(py) * qy / np.maximum(outside, 1e-6), np.where(qx > qy, 0.0, np.sign(py)))
    bevel = 0.11 * n
    depth = np.clip(-d / bevel, 0, 1)
    edge = (1 - depth) ** 2.2
    disp = p['refraction'] * k * 0.09 * n * edge

    if avg is not None:
        base = np.clip(avg * 0.55 + 0.12, 0, 1)
        grad = 0.85 + 0.30 * sstep(-1.0, 1.0, -(px + py) / n)
        plate = np.dstack([base[i] * grad for i in range(3)] + [np.ones_like(grad)]).astype(np.float32)
        plate[..., :3] *= plate[..., 3:4]
        c0 = content + plate * (1 - content[..., 3:4])
    else:
        c0 = content

    chans = []
    for s in (0.94, 1.0, 1.06):
        mx = (xs - ox * disp * s).astype(np.float32)
        my = (ys - oy * disp * s).astype(np.float32)
        chans.append(cv2.remap(c0, mx, my, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE))
    sharp = np.dstack([chans[0][..., 0], chans[1][..., 1], chans[2][..., 2], chans[1][..., 3]])

    sigma = max(0.5, p['blur'] * k * 0.045 * n)
    frosted = cv2.GaussianBlur(c0, (0, 0), sigma)
    frost = np.clip(p['blur'] * k * 0.9 * (1 - depth) ** 1.4, 0, 1)[..., None]
    col = sharp[..., :3] * (1 - frost) + frosted[..., :3] * frost
    a = sharp[..., 3] * (1 - frost[..., 0]) + frosted[..., 3] * frost[..., 0]

    ta = p['transparency'] * k
    plate_a = 1 - ta * 0.55 * (0.35 + 0.65 * (1 - depth))
    a = a * plate_a
    col = col * plate_a[..., None]

    th = np.deg2rad(p['light'])
    lx, ly = np.sin(th), -np.cos(th)
    ndl = ox * lx + oy * ly
    ind = np.maximum(-d, 0)
    b1 = np.exp(-ind / (0.018 * n))
    b2 = np.exp(-ind / (0.07 * n))
    hl = p['highlight'] * k

    sh = np.clip(-ndl, 0, 1) * b2
    col = col * (1 - 0.30 * k * sh)[..., None]

    add = np.zeros((n, n), np.float32)
    add += hl * 1.35 * np.clip(ndl, 0, 1) ** 3 * b1
    add += hl * 0.50 * np.clip(-ndl, 0, 1) ** 3 * b1
    add += hl * (0.10 + 0.22 * np.clip(ndl, 0, 1)) * b2
    u = (px * -ly + py * lx) / n
    v = (px * lx + py * ly) / n
    f = 1 - np.sqrt((u / 0.46) ** 2 + ((v - 0.30) / 0.20) ** 2)
    add += hl * 0.34 * sstep(0, 1, f)
    stroke = sstep(1.6, 0.0, ind) * (0.30 + 0.70 * np.clip(ndl * 0.5 + 0.5, 0, 1))
    add += k * 0.30 * stroke
    add = np.clip(add, 0, 1) * mask
    col = col * mask[..., None]
    col = col + add[..., None] * (1 - col)
    a = np.maximum(a * mask, add)
    col = np.minimum(col, a[..., None])
    return np.dstack([col, a]).astype(np.float32)

def to_rgba8(prem):
    a = prem[..., 3:4]
    rgb = np.where(a > 1e-6, prem[..., :3] / np.maximum(a, 1e-6), 0)
    return (np.clip(np.dstack([rgb, a]), 0, 1) * 255 + 0.5).astype(np.uint8)
