# Pekora Game Plat 美术资源与替换指南

[返回目录](README.md)

> **仅源仓库**　椅子源工程在 `artwork/`，素材制作脚本在 `scripts/assets/`。Windows 试玩副本已含游戏使用的成品。

[四色牌三种操作状态](../games/color_cards/interaction.md#操作与界面)用于确认布局，SVG 源图与 PNG 预览只存放在文档目录，不作为游戏贴图。

[GF8-R7 初版雷暴参考图](../games/color_cards/decisions.md#gf8-r7-结算名变色与雷暴)位于 `docs/assets/color_cards/gf8-r7/`。四张 PNG 由图像生成工具基于本项目 R5 试玩截图制作，仅作历史对照，视觉目标已改为自然雷暴。实际验收另采游戏画面，不把参考图打进 JAR。

需要换桌布时看[桌面换肤示例](../games/color_cards/assets/table.md#桌面换肤示例)，制作准备界面时看[房间面板](#房间面板)。本文件维护资源位置、制作规格和验收方法。开发完成度与实测结果见[进度表](../../PROGRESS.md)。

通用桌椅与房间面板在本页维护。卡牌贴图、动画和音效见[四色牌素材清单](../games/color_cards/README.md#素材与表现)。斗地主采用[麦田丰收资源](../games/doudizhu/assets.md#第五组-麦田丰收资源)，另见[桌面动效](../games/doudizhu/assets.md#8-f4-动画与特效)和[音效与替换](../games/doudizhu/assets.md#8-f5-音效)。

## 田园桌椅设计

[6-B 已确认](../games/color_cards/decisions.md#阶段-6--田园像素风美术)。小切角方桌配通用镂空靠背椅，暖色浅桦木，红白格坐垫。四根方腿分别支撑桌面，木质角扣固定奶油白亚麻桌布，红色双排缝线内侧点缀四枚小苹果。中央保持留白。每格 32×32 像素指纹理密度，整张贴图按实际 UV 排布定尺寸。

桌椅按 Windows 首轮反馈定稿。三视图仅供造型参考，比例以游戏坐标为准。保留 3×3 占地、15/16 格牌面基准、10/16 格乘坐锚点与四个正座，四色牌另有四角斜座。替换时核对碰撞、边缘行走、旧世界摆位及坐姿，检查角扣和刺绣与牌堆的间距。原型对照和复验步骤见[样稿对照](../assets/color_cards/PLAYTEST.md)。

## 资源清单

游戏资源根目录为 [src/main/resources/assets/pekora_game_plat/](../../src/main/resources/assets/pekora_game_plat)。下表的模型和材质可分别替换。保留命名空间、方块 ID 和物品 ID，避免影响旧世界。

| 对象 | 项目文件 | 更换时注意 |
| --- | --- | --- |
| 四色牌桌 | [方块模型](../../src/main/resources/assets/pekora_game_plat/models/block/color_cards_table.json) · [四向状态](../../src/main/resources/assets/pekora_game_plat/blockstates/color_cards_table.json) · [物品模型](../../src/main/resources/assets/pekora_game_plat/models/item/color_cards_table.json) | 小切角方桌。桌心绘制整张桌，木架和顶面分别换材质，正面绣绿叶。保留模型中的 `display`，复查手持和物品栏缩放 |
| 斗地主牌桌 | [方块模型](../../src/main/resources/assets/pekora_game_plat/models/block/doudizhu_table.json) · [四向状态](../../src/main/resources/assets/pekora_game_plat/blockstates/doudizhu_table.json) · [物品模型](../../src/main/resources/assets/pekora_game_plat/models/item/doudizhu_table.json) | 继承项目内四色牌桌几何，使用浅橡木、蓝灰亚麻、麦穗与专属物品图案。按独立模型路径换肤。两桌外围共用 `table_space`，名称为「牌桌」 |
| 斗地主牌面映射 | [PokerFace](../../src/main/java/dev/gameplat/common/client/doudizhu/PokerFace.java) · `textures/gui/doudizhu/cards/<牌 ID>.png` | 54 个独立 64×96 路径。A 和 2～10 的中央单个花色与双向角标同色。缺图时返回花色、点数或双王译名及文字颜色。[来源与回退](../games/doudizhu/assets.md#第五组-麦田丰收资源) |
| 斗地主桌面与界面 | [世界桌面](../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuRenderer.java) · [本人手牌与状态](../../src/main/java/dev/gameplat/common/client/doudizhu/MatchHud.java) · [操作与结算](../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuScreen.java) | 项目原创牌背、中性面、皇冠、麦穗，复用田园控件。[三席圆环](../games/doudizhu/assets.md#8-r-三席圆环与公开提示)和成绩单按公开身份与本人结算绘制。[房间榜单](../../src/main/java/dev/gameplat/common/client/room/LeaderboardPanel.java)沿用四色牌的亚麻面板和前三名奖章，斗地主使用带正负号的净积分，缺图时保留文字名次。[等待手牌](../games/doudizhu/assets.md#第五组显示规格)等比缩小，选中金条绘制在牌下。见[规格、换肤和限制](../games/doudizhu/assets.md#第五组-麦田丰收资源) |
| 桌游椅 | [方块模型](../../src/main/resources/assets/pekora_game_plat/models/block/game_chair.json) · [斜椅模型](../../src/main/resources/assets/pekora_game_plat/models/block/game_chair_diagonal.json) · [八向状态](../../src/main/resources/assets/pekora_game_plat/blockstates/game_chair.json) · [物品模型](../../src/main/resources/assets/pekora_game_plat/models/item/game_chair.json) | [通用椅源工程](../../artwork/common/furniture/game_chair.bbmodel)。镂空靠背和椅腿共用桌架木纹，红白格坐垫用 `game_chair_cushion.png`（32×32）。独立椅和正座用原模型。四色牌角座由同一源模型导出，水平缩至 80%，绕中心偏转 45°，不改椅面高度、贴图或授权。替换源模型后同时导出正斜两版，缺失时恢复随包模型 |
| 桌面外围八格 | [占位模型](../../src/main/resources/assets/pekora_game_plat/models/block/table_space.json) · [状态](../../src/main/resources/assets/pekora_game_plat/blockstates/table_space.json) | 保持不可见，模型只指定粒子材质。换木材时检查边缘破坏粒子，避免重复绘制桌面 |
| 转盘与闪电 | [72×104 牌面](../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/cards/none/wheel.png) · [自适应盘面绘制](../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/wheel/WheelRenderer.java) · [雷云与落雷](../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/lightning) | [牌面替换与缺图回退](../games/color_cards/assets/table.md)，[桌心转盘与声音](../games/color_cards/assets/feedback.md#桌心转盘)。[四档停针与席前映光](../games/color_cards/assets/feedback.md#田园动画与特效)均由代码绘制。旧局保留护盾贴图和独立木盾声。盘针、四档停针和雷云共 10 个原创音源，沿用项目授权 |
| 报单与胜利 | [金色折角、四色纸皇冠与烟花](../games/color_cards/assets/feedback.md#报单和落冠) · [音源](../../scripts/assets/sounds/crown.py) | 项目原创程序几何与 44.1 kHz 单声道 OGG，沿用项目授权。音效可按键替换，图形修改需重新构建。保留房主图标及平局提示 |
| 四色牌顶部当前牌 | [顶牌布局与结算界面](../games/color_cards/assets/ui.md) | 与世界弃牌堆共用贴图和指定色，缺图时按展示色绘制 |
| 四色牌甩牌与收牌 | [本人离手与桌面薄牌](../games/color_cards/assets/table.md) · [触桌气浪和轨迹](../games/color_cards/assets/feedback.md) | 项目原创程序几何。沿用卡面、牌背及缺图回退，复用原版白色底材。修改轨迹与几何需重新编译 |
| 雷云与落雷 | [72×104 闪电牌](../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/cards/none/lightning.png) · [9×9 闪电](../../src/main/resources/assets/pekora_game_plat/textures/gui/common/lightning.png) | [头顶积云、细白雷道与天空](../games/color_cards/assets/feedback.md#雷暴素材)按席位绘制。牌面与图标由 `cards/symbols.py` 和 `ui/icons.py` 原创生成，沿用项目授权。资源包按原路径替换，缺图时程序绘制金色折线 |
| 四色牌雷暴 | [两张天空贴图与一张积云图集](../../src/main/resources/assets/pekora_game_plat/textures/effect/color_cards) · [局部着色器](../../src/main/resources/assets/pekora_game_plat/shaders/core) · [制作与替换](../games/color_cards/assets/feedback.md#雷暴素材) | 原创远云、近云、头顶雷云和头像旁的 [12×12 雷云](../../src/main/resources/assets/pekora_game_plat/textures/gui/common/storm.png)，沿用项目授权。云层、辉光与雷光映色可用原版材质绘制，单张图缺失时独立回退。[光影兼容绘制](../games/color_cards/plans/live-feedback.md#cf2-光影下的雷暴)复用同一套资源。天空、头顶雷云、云影与风声只跟随本桌在座玩家 |
| 四色牌音效 | [清单](../../src/main/resources/assets/pekora_game_plat/sounds.json) · Mac 导出脚本 `scripts/assets/sounds/export.py` · [分类与替换](../games/color_cards/assets/feedback.md#田园音效设计) | 项目原创 51 段 44.1 kHz 单声道 OGG（50 段短音效与 1 段在座轻风），沿用项目授权。短音效统一预加载，公共声在桌心 8 格衰减，个人声仅本机。可同路径覆盖，移除后 F3 + T 恢复 |
| 四色牌变色 | [素材、导出与回退](../games/color_cards/assets/feedback.md#四色变色素材) · [公共绘制入口](../../src/main/java/dev/gameplat/common/client/effect) | 项目原创 Blender 透明图集、Blockbench 麦穗和四种合成拟音，沿用项目授权。替换 PNG 或模型 JSON 后 F3 + T 重载，缺失或损坏时独立回退。制作工具无需随游戏安装 |
| 四色牌普通功能牌 | [金边双箭、木章和龙卷](../games/color_cards/assets/feedback.md#田园动画与特效) | 项目原创程序几何，沿用白色底材和项目授权。星光和风带局部提亮，不改变世界光照。头像使用 `textures/gui/common/skip.png`，缺图绘制禁止标记。音效及图标可按原路径替换，移除覆盖用 F3 + T 恢复 |
| 四色牌惩罚与反制 | [牌摞、束带与反制轨迹](../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/penalty) · [头像标记](../../src/main/java/dev/gameplat/common/client/colorcards/ring/RingPenalty.java) · [音效清单](../games/color_cards/assets/feedback.md#田园音效设计) | 原创程序绘制，像素数字与 MAX 搭扣使用白底材质，投影、跃动、残影及断带由代码控制，改动后重新构建。七个原创短音可按路径覆盖，移除覆盖按 F3 + T 恢复，缺音仍显示动作。沿用项目授权 |
| 四色牌手牌与按钮 | [HandMotion](../../src/main/java/dev/gameplat/common/client/colorcards/screen/HandMotion.java) · [ButtonMotion](../../src/main/java/dev/gameplat/common/client/colorcards/screen/ButtonMotion.java) · [29 段音效与制作方式](../games/color_cards/assets/feedback.md#田园音效设计) | 原创程序绘制与合成，沿用项目授权。悬停约放大 8%，按钮光效随原布局绘制。沿用原牌面、按钮与声音资源包路径，移除覆盖再按 F3 + T 恢复，缺少单项声音时仍显示画面 |
| 自动操作反馈 | [斗地主按钮](../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuScreen.java) · [四色牌按钮](../../src/main/java/dev/gameplat/common/client/colorcards/screen/ColorCardsUiLayout.java) · [四色牌席前文字](../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/NoticeRenderer.java) | 项目原创程序绘制，沿用项目授权。自动等待时手牌叠 25% 灰色（`#40808080`），蜂蜜黄主按钮只显示动作名，席前文字 1 秒。语言文件可换文案，移除覆盖即恢复，无新增贴图或音效 |
| 名称与提示 | [简体中文](../../src/main/resources/assets/pekora_game_plat/lang/zh_cn.json) · [英语](../../src/main/resources/assets/pekora_game_plat/lang/en_us.json) | 两份语言文件保持键名和占位参数一致。按钮文字单独翻译，避免烘焙进贴图 |

### 模型坐标与碰撞

每格 16 个模型单位。两种模型都以北为默认朝向，东、南、西分别绕 Y 轴旋转 90°、180°、270°。物品模型继承方块模型。修改外观后，同步观察物品栏、手持和世界内效果。

| 参数 | 四色牌桌 | 桌游椅 |
| --- | --- | --- |
| 参考位置 | 桌心方块底面中心 `(8, 0, 8)` | 椅子方块底面中心 `(8, 0, 8)` |
| 轮廓 | 占地 3×3 格，放置预留 3×3×2 格。五段桌面沿 X、Z 最大范围均为 −14～30，边长 44 单位，约 2.75 格 | 一格，椅面 X、Z 均为 1～15，默认靠背在南侧 |
| 高度 | 桌面 Y=13～15，角扣顶部 Y=15.75。放置牌堆以 15/16 格为参考 | 椅面 Y=8～10，靠背顶 Y=16。乘坐锚点在椅面中心，高 10/16 格 |
| 交互 | 四边正中距桌心两格为候选椅位，保留正面辨识标记 | 朝向代表落座后的视线方向，靠背在反面 |

资源包不会改变服务端碰撞、乘坐和座位归属。修改几何尺寸前，核对 [CardTableShape](../../src/main/java/dev/gameplat/common/world/table/CardTableShape.java)、[ChairShape](../../src/main/java/dev/gameplat/common/world/seat/ChairShape.java)、[TableSeats](../../src/main/java/dev/gameplat/common/world/table/TableSeats.java) 和 [SeatEntity](../../src/main/java/dev/gameplat/common/world/seat/SeatEntity.java)。隐形座位实体无需额外制作模型。

## 房间面板

![方案 B，玩家坐在桌边，右侧半透明面板展示三个玩家、一个空位和准备按钮](../assets/room-panel-concept.png)

上图为项目讨论中生成的布局参考图。尺寸见下方规格，操作见[准备界面](gameplay.md#入座与准备界面)。示意图保留在文档目录，不作为游戏背景或正式贴图。

- 面板靠右，目标宽度为屏幕的 20%～25%（双按钮并排时宽度至少 150 GUI 单位），半透明背景，不模糊世界。亚麻底板配原版字体，优先保证不同 GUI 缩放下文字清晰。
- 顶部展示玩法、规则和人数。中部使用玩家皮肤头像、名称、房主及准备状态，空位按各游戏规则处理。使用皇冠、绿勾、灰点区分状态，空间足够时并列文字，缺图优先显示文字。
- 底部按身份展示准备、取消准备、开始游戏或等待提示。可补位时房主额外看到「补齐并开局」，两按钮复用现有按钮与字体，间隔 4 GUI 单位。空间足够时下方显示 Esc 收起提示。未入座查房时只读。面板收起后，等待提示作为独立元素绘制。
- 布局层提供按钮边界与头像位置，绘制和点击使用同一区域。换皮时保留这些区域。`RoomPanelLayout.onButton` 将鼠标坐标除以面板的整数缩放倍数后判断命中。

### 房间面板替换入口

| 对象 | 位置和约束 |
| --- | --- |
| 面板布局 | [RoomPanelLayout](../../src/main/java/dev/gameplat/common/client/room/RoomPanelLayout.java) 按缩放后的 GUI 宽度取约 23%，窄屏至少 110 个布局单位。高分辨率时再整数倍绘制。两款游戏均以 320×240 GUI 单位为最小检查尺寸 |
| 面板底板与边框 | [RoomPanel](../../src/main/java/dev/gameplat/common/client/room/RoomPanel.java) 用亚麻底板、红缝线和细分隔线。内边距 8，标题区高 42，席位行高 21～34，底部操作区高 20。换皮时保持边框厚度，避免拉伸四角 |
| 头像与文字 | 头像为 12 或 16 单位正方形，优先使用玩家皮肤，缺失时按 UUID 回退原版头像。名称超宽时保留状态列并截短名称。游戏名用 `game.pekora_game_plat.<游戏 ID>`，其他文字用 `gui.pekora_game_plat.room.*`。[RoomRows](../../src/main/java/dev/gameplat/common/client/room/RoomRows.java) 在斗地主房间按房主、逆时针已入座者、空位和缺椅顺序排三行。四色牌按[已入座成员](../games/color_cards/interaction.md#桌椅布局)绘制，房间人数分母取实际椅数 |
| 渲染入口 | [RoomPanelScreen](../../src/main/java/dev/gameplat/common/client/room/RoomPanelScreen.java) 仅在面板处于前台时读取客户端房间视图，HUD 不重复绘制。底板和按钮使用[共用贴图](../games/color_cards/assets/ui.md#界面贴图与回退) |
| 已准备提示 | `RoomClientEvents.drawReadyHint` 调用 `RoomPanel.drawReadyHint`，左上角留 8 个 GUI 单位，深棕底米白字显示玩法、人数和已准备，文字随翻译变化 |
| 开局校验反馈 | `RoomPanel.drawAction` 在原按钮区域绘制禁用的灰棕按钮，复用原版字体和 `gui.pekora_game_plat.room.start_accepted`，无需新增贴图 |

## 普通电脑外观

- [桌边渲染](../../src/main/java/dev/gameplat/common/client/computer/ComputerRenderer.java)复用桌心方块实体的渲染周期，按物理椅位和朝向放置。[坐姿](../../src/main/java/dev/gameplat/common/client/computer/ComputerModel.java)以椅面高 10/16 格为支点，按世界时间和椅位做轻微待机动作。模型从本机 Minecraft 1.20.1 的 `ModelLayers` 单独烘焙，不创建世界实体。
- [头像与材质](../../src/main/java/dev/gameplat/common/client/computer/ComputerPortrait.java)直接使用客户端游戏资源。头像环和结算取头部正面区域，村民、猪灵、僵尸按 64×64，骷髅、猫、狼、苦力怕按 64×32 的原版 UV 缩放。两款游戏的结算行只显示本地化物种名，局内保留电脑前缀。模组不重新分发原版资源，无新增第三方文件。
- 资源包沿用 `assets/minecraft/textures/entity/` 下的 `villager/villager.png`、`villager/type/plains.png`、`piglin/piglin.png`、`zombie/zombie.png`、`skeleton/skeleton.png`、`cat/tabby.png`、`wolf/wolf.png`、`creeper/creeper.png`。保留比例与 UV，可等比放大。替换也会影响对应原版生物，移除覆盖文件并按 F3 + T 恢复原版。缺椅或未知外观不绘制该席模型。实测见[阶段 9 第三组](verification.md#阶段-9-第三组)。

## 两款游戏的个人读条

[TableHud](../../src/main/java/dev/gameplat/common/client/ui/TableHud.java) 统一两款游戏的圆环和顶牌倍率 1.2。顶部仍距屏幕上沿 5 个 GUI 单位，牌宽取偶数保持 2∶3 比例。窄窗口限制圆环大小，斗地主长牌组压缩间距或分行。沿用原有项目素材、授权、替换和回退方式，尺寸修改须重新编译。四色牌「跳过」沿用金色主按钮及下方的读条样式，文案在语言资源的 `gui.pekora_game_plat.color_cards.btn_confirm_skip`。

[DecisionBar](../../src/main/java/dev/gameplat/common/client/ring/DecisionBar.java) 是本项目原创程序绘制，沿用项目授权。进度区宽为界面宽度的一半，上限 240 GUI 单位，厚 2，外加四周 1 单位的深棕轨道。蜂蜜黄 `#FFC337` 表示自动操作或普通决策，只有普通决策在剩余 5 秒及以内切换为橙红 `#FF6033`。填充不足 1 单位时保留一个像素，归零不再填充。修改颜色与尺寸需修改代码重新编译，不依赖新贴图。自动操作沿用主按钮及其回退样式。

[CardHud](../../src/main/java/dev/gameplat/forge/client/CardHud.java) 只在限时操作界面展开时避让原版快捷栏。收起后按本帧 Forge 状态栏高度和快捷栏占用留出可用底边，普通条下缘与可用底边相距 2 单位。自动条贴近实际手牌上沿，保持同样尺寸。对手头像外沿的公开时限独立绘制。

## 报单通知与桌牌

[LastCardNotice](../../src/main/java/dev/gameplat/common/client/ui/LastCardNotice.java) 复用深棕面板、现有玩家、电脑和女仆头像。通知高 25 个 GUI 单位，头像 15，长名按字宽缩略。语言键 `gui.pekora_game_plat.card.last_self` 和 `last_other` 可用语言资源包替换。升起 150 毫秒、稳态 1150 毫秒、淡出 200 毫秒。不接收输入。面板缺图沿用纯色回退，女仆缺图沿用文字回退。

[LastCardMarker](../../src/main/java/dev/gameplat/common/client/effect/LastCardMarker.java) 用 14×18 像素行绘制红底金边、米白数字与底座，采用原版文字渲染层及运行时白色纹理 `minecraft:textures/misc/white.png`，保留深度遮挡。通知结束后从底座弹出 220 毫秒，标记高度为对应手牌高度的 65%。[四色牌](../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/LastCardSeats.java) 和[斗地主](../../src/main/java/dev/gameplat/common/client/doudizhu/PokerLastCards.java) 分别提供手牌坐标及同桌身份。归位直接呈现静态牌。图形为项目原创，沿用项目授权，调整像素行需重新编译。无新增外部素材、音效或模型依赖。

## 女仆身份标识

工作图标由 [TabletopExtension](../../src/main/java/dev/gameplat/forge/compat/maid/TabletopExtension.java) 复用四色牌桌物品，模型沿用现有资源包，注册缺失时返回空图标。世界里的女仆外观、坐姿动画及贴图由玩家安装的模组负责。[SeatEntity](../../src/main/java/dev/gameplat/common/world/seat/SeatEntity.java) 将女仆的模型原点放在椅面下 1/16 格，真人高度保持原值。本项目不收录其模型、贴图或音效。

两款游戏结算沿用女仆原名，缺头像只回退图形。准备房间、两款游戏局中圆环和结算由 [MaidRoomPortrait](../../src/main/java/dev/gameplat/forge/client/MaidRoomPortrait.java) 按桌心与女仆 UUID 查找已加载的实体，取当前基岩模型头部和贴图。用 Forge 的无方向光材质保留贴图原色。[PortraitFrame](../../src/main/java/dev/gameplat/common/client/computer/PortraitFrame.java) 跟随面板缩放和位移，裁掉越界发饰并清理头像框内的深度，避免遮住后画的角标。房间头像宽高为 12 或 16，圆环为 16、20 或 24，四色牌结算为 12～16，斗地主结算为 20，均按 GUI 单位计算。换装沿用车万女仆的模型包，本模组不缓存或分发模型与贴图。

未装联动、实体或模型不可用、没有头部、使用 GeckoLib 或 YSM 模型时，回退到文字标识。斗地主从个人包取得对应女仆的实体 UUID，同名时也按各自实体查找。文字由项目自绘，见 [MaidPortrait](../../src/main/java/dev/gameplat/common/client/computer/MaidPortrait.java)。酒红底 `#80485E`，奶油色字居中，按头像尺寸留 2 像素余量缩放。名称和标识可在语言文件中替换 `gui.pekora_game_plat.maid_name`、`gui.pekora_game_plat.maid`。改绘制时保留文字身份，缺少额外模型时也能显示。恢复默认资源包即可还原译文。

## 真人托管标牌

[RingFace.managed](../../src/main/java/dev/gameplat/common/client/ring/RingFace.java) 在两款游戏的真人头像上方绘制高 8 个 GUI 单位的浅金底标牌，留出 7 个单位给计时和角标。底席的标牌移至右侧，避开暂停人数。原名和头像身份不变，皮肤不可用时按原玩家 UUID 显示默认皮肤。托管不生成生物模型。

标牌沿用项目自绘配色和游戏字体，无新增外部素材。资源包可在 `assets/pekora_game_plat/lang/zh_cn.json` 或 `en_us.json` 覆盖 `gui.pekora_game_plat.managed`，文字过宽时自动缩小。移除覆盖并按 F3 + T 恢复「托管」或「Auto」。[布局与收包测试](verification.md#阶段-9-第四组)和实际目测分开记录。

## 田园素材制作与管理

6-G 已确定制作方式。以下目录按需创建，已提供桌椅、整副牌、界面贴图与音效的生成和检查脚本。以本文为素材索引，玩家只需安装模组。

| 用途 | 位置与管理方式 |
| --- | --- |
| 可编辑源文件 | 通用素材放在 `artwork/common/` 的 `furniture/`、`ui/`。四色牌放在 `artwork/color_cards/` 下，按需分为 `furniture/`、`cards/`、`ui/`、`effects/`、`sounds/`。保留可编辑工程并纳入 Git |
| 选定概念图 | `docs/assets/color_cards/` 只收录确认采用的参考图。AI 概念图用于构图与风格参考 |
| 制作与检查 | `scripts/assets/` 按用途分为 `furniture/`、`cards/`、`ui/`、`sounds/`。音效合成逻辑已从 v1 提取到 `sounds/orchard.py`，不依赖本机试听文件 |
| 临时产物 | `.local/` 存放原始大图、试听合集、临时压缩包等，不进 Git 或 JAR |
| 运行资源 | `src/main/resources/assets/pekora_game_plat/` 仅放游戏需要的导出文件，沿用稳定标识。源工程、参考图和生成脚本随项目管理，均不打进 JAR |

通过 Blockbench MCP 编辑并保存桌椅的 `.bbmodel`，导出 Java 方块模型 JSON 和像素贴图。手绘与程序绘图结合，用 Python 共用色板、边框、字形和符号模板，批量生成[牌面、反向角标及牌背](../games/color_cards/assets/table.md#田园四色牌制作规格)。界面布局与动画由 Java 控制，图标使用 PNG。音效引用原版声音事件或导出原创 OGG Vorbis。

各游戏沿用统一界面风格。通用椅、按钮、头像框、确认框、榜单、点击声和纸牌声按需复用。专属桌、牌面、特殊动作及对应特效和音效由各游戏维护。玩家可在本地用资源包覆盖模型、贴图、牌背、界面素材和声音。无需服务器配置或模组内主题菜单。换肤不改变点击区域、规则或存档。方向箭头、进度条、辅助符号等动态元素保留程序绘制。

在 `scripts/assets/` 依次运行 `python3 -B -m furniture.export --check`、`python3 -B -m cards.deck --check`、`python3 -B -m ui.theme --check`，只读核对源工程、模型和导出文件。牌面目录中遗留的多余 PNG 也会报错。回到根目录运行 `./scripts/gradle17 --offline :test --tests "*Orchard*"`，检查模型引用、61 张基础牌面、12 张桌面显色变体与牌背的颜色和尺寸。测试会在内存中模拟缺图、宽度和高度错误。72×104 px 是内置牌图的制作规格，不限制玩家资源包的分辨率。

发布前在源码仓库根目录检查。以下命令只用于开发验收，Windows 试玩副本无需安装素材制作工具。

1. 按[音效制作说明](../games/color_cards/assets/feedback.md#田园音效设计)配置本地音频依赖后，运行 `python3 -B scripts/assets/sounds/export.py --check` 重建并解码核对内置 OGG。
2. 运行 `./scripts/gradle17 --offline clean build --rerun-tasks`，检查根工程及引擎报告。在执行其他带临时源码的构建前，运行 `python3 -B scripts/assets/verify_jar.py`，校验正式类、资源、元数据和两种语言的参数。按当前工程约定，顶层类与源码文件同名，内部类计入所属源码。若更改源码集或打包规则，需一起调整校验。
3. 修改校验逻辑后运行 `python3 -B scripts/assets/test_verify_jar.py`，用临时工程核对缺失类、额外测试类、资源差异、语言参数和方块名称。每个 `blockstates/` 文件对应的方块都需提供中英文名称，包括 Jade 可以指向但没有独立物品的 `table_space`。对照[同机结果](../assets/color_cards/PLAYTEST.md#mac-帧时间对照)核对体积，超过 5 MB 时先排查重复文件、误打包和过高分辨率。

## 来源与交接

| 素材 | 来源与使用范围 |
| --- | --- |
| 田园桌椅 | 项目原创 Blockbench 几何与 Python 像素纹理，无外部素材。进入 `scripts/assets/` 运行 `python3 -B -m furniture.table` 生成木纹和桌布，`python3 -B -m furniture.chair` 生成坐垫，`python3 -B -m furniture.export` 根据工程导出方块 JSON。更新纹理时同步替换工程内嵌副本，用 `python3 -B -m furniture.export --check` 只读核对模型和内嵌原图。移除覆盖包并重载可恢复默认素材 |
| 原型桌椅 | 项目内 JSON 几何。橡木纹理由游戏内资源 ID 引用，无需把原版图片复制进 JAR |
| 面板示意图 | 项目讨论中使用图像生成工具制作，供布局沟通使用 |
| 玩家头像 | 设计采用游戏运行时的玩家皮肤。无需将玩家皮肤打包为静态素材 |

新增或替换素材时，更新对应条目，记录用途、临时或正式性质、实际文件、制作规格、替换步骤和回退行为。外部素材另记作者、来源链接、许可、署名要求与允许分发的范围。源工程、设计稿和原始大图放在运行资源目录之外。

## 替换验收清单

阶段 4～5 已在程序绘制原型上通过单张覆盖与双端不同外观测试。以下清单用于阶段 6 定稿复验，结果记录在 [PROGRESS.md](../../PROGRESS.md)。

- [ ] 四向摆放、桌边交互、椅面高度、坐姿与原定位一致，碰撞贴合新轮廓，旧存档可继续使用。
- [ ] 检查物品栏、手持、掉落物及破坏粒子，确认无缺失纹理或重复模型。
- [ ] 调整 GUI 缩放，检查中英文、长名称、按钮边界、悬停和实际点击位置。
- [ ] 覆盖单张贴图并移除重载，恢复原有内置贴图或程序回退。
- [ ] 两个客户端使用不同外观，出牌结果、选中区域和手牌隐私保持一致。
- [ ] 检查最终 JAR，确认未包含设计稿和源工程，记录替换前后的包体积。
