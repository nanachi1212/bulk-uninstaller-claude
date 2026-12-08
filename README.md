# 批次解除安裝

Android 批次解除安裝工具（透過 Shizuku 在背景移除）。主要在 Samsung Galaxy S26 Ultra（Android 16）上使用為目標。

- 可搜尋並勾選多個 App，一次解除安裝，進度顯示在通知列
- 需要先安裝並啟動 [Shizuku](https://shizuku.rikka.app/)
- 解除安裝會一併刪除 App 資料，無法復原

## 建置

需要 JDK 17 與 Android SDK，在 `local.properties` 設定 `sdk.dir`。Windows 可直接雙擊 `開啟.cmd`（建置、產生 APK，有接手機就安裝），或執行 `gradlew assembleDebug`。
