# LX04 本机只读采样

普通 Android 应用在这台 LX04 上不能读取整机 CPU 和芯片传感器。已由所有者授权管理的 LX04 可以选装独立采样器，桌面 App 继续使用原来的普通权限。

- 输入固定为整机 /proc/stat、运行时间 /proc/uptime、thermal_zone1 的 mtktscpu。mtktsAP、系统电池温度和小赫进程负载不会当作芯片温度或整机负载。
- 约每 8 秒计算一次，向 App 专用外部目录原子写入一行数值。不读取令牌、对话、音频或其他 App 数据，不接受命令，不打开端口。
- 桌面只在设备页读取近期数据；缺失、过期或格式错误均回落为普通 App 能读到的指标。
- Android 8 的共享存储不是强身份边界：此格式仅供展示，不能作为高温断电等安全决策的可信输入。
- 采样器可由设备所有者按 [Magisk 官方 late-start service.d 说明](https://topjohnwu.github.io/Magisk/guides.html#boot-scripts) 独立安装。在移除或禁用此项后重启即可停用，无需卸载小赫。脚本不会内嵌进 APK，也不会给桌面 App 持久 root。
