# 小赫桌面 · Xiaohe Hermes Desktop

通用 Android 桌面助手：双眼状态动画、Hermes 语音、时钟天气、设备状态和可组合页面。设备差异只由 profile/capabilities 表达，不按厂商或型号自动判断。

## 下载

从 [GitHub Releases](https://github.com/key-zxy/xiaohe-hermes-desktop/releases/latest) 下载通用 ARM APK。Android 8.1+、ARM64/ARMv7 手机、平板和带屏设备使用同一安装包。

## 运行

- 左右滑切换小赫、时钟天气、设备和设置页面。
- 上滑打开应用列表，长按小赫进入设置。
- 点按或本地唤醒词开始 Hermes Voice Mode 对话。
- 页面、启动页、唤醒回应 MP3、设备 profile 和音频参数都在本机配置。

## Hermes 接入

桥接服务端使用 [xiaohe-hermes-bridge](https://github.com/key-zxy/xiaohe-hermes-bridge)，直接复用 Hermes WebApp Voice Session。多个设备可以共享一个 session，由桥接层仲裁 response lease，只有一个设备回应，其余显示“已有其他设备回应”。

## Profile

```text
lx04    双通道采集和专用增益的设备配置示例
android 普通 Android 手机默认配置
tablet  Android 平板默认配置
```

profile 不是代码分支。新增设备只需增加配置、能力清单和必要的唤醒/音频资源，不修改核心协议。

## 隐私与权限

语音仅发送到你配置的私网桥接服务；不要把桥接端口暴露到公网。应用不包含 Hermes API 密钥、私有配置或签名私钥。桌面 MCP 使用独立派生凭据，只开放设备桌面能力。

## 构建

```powershell
python tools/wake_assets.py path/to/wake-assets --fetch
python tools/build.py --profile android --sdk "$env:ANDROID_HOME" --wake-assets path/to/wake-assets --keystore path/to/your-key.p12 --alias your-key
```

构建入口只有一个通用 profile 参数，不再有型号专用 variant 或旧 APK 导入路径。
