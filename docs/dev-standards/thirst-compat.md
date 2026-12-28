# 口渴模组兼容层（Thirst compat）

面向维护者：改动这一层前先读本文，新增/退役第三方口渴模组按第 4、5 节操作即可。

## 1. 为什么不能按 modid 判断

| 模组 | modid | 包根 |
| --- | --- | --- |
| Tough As Nails | `toughasnails` | `toughasnails.api.thirst` |
| Thirst Was Taken (TWT) | `thirst` | `dev.ghen.thirst` |
| Thirst Was Reclaimed (TWR) | `thirst` | `cn.mlus.thirst` |
| Thirst Was Taken 2 (TWT2) | `thirstwastaken2` | `com.thirstwastaken2.api` |

TWT 与 TWR **共用 modid `thirst`**，所以 `ModList.isLoaded("thirst")` 无法区分两者，也无法说明该模组是否真的提供了我们调用的 API。TWT2 虽然使用独立 modid，但同样可能缺装或版本过旧，判断一律走类探测（`ThirstSource.isClassPresent`）。

2026-09 之后 TWT 已停更，官方声明后续只更新 TWR——TWT 适配器属于过渡资产，退役计划见第 5 节。TWT2 是另一个作者的新口渴模组，提供独立的公开 API（`ThirstApi`），与 TWT/TWR 不同 modid，理论上可与它们共存。

## 2. 目录结构

全部相关文件都在 `tfar.classicbar.impl.overlays.mod`——该目录被 `CompatQuarantineBehaviorTest` 视为隔离区（`src/main/java` 下唯一豁免第三方类型扫描的地方），口渴适配器只能放这里；其它兼容层（如 EnigmaticLegacy+）统一走 `compat/ModCompat.java` 封装：

| 文件 | 职责 |
| --- | --- |
| `Thirst.java` | overlay 主体：注册 id `thirst_level`、渲染、配色、图标。**不得出现任何第三方类型** |
| `ThirstSource.java` | 适配器契约：`id()` / `isPresent()` / `read(Player)` / `previewDrink(ItemStack)` |
| `ThirstData.java` | 跨模组归一化的数据 record（`thirst` / `hydration` / `exhaustion`） |
| `ThirstSources.java` | 探测 + 缓存 + 失败留痕，决定用哪个适配器 |
| `ThirstTakenSource.java` | TWT 适配器（`dev.ghen.thirst.*`） |
| `ThirstReclaimedSource.java` | TWR 适配器（`cn.mlus.thirst.*`） |
| `ThirstTaken2Source.java` | TWT2 适配器（`com.thirstwastaken2.api.ThirstApi`：`isEnabled` / `thirst` / `quenched` / `thirstValues`） |
| `ToughAsNailsSource.java` | TAN 适配器（编译期依赖，无饮品预览 API） |

不随模组变化、**不要顺手重命名**的稳定契约：overlay id `thirst_level`、配置键 `bars.thirst_level.*`
与 `general.hydration_bar_color` / `general.thirst_bar_color`、图标常量 `BarIcons.THIRST*`、
语言键 `classicbar.config.bars.thirst_level.*`。

## 3. 选择规则与失败处理

`ThirstSources.current()` 首次调用时按 `CANDIDATES` 顺序取第一个 `isPresent()` 为真的适配器，结果缓存：

1. `ToughAsNailsSource`（历史优先级最高）
2. `ThirstTaken2Source`（独立 modid，仍在维护；与旧 TWT 共存时优先）
3. `ThirstTakenSource`
4. `ThirstReclaimedSource`

失败处理：

- 探测用 `Class.forName(name, false, loader)`，**不初始化**上游类：上游的静态字段会读配置文件，构造期触发初始化不安全。
- `ClassNotFoundException` 视为"没装"，不报日志；类在、但链接失败（版本不符/缺传递依赖）才 warn。
- `read` / `previewDrink` 的异常由适配器捕获并 `noteOnce` 报一次（同一来源只报一次），随后按"无口渴系统"降级。
  这条日志是上游签名漂移的唯一信号，不要重新改回完全静默的 `catch`。
- `ModList` 里装着 `thirst` / `thirstwastaken2` / `toughasnails` 却没有任何适配器匹配时，启动日志会给出明确 warn。
- TWT2 原生 HUD 是独立层 `thirstwastaken2:thirst_bar`（挂在原版 `FOOD_LEVEL` 之后、按 `Gui.rightHeight` 排布）。当 ClassicBar 口渴条生效时，`EventHandler.disableVanillaLayers` 会按 `resolveOverlayRenderState("thirst_level", player)` 取消该层，避免它在原版食物条位置与 ClassicBar 自身的条重叠；若 ClassicBar 口渴条被设为 DISABLED / HIDDEN，则不取消，原生口渴条照常显示。

## 4. 新增一个口渴适配器

