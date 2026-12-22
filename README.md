# 龙蛋复活 · Dragon Respawn

在 Minecraft Java 版 1.20.1 里喝下龙息，学会产蛋。把蛋提前放在基地、矿井或其他维度，死亡后就能选一枚破壳重生，获得这一条命的飞行和喷息能力。

## 下载与安装

从 [GitHub Releases](https://github.com/Apical-7280/DragonRespawn/releases/latest) 下载与你的加载器匹配的一个 JAR，放进对应游戏实例的 `mods` 目录。使用 Java 17。联机时，客户端和服务器都要安装同一版模组及其依赖。

| 加载器 | 下载 | 测试环境 |
| --- | --- | --- |
| Fabric | [Fabric 1.20.1](https://github.com/Apical-7280/DragonRespawn/releases/download/v1.0.0/dragonrespawn-fabric-1.20.1-1.0.0.jar) | Fabric Loader 0.17.3，另装 [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=1.20.1) 0.92.12+1.20.1 |
| Forge | [Forge 1.20.1](https://github.com/Apical-7280/DragonRespawn/releases/download/v1.0.0/dragonrespawn-forge-1.20.1-1.0.0.jar) | Forge 47.3.0，无额外前置 |

## 怎么玩

1. **喝龙息**　手持原版龙息，对着空气长按使用键 1.6 秒。第一次喝完永久解锁产蛋，生存模式返还玻璃瓶。
2. **按 G 产蛋**　第一枚可以立即产出。之后每 5 分钟可再产一枚，再喝一瓶龙息能重置冷却。蛋进入背包，背包满时掉在脚边。
3. **放置复生龙蛋**　右键把蛋放在坚实地面上，蛋正上方留一格空气。可以先用铁砧命名，方便区分多个地点。放置者是这枚蛋的主人。
4. **选择重生方式**　死亡界面用左右箭头查看各枚蛋的名字、维度和坐标。点击「消耗龙蛋复活」会在该蛋所在的位置复活，并消耗它。点原版「重生」则保留所有备用蛋，照常回到原重生点。
5. **使用龙的能力**　双击跳跃键开启或关闭创造式飞行，按住跳跃上升、潜行下降。按 R 向前方喷出锥形龙息，射程 12 格，基础魔法伤害 8 点，冷却 3 秒。实体墙可阻挡龙息，攻击遵守服务器 PvP 设置。

按键可在「选项 → 控制 → 按键绑定 → 龙蛋复活」中修改。

![死亡界面中选择复生龙蛋](docs/death.png)

## 复活规则

- **飞行和喷息只持续到本次生命结束**。下一次死亡时，可以消耗另一枚提前放好的蛋重新获得能力。普通重生不会附带能力，永久产蛋资格仍然保留。
- 复活保留原游戏模式、床或重生锚记录。物品和经验沿用原版死亡规则。复活不会自动授予创造物品、无敌或保留背包。
- 背包中的蛋和原版末影龙蛋都不能用于复活。复生龙蛋可挖走，重新放置后绑定新位置和新主人。其他玩家也能挖走它，建议妥善保管。
- 不安全的位置会提示并保留龙蛋。请确保上方一格为空气，下方有稳固、无液体的地面，避开岩浆块和仙人掌。周围的怪物和环境仍能造成伤害。
- 支持跨维度复活。极限模式沿用原版规则。服务器开启 `doImmediateRespawn` 会跳过死亡界面，想手动选蛋时请保持该规则为 `false`。

## 快速体验

在允许指令的测试世界中执行 `/give @s minecraft:dragon_breath 2`，分两次喝下，每次喝完按 G 并放蛋，再用 `/kill @s` 测试。也可以直接用 `/give @s dragonrespawn:rebirth_egg 2` 测试放置与复活。

## 构建和验证

两个加载器独立构建，共用 `common/src/main` 中的玩法、存档、界面和资源。Fabric 构建推荐 JDK 21，Forge 构建使用 JDK 17。两个发布包都以 Java 17 为运行目标。

| 平台 | 在仓库根目录构建（Windows） | 游戏内集成测试 |
| --- | --- | --- |
| Fabric | `fabric\gradlew.bat -p fabric clean build` | `fabric\gradlew.bat -p fabric -PsmokeTest runClient` |
| Forge | `forge\gradlew.bat -p forge clean build` | `forge\gradlew.bat -p forge -PsmokeTest runClient` |

macOS 和 Linux 将命令开头换成 `./fabric/gradlew` 或 `./forge/gradlew`。成品位于各自的 `build/libs`，请选择不带 `-sources` 的 JAR。

集成测试需要图形环境。它在独立的 `runSmoke` 目录创建新世界，检查饮用、产蛋冷却、拆除重放、危险位置、跨维度复活、双击飞行、龙息伤害与遮挡、备用蛋和普通重生。成功时输出 `DRAGON QA PASSED` 并自动退出。测试代码仅在指定 `-PsmokeTest` 时编译。
