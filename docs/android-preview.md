# 通用 Android 安装与构建

小赫桌面支持 Android 8.1+ 的 ARM64/ARMv7 手机、平板和带屏设备。设备差异通过 `profile` 和 `capabilities` 配置，不按厂商或型号自动判断。LX04 可使用 `profile: lx04`，但与其他设备使用同一协议和安装包。

## 安装与连接

1. 从 GitHub Releases 下载通用 APK。
2. 在 Hermes 主机安装 `xiaohe-hermes-bridge`，使用 schema 2 配置 `transport`、`profile`、`capabilities`、地址和配对环境变量。
3. 在小赫桌面设置中填写桥接地址、端口和配对密钥，授予麦克风权限。
4. 语音唤醒、回应 MP3、页面组合和桌面 MCP 都在设备端设置。

## 构建

```powershell
python tools/wake_assets.py path/to/wake-assets --fetch
python tools/build.py --profile android --sdk "$env:ANDROID_HOME" --wake-assets path/to/wake-assets --keystore path/to/key.p12 --alias your-key
```

`--profile` 是配置标识，不是构建分支。要为不同硬件调节收音，只需提供对应 profile 的音频参数与唤醒资源。构建脚本不读取旧 APK，不导入旧 Manifest、DEX、凭据或 UI。

## 三种验收 profile

- `lx04`：双通道采集、设备专用增益和可选本地唤醒资源。
- `android`：普通 Android 手机的默认采集参数。
- `tablet`：平板的默认采集参数。

profile 矩阵测试只验证配置、协议和能力选择；真实麦克风、后台限制、系统桌面和温度传感器仍需在三种真实设备上验收。
