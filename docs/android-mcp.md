# 小赫桌面：把页面配置交给 Hermes

这是 **通用 Android 版**的页面配置能力。你的 Hermes 主代理可以配置一台已配对手机的小赫桌面；手机上的语音对话仍独立、不获得任何工具。LX04 音箱的旧 MCP 不受影响。

## 一次配对

1. 按[通用版语音中继](android-preview.md#接入-hermes-语音)配置该手机。在中继私有环境文件里设置 `XIAOHE_PHONE_PAIRING_KEY`：`xh1_` 加随机 32 字节编码成的 64 个小写十六进制字符。不要复用 LX04 的密钥，不要把密钥填进 Hermes 的 MCP 配置、聊天或命令行参数。
2. 在手机「连接设置」填同一个配对密钥。语音与桌面管理共用这一次配对，无需另设开关；双方从配对密钥派生用途独立的凭据，配对密钥本身不会通过网络发送。手机与中继须在受信任的局域网内。保持小赫桌面在前台；离开或清除连接即断开管理。应用不需要无障碍或 root，也不在手机上监听端口。
3. 在 Linux Hermes 主机，用运行中继的同一系统用户和 Hermes 自带的 Python（含官方 MCP SDK）注册：

   ```sh
   hermes mcp add xiaohe-phone -- /path/to/hermes xiaohe-bridge mcp --config /path/to/config.json
   hermes mcp test xiaohe-phone
   ```

   本地 socket 默认是 `/run/user/UID/xiaohe-phone-mcp/device.sock`。自定义时，中继与 MCP 进程设置同一个 `XIAOHE_PHONE_CONTROL_SOCKET`（绝对路径，文件名必须是 `device.sock`，相邻两层目录归同一用户所有且不能对其他用户开放）。不能复用 LX04 的 socket。身份认证不加密内容，请不要转发中继端口。旧分离配置仅在未设置 `XIAOHE_PHONE_PAIRING_KEY` 时继续兼容；新手机用统一配对即可。

## 可以请 Hermes 做什么

例：「建一个『办公』页，放时间天气和设备状态，移到第一栏，把设备刷新改成 8 秒，再设为启动页。」Hermes 先读清单，按返回的页面 ID 操作。

| 工具 | 用途 |
| --- | --- |
| `list_pages` | 页面 ID、顺序、启用状态、组件目录、启动页 |
| `create_page` | `title` + `components`（`clock`、`device` 或两者）；可带 `request_id` 防重，同 ID 对应页面仍存在时返回原页面 |
| `update_page` | 用 `id` 局部更新名称、启用、组件、城市索引、设备刷新（2/4/8 秒）或位置（从 0 开始，含停用页） |
| `delete_page` | 按 ID 删除自建页；内置页只可停用 |
| `set_startup_page` | 选择已启用的页面；ID 0 是小赫主页 |
| `list_weather_cities` | 读取城市列表，索引 0 关闭天气 |
| `get_settings` / `update_settings` | 查询设置；可调整唤醒音开关、应用窗口亮度（10–100%，`null` 恢复系统）或媒体音量（0–100%） |
| `end_conversation` | 向当前小赫对话发出结束请求，不把请求送达写成任务已经停止 |

不支持修改连接地址或密钥、申请麦克风权限、打开任意应用、执行代码或操作系统。写入超时后先读清单或设置核对；不要直接重复提交。