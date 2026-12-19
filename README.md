# 小赫桌面 · Xiaohe Hermes Desktop

**把闲置的 Android 手机、平板或带屏音箱，变成一台能听、能说的 Hermes 桌面助手。** 待机是一双会动的眼睛，唤醒时亮起暖金流光；不聊天时，也可以摆成一台时钟。

[下载 Android APK](https://github.com/key-zxy/xiaohe-hermes-desktop/releases/latest) · [安装与连接](docs/android-preview.md) · [Hermes 桥接插件](https://github.com/key-zxy/xiaohe-hermes-bridge)

![小赫桌面待机实机画面](docs/demo/home.png)

## 你可以用它做什么

- **语音对话**：点一下小赫开始，再点结束。ARM 版支持离线唤醒词，可自定义唤醒词和 MP3 回应音。收音、思考、播报用表情、灯光和拾音条区分，双方字幕跟随识别和播放。
- **桌面摆件**：时钟天气、设备状态可以组合、排序，也能设成默认启动页。左右滑切页，上滑看应用，长按小赫进设置。
- **Hermes 联动**：选配的桥接插件负责对话模型、语音识别（STT）和合成（TTS），也能通过独立的桌面 MCP 管理小赫页面和设置，不是 Android 整机远控。

| 时钟与天气 | 设备状态 |
| --- | --- |
| ![时钟与天气页](docs/demo/clock.png) | ![设备状态页](docs/demo/device.png) |

以上为 LX04 屏幕截图，不同设备的排版和硬件读数可能不同。

## 三步开始

1. 下载并安装 **xiaohe-hermes-desktop-0.2.0-android-arm.apk**。普通安装不需要刷机或 root。只想用时钟和应用列表，不需要部署 Hermes。
2. 要对话，在 Linux Hermes 主机上安装 [xiaohe-hermes-bridge](https://github.com/key-zxy/xiaohe-hermes-bridge)，按 [通用 Android 接入说明](docs/android-preview.md) 配置私有局域网中继。在桌面端长按小赫，打开设置并完成连接。
3. 回到小赫页，允许麦克风，点一下就能说话。也可以在设置里启用离线关键词。喜欢这套布局，再用系统设置把它选为默认桌面，随时可切回原桌面。

## 兼容性与隐私

- 主安装包面向 **Android 8.1+、ARM64 / ARMv7**，适用于常见 ARM 手机和平板，也包含 LX04 专用收音适配；不是小米专用桌面。随发布另提供无本地唤醒模型的 **点按版**，可在无对应原生库的设备试用。系统对后台麦克风、默认桌面、传感器的限制因机型而异。
- 普通手机的离线唤醒仅在小赫页前台使用。LX04 的专用唤醒依赖声音驱动和系统设置；两款桌面不要同时监听。温度等数据只有系统允许访问时才显示。
- 待机唤醒在设备上识别；进入会话后，音频交给你配置的 Hermes 桥接和语音服务。中继仅放在可信局域网，不要映射到公网。
- 通用版应用 ID 保持不变；只有同一签名的通用版能够覆盖安装。旧 LX04 专版与通用版可并存，旧配置不会自动迁移。

开发：[构建与设备差异](docs/android-preview.md) · [桌面 MCP](docs/android-mcp.md) · [第三方许可与来源](NOTICE.md)。
