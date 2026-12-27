# 斗地主美术与表现

[返回目录](README.md) · [操作与交互](interaction.md) · [通用桌椅](../../common/assets.md) · [出牌与过渡](rules.md#出牌与过渡)

> **仅源仓库**　下文 `scripts/assets/` 中的生成脚本用于制作牌面、人物和音效。Windows 试玩副本使用导出后的资源。

**当前换肤**　8-F 已确认，贴图见[麦田丰收资源](#第五组-麦田丰收资源)，尺寸与绘制以[8-R 桌心与手牌](#8-r-桌心与手牌)和[交互分配](interaction.md#8-e1-桌面与跟牌目标)为准。旧版尺寸仅供对照。[第四次试玩调整](feedback.md#第四次试玩反馈)已通过[玩家最终验收](stage8.md#玩家最终验收)。

生成的概念图仅供桌布、木色、牌背和构图参考，不入 JAR。手牌区取茶馆与野餐方案的紧凑高度，大小王写全称。图中「提示」已取消，操作按[按钮表](interaction.md#8-e4-操作按钮与过牌)，牌序与头像布局不作验收依据。

![麦田丰收概念图，浅蓝灰桌布、麦穗刺绣和单排二十张手牌](../../assets/doudizhu/wheat-harvest-concept.png)

## 第一组临时资源

[第一组](stage8.md#第一组-专属桌与扑克基础)沿用切角桌，`wood`、`surface` 临时引用 `minecraft:block/oak_planks` 与 `minecraft:block/light_blue_wool`，不分发原图。当时尚无内置牌图与固定分辨率，已按 `textures/gui/doudizhu/cards/<牌 ID>.png` 逐张查找，如 `hearts_10.png`、`big_joker.png`。只模拟资源查询与清缓存，未实测重载和画面。

## 第四组基础桌面与界面

[第四组](stage8.md#第四组-三人联机可玩)按椅位分三区，单张约 0.124×0.192 格，超过十张分两排。桌心暗底只画三个蓝块，公开后才查牌面。缺图用原版字体和 `minecraft:textures/block/white_concrete.png`。手牌、目标、底牌当时分别为 32×46、18×27、21×31 GUI 单位，仅逐张点选。小窗、长组合、不同资源包和手感当时待试玩。[第五组](stage8.md#第五组-正式交互与美术)接入牌背、圆环、拖选与叠牌，[第六组](stage8.md#第六组-表现战绩与交付)补动效和声音。

## 第五组 麦田丰收资源

[公共替换方法](../../common/assets.md#资源清单)适用于以下 61 张原创点阵 PNG。路径相对 `assets/pekora_game_plat/textures/`，沿用项目授权，无外部字体或第三方素材。

| 路径 | 规格 | 用途 |
| --- | --- | --- |
| `block/harvest_oak.png` | 32×32 | 浅暖橡木、腿套和金属角扣。下部第 27～30 行供包边采样，右下 6×6 为角扣铆钉 |
| `block/doudizhu_tablecloth.png` | 128×128 | 左上 88×88 覆盖切角桌面，四角金麦穗，米白双缝线。中间留给底牌和出牌区 |
| `item/doudizhu_table.png` | 128×128 | [物品模型](../../../src/main/resources/assets/pekora_game_plat/models/item/doudizhu_table.json)继承[专属桌](../../../src/main/resources/assets/pekora_game_plat/models/block/doudizhu_table.json)，物品形态使用放大的交叉麦穗和单独的物品栏视角。放置后切换到四角麦穗 |
| `gui/doudizhu/cards/<牌 ID>.png` | 64×96 | 54 张独立整牌，透明切角。红黑两套侍从、王后、国王，另绘红金大王和深灰小王。双王角标直接绘制中文全称 |
| `gui/doudizhu/cards/back.png`、`hidden.png` | 64×96 | 蓝白格交叉麦穗牌背和米色暗纹隐藏面。两面与牌张身份无关 |
| `gui/doudizhu/crown.png`、`wheat.png` | 16×16 | 透明底皇冠和单枝麦穗，分别表示地主与农民 |

**替换一张牌**　红桃 10 用 `gui/doudizhu/cards/hearts_10.png`。普通牌用 `spades`、`hearts`、`clubs`、`diamonds` 加下划线和 `3`～`10`、`j`、`q`、`k`、`a`、`2`。双王用 `big_joker`、`small_joker`。保持 2∶3，原图从零起算，左上角标限 x=4～19、y=5～43，右下旋转 180°。

**缺图**　[PokerFace](../../../src/main/java/dev/gameplat/common/client/doudizhu/PokerFace.java) 逐张退回红黑文字、点数和花色，双王用当前语言。[PokerSurfaces](../../../src/main/java/dev/gameplat/common/client/doudizhu/PokerSurfaces.java) 在世界中画蓝色牌背和米色隐藏面。桌子材质缺失会出现游戏缺图标识，移除失效覆盖或恢复内置图片。

**重新生成**　在项目根目录执行以下命令，仅依赖 Python 3 标准库。将第二行的 `--check` 去掉会按照[牌面](../../../scripts/assets/doudizhu/cards.py)、[人物点阵](../../../scripts/assets/doudizhu/figures.py)与[麦穗纹样](../../../scripts/assets/doudizhu/harvest.py)重新写出全部贴图。预览保存在本机 `.local/doudizhu-art/`，不打入发布包。

```sh
cd scripts/assets
python3 -B -m doudizhu.generate --check --preview
```

[生成入口](../../../scripts/assets/doudizhu/generate.py) · [牌张与身份图标测试](../../../src/test/java/dev/gameplat/common/client/doudizhu/DoudizhuCardResourcesTest.java) · [桌子资源测试](../../../src/test/java/dev/gameplat/common/world/table/DoudizhuTableResourcesTest.java) · [阶段验收](stage8.md)

### 第五组显示规格

当时[世界桌面](../../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuRenderer.java)单张约 0.17×0.255 格，底牌放大 1.18 倍，按席位单排展示最多 20 张。8-R 改为[桌心牌组](#8-r-桌心与手牌)，移除常驻标牌、18×27 跟牌目标和 22×33 底牌。历次手牌修正见[等待手牌修复](stage8.md#第五组等待手牌修复)。

## 8-F.1 桌椅与配色

沿用[共用几何、碰撞和红白格椅](../../common/assets.md#模型坐标与碰撞)。浅蓝灰亚麻桌布中央给亮底和长组合分时使用。单独替换 `models/block/doudizhu_table.json` 的 `wood`、`surface`，改父模型几何会同时影响苹果桌。

## 8-F.2 扑克牌

暖白纸面、米色切角、深色细边。黑桃、梅花炭灰 `#26252B`，红桃、方块砖红 `#B32922`。角标花色 16×16，A 和 2～10 中央只印一枚同色同点阵花色，A 用 24×24，数字牌用 20×20。J、Q、K 对应侍从、王后、国王。双王以帽子、轮廓和表情区分。牌背加奶油白边。

对手扇面按张数重叠，最多画 10 张，真实张数在头像旁。朝持牌者一侧只画中性面，不能写入牌张信息。公开长组合压缩间距，保留全部牌。

## 8-F.3 界面与身份

[DoudizhuScreen](../../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuScreen.java) 复用[共用控件](../../common/assets.md#房间面板替换入口)、[个人读条](../../common/assets.md#两款游戏的个人读条)、[女仆头像和文字回退](../../common/assets.md#女仆身份标识)与[报单通知与桌牌](../../common/assets.md#报单通知与桌牌)。文案用 `gui.pekora_game_plat.doudizhu.*`。操作含义见[按钮与过牌](interaction.md#8-e4-操作按钮与过牌)。

[结算单](../../../src/main/java/dev/gameplat/common/client/doudizhu/ScoreSheet.java) 为 292×194 GUI 单位，保留身份，金底红绶带标记胜方。UiMotion 在 160 毫秒内淡入，整板从 95% 放大到 100%，按钮、文字和头像同步，悬停和点击按同帧逆变换。保留王炸单列及中英文 `gui.pekora_game_plat.doudizhu.kind.rocket`。

### 8-R 三席圆环与公开提示

- [SeatRing](../../../src/main/java/dev/gameplat/common/client/doudizhu/SeatRing.java) 逆时针运行，本人在下。暂停时归位人数替代分值。余两张加浅金内框，一张加橙红内框。查不到玩家时显示木框和椅号，头像悬停内容见[公开分值](interaction.md#8-e5-叫抢加倍与分值)。
- 叫抢时撤房主皇冠。定地主后左上用 12 单位皇冠标地主、麦穗标农民，缺图取身份译名首字。秘密加倍锁定后右上画 10 单位 `common/ready.png` 或勾号。
- [DoudizhuRenderer](../../../src/main/java/dev/gameplat/common/client/doudizhu/DoudizhuRenderer.java) 只在叫抢、定地主、过牌、加倍揭晓时显示文字，保留候选皇冠、原版名牌和对手牌背，取消姓名、张数与倍率常驻条。

### 8-R 桌心与手牌

[MatchHud](../../../src/main/java/dev/gameplat/common/client/doudizhu/MatchHud.java) 与 [MatchLayout](../../../src/main/java/dev/gameplat/common/client/doudizhu/MatchLayout.java) 复用整牌和缺图文字。计时按服务端余时和包内毫秒偏移更新，自动「不要」沿用主按钮和金色条。

| 位置 | 尺寸与调整 |
| --- | --- |
| 手牌 | 展开 32×48～48×72，悬停抬 3、选中抬 8、拖动覆半透明青色。等待缩到 24×36～32×48，预选抬 3。两种状态完整显示牌高，选中金条画在牌下。320×240 时 20 张各露至少 14 单位 |
| 操作区 | 手牌底部为读条留 8。按钮底边距选中牌顶 8，叠加悬停后余 5（按布局矩形计算），拆炸橙色提醒放按钮上方。撤掉目标小牌和牌型文字 |
| 顶部公开牌 | 在圆环和齿轮之间尽量居中，只读，等待时大小不变，打开管理菜单时隐藏。先压间距再分两排，双排 32×48，过窄用 26×39，第二排向下错开 24，横距至少 12 |
| 桌心 | 仅最后有效一手，单张约 0.247×0.370 格。朝实际椅位，路人按相机所在桌边读。[牌组动画](../../../src/main/java/dev/gameplat/common/client/doudizhu/animation/TableAnimation.java) 从出牌席滑入 200 毫秒，单排 20 张各露约 22 列。两家过牌或王炸后新领出时旧牌收拢 280 毫秒，不锁输入 |

### 8-R 临时收起与管理入口

[公共齿轮](../../../src/main/resources/assets/pekora_game_plat/textures/gui/common/gear.png) 绘成 12×12，右上按钮 20×20，缺图改为 68×20 文字按钮。绘制与命中共用边界。恢复提示与快捷栏避让见[共用读条](../../common/assets.md#两款游戏的个人读条)，操作见[临时收起](../../common/gameplay.md#对局中临时收起)。

## 8-F.4 动画与特效

[PokerMotion](../../../src/main/java/dev/gameplat/common/client/doudizhu/PokerMotion.java) 比对公开快照，暂停、重连、同事件计时更新不重播。[TableAnimation 和 HarvestEffects](../../../src/main/java/dev/gameplat/common/client/doudizhu/animation) 按桌面坐标绘制，MatchHud 和 SeatRing 处理手牌与倍数。均为原创程序图形，不需外部模型或粒子图。按[过渡表](rules.md#出牌与过渡)播放，装饰不占决策时间。无强制运镜、震屏或全屏闪光，低粒子保留静态牌与结果。

- 交错洗牌，四批发向三席。叫抢短显木牌，抢地主时皇冠移动、倍数跳动。过牌显示「不要」气泡，加倍揭晓后数字回弹。
- [亮底](feedback.md#第二组-时限与亮底)静音。顶部从空白切换到静态三张，阶段提示留在操作区。三张分别从第 0、300、600 毫秒起翻转 450 毫秒，停留至第 2100 毫秒，再向地主椅位收拢。第 2700 毫秒同时插入已排序手牌，高亮至第 3000 毫秒。
- 顺子出麦浪，连对亮成对金点，飞机用折纸，四带二轻抬主体四张。炸弹闪引线、散烟团和碎纸，王炸双王跃落配红黑纸屑和金星。特效跟随桌心，不影响世界。
- 末手与春天共用 2 秒。春天从桌缘长出麦穗和花，反春天从农民向地主铺开。

## 8-F.5 音效

第六组直接复用七种[四色牌音效](../color_cards/assets/feedback.md#田园音效设计)，另有四段专属桌面声。无语音、选牌声、背景音乐或长循环。

| 原版音量分类 | 事件及基础音量 | 时机 |
| --- | --- | --- |
| 方块 | `color_cards.draw` 0.55、`color_cards.place` 0.50 | 发牌四批，每批三席共一声。普通组合落桌只响一次 |
| 方块 | `doudizhu.airplane` 0.55、`doudizhu.bomb` 0.58、`doudizhu.rocket` 0.58 | 飞机掠过、炸弹低爆、王炸脆响分别替代普通落桌声，飞机带牌也适用 |
| 方块 | `doudizhu.spring` 0.52 | 春天和反春天共用麦浪花开声，末手爆破仍在对应动画的爆点响起 |
| 玩家 | `color_cards.turn` 0.48、`color_cards.warning` 0.48 | 本人获得决策权、倒计时从 5 秒以上进入最后 5 秒。换席和重新订阅先建立基线 |
| 玩家 | `color_cards.announce` 0.45、`color_cards.win` 0.57、`color_cards.end` 0.50 | 参与者听见有人剩一张牌。结算时胜方听胜利声，负方听普通结束声 |

[桌面声音](../../../src/main/java/dev/gameplat/common/client/doudizhu/audio/PokerAudio.java) 与[触发时机](../../../src/main/java/dev/gameplat/common/client/doudizhu/audio/PokerSounds.java)跟随公开动画和本人连续视图。按[音效替换与制作](../../common/assets.md#田园素材制作与管理)覆盖 `assets/pekora_game_plat/sounds/doudizhu/<名称>.ogg`（如 `airplane.ogg`），共用声在 `sounds/color_cards/`。四个专属事件未设预加载，字幕用 `lang/zh_cn.json`、`lang/en_us.json` 的 `subtitles.pekora_game_plat.doudizhu.<名称>`。

[四段 OGG](../../../src/main/resources/assets/pekora_game_plat/sounds/doudizhu) 各约 0.46～0.88 秒。[麦田音效脚本](../../../scripts/assets/sounds/doudizhu.py)调用[田园合成器](../../../scripts/assets/sounds/orchard.py)按音名固定种子生成，无外部录音。纸翼用纸张拍击和扫频噪声，爆破用短脉冲与分层噪声，麦浪用摩擦声和细小弹响。

按公共说明配置后，在根目录核对本游戏及全部声音。去掉首行 `--check` 仅重写斗地主声音及对应事件。

```sh
PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --game doudizhu --check
PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check
```

## 制作时核对

小窗口和不同 GUI 缩放下查 20 张手牌。相邻、对坐查长组合，局外查中性面。末手叠加特效另测低粒子。其余按[公共清单](../../common/assets.md#替换验收清单)核对。
