# frp Android App

基于同仓 `frplib`（gomobile → AAR）的单模块 Android App。内核源码在 `frplib/`，构建产物为 `app/libs/frplib-universal.aar`（gitignore，由 `ci/build-frplib.sh` 生成）。

## 技术栈

```text
AGP 9.5.3 · Gradle 9.9.4 · Kotlin 2.3.21（AGP 内置，无 kotlin-android 插件）
Compose BOM 2026.12.00 · material3 1.5.0（M3 Expressive）
Room 2.8.5 · DataStore 1.3.0 · WorkManager 2.12.0 · Navigation 2.10.2
frp 内核 v0.72.1（gomobile 绑定）· tomlj 2.2.0 · material-kolor 5.0.1
```

## 项目结构

```text
frp-android/
├─ .github/workflows/android-release.yml   # gomobile 构建 AAR → 签名 Release APK → 发布
├─ frplib/                                 # Go 内核封装，与 App 同仓
│  ├─ go.mod / go.sum                      # 锁定上游 fatedier/frp 版本
│  └─ core.go / client.go / server.go / instance.go / temp.go / log.go / error.go
├─ app/                                    # 唯一 Android 模块
│  ├─ build.gradle.kts                     # 依赖、ABI splits、签名、R8
│  ├─ libs/                                # frplib-universal.aar（gitignore）
│  └─ src/
│     ├─ main/AndroidManifest.xml          # 权限、Activity、前台服务、开机接收器
│     ├─ main/java/com/sky22333/frpandroid/
│     │  ├─ FrpAndroidApplication.kt       # 恢复自启、日志清理、网络监听
│     │  ├─ MainActivity.kt                # Compose 入口、导航、系统栏
│     │  ├─ LocaleController.kt            # 应用级语言包装
│     │  ├─ frp/                           # 内核接入：Bridge / RuntimeManager / Models / TomlValidator
│     │  ├─ data/                          # Room、DataStore、Repository、AppGraph、TLS 文件
│     │  ├─ runtime/                       # 前台服务、Worker、Receiver、权限、重试策略
│     │  └─ ui/                            # Theme、通用组件、五个页面
│     ├─ main/res/                         # 中英文字符串、图标、备份规则
│     └─ test/java/…                       # JVM 单元测试
├─ ci/                                     # build-frplib / validate-frplib / collect-apks
├─ docs/                                   # 本文档与预览图
└─ gradle/libs.versions.toml               # 版本目录
```

包结构即分层：`ui → data → frp`，`runtime` 横向依赖 `data`。单模块下不再有 Gradle 层面的架构约束，改由包依赖方向保证。

## 目标

- 同仓构建 `frplib` AAR，无需手写 JNI、无需外仓下载。
- 支持官方 `frpc.toml` / `frps.toml`，单实例与多实例。
- 支持启动、停止、Reload、StopAll，日志回调与查看，配置导入编辑。
- 支持为配置导入 frp 传输层 TLS 文件。
- 前台服务常驻通知，用户可开启开机自启。
- M3 Expressive UI：颜色跟随系统动态取色（壁纸），跟随系统深色模式，中英文切换。
- 不承诺绕过系统限制，不做隐藏通知和后台静默保活。

包名 `com.sky22333.frpandroid`，应用名 `frp-android`。

## Android 版本策略

```text
minSdk: 24
targetSdk: 37
compileSdk: 37
```

## 权限、API 与保活策略

已使用权限：`INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`、`ACCESS_LOCAL_NETWORK`（API 37）、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`、`WAKE_LOCK`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`。

主要 API：`ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_SPECIAL_USE)`、`ConnectivityManager.NetworkCallback`、`PowerManager.PARTIAL_WAKE_LOCK`、`WifiManager.WifiLock`、`WorkManager`、`ActivityResultContracts.OpenDocument`。

保活策略：

- 存在运行中或停止中的活动实例时使用前台服务和可见通知；无活动实例时退出前台服务。
- 网络恢复后尝试恢复可恢复实例；失败重试使用 WorkManager、网络约束和有上限退避。
- 用户开启开机自启后，通过开机广播恢复自动启动配置。
- 用户可手动忽略电池优化，不强制、不反复弹窗。
- 息屏保活增强默认关闭；开启后仅在息屏且存在活动实例时持有 WakeLock，默认网络为 Wi-Fi 时同时持有 WifiLock。
- 不承诺绕过用户强制停止、系统或厂商后台限制。

## 性能要求

