# 1.20.1 Forge 移植评估

2026-10-21。用户想让 Bot 支持整合包「香草纪元：食旅纪行」2.7.1，这个包是 MC 1.20.1、Forge 47.3.33。我们现在只支持 MC 1.21.1、NeoForge，所以第一步是把核心移植到 1.20.1 Forge 上。这份文档记下试编的结果、选定的做法和还要做的事。

**进度（10-22）**：在分支 `forge-1.20.1`（worktree `G:\mc\muxue-mcbot-platform-1201`，从 main 的 5eb19d7 拉出）上分步提交，没合进 main。拆 1.21.1 层那几步推到了 GitHub（`origin/forge-1.20.1`，到 72552e7）；之后写 1.20.1 层、搭隔离服、跑实测的提交都只在本地，没推送。10-21 用户先叫暂停，当天又说接着做，写完了 1.20.1 层；10-22 搭了 1.20.1 隔离服，跑了第一批动作实测。
- 已经做完的：
  1. 共用代码改成 Java 17 写法；
  2. 事件桥和版本目录；
  3. 垫片第一批：上线和连接、配方、触及距离、零碎的签名差异；
  4. 垫片第二批：寻路；
  5. 垫片第三批：物品数据和 `ResourceLocation`；
  6. 1.20.1 层：`src/forge-1.20.1`（入口和事件桥、`LoaderPlatform`、全部垫片、四个 mixin、`mods.toml`），Forge 构建工程接上资源、mixin、refmap、reobf 和 `controlTest`。做法和两版的差别见下面的“1.20.1 层”一节。
- 离线验证（10-21）：
  - Forge 1.20.1：`build` 通过。共用代码加 1.20.1 层编译没有错误，37 组 `controlTest` 全过（36 组共 1864 项检查加 ActionMethodsTest；10-22 加 `plainFood` 后 1866 项），`reobfJar` 打出 SRG 名的 jar，里面有 refmap 和 manifest 的 `MixinConfigs`。
  - NeoForge 1.21.1：`build check` 照样通过，`controlTest` 的组数和每组检查数和 Forge 一样，`loaderNeutralCheck` 通过。
  - `check-compat` 和 mcp-server 的 compat、version 测试通过（McbotApi 的版本常量挪到了 `TargetPlatform`）。
- 1.20.1 隔离服（10-22，用户同意后搭的，见下面“1.20.1 隔离服”一节）：只有核心一个模组时，jar 能加载，没有 mixin 报错。Bot 也能经 v2 控制口上线：hello 报 1.20.1／forge／47.3.33，claim 后 RCON 的 `list` 里有 Claude，observe、survival-state、look-around 都有回答，8 秒心跳里位置不动、血量满。关服时 Bot 正常下线，日志里没有异常。
- 1.20.1 动作实测（10-22，用户同意，挑了 chop、hunt、gap-jump 三组）：
  - `server-chop-smoke`（discover-resources + gather-resources，挖、拾取、走过去）：7 项全过。第一次跑没过，是脚本过时：10-12 起原木要有树冠才算树（TreeScan），脚本 10-07 以后没改，现在两截树干顶上各放一块不会腐烂的树叶。
  - `server-hunt-smoke`（hunt、换剑、保护起名字的和小羊、拒绝苦力怕和远程怪垫高、吃附魔金苹果）：加 `--skip-golem` 后全过。
    - 吃附魔金苹果第一次被拒（`UNSAFE_FOOD`）：1.20.1 的附魔金苹果是 `EnchantedGoldenAppleItem` 类（只多了附魔光效），`FoodSafety` 只认 `Item` 和 `ItemNameBlockItem`。改成问版本层 `VersionItems.plainFood`，1.20.1 多认这一个类；`SurvivalAlphaTest` 加了两项（两版都跑，44 → 46）。换 jar 后吃下去、少一个、有伤害吸收。
    - 3b 铁傀儡垫高打法那段失败：`NO_TARGET`，“out of reach from the stand”，垫高了但一下没打。脚本注释写着这段“未运行过”，1.21.1 上也没跑过，所以分不清是打法本身还是版本差别；要在 1.21.1 隔离服上也跑一次才知道（要用户同意）。`--skip-golem` 跳过它时报告的 limitations 会写上。
  - `server-gap-jump-smoke`（go-to 跳 1 格沟、贴边退步助跑、跟随测试玩家过沟、2 格沟不跳、南北向沟）：9 项全过。测试玩家用 mineflayer 的 1.20.1 协议连 25569。
  - chop 和 gap-jump 是改 `plainFood` 之前的 jar 跑的；这次只改了食物判断，没重跑。
  - 还没在 1.20.1 上跑过的：放方块、建造、合成、熔炉、战斗（苦力怕、骷髅）、重生、横扫；横扫 mixin 和重生 mixin 只知道注入时没报错，没触发过。
  - 1.21.1 的隔离服实测也还没重跑（要用户同意）。
