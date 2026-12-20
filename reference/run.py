import numpy as np, cv2
from glass import render, to_rgba8, P
from make_samples import play, ring, legacy, dark
N = 192
samples = [play(N), ring(N), legacy(N), dark(N)]
def lum(x): return 0.299 * x[..., 0] + 0.587 * x[..., 1] + 0.114 * x[..., 2]
rows = []
bg = np.zeros((N, N, 3), np.float32) + np.array([0.18, 0.2, 0.26], np.float32)
def over(rgba8):
    a = rgba8[..., 3:4] / 255.0
    return (rgba8[..., :3] / 255.0 * a + bg * (1 - a))
tops, bots = [], []
for s in samples:
    o = s.copy(); o[..., :3] = o[..., :3] * o[..., 3:4] + bg * (1 - o[..., 3:4])
    tops.append(o[..., :3])
    out = to_rgba8(render(s))
    bots.append(over(out))
    ys, xs = np.mgrid[0:N, 0:N]
    core = (np.hypot(xs - N / 2, ys - N / 2) < N * 0.33)
    from glass import prepare
    pc, _ = prepare(s)
    so = lum(pc[..., :3] + bg * (1 - pc[..., 3:4]))[core]
    ro = lum(over(out))[core]
    corr = np.corrcoef(so, ro)[0, 1]
    th = np.deg2rad(P['light']); lx, ly = np.sin(th), -np.cos(th)
    cx, cy = N / 2 + lx * N * .46, N / 2 + ly * N * .46
    ox, oy = N / 2 - lx * N * .46, N / 2 - ly * N * .46
    lit = lum(over(out))[int(cy) - 3:int(cy) + 3, int(cx) - 3:int(cx) + 3].max()
    unlit = lum(over(out))[int(oy) - 3:int(oy) + 3, int(ox) - 3:int(ox) + 3].max()
    print("core-correlation=%.3f  rim lit=%.2f  rim opposite=%.2f  mean-abs-diff=%.3f" % (corr, lit, unlit, np.abs(over(out) - o[..., :3]).mean()))
sheet = np.vstack([np.hstack(tops), np.hstack(bots)])
cv2.imwrite("sheet.png", (np.clip(sheet[..., ::-1], 0, 1) * 255).astype(np.uint8))
