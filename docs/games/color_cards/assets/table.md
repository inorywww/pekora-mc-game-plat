# 四色牌桌面与换肤

[返回目录](../README.md)

阶段 1～4 用原版材质、简易模型和程序绘制验证玩法。阶段 4 做最小换肤测试，阶段 5 让世界桌面与个人界面共用外观映射，阶段 6 按[田园像素风](../decisions.md#阶段-6--田园像素风美术)制作四色牌美术。桌布采用奶油白亚麻布和红色缝线，沿用第一组 Windows 试玩通过的外观。具体安排见[开发计划](../../../../DEVELOPMENT_PLAN.md)。

## 四色牌桌面坐标

[TabletopLayout](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/layout/TabletopLayout.java) 以桌心方块为局部原点。牌底高度为 15/16 + 1/512 格。立放手牌 0.28 × 0.40 格。以桌子正面为准，摸牌堆向左、向远端各偏移 9/16 格，斜放 20°，尺寸 0.245 × 0.35 格。弃牌堆居中，尺寸 0.35 × 0.50 格。两堆分别按 0.875、1.25 倍缩放牌面、边框和双向标识，厚度不变。世界模型比例为 7:10，与手牌共用 72×104 像素贴图及缺图回退。立放牌的布局锚点距桌心 15/16 格，按实际椅位顺时针编号。替换模型时保留桌面高度和可用范围，改轮廓后运行 `TabletopLayoutTest` 并实机复查边缘。

## 世界薄牌原型

- [TableRendererRegistration](../../../../src/main/java/dev/gameplat/forge/client/TableRendererRegistration.java) 仅客户端注册。[TabletopRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/TabletopRenderer.java) 统一调度绘制。[PileRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/PileRenderer.java) 在摸牌位置画牌背，在弃牌位置画公开顶牌。[HandBackRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/HandBackRenderer.java) 负责对手的扇形手牌、隐藏面和报单金光。由 [PileProfile](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/layout/PileProfile.java) 按实际张数（含顶牌）控制厚度。空堆隐藏，前四张每张 0.012 格，后续每张增加 0.00125 格，限高 0.20 格。只绘制顶面、底面及最多十层交替着色的侧壁，无逐张内部几何。
- [ThinCardModel](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/ThinCardModel.java) 由项目代码生成六面薄牌，厚 0.012 格。程序牌面与边框共边，字形略抬高，正反两个阅读方向各显示一次标识，6 和 9 带底线。颜色与语言键复用个人界面。底材运行时引用原版 `minecraft:textures/block/white_concrete.png`，不分发原版图片，无新增第三方素材。
- 复用下方 `CardTextures` 的牌面和牌背路径。自定义图覆盖整个上表面，使用 72×104 不透明图并自带双向角标。移除覆盖图后按 F3 + T 回到内置贴图或程序绘制。模型几何或厚度调整需要重新编译。
- 世界顶牌按服务端展示色查图。万能变色、万能摸四、防御护盾可选配 `assets/pekora_game_plat/textures/gui/color_cards/cards/<color>/<face>.png`，其中颜色为 `red`、`yellow`、`blue`、`green`，牌型为 `wild`、`wild_draw_four`、`shield`。例如蓝色摸四使用 `blue/wild_draw_four.png`。12 张变体均已内置。外部资源包可只覆盖其中部分，内外都缺图时直接按指定色绘制原符号，避免无色整图挡住底色。手牌和无色状态仍用 `none/` 下的图，汽水图案使用 `none/lightning.png`。
- [CardMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/CardMotion.java) 复用静态薄牌的中心与朝向，沿弧线额外抬高最多 0.23 格。出牌在进度 20%～80% 绕长轴翻面，摸牌从格纹朝上过渡至水印朝向持牌者。平面按两端尺寸过渡，厚度固定。轨迹由项目代码计算，无新增素材。替换几何、弧高或尺寸后复跑 `CardMotionTest`，检查牌角是否仍在桌心方块底部以上 1.75 格的渲染范围内。

## 飞牌与静态桌面

[TabletopScene](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/scene/TabletopScene.java) 为飞牌预留扇面位置，静态牌堆只画尚未起飞或已落地的牌。`PileRenderer` 调用 `ThinCardModel.drawFlying` 绘制公开出牌，沿用单牌 0.012 格厚度、7:10 世界模型比例及现有牌背。正反贴图可独立替换，缺失时分别回退到程序牌面或深色金边牌背。摸牌使用 `drawHidden`，沿用下方的格纹与水印。无新增外部素材。替换后用 F3 + T 重载，修改几何后复跑 `TabletopSceneTest`、`TabletopRendererTest`、`HandBackModelTest` 和 `CardMotionTest`。

[OpeningDeal](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/OpeningDeal.java) 按先手和顺时针席位轮流发牌，每 50 毫秒起飞一张，飞行 250 毫秒，最后由 `CardMotion.opening` 在 300 毫秒内从摸牌堆翻至中央。发牌沿用格纹与水印，起始牌沿用公开顶牌与牌背的贴图、尺寸及程序回退。无新增素材。调整动线或牌面尺寸后运行 `OpeningDealTest` 和 `CardMotionTest`。

[CardMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/CardMotion.java) 按桌心局部坐标沿抛物弧线（弧高 0.23 格）驱动发牌、单张摸牌、出牌翻面、清空牌背收拢与 400 毫秒洗牌成叠 180° 翻回角落，均复现 `ThinCardModel` 牌背与牌面几何，所有顶点保持在 `TableBlockEntity.tabletopBounds`（1.75 格上界）内，无新增外部素材。修改弧高或翻面曲线需重新编译并运行 `CardMotionTest` / `RecycleAnimationTest`。

替换桌面提示文字时，普通提示和惩罚提示共用 [NoticeRenderer.drawLabel](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/NoticeRenderer.java)。护盾与换色圆环共用 [EffectGeometry](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/EffectGeometry.java) 的扇区绘制。手牌动画的公共时间计算在 [HandTiming](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandTiming.java)。这些入口沿用程序绘制和原有资源，无新增素材。

[DrawAnimation](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/DrawAnimation.java) 复用格纹、水印与扇面槽位。每张飞行 250 毫秒，同段牌依次起飞。`NoticeRenderer.drawNotice` 在席位锚点向内 0.12 格、向上 0.55 格处绘制朝向观察者的金色 `+N`，使用游戏字体与阴影，缩放 0.022 格/像素。提示由项目代码绘制，无外部素材。牌背沿用下方资源与回退方式。调整数字位置、颜色或节奏需重新编译，运行 `DrawAnimationTest` 并实机检查四向遮挡。

[PlaybackTiming](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/PlaybackTiming.java) 统一计算动画分组和原始时长。含接受惩罚的批次在 3 秒队列剩余时间内最多加速至两倍，仍超限时直接显示最终桌面。替换动画时按原始时长采样，避免重复加速。沿用项目自绘效果，无新增外部素材。

组合出牌在 [TabletopPlayback](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/TabletopPlayback.java) 按每张 80 毫秒错峰起落（五张 620 毫秒完成），并由 `NoticeRenderer.drawComboNotice` 在中央弃牌堆上方 0.52 格处绘制朝向观察者的金色组合提示（缩放 0.020 格/像素，持续 1500 毫秒、尾段 300 毫秒淡出，下一独立动作开始立即打断），文本走 `gui.pekora_game_plat.color_cards.combo_{same_number,straight}`，无新增外部素材。调整位置或时长需重新编译，运行 `ComboAnimationTest` 并在 5.2.21 实机复查遮挡。

[ClearAnimation](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/ClearAnimation.java) 与 `CardMotion.clearBack` 让附带数字牌全程以格纹和水印收拢，清空牌最后翻面盖顶。组合减牌数、双人反转奖励和世界报单仍由 [NoticeRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/NoticeRenderer.java) 使用本地化文字绘制。特效与替换入口见[田园动画与特效](feedback.md#田园动画与特效)。

## 席位扇形牌背

立放手牌朝桌心保留红白格纹苹果牌背，朝持牌者统一显示奶油白底、浅米边框和浅色苹果水印。本人不画自己的世界手牌。两侧都不读取隐藏牌的内容。

2026-12-24 · v15 候选已核对 74 张牌图、扇面四向、飞牌端点和缺图回退。请在[统一试玩](../../../compatibility/history/feedback.md#实服反馈候选与统一试玩)时从桌心和持牌者身后看同一手牌，检查静止、摸牌和同色清空三个时刻。定制 Photon 的透明排序与遮挡仍待整合包复验。

- [HandFan](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/layout/HandFan.java) 按实际椅位、公开张数定位。按本桌当前操作者 UUID 隐藏本人一排，不依赖面板开合。暂离或暂停保留绑定，让座后的空席对所有人显示牌背。每席预留 1.5 × 0.25 格，牌顶向桌心倾斜 7°，两侧最多展开 12°。前 7 张横向间隔 0.16 格，之后压缩间隔，超过 12 张保持 12 张的布局。相邻牌沿深度错开 0.016 格，改牌厚或尺寸时复跑 `HandFanTest` 和 `TabletopLayoutTest`。
- `ThinCardModel.drawHidden` 使用 `assets/pekora_game_plat/textures/gui/color_cards/` 下的 `card_back.png` 与 [card_hidden.png](../../../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/card_hidden.png)，均为 72×104 不透明 PNG。资源包可分别覆盖，移除覆盖包后按 F3 + T 恢复。内置图也缺失时，格纹侧回退深色金边，水印侧回退奶油白。两张图均为项目原创像素模板生成，沿用项目授权，无第三方素材。
- `SpectatorNotice` 在屏幕上方居中绘制本地化胜者或平局提示，沿用游戏字体、程序淡出与语言包，无独立贴图。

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
4. 在游戏里启用资源包，检查已放置的桌子。修改资源后按 **F3 + T** 重载，Mac 可能需要 **fn + F3 + T**。关闭资源包后检查原外观能否恢复。Java 代码和碰撞逻辑的修改仍需重新编译。

## 田园四色牌制作规格

[6-C 已确认](../decisions.md#阶段-6--田园像素风美术)，第二组已按下方约定生成 72×104 px 的 PNG，显示时沿用 36×52 GUI 单位的手牌布局。像素切角、深棕细描边、奶油白边框和轻微纸纹。主符号米白，带深色投影，黄牌加深投影。色板为苹果红、蜂蜜黄、天空蓝、草地绿和无色牌的炭黑。

| 类型 | 数量 | 图案与用途 |
| --- | ---: | --- |
| 数字牌 | 40 | 每色 0～9。6 和 9 加下划线 |
| 彩色功能牌 | 16 | 反转用首尾相接的弧形双箭头，跳过用禁止符号，摸二用 +2，同色清空用三张叠牌配向右箭头 |
| 无色特殊牌 | 5 | 万能变色用四色四叶草，万能摸四用 +4，汽水用冒泡的苹果汽水瓶。新版转盘用八格木盘，旧版护盾保留白色盾牌 |
| 桌面颜色变体 | 12 | 万能变色、万能摸四、防御护盾各做四色底图，保留原符号。仅按[公开展示色](../interaction.md#四色牌公共信息)切换，手牌保留无色 |
| 牌背 | 1 | 红白格纹配像素苹果，所有四色牌共用 |
| 隐藏面 | 1 | 浅色苹果水印，与实际手牌无关 |

已接入[整套基础牌与牌背](../../../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards)。进入 `scripts/assets/` 运行 `python3 -B -m cards.deck`，用[原创模板与角标](../../../../scripts/assets/cards)生成 61 张基础牌、12 张显色变体、1 张牌背和 1 张隐藏面，追加 `--check` 可逐字节复核。与桌布共用[像素苹果](../../../../scripts/assets/pixel.py)，未引入第三方字体或图案。资源包按下节路径覆盖单张 PNG，禁用后恢复内置牌面。汽水沿用 `none/lightning.png`，缺图时手牌使用 `EffectIcons.drawSoda` 和本地化牌名。

共 75 张内置贴图。所有可见牌值的正面都要画左上角标及旋转 180° 的右下角标，补齐概念图遗漏的符号。手牌重叠至 18 GUI 单位步进时检查左上角可读性。牌面不写说明，沿用本地化悬停提示。

### 转盘牌与旧版护盾

v1（122 张）和 v2（124 张）保留 [none/shield.png](../../../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/cards/none/shield.png)。v3（124 张）用四张转盘替换四张护盾，手牌、飞牌和桌面顶牌共用 [none/wheel.png](../../../../src/main/resources/assets/pekora_game_plat/textures/gui/color_cards/cards/none/wheel.png)，无需显色变体。每副牌各用 60 种正面。

[symbols.py](../../../../scripts/assets/cards/symbols.py) 用项目原创图元在 72×104 像素炭黑底上绘制八格木盘、苹果、铆钉和指针，角标为 `+?`，沿用项目授权。移除单张覆盖图后按 F3 + T 恢复内置图。内置图也缺失时，中文手牌显示「转／转盘」，英文为「+?／Wheel」，世界薄牌使用双向本地化牌名。旧局护盾的贴图与文字独立回退。替换牌图不会改变[桌心转盘动画](feedback.md#桌心转盘)或落点。

状态反馈由程序叠加。悬停上移放大并浅色描边，选中抬高并加暖金细边和微光，多选标序号。不可出时降低亮度，非法点击短暂闪红，新牌淡入高亮。沿用现有命中、等待和出牌逻辑，资源缺失时保留程序绘制回退。

## 四色牌牌面与换肤约定

四色牌布局、输入判定与外观绘制相互独立，优先读取资源包和内置贴图。没有图片的牌面继续由程序绘制。

| 对象 | 位置与约定 |
| --- | --- |
| 手牌底板 | [HandTray](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/HandTray.java) 按当前页最宽行和页点确定底板宽度，深棕半透明底配浅木细边，左右留 7 个 GUI 单位。底板与手牌共用缩放，底部避开计时条。选中时由 `CardFaceRenderer` 在牌外叠加暖金边和微光。使用 `cocoa.png`，保留相同布局与程序回退 |
| 手牌布局与命中 | [CardHandLayout](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/CardHandLayout.java) 单牌布局尺寸为 **36×52** GUI 单位（宽高比 9:13），默认间距 4，颜色组间额外留 6。先收组间距，再叠至最小步进 18。HandArea 按窗口空间决定单双排，HandRow 计算行宽，HandPages 按容量分页，左右按钮翻页。选中上移 12，悬停可操作牌上移 5。[HandReorder](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandReorder.java) 按 `card.id()` 对槽位坐标与悬停/选中高度统一做 180 毫秒 `smoothstep` 连续插值（无新增贴图），悬停点击选中直接从当前悬停高度平滑继续上浮，原牌底边只保持悬停防抖，点击按动画中的实际槽位判断，**不受 PNG 像素尺寸影响** |
| 收牌淡入与高光 | [HandArrival](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandArrival.java) 配合 [OpeningDeal](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/OpeningDeal.java) 在发牌牌背临近本人席位最后 40%（约 100 毫秒）平滑淡入个人手牌；罚摸由 [PenaltyLandings](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/playback/PenaltyLandings.java) 按实际飞行落点逐张入手，本人有决策或动画中断时立即展示。新摸牌按 `card.id()` 抬高 8 像素并由 [CardFaceRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/CardFaceRenderer.java) 叠加金白高光共 600 毫秒（无新增外部贴图，程序卡面与自定义 PNG 均直接生效，关闭重开界面不误亮） |
| 出牌离手淡出 | [HandDeparture](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandDeparture.java) 仅在服务端确认手牌移除后，从上一帧显示坐标向上抬起 26 像素并在 220 毫秒内经 [CardFaceRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/CardFaceRenderer.java) 淡出（仅绘制不拦截点击，无新增外部贴图）；世界 300 毫秒席位飞出翻面复用上方 `TabletopScene` 与 `CardMotion` |
| 选牌状态机 | [HandSelection](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandSelection.java) 保留逐张点选顺序，排序不改变序号；取消中间牌导致组合失效时保留选择、禁用出牌并提示原因，换回合或超时自动清除 |
| 牌面资源路径 | [CardTextures](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/CardTextures.java) 按 `assets/pekora_game_plat/textures/gui/color_cards/cards/<color>/<face>.png` 查找正面覆盖图，`<color>` 为 `red`、`yellow`、`blue`、`green`、`none`，`<face>` 为 `0`～`9`、`reverse`、`skip`、`draw_two`、`clear_color`、`wild`、`wild_draw_four`、`shield`、`wheel`、`lightning`。同牌面的所有副本共享同一路径 |
| 牌背资源路径 | `assets/pekora_game_plat/textures/gui/color_cards/card_back.png` |
| 推荐规格与回退 | 推荐 PNG 尺寸为 **72×104 px**（或 36×52、144×208 等 9:13 比例）。[CardFaceRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/CardFaceRenderer.java) 在原布局矩形内拉伸绘制存在覆盖图的牌，缺失某张图时按牌回退程序绘制；禁用遮罩、悬停边框与选中金色边框/序号徽章独立叠加在最上层 |
| 程序卡面文字本地化 | 语言键 `gui.pekora_game_plat.color_cards.card_{corner,center}_*` 及 `card_back_mark` 跟随游戏语言。简体中文使用 `反/反转`、`跳/跳过`、`清/清空`、`变/变色`、`盾/护盾`、`转/转盘`、`汽/汽水`、牌背 `牌`。数字 `0`～`9` 与 `+2`/`+4` 保持符号。移除资源包重载后优先使用内置 PNG，仍缺图时显示回退文字 |
| 重载刷新 | [ClientResourceRegistration](../../../../src/main/java/dev/gameplat/forge/client/ClientResourceRegistration.java) 监听资源重载（F3 + T）自动清空路径存在性缓存，切换或移除资源包无需改代码或重建对局 |

## 后续制作清单

以下为制作目标。未确定的文件名、像素尺寸和资源键在对应功能落地时填写，避免美术按假定规格批量出图。

| 对象 | 原型与正式素材 | 需要补录或验证 |
| --- | --- | --- |
| 房间与对局 UI | 已接入浅深底板、按钮、状态图标、等待提示和成绩单 | 普通、悬停、按下、禁用状态，文字安全区和长名称处理 |
| 四色牌正面 | 已内置 61 种基础牌面和 12 张桌面显色变体 | 牌面宽高比、资源键、选中偏移、缺图时按牌回退。选中与禁用反馈独立绘制 |
| 牌背、牌堆和公共桌面 | 个人手牌与世界模型共用外观映射，隐藏牌只展示牌背 | 正反面方向、厚度、堆叠间距、遮挡和远近可读性。资源包不得改变手牌可见权限 |
| 正式桌椅与装饰 | 按 6-B 定稿浅木、奶油白桌布、红白格椅面和装饰 | 四向模型、粒子、物品显示、旧存档、碰撞、坐姿和牌面高度 |
| 音效 | [10 种原创田园音效](feedback.md#田园音效设计)，桌面声跟随方块音量，提醒跟随玩家音量 | 声音事件、触发时机、音量和来源。音效与动画不决定规则结果 |
