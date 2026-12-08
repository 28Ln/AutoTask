# STATUS — AutoTask

- Phase: measurement
- Milestone: 可视化进度全链路跟踪（六视图 + G1–G5 量尺）
- Milestone status: in_progress
- Progress: 1/3 milestones done
- Last verified: 2026-12-08T23:59:00+08:00 @ f7012c3
- Blockers: 8
- Next actions: 选 1 面（建议 templates）把 DRAFT 升成 G2 契约：人裁决锚点归属与状态口径后跑 bind_anchors.py --check，再排设备跑 G1/G4。; 像素校准：3 个面同数据态 + 同视口 SSIM 存证到 EVIDENCE/<date>/pixel-calibration/，转正后改 thresholds.json 的 status。; 发布线：配置 release keystore、apksigner verify、证书 SHA-256 入账，才有资格把 installer_signed 置 true。
- Evidence: EVIDENCE/2026-12-08/g3-bindings/ · g4-eval/ · docs/board/AUTOTASK-BASELINE.html
- Truth: intent=PROJECT.md; architecture=docs/00-canon/TRUTH.md; design=design/final/autotask-ui-final-v2.html; decisions=docs/00-canon/

> Generated from STATE.json. Do not hand-edit.
