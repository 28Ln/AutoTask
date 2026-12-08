# TASK-0003 P4a runtime evidence

- 设备：`emulator-5554`，390×844dp，density 160，dark。
- 构建：`:app:assembleDebug`，APK 118,660,811 B，SHA256 `8076979496343D9268AA04372551A3848038A27E06A40B7411C40EDE2EF0A63A`。
- 空态：debug fixture `files/ui_fixture.mode=empty`，抓完已删除；这是 `SIMULATED`，不是生产数据。
- `android-home-empty-0tasks.xml`：empty 运行时 uiautomator dump；`running/quick/inbox/recent/checks` 均无节点，empty 卡可见，空态按钮 48dp。
- `android-home-empty-390x844.png`：同一 empty 状态截图。
- `html-vs-android-empty-390.png`：HTML empty（48px 图标/按钮后重抓）与 Android empty 并排图，用于直观看 geometry/文案差异。
- `android-home-normal-restored-390x844.png`：删除 fixture 后重新抓的 normal 截图，确认没有污染默认状态。
- gate：`../gate-home-empty-runtime-p4/`；结果 `missing=0 / touch=0 / geometry=4`，仍 FAIL。
