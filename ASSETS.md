# Pekora Game Plat 美术资源与替换指南

[四色牌三种操作状态](docs/games/color_cards.md#操作与界面)用于确认布局，SVG 源图与 PNG 预览只存放在文档目录，不作为游戏贴图。

需要换桌布时看[桌面换肤示例](#桌面换肤示例)，制作准备界面时看[房间面板](#房间面板)。本文件维护资源位置、制作规格和验收方法。开发完成度与实测结果见[进度表](PROGRESS.md)。

阶段 1～4 用原版材质、简易模型和程序绘制验证玩法。阶段 4 做最小换肤测试，阶段 5 让世界桌面与个人界面共用外观映射，阶段 6 按[田园像素风](DISCUSSIONS.md#阶段-6--田园像素风美术)制作四色牌美术。桌布采用奶油白亚麻布和红色缝线，沿用第一组 Windows 试玩通过的外观。具体安排见[开发计划](DEVELOPMENT_PLAN.md)。

## 田园桌椅设计

[6-B 已确认](DISCUSSIONS.md#阶段-6--田园像素风美术)。小切角方桌配通用镂空靠背椅，暖色浅桦木，红白格坐垫。四根方腿分别支撑桌面，木质角扣固定奶油白亚麻桌布，红色双排缝线内侧点缀四枚小苹果。中央保持留白。每格 32×32 像素指纹理密度，整张贴图按实际 UV 排布定尺寸。

桌椅按 Windows 首轮反馈定稿。三视图仅供造型参考，比例以游戏坐标为准。保留 3×3 占地、15/16 格牌面基准、10/16 格乘坐锚点与四向椅位。替换时核对碰撞、边缘行走、旧世界摆位及坐姿，检查角扣和刺绣与牌堆的间距。原型对照和复验步骤见[样稿对照](docs/assets/color_cards/PLAYTEST.md)。

## 资源清单

游戏资源根目录为 [src/main/resources/assets/pekora_game_plat/](src/main/resources/assets/pekora_game_plat/)。下表的模型和材质可分别替换。保留命名空间、方块 ID 和物品 ID，避免影响旧世界。

| 对象 | 项目文件 | 更换时注意 |
| --- | --- | --- |
| 四色牌桌 | [方块模型](src/main/resources/assets/pekora_game_plat/models/block/color_cards_table.json) · [四向状态](src/main/resources/assets/pekora_game_plat/blockstates/color_cards_table.json) · [物品模型](src/main/resources/assets/pekora_game_plat/models/item/color_cards_table.json) | 小切角方桌。桌心绘制整张桌，木架和顶面分别换材质，正面绣绿叶。保留模型中的 `display`，复查手持和物品栏缩放 |
| 桌游椅 | [方块模型](src/main/resources/assets/pekora_game_plat/models/block/game_chair.json) · [四向状态](src/main/resources/assets/pekora_game_plat/blockstates/game_chair.json) · [物品模型](src/main/resources/assets/pekora_game_plat/models/item/game_chair.json) | [通用椅源工程](artwork/common/furniture/game_chair.bbmodel)。镂空靠背和椅腿共用桌架木纹，红白格坐垫用 `game_chair_cushion.png`（32×32）。独立摆放和配桌使用同一模型 |
| 桌面外围八格 | [占位模型](src/main/resources/assets/pekora_game_plat/models/block/table_space.json) · [状态](src/main/resources/assets/pekora_game_plat/blockstates/table_space.json) | 保持不可见，模型只指定粒子材质。换木材时检查边缘破坏粒子，避免重复绘制桌面 |
| 名称与提示 | [简体中文](src/main/resources/assets/pekora_game_plat/lang/zh_cn.json) · [英语](src/main/resources/assets/pekora_game_plat/lang/en_us.json) | 两份语言文件保持键名和占位参数一致。按钮文字单独翻译，避免烘焙进贴图 |

### 模型坐标与碰撞

每格 16 个模型单位。两种模型都以北为默认朝向，东、南、西分别绕 Y 轴旋转 90°、180°、270°。物品模型继承方块模型。修改外观后，同步观察物品栏、手持和世界内效果。

| 参数 | 四色牌桌 | 桌游椅 |
| --- | --- | --- |
| 参考位置 | 桌心方块底面中心 `(8, 0, 8)` | 椅子方块底面中心 `(8, 0, 8)` |
| 轮廓 | 占地 3×3 格，放置预留 3×3×2 格。五段桌面沿 X、Z 最大范围均为 −14～30，边长 44 单位，约 2.75 格 | 一格，椅面 X、Z 均为 1～15，默认靠背在南侧 |
| 高度 | 桌面 Y=13～15，角扣顶部 Y=15.75。放置牌堆以 15/16 格为参考 | 椅面 Y=8～10，靠背顶 Y=16。乘坐锚点在椅面中心，高 10/16 格 |
| 交互 | 四边正中距桌心两格为候选椅位，保留正面辨识标记 | 朝向代表落座后的视线方向，靠背在反面 |

资源包不会改变服务端碰撞、乘坐和座位归属。修改几何尺寸前，核对 [CardTableShape](src/main/java/dev/gameplat/common/world/table/CardTableShape.java)、[ChairShape](src/main/java/dev/gameplat/common/world/seat/ChairShape.java)、[TableSeats](src/main/java/dev/gameplat/common/world/table/TableSeats.java) 和 [SeatEntity](src/main/java/dev/gameplat/common/world/seat/SeatEntity.java)。隐形座位实体无需额外制作模型。

### 四色牌桌面坐标

[TabletopLayout](src/main/java/dev/gameplat/common/client/colorcards/tabletop/layout/TabletopLayout.java) 以桌心方块为局部原点。牌底高度为 15/16 + 1/512 格。立放手牌 0.28 × 0.40 格。以桌子正面为准，摸牌堆向左、向远端各偏移 9/16 格，斜放 20°，尺寸 0.245 × 0.35 格。弃牌堆居中，尺寸 0.35 × 0.50 格。两堆分别按 0.875、1.25 倍缩放牌面、边框和双向标识，厚度不变。世界模型比例为 7:10，与手牌共用 72×104 像素贴图及缺图回退。立放牌的布局锚点距桌心 15/16 格，按实际椅位顺时针编号。替换模型时保留桌面高度和可用范围，改轮廓后运行 `TabletopLayoutTest` 并实机复查边缘。

### 世界薄牌原型

- [TableRendererRegistration](src/main/java/dev/gameplat/forge/client/TableRendererRegistration.java) 仅客户端注册。[TabletopRenderer](src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/TabletopRenderer.java) 统一调度绘制。[PileRenderer](src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/PileRenderer.java) 在摸牌位置画牌背，在弃牌位置画公开顶牌。[HandBackRenderer](src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/HandBackRenderer.java) 负责对手的扇形手牌、隐藏面和报单金光。由 [PileProfile](src/main/java/dev/gameplat/common/client/colorcards/tabletop/layout/PileProfile.java) 按实际张数（含顶牌）控制厚度。空堆隐藏，前四张每张 0.012 格，后续每张增加 0.00125 格，限高 0.20 格。只绘制顶面、底面及最多十层交替着色的侧壁，无逐张内部几何。
- [ThinCardModel](src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/ThinCardModel.java) 由项目代码生成六面薄牌，厚 0.012 格。程序牌面与边框共边，字形略抬高，正反两个阅读方向各显示一次标识，6 和 9 带底线。颜色与语言键复用个人界面。底材运行时引用原版 `minecraft:textures/block/white_concrete.png`，不分发原版图片，无新增第三方素材。
- 复用下方 `CardTextures` 的牌面和牌背路径。自定义图覆盖整个上表面，使用 72×104 不透明图并自带双向角标。移除覆盖图后按 F3 + T 回到内置贴图或程序绘制。模型几何或厚度调整需要重新编译。
- 世界顶牌按服务端展示色查图。万能变色、万能摸四、防御护盾可选配 `assets/pekora_game_plat/textures/gui/color_cards/cards/<color>/<face>.png`，其中颜色为 `red`、`yellow`、`blue`、`green`，牌型为 `wild`、`wild_draw_four`、`shield`。例如蓝色摸四使用 `blue/wild_draw_four.png`。12 张变体均已内置。外部资源包可只覆盖其中部分，内外都缺图时直接按指定色绘制原符号，避免无色整图挡住底色。手牌和无色状态仍用 `none/` 下的图，汽水图案使用 `none/lightning.png`。
- [CardMotion](src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/CardMotion.java) 复用静态薄牌的中心与朝向，沿弧线额外抬高最多 0.23 格。出牌在进度 20%～80% 绕长轴翻面，摸牌从格纹朝上过渡至水印朝向持牌者。平面按两端尺寸过渡，厚度固定。轨迹由项目代码计算，无新增素材。替换几何、弧高或尺寸后复跑 `CardMotionTest`，检查牌角是否仍在桌心方块底部以上 1.75 格的渲染范围内。

### 飞牌与静态桌面

[TabletopScene](src/main/java/dev/gameplat/common/client/colorcards/tabletop/scene/TabletopScene.java) 为飞牌预留扇面位置，静态牌堆只画尚未起飞或已落地的牌。`PileRenderer` 调用 `ThinCardModel.drawFlying` 绘制公开出牌，沿用单牌 0.012 格厚度、7:10 世界模型比例及现有牌背。正反贴图可独立替换，缺失时分别回退到程序牌面或深色金边牌背。摸牌使用 `drawHidden`，沿用下方的格纹与水印。无新增外部素材。替换后用 F3 + T 重载，修改几何后复跑 `TabletopSceneTest`、`TabletopRendererTest`、`HandBackModelTest` 和 `CardMotionTest`。

[OpeningDeal](src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/OpeningDeal.java) 按先手和顺时针席位轮流发牌，每 50 毫秒起飞一张，飞行 250 毫秒，最后由 `CardMotion.opening` 在 300 毫秒内从摸牌堆翻至中央。发牌沿用格纹与水印，起始牌沿用公开顶牌与牌背的贴图、尺寸及程序回退。无新增素材。调整动线或牌面尺寸后运行 `OpeningDealTest` 和 `CardMotionTest`。

[CardMotion](src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/CardMotion.java) 按桌心局部坐标沿抛物弧线（弧高 0.23 格）驱动发牌、单张摸牌、出牌翻面、清空牌背收拢与 400 毫秒洗牌成叠 180° 翻回角落，均复现 `ThinCardModel` 牌背与牌面几何，所有顶点保持在 `TableBlockEntity.tabletopBounds`（1.75 格上界）内，无新增外部素材。修改弧高或翻面曲线需重新编译并运行 `CardMotionTest` / `RecycleAnimationTest`。

替换桌面提示文字时，普通提示和惩罚提示共用 [NoticeRenderer.drawLabel](src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/NoticeRenderer.java)。护盾与换色圆环共用 [EffectGeometry](src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/EffectGeometry.java) 的扇区绘制。手牌动画的公共时间计算在 [HandTiming](src/main/java/dev/gameplat/common/client/colorcards/hand/HandTiming.java)。这些入口沿用程序绘制和原有资源，无新增素材。

[DrawAnimation](src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/DrawAnimation.java) 复用格纹、水印与扇面槽位。每张飞行 250 毫秒，同段牌依次起飞。`NoticeRenderer.drawNotice` 在席位锚点向内 0.12 格、向上 0.55 格处绘制朝向观察者的金色 `+N`，使用游戏字体与阴影，缩放 0.022 格/像素。提示由项目代码绘制，无外部素材。牌背沿用下方资源与回退方式。调整数字位置、颜色或节奏需重新编译，运行 `DrawAnimationTest` 并实机检查四向遮挡。

[PlaybackTiming](src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/PlaybackTiming.java) 统一计算动画分组和原始时长。含接受惩罚的批次在 3 秒队列剩余时间内最多加速至两倍，仍超限时直接显示最终桌面。替换动画时按原始时长采样，避免重复加速。沿用项目自绘效果，无新增外部素材。

组合出牌在 [TabletopPlayback](src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/TabletopPlayback.java) 按每张 80 毫秒错峰起落（五张 620 毫秒完成），并由 `NoticeRenderer.drawComboNotice` 在中央弃牌堆上方 0.52 格处绘制朝向观察者的金色组合提示（缩放 0.020 格/像素，持续 1500 毫秒、尾段 300 毫秒淡出，下一独立动作开始立即打断），文本走 `gui.pekora_game_plat.color_cards.combo_{same_number,straight}`，无新增外部素材。调整位置或时长需重新编译，运行 `ComboAnimationTest` 并在 5.2.21 实机复查遮挡。

[ClearAnimation](src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/ClearAnimation.java) 与 `CardMotion.clearBack` 让附带数字牌全程以格纹和水印收拢，清空牌最后翻面盖顶。组合减牌数、双人反转奖励和世界报单仍由 [NoticeRenderer](src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/NoticeRenderer.java) 使用本地化文字绘制。特效与替换入口见[田园动画与特效](#田园动画与特效)。

### 席位扇形牌背

立放手牌朝桌心保留红白格纹苹果牌背，朝持牌者统一显示奶油白底、浅米边框和浅色苹果水印。本人不画自己的世界手牌。两侧都不读取隐藏牌的内容。

2026-12-24 · v15 候选已核对 74 张牌图、扇面四向、飞牌端点和缺图回退。请在[统一试玩](docs/compatibility/stage7.md#实服反馈候选与统一试玩)时从桌心和持牌者身后看同一手牌，检查静止、摸牌和同色清空三个时刻。定制 Photon 的透明排序与遮挡仍待整合包复验。

- [HandFan](src/main/java/dev/gameplat/common/client/colorcards/tabletop/layout/HandFan.java) 按实际椅位、公开张数定位。按本桌当前操作者 UUID 隐藏本人一排，不依赖面板开合。暂离或暂停保留绑定，让座后的空席对所有人显示牌背。每席预留 1.5 × 0.25 格，牌顶向桌心倾斜 7°，两侧最多展开 12°。前 7 张横向间隔 0.16 格，之后压缩间隔，超过 12 张保持 12 张的布局。相邻牌沿深度错开 0.016 格，改牌厚或尺寸时复跑 `HandFanTest` 和 `TabletopLayoutTest`。
- `ThinCardModel.drawHidden` 使用 `assets/pekora_game_plat/textures/gui/color_cards/` 下的 `card_back.png` 与 [card_hidden.png](src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/card_hidden.png)，均为 72×104 不透明 PNG。资源包可分别覆盖，移除覆盖包后按 F3 + T 恢复。内置图也缺失时，格纹侧回退深色金边，水印侧回退奶油白。两张图均为项目原创像素模板生成，沿用项目授权，无第三方素材。
- `SpectatorNotice` 在屏幕上方居中绘制本地化胜者或平局提示，沿用游戏字体、程序淡出与语言包，无独立贴图。

## 桌面换肤示例

[方桌源工程](artwork/color_cards/furniture/color_cards_table.bbmodel)内嵌贴图。游戏读取 [textures/block](src/main/resources/assets/pekora_game_plat/textures/block) 下的 PNG。桌椅木架共用 `orchard_birch.png`（32×32），破坏粒子均指向 `#wood`。方桌自带物品栏、手持与掉落变换，椅子继承 `minecraft:block/block` 默认变换。顶面单独使用 `color_cards_tablecloth.png`（128×128）。

1. 创建独立资源包，根目录放入下列 `pack.mcmeta`。格式号对应本项目的 Minecraft 1.20.1，原始构建模板见 [pack.mcmeta](src/main/resources/pack.mcmeta)。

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
4. 在游戏里启用资源包，检查已放置的桌子。修改资源后按 **F3 + T** 重载，Mac 可能需要 **fn + F3 + T**。关闭资源包后检查原外观能否恢复。Java 代码和碰撞逻辑的修改仍需重新编译。

## 田园音效设计

6-F 试听版 v1 在本机 `.local/6f-preview-v1/`。运行目录内的 `python3 orchard.py` 可重新合成纸牌、功能牌、汽水与护盾、界面与提醒、报单与结算五组样音，输出 44.1 kHz、16 位单声道 WAV 和单项压缩包。试听顺序见 `试听顺序.txt`，另用系统工具转出 `orchard-all.m4a`。39 段均为项目原创程序合成，含变体与连播示例，未引用外部或原版录音。脚本和试听文件仅保留于本机，不随模组打包。

**6-F 定稿**　正式版只保留以下 10 种提示，声音变体可共用同一触发条件。39 段试听只作制作参考。正式的 [10 段 OGG](src/main/resources/assets/pekora_game_plat/sounds/color_cards) 由 [orchard.py](scripts/assets/sounds/orchard.py) 按音名固定种子合成。采用 v1 的纸张、木琴、钟声和气泡音色，喷发只保留开盖和水花，格挡共用木盾声，通用结束使用中性和弦。无第三方录音或额外游戏依赖。

| 保留音效 | 何时播放 |
| --- | --- |
| 摸牌、落桌 | 每次操作最多一声。组合出牌和批量罚摸都按一次处理，开局发牌不逐张响 |
| 汽水喷发、护盾格挡 | 只在结果发生时播放。挡住汽水只响格挡，传递、增压、安全和普通功能牌靠动画区分 |
| 轮到自己、需要反制、最后 5 秒 | 仅本人听。反制替代普通回合提醒。只在倒计时从 5 秒以上进入最后 5 秒时提醒一次，短响应窗口不重复响 |
| 报单、胜利、通用结束 | 首次进入报单状态时响一次。胜者听胜利，其余参与者和主动旁观者听通用结束。取消额外公共庆祝 |

摸牌、落桌、喷发与格挡跟随方块音量，约 8 格衰减。报单和结算只面向参与者及主动旁观者。结算与普通落牌同时发生时优先结算。选牌、取消、面板开关等操作不另加模组音效。无背景音乐、配音或长循环。正式资源支持资源包逐项替换，移除覆盖后用 F3 + T 恢复。

[声音清单](src/main/resources/assets/pekora_game_plat/sounds.json) 与 [CardCue](src/main/java/dev/gameplat/common/client/colorcards/audio/CardCue.java) 对应。下表列出事件 `pekora_game_plat:color_cards.<名称>` 的后缀及基础音量。按原路径覆盖 `assets/pekora_game_plat/sounds/color_cards/<名称>.ogg` 即可换声。若改用另一文件名，给相应事件设置 `"replace": true`，桌面声保留 `"attenuation_distance": 8`。缺失的单项不播放，保留可见提示。

| 原版分类 | 资源后缀与基础音量 | 播放规则 |
| --- | --- | --- |
| 方块 | `draw` 0.55、`place` 0.50、`soda` 0.61、`shield` 0.61 | 桌心单声道，8 格线性衰减。同桌新声替换旧声，近处至多两桌。两桌同时播放时新声乘 0.72，与本机提示同刻再乘 0.72 |
| 玩家 | `turn` 0.48、`respond` 0.54、`warning` 0.48 | 仅本机当前决策者，切到背包也能听见。反制替代回合提醒，选色与反转追加出牌不另响开场音 |
| 玩家 | `announce` 0.45、`win` 0.57、`end` 0.50 | 参与者及主动旁观者本地播放。报单与本人决策同刻时，报单音量乘 0.62。结算优先 |

所有声音跟随 MC 主音量和相应分类，不加独立设置。静音期间消费事件，恢复音量后不补播。音效不决定规则和计时。

**重新制作**　运行游戏和 Gradle 构建只需仓库内的 OGG。制作时使用 Python 3 和 [导出脚本](scripts/assets/sounds/export.py)。验证环境为 Python 3.13.5、soundfile 0.13.1 自带的 libsndfile 1.2.2。以下命令在项目根目录运行，依赖只装入本机临时目录。

```sh
python3 -m pip install --target .local/phase65/audio-tools --no-deps --only-binary=:all: soundfile==0.13.1 cffi==2.0.0 pycparser==2.23
PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check
```

去掉 `--check` 后重新导出 44.1 kHz 单声道 OGG Vorbis 及清单。校验模式只读，核对可复现字节、资源键、单声道、采样率、长度、首尾和峰值。编解码器版本不同可能产生不同字节。

## 田园动画与特效

[6-E 设计](GAME_DESIGN.md#四色牌特殊效果)已接入。所有新增动作与几何均为本项目原创，沿用原版白色混凝土材质、MC 字体及内置的牌背、显色变体和四叶草。没有外部图片或新增必装依赖。资源包可分别覆盖[卡面与牌背](#田园四色牌制作规格)及[界面图标](#界面贴图与回退)，关闭覆盖后按 F3 + T 恢复。修改下列 Java 轨迹、尺寸或配色需重新构建。撤销单项效果时保留静态牌面、提示和点击处理。

| 场景 | 绘制与调整入口 |
| --- | --- |
| 触桌与高光 | [CardMotion](src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/CardMotion.java) 在原飞行进度 80% 时落桌，再弹起 0.028 格。[PileRenderer](src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/PileRenderer.java) 调整接触阴影和预告牌背。个人高光由 HandArrival 和 [HandFace](src/main/java/dev/gameplat/common/client/colorcards/screen/HandFace.java) 在 600 毫秒内沿边扫过 |
| 功能牌 | [桌面特效目录](src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects) 内 DirectionEffects 控制 500 毫秒反转和 600 毫秒跳过，OrchardDecor 提供双色叶片，ColorEffects 负责清空风带和 400 毫秒扩色。ThinCardModel 按原 UV 从中心揭开指定色贴图，缺图时仍有程序色块及符号。CloverMotion 仅控制个人选色盘，沿用固定扇区 |
| 汽水 | [SodaBottle](src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/SodaBottle.java) 组合透明玻璃、琥珀色饮料、四面苹果标签和格纹盖。沿用 `LIGHTNING`、原卡图路径与存档。LightningStyle 按 2～8 级控制气泡、泡沫和瓶盖。LightningEffects 使用服务端判定，标签显示目标色，盖子在判定后半程显示本次结果色，随后按命中与否喷发或继续持有 |
| 普通惩罚与护盾 | [PenaltyRenderer](src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/PenaltyRenderer.java) 将普通惩罚放在席前左侧，汽水瓶在右侧。PenaltyStyle 分档控制数字、轻弹、汗滴、轻抖和感叹号。ShieldEffects 保留银白清色环与蓝白盾弧。挡汽水不移除普通惩罚 |
| 报单与终局 | RingBadge 在头像旁短暂弹出感叹号。RoundEffects 保留最后一张牌背的金边，约 1 秒内播放胜者落冠、树叶、纸屑和花朵。平局只收束银白环。[ClientTabletops](src/main/java/dev/gameplat/common/client/ClientTabletops.java) 只给镜头 6 格内最近两张播放中的桌子保留完整装饰。无世界实体或光源 |
| 界面 | [UiMotion](src/main/java/dev/gameplat/common/client/ui/UiMotion.java) 共用 160 毫秒过渡。房间侧栏滑动最多 12 个 GUI 单位，榜单淡入，ManagePanel 向下展开，[SettlementPanel](src/main/java/dev/gameplat/common/client/colorcards/screen/SettlementPanel.java) 在终局进度 72% 时从 95% 放大。无播放帧时预留 80 毫秒接收桌面更新，积压时最多等 1.2 秒，返回按钮和 Esc 立即生效。按压只改变按钮绘制，选牌和取消沿用 HandReorder 的 180 毫秒插值 |

修改后复跑桌面播放、手牌和输入测试，并以双端抓帧核对实际遮挡。保持桌心上界 1.75 格，特效不改变光照、玩家视角或服务端时钟。

## 田园界面规格

[6-D 已确认](DISCUSSIONS.md#阶段-6--田园像素风美术)。第三组已接入以下样式。沿用 MC 字体、本地化、阶段 5 的操作与焦点逻辑。图片不烘焙文字，背景和边框适配现有点击区域。共用样式按实际复用情况提取，允许资源包替换，缺图时回退程序绘制。

| 场景 | 视觉要求 |
| --- | --- |
| 房间 | 右侧半透明奶油白亚麻布底板，浅木边框、少量红缝线。皇冠、绿勾和灰点分别表示房主、已准备和未准备。保留头像、名称、人数和空位信息 |
| 手牌与说明 | 半透明深棕底板、浅木细边，宽度随内容变化，等待时随手牌缩至约 80%。悬停说明用米白正文和蜂蜜黄标题 |
| 圆环与计时 | 透明背景，半透明深棕轨道、奶油白箭头、木质头像框和浅底深字余牌数。青白行动外框、金色报单内框与数字可共存。汽水的小瓶图标、灰色离线头像、中央暂停符号及归位人数沿用原有条件。本人计时条用蜂蜜黄，最后 5 秒转橙红，不常闪、不显示秒数 |
| 操作按钮 | 像素切角与轻微立体感。出牌、准备、开局与普通确认用蜂蜜黄，摸牌、重选、取消和返回用深棕，清空与让座用苹果红。默认有边框，悬停提亮，按下微沉，禁用降低饱和度与亮度并用灰棕色 |
| 特殊决策 | 反弹、转移、叠加、抵消分别配反转、跳过、加牌和盾牌图标。接受保留惩罚数。四色四叶草选色盘中心留空，左上红菱、右上黄三角、左下蓝圆、右下绿方，保留原扇区与分隔线 |
| 管理 | 仅在有权限且显示指针时显示齿轮。紧凑浅色下拉菜单，危险项红字，二次确认沿用浅色弹窗。提前恢复仍单击生效 |
| 结算和胜场榜 | 浅色成绩单，红缝线或浅木边框。胜者皇冠，本人行浅青高亮。结算只保留头像、昵称、结果和余牌数。榜单前三用金银铜奖牌，不改排名与统计方式 |

### 界面贴图与回退

[界面源文件](scripts/assets/ui)由项目原创，不依赖第三方图片、字体或图标包。在 `scripts/assets/` 执行 `python3 -B -m ui.theme` 生成素材，追加 `--check` 可只读复核。使用本地资源包覆盖 [textures/gui/common/](src/main/resources/assets/pekora_game_plat/textures/gui/common) 中的同名透明 PNG，保留命名空间、相对路径、比例和透明区域。F3 + T 重载后 [UiTexture](src/main/java/dev/gameplat/common/client/ui/UiTexture.java) 清除界面和卡牌的查找缓存。关闭资源包后恢复内置素材。

| 文件名（省略 .png） | 规格 | 用途与缺图行为 |
| --- | --- | --- |
| `linen`、`cocoa` | 11×11 | 浅色房间、菜单、成绩单和深色手牌、说明。[UiFrame](src/main/java/dev/gameplat/common/client/ui/UiFrame.java) 固定四侧各 5 单位，拉伸中间 1 单位。缺图或区域太小则画底色和轮廓 |
| `honey`、`wood`、`apple`、`disabled` | 11×11 | [UiButton](src/main/java/dev/gameplat/common/client/ui/UiButton.java) 分别用于主要、次要、危险和禁用。保留悬停提亮、按下沉一格与文字，缺图沿用面板回退 |
| `turn_track`、`soda` | 92×92、9×9 | 环形轨道、瓶形标记。缺图分别显示点线及程序瓶形，方向箭头、状态、数字、倒计时和行动框单独绘制 |
| `leaf_red`、`leaf_yellow`、`leaf_blue`、`leaf_green` | 各 36×36 | 每张对应一个扇区，保留中央空心，缺图用对应色扇形。辅助形状与点击独立于贴图 |
| `reverse`、`skip`、`stack`、`shield` | 各 11×11 | 反弹、转移、叠加、抵消，缺图或文字过长时优先保留操作文字 |
| `crown`、`ready`、`waiting`、`gear` | 各 11×11 | 房主、已准备、未准备及管理。缺图退回状态文字、程序皇冠或齿轮 |
| `gold`、`silver`、`bronze` | 各 11×11 | 前三名奖牌，独立保留名次数字 |

## 房间面板

![方案 B，玩家坐在桌边，右侧半透明面板展示三个玩家、一个空位和准备按钮](docs/assets/room-panel-concept.png)

上图为项目讨论中生成的布局参考图。以[玩法设计](GAME_DESIGN.md#入座与准备界面)的尺寸与操作约定为准。示意图保留在文档目录，不作为游戏背景或正式贴图。

- 面板靠右，目标宽度为屏幕的 20%～25%，半透明背景，不模糊世界。亚麻底板配原版字体，优先保证不同 GUI 缩放下文字清晰。
- 顶部展示玩法、规则和人数。中部使用玩家皮肤头像、名称、房主及准备状态，空位单独表示。使用皇冠、绿勾、灰点区分状态，空间足够时并列文字，缺图优先显示文字。
- 底部按身份展示准备、取消准备、开始游戏或等待提示。空间足够时下方显示 Esc 收起提示。旁观者只读。面板收起后，等待提示作为独立元素绘制。
- 布局层提供按钮边界与头像位置，绘制和点击使用同一区域。换皮时保留这些区域。`RoomPanelLayout.onButton` 将鼠标坐标除以面板的整数缩放倍数后判断命中。

### 房间面板替换入口

| 对象 | 位置和约束 |
| --- | --- |
| 面板布局 | [RoomPanelLayout](src/main/java/dev/gameplat/common/client/room/RoomPanelLayout.java) 按缩放后的 GUI 宽度取约 23%，窄屏至少 110 个布局单位。高分辨率时再整数倍绘制。四人布局以 320×240 GUI 单位为最小检查尺寸 |
| 面板底板与边框 | [RoomPanel](src/main/java/dev/gameplat/common/client/room/RoomPanel.java) 用亚麻底板、红缝线和细分隔线。内边距 8，标题区高 42，席位行高 21～34，底部操作区高 20。换皮时保持边框厚度，避免拉伸四角 |
| 头像与文字 | 头像为 12 或 16 单位正方形，优先使用玩家皮肤，缺失时按 UUID 回退原版头像。名称超宽时保留状态列并截短名称。游戏名用 `game.pekora_game_plat.color_cards`，其他文字用 `gui.pekora_game_plat.room.*` |
| 渲染入口 | [RoomPanelScreen](src/main/java/dev/gameplat/common/client/room/RoomPanelScreen.java) 仅在面板处于前台时读取客户端房间视图，HUD 不重复绘制。底板和按钮使用[共用贴图](#界面贴图与回退) |
| 已准备提示 | `RoomClientEvents.drawReadyHint` 调用 `RoomPanel.drawReadyHint`，左上角留 8 个 GUI 单位，深棕底米白字显示玩法、人数和已准备，文字随翻译变化 |
| 开局校验反馈 | `RoomPanel.drawAction` 在原按钮区域绘制禁用的灰棕按钮，复用原版字体和 `gui.pekora_game_plat.room.start_accepted`，无需新增贴图 |

### 四色牌胜场榜（4D.7）

- [LeaderboardPanel](src/main/java/dev/gameplat/common/client/room/LeaderboardPanel.java) 绘制房间上方入口和居中榜单，复用原版字体。中英文文本使用 `assets/pekora_game_plat/lang/{zh_cn,en_us}.json` 的 `gui.pekora_game_plat.board.*`。
- [LeaderboardLayout](src/main/java/dev/gameplat/common/client/room/LeaderboardLayout.java) 常规尺寸 274×216 GUI 单位。通常用整数倍缩放，极小窗口才按可用空间缩小。最多 10 行，每行 13 单位，浅青色标识本人。入口命中由 RoomPanelLayout.onLeaderboard 处理，返回按钮由 LeaderboardLayout.onBack 处理。
- 前三名按服务端排名显示奖牌，长名预留统计列后截短。保留文字、行高和点击区域，换肤时检查空榜、本人高亮及长名截断。

## 四色牌对局界面

[头像圆环](src/main/java/dev/gameplat/common/client/colorcards/ring)使用半透明深棕色轨道，中央透明。RingLayout 按 GUI 尺寸采用 16、20 或 24 单位方形头像。RingPortrait 和房间共用 [PlayerPortrait](src/main/java/dev/gameplat/common/client/PlayerPortrait.java)，从原版连接读取当前玩家皮肤，缺图回退原版默认皮肤，空席不取皮肤。状态使用原版字体及语言文件中的 `status_away`、`status_offline` 和 `seat_vacant`，本人三角用矩形绘制。RingBadge 右下角数字向左扩展至三位，余牌数为浅底深字，报单加金色内框和金色数字底板，汽水图标在左上角。RingTrack 以深色轨道、7 个奶油白切向箭头和两层青白描边表现方向及行动席，暂停时绘制两道短竖线。TurnRing 统一分层，RingTimer 用 2 单位宽细条或方形外圈绘制进度，使用蜂蜜黄，剩余 5 秒起转橙红，与收起界面共用阈值。更换样式只改绘制层，不打包玩家皮肤或第三方资源。

[screen 目录](src/main/java/dev/gameplat/common/client/colorcards/screen)中，MatchPanel 绘制个人操作提示和按钮，HandPanel 绘制个人手牌，HandFace 沿用 CardFaceRenderer 将悬停牌置顶放大约 15%，等待时保持亮度，选中金边、多选才在左下显示序号，程序牌面重叠时仅保留左上牌值，悬停恢复完整牌面，禁用时叠加 35% 黑色遮罩，CardInspection 悬停功能牌 800 毫秒后用原版字体按最大 156 GUI 单位换行，深色底板上用蜂蜜黄标题和米白正文显示 `title_*` 与 `inspect_*` 文案，避让操作行和上排手牌，点击收起。ManagePanel 绘制管理按钮与确认框，SettlementPanel 绘制结算。ScreenStyle 集中处理按钮样式、颜色与文本，圆环显示当前行动者的进度条，按 [TurnProgress](src/main/java/dev/gameplat/common/client/colorcards/ring/TurnProgress.java) 从服务端快照平滑倒数，剩余 5 秒进入警示色，HandPageControls 在多页时绘制两侧 12 GUI 单位宽的翻页按钮和底部页点，当前页亮白、含已选牌的页点加金边，单页隐藏。沿用项目自绘矩形、原版字体和语言文件，无新增外部素材。

[私人预告](src/main/java/dev/gameplat/common/client/colorcards/ring/RingPreview.java)沿用圆环坐标，反转在内圈画一对青色方向箭头，跳过、摸牌攻击和汽水为目标头像加半透明边框，分别附叉号、加牌数或 EffectIcons 汽水瓶。HandFace 在可追加牌左侧画 3 单位宽青条，用浅金色遮罩和边框标出同色清空附带牌。MatchPanel 普通回合使用两个 78×20 按钮，中间留 50 单位避开桌面顶牌，清空时标减牌数，收尾时出牌按钮外绘 3 层金色描边。素材均为项目自绘图元与游戏字体，无新增第三方资源。替换时保留本人可见性、原有点击区域和程序绘制回退。

[ColorWheel](src/main/java/dev/gameplat/common/client/colorcards/screen/ColorWheel.java) 由 HandArea.wheel 定位，外半径最多 36 GUI 单位，内圈留空，悬停外扩 3 单位而命中区固定。红菱形、黄三角、蓝圆形、绿方形与牌面底色对应。[DecisionOverlay](src/main/java/dev/gameplat/common/client/colorcards/screen/DecisionOverlay.java) 在按钮上方或窄屏顶部显示惩罚和奖励，反制按钮各 92×20，奖励各 78×20。[EffectIcons](src/main/java/dev/gameplat/common/client/colorcards/card/EffectIcons.java) 为圆环和操作区共用的汽水瓶、反转图形。反制图标和四叶草贴图见[界面贴图与回退](#界面贴图与回退)。接受按钮只显示本次惩罚张数。

[ActionFeedback](src/main/java/dev/gameplat/common/client/colorcards/screen/ActionFeedback.java) 和 HandPanel 绘制短提示、误点红框与等待图标。红框沿实际悬停牌边缘向内 2 GUI 单位，持续 150 毫秒。八点等待图标占 22×22，按 100 毫秒轮换亮度。CardInspection 复用悬停说明框展示不可用原因，提示文字来自中英文语言文件。均为原创程序绘制，使用游戏字体。替换时保留时间、区域和不同亮度，缺图回退到当前绘制，无外部素材。

[MatchDisplay](src/main/java/dev/gameplat/common/client/colorcards/screen/MatchDisplay.java) 在等待 HUD 上复用圆环、手牌和原有资源包回退。已移除旧的「轮到你了 · 右键桌面」提示与对应语言键。无新增外部素材。

[SettlementPanel](src/main/java/dev/gameplat/common/client/colorcards/screen/SettlementPanel.java) 使用亚麻底板、浅青本人行和 11×11 GUI 单位的皇冠。头像由 PlayerPortrait 按终局操作者绘制，12～16 GUI 单位，缺皮肤回退原版默认头像，空席画横线。文本取自两种语言的 settlement_title、outcome_*、remaining_cards 和按钮键。皇冠和房主共用贴图，保留矩形回退和 SettlementBox 的布局、命中区域。无新增外部素材。

[ColorCardsScreen](src/main/java/dev/gameplat/common/client/colorcards/screen/ColorCardsScreen.java) 的主动旁观视图复用公共圆环，环顾时不画常驻提示。查看时退出按钮使用 ColorCardsUiLayout 的底部居中区域、原版字体及 `btn_exit_spectating` 文案，主题替换沿用通用按钮的纯色回退。

[ManagePanel](src/main/java/dev/gameplat/common/client/colorcards/screen/ManagePanel.java) 在右上角距边缘 8 GUI 单位处绘制 20×20 齿轮按钮，按 ColorCardsUiLayout 的位置向下展开。主题替换保留齿轮命中区域、危险操作区分和确认文本换行。菜单和确认均用浅色底板，危险项用红字，危险确认用苹果红按钮。

[RingTrack.pause](src/main/java/dev/gameplat/common/client/colorcards/ring/RingTrack.java) 在暂停时绘制居中双竖线和归位人数，使用 26×28 GUI 单位底衬。项目自绘，替换图标时保留下半部人数空间，无主题时沿用纯色图元和原版字体。

[HandTransform](src/main/java/dev/gameplat/common/client/colorcards/hand/HandTransform.java) 在 HandPanel 内对手牌、底衬、翻页控件和离手残影统一缩放。等待时水平居中缩至 80%，上移 36 个 GUI 单位。生存状态有护甲、额外血量或氧气消耗时上移 46 个单位，均不超过窗口高度的 20%。底板本身还有约 5.6 个单位的下边距。查看或决策时用 200 毫秒展开。替换牌面保留原布局和输入逆变换，圆环及出牌按钮独立绘制。项目自绘，无外部资源，缺少主题时沿用程序牌面。

尺寸以 GUI 单位计算。替换按钮背景时保留 ColorCardsUiLayout 的点击矩形。[手牌布局](src/main/java/dev/gameplat/common/client/colorcards/hand)由 HandArea 和 CardHandLayout 提供边界。单牌 36×52，横向步进至少 18，双排间距按行首相隔 76 计算。页点中心距底部 11，计时条距底部 5。替换外观时保留实体 ID 与点击矩形，放大牌绘制在上层。手牌逐张查找贴图，缺图时继续由代码绘制。牌面资源沿用下节约定。

## 田园四色牌制作规格

[6-C 已确认](DISCUSSIONS.md#阶段-6--田园像素风美术)，第二组已按下方约定生成 72×104 px 的 PNG，显示时沿用 36×52 GUI 单位的手牌布局。像素切角、深棕细描边、奶油白边框和轻微纸纹。主符号米白，带深色投影，黄牌加深投影。色板为苹果红、蜂蜜黄、天空蓝、草地绿和无色牌的炭黑。

| 类型 | 数量 | 图案与用途 |
| --- | ---: | --- |
| 数字牌 | 40 | 每色 0～9。6 和 9 加下划线 |
| 彩色功能牌 | 16 | 反转用首尾相接的弧形双箭头，跳过用禁止符号，摸二用 +2，同色清空用三张叠牌配向右箭头 |
| 无色特殊牌 | 4 | 万能变色用四色四叶草，万能摸四用 +4，护盾保留白色盾牌，汽水用冒泡的苹果汽水瓶 |
| 桌面颜色变体 | 12 | 万能变色、万能摸四、防御护盾各做四色底图，保留原符号。仅按[公开展示色](GAME_DESIGN.md#四色牌公共信息)切换，手牌保留无色 |
| 牌背 | 1 | 红白格纹配像素苹果，所有四色牌共用 |
| 隐藏面 | 1 | 浅色苹果水印，与实际手牌无关 |

已接入[整套基础牌与牌背](src/main/resources/assets/pekora_game_plat/textures/gui/color_cards)。进入 `scripts/assets/` 运行 `python3 -B -m cards.deck`，用[原创模板与角标](scripts/assets/cards)生成 60 张基础牌、12 张显色变体、1 张牌背和 1 张隐藏面，追加 `--check` 可逐字节复核。与桌布共用[像素苹果](scripts/assets/pixel.py)，未引入第三方字体或图案。资源包按下节路径覆盖单张 PNG，禁用后恢复内置牌面。汽水沿用 `none/lightning.png`，缺图时手牌使用 `EffectIcons.drawSoda` 和本地化牌名。

共 74 张内置贴图。所有可见牌值的正面都要画左上角标及旋转 180° 的右下角标，补齐概念图遗漏的符号。手牌重叠至 18 GUI 单位步进时检查左上角可读性。牌面不写说明，沿用本地化悬停提示。

状态反馈由程序叠加。悬停上移放大并浅色描边，选中抬高并加暖金细边和微光，多选标序号。不可出时降低亮度，非法点击短暂闪红，新牌淡入高亮。沿用现有命中、等待和出牌逻辑，资源缺失时保留程序绘制回退。

## 四色牌牌面与换肤约定

四色牌布局、输入判定与外观绘制相互独立，优先读取资源包和内置贴图。没有图片的牌面继续由程序绘制。

| 对象 | 位置与约定 |
| --- | --- |
| 手牌底板 | [HandTray](src/main/java/dev/gameplat/common/client/colorcards/card/HandTray.java) 按当前页最宽行和页点确定底板宽度，深棕半透明底配浅木细边，左右留 7 个 GUI 单位。底板与手牌共用缩放，底部避开计时条。选中时由 `CardFaceRenderer` 在牌外叠加暖金边和微光。使用 `cocoa.png`，保留相同布局与程序回退 |
| 手牌布局与命中 | [CardHandLayout](src/main/java/dev/gameplat/common/client/colorcards/hand/CardHandLayout.java) 单牌布局尺寸为 **36×52** GUI 单位（宽高比 9:13），默认间距 4，颜色组间额外留 6。先收组间距，再叠至最小步进 18。HandArea 按窗口空间决定单双排，HandRow 计算行宽，HandPages 按容量分页，左右按钮翻页。选中上移 12，悬停可操作牌上移 5。[HandReorder](src/main/java/dev/gameplat/common/client/colorcards/hand/HandReorder.java) 按 `card.id()` 对槽位坐标与悬停/选中高度统一做 180 毫秒 `smoothstep` 连续插值（无新增贴图），悬停点击选中直接从当前悬停高度平滑继续上浮，原牌底边只保持悬停防抖，点击按动画中的实际槽位判断，**不受 PNG 像素尺寸影响** |
| 收牌淡入与高光 | [HandArrival](src/main/java/dev/gameplat/common/client/colorcards/hand/HandArrival.java) 配合 [OpeningDeal](src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/OpeningDeal.java) 在发牌牌背临近本人席位最后 40%（约 100 毫秒）平滑淡入个人手牌；罚摸由 [PenaltyLandings](src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/PenaltyLandings.java) 按实际飞行落点逐张入手，本人有决策或动画中断时立即展示。新摸牌按 `card.id()` 抬高 8 像素并由 [CardFaceRenderer](src/main/java/dev/gameplat/common/client/colorcards/card/CardFaceRenderer.java) 叠加金白高光共 600 毫秒（无新增外部贴图，程序卡面与自定义 PNG 均直接生效，关闭重开界面不误亮） |
| 出牌离手淡出 | [HandDeparture](src/main/java/dev/gameplat/common/client/colorcards/hand/HandDeparture.java) 仅在服务端确认手牌移除后，从上一帧显示坐标向上抬起 26 像素并在 220 毫秒内经 [CardFaceRenderer](src/main/java/dev/gameplat/common/client/colorcards/card/CardFaceRenderer.java) 淡出（仅绘制不拦截点击，无新增外部贴图）；世界 300 毫秒席位飞出翻面复用上方 `TabletopScene` 与 `CardMotion` |
| 选牌状态机 | [HandSelection](src/main/java/dev/gameplat/common/client/colorcards/hand/HandSelection.java) 保留逐张点选顺序，排序不改变序号；取消中间牌导致组合失效时保留选择、禁用出牌并提示原因，换回合或超时自动清除 |
| 牌面资源路径 | [CardTextures](src/main/java/dev/gameplat/common/client/colorcards/card/CardTextures.java) 按 `assets/pekora_game_plat/textures/gui/color_cards/cards/<color>/<face>.png` 查找正面覆盖图，`<color>` 为 `red`、`yellow`、`blue`、`green`、`none`，`<face>` 为 `0`～`9`、`reverse`、`skip`、`draw_two`、`clear_color`、`wild`、`wild_draw_four`、`shield`、`lightning`。同牌面的所有副本共享同一路径（旧局 122 张、新局 124 张均共用 60 种正面） |
| 牌背资源路径 | `assets/pekora_game_plat/textures/gui/color_cards/card_back.png` |
| 推荐规格与回退 | 推荐 PNG 尺寸为 **72×104 px**（或 36×52、144×208 等 9:13 比例）。[CardFaceRenderer](src/main/java/dev/gameplat/common/client/colorcards/card/CardFaceRenderer.java) 在原布局矩形内拉伸绘制存在覆盖图的牌，缺失某张图时按牌回退程序绘制；禁用遮罩、悬停边框与选中金色边框/序号徽章独立叠加在最上层 |
| 程序卡面文字本地化 | 程序回退绘制的特殊牌角标/中央文字与牌背标记通过语言键 `gui.pekora_game_plat.color_cards.card_{corner,center}_*` 及 `card_back_mark` 跟随游戏语言渲染（简体中文为 `反/反转`、`跳/跳过`、`清/清空`、`变/变色`、`盾/护盾`、`汽/汽水`、牌背 `牌`，数字 `0`～`9` 与 `+2`/`+4` 保持符号；英语保留对应缩写）。文字由项目代码绘制，移除资源包重载后优先使用内置 PNG，仍缺图时显示回退文字 |
| 重载刷新 | [ClientResourceRegistration](src/main/java/dev/gameplat/forge/client/ClientResourceRegistration.java) 监听资源重载（F3 + T）自动清空路径存在性缓存，切换或移除资源包无需改代码或重建对局 |

## 后续制作清单

以下为制作目标。未确定的文件名、像素尺寸和资源键在对应功能落地时填写，避免美术按假定规格批量出图。

| 对象 | 原型与正式素材 | 需要补录或验证 |
| --- | --- | --- |
| 房间与对局 UI | 已接入浅深底板、按钮、状态图标、等待提示和成绩单 | 普通、悬停、按下、禁用状态，文字安全区和长名称处理 |
| 四色牌正面 | 已内置 60 种基础牌面和 12 张桌面显色变体 | 牌面宽高比、资源键、选中偏移、缺图时按牌回退。选中与禁用反馈独立绘制 |
| 牌背、牌堆和公共桌面 | 个人手牌与世界模型共用外观映射，隐藏牌只展示牌背 | 正反面方向、厚度、堆叠间距、遮挡和远近可读性。资源包不得改变手牌可见权限 |
| 正式桌椅与装饰 | 按 6-B 定稿浅木、奶油白桌布、红白格椅面和装饰 | 四向模型、粒子、物品显示、旧存档、碰撞、坐姿和牌面高度 |
| 音效 | [10 种原创田园音效](#田园音效设计)，桌面声跟随方块音量，提醒跟随玩家音量 | 声音事件、触发时机、音量和来源。音效与动画不决定规则结果 |

## 田园素材制作与管理

6-G 已确定制作方式。以下目录按需创建，已提供桌椅、整副牌、界面贴图与音效的生成和检查脚本。以本文为素材索引，玩家只需安装模组。

| 用途 | 位置与管理方式 |
| --- | --- |
| 可编辑源文件 | 通用素材放在 `artwork/common/` 的 `furniture/`、`ui/`。四色牌放在 `artwork/color_cards/` 下，按需分为 `furniture/`、`cards/`、`ui/`、`effects/`、`sounds/`。保留可编辑工程并纳入 Git |
| 选定概念图 | `docs/assets/color_cards/` 只收录确认采用的参考图。AI 概念图用于构图与风格参考 |
| 制作与检查 | `scripts/assets/` 按用途分为 `furniture/`、`cards/`、`ui/`、`sounds/`。音效合成逻辑已从 v1 提取到 `sounds/orchard.py`，不依赖本机试听文件 |
| 临时产物 | `.local/` 存放原始大图、试听合集、临时压缩包等，不进 Git 或 JAR |
| 运行资源 | `src/main/resources/assets/pekora_game_plat/` 仅放游戏需要的导出文件，沿用稳定标识。源工程、参考图和生成脚本随项目管理，均不打进 JAR |

通过 Blockbench MCP 编辑并保存桌椅的 `.bbmodel`，导出 Java 方块模型 JSON 和像素贴图。手绘与程序绘图结合，用 Python 共用色板、边框、字形和符号模板，批量生成[牌面、反向角标及牌背](#田园四色牌制作规格)。界面布局与动画由 Java 控制，图标使用 PNG。音效引用原版声音事件或导出原创 OGG Vorbis。

各游戏沿用统一界面风格。通用椅、按钮、头像框、确认框、榜单、点击声和纸牌声按需复用。专属桌、牌面、特殊动作及对应特效和音效由各游戏维护。玩家可在本地用资源包覆盖模型、贴图、牌背、界面素材和声音。无需服务器配置或模组内主题菜单。换肤不改变点击区域、规则或存档。方向箭头、进度条、辅助符号等动态元素保留程序绘制。

在 `scripts/assets/` 依次运行 `python3 -B -m furniture.export --check`、`python3 -B -m cards.deck --check`、`python3 -B -m ui.theme --check`，只读核对源工程、模型和导出文件。牌面目录中遗留的多余 PNG 也会报错。回到根目录运行 `./scripts/gradle17 --offline :test --tests "*Orchard*"`，检查模型引用、60 张基础牌面、12 张桌面显色变体与牌背的颜色和尺寸。测试会在内存中模拟缺图、宽度和高度错误。72×104 px 是内置牌图的制作规格，不限制玩家资源包的分辨率。

发布前在源码仓库根目录检查。以下命令只用于开发验收，Windows 试玩副本无需安装素材制作工具。

1. 按[音效制作说明](#田园音效设计)配置本地音频依赖后，运行 `python3 -B scripts/assets/sounds/export.py --check` 重建并解码核对内置 OGG。
2. 运行 `./scripts/gradle17 --offline clean build --rerun-tasks`，检查根工程及引擎报告。在执行其他带临时源码的构建前，运行 `python3 -B scripts/assets/verify_jar.py`，校验正式类、资源、元数据和两种语言的参数。按当前工程约定，顶层类与源码文件同名，内部类计入所属源码。若更改源码集或打包规则，需一起调整校验。
3. 修改校验逻辑后运行 `python3 -B scripts/assets/test_verify_jar.py`，用临时工程核对缺失类、额外测试类、资源差异、语言参数和方块名称。每个 `blockstates/` 文件对应的方块都需提供中英文名称，包括 Jade 可以指向但没有独立物品的 `table_space`。对照[同机结果](docs/assets/color_cards/PLAYTEST.md#mac-帧时间对照)核对体积，超过 5 MB 时先排查重复文件、误打包和过高分辨率。

## 来源与交接

| 素材 | 来源与使用范围 |
| --- | --- |
| 田园桌椅 | 项目原创 Blockbench 几何与 Python 像素纹理，无外部素材。进入 `scripts/assets/` 运行 `python3 -B -m furniture.table` 生成木纹和桌布，`python3 -B -m furniture.chair` 生成坐垫，`python3 -B -m furniture.export` 根据工程导出方块 JSON。更新纹理时同步替换工程内嵌副本，用 `python3 -B -m furniture.export --check` 只读核对模型和内嵌原图。移除覆盖包并重载可恢复默认素材 |
| 原型桌椅 | 项目内 JSON 几何。橡木纹理由游戏内资源 ID 引用，无需把原版图片复制进 JAR |
| 面板示意图 | 项目讨论中使用图像生成工具制作，供布局沟通使用 |
| 玩家头像 | 设计采用游戏运行时的玩家皮肤。无需将玩家皮肤打包为静态素材 |

新增或替换素材时，更新对应条目，记录用途、临时或正式性质、实际文件、制作规格、替换步骤和回退行为。外部素材另记作者、来源链接、许可、署名要求与允许分发的范围。源工程、设计稿和原始大图放在运行资源目录之外。

## 替换验收清单

阶段 4～5 已在程序绘制原型上通过单张覆盖与双端不同外观测试。以下清单用于阶段 6 定稿复验，结果记录在 [PROGRESS.md](PROGRESS.md)。

- [ ] 四向摆放、桌边交互、椅面高度、坐姿与原定位一致，碰撞贴合新轮廓，旧存档可继续使用。
- [ ] 检查物品栏、手持、掉落物及破坏粒子，确认无缺失纹理或重复模型。
- [ ] 调整 GUI 缩放，检查中英文、长名称、按钮边界、悬停和实际点击位置。
- [ ] 覆盖单张贴图并移除重载，恢复原有内置贴图或程序回退。
- [ ] 两个客户端使用不同外观，出牌结果、选中区域和手牌隐私保持一致。
- [ ] 检查最终 JAR，确认未包含设计稿和源工程，记录替换前后的包体积。
