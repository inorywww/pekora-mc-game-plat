# Pekora Game Plat 美术资源与替换指南

[返回目录](README.md)

> **仅源仓库**　椅子源工程在 `artwork/`，素材制作脚本在 `scripts/assets/`。Windows 试玩副本已含游戏使用的成品。

换桌布看[桌面换肤示例](../games/color_cards/assets/table.md#桌面换肤示例)，改按钮、头像与榜单看[共用控件](#房间面板替换入口)，打包前看[制作与检查](#田园素材制作与管理)。专属资源见[四色牌素材清单](../games/color_cards/README.md#素材与表现)、[麦田丰收资源](../games/doudizhu/assets.md#第五组-麦田丰收资源)、[桌面动效](../games/doudizhu/assets.md#8-f4-动画与特效)和[音效与替换](../games/doudizhu/assets.md#8-f5-音效)。实测见[进度表](../../PROGRESS.md)。

[四色牌三种操作状态](../games/color_cards/interaction.md#操作与界面)的 SVG 和预览、[GF8-R7 初版雷暴参考图](../games/color_cards/decisions.md#gf8-r7-结算名变色与雷暴)（`docs/assets/color_cards/gf8-r7/`）均只存文档。后者的四张 PNG 由图像生成工具基于 R5 试玩截图制作。视觉目标已改为自然雷暴，以实机画面验收。

## 田园桌椅设计

[6-B 已确认](../games/color_cards/decisions.md#阶段-6--田园像素风美术)，按 Windows 首轮反馈定稿。浅桦木四腿切角方桌配镂空靠背椅和红白格坐垫。木角扣固定奶油白亚麻桌布，红色双缝线内侧绣四枚苹果，中央留白。每格 32×32 像素指纹理密度，整图尺寸随 UV 排布。三视图只看造型，比例按[模型坐标](#模型坐标与碰撞)。核对桌边行走、旧摆位、坐姿及角扣刺绣与牌堆的间距，见[样稿对照](../assets/color_cards/PLAYTEST.md)。

## 资源清单

游戏从 [src/main/resources/assets/pekora_game_plat/](../../src/main/resources/assets/pekora_game_plat) 读取成品。**本地替换**时在资源包内保留 `assets/pekora_game_plat/`、相对路径、大小写、模型和方块物品 ID。PNG 可等比缩放，保留透明区域与 UV。启用或移除覆盖后按 **F3 + T**（Mac 可用 **fn + F3 + T**），[ClientResourceRegistration](../../src/main/java/dev/gameplat/forge/client/ClientResourceRegistration.java) 清除 [UiTexture](../../src/main/java/dev/gameplat/common/client/ui/UiTexture.java) 等贴图查询缓存，无需重开对局。覆盖缺失时先用内置文件，下文的程序回退指内置资源也不可用。

两款游戏的自制几何、像素模板、图标和合成音效沿用项目授权。原版材质、字体和皮肤只在运行时取用。换肤不改存档、规则、私牌权限、点击区或服务器配置。Java 控制的形状、时序和布局需重新编译。

| 对象 | 项目文件 | 更换时注意 |
| --- | --- | --- |
| 四色牌桌 | [方块模型](../../src/main/resources/assets/pekora_game_plat/models/block/color_cards_table.json) · [四向状态](../../src/main/resources/assets/pekora_game_plat/blockstates/color_cards_table.json) · [物品模型](../../src/main/resources/assets/pekora_game_plat/models/item/color_cards_table.json) | 小切角方桌。桌心绘制整张桌，木架和顶面分别换材质，正面绣绿叶。保留模型中的 `display`，复查手持和物品栏缩放 |
| 斗地主牌桌 | [方块模型](../../src/main/resources/assets/pekora_game_plat/models/block/doudizhu_table.json) · [四向状态](../../src/main/resources/assets/pekora_game_plat/blockstates/doudizhu_table.json) · [物品模型](../../src/main/resources/assets/pekora_game_plat/models/item/doudizhu_table.json) | 继承项目内四色牌桌几何，使用浅橡木、蓝灰亚麻、麦穗与专属物品图案。按独立模型路径换肤。各桌外围共用 `table_space`，名称为「牌桌」 |
| 桌游椅 | [方块模型](../../src/main/resources/assets/pekora_game_plat/models/block/game_chair.json) · [斜椅模型](../../src/main/resources/assets/pekora_game_plat/models/block/game_chair_diagonal.json) · [八向状态](../../src/main/resources/assets/pekora_game_plat/blockstates/game_chair.json) · [物品模型](../../src/main/resources/assets/pekora_game_plat/models/item/game_chair.json) | [通用椅源工程](../../artwork/common/furniture/game_chair.bbmodel)。镂空靠背和椅腿共用桌架木纹，红白格坐垫用 `game_chair_cushion.png`（32×32）。独立椅和正座用原模型。四色牌角座由同一源模型导出，水平缩至 80%，绕中心偏转 45°，不改椅面高度、贴图或授权。替换源模型后同时导出正斜两版，缺失时恢复随包模型 |
| 桌面外围八格 | [占位模型](../../src/main/resources/assets/pekora_game_plat/models/block/table_space.json) · [状态](../../src/main/resources/assets/pekora_game_plat/blockstates/table_space.json) | 保持不可见，模型只指定粒子材质。换木材时检查边缘破坏粒子，避免重复绘制桌面 |
| 名称与提示 | [简体中文](../../src/main/resources/assets/pekora_game_plat/lang/zh_cn.json) · [英语](../../src/main/resources/assets/pekora_game_plat/lang/en_us.json) | `assets/pekora_game_plat/lang/{zh_cn,en_us}.json` 的键名和占位参数须一致。按钮文字单独翻译，避免烘焙进贴图 |

**专用资源索引**　四色牌的[顶牌布局与结算界面](../games/color_cards/assets/ui.md)、[本人离手与桌面薄牌](../games/color_cards/assets/table.md)和[触桌气浪和轨迹](../games/color_cards/assets/feedback.md)共用牌面。斗地主另见[桌心显示](../games/doudizhu/assets.md#8-r-桌心与手牌)。

| 四色牌 | 运行资源或制作入口 |
| --- | --- |
| [桌心转盘与声音](../games/color_cards/assets/feedback.md#桌心转盘) | [72×104 转盘牌](../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/cards/none/wheel.png) |
| 闪电图形由 `cards/symbols.py`、`ui/icons.py` 生成 | [72×104 闪电牌](../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/cards/none/lightning.png) · [9×9 闪电](../../src/main/resources/assets/pekora_game_plat/textures/gui/common/lightning.png) · [12×12 雷云](../../src/main/resources/assets/pekora_game_plat/textures/gui/common/storm.png) |
| [雷暴制作与替换](../games/color_cards/assets/feedback.md#雷暴素材) | [两张天空贴图与一张积云图集](../../src/main/resources/assets/pekora_game_plat/textures/effect/color_cards) · [局部着色器](../../src/main/resources/assets/pekora_game_plat/shaders/core) · [光影兼容绘制](../games/color_cards/plans/live-feedback.md#cf2-光影下的雷暴) |
| [四色变色素材、导出与回退](../games/color_cards/assets/feedback.md#四色变色素材) | [公共绘制入口](../../src/main/java/dev/gameplat/common/client/effect) |
| [金色折角、四色纸皇冠与烟花](../games/color_cards/assets/feedback.md#报单和落冠) | [音源](../../scripts/assets/sounds/crown.py) |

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

示意图只作布局参考，操作见[准备界面](gameplay.md#入座与准备界面)。面板右对齐，宽度目标 20%～25%，半透明奶油白亚麻配浅木框和红缝线，世界不模糊。顶栏列玩法、规则和人数，中部依次排头像、名称和状态，空间够时补文字。底部按身份显示操作或等待提示，双按钮含「补齐并开局」时至少宽 150、间隔 4，空间足够时显示 Esc 提示。查房只读，收起后的等待提示独立绘制。尺寸均为 GUI 单位。

### 房间面板替换入口

| 对象 | 位置和约束 |
| --- | --- |
| 面板布局 | [RoomPanelLayout](../../src/main/java/dev/gameplat/common/client/room/RoomPanelLayout.java) 取 GUI 宽度约 23%，至少 110。高分辨率按整数倍放大，`RoomPanelLayout.onButton` 按同倍率逆算命中。两款最小检查尺寸 320×240 |
| 面板绘制 | [RoomPanelScreen](../../src/main/java/dev/gameplat/common/client/room/RoomPanelScreen.java) 只在前台读房间视图，HUD 不重画。[RoomPanel](../../src/main/java/dev/gameplat/common/client/room/RoomPanel.java) 内边距 8、标题高 42、席位行高 21～34、操作区高 20 |
| 席位 | [RoomRows](../../src/main/java/dev/gameplat/common/client/room/RoomRows.java) 按房主、逆时针已入座者、空位、缺椅排斗地主三行。四色牌只画[已入座成员](../games/color_cards/interaction.md#桌椅布局)，分母取实际椅数。头像边长 12 或 16，先保状态列再截短长名 |
| 文案 | 游戏名用 `game.pekora_game_plat.<游戏 ID>`，其余用 `gui.pekora_game_plat.room.*`。`RoomPanel.drawAction` 在原位以禁用按钮显示 `gui.pekora_game_plat.room.start_accepted` |
| 已准备提示 | `RoomClientEvents.drawReadyHint` 调用 `RoomPanel.drawReadyHint`，左上留 8，深棕底米白字显示玩法、人数和已准备 |

**共用贴图**　[textures/gui/common/](../../src/main/resources/assets/pekora_game_plat/textures/gui/common) 下同名透明 PNG，图片不烘焙文字。用原版字体和语言文件，保留点击矩形及边框厚度。专用图标见[四色牌](../games/color_cards/assets/ui.md#界面贴图与回退)和[斗地主](../games/doudizhu/assets.md#8-r-三席圆环与公开提示)。

| 文件名（省略 .png） | 像素 | 绘制与回退 |
| --- | --- | --- |
| `linen`、`cocoa` | 11×11 | [UiFrame](../../src/main/java/dev/gameplat/common/client/ui/UiFrame.java) 用浅亚麻画房间、菜单与成绩单，深棕画手牌与说明。四侧各固定 5 单位，拉伸中央 1 单位。区域太小或缺图画底色和轮廓 |
| `honey`、`wood`、`apple`、`disabled` | 11×11 | [UiButton](../../src/main/java/dev/gameplat/common/client/ui/UiButton.java) 用蜂蜜黄表示准备、开局、出牌和确认，深棕表示摸牌、重选、取消和返回，苹果红表示清空和让座，灰棕降低亮度与饱和度表示禁用。切角带立体边，悬停提亮，在原按钮内按住微沉 1 单位，松开回弹。缺图沿用面板回退 |
| `crown`、`ready`、`waiting`、`gear` | 11×11 | 房主、已准备、未准备、管理，对应皇冠、绿勾、灰点、齿轮。缺图用状态文字或自绘图形，斗地主的管理入口改用文字按钮 |
| `turn_track` | 92×92 | `textures/gui/common/turn_track.png` 是半透明深棕轨道，中央透明。缺图画点线，箭头、状态、数字、外框和计时独立 |
| `gold`、`silver`、`bronze` | 11×11 | 按服务端名次显示前三奖牌，名次数字常留 |

**榜单与过渡**　[LeaderboardPanel](../../src/main/java/dev/gameplat/common/client/room/LeaderboardPanel.java) 绘制房间上方入口和居中榜单，语言键为 `gui.pekora_game_plat.board.*`。[LeaderboardLayout](../../src/main/java/dev/gameplat/common/client/room/LeaderboardLayout.java) 默认 274×216，按整数倍缩放，极小窗口按可用空间缩小。最多 10 行，行高 13。本人行浅青，长名先留统计列再截短。四色牌列胜场，斗地主列带正负号的净积分。检查空榜、高亮、长名及 `RoomPanelLayout.onLeaderboard`、`LeaderboardLayout.onBack` 命中。[UiMotion](../../src/main/java/dev/gameplat/common/client/ui/UiMotion.java) 用 160 毫秒做过渡，房间侧栏滑动最多 12，榜单淡入。

## 普通电脑外观

- [桌边渲染](../../src/main/java/dev/gameplat/common/client/computer/ComputerRenderer.java)复用桌心方块实体的渲染周期，按物理椅位和朝向放置。[坐姿](../../src/main/java/dev/gameplat/common/client/computer/ComputerModel.java)以椅面高 10/16 格为支点，按世界时间和椅位做轻微待机动作。模型从本机 Minecraft 1.20.1 的 `ModelLayers` 单独烘焙，不创建世界实体。
- [头像与材质](../../src/main/java/dev/gameplat/common/client/computer/ComputerPortrait.java)直接使用客户端游戏资源。头像环和结算取头部正面区域，村民、猪灵、僵尸按 64×64，骷髅、猫、狼、苦力怕按 64×32 的原版 UV 缩放。两款游戏的结算行只显示本地化物种名，局内保留电脑前缀。模组不重新分发原版资源，无新增第三方文件。
- 资源包沿用 `assets/minecraft/textures/entity/` 下的 `villager/villager.png`、`villager/type/plains.png`、`piglin/piglin.png`、`zombie/zombie.png`、`skeleton/skeleton.png`、`cat/tabby.png`、`wolf/wolf.png`、`creeper/creeper.png`。保留比例与 UV，可等比放大。替换也会影响对应原版生物，移除覆盖文件并按 F3 + T 恢复原版。缺椅或未知外观不绘制该席模型。实测见[阶段 9 第三组](verification.md#阶段-9-第三组)。

## 两款游戏的个人读条

[TableHud](../../src/main/java/dev/gameplat/common/client/ui/TableHud.java) 将圆环和只读顶牌放大至 1.2 倍，窄窗限制圆环。顶牌上沿距顶 5，宽取偶数，按 2∶3 显示。常规尺寸为 38×57～48×72，长牌组见[斗地主](../games/doudizhu/assets.md#8-r-桌心与手牌)。

[RingLayout、RingFlow、RingTrack、RingFace 和 RingTimer](../../src/main/java/dev/gameplat/common/client/ring) 独立于游戏数据。头像在局部坐标下为 16、20 或 24，五席起各减 2。RingPortrait 和房间共用 [PlayerPortrait](../../src/main/java/dev/gameplat/common/client/PlayerPortrait.java)，按 UUID 从原版连接读皮肤，缺图用默认头像，空席不查。圆环另见[女仆身份](#女仆身份标识)和[斗地主缺席回退](../games/doudizhu/assets.md#8-r-三席圆环与公开提示)。行动席的木框外加双层青白描边。奶油白箭头沿切线运行，5.5 秒一圈，通常 7 枚，七席时 9 枚。[RingTrack.pause](../../src/main/java/dev/gameplat/common/client/ring/RingTrack.java) 的 26×28 底衬上画双竖线，下半部留归位人数。

[DecisionBar](../../src/main/java/dev/gameplat/common/client/ring/DecisionBar.java) 进度宽取屏宽一半，最多 240，厚 2，四周加 1 单位深棕轨道。蜂蜜黄 `#FFC337`，仅普通决策剩余 5 秒及以内转橙红 `#FF6033`。不闪烁、不写秒数，非零至少填 1 像素。RingTimer 在对手头像外单独画宽 2 的方形进度，沿用同色阈值。

[CardHud](../../src/main/java/dev/gameplat/forge/client/CardHud.java) 在限时操作界面展开时避让快捷栏。收起后按 Forge 本帧两侧较高的状态栏留空，至少 24，至多屏高三分之一。普通条下缘距可用底边 2，自动条距实际手牌上沿 2。8-R 恢复提示共用 `gui.pekora_game_plat.card.restore`。

自动等待时手牌叠 25% 中性灰（`#40808080`），[斗地主按钮](../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuScreen.java)和[四色牌按钮](../../src/main/java/dev/gameplat/common/client/colorcards/screen/ColorCardsUiLayout.java)只写动作名，[四色牌席前文字](../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/NoticeRenderer.java)显示 1 秒。「跳过」沿用金色主按钮和普通读条，语言键 `gui.pekora_game_plat.color_cards.btn_confirm_skip`。

## 报单通知与桌牌

[LastCardNotice](../../src/main/java/dev/gameplat/common/client/ui/LastCardNotice.java) 复用深棕面板、现有玩家、电脑和女仆头像。通知高 25 个 GUI 单位，头像 15，长名按字宽缩略。语言键 `gui.pekora_game_plat.card.last_self` 和 `last_other` 可用语言资源包替换。升起 150 毫秒、稳态 1150 毫秒、淡出 200 毫秒。不接收输入。面板缺图沿用纯色回退，女仆缺图沿用文字回退。

[LastCardMarker](../../src/main/java/dev/gameplat/common/client/effect/LastCardMarker.java) 用 14×18 像素行绘制红底金边、米白数字与底座，采用原版文字渲染层及运行时白色纹理 `minecraft:textures/misc/white.png`，保留深度遮挡。通知结束后从底座弹出 220 毫秒，标记高度为对应手牌高度的 65%。[四色牌](../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/LastCardSeats.java) 和[斗地主](../../src/main/java/dev/gameplat/common/client/doudizhu/PokerLastCards.java) 分别提供手牌坐标及同桌身份。归位直接呈现静态牌。图形为项目原创，沿用项目授权，调整像素行需重新编译。无新增外部素材、音效或模型依赖。

## 女仆身份标识

工作图标由 [TabletopExtension](../../src/main/java/dev/gameplat/forge/compat/maid/TabletopExtension.java) 复用四色牌桌物品，模型沿用现有资源包，注册缺失时返回空图标。世界里的女仆外观、坐姿动画及贴图由玩家安装的模组负责。[SeatEntity](../../src/main/java/dev/gameplat/common/world/seat/SeatEntity.java) 将女仆的模型原点放在椅面下 1/16 格，真人高度保持原值。本项目不收录其模型、贴图或音效。

两款游戏结算沿用女仆原名，缺头像只回退图形。准备房间、两款游戏局中圆环和结算由 [MaidRoomPortrait](../../src/main/java/dev/gameplat/forge/client/MaidRoomPortrait.java) 按桌心与女仆 UUID 查找已加载的实体，取当前基岩模型头部和贴图。用 Forge 的无方向光材质保留贴图原色。[PortraitFrame](../../src/main/java/dev/gameplat/common/client/computer/PortraitFrame.java) 跟随面板缩放和位移，裁掉越界发饰并清理头像框内的深度，避免遮住后画的角标。房间头像宽高为 12 或 16，圆环跟随[头像尺寸](#两款游戏的个人读条)，四色牌结算为 12～16，斗地主结算为 20，均按 GUI 单位计算。换装沿用车万女仆的模型包，本模组不缓存或分发模型与贴图。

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

Blockbench MCP 保存桌椅 `.bbmodel`，导出 Java 方块模型和贴图。手绘配合 Python 色板、边框、字形和符号模板批量制作[牌面、反向角标及牌背](../games/color_cards/assets/table.md#田园四色牌制作规格)。通用椅、控件、榜单、点击声和纸牌声按需复用，专属桌、牌面和特殊动效归各游戏。

**音效替换**　[清单](../../src/main/resources/assets/pekora_game_plat/sounds.json)以 `pekora_game_plat` 为命名空间。按 `sounds/<游戏 ID>/<名称>.ogg` 覆盖 44.1 kHz 单声道 OGG Vorbis。更名时给对应事件设 `"replace": true`，保留原有预加载设置和桌面声 `"attenuation_distance": 8`。桌心声随方块音量线性衰减，个人声随玩家音量，两者都跟随主音量。缺声、静音或过期不补播，不影响画面、规则或时限。替换共用事件会影响两款游戏。

**音频工具**　在 Mac 源仓库根目录为 `scripts/assets/sounds/export.py` 临时安装以下 Python 3 依赖。已验证的环境为 Python 3.13.5、soundfile 0.13.1 自带 libsndfile 1.2.2。游戏与构建只读成品。

```sh
python3 -m pip install --target .local/phase65/audio-tools --no-deps --only-binary=:all: soundfile==0.13.1 cffi==2.0.0 pycparser==2.23
PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check
```

去掉 `--check` 会重写 OGG 与清单。只读模式核对可复现字节、资源键、单声道、采样率、长度、首尾和峰值。编解码器版本不同可能产生不同字节。

在 `scripts/assets/` 依次运行 `python3 -B -m furniture.export --check`、`python3 -B -m cards.deck --check`、`python3 -B -m ui.theme --check`，只读核对源工程、模型和导出文件。牌面目录中遗留的多余 PNG 也会报错。回到根目录运行 `./scripts/gradle17 --offline :test --tests "*Orchard*"`，检查模型引用、61 张基础牌面、12 张桌面显色变体与牌背的颜色和尺寸。测试会在内存中模拟缺图、宽度和高度错误。72×104 px 是内置牌图的制作规格，不限制玩家资源包的分辨率。

发布前在源码仓库根目录检查。以下命令只用于开发验收，Windows 试玩副本无需安装素材制作工具。

1. 按上方音频工具示例设置 `PYTHONPATH`，运行 `python3 -B scripts/assets/sounds/export.py --check`，核对[四色牌](../games/color_cards/assets/feedback.md#田园音效设计)与[斗地主](../games/doudizhu/assets.md#8-f5-音效)。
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

### 德州 T1 临时资源

仅供 [长桌原型](../games/texas_holdem/interaction.md#t1-静态方案) 测量。以下程序绘制部分为本项目自制，使用项目内既有资源和游戏运行时可用的原版素材，不引入外部下载、额外授权或音轨。

| 用途 | 规格、来源与替换位置 |
| --- | --- |
| 桌面、庄牌与筹码 | [FeltMesh](../../src/holdemScene/java/dev/gameplat/scene/holdem/FeltMesh.java) 以 5×3 格长圆面、木边、软包和双色绒面绘制。筹码半径 0.071 格，最多 7 层，颜色按金额分档，金色用于收池。改几何和配色后复查 [Felt](../../src/holdemScene/java/dev/gameplat/scene/holdem/Felt.java) 的定位与遮挡。原型采样检查墨绿桌布，换色时须同步更新检查 |
| 牌面与 HUD | [Hud](../../src/holdemScene/java/dev/gameplat/scene/holdem/Hud.java) 与世界层复用[斗地主扑克牌](../games/doudizhu/assets.md#8-f2-扑克牌)的 52 张 64×96 牌面及背面，不含王。牌面按既有资源包路径替换。圆环复用共用轨道、头像与原版默认皮肤。面板、数字和按钮用 640×360 GUI 坐标和原版字体绘制，临时中文仅在原型使用 |
| 机位和环境 | [Pavilion](../../src/holdemScene/java/dev/gameplat/scene/holdem/Pavilion.java) 在隔离世界摆放项目内游戏椅、原版木板、灯笼和树叶。世界内只放椅子与环境，桌面为客户端几何，没有新增注册或发布材质 |

换回常规启动参数即可停用。需要回看旧版时用对应提交和新的场景名复现，保留原图和旧副本。

### 德州第五组基础资源

- [中央模型](../../src/main/resources/assets/pekora_game_plat/models/block/texas_holdem_table.json)和[两侧端盖](../../src/main/resources/assets/pekora_game_plat/models/block/texas_holdem_table_end.json)按[桌心](../../src/main/resources/assets/pekora_game_plat/blockstates/texas_holdem_table.json)及[外围](../../src/main/resources/assets/pekora_game_plat/blockstates/table_space.json)状态旋转。[物品](../../src/main/resources/assets/pekora_game_plat/models/item/texas_holdem_table.json)缩至一半。三份 JSON 的 `elements` 保留原阶梯轮廓供碰撞对照。正式 Forge 画面由 [HoldemTableModel](../../src/main/java/dev/gameplat/forge/client/texasholdem/HoldemTableModel.java) 读取 `part`，烘焙 [HoldemTableMesh](../../src/main/java/dev/gameplat/forge/client/texasholdem/HoldemTableMesh.java) 的直段、两端各 16 段半弧和双柱。长宽 5×3 格，毡高 1、扶手高 1.058。沿用项目 T1 原创几何、双色绒面、细纹、金线与木边。
- [holdem_canvas.png](../../src/main/resources/assets/pekora_game_plat/textures/block/holdem_canvas.png) 是项目用 Java ImageIO 生成的 16×16 纯白 RGB 底图，取中心色乘顶点色，避免原版白色混凝土压暗绒面。调单层色改网格，换整桌可覆盖三份 JSON，移除自定义 loader 即使用方盒模型。撤包后 F3 + T，回退几何代码需重建。替换时保持坐标和朝向，变更轮廓须同步[碰撞](../../src/main/java/dev/gameplat/common/world/table/LongTableShape.java)及逐格测试。
- 第五组[世界渲染](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemRenderer.java)只画牌背与公开牌。[基础界面](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemHud.java)和[操作面板](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemScreen.java)使用项目自制绘制逻辑、共用面板和按钮、原版字体与[斗地主牌面](../games/doudizhu/assets.md#8-f2-扑克牌)中的 52 张 64×96 牌和牌背。替换共用牌面须回测斗地主。文字在同命名空间的 `lang/zh_cn.json` 和 `lang/en_us.json`。
- 沿用项目资源授权，未加入外部贴图或声音。资源包换肤按原路径覆盖，撤下覆盖包并按 F3 + T 恢复。程序绘制与碰撞回退需恢复对应版本并重建。

### 德州第六组桌面与操作

- 正式长桌沿用上面的中央模型、端盖、物品和配套游戏椅。[HoldemFelt](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemFelt.java) 按 T1 桌心和实椅换算坐标，公共牌宽 0.273 格，底牌宽 0.196 格，复用 `textures/gui/doudizhu/cards/` 的 52 张 64×96 正牌与 `back.png`。仅参赛者在摊牌时看到未弃牌者正面。斗地主仍用全 54 张。
- [HoldemChips](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemChips.java) 用原版 `textures/misc/white.png` 着色并绘制堆底阴影。十二边形庄牌半径 0.105 格，筹码半径 0.071 格，每堆上限 7 层，蓝、红、紫区分金额，金色表示收池。金额和庄位用随相机转向的原版文本。
- [HoldemRenderer](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemRenderer.java) 在普通牌局通过 [HoldemLabelLayout](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemLabelLayout.java) 把文字底框投影到界面，优先排投入金额，再排庄位。金额面板与右栏之间过窄时，夹在中间的文字等比缩至最低 70%。不改牌面、筹码堆、实体庄牌和结算标牌。项目自绘排版，沿用原版字体，无新增外部素材。回退时一起恢复桌面标记的排布和界面占位。
- [个人界面](../../src/main/java/dev/gameplat/common/client/texasholdem) 以 640×360 GUI 为复拍基准。[HoldemLayout](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemLayout.java) 居中排列底牌、可见操作按钮和金额栏。按钮宽 78，间距 4，隐藏项不占位。顶部手数、轮次、底池和计时文字放大至 1.25 倍，长文按可用宽度收小。已翻牌下方留 8 个 GUI 单位，含阴影、留白和边框。查看和回房时为快捷栏与状态条留位，绘制和点击统一使用同一布局。左上席位环中央留空。多池分配沿用顶部结算框，宽 420 GUI 单位。[HoldemStyle](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemStyle.java) 统一绘制深绿底、切角木框、金线及按钮状态，头像、计时和右上角 20×20 齿轮复用项目素材，缺图时显示「牌局管理」。首次下注与加注面板含边框宽 248，与快捷金额说明框对齐。内容宽 240，两端的 ±10 按钮各宽 28，滑块中心行程为 176，绘制与命中共用同一组坐标。项目原创绘制，沿用项目授权。牌面、原版材质与中英文本可按路径覆盖或撤下后 F3 + T，替换共享牌面时一起查斗地主。几何、坐姿和交互回退按对应提交重建，两端须用同版协议。
- 顶部河牌出现前，[HoldemFrame](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemFrame.java) 在原有等待时间内用 240 毫秒将前四张平移半个牌距。`HoldemLayout.boardPose` 保持五张牌同尺寸，河牌只随正常翻转改变可见宽度。右侧[图鉴](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemGuide.java)采用三行三列，标准框为 120×66 个 GUI 单位。显示最佳五张时高度为 108，牌宽 17，用金色下划线标记底牌。按可用空间等比缩放，同时避开公共框、齿轮与右下记录。均复用现有牌图与面板，调整或回退只涉及德州界面绘制。

### 德州行动反馈

- [HoldemFeedback](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemFeedback.java) 在 640×360 GUI 基准下用现有头像与切角面板画右下角记录和中下方通知。记录框按四行预留，基准宽 120，距右边和底部各 8。矮窗收紧行距，极窄时在快捷栏右侧省略标题，保留四行。通知最多两条。通知右端只留内边距。[HoldemLayout](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemLayout.java) 固定公共区中轴和轮盘边界，调整时需复核金额栏、席前投入和转入结算的起点。[HoldemTableLight](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemTableLight.java) 以原版 `minecraft:textures/misc/white.png` 着色绘制桌沿高亮和相隔 240 毫秒的双波纹。均为项目自绘，不分发原版纹理。修改几何或回退到旧显示时一并核对 HoldemHud、HoldemRenderer 及两端协议。
- [合成源](../../scripts/assets/sounds/holdem.py) 用固定种子合成 15 个原创非音乐短音效，无外部采样。沿用项目许可。[导出工具](../../scripts/assets/sounds/export.py) 使用 `--game texas_holdem` 生成 `assets/pekora_game_plat/sounds/texas_holdem/*.ogg` 与 [sounds.json](../../src/main/resources/assets/pekora_game_plat/sounds.json) 事件。加 `--check` 校验。规格为 Ogg Vorbis、44.1 kHz、单声道、预加载。资源包按同一路径覆盖，移除覆盖后重新加载即可恢复。正式资源回退时连同合成源、事件和调用方一起回退。
- [HoldemAudio](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemAudio.java) 通过方块音量播放 11 个公开事件，按桌心距离衰减至 8 格。个人提示按玩家音量播放，包含点击、轮到本人、牌型提升、倒计时警告，个人输赢复用四色牌的 `win` 和 `end`。事件不可用或静音时保留视觉反馈。

### 德州第七组席位标记

[HoldemRing](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemRing.java) 在座次环（2～4 席 20×20，5～8 席 18×18，按可用空间缩放）和成绩单（14×14）复用玩家、[电脑和女仆头像](../../src/main/java/dev/gameplat/common/client/computer)，实体暂不可见时回退到文字。桌边使用共用的七种原版生物坐姿。原版与女仆素材由运行环境提供，不另行打包。托管、暂离和缺椅状态沿用项目字体与按钮风格，项目原创排版。中英文本覆盖 `lang/zh_cn.json`、`lang/en_us.json` 后按 F3 + T，回退时撤下覆盖，程序绘制与协议一起按提交重建。

### 德州第八组成绩单与榜单

[HoldemScores](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemScores.java) 负责整场排序，原独立成绩单由下方体验专项合并面板取代。本人金色标记，正、负、零收益分别用薄荷绿、珊瑚红、灰色。[LeaderboardPanel](../../src/main/java/dev/gameplat/common/client/room/LeaderboardPanel.java) 复用房间榜框、奖牌和字体，德州两列为累计净收益与场数。均为项目原创程序排版，无新增外部素材。可用语言资源包覆盖中英文后 F3 + T，撤掉覆盖恢复文本，排版按对应代码和通道版本一起回退重建。

## 替换验收清单

阶段 4～5 原型已验证单张覆盖与双端不同外观。下列为复验模板，历史结果见[阶段 6](../games/color_cards/history/stage-6.md)。

- [ ] 四向摆放、桌边交互、椅面高度、坐姿与原定位一致，碰撞贴合新轮廓，旧存档可继续使用。
- [ ] 检查物品栏、手持、掉落物及破坏粒子，确认无缺失纹理或重复模型。
- [ ] 调整 GUI 缩放，检查中英文、长名称、按钮边界、悬停和实际点击位置。
- [ ] 覆盖单张贴图并移除重载，恢复原有内置贴图或程序回退。
- [ ] 两个客户端使用不同外观，出牌结果、选中区域和手牌隐私保持一致。
- [ ] 检查最终 JAR，确认未包含设计稿和源工程，记录替换前后的包体积。

### 德州新手引导与操作

[HoldemRoomGuide](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemRoomGuide.java) 绘制 428×300 的准备房教程和图鉴。两种弹窗的底色、牌面与文字共同上移 20 个深度单位，保证覆盖房间标题和按钮。[HoldemGuide](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemGuide.java) 绘制局内速查与五张牌，[HoldemHelp](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemHelp.java) 和 HoldemScreen 绘制操作提示、金额与梭哈确认。沿用项目自制扑克牌、德州木边绒面和游戏字体。无外部素材。资源包覆盖原牌面或语言文件中的德州 guide、peek、help 键，F3 + T 重载，撤下覆盖恢复。布局回退同时恢复点击区域与对应测试。

### 德州体验专项结算面板

[HoldemSettlement](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemSettlement.java) 在 640×360 GUI 上绘制 420×299 面板与 110×26 主按钮，按可用高度和宽度等比缩小。超过四席用紧凑行。[HoldemShowdown](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemShowdown.java) 将公牌框展开到 420×126，左右按亮牌人数缩放，最终右上角牌宽 24，金框标出底牌。[移牌与时间轴](../../src/main/java/dev/gameplat/common/client/texasholdem/showdown) 和原型共用曲线与展开节奏。[HoldemAwards](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemAwards.java) 绘制退款、资格、余数、到账和已分池记录。弃牌获胜时沿用获胜面板，先淡入标题，再显示奖池，发奖时底行淡出提示再淡入所得和余额。宽 420，按池数选择 134、150 或 158 的高度。[HoldemComparison](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemComparison.java) 绘制选牌、同点扫描与首处差异。[HoldemPots](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemPots.java) 以实椅为基准定位独立金色筹码堆、标牌、资格金线和绕牌路径。分堆最多三层，显示精确金额。退回堆用青色，由 [HoldemChips.ReturnStack](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemChips.java) 按已有余额堆顶计算低弧和合并高度。退款标牌放在本席筹码外侧，宽度上限 0.235 格。修改轨迹或回退时同步核对 HoldemFelt 的落点、HoldemRenderer 的标牌和 HoldemFrame 的到账时间。[HoldemSounds](../../src/main/java/dev/gameplat/common/client/texasholdem/HoldemSounds.java) 复用现有发牌、点击、翻牌和筹码短音效，与个人比牌进度同步。项目自制排版、程序筹码和按钮，复用现有扑克牌和原版字体，无新增外部素材。文字可在语言资源包覆盖 `texas_holdem.settle.*` 并 F3 + T，移除覆盖恢复。改动几何时同步检查按钮命中。本轮转场回退时同步恢复 HandResult 展示时长和原型引用，未更改德州协议。

### 德州体验专项结算预览

[结算原型](../../src/holdemScene/java/dev/gameplat/scene/holdem/SettlementHud.java)在 640×360 GUI 上按项目图稿绘制 420×299 面板、按钮、筹码和演示指针。[同框亮牌](../../src/holdemScene/java/dev/gameplat/scene/holdem/ShowdownHud.java)将顶部 204×78 公共牌框展开到 420×126，再向下接入原面板。[获胜五张](../../src/holdemScene/java/dev/gameplat/scene/holdem/WinningFive.java)按引擎牌序从公共牌和亮出的底牌位置移到右上角，牌宽由 30 缩至 24，金框标识底牌。翻牌、桌面筹码与面板共用 [SettlementMotion](../../src/holdemScene/java/dev/gameplat/scene/holdem/SettlementMotion.java) 时间轴。项目原创排版和动效，复用 T1 框、原版字体和[已有扑克牌](#德州第五组基础资源)。仅在隔离预览使用，未引入新的发布资源。改样式在预览类中调整，移除 `-PholdemSettlement` 即恢复原 T1 分镜。