- 接着做时：
  1. origin/main 10-21 fetch 过，还是 5eb19d7。以后 main 有新提交，问用户要不要先合进来。build-speed 分支改过 `BuildTask`，它进了 main 以后，这里合并会有小冲突。
  2. 在 1.20.1 隔离服上按“检查”一节接着挑实测脚本跑，要用户同意。52 个 `server-*-smoke.mjs` 里只有 chop、hunt、gap-jump 三个改成了认两版隔离服（`scripts/isolated-server.mjs`，见下一节）；别的还写死 1.21.1 隔离服的目录、端口 25568、控制口或协议版本，跑之前照这三个改。
  3. 1.21.1 隔离服实测重跑要用户同意，“检查”一节列了哪些脚本覆盖哪一步。
  4. 什么时候合进 main（v0.1 发版前还是后）由用户定。
  5. 还等用户定：本地这些提交推不推送；hunt 的铁傀儡垫高那段要不要在 1.21.1 隔离服上跑一次，分清是打法还是版本的问题。

## 1.20.1 隔离服

- 目录在该 worktree 的 `runtime/serverbody-1201`（gitignore 里，不进仓库）。Forge 安装器是从官方 maven 下的 `forge-1.20.1-47.3.33-installer.jar`，放在 `runtime/forge-installer`，用 JDK 17 跑 `--installServer` 装的。
- 端口避开 1.21.1 隔离服（25568／25578／8767）：游戏 25569、RCON 25579、控制口 8768（写在 `config/mcbot-server-control/server.json`，worldId 是 `serverbody-1201`）。平坦世界、生存、离线模式。
- `mods` 里只有 `build/libs` 的 `mcbot-server-control-forge1201-<版本>.jar`。换 jar 前先关服。
- 开服：在服务器目录跑 `D:\Java\jdk-17\bin\java.exe @user_jvm_args.txt @libraries/net/minecraftforge/forge/1.20.1-47.3.33/win_args.txt nogui`。关服：`MC_SERVER_DIR=<服务器目录> node scripts/rcon.mjs stop`。
- 实测脚本：`scripts/isolated-server.mjs` 按服务器目录里装的加载器认出是 1.21.1（NeoForge 21.1）还是 1.20.1（Forge 1.20.1-*），核对游戏端口是不是那一版隔离服的（25568／25569），再给出测试玩家要的协议版本和端口、效果的 NBT 键（1.21.1 `active_effects`，1.20.1 `ActiveEffects`）。`MC_SERVER_DIR` 指向哪个隔离服就测哪个。实测脚本要用 bash 跑（PowerShell 跑过一次退出码 9、没有输出）：`MC_SERVER_DIR='G:\mc\muxue-mcbot-platform-1201\runtime\serverbody-1201' node scripts/server-chop-smoke.mjs --allow-fixture`。
- 日志里的 `No key layers in MapLike[{}]` 是 server.properties 没写平坦世界的层设置，1.20.1 会退回默认的平坦层（Bot 站在 y -60），不影响。

## 整合包

- 服务端包是 `香草纪元：食旅纪行 Server2.7.1.zip`，1.6 GB，里面有 414 个模组 jar。模组清单在 `runtime/forge1201/vefc-server-mods.txt`（本地，不进仓库）。
- 加载器是 Forge 47.3.33（不是 NeoForge）。包里还带了 Sinytra Connector（用来跑 Fabric 模组）和 KubeJS。
- 和我们的附属模组对得上的有：
  - 农夫乐事 1.2.8，外加几十个 Delight 附属；
  - 森罗厨房 1.3.0；
  - 精致背包 3.23.5；
  - 铁炉 4.1.6。

  这些都是 1.20.1 的版本，和 `compat.json` 里锁的不一样。
