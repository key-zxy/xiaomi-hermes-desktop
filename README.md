# 小赫桌面 · xiaomi-hermes-desktop

把小米触屏音箱 LX04 当作 Hermes 的有表情的桌面助手。独立的普通 Android 应用；包名 `local.xiaohe.relay`。不刷系统，不读旧应用私有配置，不要求 root，不自带 Hermes API 密钥。目标：Android 8.1 / API 27、armeabi-v7a、800 × 480。**当前主线：0.1.29 预览。发布包可在 Releases 查阅。**

## 下载与预览

从 [GitHub Releases](https://github.com/key-zxy/xiaomi-hermes-desktop/releases) 下载签名 APK。下图是 0.1.7 的历史布局示意，不是当前版本或音箱录屏。

![配置页在主页右侧](docs/config-preview.gif)


## 四页桌面

从左到右：**小赫 → 时钟与天气 → 设备 → 设置**。主页左滑看时钟，顺着继续左滑；长按小赫可直接打开设置。配置里的「主页与天气」可选择下次冷启动显示设备、时钟或小赫；默认仍是小赫。配置可选天气城市（例如苏州），默认关闭。

在小赫页任意位置向上滑，打开本机应用；也可以轻触底部短条。应用列表可滚动；列表在顶部时，在任意位置向下滑可收起，列表还没回到顶部时，下滑只滚动列表。顶部短条和返回键也能收起。列表仅展示系统已启用且有普通启动入口的应用，不解禁任何被停用的应用。

从任一页喊「小赫小赫」会切到小赫，短暂停顿、下一轮提问和播报都不离开。会话开始时，琥珀色柔光沿 LX04 屏幕的圆角内侧亮起，约一秒后变为缓慢呼吸的微光；安静等你续问时也保持。中继结束会话、静音或掉线后，边缘立即熄灭。正常结束会回到唤醒前的页面。会话内手动翻页优先，不会被回跳。空闲超时仍由原中继负责；无需换协议或服务器。

设备页显示 Android 系统内存、内部数据分区储存和系统 CPU 采样；若 ROM 不开放系统负载，则只显示明确标注为「小赫进程」的 CPU 占用。若读不到 CPU / SoC 传感器，显示不可用，不拿电池温度冒充。仅设备页可见时采样。进程百分比按所有可用核心总容量归一化，例如四核时占满一个核心约为 25%。权限来源：[Android Process](https://developer.android.com/reference/android/os/Process#getElapsedCpuTime()) 与 [HardwarePropertiesManager](https://developer.android.com/reference/android/os/HardwarePropertiesManager#getDeviceTemperatures(int,%20int))。若普通应用访问不到传感器，应用不会提权。LX04 上需要整机 CPU 和芯片温度时，在设备页按「授权硬件读取」，由 Android 的 Superuser / Magisk 界面处理授权。程序只运行固定的本地只读命令，不更改系统，也不读取中继或网络提供的命令；离开设备页停止采样。拒绝、请求超时或温度传感器不可读时，继续使用普通权限模式。

时钟以大号数字居中，日期显示在正下方，天气和来源位于右上角。时钟使用 Android 的本地时区、系统 12/24 小时设置。气象数据仅在选定城市且打开天气页时请求，约每 25 分钟更新；请求失败仍显示时钟，缓存标注更新时间，超过三小时不再展示。气象来源：[Open-Meteo](https://open-meteo.com/)（[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)），仅供个人非商业使用。本应用不申请定位权限，也不会向天气接口发送令牌或转录。

## 实时双向字幕

- 你说的话靠右显示，随着本地 STT 的阶段识别从右侧展开，最终识别会修正草稿。较短的句子可能只显示最终结果。
- 小赫的回复靠左、以暖金色显示，按播放进度逐步展开。私密查询仍只显示通用提示，不显示查询结果。
- 实时识别草稿需要同时更新 APK 和 [Hermes 语音中继](hermes/README.md#预览版语音中继)。旧中继仍可对话，但不会发送新的字幕事件。

## 首次试用

1. 确保已有的 Hermes 局域网中继继续运行。应用连接的是原有 **音箱中继的 TCP 端口**（默认 18878），不是 Hermes Web、HTTP 或大模型 API。需要家庭内网 IP、端口和该音箱专用的 64 位十六进制令牌。
2. 使用通常的 Android 安装方式安装 APK，先不要选“始终作为桌面”；**不用卸载旧 Bridge**。两个应用不能同时持有音箱麦克风，实际试用时先暂停旧应用的语音服务。
3. 打开“小赫桌面”。长按脸部进入设置，填连接信息并允许麦克风。待机只在本机听关键词，说 **「小赫小赫」** 开始会话。开始在听后直接说；播报结束会回到聆听，接着问不用再喊。说“再见”由已有中继结束会话。
4. 轻触脸可唤醒或打断思考/播报；长按脸部进入设置，用「麦克风静音」立即关闭或重新开启录音。静音时普通轻触不会打开麦克风。在小赫页，对话时按系统返回键也能结束；桌面和配置页都不放结束按钮。“播报中说唤醒词打断”是实验选项，默认关闭；扬声器回声、误唤醒需真机调校。
5. 设置只在本应用私有目录保存。配置完毕且没有静音时，系统开机完成后会尝试恢复前台语音服务；这是可选 HOME 候选，不会强行改掉现有桌面。系统后台限制、网络启动顺序和首次授权应在机上检查。试完可重新切回原桌面并恢复旧 Bridge。

## 主页与配置页

长按小赫直达设置，设置页按「小赫」回到双眼；右滑则先回设备页。支持竖向滚动，不抢输入框的拖动手势。麦克风静音和唤醒 MP3 即时生效；Hermes 地址、端口和令牌需按「保存连接」。返回不自动保存，当前页面草稿会保留到应用关闭。

## 自定义唤醒回应

长按小赫 → **桌面设置 → 语音 → 选择 MP3**。文件须在 **1.2 秒、512 KB** 以内，建议用 0.4–0.8 秒的短句（例如「我在」），并剪掉结尾的静音。没有选择文件时不会播放，也不额外等待。可以随时清除或替换；先打开「麦克风静音」再试听，避免试听被误当作指令。

只在从待机喊「小赫小赫」时播放，触摸唤醒、追问和打断不重播。MP3 导入到 App 私有存储，不发给 Hermes。设置音效后，请等 **字幕下方出现拾音条** 再说话：小赫在播放回应时不收对话音频，待收音和中继就绪才显示拾音条；此时不支持边播边发起新的一轮。

## 表情与语音

- 待机：无时间、标题或状态栏，仅两只浅琥珀色圆角眼。一起侧瞥，停住，再收回，偶尔错开 16 毫秒眨眼。没有动作时按下一次眨眼/扫视定时唤醒绘制，不以 30 fps 空转。静音与离线为不同轮廓。
- 聆听：显示「正在听」，下方五根暖金短柱随麦克风音量上下起伏，安静时收低；思考：两眼一起移向一侧，单侧眼睑轻压；播报：强调音带动轻点头。聆听时显示状态提示，有对话文本时显示一行字幕，静音和未连接时保留简短恢复提示。
- 本地关键词使用固定版本 sherpa-onnx 模型。命中后才连接中继。保留 16 kHz 双声道采集、24 kHz 单声道播放，能够复用原来的 Hermes/STT/TTS；不把推理模型挤进 1 GB 设备。唤醒后握手期间利用设备缓冲保留起始发声，是否能留住第一音节取决于 LX04 驱动/网络，尚未实测。
- 中继可播报期间开启关键词打断，也可保持默认的触控打断。普通语句全双工打断、回声消除、端到端延迟未宣称实现或测定。放音完成再发送对应的 PLAYED 序号，防止抢听自己的播报。

## 结构

```text
app/AndroidManifest.xml          普通应用 / 可选 HOME / 自启接收器
app/java/local/xiaohe/relay/    FaceActivity 设置/轻触；VoiceService 麦克风生命周期
                               FaceBus 接事件；FaceScene 计算动作；EyesView 原生 Canvas
                               WakePrompt 导入/播放；WakeCaptureGate 防止收进回应音
app/java/{WakeEndpoint,AudioEndpoint,SessionControl,Wire,KwsEngine,...}.java
                               本地唤醒 → 私网握手 → 音频/事件 → 实际播放确认
app/assets/kws/wake.txt         小赫小赫的本地发音；构建时校验词表
app/native/kws_bridge.cpp       与固定 JNI 运行库配套的上游源文件
app/assets/licenses/            上游及第三方许可和来源
tools/build.py                  确定性选择固定输入、编译签名、验签
tools/RecordScene.java          通过真实 FaceScene 输出预览时间线
tools/RenderPreview.java        把 FaceScene 的绘制指令画到桌面画布
tools/preview.sh                 导出同一时间线的 GIF/MP4（无损母片）
tests/                         JVM 动画与真实帧协议测试
```

**协议兼容，不替换服务端。** 复用上游 v0.1.0 的 Android 音频/JNI 接口，添加独立本地应用、原生眼睛渲染、麦克风控制、开机策略和安全边界。包内没有 WebView、互联网图像、旧 APK 的 DEX、用户凭据或中继地址。内网走原中继明文 TCP，不提供 TLS 或服务端身份验证；只在可信家庭网络使用，不对公网开放，不把语音当作敏感操作的唯一授权。

## 复现构建

需要 Python 3、JDK 17 或 21、Android SDK Platform 34 + Build Tools 34.0.0 以及自己的测试签名。上游 [0.1.0 发布页](https://github.com/if-lensman/xiaoai-voice-bridge/releases/tag/v0.1.0) 提供 ARMv7 KWS 模型和原生库。构建脚本只从 SHA-256 以下的 APK 提取四个运行库和模型白名单，不提取旧 UI、DEX、Manifest、签名或账户资料：

```text
684ff5f2fad914558f2930260cb333ba0a47ea9f3ae94c09963cb7648fc37996
```

PowerShell 示例（环境变量 XHR_KS_PASS 应事先由你自己的安全方式设置，不要在聊天中发）：

```powershell
python tools/build.py --sdk "$env:ANDROID_HOME" --upstream path/to/xiaoai-voice-bridge-0.1.0-lx04.apk --keystore path/to/your-test.p12 --alias your-key
```

这是预览签名，不随源码提供签名私钥。自己以不同证书重编后不能覆盖安装此预览包。

## 验证及边界

1. `javac -encoding UTF-8 -d <classes> app/java/local/xiaohe/relay/ConversationRim.java tests/ConversationRimTest.java`，然后 `java -cp <classes> local.xiaohe.relay.ConversationRimTest` 验证边缘光和生命周期。
2. `javac -encoding UTF-8 -d <classes> app/java/local/xiaohe/relay/FaceScene.java tests/SceneTest.java`，然后 `java -cp <classes> SceneTest`。
3. `python tests/run_wire.py <原音箱中继/lx04_relay.py>`。JVM 端使用与 APK 相同的 Wire 类，和 Python 原中继在 loopback 做两轮测试，STT、Hermes 和音频用固定测试数据。覆盖 PLAYED、序号、拒绝超长帧、interrupt、end；没有调用真实账号。
4. 安装 JDK、FFmpeg（及 Noto Sans CJK 字体）。Linux 下执行 `bash tools/preview.sh`，默认输出到 `artifacts/`。GIF/MP4 共用同一个无损母片。画面由 App 共用的 Java 动作模型生成；桌面画布并非 Android 真机录屏，音量轨迹为合成输入。
 
## 平面眼睛 / 0.1.2-preview

800 × 480 上的两只眼始终等宽、中心横距固定。不贴球、不模拟转头透视、不用渐变或投影。听、想、说的区别由注视方向、停顿、眨眼和音量强调产生。主页不留 HUD、时钟、后台电平条或看不见的静音按钮。

真机验收仍需验证免按键唤醒、首字、播报打断和资源占用；以实际 Release 验证记录为准。
