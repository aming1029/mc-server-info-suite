# MC Server Info Suite

一个用于 Minecraft 服务端的信息查询套件，包含：

- `mc-server-info-fabric`：Fabric 服务端模组，可查询在线玩家、在线玩家死亡次数、当前加载模组数量和名称。
- `server-info-paper-plugin`：Paper/Bukkit 插件，可在插件服查询在线玩家、死亡次数、已加载插件数量和名称。

默认目标版本：Minecraft `1.20.1`。源码按 Java `17` 字节码编译，可在 Java `17+` 运行；你的 Java `25` 服务端可以使用。

## 构建

在项目根目录执行：

```bash
# Windows
.\gradlew.bat build

# Linux/macOS
./gradlew build
```

如果你的机器只安装了 Java 25，也可以直接构建；项目会用 `--release 17` 输出兼容 Java 17+ 的 jar。

构建产物：

- Fabric 模组：`mc-server-info-fabric/build/libs/mc-server-info-fabric-1.0.0.jar`
- Paper 插件：`server-info-paper-plugin/build/libs/server-info-paper-plugin-1.0.0.jar`

## 使用

### Fabric 模组

把 `mc-server-info-fabric-1.0.0.jar` 放入 Fabric 服务端 `mods` 文件夹，同时确保服务端安装了 Fabric API。

命令：

- `/serverinfo players`：查看在线玩家列表
- `/serverinfo deaths`：查看在线玩家死亡次数
- `/serverinfo mods`：查看已加载模组数量和名称
- `/serverinfo all`：一次性查看全部信息

权限等级：默认需要 OP 2 级。

### Paper 插件

把 `server-info-paper-plugin-1.0.0.jar` 放入 Paper/Spigot 服务端 `plugins` 文件夹。

命令：

- `/serverinfo players`
- `/serverinfo deaths`
- `/serverinfo plugins`
- `/serverinfo all`

权限：`serverinfo.use`，默认 OP。

> 说明：纯 Bukkit/Paper 插件无法可靠读取 Fabric/Forge 的“模组列表”，所以插件侧展示的是服务端插件列表；模组列表由 Fabric 模组提供。