- 路线里排着的车万女仆 1.5.3、Handcrafted 3.0.6 也在包里。包里用的是 Refined Storage，没有 AE2；也没有 YSM。
- 运行时可能碍事的：
  - Open Parties and Claims：领地可能拦住 Bot；
  - servercore、immersive_optimization、mobtimizations：会降 tick；
  - Better Combat：改了攻击，可能和 Bot 的战斗冲突；
  - Connector：Fabric 模组的 mixin 也会加载进来。
- 旧的 Mineflayer 身体进不了装了几百个模组的 Forge 服务器（要过模组握手）。所以只能走服务端身体，也就是移植核心。

## 试编

试编工程在 `mods/mcbot-server-control-forge1201`。它用 ModDevGradle Legacy，Forge `1.20.1-47.3.33`、Java 17，直接编译 `mods/mcbot-server-control/src/main/java`，源码一行没改。复现：

```pwsh
$env:JAVA_HOME = 'D:\Java\jdk-21'
./gradlew.bat compileJava --max-workers 2 "-Dorg.gradle.java.installations.paths=D:\Java\jdk-17,D:\Java\jdk-21"
```

第一次要下载并反编译 1.20.1 和 Forge，大约 5 分半。原始报错在 `runtime/forge1201/compile-errors.log`，分组脚本是同目录的 `javac-groups.mjs`。

**结果**：107 个源文件里，64 个原样编译通过，43 个出错，一共 396 个错误。分组如下（每条错误只算进第一组对上的）：

| 类别 | 错误数 | 主要文件 | 怎么改 |
|---|---|---|---|
| 物品组件、附魔、药水、食物、属性（1.20.5／1.21 改的） | 131 | ItemDescriptions 23、GuardCombat 21、ArmourAssessment 14、ProduceTask 14、VanillaWorkstations 12、SurvivalActions 10、ToolAssessment 9、FoodSafety 9 | `DataComponents` 换回 NBT／`PotionUtils`／`EnchantmentHelper`，附魔从数据驱动的 Holder 换回 `Enchantment` 对象，`FoodProperties` 换旧 getter |
| NeoForge → Forge（事件、能力、模组列表） | 128 | ServerController 61、McbotServerControl 31、ValidationProtection 12、NeoForgePlatform 11 | 都在登记的加载器文件里。事件改名（受伤、拾取、tick），`IItemHandler` 改走 `LazyOptional`。Forge 1.20.1 没有 `SweepAttackEvent`，要自己写 mixin |
| Java 21 → 17 | 43 | 分散在 16 个文件 | `getFirst/getLast/reversed/removeFirst`、`Math.clamp` 换成 17 有的写法，纯机械 |
| 寻路 PathType | 32 | NativeNavigation 25、GuardCombat 7 | `PathType` 换回 `BlockPathTypes`；`getPathTypeStatic`、`PathfindingContext` 的签名不同 |
| Bot 上线和连接（1.20.2 加的配置阶段） | 25 | ServerController、BodyPlayer、VirtualConnection、NativeRespawn、两个 mixin | 1.20.1 没有 `CommonListenerCookie`、`ClientInformation`、`ServerCommonPacketListenerImpl`，`placeNewPlayer` 和重生要按旧签名重写 |
| 玩家触及距离（1.20.5 才变成属性） | 17 | 分散在 12 个文件 | 换成 Forge 的 `BLOCK_REACH`／`ENTITY_REACH` 属性，或者用常量 |
| 其他签名变化 | 10 | SurvivalActions、VirtualConnection、PickupItem、FarmTask | `hasCorrectToolForDrops`、`canPlaceLiquid`、`isValidBonemealTarget`、`ItemEntity.getTarget` 等 |
| 1.20.1 里没有的内容 | 6 | HuntTask、LookAround、GuardCombat、BuildTask | 旋风人、试炼刷怪笼、宝库、`Leashable` 拿掉或者换掉 |
| 配方 RecipeHolder／RecipeInput | 4 | VanillaWorkstations、StationQuery | 1.20.1 直接用 `Recipe`，输入用 `Container` |

**试编没覆盖到的**（396 只是下限）：

- javac 遇到解析不了的类型会跳过后面的检查，改完一批还会冒出新的错误。
- mixin 没验证。试编工程没配 mixin 和 refmap，注入点要到运行时才核对。
  - `VirtualPayloadMixin` 的目标类在 1.20.1 里不存在；
  - `PlayerList.respawn` 里 `new ServerPlayer` 的参数不同；
  - `mixins.json` 的 `compatibilityLevel` 要改成 `JAVA_17`。
