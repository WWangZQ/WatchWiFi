# WatchWifi — OPPO Watch 3 Pro 校园网 WPA2-Enterprise 配置工具

## 这是什么

一个最小化 Android App，专为 **OPPO Watch 3 Pro（ColorOS Watch / Android 11）** 设计。

手表原生 WiFi 设置只支持输入密码（WPA2-Personal），无法配置 EAP / 802.1X。
这个 App 通过 Android 的 `WifiNetworkSuggestion` API，向系统注册一个 WPA2-Enterprise 网络建议，
让手表能自动连接校园网等企业 WiFi。

---

## 环境准备

### 你需要

| 工具 | 说明 |
|------|------|
| **电脑** | Windows / macOS / Linux 均可 |
| **Android SDK** | 不需要完整 Android Studio，只需命令行工具 |
| **Java 17+** | 已安装在机器上即可（当前环境为 Java 21 ✓） |
| **adb** | Android Debug Bridge，用于侧载 APK 到手表 |
| **USB 数据线** | 连接手表和电脑 |

### 安装 Android SDK（如未安装）

1. 下载 Android SDK 命令行工具：
   https://developer.android.com/studio#command-line-tools-only

2. 解压到一个目录，例如 `C:\Android\Sdk\cmdline-tools\latest\`

3. 安装所需组件：
   ```bash
   sdkmanager "platforms;android-34" "build-tools;34.0.0" "platform-tools"
   ```

4. 接受许可证：
   ```bash
   sdkmanager --licenses
   ```

5. 编辑项目根目录的 `local.properties`，取消注释并填写你的 SDK 路径：
   ```
   sdk.dir=C:\\Android\\Sdk
   ```
   > 注意：路径分隔符用双反斜杠 `\\`

### 安装 adb（如未安装）

adb 随 Android SDK 的 `platform-tools` 包提供。安装 SDK 后：
```bash
# 将 platform-tools 目录加入系统 PATH
# Windows 示例：
set PATH=%PATH%;C:\Android\Sdk\platform-tools
```

验证：
```bash
adb version
```

### 放置 CA 证书（必需）

App 运行时会从 `app/src/main/assets/campus_ca.crt` 加载校园网 CA 证书。
**该证书属学校私有，不随仓库分发**（已在 `.gitignore` 中排除）。构建前请自行获取并放入：

```
app/src/main/assets/campus_ca.crt
```

> 证书通常可在学校网络中心 / 官网下载，或从已联网设备导出。

---

## 构建 APK

```bash
cd WatchRec
.\gradlew.bat assembleDebug        # Windows
# 或
./gradlew assembleDebug            # macOS / Linux
```

首次构建会自动下载 Gradle 8.4 发行包，请耐心等待。

构建成功后，APK 位于：
```
app\build\outputs\apk\debug\app-debug.apk
```

---

## 安装到手表

### 1. 开启手表的开发者模式

- 手表进入 **设置 → 关于手表 → 版本号**
- 连续点击 **版本号** 7 次，直到提示「已开启开发者模式」
- 返回 **设置 → 开发者选项**，开启 **USB 调试**

### 2. 连接手表

- 用 USB 线将手表连接到电脑
- 手表屏幕上弹出「允许 USB 调试」时，点击 **允许**

验证连接：
```bash
adb devices
```
应显示你的手表设备，状态为 `device`。

### 3. 安装 APK

```bash
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

- `-r` 表示覆盖安装（如果已存在）
- 安装成功后会显示 `Success`

---

## 使用方法

### 启动 App

- 在手表上找到并打开 **「校园网WiFi」** 应用

### 填写配置

| 字段 | 说明 | 示例 |
|------|------|------|
| **SSID** | 校园网 WiFi 名称（必须与路由器广播名完全一致） | `eduroam` |
| **身份** | 学号或用户名（通常带域名后缀） | `20210001@university.edu.cn` |
| **密码** | 对应密码 | `your_password` |
| **匿名身份** | 可选，留空不设置；部分学校要求填 `anonymous@domain` | `anonymous@university.edu.cn` |
| **EAP 方法** | 下拉选择，默认 `PEAP` | 保持默认即可 |
| **Phase 2** | 下拉选择，默认 `MSCHAPV2` | 保持默认即可 |
| **验证服务端证书** | 默认关闭（不验证） | 保持关闭 |

### 点击「应用」

App 会：
1. 请求定位权限（首次使用时），请在弹窗中点击 **允许**
2. 将配置提交给系统
3. 在下方状态区显示操作结果
4. 系统会自动尝试连接该网络

### 查看结果

- 状态区会显示每一步的执行结果和时间戳
- 「当前已连接」行显示手表当前连接的 WiFi 名称
- 如果连接成功，会通过广播收到通知并追加提示

### 首次连接时的系统弹窗

> Android 11 上，系统可能会弹出一个一次性确认对话框，询问是否允许该 App 建议网络连接。
> 请点击 **「允许」**。此后不会再弹出。

---

## 常见问题

### Q: 提示「内部错误」或「应用未被允许」

手表系统可能限制了第三方 App 的 WiFi 建议权限。尝试：
- 确保手表已开启开发者模式
- 重启手表后再试

### Q: 状态显示成功但连不上

- 确认 SSID 与路由器实际广播名完全一致（区分大小写）
- 确认用户名格式正确（是否需要 `@域名` 后缀）
- 确认 EAP 方法和 Phase 2 认证与学校服务器匹配
- 手表需要在 WiFi 信号范围内

### Q: 提示需要定位权限

- App 需要 `ACCESS_FINE_LOCATION` 权限才能扫描和配置 WiFi
- 在手表的 **设置 → 应用管理 → 校园网WiFi → 权限** 中手动开启定位权限

### Q: 校园网需要验证 CA 证书

- 目前「验证服务端证书」开关已预留，但 CA 证书加载尚未实现
- 建议先关闭证书验证（大多数校园网兼容此模式）
- 如确需验证，后续版本会支持从文件加载 CA 证书

### Q: 重新配置怎么办

- 直接修改字段后再次点击「应用」即可
- App 会先清除自己之前注册的所有建议，再添加新的

### Q: 如何卸载

```bash
adb uninstall com.willy.watchwifi
```

---

## 技术细节

| 项目 | 值 |
|------|----|
| 包名 | `com.willy.watchwifi` |
| 最低 SDK | 29（Android 10） |
| 目标 SDK | 30（Android 11） |
| 编译 SDK | 34 |
| 语言 | 纯 Kotlin，无 NDK / native 库 |
| API 方式 | `WifiNetworkSuggestion` + `WifiEnterpriseConfig`（Android 10+ 推荐） |
| 权限 | `CHANGE_WIFI_STATE` / `ACCESS_WIFI_STATE` / `ACCESS_FINE_LOCATION` |
| 架构 | 单 Activity，XML 布局 |

---

## 文件清单

```
WatchRec/
├── README.md                          ← 本文档
├── build.gradle.kts                   ← 根构建脚本
├── settings.gradle.kts
├── gradle.properties
├── local.properties                   ← SDK 路径配置
├── gradlew / gradlew.bat             ← Gradle 包装器
├── gradle/wrapper/
│   ├── gradle-wrapper.jar
│   └── gradle-wrapper.properties
└── app/
    ├── build.gradle.kts               ← 应用构建脚本
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/willy/watchwifi/
        │   └── MainActivity.kt        ← 唯一的源码文件
        └── res/
            ├── layout/activity_main.xml
            └── values/
                ├── strings.xml
                └── themes.xml
```
