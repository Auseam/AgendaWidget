# AgendaWidget

[简体中文](README.md) · Android 10+ · App interface in Simplified Chinese

Keep your next appointments and countdowns on the home screen. Choose a date range and pin an important day. A dark wallpaper works well behind the transparent widget.

**[Download v0.2.2 APK](https://github.com/Auseam/AgendaWidget/releases/download/v0.2.2/AgendaWidget-v0.2.2.apk)** · [Release notes](https://github.com/Auseam/AgendaWidget/releases/tag/v0.2.2) · [Checksums](https://github.com/Auseam/AgendaWidget/releases/download/v0.2.2/SHA256SUMS.txt)

<p>
  <img src="docs/screenshots/home.png" alt="Home screen with fictional events" width="288">
  <img src="docs/screenshots/content.png" alt="Event types and date ranges" width="288">
</p>

Home screen with fictional events · Event types and date ranges

## Install

Download `AgendaWidget-v0.2.2.apk` to your phone and open the file. If prompted, allow this download source to install apps. You can switch that permission off afterwards.

<details>
<summary>Verify the download and signing certificate</summary>

This app has its own release key. Android cannot update a build signed with another key in place. Preserve your existing data before considering a reinstall.

- APK SHA-256  `75c1824618e743b6f18d02f7ed24ff6cc2fe80caf531b18636d2f78a9114b169`
- Signing certificate SHA-256  `7bb6f5329d07f09ccb61c91d9af3954568b4810c5eff65cb5597bf1a4fdb2a2b`

~~~powershell
Get-FileHash -Algorithm SHA256 .\AgendaWidget-v0.2.2.apk
~~~

</details>

## Getting started

1. Open **透明日程** and grant read access to the calendar.
2. Long-press an empty area of the home screen, open the widget picker and add **透明日程**. Resize it to fit.
3. In the app, use **内容** for event types and date ranges, and **样式** for appearance. Tap **应用到桌面** to apply.

On every event tap, the widget checks its own calendar access and that of the destination app before sharing the event identifier and start and end times with an explicitly selected viewer. When only a day view is available it receives the date and time. Otherwise the widget returns to its settings. Where available, **+** opens the system calendar editor. The user chooses whether to save an event.

The widget reads visible events from the Android calendar provider. Special categories such as birthdays, anniversaries and countdowns depend on provider-specific flags used by Xiaomi Calendar. Other providers may expose only ordinary events. Pinning selects the next occurrence of a recognized special date within two years. System power management can delay refreshes.

## Privacy

The only requested permission is `READ_CALENDAR`. The app has no network permission, account requirement, analytics or ad SDKs. Preferences and the local identifier of a pinned event stay in app storage. Event titles and times are visible on the home screen. A launcher may cache the last widget view.

For immediate privacy, remove the widget before revoking calendar access. Reopening the app after revocation requests a widget refresh. Use fictional events in bug reports and hide unrelated content in screenshots.

## Build

Use JDK 17 or 21, Android SDK Platform 34 and Build Tools 34.0.0. Set `ANDROID_HOME` or open the project in Android Studio and select the SDK. The first build downloads Gradle and its dependencies.

```sh
./gradlew :app:testReleaseUnitTest :app:lintRelease :app:assembleDebug
```

In Windows PowerShell use `.\gradlew.bat` in place of `./gradlew`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The application ID is `io.github.auseam.agendawidget`. The `:app:assembleRelease` task creates an unsigned release build.

## License

Original project files are available under [MIT](LICENSE-MIT) or [Apache-2.0](LICENSE-APACHE), at your option. See [third-party notices](THIRD_PARTY.md) for the Gradle Wrapper and other components.