- `GuardCombat` 按 Mojang 名反射 `Creeper` 的 `explosionRadius`、`maxSwell`。Forge 1.20.1 正式环境用的是 SRG 名，这两个字段会找不到，代码就退回原版数值，不会崩。要改成 `ObfuscationReflectionHelper` 或者 accessor。
- 37 个测试文件没编译。`mods.toml`、重新混淆（reobf）没做。
- 64 个“编译通过”的文件只是能编译，行为对不对要等隔离服实测。

## 版本层的做法（10-21 用户选了“共用代码加版本层”）

**目录**
- `mods/mcbot-server-control/src/main/java`：两版共用的代码。
  - 原地不动，方便 build-speed、build-design 这些分支以后合并。
  - 里面不准出现 `net.neoforged` 和 `net.minecraftforge`，也不准用 Java 17 没有的接口。
- `mods/mcbot-server-control/src/neoforge-1.21.1/{java,resources}` 和 `src/forge-1.20.1/{java,resources}`：每个版本一份，放这些：
  - 模组入口；
  - `LoaderPlatform` 的实现；
  - 事件桥；
  - 版本垫片（下面说）；
  - 只属于这个版本的 mixin 和 mixin 配置；
  - `neoforge.mods.toml` 或 `mods.toml`。
- 两个构建：
  - `mods/mcbot-server-control/build.gradle`（NeoForge 1.21.1）编 `main` 加 `neoforge-1.21.1`。
  - `mods/mcbot-server-control-forge1201/build.gradle`（Forge 1.20.1，ModDevGradle Legacy）编同一份 `main` 加 `forge-1.20.1`。它的 `mod_version` 从核心的 `gradle.properties` 读，不另写一份，免得 `set-version.mjs` 只改到一边。
- 公开接口 `api/` 只用两个版本都有的类型，附属模组编译时只认它。

**版本垫片**（1.21.1 的在 `src/neoforge-1.21.1/java/com/mcbot/servercontrol/`）
- 垫片和共用代码在同一个包 `com.mcbot.servercontrol` 里，都是包内可见。两个版本目录各放一份同名、同签名的类，共用代码直接调用；编译时只会带上其中一份，哪边少了方法，那边就编不过。
- 现有的垫片：

  | 类 | 管什么 |
  |---|---|
  | `Version` | 一两行的差异：触及距离、两个物品是否相同、按位置判断工具能不能掉落、装水、骨粉、掉落物指定的拾取人、使用物品的包、读压缩 NBT、暂停、全员可用命令、拴绳、旋风人、火把、试炼方块、`ResourceLocation`、盔甲槽、方块实体的存档数据 |
  | `VersionItems` | 物品数据：有没有额外数据、药水、附魔（含诅咒和绑定）、损耗、改名、修理花费、其它数据、盔甲点数、食物、组件编码、默认堆叠数、附魔台线索 |
  | `VersionRecipes` | 配方：按类型取全部、烧炼、切石机选项、酿造 |
  | `VersionPath`、`RouteEvaluatorBase` | 寻路的格子类型和搜索中的状态。格子类型放在 `var` 里，和垫片常量比较（1.21.1 是 `PathType`，1.20.1 是 `BlockPathTypes`，常量名一样） |
  | `BodyPlayerBase`、`GameListenerBase`、`VirtualConnection`、`RespawnSeam` | Bot 上线、连接、重生。`BodyPlayer`、`VirtualGameListener` 留在共用代码，继承这两个基类 |
  | `McbotServerControl`、`NeoForgePlatform`（1.20.1 是 `ForgePlatform`） | 模组入口、事件桥、`LoaderPlatform` 的实现 |
  | `api/TargetPlatform` | 这个构建对应的游戏版本、加载器名和最低加载器版本。`McbotApi.MINECRAFT`、`McbotApi.LOADER_MIN`（原来的 `NEOFORGE`）和 hello 里的 `platform` 都读它，`check-compat` 读 1.21.1 那份 |

  10-21 写 1.20.1 层时又加了几个：`Version.creeperMaxSwell`、`creeperExplosionRadius`（原来共用代码按 Mojang 名反射，Forge 正式环境是 SRG 名会找不到），`Version.oresTag`、`stonesTag`（约定标签，见下），1.20.1 的 `SweepSeam`（给横扫 mixin 调）。

