# frp Android App

基于同仓 `frplib`（gomobile → AAR）的单模块 Android App。内核源码在 `frplib/`，构建产物为 `app/libs/frplib-universal.aar`（gitignore，由 `ci/build-frplib.sh` 生成）。

## 技术栈

```text
AGP 9.5.3 · Gradle 9.9.4 · Kotlin 2.4.21（AGP 内置，无 kotlin-android 插件）
COUI 2.3.0（coui-ui / coui-preference / coui-blur / coui-icons / coui-squircle / coui-nav）
Room 2.8.5 · DataStore 1.3.0 · WorkManager 2.12.0 · kotlinx.serialization 1.13.0
frp 内核 v0.72.1（gomobile 绑定）· tomlj 2.2.0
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
│     │  ├─ MainActivity.kt                # COUITheme 入口、系统栏、深链
│     │  ├─ LocaleController.kt            # 应用级语言包装
│     │  ├─ frp/                           # 内核接入：Bridge / RuntimeManager / Models / TomlValidator
│     │  ├─ data/                          # Room、DataStore、Repository、AppGraph、TLS 文件
│     │  ├─ runtime/                       # 前台服务、Worker、Receiver、权限、重试策略
│     │  └─ ui/                            # CouiBlur / CouiPage 骨架、AppNavigation、FrpUi、五个页面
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

## UI 规范（COUI 17 / ColorOS 17）

- 全部页面基于 COUI 2.3.0（`io.github.suqi8.coui.kmp`），不引入 Material 3 或 AndroidX Navigation。
- 主题：`COUITheme(controller = ThemeController(ColorSchemeMode.System))`，颜色只取 `COUITheme.colorScheme`，文字只取 `COUITheme.textStyles`，不写死 UI 色值。
- 页面骨架：`ui/CouiBlur.kt` + `ui/CouiPage.kt`（来自 `coui-app` 技能的页面配方）。
  `CouiPageScaffold` 负责折叠顶栏、顶栏凝光 `TopAppBarGlow`、页面 `layerBackdrop` 录制、弹层模糊桥接、滚动条与 Snackbar；
  `CouiPage` 是带 `LazyColumn` 的标准页，`CouiTabPage` 额外提供底部 `FloatingNavigationBar` 槽位与 `FloatingNavigationBarScrim` 渐隐。
- 布局节奏：设置/列表内容统一 `PreferenceCategory` + `Card(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp))` + `CardListGroup { item { … } }`，
  行组件使用 `SwitchPreference` / `ArrowPreference` / `BasicComponent` / `OverlayDropdownPreference` / `InputView` / `TextField`；
  不手画分割线、不给行图标额外加间距。
- 弹层：所有 `OverlayDialog` / `OverlayListPopup` 都位于 `Scaffold` 内容内；对话框放进页面的 `overlays = { … }`，按钮统一 `DialogButtonBar`，
  破坏性操作放 `neutral` 槽。`OverlayListPopup` 与触发按钮包在同一个 `Box` 内。
- 材质模糊：`CouiPageScaffold` 在 `Scaffold` 之上提供 `LocalPanelMaterialBlur`（与 `LocalPopupMaterialBlur` 共用页面 backdrop 的 provider），
  因此 `OverlayDialog` / `OverlayBottomSheet` 以及库内自带的列表、输入、下拉对话框都由 COUI 2.3.0 自动使用
  `MaterialBlurDefaults.dialog(isDark)` 的模糊面板与材质描边，页面不再手动传 `backgroundModifier`。
  `isRuntimeShaderSupported()` 为 false 或模糊被关闭时 provider 返回 null，COUI 自动回退为不透明面板与实心顶栏。`coui-blur` 声明 minSdk 33，App 保留 minSdk 24，
  通过 `tools:overrideLibrary` 合并并保证所有模糊调用都经过能力判断。
- 搜索：日志页的搜索框是 `TopAppBarSearchBar` + `rememberTopAppBarSearchState`，与顶栏联动；
  页面列表挂 `Modifier.topAppBarSearchContent`，搜索结果列表挂 `Modifier.topAppBarSearchResults`，不在页面内做静态过滤。
- 底部导航：`FloatingNavigationBar` 提供四个顶层入口，每个顶层页面在内容底部放 `FloatingNavigationBarScrim`，列表底部留出导航栏高度。
- 导航：`coui-nav` 的 `NavDisplay` + `rememberNavBackStack`，路由为 `@Serializable` 的 `Route`；编辑页开启左滑返回，系统返回手势由 `NavDisplay` 统一处理。
- 文案：UI 文案统一放在 Android 字符串资源 `res/values/strings.xml` 与 `res/values-zh-rCN/strings.xml`（纯 Android 工程使用 AGP 内置 Kotlin，
  Compose Resources 的 Gradle 资源生成只支持 KMP 工程，因此不启用 Compose Resources）；界面状态只保存 id / 索引 / 枚举，不保存展示文本。
- 图标：统一使用 `coui-icons` 的 `COUIIcons.*`，行内图标 `Modifier.size(24.dp)`，由行组件负责与标题的间距。
- 交互：删除配置、清空日志、删除私钥均使用 `OverlayDialog` + `DialogButtonBar` 二次确认；复制、TLS 导入/删除、校验结果通过 Snackbar 或 `TopTips` 反馈。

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