1. 新建 `XxxSource.java`，`implements ThirstSource`：类引用只写该模组的 FQN，`read` / `previewDrink` 里做 null 判断与异常捕获。
2. 按优先级把实例插入 `ThirstSources.CANDIDATES`（TAN 固定第一；新增模组一般放在 TAN 之后、旧 `thirst` 组之前）。
3. `gradle/libs.versions.toml` 加版本与坐标，`build.gradle` 加 `compileOnly`（多个口渴 jar 同时 `runtimeOnly` 会形成多套口渴系统，一次只挂一个）。
4. 新模组 modid 不在 `thirst` / `thirstwastaken2` / `toughasnails` 里时，要在 `ModOverlays.register()` 的注册条件与 `ThirstSources.resolveCandidates()` 的 warn 判断里补上。
5. 上游若注册了自己的 HUD 层，在 `EventHandler.disableVanillaLayers` 里按 `shouldCancelIndependentVanillaLayer(resolveOverlayRenderState("thirst_level", player))` 取消（参考 TWT2 的 `thirstwastaken2:thirst_bar`），确保 ClassicBar 关闭或隐藏口渴条时原生条能恢复。
6. 语言键：只有品牌名需要调整时改 `classicbar.config.mod_support.*`，并同步 `ClassicBarLangProvider`（DataGen 源）与 `assets/classicbar/lang/*.json`；同步更新 `Thirst.java` 的 javadoc 列表与 `neoforge.mods.toml` 的可选依赖。
7. 不需要动 `Thirst.java` 的渲染逻辑、配置系统与图标资源；补源码级测试断言新适配器、顺序与原生层取消。

## 5. 退役 Thirst Was Taken

1. 删除 `ThirstTakenSource.java` 与 `ThirstSources.CANDIDATES` 中的对应项。
2. 删除 `gradle/libs.versions.toml` 的 `thirst-was-taken` 版本/坐标与 `build.gradle` 的对应行。
3. `neoforge.mods.toml` 的 `modId="thirst"` 可选依赖块**保留**（TWR 仍用它）。
4. 文案若已无 TWT 用户，可把 `classicbar.config.mod_support.thirst.*` 收窄为 TWR 品牌名。

## 6. 开发运行时切换

- `compileOnly` 同时挂 TWT、TWR 与 TWT2 三个 jar（modid / 包根不冲突），开发运行时 `runtimeOnly` 只留一个口渴模组；当前挂的是 TWT2。
- 要实测 TWT：把 `build.gradle` 里的 `runtimeOnly libs.thirst.was.taken2` 换成 `runtimeOnly libs.thirst.was.taken`。
- 要实测 TWR：换成 `runtimeOnly libs.thirst.was.reclaimed`（TWR 与 TWT 共用 modid `thirst`，FML 检测到重复 modid 会拒绝启动）。
- 依赖坐标（Modrinth Maven）：TWT `thirst-was-taken` / `YqPoqXIx`；TWR 项目 id `B9HAFlgU` / 版本 id `Y7Tm4V7W`（`1.21.1-3.0.6`）；TWT2 项目 slug `thirst-was-taken-2` / 版本 id `a8f0wgN9`（`1.13.0+1.21.1-neoforge`）。
- **TWT2 要求 NeoForge `[21.1.262,)`**：`neo_version` 已从 21.1.248 提升到 21.1.262；用更低版本启动时 FML 会直接拒绝加载 TWT2。

## 7. 已知缺口（本次未处理）

- `mod_support.thirst.enabled` 注册了但没有读取点，开关当前不生效。
- `Hunger.shouldRender()` 没有排除口渴条，口渴条与食物条可能同屏（原计划要求的互斥未落地）。
- `ThirstData.exhaustion` 读出后无人消费，`show_thirst_exhaustion_overlay` 无渲染点。
- `Thirst.renderBar` 直读 `ClassicBarsConfig.showHydrationBar` 而未走 `ConfigCache`，与热重载语义不一致。
- TWT2 的减益是自定义效果（如 `parched` / `upset_stomach`），口渴条减益配色目前只认原版 `HUNGER` / `POISON`，未映射 TWT2 效果。

## 8. 发版状态

- `1.5.6` 已发布（Modrinth `1.21.1-1.5.6`）：Thirst Was Reclaimed 支持（#2）。
- `1.5.7` 已发布（Modrinth `1.21.1-1.5.7`，version id `l7XDXgc9`；GitHub Release `v1.5.7`）：Thirst Was Taken 2 支持（#4）。已完成：

1. `libs.versions.toml` 的 `mod_version` bump 到 `1.5.7`（CurseForge 未发布，不更新 `release-curseforce.md`）。
2. `docs/release/release-modrinth.md` 的 Mod Compatibility 列表补 `Thirst Was Reclaimed` 与 `Thirst Was Taken 2`，“Why Download” 段的模组计数 seven → eight。
3. `CHANGELOG.md` 新增 v1.5.7 小节（v1.5.6 历史小节保持已发布内容不变）。
4. 新增 `.github/workflows/release.yml`（对齐模板仓库 CI 发布标准）：推送 `v*` tag 或手动触发（`workflow_dispatch` 带 `tag`、`dry_run` 两个输入，`dry_run` 默认 `true` 仅预演），校验 tag 与 `mod_version` 一致后构建并断言产物，从 `CHANGELOG.md` 提取当版段落（缺失时回退到 git log），依次发布 Modrinth 项目 `FhdcxNf6`（`mc-publish`，需要仓库 secret `MODRINTH_TOKEN`）与 GitHub Release（内置 `GITHUB_TOKEN`）；`.github/workflows/build.yml` 同步为模板的普通构建工作流（PR/push 触发、JDK 21 temurin、产物断言）。
5. ⏳ 未完成：**运行时复验**——按第 6 节在 TWT2 / TWR / TWT 之间切换 `runtimeOnly` 后进游戏确认口渴条 / 水合子条 / 饮品预览 / 原生层隐藏；运行时适配器选择目前无自动化覆盖。

后续发版沿用同一规则：先 bump `mod_version`，再同步 release 文档与 CHANGELOG，提交后打 `v<mod_version>` tag 即可由发布工作流上传 Modrinth 并创建 GitHub Release；不要向已发布版本的说明里补写未发布功能，否则会与线上构件不一致。