- 共用代码里放两版通用的中立类型：`IdRecipe`（配方和它的 id）、`ItemData`（数据种类、附魔的 id 和等级）、`FoodSafety.Food`（饱和度按点数）。
- 1.21.1 的垫片方法都是把原来那行代码原样搬过去，逻辑没改。报错文案和 `key` 里各段的顺序都留在共用代码里。

**事件桥**（已做）
- `ServerController`、`SurvivalActions`、`ValidationProtection`、`RespawnValidationFixture` 不再接收、也不再注册加载器事件。它们只提供普通方法，参数是玩家、物品、伤害来源这些原版对象；要取消就返回 true。
- 1.21.1 的 `McbotServerControl` 注册全部监听，优先级和“已取消的也收”都照原来的，负责拆事件、按返回值取消。
- 涉及的事件：聊天、拾取前／后、吃完东西、受伤后、攻击和即将受伤（保护和误伤）、横扫、箭的标记、踩耕地、死亡、掉落、tick、开服／关服、验收夹具的命令和重生。
- Bot 发言走 `LoaderPlatform.chatAs`：先发一个聊天事件，让别的模组改或拦。默认实现返回 null，当作被拦。
- Forge 1.20.1 没有横扫事件，要写一个 mixin，或者靠“即将受伤”那一道挡住。

**mixin**
- `BlockItemInvoker`、`ServerPlayerGameModeAccessor` 两版都能用，留在共用的 `mcbot-server-control.mixins.json`，`compatibilityLevel` 已改成 `JAVA_17`。
- `VirtualPayloadMixin`、`PlayerListRespawnMixin` 各版本一份，放在包 `com.mcbot.servercontrol.versionmixin`，配置是 `mcbot-server-control.version.mixins.json`。
- NeoForge 的 `neoforge.mods.toml` 模板还在 `src/main/templates`，因为 `check-compat` 和版本测试按这个路径读。两份 mixin 配置都登记在里面。
- Forge 1.20.1（10-21 已配）：
  - 版本 mixin 有四个：`PlayerListRespawnMixin`（1.20.1 的 `respawn` 签名）、`PlayerSweepMixin`、`ItemEntityAccessor`（1.20.1 没有掉落物指定拾取人的 getter）、`CreeperAccessor`。没有 `VirtualPayloadMixin`：Forge 1.20.1 发包时不查客户端协商过的通道，而且 Bot 的包都被 `VirtualGameListener.send` 接走了。
  - Forge 47 不读 mods.toml 里的 `[[mixins]]`，mixin 配置写在 jar 的 manifest（`MixinConfigs`）里。模板在 `src/forge-1.20.1/templates/META-INF/mods.toml`。
  - refmap 由 mixin 0.8.5 的注解处理器生成（`mcbot-server-control.refmap.json`）。共用的 mixin 配置不带 refmap 键（NeoForge 用 Mojang 名，用不着），Forge 构建在 `processResources` 里给它加上；1.20.1 的版本配置自己写了。
  - 给服务器用的是 `build/libs` 里 reobf 过的 jar（方法名是 SRG 的 `m_xxx_`）；`build/devlibs` 里是开发环境用的 Mojang 名版本，不能拿去用。

**检查**
- `loaderNeutralCheck`（已改）：整个 `src/main/java` 里不准出现 `net.neoforged`、`net.minecraftforge`。
- Java 17 没法在 NeoForge 那边检查：1.21.1 的类是 Java 21 字节码，不能用 `--release 17` 编。所以真正的检查是 Forge 1.20.1 能编过，已写进开发说明的离线验证。测试代码也一样：10-21 第一次在 Forge 上编测试，又改了 9 个测试文件里的 Java 21 写法（`getFirst`、`reversed`，以及 Java 17 的 `HttpClient` 不能放进 try-with-resources）。
- 两边都编过、两边的 `controlTest` 都过，才算改完。Forge 构建：在 `mods/mcbot-server-control-forge1201` 跑 `./gradlew.bat build`（`JAVA_HOME` 指 JDK 21 跑 Gradle，`-Dorg.gradle.java.installations.paths` 要能找到 JDK 17），`check` 依赖 `controlTest`。
- 测试里写死的版本号改成读 `TargetPlatform`（`WorkstationCoreTest` 的加载器版本、`GenericItemSlotsTest` 的假加载器），同一份测试在两版各跑一次。
- 物品数据这一批没有单元测试覆盖：`ItemDescriptions`、`ArmourAssessment`、`DefenseWeaponSafety`、`FoodSafety.assess`、药水这些路径都要游戏里的物品。`build check` 通过只能说明能编译，要靠实测：
  - 生存：损耗、改名；
  - ore-alpha：精准采集、时运；
  - respawn、dead-save：损耗加改名；
  - content：`custom_data`；
  - station、machine-wait：酿造、附魔台；
  - navigation-defense、survival-alpha：防身武器、吃东西、穿戴；
  - guard 系列、hunt：武器和盾牌的检查；
  - pillar：蓝图里的方块 id；
  - resource-tags、mod-resources：资源选择器和掉落（`ResourceLocation`、精准采集的测试工具）；
  - workstation、review-fix：熔炉的存档数据、放料的堆叠上限。
