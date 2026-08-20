# MC Server Info Suite

一个用于 Minecraft 服务端的信息查询套件，包含：

- `mc-server-info-fabric`：Fabric 服务端模组，可查询在线玩家、在线玩家死亡次数、当前加载模组数量和名称。
- `server-info-paper-plugin`：Paper/Bukkit 插件，可在插件服查询在线玩家、死亡次数、已加载插件数量和名称。

两边都内置了一个轻量 Web API，支持用 HTTP 查询在线玩家、死亡次数、模组/插件列表，适合配合面板或外部程序使用。

默认目标版本：Minecraft `1.20.1`。源码按 Java `17` 字节码编译，建议使用 JDK `17` 或 `21` 执行 Gradle 构建。

## 构建

在项目根目录执行：

```bash
# Windows
.\gradlew.bat build

# Linux/macOS
./gradlew build
```

如果机器同时安装了多个 JDK，可临时指定 Gradle 运行 JDK：

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat build
```

说明：产物使用 `--release 17` 输出 Java 17 字节码，但 Gradle/Loom 本身仍建议运行在 JDK 17/21 上。

构建产物：

- Fabric 模组：`mc-server-info-fabric/build/libs/mc-server-info-fabric-1.0.1.jar`
- Paper 插件：`server-info-paper-plugin/build/libs/server-info-paper-plugin-1.0.1.jar`

## 使用

### Fabric 模组

把 `mc-server-info-fabric-1.0.1.jar` 放入 Fabric 服务端 `mods` 文件夹，同时确保服务端安装了 Fabric API。

命令：

- `/serverinfo players`：查看在线玩家列表
- `/serverinfo deaths`：查看在线玩家死亡次数
- `/serverinfo mods`：查看已加载模组数量和名称
- `/serverinfo webapi`：查看 Web API 地址和 token
- `/serverinfo all`：一次性查看全部信息

权限等级：默认需要 OP 2 级。

### Paper 插件

把 `server-info-paper-plugin-1.0.1.jar` 放入 Paper/Spigot 服务端 `plugins` 文件夹。

命令：

- `/serverinfo players`
- `/serverinfo deaths`
- `/serverinfo plugins`
- `/serverinfo webapi`
- `/serverinfo all`

权限：`serverinfo.use`，默认 OP。

> 说明：纯 Bukkit/Paper 插件无法可靠读取 Fabric/Forge 的“模组列表”，所以插件侧展示的是服务端插件列表；模组列表由 Fabric 模组提供。

## 配置文件

首次启动后会生成：

- Fabric：`config/mc_server_info/server-info.properties`
- Paper：`plugins/ServerInfoPlugin/server-info.properties`

配置项：

```properties
webApiEnabled=true
webApiHost=127.0.0.1
webApiPort=47831
webApiToken=自动生成
```

访问示例：

```text
http://127.0.0.1:47831/serverinfo?token=你的token
http://127.0.0.1:47831/serverinfo/players?token=你的token
http://127.0.0.1:47831/serverinfo/deaths?token=你的token
http://127.0.0.1:47831/serverinfo/mods?token=你的token
```

Paper 端把最后一个路径换成：

```text
http://127.0.0.1:47832/serverinfo/plugins?token=你的token
```