# 看板发布（稳定 URL）

> 线上看板是这个文件里唯一登记的 app；**再次发布必须带同一个 `--app-id`**，不要新建应用（apps 没有删除接口，新建即多一个孤儿页）。

| 项 | 值 |
|---|---|
| app_id | `app_17kk1xmnbmb` |
| online_url | https://tcnn6hxs2924.doubao.link/app/app_17kk1xmnbmb |
| 首次发布 | 2026-12-08，release_id `7716842910589603002`，status `finished` |
| 入口文件 | `docs/board/AUTOTASK-BASELINE.html`（由 `generate_baseline.py` 生成，禁止手改） |
| 随包资源 | `docs/board/assets/`（14 张，打包后 2.76 MB） |
| 可见范围 | 默认仅创建者可见；把链接发到飞书群/单聊时自动授予查看权限 |

## 怎么复发布（改了数据之后）

```powershell
Set-Location -LiteralPath "<repo>\docs\board"
lark-cli apps +deploy --file-path ./AUTOTASK-BASELINE.html --app-id app_17kk1xmnbmb
# 异步：轮询到 finished 再取 online_url
lark-cli apps +release-get --app-id app_17kk1xmnbmb --release-id <release_id>
```

判定：看返回 JSON 的 `ok`，不看 exit code。同一路径复发也会落回同一应用，但**显式带 `--app-id` 更稳**。

## 刷新顺序（重要）

1. `python tools/board/refresh.py`（重采脉冲 + 合并派生数据 + 重建 HTML + 跑门禁）
2. 确认 `python docs/board/generate_baseline.py --check` 是 `42 PASS / 0 FAIL`
3. 再 `+deploy` 同一 app_id

不要先发布再刷新——线上会是旧快照。