- `assess-armour`（`ArmourAssessment` 读盔甲点数、诅咒、绑定）没有实测脚本，`ArmourChoiceTest` 只测判断，不读物品。实测全过也不代表它验过。

**两版输出要一样**
- `ItemDescriptions.key` 和 `describe`、回执和观察的 JSON，在 1.20.1 上要和 1.21.1 一字不差（`potion=`、`enchantments=`、`damage=`、`name=`、`repairCost=`），因为运行端和它的测试按这些字符串认。
- 物品的 `components` 是线上协议（[server_body_protocol.md](server_body_protocol.md)），用 1.21 的组件 id 和 1.21 的形状：`"minecraft:damage"`、`"minecraft:enchantments": {levels: {...}}`、`"minecraft:custom_name"`……
  - 按这些键读的有：client-runtime 的 `events.ts`、`survival-tasks.ts`，`SurvivalActions`、`ItemInteractions`（`minecraft:damage`），还有实测脚本。
  - 1.20.1 的 `VersionItems.encodeData` 要把 NBT 翻成同样的键和形状。已知的几种照着翻：损耗、附魔、存储附魔、改名、修理花费、药水。别的 NBT 翻不了就让它失败，走现有的 UNSUPPORTED 或 `componentsComplete=false`，不能随手给出另一种形状。

**jar 名**：现在构建出来叫 `mcbot-server-control-forge1201-<版本>.jar`。WebUI 和 `start-server-play.mjs` 按 `^mcbot-server-control-.*\.jar$` 找核心，这个名字也会被当成核心，分不出版本。要改的是 Node 侧的匹配和插件页的版本判断，到 Node 侧那一步再定。

**顺序**
1. 共用代码改成 Java 17 写法（10-21 已提交）：
   - `getFirst/getLast/removeFirst/removeLast/addFirst` 换成下标；
   - `reversed()` 换成 `Collections.reverse`；
   - `Math.clamp` 换成 `Mth.clamp`；
   - Gson 的 `JsonObject.isEmpty()` 换成 `size()`，因为 1.20.1 带的 Gson 2.10 没有它。
2. 拆出 1.21.1 层：文件搬家、事件桥、垫片，1.21.1 行为不变。
   - 10-21 已分四步提交，离线检查通过。
   - 还差 1.21.1 隔离服实测重跑。
   - 这一步会改 main 的核心。合进 main 的时机由用户定：v0.1 发版前还是发版后。build-speed 分支改过 `BuildTask`，合并时会有小冲突。
3. 写 1.20.1 层，直到编译和 `controlTest` 都过（10-21 已提交，离线检查通过）。
4. 搭 1.20.1 隔离服，跑实测。
5. 附属模组、Node 侧、整合包试玩。

## 1.20.1 层（10-21 写完）

对着 Forge 1.20.1-47.3.33 的反编译源码写（`build/moddev/artifacts/forge-1.20.1-47.3.33-sources.jar`）。

