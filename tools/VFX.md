# SinCrown VFX Engine

`CombatHud` 完成服务端判定后的反馈经 `CombatFx.receive` 进入 `SinCrownVfxEngine.play`。不增加网络包。`damage_hit`、`pierce` 和 `navigate` 分别走原有的数字或导航路径。`VfxTimeline.cue` 将技能 ID 映射到可复用形状、持续 tick 和视觉半径；未指定的施法使用七角印阵。半径不是命中范围。位移是施法瞬间的方向线，不采样移动历史。Boss 危险区继续由各自战斗渲染器负责。

`vfxQuality`（客户端）：0 关闭本管线，1/2/3/4 对应低、中、高、极致，默认 4。最多 16/24/32/40 个实例，优先保留本机效果；12、24 格降档，32 至 40 格淡出。光束按长度修正距离。颜色相加、深度测试、只写颜色；没有全屏泛光。主体和光晕分批提交，卸载世界时释放。若需新效果，在 `cue` 选型或扩展 `Shape`，在 `draw` 中按局部 +Z 前向输出四边形。`python tools/art_pipeline/vfx_preview.py` 使用 PATH 上的 JDK 21 编译正式几何代码，输出 `tools/previews/vfx.png`（归一化时间 12%、42%、78%，Java2D 模拟混合，不代表 GPU 实测）。

## Photon 2 动态光与光影兼容

客户端使用 Photon 2.2.15 和 LDLib2 2.2.53。`vfxDynamicLights=true` 时，技能和 Boss 共用点光预算：中档 2、高档 5、极致 8；极致仅排名第一的光源请求阴影。按亮度、距离、本地施法与大招优先级筛选，24～32 格淡出。光束和回流跟随光头，爆发在时间轴 22% 附近达到峰值。光照只影响显示。

`vfxVolumetricIntensity` 默认 1，设为 0 关闭散射和局部雾。高档、极致分别最多提交 1、2 团雾，用于冠冕、涡旋、冲击波及大型 Boss 闪光。两项均服从 Photon 自身开关。实例过期、被淘汰或换世界后不再提交。

Iris 正在使用光影包时，战斗主体切回基础加色，跳过自定义光晕、折射、Photon 战斗光和雾。阴影通道跳过战斗特效和武器拖尾。仅安装 Iris、关闭光影或维度使用原生管线时按正常画质运行。实机复核：在主世界切换光影、进出原生天空维度，检查光束与回流方向、四人连放亮度、Boss 转阶段、重载和离场残光。

## 七罪爆发与材质

七个四槽技能走 `Apotheosis` 的 40 tick 时间轴：前 6.4 tick 收束，随后裂环与独立造型展开，尾段淡出。`tools/previews/ultimates.webp` 为正式三角形的离线加法混合投影，不含场景折射、材质或真实持械动作。执行 `./gradlew checkVfxShaders` 在有显卡的工作站检查两套 GLSL 程序的编译和链接。

- `vfxQuality >= 2` 启用动态发光材质；低档保留基础加色。无全屏 Bloom。
- `vfxRefraction=true` 且画质 ≥ 3 时，24 格内大招和冲击波仅在短暂爆发段复制主场景颜色，所有折射环共用一张纹理；其他帧缓冲跳过。Fabulous 和第三方光影可能不显示此层。
- `vfxWeaponTrails=true` 且画质 ≥ 1 时，六件近战神器按手持模型变换采样，保存 3.4 tick。第一人称与第三人称分开，按武器和玩家隔离。武器端点按 handheld 贴图对角线估算，不读取模型顶点。切换资源包、左右手、视角、暂停、传送与四人同时施法为实机复核重点。

默认极致档，`vfxAuraIntensity=1.0`，折射和挥动拖尾默认开启。局部光晕从中档开始，光柱从高档开始。`./gradlew checkVfxShaders` 在本地 GPU 上绘制正式光效几何和局部光晕至 `tools/previews/vfx_gpu.png`。正交投影，无场景和折射背景。

## 途径普通技能

`PathArt` 按 `Cue.action` 绘制七途径 21 个普通主动技能；`PROJECTION` 为撕咬、酸液与荆棘的前向演出，使用施法快照和水平朝向，不代表实际命中判定。`./gradlew checkVfxShaders` 同时输出 `tools/previews/path_skills.png`，按嫉妒、暴怒、贪婪、色欲、怠惰、暴食、傲慢排列，每行依次对应 1、2、3 槽。各格在自身时长 38% 处取样，预览缩放随技能调整。