- 冷启动首屏目标小于 1.5 秒。
- 首页只加载实例摘要，不加载完整日志。
- frplib 调用放在 `Dispatchers.IO`。
- 日志固定大小内存缓存（1000 条），批量写入数据库。
- 日志页面展示当前筛选条件下最近 150 条。
- 设置页内核版本仅在用户点击时查询，不在进入页面时触发 native 调用。
- Compose 列表使用稳定 key；不在 Composable 内创建重对象。
- 无运行实例时停止前台服务。
- 默认不使用 WakeLock。
- 不在主线程读写文件、数据库或调用 frplib。
- 不在 Service 中保存 Activity / Context 引用。
- 所有 callback 注册必须有明确生命周期。

建议限制：

```text
内存日志：最近 1000 条
日志保留：7 天或最近 100000 条
失败自动重试：默认关闭
网络变化重连：使用退避策略
息屏保活：默认关闭
重试间隔：10s / 30s / 1min / 2min / 5min，之后最多每 10 分钟一次
```

## UI 规范（M3 Expressive）

- 主题使用 `MaterialExpressiveTheme` + `MotionScheme.expressive()`，并显式传入 8 级形状阶梯 `FrpShapes`（8/12/18/26/32/36/44/52）。
  Compose 默认的 `Shapes` 仍是 M3 的 4/8/12/16/28，不覆盖就只是"配了 M3E 主题的 M3 界面"。
- 排版直接用 Material3 的 15 个 `*Emphasized` 槽位（`titleMediumEmphasized`、`displayMediumEmphasized`…），
  不再自己 copy 字重造一套"强调字阶"。
- **只用官方组件，不拿 MD3 现画 M3E 的样子**。当前用到的 M3E 组件：
  `HorizontalFloatingToolbar`（底部浮动胶囊导航）、`FloatingActionButtonMenu` + `ToggleFloatingActionButton` + `FloatingActionButtonMenuItem`（新建菜单）、
  `SegmentedListItem` + `ListItemDefaults.segmentedShapes`（配置与设置列表）、
  `MediumFlexibleTopAppBar` / `LargeFlexibleTopAppBar`、`SingleChoiceSegmentedButtonRow`、`LoadingIndicator`、`MaterialShapes.toShape()`、
  `MenuDefaults`（菜单分组）。
- 形状一律引用 `MaterialTheme.shapes.*`：卡片 `medium`（18dp）、弹窗/大容器 `extraLarge`（36dp）、输入框与行首图形 `small`（12dp）。
  页面里不再出现 `RoundedCornerShape`。
- 分段列表组内留 `Spacing.SegmentGap`（2dp），首尾圆角交给 `segmentedShapes(index, count)`。0 间隙会让中间行退化成一整块灰面，失去分段语义。
- 应用栏固定在滚动容器外，由 `scrollBehavior` 驱动折叠（不在 LazyColumn 里当 item，否则折叠时机和内容错位）。
- 底部导航是浮起胶囊：`HorizontalFloatingToolbar` 容器色 `surfaceContainerHigh` + 80% 不透明度 + 1dp `outlineVariant` 描边，
  选中项是 40dp 实心圆 + `primary`，图标 21→24dp 过渡。NavHost 不为胶囊、也不为导航栏留位，
  内容一路铺到屏幕底，滚动时从胶囊和三键导航键后面穿过；各页列表底部留 `Spacing.FloatingClearance`（96dp），
  保证最后一项能滚出胶囊。编辑页是表单，底部改用 `safeDrawing` 让开导航栏与键盘（不穿透）。
  配置页 FAB 自己加 `navigationBarsPadding`，保持与胶囊的间距不变。
  Compose 没有官方背景模糊 API，所以是"半透明"而非真正的磨砂；要真磨砂需引第三方 backdrop 库。
  胶囊距底 16dp，配置页 FAB 用同一净空上移；底栏在编辑页隐藏。
  首页/配置/设置用 medium/large flexible，编辑与日志用 small。
- 动效只从 `FrpMotion` 取：spatial 管位移/尺寸/形状（可回弹），effects 管颜色/透明度（不过冲）。
  页面里不写 `tween(时长)`；唯一的例外是顶层 fade-through，它需要精确的 90/210ms 节奏。
- 卡片内边距 16dp、卡间距 8dp、行内元素 12dp、分组间 24dp，全部来自 `Spacing`，不再有散落 magic number。
- 强调色只出现在「运行中」与主操作：hero 容器固定 `surfaceContainerLow` + 1dp `outlineVariant` 描边
  （`surfaceContainerHighest` 是 surface 阶梯里最深的一档，放在页面最上方会比正文和导航栏都重，壁纸取色一深就突兀），
  彩色只落在 6dp 的仪表环和主按钮上（浅色主题下 surface 各级明度差只有 1–2 L*，纯色块撑不起层级）；
  分组标题等结构性文本用 `onSurfaceVariant`。