**事件桥**（`src/forge-1.20.1/.../McbotServerControl.java`）：优先级和“已取消的也收”照 1.21.1。和 NeoForge 不一样的地方：
- 拾取前：Forge 的 `EntityItemPickupEvent` 可以取消，模组（背包的拾取升级）就是靠取消它拦下原版拾取的。所以两次调用都注册成“已取消的也收”，`vanillaPickupStopped` 取 `isCanceled()`。
- 拾取后：`PlayerEvent.ItemPickupEvent` 只给拾起的那部分，原来的堆叠按 `ItemEntity.playerTouch` 的写法拼回来（拾起的加上地上剩下的）。别的模组让拾取前的事件答 `ALLOW` 时，物品不进背包，拾起数是 0（`getStack()` 是空堆叠），这种不往下传。
- 吃完：Forge 的事件没有手，用 `getUsedItemHand()`。`stopUsingItem` 在事件之后才调，这时还取得到。
- 受伤后：Forge 1.20.1 的 `LivingDamageEvent` 在扣血之前发（护甲和别的模组都算过了）。LOWEST、不收已取消的，基本等于“会扣掉的伤害”。
- 即将受伤：`LivingAttackEvent`（保护和误伤两道都挂在它上面）。
- 横扫：Forge 1.20.1 没有横扫事件，而且横扫是先击退再伤害，只靠伤害那道挡不住击退。用 `PlayerSweepMixin` 改 `Player.attack` 里唯一一处 `canPerformAction(SWORD_SWEEP)`：Bot 在单目标防卫里时答“不能横扫”。
  - 这是 `@Redirect`、`require=1`：别的模组也 redirect 同一处调用的话，加载时会直接失败。整合包里的 Better Combat 1.8.6 也改 `Player.attack`，看过它的字节码：横扫那处用的是 `@ModifyVariable`（存横扫布尔值那一步），另外 redirect 的是取手上物品的调用，和我们不是同一个注入点，应该能共存。没在运行时核过，上整合包前要看一眼加载日志。
- tick：`TickEvent.ServerTickEvent` 只取 START。

**物品数据**（`VersionItems`）
- 新建的可损耗物品带 `{Damage:0}`，算“没有额外数据”；`otherData` 也跳过损耗 0。
- 药水：没有 `Potion` 键或是 `minecraft:empty` 时给 null。
- 附魔：读 `Enchantments`／`StoredEnchantments` 的原始列表，按物品上的顺序；`nonCurseLevels` 只读 `Enchantments`（1.20.1 的 `EnchantmentHelper.getEnchantments` 对附魔书会读存储附魔，和 1.21 不一样，所以不用它）。附魔台线索号是附魔注册表的数字 id。
- `otherData` 按 NBT 键（`display`、`BlockEntityTag` 拆到里面一层）对到 `ItemData.Kind`，名字用它在 1.21 变成的组件 id（`minecraft:dyed_color`、`minecraft:unbreakable`……）；模组自己的数据叫 `minecraft:custom_data`，和 1.21 一样。
- `encodeData`（线上协议的 `components`）：
  - 照着翻的：损耗、修理花费、附魔、存储附魔（`{levels: {...}}`）、改名和说明（纯文字给字符串，带样式的给复合标签）、药水（`potion`、`custom_color`）。可损耗物品总带 `minecraft:damage`，药水和药箭总带 `minecraft:potion_contents`，和 1.21 列出默认组件一样。
  - 模组的数据放进 `minecraft:custom_data`，原样保留。
  - 别的原版 NBT（`HideFlags`、`display.color`、`CustomPotionEffects`、`BlockEntityTag`……）翻不了，整个返回空，走现有的 `UNSUPPORTED`／`componentsComplete=false`，不给另一种形状。哪些键算原版，看 `VersionItems.COMPONENTS` 那张表（键名对着 1.20.1 源码核过，比如谜之炖菜是 `Effects`）；表里没有的才当模组数据，所以漏登记一个原版键，它就会被错放进 `custom_data`。
  - 1.21 会列出所有默认组件（最大堆叠、稀有度、空的附魔……），1.20.1 只列上面这些。服务端自己的比较都是同一版本前后比，运行端只按键读（没有 `minecraft:enchantments` 当作没附魔），所以不影响；但两版的 `components` 不会一字不差。
- 食物：饱和度按点数（营养 × 系数 × 2），时长用 `getUseDuration`，炖菜（`BowlFoodItem`）吃完剩碗。哪些物品类按普通食物吃由 `VersionItems.plainFood` 定：两版都是 `Item`、`ItemNameBlockItem`，1.20.1 多一个 `EnchantedGoldenAppleItem`（1.21 里附魔金苹果就是 `Item`）。两版 `Items.java` 里带 `.food(` 的注册对过，用子类、而另一版用 `Item` 的只有附魔金苹果和三种炖菜。
- 熔炉和酿造台的存档键（`BurnTime`、`CookTime`、`CookTimeTotal`、`BrewTime`）两版一样。

