# Unused Resources 清单（2026-12-04）

来源：`app/build/reports/lint-results-debug.xml`，`UnusedResources` = **474** 条（lint 总 warning 626，error 0）。

**本轮只列不删**：这些资源可能被反射、测试、第三方或动态引用；删除必须逐项确认并重跑 lint/JVM/instrumented。

## 按目录

| 目录 | 条数 |
|---|---|
| `values` | 354 |
| `drawable` | 67 |
| `layout` | 47 |
| `color` | 3 |
| `menu` | 2 |
| `animator` | 1 |

## 前 40 条

| 资源文件 | lint 说明 |
|---|---|
| `app/src/main/res/drawable/baseline_hourglass_empty_24.xml` | The resource `R.drawable.baseline_hourglass_empty_24` appears to be unused |
| `app/src/main/res/drawable/bg_drop_target.xml` | The resource `R.drawable.bg_drop_target` appears to be unused |
| `app/src/main/res/drawable/bg_dummy_target.xml` | The resource `R.drawable.bg_dummy_target` appears to be unused |
| `app/src/main/res/drawable/bg_floating_inspector_trash_bin.xml` | The resource `R.drawable.bg_floating_inspector_trash_bin` appears to be unused |
| `app/src/main/res/drawable/bg_selectable_item.xml` | The resource `R.drawable.bg_selectable_item` appears to be unused |
| `app/src/main/res/values/check_cases.xml` | The resource `R.string.format_check_case_desc_prefix` appears to be unused |
| `app/src/main/res/values/check_cases.xml` | The resource `R.string.case_widget_recognition` appears to be unused |
| `app/src/main/res/values/check_cases.xml` | The resource `R.string.desc_case_widget_recognition` appears to be unused |
| `app/src/main/res/values/check_cases.xml` | The resource `R.string.case_drag_and_drop` appears to be unused |
| `app/src/main/res/values/check_cases.xml` | The resource `R.string.desc_case_drag_and_drop` appears to be unused |
| `app/src/main/res/values/check_cases.xml` | The resource `R.string.case_global_action` appears to be unused |
| `app/src/main/res/values/check_cases.xml` | The resource `R.string.desc_case_global_action` appears to be unused |
| `app/src/main/res/color/color_control_on_primary.xml` | The resource `R.color.color_control_on_primary` appears to be unused |
| `app/src/main/res/color/color_drop_target_stroke_color.xml` | The resource `R.color.color_drop_target_stroke_color` appears to be unused |
| `app/src/main/res/values/colors.xml` | The resource `R.color.seed` appears to be unused |
| `app/src/main/res/values/colors.xml` | The resource `R.color.md_theme_light_shadow` appears to be unused |
| `app/src/main/res/values/colors.xml` | The resource `R.color.md_theme_light_surfaceTint` appears to be unused |
| `app/src/main/res/values/colors.xml` | The resource `R.color.md_theme_light_outlineVariant` appears to be unused |
| `app/src/main/res/values/colors.xml` | The resource `R.color.md_theme_light_scrim` appears to be unused |
| `app/src/main/res/values/colors.xml` | The resource `R.color.md_theme_dark_shadow` appears to be unused |
| `app/src/main/res/values/colors.xml` | The resource `R.color.md_theme_dark_surfaceTint` appears to be unused |
| `app/src/main/res/values/colors.xml` | The resource `R.color.md_theme_dark_outlineVariant` appears to be unused |
| `app/src/main/res/values/colors.xml` | The resource `R.color.md_theme_dark_scrim` appears to be unused |
| `app/src/main/res/layout/dialog_activity_selector.xml` | The resource `R.layout.dialog_activity_selector` appears to be unused |
| `app/src/main/res/layout/dialog_applet_selector.xml` | The resource `R.layout.dialog_applet_selector` appears to be unused |
| `app/src/main/res/layout/dialog_arguments_editor.xml` | The resource `R.layout.dialog_arguments_editor` appears to be unused |
| `app/src/main/res/layout/dialog_bits_value_editor.xml` | The resource `R.layout.dialog_bits_value_editor` appears to be unused |
| `app/src/main/res/layout/dialog_component_selector.xml` | The resource `R.layout.dialog_component_selector` appears to be unused |
| `app/src/main/res/layout/dialog_coordinate_editor.xml` | The resource `R.layout.dialog_coordinate_editor` appears to be unused |
| `app/src/main/res/layout/dialog_distance_editor.xml` | The resource `R.layout.dialog_distance_editor` appears to be unused |
| `app/src/main/res/layout/dialog_enum_selector.xml` | The resource `R.layout.dialog_enum_selector` appears to be unused |
| `app/src/main/res/layout/dialog_floating_inspector.xml` | The resource `R.layout.dialog_floating_inspector` appears to be unused |
| `app/src/main/res/layout/dialog_flow_editor.xml` | The resource `R.layout.dialog_flow_editor` appears to be unused |
| `app/src/main/res/layout/dialog_gestures_editor.xml` | The resource `R.layout.dialog_gestures_editor` appears to be unused |
| `app/src/main/res/layout/dialog_group_panel.xml` | The resource `R.layout.dialog_group_panel` appears to be unused |
| `app/src/main/res/layout/dialog_preference_help.xml` | The resource `R.layout.dialog_preference_help` appears to be unused |
| `app/src/main/res/layout/dialog_privacy_policy.xml` | The resource `R.layout.dialog_privacy_policy` appears to be unused |
| `app/src/main/res/layout/dialog_range_editor.xml` | The resource `R.layout.dialog_range_editor` appears to be unused |
| `app/src/main/res/layout/dialog_service_starter.xml` | The resource `R.layout.dialog_service_starter` appears to be unused |
| `app/src/main/res/layout/dialog_snapshot_selector.xml` | The resource `R.layout.dialog_snapshot_selector` appears to be unused |

## 处置建议

1. 先按 `drawable/`、`layout/`、`values/` 分批，排除 `@Keep`、反射、测试引用。
2. 每批删除后跑 `:app:lintDebug`、JVM、4 个 instrumented；任何一项回退就整批撤回。
3. 本轮不批量删除，避免把“清理”变成不可验证的破坏。

