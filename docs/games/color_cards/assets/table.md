# 四色牌桌面与换肤

[返回目录](../README.md)

> **仅源仓库**　方桌源工程在 `artwork/`，牌面生成工具在 `scripts/assets/`。Windows 试玩副本使用成品模型与贴图。

[田园像素风](../decisions.md#阶段-6--田园像素风美术)沿用 Windows 首轮通过的桌布。阶段 1～4 原型、单张换肤、阶段 5 桌面与手牌共用外观及阶段 6 定稿见[历次验收](../README.md#计划与验收)。模型与替换通则见[公共资源](../../../common/assets.md#资源清单)。

## 四色牌桌面坐标

[TabletopLayout](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/layout/TabletopLayout.java) 以桌心方块为局部原点。牌底高 15/16 + 1/512 格，宽高比 7∶10，牌面、边框和双向标识同步缩放，厚度不变。换轮廓后跑 `TabletopLayoutTest` 并实机查边缘。

| 对象 | 尺寸（格） | 以桌子正面定位 |
| --- | --- | --- |
| 立放手牌 | 0.28×0.40 | 按[实际椅号](../implementation.md#八人桌)定位，底边中点到桌心的距离为正座 15/16 格、角座 1.35 格 |
| 摸牌堆 | 0.245×0.35（0.875 倍） | 向左、向远端各偏 9/16 格，斜放 20° |
| 弃牌堆 | 0.35×0.50（1.25 倍） | 居中 |

## 世界薄牌原型

[TableRendererRegistration](../../../../src/main/java/dev/gameplat/forge/client/TableRendererRegistration.java) 仅在客户端注册，[TabletopRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/TabletopRenderer.java) 调度 [PileRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/PileRenderer.java) 绘制摸牌堆的牌背和公开顶牌，[HandBackRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/HandBackRenderer.java) 画扇形手牌、隐藏面与报单金光。[PileProfile](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/layout/PileProfile.java) 按含顶牌的张数计厚。空堆隐藏，前四张各 0.012 格，之后各加 0.00125 格，限高 0.20 格。只画顶底和最多十层交替着色侧壁。

[ThinCardModel](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/ThinCardModel.java) 生成厚 0.012 格的六面薄牌，底材用原版 `minecraft:textures/block/white_concrete.png`。贴图覆盖整个上表面，程序牌面与边框共边，双向字形略抬高。颜色与文字复用[手牌](#四色牌牌面与换肤约定)。

## 飞牌与静态桌面

[TabletopScene](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/scene/TabletopScene.java) 为飞牌预留扇面位置，静态堆只画未起飞或已落地的牌。`PileRenderer` 调用 `ThinCardModel.drawFlying` 画公开出牌，摸牌用 `drawHidden`。改几何后跑 `TabletopSceneTest`、`TabletopRendererTest`、`HandBackModelTest` 和 `CardMotionTest`，牌角按桌心方块底部以上 1.75 格检查。

[CardMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/CardMotion.java) 按静态两端的中心、朝向和尺寸插值。弧高 0.23 格，顺子中段最多再加 0.075 格。同点牌展开再合拢，出牌绕长轴翻面，摸牌从格纹朝上过渡到水印朝持牌者。[PlaybackTiming](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/PlaybackTiming.java) 计算分组和原时长。优先使用服务端过渡余时，未给过渡时队列上限 3 秒。估算最低时长时，普通动作取一半，跳过、变色、主动反转和带附牌的清空取三分之一。普通批次仍放不下时直接同步终态，转盘、落雷和胜利另算。替换动画按原时长采样，避免重复加速。

| 动作 | 时序及绘制 | 复测 |
| --- | --- | --- |
| [OpeningDeal](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/OpeningDeal.java) | 从先手顺时针发牌，每张飞行 250 毫秒。2～4 人间隔 50 毫秒，5～8 人缩短间隔，在 1350 毫秒内发出全部牌。`CardMotion.opening` 用 300 毫秒将起始牌翻到中央 | `OpeningDealTest` |
| 回收 | 留顶牌，下层侧抽 0.45 格，最多 5 叠散开、翻面、理齐，共 400 毫秒，公开视角只画牌背 | `RecycleAnimationTest` |
| [DrawAnimation](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/DrawAnimation.java) | 同段依次起飞，各飞 250 毫秒。`NoticeRenderer.drawNotice` 在席位锚点向内 0.12、向上 0.55 格画金色 `+N`，0.022 格/像素，带阴影 | `DrawAnimationTest`、四向遮挡 |
| [组合出牌](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/TabletopPlayback.java) | 每张错开 80 毫秒，五张共 620 毫秒。`NoticeRenderer.drawComboNotice` 在弃牌堆上方 0.52 格画金字，0.020 格/像素。持续 1500 毫秒，末 300 毫秒淡出，下一独立动作立即打断 | `ComboAnimationTest`、5.2.21 实机遮挡 |
| [ClearAnimation](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/ClearAnimation.java) | `CardMotion.clearBack` 只画附带牌的格纹和水印，清空牌最后翻面盖顶 | 对照持牌者身后与桌心 |

[NoticeRenderer.drawLabel](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/NoticeRenderer.java) 共用于普通和惩罚提示。组合文字用 `gui.pekora_game_plat.color_cards.combo_{same_number,straight}`，与摸牌数同朝观察者。组合减牌数、双人反转奖励也走本地化。护盾与换色共用 [EffectGeometry](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/EffectGeometry.java) 的扇区。手牌时序见 [HandTiming](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandTiming.java)，另见[中下方通知与席前立牌](../../../common/assets.md#报单通知与桌牌)及[田园动画与特效](feedback.md#田园动画与特效)。

## 席位扇形牌背

[HandFan](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/layout/HandFan.java) 只按公开张数、椅位和当前操作者 UUID 布局。本人一排始终隐藏，暂停或暂离保留绑定，让座空席对所有人显示牌背。正座预留 1.5×0.25 格，牌顶内倾 7°，两侧最多各展 12°。前 7 张横距 0.16 格，之后压缩，最多排 12 张。角座横距与展角减半，深度错开均为 0.016 格。改尺寸复跑 `HandFanTest` 和 `TabletopLayoutTest`。

两侧都不读私牌。`ThinCardModel.drawHidden` 经 `CardTextures` 独立读取 `assets/pekora_game_plat/textures/gui/color_cards/` 下的两张不透明图。朝桌心用 `card_back.png`，缺图退回深色金边。朝持牌者用 [card_hidden.png](../../../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/card_hidden.png)，缺图退回奶油白。

2026-12-24 · v15 候选当时已核对 74 张牌图、四向扇面、飞牌端点及缺图回退。[统一试玩](../../../compatibility/history/feedback.md#实服反馈候选与统一试玩)当时要求从两侧复查静止、摸牌和清空，定制 Photon 的透明排序和遮挡当时待整合包复验。

## 桌面换肤示例

[方桌源工程](../../../../artwork/color_cards/furniture/color_cards_table.bbmodel)内嵌贴图。游戏读取 [textures/block](../../../../src/main/resources/assets/pekora_game_plat/textures/block) 下的 PNG。桌椅木架共用 `orchard_birch.png`（32×32），破坏粒子均指向 `#wood`。方桌自带物品栏、手持与掉落变换，椅子继承 `minecraft:block/block` 默认变换。顶面单独使用 `color_cards_tablecloth.png`（128×128）。

1. 创建独立资源包，根目录放入下列 `pack.mcmeta`。格式号对应本项目的 Minecraft 1.20.1，原始构建模板见 [pack.mcmeta](../../../../src/main/resources/pack.mcmeta)。

   ```json
   {
     "pack": {
       "pack_format": 15,
       "description": "Pekora Game Plat 桌布测试"
     }
   }
   ```

2. 复制桌布 PNG 至资源包的 `assets/pekora_game_plat/textures/block/color_cards_tablecloth.png`。沿用项目提供的模型。
3. 五段顶面 UV 拼成贴图左上角 88×88 像素，外圈 4 像素为木边，四角阶梯裁切。保留北侧绿叶，在中央留出牌堆的位置。
4. 启用后检查已放置的桌子，修改或移除覆盖后按 **F3 + T** 重载，检查恢复。

## 田园四色牌制作规格

[6-C 已确认](../decisions.md#阶段-6--田园像素风美术)，第二组起按 72×104 px 制作不透明 PNG。像素切角、深棕细描边、奶油白框和轻纸纹，主符号米白带深色投影，黄牌加深。底色用苹果红、蜂蜜黄、天空蓝、草地绿、炭黑。正面左上与右下角标互转 180°，最小步进 18 时仍须可读。说明留给悬停文案。

| 类型 | 数量 | 图案与用途 |
| --- | ---: | --- |
| 数字牌 | 40 | 每色 0～9。6 和 9 加下划线 |
| 彩色功能牌 | 16 | 反转用首尾相接的弧形双箭头，跳过用禁止符号，摸二用 +2，同色清空用三张叠牌配向右箭头 |
| 无色特殊牌 | 5 | 万能变色用四色四叶草，万能摸四用 +4，闪电用淡紫方云和金色折线。新版转盘用八格木盘，旧版护盾保留白色盾牌 |
| 桌面颜色变体 | 12 | 万能变色、万能摸四、防御护盾各做四色底图，保留原符号。仅按[公开展示色](../interaction.md#四色牌公共信息)切换，手牌保留无色 |
| 牌背 | 1 | 红白格纹配像素苹果，所有四色牌共用 |
| 隐藏面 | 1 | 浅色苹果水印，与实际手牌无关 |

在 `scripts/assets/` 执行 `python3 -B -m cards.deck`，从[原创模板与角标](../../../../scripts/assets/cards)和桌布共用的[像素苹果](../../../../scripts/assets/pixel.py)生成[整套基础牌与牌背](../../../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards)，追加 `--check` 逐字节核对。现共 75 张（61 种基础正面、12 张变体及牌背、隐藏面各一张），无第三方字体或图案。

### 转盘牌与旧版护盾

v1（122 张）和 v2（124 张）保留 [none/shield.png](../../../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/cards/none/shield.png)。v3（124 张）用四张转盘替换四张护盾，手牌、飞牌和桌面顶牌共用 [none/wheel.png](../../../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/cards/none/wheel.png)，无需显色变体。每副牌各用 60 种正面。

[symbols.py](../../../../scripts/assets/cards/symbols.py) 用原创图元画炭黑底、木盘、苹果、铆钉和指针，角标 `+?`。缺图时英文手牌用「+?／Wheel」，中文见下表，世界薄牌双向显示本地化牌名。旧局护盾独立回退。换图不改变[桌心转盘动画](feedback.md#桌心转盘)和落点。

## 四色牌牌面与换肤约定

[CardTextures](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/CardTextures.java) 按 `assets/pekora_game_plat/textures/gui/color_cards/cards/<color>/<face>.png` 查找。`<color>` 为下表目录或 `none`，`<face>` 为牌名，同面副本共用路径。推荐 72×104，亦可用 36×52、144×208 等 9∶13 PNG。牌背完整路径为 `assets/pekora_game_plat/textures/gui/color_cards/card_back.png`。[CardFaceRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/CardFaceRenderer.java) 拉伸到原矩形并逐张回退。

| 图面 | 键与回退 |
| --- | --- |
| 彩色 | `red`、`yellow`、`blue`、`green` 下的 `0`～`9`、`reverse`、`skip`、`draw_two`、`clear_color` |
| 无色 | `none/` 下的 `wild`、`wild_draw_four`、`shield`、`wheel`、`lightning`。`none/lightning.png` 缺图时手牌用 `EffectIcons.drawLightning` 和本地化牌名 |
| 指定色 | 前三种无色牌的公开顶牌查对应色，如 `blue/wild_draw_four.png`。缺图直接按指定色画原符号，避免无色整图遮底 |
| 语言 | `gui.pekora_game_plat.color_cards.card_{corner,center}_*` 和 `card_back_mark`。简中用 `反/反转`、`跳/跳过`、`清/清空`、`变/变色`、`盾/护盾`、`转/转盘`、`闪/闪电`、牌背 `牌`。数字和 `+2`、`+4` 保留符号 |

**[手牌布局](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand)与命中检查**　[状态反馈](ui.md#四色牌对局界面)独立叠加，不随贴图像素尺寸变化。

- [HandTray](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/HandTray.java) 按最宽行和页点定宽，左右各留 7，`cocoa.png` 随手牌缩放并避开底条。[CardHandLayout](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/CardHandLayout.java) 单牌 36×52 GUI 单位。HandArea 定单双排，行首相隔 76。HandRow 先收起颜色组间额外留白（最多 4），再从默认间距 2 开始叠牌，横向步进最小为 18。HandPages 按容量分页。
- [HandReorder](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandReorder.java) 按 `card.id()` 对槽位和高度做 180 毫秒 `smoothstep` 插值，悬停抬 5、选中抬 12，连续上浮。原底边只防悬停抖动，点击取当前槽位。[HandSelection](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandSelection.java) 保留点选顺序，非法组合及清除条件见[出牌操作](../interaction.md#四色牌出牌操作)。
- [HandArrival](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandArrival.java) 在发牌末 40%（约 100 毫秒）淡入。罚摸由 [PenaltyLandings](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/PenaltyLandings.java) 按落点入手，有决策或中断时立即显示。新牌按 ID 抬高 8 像素，金白高光 600 毫秒，重开不重播。
- [ThrowOverlay](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/ThrowOverlay.java) 从本人最后显示位置飞出，[LocalThrow](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/LocalThrow.java) 接入世界薄牌。未收到公开批次才由 HandDeparture 短暂淡出。

## 后续制作清单

按[公共清单](../../../common/assets.md#替换验收清单)复查桌椅与界面。另核对牌面比例、资源键、选中偏移、禁用遮罩和单张回退，实看牌背方向、厚度、堆叠间距、远近遮挡及私牌隔离。音效按[现行清单](feedback.md#田园音效设计)核对来源、事件、音量和时机。未定规格待落地后再登记。
