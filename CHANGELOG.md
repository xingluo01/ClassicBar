# Changelog

## v1.5.7 — 2026-12-28

### Added
- 口渴兼容层：新增 **Thirst Was Taken 2 (TWT2)** 支持（modid `thirstwastaken2`，公开 API `com.thirstwastaken2.api.ThirstApi`）：识别独立 modid 注册口渴条，接入口渴值 / 水合值 / 手持饮品预览，并在 ClassicBar 口渴条接管时取消 TWT2 原生 HUD 层 `thirstwastaken2:thirst_bar`，修复 TWT2 原生口渴条不显示/与 ClassicBar 状态栏重叠的问题（[#4](https://github.com/xingluo01/ClassicBar/issues/4)）
- CI/CD：新增 GitHub Actions 自动发布工作流，推送 `v*` tag 或手动触发时校验 tag 与 `mod_version` 一致、构建并断言产物，随后自动发布 Modrinth 并创建 GitHub Release；支持 `dry_run` 预演（仅构建与生成说明，不上传）

### Changed
- 口渴兼容层：探测顺序更新为 TAN → TWT2 → TWT → TWR；`mod_support.thirst.*` 中英文文案覆盖 Thirst Was Taken / Thirst Was Reclaimed / Thirst Was Taken 2
- 开发环境：NeoForge 21.1.248 → 21.1.262（TWT2 要求 `[21.1.262,)`），开发运行时 `runtimeOnly` 切到 Thirst Was Taken 2
- 构建：Spells & Shields 的 Modrinth Maven 坐标改用项目 ID `4cfxEMAc`（原 slug `spells-shields` 已更名，旧地址 404）
- 文档与发行说明：更新 `docs/dev-standards/thirst-compat.md` 与 Modrinth 发布说明
- 测试：扩充源码级断言，锁定 TWT2 适配器探测顺序、注册条件与原生 HUD 层取消

### Fixed
- 口渴兼容层：清理 Thirst overlay 中对上游类型的直接引用，统一通过适配器边界读取，避免缺失依赖时类初始化失败
- 创造/旁观模式：坐骑生命条继续按原版 `VEHICLE_HEALTH` 行为渲染，其余生存状态条保持隐藏
- 构建：移除仅适用于 Windows 的 `trustStoreType=Windows-ROOT` JVM 参数，修复 Linux CI runner 上依赖解析的 SSL 初始化失败

### Notes
- TWT2 / TWR 端到端（口渴条 / 水合子条 / 手持饮品预览 / 原生层隐藏）尚未在游戏内实机验证，复验方式见 `docs/dev-standards/thirst-compat.md` 第 6 节

## v1.5.6 — 2026-10-11

### Added
- 口渴兼容层：新增 **Thirst Was Reclaimed (TWR)** 支持。TWR 与 Thirst Was Taken 共用 modid `thirst`，改按 API 类探测选择适配器，两者任选其一安装均能显示口渴条（[#2](https://github.com/xingluo01/ClassicBar/issues/2)）

### Changed
- 口渴兼容层重构为「探测 + 适配器」两层：`ThirstSources` 负责探测与缓存，每个模组一个 `ThirstSource` 实现（TAN / TWT / TWR），`Thirst` overlay 不再直接引用上游类型，新增或退役模组只动单个文件
- 失败可诊断：上游调用抛错或类链接失败时，按来源各记一条 warn 日志（原先为完全静默的 `catch`，正是“装了重铸版却没有口渴条”的成因）
- 本地化：`mod_support.thirst.*` 品牌名改为中性表述，同时覆盖 Thirst Was Taken 与 Thirst Was Reclaimed
- 文档：新增 `docs/dev-standards/thirst-compat.md`（适配器分层、新增/退役模组步骤、发版清单）
- 测试：新增 2 条源码级断言，锁定「overlay 不得引用上游类型」与「适配器探测顺序 TAN → TWT → TWR」
- 未实机验证：TWR 端到端（口渴条 / 水合子条 / 手持饮品预览 / 减益配色）尚未在游戏内跑过，复验方式见 `docs/dev-standards/thirst-compat.md` 第 6 节

## v1.5.5 — 2026-09-18

### Added
- 配置层：mana 状态图标接入状态切换（leaking / extra + 闪烁帧），新增 `general.mana_leaking_bar_color`（默认 #77AE88），法力主填充在 leaking 状态下改用该颜色

### Fixed
- F1 隐藏 HUD 时 ClassicBar 各状态栏未被一并隐藏（`EventHandler.render` 补 `options.hideGui` 守卫）
- 测试基建：补 `junit-platform-launcher` 运行时依赖（Gradle 9 不再自动注入，`gradlew test` 此前无法启动），并同步 9 项早期重构后陈旧的契约断言（覆盖注册位置已迁至 ModOverlays / ModConfigs、BarIcons 改为委托 ModIcons、S&S 新增 client 侧依赖）；修复 3 处已失去约束力的断言（空期望集合、空 token 表恒真、语义脱节），并为负向 token 表增加非空与判别力守卫（含注入验证）
- 本地化：补齐 NeoForge 配置屏请求的 26 个缺失键（`classicbar.configuration.*`、各 section/列表/bar 的 `.button` 等，此前打开配置屏会告警）、zh_cn 的 `config.debug` 修正为 `config.section.debug`、`bars.thirst_level.*` 与 `mod_support.thirst.*` 缺失键

### Changed
- 开发环境依赖更新：NeoForge 21.1.248、Farmer's Delight 1.3.4、Kaleidoscope Cookery 1.4.1、Vampirism 1.10.13、EnigmaticLegacy+ 1.0.0；JEI 改为显式固定（修复 kaleidoscope 插件对 JEI 旧 API 的 NoSuchMethodError）
- 本地化一致性：thirst_level 栏补齐栏名/按钮/图标/模式/文本格式标签与 `.button` 键、收起 mode 占位值（thirst_level → Thirst mode）并删除重复的 `config.show_*` / `config.thirst_bar*` / `config.hydration_bar*` 遗留顶层键（代码使用 general.show_*，旧键已无人引用）；blood / forbidden_hunger / mana 的栏名与子标签对齐 11 个栏的统一模板；layout 位置名去除多余的“值”后缀、统一 color_overlay 的“颜色覆盖”与 text_format 的“…值显示格式”
- 本地化：按 CONTRIBUTING §9.2 把“预留 / 本版本无实际效果”文案改为如实描述实际行为；移除无代码依据的 Feathers 配置项及其语言键（无兼容的 NeoForge 1.21.1 构件）
- Spells & Shields 法力图标改为状态图标集：mana_full / mana_full_blinking / mana_leaking / mana_leaking_blinking / mana_extra / mana_extra_blinking，由 `scripts/crop_spells_mana_icons.py` 从上游 spells_icons.png 合成（MIT 归属见 release 文档 License 段）
- 移除旧占位图 `assets/classicbar/textures/gui/icons/mana.png`；法力条默认图标与图标渲染改指向 `mana_full`

### Migration
- 已有配置的 `bars.mana.icon` 若仍指向 `classicbar:textures/gui/icons/mana.png`，请改为 `mana_full.png` 或删除该行：该文件已移除，旧值会渲染成缺失贴图占位

## v1.5.4 — 2026-05-12

### Chore
- 清理死代码：ClassicBarsConfig.getBarSettings 中不可达的 food-blood 互斥逻辑
- 集中化兼容层：EventHandler 直接引用 EnigmaticLegacy+ API 迁移至 ModCompat 封装
- 防御性编程：computeWrapIndex 添加 stat≤0 越界守卫
- 常量提取：食物/口渴最大值 20 → BarOverlayImpl.MAX_STAT
- 清理遗留注释代码：ModUtils.drawStringOnHUD 移除已注释的 Forge 缩放代码
- 移除无操作存根：Color.from(String) 未使用的误导性方法

### Fix
- 编译修复：isForbiddenHungerActive 遗漏 ForbiddenFruit 引用未同步迁移至 ModCompat

## v1.5.3 — 2026-05-11

### Feat
- 口渴值三态变种图标接入工作链（thirst_hunger、thirst_nourishment、thirst_blinking）
- 变种图标替代逻辑：有效果激活时不再同时绘制基础图标

### Refactor
- renderIcon 骨架统一提取至 ModUtils.renderEffectIcons，消除三文件重复
- 配置注册 builder 链 helper 化（generalBool / generalColor / debugBool / generalList）
- HealthEffect 迁移至 impl/overlays/vanilla 并重命名为 HarmType，移除死代码字段

### Fix
- 食物值 satiated_shield 与 nourishment 渲染序号调换

## v1.5.2 - 2026-05-07

### Fix
- Fix food overlay rendering when forbidden_hunger or blood should take over
  (mutual exclusion: food now hidden when forbidden curse or vampire blood is active)
- Cancel vanilla FOOD_LEVEL layer when ClassicBar food overlay is active

### Config
- Fix missing localization keys:
  - `classicbar.config.section.debug` (was misnamed as `classicbar.config.debug`)
  - `classicbar.config.bars.thirst_level.icon`
  - `classicbar.config.bars.thirst_level.text_format`
  - `classicbar.config.mod_support.thirst.enabled`

### Chore
- Remove Feathers placeholder support (no NeoForge 1.21.1 version available)
- Remove unbound Stamina fallback settings and icon resources
- Clean up dead code: FEATHERS/STAMINA icon constants, fallback settings, textures

## [1.5.1] - 2026-05-06
### Changed
- 迁移至 Gradle 版本目录 (libs.versions.toml)，集中管理依赖版本
- 集中化注册管理：ModOverlays、ModIcons、ModConfigs 独立注册类
- 接入 Spotless 代码格式化 (palantirJavaFormat)
- 升级 Gradle 至 9.5
- 新增 Access Transformers 基础设施

### Added
- 数据生成器 (DataGen) 框架及语言提供者
- GitHub CI 工作流配置

## [1.5.0] - 2026-05-03
### Added
- Custom number font: 集成 3x5/3x5_tiny 像素数字字体，HUD 数字使用 FONT_3X5_TINY 渲染
- Font resources: 注册 3x5.ttf / 3x5_tiny.ttf 字体定义到 assets/classicbar/font/

### Changed
- License: 从 Unlicense 更换为 GPL-3.0-only（适配上游字体协议，来源：Reliable-Recount / catboybinary）

### Fixed
- Icon rendering test: renderSimpleIcon()/renderSimpleIconWithFlash() 内联为直接 ModUtils 调用，修复测试检测链断裂
- TTF corruption: 修复首次部署时字体文件在 base64 转递中损坏的问题

## [1.4.0] - 2026-05-01
### Added
- Thirst overlay: 口渴值状态栏支持（Thirst Was Taken + Tough As Nails 双模组 API 路由）
- Drink preview: 手持饮品时显示口渴值恢复预览（呼吸动画 + 白色覆盖层）
- Debug config section: 8 个调试配置项（凋零/中毒/冻伤/饥饿/滋养/饱腹代偿/吸血鬼/禁忌诅咒）
- i18n: 完整的中文本地化（解渴值命名修正 + debug 翻译 + 布局键补充）
- HUD freeze overlay cancellation: 可通过配置禁用冻伤视场角覆盖层（`debug` → `cancel_freeze_overlay`）

### Changed
- Architecture: 双模组 API 支持架构（TWT Attachment + TAN API）
- Preview system: 预览渲染代码封装到 BarOverlayImpl 基类复用
- Config layout: 配置 GUI 序号按左右侧分离排列
- Build system: 统一可选依赖格式（compileOnly + runtimeOnly）

### Fixed
- 空手时错误显示 drink preview
- TWT 自带 HUD 未被屏蔽（取消 air 层）
- Nourishment/SatiatedShield 效果获取方式（改用 ModCompat 缓存机制）

## [1.3.0] - 2026-05-01

### Added
- EnigmaticLegacy+ 禁忌之果兼容支持
- 独立禁忌状态栏 (ForbiddenHunger)，血族/禁忌/食物三栏互斥切换
- 布局序号配置：左侧 (health/absorption/armor/armor_toughness)、右侧 (food/blood/forbidden_hunger/health_mount/air)
- 完整的中英文本地化支持：forbidden_hunger 状态栏配置（19 键 × 2 语言）

### Changed
- 血族状态栏从饥饿条变体重构回独立 overlay，使用 Vampirism API 直接调用
- 血族/禁忌/食物互斥逻辑从配置层改为运行时 shouldRender 检测，状态切换自动恢复

### Fixed
- 血族+禁忌同时激活时不再重叠显示两个状态栏
- 退出禁忌/血族状态后饱食度栏自动恢复
- EL+ 原生覆盖层与 ClassicBar 渲染层级冲突修复
- 禁忌图标缺失导致紫黑棋盘格
- 创造/旁观模式下 EL+ 覆盖层残留
- 静态初始化顺序导致客户端启动崩溃
- 配置互斥误触发导致禁忌栏永不显示

## [1.2.0] - 2026-05-01

### Added
- Vampirism 血液状态栏支持
  - 独立的 Blood overlay 实现，深红/亮红双色进度条
  - 吸血鬼状态下自动隐藏饱食度栏，血液栏占据其位置
  - 自动取消 Vampirism 原生血条 HUD 叠加
  - 完整的 `bars.blood.*` 配置项（模式/图标/文字/颜色）
- 可拓展的位置锚点排序系统
  - DEFAULT_PRIORITIES 映射表，互斥栏共用同一优先级序号
  - 新增状态栏通过 `Map.of("id", priority)` 一行指定默认位置
- CODING_RULES.md 项目代码规范文档（9 章 + 自审查清单）

### Changed
- 配置层互斥策略：`getBarSettings()` 中 blood 启用时自动禁用 food
- 所有状态栏代码风格统一：4-space 缩进、英文注释、@Override 补全、类级 Javadoc
- ACTIVE_BAR_IDS 纳入 blood，走统一排序通道（无特判代码）
- Hunger.shouldRender() 简化回归，移除 Vampirism 检测逻辑
- Blood.java 颜色语义对齐 vanilla 组（primary=主色）

### Fixed
- 血液栏出现在右侧顶端而非食物栏位置的问题
- 饱食度栏与血液栏同时渲染的问题
- 血液栏数值文字默认不显示的问题
- MountHealth.java 缩进自相矛盾 + 死字段
- Air.java 缩进自相矛盾 + 缺失空行
- Absorption.java 类型转换错误 + 缺失 @Override

## [1.1.0] - 2026-05-01

### Added
- **农夫乐事兼容**：检测滋养效果，食物栏图标层叠 + 金色条覆盖层
- **森罗物语:厨房兼容**：检测饱腹代偿效果，食物栏图标层叠 + 红色条覆盖层
- **多重效果图标层叠系统**：
  - 食物栏：基础图标 + 饥饿 + 滋养 + 饱腹代偿依次层叠露出 4px
  - 生命栏：基础图标 + 中毒 + 凋零 + 冻伤依次层叠露出 4px
  - 条覆盖层叠加：多个效果可同时叠加半透明色层
  - 侧边自适应：图标向远离条的方向延伸
  - 文字位置自动跟随图标末端

### Changed
- 布局排序从文本列表改为三态按钮（LEFT / RIGHT / HIDDEN）+ 排序优先级
- 数值显示格式从文本输入改为按钮选择器
- 新增 FarmersDelight 滋养覆盖层禁用开关（默认开启）
- 新增 `nourishment_bar_color` / `satiated_shield_bar_color` 颜色配置
- 闪烁时机优化：仅在数值变化时闪烁 2 tick 而非持续闪烁
- 效果图标闪烁同步规则精细化
- 修复文字位置「过度偏右」的双重偏移问题
- 补全缺失的 `show_food_preview` 本地化
- FarmersDelight 和 KaleidoscopeCookery 作为可选依赖加入开发环境
- compileOnly + runtimeOnly 双作用域，运行时可选加载

## [1.0.5] - 2026-04-30

### Changed
- 图标闪烁切换频率加快（每 2 tick），闪烁持续时间缩短（10 tick）

### Fixed
- 吸收条颜色不再随中毒/凋零/冰冻效果变化，始终使用统一配色
- 冻伤时颜色覆盖层消失的 bug 同步修复

## [1.0.4] - 2026-04-30

### Added
- 图标闪烁变种——生命值减少、饱食度减少、缺氧时图标在 normal/blinking 纹理间切换闪烁
- 7 个闪烁变种贴图（health/poison/wither/frozen/food/food_hunger/air 的 blinking 变种）

### Changed
- 闪烁机制从 alpha 透明度改为纹理替换（`ModUtils.drawIconWithFlash`）

### Fixed
- 生命值减少闪烁不再依赖 invulnerableTime，所有伤害类型均触发

## [1.0.3] - 2026-04-30

### Added
- 食物预览——手持食物时在饱食度/饱和度条上显示呼吸闪烁的预览增量条，叠加预览覆盖层
- 饥饿状态图标变种——饥饿效果时饱食度图标切换为暗绿色变种 (`food_hunger.png`)

### Changed
- 图标变种逻辑聚类到 `ModUtils.drawIconWithTexture`，统一 7 个状态栏图标绘制方法
- 状态栏数值文字下移 1 像素

### Fixed
- 颜色覆盖层超出容器边界——预览条/覆盖层均 clamp 在容器有效区域 `[xStart+2, xStart+79]` 内
- 预览覆盖层 y 坐标与容器顶部对齐，合并为统一覆盖层
- 饱食度/饱和度渲染条溢出容器——`Math.min(WIDTH, ...)` 溢出保护

## [1.0.2] - 2026-04-30

### Added
- **食物动态预览**：手持食物时在饱食度/饱和度条上以半透明色块预览吃下后恢复量（类 AppleSkin 风格），可通过 `show_food_preview` 配置开关

### Fixed
- **饱食度/饱和度渲染条溢出容器**：当其他 Mod 将饱食度/饱和度上限突破 20 后，条宽度不再超过容器背景边界
- **饱和度预览上限锁定为 20**：防止动态值异常导致预览越界

## [1.0.1] - 2026-04-30

### Fixed
- **译名修正**：配置界面中 `食物条` → `饱食度条`（`zh_cn.json`）
- **凋灵/中毒/冻伤图标**：等待提供正确的 PNG 文件后替换（搁置中）

### Changed
- **移除 YAML Config 死依赖**：`build.gradle` 中 `compileOnly` + `runtimeOnly` YAML Config 依赖已删除
- **删除 COMPAT 兼容模式**：全链路清理，涉及 7 个文件
  - `BarMode.java`：枚举仅保留 `OVERRIDE` / `DISABLED`
  - `EventHandler.java`：移除 COMPAT 偏移检测块
  - `HudRenderContext.java`：移除 compat 偏移字段与方法
  - `zh_cn.json` / `en_us.json`：移除 `bar_mode.compat` 条目及相关 tooltip 文案
  - `NeoForgeConfigBehaviorTest.java`：移除 COMPAT 语言键校验
  - `EventHandlerCancellationBehaviorTest.java`：移除 COMPAT 相关测试方法

## [1.0.0] - 2026-04-30

### Added
- **数值显示格式**：新增 `TextFormat` 枚举，支持 `仅当前值` / `当前值/最大值` / `百分比` 三种模式，通过配置注册与 `textHelper` 改造实现
- **覆盖层颜色可配置**：Health POISON/WITHER/FROZEN 覆盖层颜色从硬编码迁移至 `ConfigCache` 动态配置
- **特效图标切换**：`Health.renderIcon()` 根据中毒/凋灵/冻伤状态自动切换对应图标纹理
- **特效覆盖层渲染**：`Health.renderBar()` 补充 WITHER / FROZEN 覆盖层颜色叠加
- **纹理资源注册**：`BarIcons.java` 新增 `HEALTH_POISON` / `HEALTH_WITHER` / `HEALTH_FROZEN` 常量

### Changed
- **数字偏移调整**：状态栏数值上移 2 像素（`yStart - 1` → `yStart - 3`）
- **图标命名审查**：统一图标资源命名规范
- **聚合化配置评估**：配置系统聚合度评估与优化
- **清理冗余注释**：移除 `ClassicBarsConfig.java` 中 49 行多余的 `.comment()` 调用
- **纹理文件**：需用户自行放置对应 PNG 文件至 `textures/gui/icons/`
