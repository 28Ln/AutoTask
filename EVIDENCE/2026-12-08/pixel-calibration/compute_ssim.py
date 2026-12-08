#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
compute_ssim.py - AutoTask G4 像素校准（3 对同数据态/同视口 HTML vs Android）

纯 numpy + PIL 自实现标准 SSIM（不依赖 scipy/skimage）。
口径（写死在本脚本，便于复现）：
- 输入：pixel-calibration/ 下 6 张 PNG（html/android 各 3 对），均为 390x844。
- 色彩：主指标用灰度（ITU-R BT.601 权重 0.299/0.587/0.114）；另算 RGB 三通道平均作诊断。
- 窗口：8x8 均匀盒式滤波（box mean），reflect 边缘填充，输出与原图同尺寸。
- 常数：C1=(0.01*255)^2, C2=(0.03*255)^2（标准 SSIM）。
- 全图均值 SSIM；不做裁剪、不做对齐缩放（两侧必须同为 390x844，若不一致则把 Android 缩到 HTML 尺寸并在 json 记录）。
- 阈值 0.97 仅为 provisional 候选；本脚本不产生 accepted=true。
"""
from __future__ import annotations
import json
from datetime import datetime, timezone
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
VIEWPORT = {"width": 390, "height": 844, "device_scale_factor": 1}
WINDOW = 8
C1 = (0.01 * 255.0) ** 2
C2 = (0.03 * 255.0) ** 2
THRESHOLD = 0.97

PAIRS = [
    {
        "pair_id": "pair1-home-empty-0-tasks",
        "route": "home",
        "state": "empty",
        "fixture": "0-tasks",
        "html": "pair1-home-empty-0-tasks-html.png",
        "android": "pair1-home-empty-0-tasks-android.png",
    },
    {
        "pair_id": "pair2-tasks-normal-48-tasks",
        "route": "tasks",
        "state": "normal",
        "fixture": "48-tasks",
        "html": "pair2-tasks-normal-48-tasks-html.png",
        "android": "pair2-tasks-normal-48-tasks-android.png",
    },
    {
        "pair_id": "pair3-tasks-empty-0-tasks",
        "route": "tasks",
        "state": "empty",
        "fixture": "0-tasks",
        "html": "pair3-tasks-empty-0-tasks-html.png",
        "android": "pair3-tasks-empty-0-tasks-android.png",
    },
]


def load_rgb(path: Path, target_size):
    im = Image.open(path).convert("RGB")
    resized = False
    if im.size != target_size:
        im = im.resize(target_size, Image.LANCZOS)
        resized = True
    return np.asarray(im, dtype=np.float64), resized


def to_gray(rgb: np.ndarray) -> np.ndarray:
    return 0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]


def box_mean(x: np.ndarray, k: int = WINDOW) -> np.ndarray:
    """8x8 均匀盒式均值；reflect 填充，积分图向量化，输出与 x 同形。"""
    h, w = x.shape
    p = k // 2
    xp = np.pad(x, ((p, p), (p, p)), mode="reflect")
    ii = np.zeros((xp.shape[0] + 1, xp.shape[1] + 1), dtype=np.float64)
    ii[1:, 1:] = np.cumsum(np.cumsum(xp, axis=0), axis=1)
    r0 = np.arange(h)[:, None]
    c0 = np.arange(w)[None, :]
    r1, c1 = r0 + k, c0 + k
    s = ii[r1, c1] - ii[r0, c1] - ii[r1, c0] + ii[r0, c0]
    return s / (k * k)


def ssim_gray(a: np.ndarray, b: np.ndarray) -> float:
    mu_x, mu_y = box_mean(a), box_mean(b)
    mu_x2, mu_y2, mu_xy = mu_x ** 2, mu_y ** 2, mu_x * mu_y
    sig_x2 = np.maximum(box_mean(a * a) - mu_x2, 0.0)
    sig_y2 = np.maximum(box_mean(b * b) - mu_y2, 0.0)
    sig_xy = box_mean(a * b) - mu_xy
    num = (2.0 * mu_xy + C1) * (2.0 * sig_xy + C2)
    den = (mu_x2 + mu_y2 + C1) * (sig_x2 + sig_y2 + C2)
    return float(np.mean(num / den))


def ssim_rgb_mean(a: np.ndarray, b: np.ndarray) -> float:
    vals = []
    for c in range(3):
        vals.append(ssim_gray(a[:, :, c], b[:, :, c]))
    return float(np.mean(vals))


def main():
    as_of = datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds")
    results = []
    all_meet = True
    for p in PAIRS:
        h_path = HERE / p["html"]
        a_path = HERE / p["android"]
        h_rgb, h_resized = load_rgb(h_path, (VIEWPORT["width"], VIEWPORT["height"]))
        a_rgb, a_resized = load_rgb(a_path, (VIEWPORT["width"], VIEWPORT["height"]))
        h_gray, a_gray = to_gray(h_rgb), to_gray(a_rgb)
        ssim_g = ssim_gray(h_gray, a_gray)
        ssim_rgb = ssim_rgb_mean(h_rgb, a_rgb)
        meet = ssim_g >= THRESHOLD
        all_meet = all_meet and meet
        results.append({
            "pair_id": p["pair_id"],
            "route": p["route"],
            "state": p["state"],
            "fixture": p["fixture"],
            "viewport": VIEWPORT,
            "ssim": round(ssim_g, 6),
            "ssim_rgb_mean": round(ssim_rgb, 6),
            "threshold": THRESHOLD,
            "meets_threshold": meet,
            "status": "calibrated_candidate" if meet else "provisional_uncalibrated",
            "calculation": {
                "metric": "SSIM (standard, mean over full image)",
                "color_space_primary": "grayscale BT.601",
                "window": f"{WINDOW}x{WINDOW} uniform box mean",
                "padding": "reflect",
                "constants": {"C1": C1, "C2": C2},
                "resize_to_viewport": {"html": h_resized, "android": a_resized},
                "alignment": "both images 390x844 pixels; no crop; no translation search",
            },
            "screenshots": {
                "html": p["html"],
                "android": p["android"],
            },
            "as_of": as_of,
            "accepted": False,
            "note": "SSIM 仅为 provisional 候选；转正前不得作为 accepted 依据。",
        })

    calibration = {
        "schema": "autotask.pixel-calibration/v1",
        "as_of": as_of,
        "threshold_provisional": THRESHOLD,
        "threshold_status": "provisional_uncalibrated",
        "accepted": False,
        "overall": {
            "pairs": len(results),
            "all_meet_0_97": all_meet,
            "recommendation": (
                "3 对 SSIM 均 >= 0.97，可建议把 0.97 从 provisional 转正式（仍需负责人确认）。"
                if all_meet else
                "未全部达到 0.97：保持 provisional_uncalibrated；实测 SSIM 见 pairs，"
                "HTML 与 Android 渲染仍有可见差异，阈值需重定或先修差异。"
            ),
        },
        "pairs": results,
    }
    out = HERE / "calibration.json"
    out.write_text(json.dumps(calibration, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"wrote {out.name}")
    for r in results:
        print(f"  {r['pair_id']}: ssim={r['ssim']:.6f} rgb={r['ssim_rgb_mean']:.6f} meet={r['meets_threshold']}")
    print("all_meet:", all_meet)


if __name__ == "__main__":
    main()
