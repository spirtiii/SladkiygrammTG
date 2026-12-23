"""Камера виртуального телефона: сначала белая точка (по ней находим, где кружок), потом кукла из пластилина. python3 feed.py ширина высота замедление"""
import json, os, subprocess, sys, time
import numpy as np
W, H, SLOW = map(int, sys.argv[1:4]); HW, HH = 960, 720; HERE = os.path.dirname(os.path.abspath(__file__))
hero = np.frombuffer(subprocess.run(['ffmpeg', '-v', 'error', '-i', HERE + '/hero.mp4', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], capture_output=True).stdout, np.uint8).reshape(-1, HH, HW, 3)
out = subprocess.Popen(['ffmpeg', '-v', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', '30', '-i', '-', '-pix_fmt', 'yuv420p', '-f', 'v4l2', '/dev/video0'], stdin=subprocess.PIPE).stdin
yy, xx = np.mgrid[0:H, 0:W].astype(np.float32); state = None; mark = 0; t0 = time.time(); n = 0
def dot(x, y): f = np.zeros((H, W, 3), np.uint8); f[(xx - x * W) ** 2 + (yy - y * H) ** 2 < (H * .035) ** 2] = 255; return f.tobytes()
def doll(cx, cy, size):
    # лицо в середину кружка, вокруг тот же фон: у куклы середина 495,350 и нужная часть 700 точек
    u = np.clip((xx - cx * W) / (size * H) * 700 + 495, 0, HW - 2); v = np.clip((yy - cy * H) / (size * H) * 700 + 350, 0, HH - 2); a, b = u.astype(int), v.astype(int); p, q = (u - a)[..., None], (v - b)[..., None]
    return [((f[b, a] * (1 - p) + f[b, a + 1] * p) * (1 - q) + (f[b + 1, a] * (1 - p) + f[b + 1, a + 1] * p) * q).astype(np.uint8).tobytes() for f in hero[::2]]
frames = [dot(.5, .5)]
while True:
    if n % 10 == 0 and os.path.exists('feed.json') and os.path.getmtime('feed.json') != mark:
        mark = os.path.getmtime('feed.json'); s = json.load(open('feed.json')); frames = [dot(*s['dot'])] if 'dot' in s else doll(*s['doll']); open('feed.ok', 'w').write(str(mark)); t0 = time.time() - n / 30
    out.write(frames[int((time.time() - t0) * 30 / SLOW) % len(frames)]); n += 1; time.sleep(max(0, t0 + n / 30 - time.time()))
