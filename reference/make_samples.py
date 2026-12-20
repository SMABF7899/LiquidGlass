import numpy as np, cv2
def grad(n, c1, c2):
    ys, xs = np.mgrid[0:n, 0:n].astype(np.float32)
    t = ((xs + ys) / (2 * n))[..., None]
    return np.array(c1, np.float32) * (1 - t) + np.array(c2, np.float32) * t
def rgba(rgb, a=None):
    n = rgb.shape[0]
    a = np.ones((n, n, 1), np.float32) if a is None else a
    return np.concatenate([rgb, a], axis=2).astype(np.float32)
def play(n=192):
    img = grad(n, (0.95, 0.15, 0.20), (0.60, 0.05, 0.30)).astype(np.float32)
    t = np.ascontiguousarray(img)
    pts = np.array([[n * .40, n * .30], [n * .40, n * .70], [n * .72, n * .5]], np.int32)
    cv2.fillPoly(t, [pts], (1, 1, 1), lineType=cv2.LINE_AA)
    return rgba(t)
def ring(n=192):
    img = grad(n, (0.10, 0.45, 0.95), (0.05, 0.15, 0.55)).astype(np.float32)
    t = np.ascontiguousarray(img)
    cv2.circle(t, (n // 2, n // 2), int(n * .26), (1, 1, 1), int(n * .07), cv2.LINE_AA)
    cv2.circle(t, (n // 2, n // 2), int(n * .08), (1, 1, 1), -1, cv2.LINE_AA)
    return rgba(t)
def legacy(n=192):
    t = np.zeros((n, n, 4), np.uint8)
    cv2.circle(t, (n // 2, n // 2), int(n * .46), (38, 191, 89, 255), -1, cv2.LINE_AA)
    cv2.putText(t, "G", (int(n * .27), int(n * .70)), cv2.FONT_HERSHEY_DUPLEX, 3.2, (255, 255, 255, 255), 6, cv2.LINE_AA)
    return t.astype(np.float32) / 255.0
def dark(n=192):
    img = grad(n, (0.10, 0.10, 0.12), (0.02, 0.02, 0.03)).astype(np.float32)
    t = np.ascontiguousarray(img)
    for i in range(5):
        cv2.rectangle(t, (int(n * (.2 + i * .12)), int(n * (.7 - i * .1))), (int(n * (.28 + i * .12)), int(n * .8)), (0.95, 0.75, 0.2), -1, cv2.LINE_AA)
    return rgba(t)
