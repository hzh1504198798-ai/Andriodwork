# 智巡校园（CampusInspect）9 大验收测试与截图规范清单

> 责任人：李啸（统筹测试与报告整理），何志恒、武建志配合复核。

## 一、9 项全量验收检查表

- [ ] **1. DataStore 设置与冷启动**：在「设置」Tab 保存姓名 `何志恒`，强行停止 App 后重开，核对设置页与巡检页顶部仍显示 `何志恒`。
- [ ] **2. 联网五态与统计筛选**：启动 `python backend/server.py`，依次验证 `A203`（8 台成功 + 进度条 + 三态筛选）、`B305`（5 台，覆盖 5 类清单）、`A205`（空态 `EMPTY`）、`500错误`（`ERROR` + 重试）和 `延迟`（点击取消，`Logcat` 见 `HTTP_CANCEL`）。
- [ ] **3. 动态设备检查清单与照片限额**：对比打开「投影仪」与「干粉灭火器」，确认检查项实时切换；在表单内拍 1 张 + 相册选 3 张，确认计数限制为 `3 / 3`；删 1 张再补 1 张正常；直接点返回放弃时无残余照片。
- [ ] **4. 异常复查闭环与防重复**：以 `何志恒` 身份提交 `A203-T002` 为「异常」并拍照 → 在设置页切换姓名为 `李啸` → 进入「历史(1) → 待复查」点「去复查」→ 选「仍异常」提交（核对列表仍仅显示 1 条且标 `已复查 1 次 · 仍异常`）→ 再次复查选「已恢复」并拍新照提交（核对移出待复查列表）。
- [ ] **5. 冷启动详情与前后照片对比**：强行停止 App 后重开，打开刚才「已恢复」的复查详情，核对设备、地址、检查清单、备注、3 张大图预览以及**「前后对照：原始异常 vs 本次复查」**卡片与时间轴。
- [ ] **6. 权限拒绝与降级**：拒绝相机权限时提示改用相册且不闪退；拒绝定位权限或仅授大致位置时，轨迹页提示需要精确位置并安全停留在开始前，巡检表单仍可无坐标保存。
- [ ] **7. 连续定位、四级滤波与双视图**：模拟器 `Extended Controls -> Location` 导入 `docs/campus_route.gpx` 播放路线，授权精确位置后点「开始记录」，观察里程与有效点增长、跳点被过滤计数；在 `真实底图 (OSM)` 与 `轨迹示意 (Canvas)` 之间来回切换无崩溃。
- [ ] **8. 轨迹保存与打卡事件联动**：点击「结束并保存」，强行停止 App 重开后选中历史轨迹完整重绘路线；点击地图上带定位的巡检/异常事件可直接跳转对应详情页。
- [ ] **9. 底层验库与单元测试**：在 Android Studio Database Inspector 打开 `inspection.db` 核对 `inspection_records`、`inspection_trips`、`inspection_trip_points` 实际行；运行 `.\gradlew.bat testDebugUnitTest` 全部绿灯通过。

## 二、10 张必拍报告截图命名建议

1. `01_settings_cold_start.png`：强行停止重开后的「设置」与「巡检」姓名回显对比。
2. `02_network_states_and_filter.png`：A203 列表统计筛选与 A205 空态 / 500 错误拼图。
3. `03_form_checklist_and_3photos.png`：设备动态检查清单勾选 + 3/3 现场照片缩略图。
4. `04_pending_recheck_queue.png`：「待复查」队列与重复复查防刷屏状态展示。
5. `05_before_after_comparison_cold_start.png`：强行停止重开后的前后对照详情（原始异常 vs 复查已恢复）。
6. `06_location_permission_and_live_osm.png`：定位权限提示与 `osmdroid` 实时绘制轨迹 + 滤噪计数。
7. `07_canvas_fallback_and_markers.png`：Compose Canvas 离线轨迹示意与设备打卡事件联动。
8. `08_trip_playback_cold_start.png`：强行停止重开后的历史轨迹回看界面。
9. `09_database_inspector.png`：Database Inspector 展开 `inspection.db` 三张表的实库数据行。
10. `10_github_commits_branches.png`：GitHub 仓库清晰展示何志恒、武建志、李啸三人的分支与个人 Commit 记录。
