# 在 Android 上安装和连接小赫

## 只用桌面

在 [GitHub Releases](https://github.com/key-zxy/xiaohe-hermes-desktop/releases/latest) 下载 APK。常见 ARM 手机、平板和 LX04 选 `android-arm.apk`。没有匹配的原生架构，或者只想点按唤醒，可试 `android-touch.apk`；两个 APK 不能同时安装。系统要求 Android 8.1 或更新版本。

打开「小赫桌面」，左右滑切页、上滑打开应用、长按小赫去设置。在设置里调整组件和启动页面。设为系统默认桌面是可选操作，由系统确认；可以在「默认应用 → 桌面」切回原桌面。

## 接入 Hermes 语音

1. 在 Linux Hermes 主机上按 [小赫桥接插件](https://github.com/key-zxy/xiaohe-hermes-bridge) 的安装和配置说明启动私网中继。配置 `relay.mode: phone`，并为这台设备单独配置配对凭据。使用 LX04 时，额外设 `audio.profile: lx04`；不要让旧版和新版同时监听。
2. 在小赫设置里填桥接主机的局域网 IPv4、桥接端口和配对密钥。不要填 Hermes 网页或大模型 API 端口。连接设置在必要字段有效时自动应用。
3. 回到小赫页，点眼睛并授予麦克风权限。允许时，可在语音设置里启用本地唤醒、改唤醒词、导入最长 1.2 秒且不超过 512 KB 的回应 MP3。普通手机只在小赫页前台监听。LX04 的默认唤醒词使用专用模型和双通道采集。

中继音频不通过公网传输，也不应对公网开放；应用与中继的局域网 PCM 不是端到端加密。远端 STT/TTS 提供方的数据处理取决于你在 Hermes 桥接中的选择。桌面 MCP 与语音授权是不同用途，详见 [桌面 MCP](android-mcp.md)。

## 从源码构建

需要 Python 3、JDK 17 或 21、Android SDK Platform 34 和 Build Tools 34.0.0。应提前用安全方式设好签名密码环境变量 `XHR_KS_PASS`，使用自己的签名密钥。

```powershell
# 点按版，可启动界面和语音对话，不带本地唤醒
python tools/build.py --variant android --sdk "$env:ANDROID_HOME" --keystore path/to/your-key.p12 --alias your-key

# 加入 ARM64 / ARMv7 离线唤醒模型
python tools/phone_kws_assets.py path/to/phone-kws-cache --fetch
python tools/build.py --variant android --sdk "$env:ANDROID_HOME" --keystore path/to/your-key.p12 --alias your-key --phone-kws path/to/phone-kws-cache
```

要复现发布包的 LX04 专用唤醒路径，保留 `--phone-kws`，再传 `--upstream path/to/xiaoai-voice-bridge-0.1.0-lx04.apk`。该输入来自 [上游发布页](https://github.com/if-lensman/xiaoai-voice-bridge/releases/tag/v0.1.0)，构建脚本用固定 SHA-256 校验，只提取指定模型和库，不导入旧 APK 的界面、DEX、配置或签名。自建 APK 的证书若和发布证书不同，不能覆盖安装。第三方来源与许可见 [NOTICE](../NOTICE.md)。

`PhoneComponent` 是原生组件注册入口，`PhonePageHost` 按组合挂载，`DesktopPagePlan` 保存稳定的页面及组件 ID。没有动态下载或执行第三方页面代码。