**和 1.21.1 不一样、这次没改的**（要定的时候再说）
- 约定标签：Forge 1.20.1 是 `forge:ores`、`forge:stone`，不是 `c:ores`、`c:stones`。核心认矿石和石头已经改走 `Version.oresTag`、`stonesTag`；但运行端工具说明和陪挖的提示里写的是 `#c:ores`，模型照着传，1.20.1 上这个标签多半是空的。Node 侧那一步要按版本换说明，或者服务端把 `#c:` 映射过去。
- 炖菜：`FoodSafety` 只放行 `Item` 和 `ItemNameBlockItem` 两个类，1.20.1 的炖菜是 `BowlFoodItem`，会被当成没核过的实现（`UNVERIFIED_FOOD_IMPLEMENTATION`）。1.21.1 上炖菜能吃。要放开只差在 1.20.1 的 `plainFood` 里加 `BowlFoodItem`，但它吃完换碗那一步没进游戏试过。
- 物品槽：Forge 1.20.1 的物品能力只挂在方块实体上（`ForgePlatform.itemSlots`），NeoForge 1.21 还会问方块本身。
- 加载器版本：`McbotApi.platformMatches` 认“最低版本的前两段相同、最后一段不小于它”，Forge 是 `47.3.x`（≥ 33）。47.4.x 也是 1.20.1，但现在会被当成不支持。整合包用的是 47.3.33，不受影响。
- 暂停：1.20.1 只在客户端的内置服务器上有暂停标志，`Version.paused` 给 false。没开局域网的单人世界才会暂停，而 `HostingRules` 本来就拒绝没开局域网的世界。
- 掉落物的指定拾取人、Creeper 的两个私有字段，1.20.1 用 accessor mixin 读。

## 两种做法（10-21 已选第 2 种）

1. **单独分支**：在 `forge-1.20.1` 分支上直接改核心。
   - 最快能玩上。
   - 以后核心每改一处（比如 build-speed 的 C'），都要手工再搬一遍，两边会越差越远。
2. **共用代码加版本层**：64 个文件本来就能共用；有差异的点包进几个接口，每个版本各写一份实现。这些点有：上线和连接、物品比较和描述、附魔等级、食物和药水、寻路格子类型、配方、触及距离、事件。
   - Java 21 → 17 的 43 处直接改在 main 上，再加一个检查，免得 `getFirst()` 又写回来。
   - 先多花 3～4 天。它会动到 main 的代码，1.21.1 的实测要重跑一遍。
   - 以后改一处，两个版本都有。

[工作站设计](workstation_design.md)「加载器和版本」第 6 条原来写的是“不追求一份代码同时编译多个游戏版本”（按 1.21.x 之间的小改动写的）。用户选了做法 2 以后，第一步已经把它改成共用代码加版本层，第 1、5 条也按拆好的结构改了。

## 估时（没做过，粗估）

**(a) 核心移植**
- 编译通过、离线测试过：约 6～8.5 天（Java 17 半天、加载器 1～1.5 天、物品组件等 1.5～2 天、寻路 0.5～1 天、上线和 mixin 1～1.5 天、其余 0.5～1 天、测试和元数据 1 天）。
- 搭 1.20.1 Forge 隔离服，smoke 脚本加版本参数，全部重跑、修行为差异：3～5 天。
- 选做法 2 再加 3～4 天。

**(b) 这个整合包**（在 (a) 之上）
- 附属模组按包里的版本重做：2～4 天。农夫乐事最值，包里几十个 Delight 附属用的都是它的砧板和厨锅。森罗厨房 1.3.0 和我们锁的 1.6.0 差得多。
- 在 414 个模组的服务端上试：2～5 天，不确定性最大（领地、降 tick、Better Combat、Connector）。
- Node 侧：
  - `compat.json` 现在只有一个 `platform`，WebUI 插件页会拒装 1.20.1；
  - `short_grass` 在 1.20.1 叫 `grass`，`mcp-server` 的蓝图和画图写死了 1.21.1；
  - 发布时要出两套核心。

  合计 2～3 天。
- 包里没适配的做饭机器（Let's Do 系列、Brewin' and Chewin'、Farmer's Respite、Crock Pot……）：每台 0.5～2 天，没算在内。先看能不能走通用物品槽（`machine-items`）。

合计约 3～5 周。离线编译已实测；隔离服和真实模型还没有任何证据。
