# TV 管控 APK 说明

这个模块会生成第二个独立 APK：

`/Users/junlong/work/boxControl/tvcontrol/build/outputs/apk/debug/tvcontrol-debug.apk`

应用名：

`BoxControl TV Guard`

## 当前已实现能力

1. 展示设备上可启动的应用列表
2. 为每个应用配置每日时长限制
3. 启动前台监控服务
4. 基于 `UsageStatsManager` 检测前台应用和当天使用时长
5. 超时后尝试拉回桌面，并弹出拦截页
6. 支持管理员 PIN 解锁，额外放行 30 分钟
7. 支持开机后恢复监控服务

## 重要限制

这个 MVP 已经具备“拦截和拉回”的核心链路，但仍然有 Android 系统层面的限制：

1. 普通应用不能稳定“强杀”其他第三方 App
2. 不同盒子 ROM 对后台启动 Activity、无障碍、悬浮层、使用记录权限的限制差异很大
3. 因此当前实现是：
   - 识别前台 App
   - 达到时长后尝试回桌面
   - 弹出拦截页
   - 通过 PIN 临时放行

如果后续要做“更强”的关闭效果，通常要走：

1. `Device Owner`
2. 系统签名应用
3. Root
4. 厂商私有接口

## 首次使用步骤

安装 APK：

```sh
adb install -r /Users/junlong/work/boxControl/tvcontrol/build/outputs/apk/debug/tvcontrol-debug.apk
```

启动后，在主页面依次完成：

1. 打开“使用记录权限”
2. 打开“无障碍服务”
3. 按需要打开“悬浮层权限”
4. 设置管理员 PIN
5. 点击某个应用，设置每日时长限制
6. 点击“开始监控”

## 主界面说明

- 状态面板：显示关键权限是否已开启、监控是否运行、最近拦截的包名
- 应用列表：点击任意应用可设置 15 / 30 / 60 / 120 分钟限制，或取消限制
- 开始监控：启动前台服务，轮询检测当前前台应用
- 停止监控：关闭监控服务

## 主要代码位置

- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/MainActivity.java`
- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/MonitorService.java`
- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/BlockActivity.java`
- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/LimitStore.java`
- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/UsageHelper.java`
- `tvcontrol/src/main/java/com/boxcontrol/tvcontrol/TvControlAccessibilityService.java`

## 构建命令

```sh
source ~/.zprofile
./gradlew :tvcontrol:assembleDebug
```

## 后续建议

下一步如果继续做产品化，我建议按这个顺序推进：

1. 针对固定盒子机型做真机联调
2. 增加白名单和黑名单模式
3. 增加儿童模式首页
4. 增加每日时长统计和历史记录
5. 评估是否接入系统级能力以提高“强制关闭”效果
