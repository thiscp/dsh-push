#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""shrink_pose_anim.py - halve the 6 pose-animation WebP frame count and recompress (v1.34.22).

1.33.28 Wan2.2 i2v animations: 33 frames x 84ms (2772ms loop), 422x760, ~2.0MB each -> 12.2MB
of a 16.9MB APK. Adjacent-frame mean abs diff is only ~3.5/255 (subtle breathing/sway),
so sampling every 2nd frame (33->17, duration 84->168ms) + quality 80 is visually
indistinguishable and drops each file to ~0.89MB (-55%, ~6.5MB total).

Usage: python tools/shrink_pose_anim.py [--out DIR] [--quality 80] [--step 2]
       (default writes in place to res/raw/pose_anim_*.webp; use --out to preview first)
"""
import argparse, glob, os
from concurrent.futures import ProcessPoolExecutor
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.normpath(os.path.join(HERE, '..', 'android-app', 'app', 'src', 'main', 'res', 'raw'))
FRAME_MS = 84

def one(job):
    src, dst, step, quality = job
    im = Image.open(src)
    n = im.n_frames
    frames = []
    for i in range(0, n, step):
        im.seek(i)
        frames.append(im.convert('RGBA').copy())
    frames[0].save(dst, save_all=True, append_images=frames[1:],
                   duration=FRAME_MS * step, loop=0, quality=quality, method=6)
    return (os.path.basename(dst), n, len(frames), os.path.getsize(src), os.path.getsize(dst))

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', default=None)
    ap.add_argument('--quality', type=int, default=80)
    ap.add_argument('--step', type=int, default=2)
    ap.add_argument('--jobs', type=int, default=6)
    a = ap.parse_args()
    srcs = sorted(glob.glob(os.path.join(RAW, 'pose_anim_*.webp')))
    if not srcs:
        raise SystemExit('no pose_anim_*.webp under ' + RAW)
    outdir = a.out or RAW
    os.makedirs(outdir, exist_ok=True)
    jobs = [(s, os.path.join(outdir, os.path.basename(s)), a.step, a.quality) for s in srcs]
    with ProcessPoolExecutor(max_workers=max(1, min(a.jobs, len(jobs)))) as ex:
        for name, n, nf, sb, db in ex.map(one, jobs):
            print('%-26s %3d -> %2d frames  %6.0fKB -> %5.0fKB' % (name, n, nf, sb / 1024.0, db / 1024.0), flush=True)

if __name__ == '__main__':
    main()