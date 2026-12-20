# 设备桌面 MCP

小赫桌面通过统一配对连接 Hermes 主机。MCP 只管理设备页面、组件、启动页、桌面亮度、媒体音量和当前会话，不提供 shell、任意文件或系统账户权限。

```sh
hermes mcp add xiaohe-desktop -- /path/to/hermes xiaohe-bridge mcp --config /path/to/config.json
hermes mcp test xiaohe-desktop
```

控制 socket 默认位于当前用户的运行目录下，由 `DEVICE_CONTROL_SOCKET` 配置。语音和 MCP 使用同一次配对派生的独立凭据，设备不监听公网端口。