- 胶囊随滚动收起/展开：`NestedScrollConnection.onPostScroll` 只认 `consumed.y`——内容真的滚了才切换，
  首页这种不足一屏的页面拖动不会误收起。累积的是**净位移**，不是连续同向位移：快速滑动时单帧位移本身带正负抖动，
  「一有反向就清零」会被反复打断，滑很久也够不到阈值。收起要净下滑 12dp、展开要净上滑 8dp，
  滞回差避免临界点来回闪；不按 `source` 过滤，快速轻扫的位移大多落在 fling 里，漏掉就永远收不起来。换页重置为可见。
  胶囊是浮层，收起走 `AnimatedVisibility` 的位移 + 淡出，不牵动内容布局；
  列表底部 `FloatingClearance` 固定不变，否则收起时 padding 变小会让滚动位置跳动。

- 系统栏（状态栏与三键导航）一律透明：`SystemBarStyle.auto(0, 0)` 关掉遮罩，再显式把
  `navigationBarColor` 清成透明——该 setter 虽已废弃，仍决定三键导航栏的底色，OEM 上尤其不能省；
  `enableEdgeToEdge` 自己会把 `isNavigationBarContrastEnforced` 重新打开，所以关遮罩必须排在它后面。
  `Surface` 铺满窗口，栏区直接透出页面底色。不这样做时系统会在三键导航区叠一层对比度遮罩，
  页面底部出现一条比正文更深/更浅的带，切页时还会因底色不同而跳变。
  这套设置只在暗色切换时才重跑（`DisposableEffect(darkMode)`），不随每次重组反复写系统栏。
  深色模式还要 `values-night` 把窗口底色换成 Dark，否则首帧或未覆盖区域仍会露白。
  API 24–28 的三键导航由系统强制半透明黑，平台层面移不掉。

- **颜色完全跟随系统动态取色**（`dynamicLightColorScheme` / `dynamicDarkColorScheme`），App 不提供任何配色选项。
  API 24–30 没有系统取色能力，退回 `lightColorScheme()` / `darkColorScheme()` 基线。
  教训：自己维护种子色+色板时，TonalSpot 会把种子彩度砍掉一大截（#5646D6 → #5C5987），
  而 `Fidelity`/`Vibrant` 又会让浅色主题的 `primaryContainer` 变成深色块、与官方组件的容器假设冲突；
  再加上一大块 `primaryContainer` 色面压过内容，最终就是"整页一块一块的紫"。现在不留任何色值常量。
- 状态在列表里用 `StatusLine`（6dp 圆点 + `labelMedium`），不用带底色的胶囊：胶囊的面积和重量仅次于标题，
  会把"运行中"这种低信息量的文字做成色块。
- 环形仪表（`CircularProgressIndicator` + `progress = {}`）只承担"几个在跑 / 一共几个"一个信息，环用 `primary`，数字用 `onPrimaryContainer`。
- 页面级操作（日志的暂停/复制/清空）放 `TopAppBar` 的 `actions`，扁平图标按钮，不套浮动容器：
  日志是全屏文本流，底部再压一个浮起胶囊等于在正文上盖一块色板。暂停态只靠图标（PlayArrow）与 `primary` 染色表达。
  `HorizontalFloatingToolbar` 在紧凑屏上只适合少量控件且内容需要浮层的场景，本项目当前没有这种页面。
- 页面区域色固定：内容区 `surface`，底部导航 `surfaceContainer`，日志流 `surfaceContainerLowest`，跨断点不换角色。
- 顶层导航用 fade-through（退出 90ms → 进入 210ms，带 1/32 屏高的上浮）。
  不再做 shared bounds：它与 fade-through 同时作用于同一次跳转，两个动画都在改尺寸和位置，观感是"抖一下"。
- 菜单必须锚在触发元素上：`AnchorMenu` 把 trigger 与 `DropdownMenu` 关在同一个 Box 里。
  直接放进整行 Box，菜单会从行的左上角长出来并盖住下一行。
- 文本输入统一走 `FrpTextField`（12dp 圆角、`bodyLarge`、可选等宽），不在页面里各写一遍 `OutlinedTextField`。
- 输入区必须 `imePadding()`，否则键盘会盖住滚动区底部。
- 编辑页主操作在应用栏右上角，用 `TextButton` 而不是图标："保存"与"保存并重启"没有能互相区分的图标。
  实例运行时主操作为"保存并重启"，"仅保存"收进溢出菜单；未运行时只有一个"保存"。
  不做固定底部操作条：全 App 只有它需要一条实心底栏，会与"内容铺满 + 单一浮层"的其余页面割裂。
