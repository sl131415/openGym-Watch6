# Proprietary SDK Notice

本开源仓库不包含小米官方闭源穿戴互联 SDK 二进制文件。

如需自行从源码编译 Android 伴侣桥 APK，请前往小米开放平台获取官方 SDK 并放置于本目录：

```text
android/app/libs/xms-wearable-lib_1.4_release.aar
```

完成后使用 JDK 21 与 Android SDK 35 执行：

```bash
cd android
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

> 若无本地调试证书，可追加 `-Punsigned` 参数执行无签名编译检查。
