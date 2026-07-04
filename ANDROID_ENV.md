# Android Development Environment

This workspace is set up for Android development on macOS (Apple Silicon).

## Installed paths

- `JAVA_HOME=$HOME/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home`
- `ANDROID_HOME=$HOME/Library/Android/sdk`
- `ANDROID_SDK_ROOT=$ANDROID_HOME`

## Installed SDK packages

- `platform-tools`
- `build-tools;36.1.0`
- `platforms;android-36.1`

## Shell setup

The Android environment variables were added to `~/.zprofile`.

Open a new terminal, or run:

```sh
source ~/.zprofile
```

## Quick checks

```sh
java -version
adb version
sdkmanager --list_installed
```

## Box debugging

If your Android box supports network ADB:

```sh
adb connect <BOX_IP>:5555
adb devices
adb logcat
```