- 破坏性操作（删除配置、删除私钥）弹窗的确认按钮用 `error` 色，与"取消"区分权重。
- 抽象装饰形状只用于图像类元素（空状态底座），不放在文本容器上；hero 时刻全局不超过两处。

## 性能约束

- 列表一律 `LazyColumn` + `items/itemsIndexed(key, contentType)`；`Profiles` 不再把整组塞进一个 `item`，行数增长时保持虚拟化。
- 日志流不做逐条 `animateItem()`，追加时用 `scrollToItem` 瞬时定位，避免动画互相打断。
- 主题只订阅 `themeSeedColor`（`map{}.distinctUntilChanged()`），任何其它设置项变动不重建整棵 UI。
- 高频构建的选项列表用 `remember` 缓存，避免每次重组重新分配。
- 日志写入走 `Channel(DROP_OLDEST)` + 750ms/100 条批量；`logs` 表按 time/level/type/instanceId 建索引。

## 开发规范

- 所有 AAR 调用集中在 `frp` 包。
- 所有 Service/Receiver 逻辑集中在 `runtime` 包。
- UI 通过 Repository 暴露的 Flow 或 ViewModel state 消费数据。
- 错误码和错误消息分开解析。
- 敏感字段不写入日志。
- TLS 文件通过系统文件选择器导入到配置专属应用私有目录，不保存 URI、私钥内容或额外数据库状态。
  入口只有编辑页应用栏的一个锁图标（已导入任一文件时用 `primary` 点亮），三个角色的导入、复制路径、删除都在弹出的对话框里：
  编辑页正文只承载"名称 + TOML"，再铺一张 TLS 卡片会让下半屏长期空着一半。
  对话框每行一个角色，行尾只放当前状态可用的动作（未导入 → `+`，已导入 → 复制 + 删除），点击行本身即导入/替换。
- TOML 始终是唯一配置来源。
- TLS 文件目录排除 Android 云备份和设备迁移。
- 新依赖必须说明用途；版本放 Version Catalog；Compose 使用 BOM。
- 不使用即将弃用或已废弃的 Android API。

弃用规避：

- 使用 Activity Result API，不用 `startActivityForResult`。
- 使用 Storage Access Framework 或 MediaStore，不直读写外部存储。
- 通知走 `NotificationCompat` 与 channel。
- 使用 Coroutine / WorkManager，不用 AsyncTask。
- 使用 Flow / repository state，不用 LocalBroadcastManager。
- 不使用 Material 2 组件作为主 UI。

旧版本兼容：

- Android 13 以下不请求 `POST_NOTIFICATIONS`。
- Android 13+ 首次启动前台服务前引导通知权限。
- Android 14+ 声明并校验前台服务类型。
- API 37+ 请求 `ACCESS_LOCAL_NETWORK`。
- Android 12+ 处理后台启动前台服务限制。
- 开机自启失败时记录 pendingStart，用户打开 App 后提示恢复。

## 维护规范

- 功能必须完整闭环、生产可用，不以实验或临时代码为交付目标。
- 实现直击需求根因，优先复用现有结构与组件。
- 不堆砌兜底逻辑，不用大量分支掩盖不清晰的状态设计。
- 代码量保持必要且最少；引入新实现时同步删除被替代的旧实现与旧文案。
- 不保留死代码、过时注释、废弃开关和无人使用的兼容层。
- 开发前先读现有源码、docs 与依赖真实 API；不凭猜测实现。
- 设计、文档、代码、测试必须描述同一个真实行为。

## 发布前检查

```text
官方 frpc.toml 启动
官方 frps.toml 启动
重复 Start 返回 ALREADY_RUNNING
重复 Stop no-op
错误 TOML 返回 INVALID_TOML
Reload 错误 TOML 不停止旧实例
StopAll 能停止全部实例
日志能回调到 App
通知能停止全部
开机自启失败时提示正确
Android 低版本 smoke test
Android 14+ 前台服务类型检查
深色 / 浅色主题与中英文切换
```

## 资料来源

- Material 3 Expressive：<https://m3.material.io/blog/building-with-m3-expressive>
- Material 3 Compose：<https://developer.android.com/develop/ui/compose/designsystems/material3>
- Foreground service types：<https://developer.android.com/develop/background-work/services/fgs/service-types>
- Android 15 behavior changes：<https://developer.android.com/about/versions/15/behavior-changes-15>
- Notification runtime permission：<https://developer.android.com/develop/ui/views/notifications/notification-permission>
- Android Gradle Plugin release notes：<https://developer.android.com/build/releases/gradle-plugin>
