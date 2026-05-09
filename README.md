# voicet — CIMO 离线语音采集终检

面向 CIMO 生产环境与通用 Android 设备的语音采集与离线识别应用。  
已完成「在线 ASR → 离线 Vosk ASR」迁移，支持 `standard` 与 `cimo` 双产品风味（product flavors）构建。

---

## 1. 环境要求

| 项 | 版本 |
|----|------|
| JDK | 17+（推荐与 CI 一致：17 或 21） |
| Gradle Wrapper | 8.7（仓库内置，勿手改 `distributionUrl` 除非团队统一升级） |
| Android Gradle Plugin | 见 `gradle/libs.versions.toml` → `[versions].agp` |
| Android SDK | compileSdk / targetSdk 34（见 `app/build.gradle`） |

### 1.1 本地路径

- **JAVA_HOME**：指向 JDK 根目录（不是 `.exe` 安装包）。
- **Android SDK**：`local.properties` 中 `sdk.dir=...`（可将根目录 `local.properties.example` 复制为 `local.properties` 后修改）。  
  **CI/CD**：设置环境变量 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT` 指向 SDK 根目录；Gradle 与多数 CI 模板会自动识别。

---

## 2. 构建与依赖管理

### 2.1 一键构建

在项目根目录执行：

| 产物 | 命令 |
|------|------|
| 全部 Debug 变体 | `.\gradlew.bat assembleDebug` |
| 仅 standard Debug | `.\gradlew.bat :app:assembleStandardDebug` |
| 仅 cimo Debug | `.\gradlew.bat :app:assembleCimoDebug` |
| Release（需 optional `keystore.properties`） | `.\gradlew.bat assembleStandardRelease` / `assembleCimoRelease` |

APK 输出：`app/build/outputs/apk/<flavor>/<buildType>/`

### 2.2 依赖版本单一来源

第三方库与测试依赖的版本集中在 **`gradle/libs.versions.toml`**。  
Android Gradle Plugin 版本与其中 `[versions].agp` 对齐，通过**根目录** `build.gradle` 的 `buildscript` classpath 注入；`app` 模块使用 `plugins { id 'com.android.application' }`（不在子模块重复写版本号，避免与 classpath 冲突）。

### 2.3 仓库与 CI 稳定性

- 依赖解析统一由 **`settings.gradle`** 的 `dependencyResolutionManagement` 管理：`google()` + `mavenCentral()`，`repositoriesMode = FAIL_ON_PROJECT_REPOS`，避免子工程私自加源导致 **CI 与本地不一致**。
- 若在中国大陆网络环境下解析较慢，可在本机 `~/.gradle/init.gradle` 或公司镜像统一配置镜像，**不必**改仓库提交到仓库（利于全球 CI 可复现）。

### 2.4 Gradle 性能相关开关

见根目录 **`gradle.properties`**（例如并行、构建缓存、Configuration Cache、`android.enableJetifier=false`）。  
若升级 AGP 后 Configuration Cache 报错，可临时将 `org.gradle.configuration-cache=false` 定位问题。

---

## 3. 离线语音模型（必需）

1. 从 [Vosk Models](https://alphacephei.com/vosk/models) 下载中文等小体积模型并**解压**。  
2. 将解压得到的 **`conf`、`am`、`graph` 等目录**放到：

   `app/src/main/assets/vosk-model/`

   目录名须全小写 **`vosk-model`**。官方 zip 解压后常多套一层（如 `vosk-model-small-cn-0.22/`），放在 `vosk-model/` 下即可，应用会自动识别。勿只放 zip。  
3. 更细的放置说明见 **`app/src/main/assets/README.txt`**。  
4. 构建并**重新安装 APK**；运行时会把 assets 模型拷贝到应用 `filesDir`。若更新模型后仍异常，可先卸载应用或清除数据再装。  
5. 工程内仅保留 `vosk-model/.gitkeep` 占位；真实模型通常体积较大，勿提交 Git，由 CI/本地各自放置。

---

## 4. Release 签名（可选）

项目根目录可放置 **`keystore.properties`**（已被 `.gitignore` 忽略）：

```properties
storeFile=C:/path/to/your.jks
storePassword=***
keyAlias=***
keyPassword=***
```

根目录 `build.gradle` 会在 IDE 注入的签名路径失效时剔除无效配置，避免换机后 `release` 任务仍引用旧路径。

---

## 5. 模块与分层（演进中）

当前约定（便于后续拆模块 / 多人协作）：

| 层级 | 说明 | 典型代码位置 |
|------|------|----------------|
| **UI** | Activity、自定义 View | `MainActivity`、`LockableScrollView` |
| **识别 / 录音** | Vosk、文本后处理、前台录音服务 | `OfflineAsrEngine`、`AsrTextPostProcessor`、`RecordingService` |
| **模型** | 测量数据与 ASR 结果值对象 | `com.example.voicerecorder.model` |
| **导出** | 终检表 XLSX | `FinalInspectionXlsxExport` |

扩展新功能时，优先**新增类 / 新包**并通过已有入口调用，避免在 `MainActivity` 内无限堆叠无关逻辑（长期目标：核心链路稳定、变更面可控）。

---

## 6. 验收指标说明（与客观约束）

企业级指标需在统一环境下 **建立基线后再对比**：

- **构建耗时下降（如 30%+）**：与机器、守护进程是否预热、是否命中 Configuration Cache / 远程缓存有关；建议在 CI 上对同一命令跑多次取中位数对比。
- **APK 体积**：已移除未使用的 `constraintlayout` 直接依赖等精简手段；后续可通过 `lint`、资源收缩、`minifyEnabled`（需充分回归）继续优化。
- **语音识别端到端延迟 ≤200ms**：涉及设备算力、音频缓冲、Vosk 线程与模型大小；需在目标 CIMO 设备上实测 **录音结束 → 回调返回文本** 的耗时，再针对性调整缓冲区与线程优先级（非单靠配置即可保证）。

---

## 7. 常见问题

### `GradleWrapperMain` 找不到

确认存在：`gradle/wrapper/gradle-wrapper.jar`（勿从仓库删除）。

### `JAVA_HOME is set to an invalid directory`

将 `JAVA_HOME` 设为 JDK 目录，不要指向安装程序 `.exe`。

### 语音识别无结果

检查 `assets/vosk-model`、录音权限与日志中 `OfflineAsrEngine` 返回码。

---

## 8. 代码规范与重构原则

- 业务行为优先稳定；重构 **小步、可回滚、全量编译验证**。
- Lint 告警：**能修则修**；受设计限制的保留注释说明。
- 命名与格式遵循 Android/Java 常规实践；关键算法与设备差异（`BuildConfig.CIMO_DEVICE`）保持注释可追溯。
