# cfx-compat-spookydoors

[ControlFlex](https://www.curseforge.com/minecraft/mc-mods/control-flex) 的 Spooky Doors 手柄桥：
用左摇杆抓住门，推或拉，而不是左右晃鼠标。

[English](README.md)

Minecraft **1.21.1**，同时支持 **NeoForge** 与 **Fabric**。

## 为什么要单独做一个桥

Spooky Doors 没有开放"操作这扇门"的 API。它自己监听 `MouseHandler.onPress` 与
`MouseHandler.onMove` 并对水平位移做积分，所以不碰它代码的唯一入口，就是重放真实鼠标会发出的
调用：按下使用键、按住期间累加位移、松手。本桥做的正是这件事，门的状态、音效与服务端同步仍由
门模组自己负责。

把这段逻辑留在兼容模组而不是塞进 ControlFlex 核心，核心才能不依赖任何第三方模组；这里出问题也
只影响本模组，不会波及所有玩家。

## 工作方式

* `MouseHandlerAccessor`（对 `MouseHandler` 的 mixin accessor/invoker）直达 Spooky Doors 注入的
  私有 `onPress` / `onMove`。`onMove` 收的是**绝对**光标坐标，因此桥自己维护一个虚拟光标，抓门
  那一刻用真实坐标做种子，第一次移动才不会跳。位移的符号只带门的合页方向（`DoorSide`），因为门
  模组对左合页会翻转鼠标位移；它的另一次翻转（玩家站位）刻意不补偿——正因如此，站在门背后推是关门、
  拉才是开门。
* 注入按下之前，`DoorTargeting` 会把门模组自己的抓取条件重新核一遍——`spookydoors:doors` /
  `excluded_doors` 标签、门类型、`haunts_doors` / `exorcises_doors` 物品，以及每扇门的 `spooky`
  标记（反射读取）。被拒的按下会落到原版使用逻辑上，变成放方块，所以这种按下绝不能发。
* `DragRate` 把输入换算成鼠标位移。模拟输入（摇杆方向、扳机）按速度积分按下量；数字输入
  （面板键、键盘）没有行程可读，步长由触发模式决定：HOLD 每 tick 推进 5% 行程（全程约一秒），
  PRESS 这类单次模式在触发的那一 tick 走 15%。
* 全部逻辑挂在 ControlFlex 的 SPI 插件（`SpookyDoorsPlugin`）上，ControlFlex 没就绪就什么都不做。

## 动作

以 ControlFlex 原生动作注册（不是伪 `KeyMapping`，不进原版按键页、不写全局键状态）。它们是
**普通游戏层动作**，和别的层动作出现在同一份绑定列表里——刻意不设 `groupModId`：core 会把带分组的
动作从全局层页面里藏起来，而按键冲突恰恰要在那里才看得见：

| 动作 | Id |
|---|---|
| 抓住门 | `cfx_compat_spookydoors:grab` |
| 推门 | `cfx_compat_spookydoors:push` |
| 拉门 | `cfx_compat_spookydoors:pull` |

jar 内另带 `assets/cfx_compat_spookydoors/compat/spookydoors.json`，由 `onInstallCompatConfigs`
安装到 `config/controlflex/compat/mods/`。它的 `cfxActions` 把这三个 id 归属到 **Spooky Doors**
卡片，因此它们在全局列表之外也会出现在那张卡上。配置本身不注册任何东西——没有它动作照常工作，
只是不会出现在那张卡里。

## 绑定

三个动作**出厂不带任何绑定**：注册时没有默认值，随包的 compat 配置里也不写绑定。绑定完全由你在
ControlFlex 的绑定界面里配。

一个手柄按键可以同时驱动多个动作，所以**选哪一层**才是避免冲突的关键。找一个左摇杆没被占用的层：

1. 挑一个 shift 层（默认 `LB` = shift1、`RB` = shift2），把那层的 `move_forward` /
   `move_backward` / `move_left` / `move_right` 和 `sprint` 清空——它们平时正好占着左摇杆四向和
   左摇杆按下。
2. 在同一层里绑：抓住门 → 左摇杆按下（按住），推门 → 左摇杆前（按住），拉门 → 左摇杆后（按住）。
3. 使用：按住那层的切换键，准星对着门，按下抓门，前后推拉，松手即松开。

松手能生效是因为 HOLD 到期动作失效，桥随后补发对应的鼠标抬起。绑在 main 层也能用，但要接受摇杆
同时在走路——ControlFlex 没有「按键独占」机制，层就是你唯一的隔离手段。

推/拉的幅度取自绑定轴本身而不是动作，所以把推门改绑到扳机，它自然就有扳机行程。

> 这要求 ControlFlex 的 core 按「实际触发的 mode」锁存注册动作（control-flex `4058359b5`+）。
> 更早的构建改为从注册声明推导，所以你自己在界面里绑成 HOLD 的动作，`isActive()` 也只亮一个 tick，
> 抓门会瞬间松开。

## 依赖

| | |
|---|---|
| Minecraft | 1.21.1 |
| 加载器 | NeoForge 26.3.0.76+ / Fabric Loader 0.17.0+（需 Fabric API） |
| ControlFlex | 0.9.1+，且需 API 0.9.2.4 + 按实际 mode 锁存注册动作的修复（`4058359b5`+）——更早的构建要么不注册动作，要么 HOLD 只生效一个 tick |
| Spooky Doors | 1.20+——**可选**，没有它动作只是永远瞄不到门 |

## 工程结构

```
common/     共享桥：门的逻辑、ControlFlex 插件、mixin——两个加载器完全一致
neoforge/   @Mod 入口、neoforge.mods.toml、pack.mcmeta、NeoForge 专用 mixin 配置
fabric/     ClientModInitializer 入口、fabric.mod.json
tools/      各加载器的构建与部署脚本
```

每个加载器只有入口和模组元数据不同，驱动门的代码在两边是同一份。

## 构建

```bash
./gradlew :neoforge:build  # 产物在 neoforge/build/libs/
./gradlew :fabric:build    # 产物在 fabric/build/libs/
./gradlew test             # 共享的 DragRate 测试，两个加载器各跑一遍

tools/build-neoforge.sh    # 构建并把 NeoForge 包部署到 $MC_<mc>_NEOFORGE_PATH（26.1.2 → MC_26_1_2_…）
tools/build-fabric.sh      # 构建并把 Fabric 包部署到 $MC_<mc>_FABRIC_PATH
```

`--release` 会额外复制一份到 `$RELEASE_DEPLOY_PATH`；`--clean` 先执行 `clean`。
