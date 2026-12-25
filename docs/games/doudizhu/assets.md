# 斗地主美术与表现

[返回目录](README.md) · [操作与交互](interaction.md) · [通用桌椅](../../common/assets.md) · [出牌与过渡](rules.md#出牌与过渡)

8-F 已确认，第一组使用临时资源，第五组接入[麦田丰收资源](#第五组-麦田丰收资源)。下图是本次生成的设计参考，只存放于文档目录，不随模组发布。

**读图说明**　参考桌布、牌背、木色和构图。图中的「提示」按钮已取消，正式操作以[按钮表](interaction.md#8-e4-操作按钮与过牌)为准。手牌区参照茶馆与野餐方案的紧凑高度，大小王写全称。示意牌序和头像布局不作为规则或验收依据。

![麦田丰收概念图，浅蓝灰桌布、麦穗刺绣和单排二十张手牌](../../assets/doudizhu/wheat-harvest-concept.png)

## 第一组临时资源

资源包根目录为 `assets/pekora_game_plat/`。下列映射用于第一组基础版本，后续沿用标识。

- [专属桌](../../../src/main/resources/assets/pekora_game_plat/models/block/doudizhu_table.json)沿用项目原创 3×3 切角几何、15/16 格桌面和四向旋转。模型引用原版 `minecraft:block/oak_planks` 与 `minecraft:block/light_blue_wool`，不分发原版图片。物品继承方块模型。覆盖 `models/block/doudizhu_table.json` 的 `wood`、`surface` 可单独换材质。若覆盖父模型的几何，两桌都会受影响。
- [PokerFace](../../../src/main/java/dev/gameplat/common/client/doudizhu/PokerFace.java)按 `textures/gui/doudizhu/cards/<牌 ID>.png` 查询独立整牌图，例如 `hearts_10.png`、`big_joker.png`。尚未内置 PNG 或固定正式分辨率。无覆盖图时返回项目内定义的红黑文字、点数和花色，双王使用中英文译名。字符由游戏字体提供，无外部图像或字体文件。
- 移除覆盖并按 F3 + T 重载，恢复内置模型和缺图回退。自动测试仅模拟资源查询与缓存清除，实机重载和视觉效果待验。

## 第四组基础桌面与界面

- [DoudizhuRenderer](../../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuRenderer.java)按桌面正面和四向椅位布置三个出牌区。每张牌约 0.124 × 0.192 格，超过十张时暂分两排，桌心保留三张底牌。只读公开桌面，暗底用三个蓝色矩形代替，公开后才查询真实牌面。缺图时用游戏字体和原版 `minecraft:textures/block/white_concrete.png` 着色，不分发原版纹理。
- [MatchHud](../../../src/main/java/dev/gameplat/common/client/doudizhu/MatchHud.java)显示本人手牌、跟牌目标、身份和时限。[MatchLayout](../../../src/main/java/dev/gameplat/common/client/doudizhu/MatchLayout.java)统一绘制位置和点选边界。手牌 32×46、目标牌 18×27、底牌 21×31，均为 GUI 单位。整牌图按区域缩放，建议使用约 2:3 的纵向图，并让点数与花色靠近左上角。320×240 窗口展示 20 张手牌时，每张至少露出左侧 14 单位。选中上移 8 单位并加金边。本人决策时限按服务端剩余秒数绘制手牌下方的进度条。
- [DoudizhuScreen](../../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuScreen.java)的按钮、确认框和结算复用[田园界面素材](../color_cards/assets/ui.md#界面贴图与回退)，缺图时使用内置底色和边框。翻译键为 `gui.pekora_game_plat.doudizhu.*`。选中描边、计时条与暗底色块均由项目代码绘制，未引入外部素材。手牌、目标和世界牌面共用第一组的独立 PNG 覆盖路径与重载方式。
- 本组只支持逐张点选。正式牌背、扇形手牌、圆环、拖选和长组合重叠留在第五组，音效与动画留在第六组。小窗口、长组合辨识、不同资源包与实际操作感受仍需试玩确认。

## 第五组 麦田丰收资源

资源包以 `assets/pekora_game_plat/textures/` 为根。以下 61 张 PNG 均由本项目原创像素点阵和绘制脚本生成，沿用项目授权。桌子复用本项目原有几何与通用桌游椅，不嵌入概念图、外部字体或第三方素材。

| 路径 | 规格 | 用途 |
| --- | --- | --- |
| `block/harvest_oak.png` | 32×32 | 浅暖橡木、腿套和金属角扣。下部第 27～30 行供包边采样，右下 6×6 为角扣铆钉 |
| `block/doudizhu_tablecloth.png` | 128×128 | 左上 88×88 覆盖切角桌面，四角金麦穗，米白双缝线。中间留给底牌和出牌区 |
| `item/doudizhu_table.png` | 128×128 | [物品模型](../../../src/main/resources/assets/pekora_game_plat/models/item/doudizhu_table.json)继承[专属桌](../../../src/main/resources/assets/pekora_game_plat/models/block/doudizhu_table.json)，物品形态使用放大的交叉麦穗和单独的物品栏视角。放置后切换到四角麦穗 |
| `gui/doudizhu/cards/<牌 ID>.png` | 64×96 | 54 张独立整牌，透明切角。红黑两套侍从、王后、国王，另绘红金大王和深灰小王。双王角标直接绘制中文全称 |
| `gui/doudizhu/cards/back.png`、`hidden.png` | 64×96 | 蓝白格交叉麦穗牌背和米色暗纹隐藏面。两面与牌张身份无关 |
| `gui/doudizhu/crown.png`、`wheat.png` | 16×16 | 透明底皇冠和单枝麦穗，分别表示地主与农民 |

**换肤与回退**　只须按同路径放入需要替换的图片，移除覆盖后按 F3 + T 恢复内置素材。普通牌名由 `spades`、`hearts`、`clubs`、`diamonds` 与 `3`～`10`、`j`、`q`、`k`、`a`、`2` 用下划线连接。双王用 `big_joker`、`small_joker`。例如单独替换红桃 10 时只需放入 `gui/doudizhu/cards/hearts_10.png`。保留 2∶3 纵横比，按原图从零起算，将点数和花色放在左上角 x=4～19、y=5～43 区域，右下角旋转 180°，避免叠牌遮挡。不要在中性面写入牌张信息。

资源完全缺失时，[PokerFace](../../../src/main/java/dev/gameplat/common/client/doudizhu/PokerFace.java)按牌回退到文字和花色，双王使用当前游戏语言。[PokerSurfaces](../../../src/main/java/dev/gameplat/common/client/doudizhu/PokerSurfaces.java)在世界中回退到蓝色牌背和米色隐藏面，[SeatRing](../../../src/main/java/dev/gameplat/common/client/doudizhu/SeatRing.java)用身份译名首字代替图标。桌子材质缺失时使用游戏的缺图标识，移除失效的资源包或恢复模组内置图片即可。覆盖共用父模型会同时影响两款牌桌。

**重新生成**　在项目根目录执行以下命令，仅依赖 Python 3 标准库。将第二行的 `--check` 去掉会按照[牌面](../../../scripts/assets/doudizhu/cards.py)、[人物点阵](../../../scripts/assets/doudizhu/figures.py)与[麦穗纹样](../../../scripts/assets/doudizhu/harvest.py)重新写出全部贴图。预览保存在本机 `.local/doudizhu-art/`，不打入发布包。

```sh
cd scripts/assets
python3 -B -m doudizhu.generate --check --preview
```

[生成入口](../../../scripts/assets/doudizhu/generate.py) · [牌张与身份图标测试](../../../src/test/java/dev/gameplat/common/client/doudizhu/DoudizhuCardResourcesTest.java) · [桌子资源测试](../../../src/test/java/dev/gameplat/common/world/table/DoudizhuTableResourcesTest.java) · [阶段验收](stage8.md)

### 第五组显示规格

- [世界桌面](../../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuRenderer.java)单张约 0.17×0.255 格，底牌放大 1.18 倍，出牌组合单排最多 20 张，牌背扇形最多显示 10 张。当前目标保留原色，其余牌变暗。桌上标牌写实际数量。旁人从持牌侧只能看到米色隐藏面。
- [手牌布局](../../../src/main/java/dev/gameplat/common/client/doudizhu/MatchLayout.java)按 GUI 尺寸将牌面从 32×48 调整到 48×72。20 张在 320×240 时各露出至少 14 单位。等待时按 2∶3 缩到 24×36～32×48，保留完整牌高。创造模式给快捷栏留 24 单位，生存模式按 Forge 本帧左右状态栏较高的一侧留空，最多占屏高的三分之一。预选牌抬起 3 单位。展开时悬停抬起 3 单位，选中抬起 8 单位，拖动时覆盖半透明青色。两种状态的选中金条都画在牌下，避开右下角标。跟牌目标 18×27，底牌 22×33。[手牌和进度条](../../../src/main/java/dev/gameplat/common/client/doudizhu/MatchHud.java)复用同一套牌面和文字回退。
- [三席圆环](../../../src/main/java/dev/gameplat/common/client/doudizhu/SeatRing.java)用原版在线皮肤、18 单位头像、席位角标、行动和余牌色环，缺少皮肤时显示座位号。[结算单](../../../src/main/java/dev/gameplat/common/client/doudizhu/ScoreSheet.java)为 292×194，胜方用金底和红绶带。描边、绶带、提示和倒计时由本项目代码绘制，面板与按钮沿用共用田园界面和回退。[操作说明](interaction.md)

## 8-F.1 桌椅与配色

- 专属 3×3 小切角方桌，沿用现有桌面高度、碰撞、四条桌腿与四向座位。暖橡木略调浅，局部调整桌腿、角扣和物品图标，继续使用通用红白格坐垫桌游椅。
- 浅蓝灰亚麻桌布，米白双排缝线，四角绣金色麦穗。桌心和三席出牌区留白，装饰不挡底牌和长组合。与四色牌的苹果桌分开维护，支持资源包替换。

## 8-F.2 扑克牌

- 暖白纸面、米色小切角、深色细边。左上显示点数和花色，右下旋转 180°。A 和 2～10 中央只印一个花色，与角标使用同一套点阵和颜色。黑桃、梅花用炭灰 `#26252B`，红桃、方块用砖红 `#B32922`。64×96 牌面上，角标花色为 16×16，2～10 中央为 20×20，A 中央为 24×24。J、Q、K 分别用原创像素侍从、王后、国王。
- 大王红金、小王深灰。用不同的帽子、轮廓和表情区分小丑。牌背奶油白边、蓝白格纹和交叉金麦穗。
- 对手的牌背扇形排列，少牌时按实际数量，多牌时增加重叠，可见牌背上限先按 10 张试排。头像旁显示真实数量。朝持牌人一侧对其他观察者显示中性隐藏面，不下发私牌。公开组合完整展示，长顺子、连对、飞机只压缩间距。

## 8-F.3 界面与身份

沿用[四色牌界面](../color_cards/assets/ui.md)的浅色亚麻面板、半透明深棕托板、木质头像框、蜂蜜黄主按钮、深棕次按钮、苹果红危险操作和浅色成绩单。计时条位于手牌下方，最后 5 秒转橙红。

| 场景 | 表现 |
| --- | --- |
| 房间与对局 | 等待时皇冠表示房主。进入叫抢时隐藏房主标识，地主确定后皇冠只表示地主，农民配麦穗。结算保留身份，用奖杯或绶带标胜方 |
| 圆环 | 行动者青白外框，余两张浅金内框，余一张橙红内框。个人输赢幅度与地主两份明细按交互文档展示 |
| 手牌 | 20 张优先单排，露出全部角标。悬停略抬起，拖选临时高亮，已选上移并描金边。拆炸时短暂橙色提醒 |
| 出牌 | 组合无效或压不住时禁用出牌，悬停解释原因。不推荐手牌，不另开组合预览 |

## 8-F.4 动画与特效

- 开局洗牌交错，分批发向三席。叫抢用短暂木牌标记，抢地主时皇冠移动、倍数跳动，确定地主后依次翻底，插入手牌的三张短暂高亮。
- 普通牌滑向对应出牌区，过牌显示「不要」气泡。加倍统一揭晓后数字回弹。新一轮领出时收拢旧牌，保留三张底牌。
- 顺子掠过麦浪，连对依次亮起成对金点，飞机飞过一架折纸飞机，四带二轻抬主体四张。
- 炸弹落桌后闪引线，局部烟团与碎纸散开。王炸双王跃起落桌，配红黑纸屑与金星。两者仅有视觉效果，不影响世界。春天从桌缘长出麦穗和花朵，反春天从农民方向向地主铺开。
- 沿用规则时长，普通出牌 0.6 秒、炸弹 1.5 秒、王炸 2.5 秒。末手效果并入结算过渡，不累加等待。装饰允许淡出，不遮挡下一次操作或占用决策时间。无强制运镜、震屏和全屏闪光，减少粒子时仍能辨认结果。

[PokerMotion](../../../src/main/java/dev/gameplat/common/client/doudizhu/PokerMotion.java)比对公开快照，暂停、重连或同一事件的计时更新不会重新起播。发牌按四批显示，亮底按三张顺序翻开。末手和春天共用 1.5 秒。由 [TableAnimation 和 HarvestEffects](../../../src/main/java/dev/gameplat/common/client/doudizhu/animation) 在桌面局部坐标中直接画，手牌与倍数由 [MatchHud](../../../src/main/java/dev/gameplat/common/client/doudizhu/MatchHud.java) 和 [SeatRing](../../../src/main/java/dev/gameplat/common/client/doudizhu/SeatRing.java) 绘制。均为项目原创程序绘制，沿用项目授权，无外部模型或粒子贴图。换肤沿用上方牌面、牌背和身份贴图路径，几何与节奏由代码控制。低粒子设置减少装饰，静态牌面和结果仍保留。

## 8-F.5 音效

第六组在[四色牌音效](../color_cards/assets/feedback.md)基础上增加四段桌面声。七种共用音效直接引用原有事件，没有复制音频。没有语音播报、选牌声、背景音乐或长循环。

| 原版音量分类 | 事件及基础音量 | 时机 |
| --- | --- | --- |
| 方块 | `color_cards.draw` 0.55、`color_cards.place` 0.50 | 发牌四批，每批三席共一声。普通组合落桌只响一次 |
| 方块 | `doudizhu.airplane` 0.55、`doudizhu.bomb` 0.58、`doudizhu.rocket` 0.58 | 飞机掠过、炸弹低爆、王炸脆响分别替代普通落桌声，飞机带牌也适用 |
| 方块 | `doudizhu.spring` 0.52 | 春天和反春天共用麦浪花开声，末手爆破仍在对应动画的爆点响起 |
| 玩家 | `color_cards.turn` 0.48、`color_cards.warning` 0.48 | 本人获得决策权、倒计时从 5 秒以上进入最后 5 秒。换席和重新订阅先建立基线 |
| 玩家 | `color_cards.announce` 0.45、`color_cards.win` 0.57、`color_cards.end` 0.50 | 参与者听见有人剩一张牌。结算时胜方听胜利声，负方听普通结束声 |

[桌面声音](../../../src/main/java/dev/gameplat/common/client/doudizhu/audio/PokerAudio.java)从桌心发出，在 8 格内线性衰减。个人声只根据本人连续收到的视图播放。[触发时机](../../../src/main/java/dev/gameplat/common/client/doudizhu/audio/PokerSounds.java)跟随公开动画和服务端决策，不参与计时。静音、缺失事件和过期拍点直接跳过，保留画面，恢复后不补播。

**换声与字幕**　[声音清单](../../../src/main/resources/assets/pekora_game_plat/sounds.json)以 `pekora_game_plat` 为命名空间。资源包可覆盖 `assets/pekora_game_plat/sounds/doudizhu/<名称>.ogg`，例如 `airplane.ogg`。同根目录的 `sounds/color_cards/` 存放共用声音，替换后两款游戏都会生效。更换路径时在资源包的 `sounds.json` 中为相应事件设 `"replace": true`，桌面声保留 `"attenuation_distance": 8`。四项新增事件的字幕由 `lang/zh_cn.json`、`lang/en_us.json` 中的 `subtitles.pekora_game_plat.doudizhu.<名称>` 提供。移除覆盖后按 F3 + T 恢复。

**制作来源**　[四段 OGG](../../../src/main/resources/assets/pekora_game_plat/sounds/doudizhu)均由项目[麦田音效脚本](../../../scripts/assets/sounds/doudizhu.py)调用[田园合成器](../../../scripts/assets/sounds/orchard.py)按音名固定种子生成。纸翼用纸张拍击和扫频噪声，爆破用短脉冲与分层噪声，麦浪用摩擦声和细小弹响。沿用项目授权，未使用外部录音。成品为 44.1 kHz 单声道 OGG Vorbis，约 0.46～0.88 秒。游戏与构建无需音频制作依赖。

按[田园音效制作说明](../color_cards/assets/feedback.md#田园音效设计)配置本机依赖后，在项目根目录执行以下命令，可复现并解码检查两套音效。去掉第一行末尾的 `--check` 只重新导出斗地主声音及清单中的对应事件。

```sh
PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --game doudizhu --check
PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check
```

## 制作时核对

核对小窗口与不同 GUI 缩放下的 20 张手牌、相邻或对坐时的长组合、局外人看到的中性隐藏面、末手叠加特效和低粒子模式。素材落地时再登记实际路径、尺寸、替换与回退方式及来源授权。
