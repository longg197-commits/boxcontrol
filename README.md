# BoxControl Demo

这个项目现在包含两个独立 APK：

- `app`：最小 `Hello World` Demo，保留不动
- `tvcontrol`：电视 / 盒子使用时长管控 MVP

## 环境前提

本项目已按当前机器环境配置完成：

- JDK 17
- Android Studio `/Applications/Android Studio.app`
- Android SDK `/Users/junlong/Library/Android/sdk`
- Gradle Wrapper 已生成，可直接使用 `./gradlew`

如果你新开了终端，先执行：

```sh
source ~/.zprofile
```

## 如何打开项目

1. 打开 Android Studio
2. 选择 `Open`
3. 打开目录 `/Users/junlong/work/boxControl`

Android Studio 会自动识别这是一个 Gradle Android 项目。

## 命令行构建

```sh
./gradlew :app:assembleDebug
./gradlew :tvcontrol:assembleDebug
```

构建成功后，APK 在：

- `Hello World`：
  `/Users/junlong/work/boxControl/app/build/outputs/apk/debug/app-debug.apk`
- `TV 管控 MVP`：
  `/Users/junlong/work/boxControl/tvcontrol/build/outputs/apk/debug/tvcontrol-debug.apk`

## 安装到安卓盒子

先确认盒子已开启 ADB 调试。如果是网络调试：

```sh
adb connect <盒子IP>:5555
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r tvcontrol/build/outputs/apk/debug/tvcontrol-debug.apk
```

## 运行说明

当前机器上没有检测到已连接的 Android 设备，所以我已经完成了：

- 项目创建
- Gradle Wrapper 配置
- Debug APK 构建验证

但还没有替你执行真机安装。等盒子连上后，直接运行上面的 `adb install` 即可。

## 目录说明

- `app/`：Hello World Demo
- `tvcontrol/`：电视管控 APK
- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/MainActivity.java`：TV 管控主入口
- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/MonitorService.java`：前台应用监控服务
- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/BlockActivity.java`：超时拦截页
- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/TvControlAccessibilityService.java`：桌面返回辅助服务
- `check-android-env.sh`：环境自检脚本

## 说明文档

- `Hello World`：`/Users/junlong/work/boxControl/README.md`
- TV 管控说明：`/Users/junlong/work/boxControl/TV_CONTROL_GUIDE.md`
- 使用说明：`/Users/junlong/work/boxControl/TVCONTROL_USAGE.md`
