# 透明日程 · AgendaWidget

[English](README.en.md) · Android 10 及以上 · 简体中文界面

在桌面查看接下来的日程、日期和倒数天数。透明背景配白字，适合较深的壁纸。可以分别调整普通日程和重要日期的显示范围，也可以只留标题，把日程压到一两行。

## 使用

1. 安装后打开 **透明日程**，允许读取日历。
2. 长按桌面空白处，打开小组件列表，添加 **透明日程**。拉动边框改变大小。
3. 回到应用，在 **内容** 中选择类别和显示范围，在 **样式** 中调整字号、日期和倒数。点 **应用到桌面** 保存。

每次点击日程，小组件都会重新检查自身和接收应用的日历读取权限。检查通过后才会将事件编号和起止时间交给明确选定的日历处理程序。若只能打开日期，则传递对应的日期时间。没有合适的应用时会回到设置。点 **＋** 可进入可用的系统日历编辑器，由你决定是否保存。

| 想做什么 | 设置 |
| --- | --- |
| 只看未来一周 | 勾选普通日程，范围选 7 天 |
| 让小组件少占空间 | 减少最大显示行数，或关闭日期和倒数 |
| 置顶一个重要日期 | 从未来两年内可识别的重要日期中选择，重复事件仅置顶下一次 |

**兼容性**　应用读取 Android 系统日历中可见的事件。生日、纪念日、倒数日的分类依赖日历提供方的扩展字段，已按小米日历的标记处理。其他设备可能只显示普通日程。应用不读取笔记或待办。系统省电策略可能延迟刷新。

## 隐私

应用仅申请 `READ_CALENDAR`，无网络权限，不要求登录，没有广告或统计 SDK。偏好设置和置顶事件的本机编号保存在应用本地。事件标题和时间会显示在桌面，桌面启动器可能缓存上一次画面。

如果不希望他人看到日程，先移除桌面组件，再撤销日历权限。撤销后重新打开应用可触发刷新。反馈问题时请使用虚构事件，遮住通知、账号和其他桌面内容。

## 从源码构建

需要 JDK 17 或 21、Android SDK Platform 34、Build Tools 34.0.0。设置 `ANDROID_HOME`，或用 Android Studio 打开项目并选择已安装的 SDK。首次构建需联网下载 Gradle 和依赖。

在仓库根目录执行以下命令。Windows PowerShell 使用第一组。

```powershell
.\gradlew.bat :app:testReleaseUnitTest :app:lintRelease :app:assembleDebug
```

```sh
./gradlew :app:testReleaseUnitTest :app:lintRelease :app:assembleDebug
```

调试安装包位于 `app/build/outputs/apk/debug/app-debug.apk`。也可在连接自己的开发设备后执行 `:app:installDebug` 任务。包名为 `io.github.auseam.agendawidget`。发布构建使用 `:app:assembleRelease`，产物未签名。请自行保管签名密钥。

## 许可与来源

原创部分可任选 [MIT](LICENSE-MIT) 或 [Apache-2.0](LICENSE-APACHE) 许可。Gradle Wrapper 等上游文件保留原有许可，详见 [第三方说明](THIRD_PARTY.md)。
