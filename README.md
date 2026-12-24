# 大学日程表（CollegeSchedule）

面向大学生的原生 Android 课程表与日程管理应用，采用 **Kotlin + Jetpack Compose + Material 3** 开发。

## 下载安装

前往本仓库的 [Releases](https://github.com/HZQ-bot/college-schedule/releases) 页面下载最新版本的 `CollegeSchedule-v*.apk`，发送到 Android 手机直接点击安装即可。

## 主要功能

- **周视图课程表**：支持 `HorizontalPager` 左右滑切换周次、单双周识别、节次时间展示、今天高亮、同时间段多课叠放提示、点击空白格快速新建课程。
- **教务系统导入**：内置 WebView 打开学校教务系统（由用户在设置或导入页自行填写网址），用户在网页中自行完成登录（App **不保存**账号与密码），进入「学生课表查询」页面后一键解析导入；支持「保存页面源码」导出 HTML 以便针对不同教务页面调整解析规则。
- **自定义日程与待办**：按日期分组展示，支持全天日程、地点、备注、完成状态勾选，以及已过去日程折叠。
- **消息自动识别日程（学习通 / QQ）**：通过系统原生 `NotificationListenerService`（通知使用权）监听超星学习通与 QQ/TIM 通知，自动识别时间、地点并加入日程（支持切换为待确认模式、群名白名单/关键词黑名单过滤、复制/分享文本一键识别，以及可选的本地配置 OpenAI 兼容大模型 API 增强识别）。
- **课前与日程提醒**：基于 `AlarmManager` + `WorkManager` + 开机广播恢复，支持设置课前提醒分钟数与单个日程提醒时间。
- **桌面小组件**：基于 Jetpack Glance 的「今日安排」小组件，显示当前周次、今日课程与待办日程。
- **本地设置**：支持配置学期第一周周一、总周数、每天节数、每节课起止时间、是否显示周末、教务系统地址等。

## 使用说明（教务系统导入）

1. 打开 App，在「课表」页右上角菜单点击 **「从教务系统导入」**。
2. 首次使用时填写所在学校的教务系统网址（也可在「设置 → 教务系统地址」中修改），点击「保存并打开」。
3. 在内置浏览器中登录教务系统，进入 **「学生课表查询」** 页面，确认页面已显示完整课表后，点击底部 **「导入课表」**。
4. 预览识别出的课程列表，点击 **「确认导入」**（会替换旧的导入课程，手动添加的课程会保留）。
5. 如提示未识别到课表，可点击 **「保存页面源码」** 将 HTML 导出，用于后续适配解析规则。

## 本地构建方法

- **JDK**：需要 JDK 21。
- **Android SDK**：`compileSdk = 36`、`minSdk = 26`。
- **中文路径说明**：若项目所在路径包含中文，Windows 下 Gradle 单元测试可能因路径编码报 `ClassNotFoundException`。构建与测试前请先用 `subst` 映射纯英文虚拟盘符并在 `X:\` 下运行：

```powershell
subst X: "<你的项目路径>"
cd X:\
$env:JAVA_HOME = "<你的JDK21路径>"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat testDebugUnitTest assembleDebug
```

构建完成后，产物位于：
- Debug APK：`app\build\outputs\apk\debug\app-debug.apk`
- Release APK（执行 `.\gradlew.bat assembleRelease`，需在根目录配置本地 `keystore.properties`）：`app\build\outputs\apk\release\app-release.apk`
