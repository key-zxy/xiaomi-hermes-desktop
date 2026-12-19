# 小赫桌面 MCP

Hermes 的 MCP 是本机 stdio；MCP 通过同一用户私有的 Unix socket 找到语音桥，再借用现有私有 LAN 监听端口上的小赫出站连接。不会在音箱上开端口，也不使用 Android 无障碍、ADB、root、系统级远控或任意命令。独立 MCP 配对密钥默认为空，功能默认关闭。媒体音量与小赫窗口亮度是两件事，不会改系统全局亮度。CPU 与温度不可读时不会为了补数据请求权限。

## 预览版语音中继

已有中继的用户可先备份原服务和配置，再在隔离目录部署这里的源码：

1. 沿用现有中继的私有环境文件和 Hermes WebApp 使用的 Python 环境。需要现有的 HERMES_HOME、LX04_LISTEN、LX04_DEVICE_IP、LX04_TOKEN、LX04_CONTROL_KEY，同时设置 LX04_VOICE_LOCAL_CONTROLS=1。不要公开转发音箱端口。
2. 用该 Python 执行 start_xiaohe_native.py。默认从 HERMES_HOME 下的 hermes-agent 读取已安装源码。音箱使用独立会话，不需要主 WebApp 登录票据。
3. 实时识别草稿需要可用的本地 STT（例如本地 Whisper），且语音流式识别未禁用。只有最终识别交给 Hermes；如果本地预览不可用，只显示最终字幕，不会为草稿额外调用云 STT。
4. 在仓库根目录运行 python -B tests/native_voice/test_lx04_captions.py，能验证字幕协议和私密结果遮蔽，不访问真实账号数据。

## 部署顺序（已有旧版中继，仅接入设备 MCP）

1. 保留现有 relay 和配置的本地备份。把 `xiaohe_control_bridge.py` 与 `xiaohe_mcp.py` 放在将部署的 relay 旁。用 `python3 stage_relay.py ORIGINAL STAGING_OUTPUT` 生成暂存版。脚本要求已知锚点，不直接改源文件；审核 diff 后再替换。
2. 给语音桥现有的私有环境配置新增独立的 `LX04_CONTROL_KEY`（安全随机 32 字节的 64 位小写 hex；不能等于语音密钥）。不要把它写进 Hermes MCP 配置或命令行。宿主默认 socket 为 `/run/user/UID/xiaohe-mcp/device.sock`，使用同一 OS 用户运行两个进程；如果需要改位置，两个进程设相同的 `LX04_CONTROL_SOCKET`，父目录需同一用户所有并且私有。
3. 用 Hermes 所用的 Python（带官方 `mcp` SDK）注册 `hermes mcp add xiaohe-desktop -- /path/to/hermes-python /path/to/xiaohe_mcp.py`，再执行 `hermes mcp test xiaohe-desktop`。
4. 音箱安装新 APK 后，在音箱本机「设置 → Hermes MCP」手工输入同一个新密钥。可随时在音箱上点「关闭 MCP 控制」撤消。语音密钥不应复制到此字段。
5. 首先验证工具清单和只读状态，然后在确认环境合适时测一次小幅音量/亮度调整并恢复。结束会话是异步请求，之后用状态工具确认回到待机；不会停用唤醒。

## 工具边界

查询设备状态/设置/已有城市；设置媒体音量、应用内亮度、初始页、天气城市；结束正在运行的对话。没有改服务器地址、网口、密钥、麦克风授权、文件或系统权限的命令。只查询麦克风静音状态，不允许远程开启麦克风。超时后先读回状态，不自动重放写操作。设备离线时明确报错。

控制消息有独立配对、双向 HMAC-SHA256 认证以及新会话随机数和逐帧序号；**内容未加密**，仅用于可信局域网，不要做端口转发。系统授权和 VNC 状态不受本次改动影响。


## 共享音箱的语音权限

`LX04_VOICE_LOCAL_CONTROLS=1` 从语音转录中识别固定的小赫命令。三类查询为状态 / 设置 / 支持的城市；也可说“现在音量多少”、“设备温度多少”。三类写入仅为“结束对话”、媒体音量和小赫窗口亮度，例如“把音量调到百分之四十”“亮度调低五个百分点”。设置服务器、麦克风、天气城市或开机页仍不可用语音修改。边界含糊、否定、引用、多操作组合和越界的控制请求不会发送设备写操作。

这是设备命令分流，不是通用 Hermes 工具的权限系统。共享设备上线前必须验证 **普通问答使用独立无工具的回复路径**，不能只依赖模型提示词阻止其他工具。关闭此标志恢复原语音分流，不影响独立的本机 MCP。音量以设备实际档位回读；窗口亮度不写系统设置。