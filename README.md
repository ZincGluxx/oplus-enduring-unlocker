# 长续航解锁 (EnduringUnlock)

让 OPPO ColorOS 的「设置 → 电池 → 视频长续航模式」支持**任意自选应用**的 LSPosed 模块。

官方入口只收录了抖音等少数白名单应用；本模块把选择权交还给用户：
内置主流视频应用置顶列表（红果短剧、快手、B站、爱奇艺、YouTube 等 20 个，
未安装自动隐藏），也可搜索添加任意已安装应用，勾选即生效。

> 仅在 OPPO Find X8s / ColorOS 16 (V16.1.0, Android 16) 实测通过。
> 理论兼容同引擎的 ColorOS 15/16 机型，混淆类名变化见下方「移植」。

## 使用

1. Root（KernelSU / Magisk）+ LSPosed
2. 安装 Release 中的 APK，在 LSPosed 中启用本模块，
   作用域勾选 **com.oplus.mediaturbo**（默认预选）
3. 打开模块 App 勾选应用；点「重启省电引擎」立即生效
4. 保持系统「视频长续航模式」总开关为开

修改选择后即时生效；未刷新时重启引擎或重新开关总开关即可。

## 构建

零 Gradle / 零第三方依赖，直接用 Android SDK 工具链：

```powershell
.\build.ps1
```

要求：`%LOCALAPPDATA%\Android\Sdk`（`platforms;android-36` +
`build-tools;36.0.0`）、JDK 17+、Python 3。产物 `EnduringUnlock-v3.0.apk`。

## 工作原理

视频长续航引擎为系统 priv-app **MediaTurbo**（com.oplus.mediaturbo）。
核心状态全部存于 Settings.Global：

| 键 | 含义 |
|---|---|
| `video_enduring_support` | 支持列表，格式 `pkg:1-pkg:0-…`；设置页仅显示其中**已安装**的应用 |
| `video_enduring_mode` | 总开关 0/1 |
| `video_enduring_userswitch` | 用户逐 app 覆盖开关 |

关键发现：引擎的 `MediaTurboSystemMonitor.a()` 会在服务启动 /
云配置(COSA)更新 / 应用注册时按「云控特征 + 策略解析」结果**重写**
support 列表——手工 `settings put` 数秒内即被抹掉，因此必须 Hook。

模块作用域仅 `com.oplus.mediaturbo` 进程：

- **H0/H1** `Settings$Global.getString/putString(video_enduring_support)`：
  读写双向合并用户启用集合，任何引擎重写都会被补回；
- **H2** `y7.f`(MediaTurboStrategyParser) 的 `m/l/k/c`
  （getPowerSwitch / getPowerSceneConfig / getPowerSaverPara /
  getEffectConfig）：把用户启用的应用别名成已收录应用
  （默认抖音 `com.ss.android.ugc.aweme`），完整继承其省电策略参数。

引擎分发不校验 assets 白名单（`white_list.txt` 仅为兜底数据），
会话注册亦无门槛，包名进入 support 列表即完整生效。
用户选择经模块 App 的 SharedPreferences 通过 LSPosed
XSharedPreferences 通道实时传入 Hook。

### 移植到其他版本

ROM 大版本更新可能改变混淆类名（`y7.f`、`x7.g`、
`Constants$PowerSwitchType` 等），届时调整
[`Config.java`](app/src/main/java/io/github/zincgluxx/oplusenduring/Config.java)
与 [`MainHook`](app/src/main/java/io/github/zincgluxx/oplusenduring/MainHook.java)
即可；H0/H1 不依赖混淆名，始终可用。logcat 过滤 `EnduringUnlock` 可诊断。

> **兼容性说明**：部分 LSPosed 重构版（混淆命名空间）的入口回调参数类型为
> callbacks 层的 `LoadPackageParam`，与官方 API 不同。模块已同时实现两种签名的
> `handleLoadPackage` 重载以双向兼容；若加载仍报 `AbstractMethodError`，
> 请把 LSPosed 日志中的期望签名贴到 issue。

## 项目结构

```
app/src/main/
├── AndroidManifest.xml          # xposed 元数据 + 作用域声明
├── assets/xposed_init           # hook 入口
├── res/                         # MD3 风格界面（纯框架实现，无依赖）
└── java/io/github/zincgluxx/oplusenduring/
    ├── Config.java              # 全部可调常量（目标包名/键名/置顶清单…）
    ├── MainHook.java            # Xposed 入口：H0/H1/H2
    ├── MainActivity.java        # 应用选择界面 + 引擎重启
    ├── AppListAdapter.java      # 分组列表适配器
    ├── AppItem.java             # 列表条目模型
    └── Shell.java               # root shell 封装（仅用于重启引擎）
```

## 免责声明

本项目仅修改设备本地配置以扩展厂商功能的适用范围，不绕过任何付费或安全机制；
随 ROM 更新可能失效。使用风险自负。

## License

[MIT](LICENSE)
