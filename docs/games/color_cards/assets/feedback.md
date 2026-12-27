# 四色牌音效与特效

[返回目录](../README.md)

> [GF1](../plans/game-feel.md#gf1-移除主动旁观) 后报单与结算提示只给本局在座参赛者，附近局外人仅听公共桌面声。新声音按[已确认的 F-G](../decisions.md#f-g-音效整体设计)分组开发。

## GF2.1 连续样音

[三段场景与时间点](../history/game-feel.md#gf21-三段连续样音)保存在本机 `.local/gf2-preview-v1/`，每段提供 44.1 kHz、16 位单声道 WAV 和 MP3。Sound 生成的纸张、机械拨片和电弧等拟音经过切片、调速和滤波，与项目已有的 [orchard.py](../../../../scripts/assets/sounds/orchard.py) 原创木琴、纸牌与木质敲击一起混音。未使用第三方录音。试听目录的 `python3 -B render.py` 可根据保留的本机素材重建 WAV，`check/` 下的 TSV 记录各层起点和混音前峰值。整段仅供试听，不进入资源包或发行 JAR。玩家已确认 v1，正式音源见下文。

## 田园音效设计

GF8-R5 将 `assets/pekora_game_plat/sounds.json` 中四色牌的 46 段短音效全部设为 `preload: true`。此前只有发牌与落桌重拍预加载，资源重载后第一次出牌的甩风可能晚于重拍。随包素材解码为单声道 16 位 PCM 约 1.33 MiB。生成入口 `scripts/assets/sounds/export.py`。资源包可沿用同名 OGG，若重写清单，建议保留短音效预加载和公共声的 8 格衰减。移除覆盖后用 F3 + T 恢复。

6-F 试听版 v1 在本机 `.local/6f-preview-v1/`。运行目录内的 `python3 orchard.py` 可重新合成纸牌、功能牌、汽水与护盾、界面与提醒、报单与结算五组样音，输出 44.1 kHz、16 位单声道 WAV 和单项压缩包。试听顺序见 `试听顺序.txt`，另用系统工具转出 `orchard-all.m4a`。39 段均为项目原创程序合成，含变体与连播示例，未引用外部或原版录音。脚本和试听文件仅保留于本机，不随模组打包。

**6-F 基础音效**　原版 10 种提示中，7 种原音沿用至今，汽水声在 GF6 移除，报单与胜利在 GF7 重制。39 段试听只作制作参考。保留的[基础音效](../../../../src/main/resources/assets/pekora_game_plat/sounds/color_cards)由 [orchard.py](../../../../scripts/assets/sounds/orchard.py) 按音名固定种子合成。格挡使用木盾声，通用结束使用中性和弦。无第三方录音或额外游戏依赖。

| 保留音效 | 何时播放 |
| --- | --- |
| 摸牌、落桌 | 单摸抽纸，单出触桌，组合和罚摸按下方 GF3 节奏分层 |
| 旧局护盾格挡 | 挡住闪电只响格挡，不触发落雷声 |
| 轮到自己、需要反制、最后 5 秒 | 仅本人听。反制替代普通回合提醒。只在倒计时从 5 秒以上进入最后 5 秒时提醒一次，短响应窗口不重复响 |
| 报单、胜利、通用结束 | 首次进入报单状态时响一次。胜者听胜利，其余参与者听通用结束。取消额外公共庆祝 |

摸牌、落桌、落雷与格挡跟随方块音量，约 8 格衰减。报单和结算只面向在座参与者，末手另有一次公开重拍。面板开关不另加模组音效。无背景音乐、配音或长循环。正式资源支持资源包逐项替换，移除覆盖后用 F3 + T 恢复。

**GF2 操作音**　新增 8 段 44.1 kHz 单声道 OGG Vorbis，约 0.11～0.24 秒。[生成脚本](../../../../scripts/assets/sounds/orchard.py)沿用试听版的选牌短滑音、按钮木扣和归位音色，用带通噪声合成纸纹。均为本项目原创，沿用项目授权，无需本机试听素材。悬停、抽出、推回、抽牌和落桌按本地播放次序轮换 1、1.035、0.97 倍音高。提醒始终用固定音高。

**GF3 纸牌动作**　新增 7 段 44.1 kHz 单声道 OGG Vorbis，约 0.11～0.42 秒。沿用 `orchard.py` 的固定种子、纸边噪声和木桌敲击包络，均为项目原创合成，沿用项目授权。按实际碰撞和落点触发，低帧率时跳过错过的轻拍。开局按发牌时钟轻拨，起始牌重拍。每组出牌起一次甩风，组合前几张渐强，最后一张重拍。连摸按 2～4、5～8、9～12 张分别用轻拍、快拨和厚纸声，跨洗牌中间额外翻纸，整批只在最后收一次。

**GF4 普通功能牌**　新增 4 段 44.1 kHz 单声道 OGG Vorbis，约 0.29～0.57 秒，由 `orchard.py` 固定种子合成，项目原创，沿用项目授权。声音从桌心发出，随方块音量在 8 格内衰减。清空无附带牌时用普通甩风和重拍，有附带时用旋风替代甩风。短风卷、小旋风、大龙卷的增益分别乘 0.58、0.79、1，音高分别乘 1.36、1.13、0.96。暂停、拆桌或丢失时间线时停止播放。

**GF5 惩罚与反制**　新增 7 段 44.1 kHz 单声道 OGG Vorbis，约 0.17～0.47 秒，由 `orchard.py` 固定种子合成，项目原创，沿用项目授权。发起绷紧，叠至 +4～+10 时撞击逐档加重，+12 把重撞和扣响合成一声。弹回和转移不重复扣响。大反弹和强化断带仅调整增益与音高，不另叠重音。自动和主动接受共用一次公开断带，落手声按实际张数播放。

**GF6 转盘与闪电**　[storm.py](../../../../scripts/assets/sounds/storm.py) 生成 10 段 44.1 kHz 单声道 OGG Vorbis，约 0.105～0.484 秒，项目原创合成并沿用项目授权，替换旧的 `soda.ogg` 后 GF6 有 45 个音源。传云、统一蓄电与未中泄气均为单次短声。满威力落雷若紧接转盘 +8，保留同一起音，尾声从约 484 毫秒收短到 253 毫秒。

**GF7 报单与胜利**　[crown.py](../../../../scripts/assets/sounds/crown.py) 以固定种子合成折纸、扣冠、纸花及两版收尾。项目原创，沿用项目授权。重制 `announce` 和 `win`，新增 `finish`，均为 44.1 kHz 单声道 OGG Vorbis，时长依次约 554、1,486 和 1,438 毫秒。平局仍用 `end`，四色牌现有 46 个音源。

[声音清单](../../../../src/main/resources/assets/pekora_game_plat/sounds.json) 与 [CardCue](../../../../src/main/java/dev/gameplat/common/client/colorcards/audio/CardCue.java) 对应。下表列出事件 `pekora_game_plat:color_cards.<名称>` 的后缀及基础音量。按原路径覆盖 `assets/pekora_game_plat/sounds/color_cards/<名称>.ogg` 即可换声。若改用另一文件名，给相应事件设置 `"replace": true`，桌面声保留 `"attenuation_distance": 8`。缺失的单项不播放，保留可见提示。

| 原版分类 | 资源后缀与基础音量 | 播放规则 |
| --- | --- | --- |
| 方块 | `draw` 0.55、`place` 0.50、`shield` 0.61 | 桌心单声道，8 格线性衰减。同桌保留一层主动作和一层摸牌纸声。优先本桌，路人取最近两桌。两桌同时播放时非本桌新声乘 0.72，与本机提醒重合再乘 0.72 |
| 方块 | `whip` 0.46、`tap` 0.48、`slam` 0.61 | 甩风、轻拍、重拍。单出和组合末张用 `slam`，旧 `place` 保留资源键 |
| 方块 | `deal` 0.46、`stack` 0.47、`catch` 0.52、`recycle` 0.49 | 快拨、厚纸、末张收束与回收。均用原桌心位置和 8 格衰减 |
| 方块 | `reverse` 0.52、`stamp` 0.58、`bloom` 0.50、`swirl` 0.59 | 主动反转、实际跳过木章触桌、变色确认、清空风起。反转风声以 0.72 倍速播放，旋风按档调整音高，在重拍时切断，未确认选色只用本人 `petal` |
| 方块 | `tension` 0.52、`thud` 0.55、`clasp` 0.55 | 首发、叠加撞击、扣上 MAX。桌心 8 格衰减，悬停时静音 |
| 方块 | `compress` 0.51、`rebound` 0.62、`vault` 0.50、`snap` 0.58 | 防御反转压拍与回弹、跳板、断带。保留 GF3 末张收声，反制提醒只给决策者 |
| 方块 | `ratchet` 0.43、`lock_zero` 0.58、`lock_two` 0.56、`lock_four` 0.61、`lock_eight` 0.68 | 机械拨片与独立停针音。+0 双响在同一文件内 |
| 方块 | `cloud` 0.49、`charge` 0.51、`fizzle` 0.49、`thunder` 与 `thunder_short` 各 0.65 | 传云、蓄电、泄气、落雷。两种雷声只选一种，不循环 |
| 玩家 | `hover` 0.25、`riffle` 0.30、`select` 0.41、`deselect` 0.32 | 本人轻拨、快划、选中和取消。连续划牌合并，240 毫秒内不重复起一串纸声 |
| 玩家 | `invalid` 0.39、`press` 0.42、`petal` 0.30、`settle` 0.29 | 本人误点闷木声、按钮木扣、试选花瓣、批量入手归位。操作声独立于提醒，提醒期间新操作声乘 0.60 |
| 玩家 | `turn` 0.48、`respond` 0.54、`warning` 0.48 | 仅本机当前决策者，切到背包也能听见。反制替代回合提醒，选色与反转追加出牌不另响开场音 |
| 玩家 | `announce` 0.45、`win` 0.57、`finish` 和 `end` 各 0.50 | 胜者用 `win`，其余参赛者用 `finish`，平局用 `end`。报单与本人决策同刻时，报单音量乘 0.62。结算优先 |

所有声音跟随 MC 主音量和相应分类，不加独立设置。静音期间消费事件，恢复音量后不补播。音效不决定规则和计时。

**重新制作**　运行游戏和 Gradle 构建只需仓库内的 OGG。制作时使用 Python 3 和 [导出脚本](../../../../scripts/assets/sounds/export.py)。验证环境为 Python 3.13.5、soundfile 0.13.1 自带的 libsndfile 1.2.2。以下命令在项目根目录运行，依赖只装入本机临时目录。

```sh
python3 -m pip install --target .local/phase65/audio-tools --no-deps --only-binary=:all: soundfile==0.13.1 cffi==2.0.0 pycparser==2.23
PYTHONPATH=.local/phase65/audio-tools python3 -B scripts/assets/sounds/export.py --check
```

去掉 `--check` 后重新导出 44.1 kHz 单声道 OGG Vorbis 及清单。校验模式只读，核对可复现字节、资源键、单声道、采样率、长度、首尾和峰值。编解码器版本不同可能产生不同字节。

## 田园动画与特效

[6-E 设计](../interaction.md#四色牌特殊效果)已接入。所有新增动作与几何均为本项目原创，沿用原版白色混凝土材质、MC 字体及内置的牌背、显色变体和四叶草。没有外部图片或新增必装依赖。资源包可分别覆盖[卡面与牌背](table.md#田园四色牌制作规格)及[界面图标](ui.md#界面贴图与回退)，关闭覆盖后按 F3 + T 恢复。修改下列 Java 轨迹、尺寸或配色需重新构建。撤销单项效果时保留静态牌面、提示和点击处理。

| 场景 | 绘制与调整入口 |
| --- | --- |
| 触桌与高光 | [CardMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/CardMotion.java) 在 80% 时前缘触桌，88% 时压平，随后回弹 0.017 格。[PileRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/PileRenderer.java) 调整接触阴影和预告牌背。个人高光由 HandArrival 和 [HandFace](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/HandFace.java) 在 600 毫秒内沿边扫过 |
| 轨迹与气浪 | [FlightEffects](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/FlightEffects.java) 沿实际曲线画短像素线。白色气浪最多保留 165 毫秒，组合末张带 4 片叶子。沿用本页的项目自绘几何和白色底材，省略装饰时保留牌面、飞行和落点 |
| 反转与跳过 | [桌面特效目录](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects) 中的 TurnArrows 绘制 金边双箭、交汇星光和定向风带，SkipStamp 绘制黄铜包边木章、印纹、气浪和越席光点。两段各 800 毫秒，换向在 400 毫秒，落章在 320 毫秒。头像 RingBadge 在落章时覆盖 `textures/gui/common/skip.png`，缺图用像素方框和斜杠 |
| 变色与清空 | ColorEffects 和 ColorBloom 负责 800 毫秒扩色、桌布映色和桌沿光带。ColorMotif 绘制火环、麦穗、水冠和四叶草的像素细节。ColorVortex 按附带数绘制 0～3 道向内风带，清空牌触桌后按本次颜色展开 165 毫秒气浪。关闭装饰仍保留牌背轨迹与扩色。ThinCardModel 按原 UV 揭开指定色，缺图时仍有程序色块及符号。CloverMotion 只控制个人选色盘 |
| 闪电 | [LightningEffects](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/LightningEffects.java) 调用[雷云与雷柱](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/lightning)。32×16 单位云体由 12～17 个方块拼成，威力 2～8 对应约 2～4 格宽，近桌由 CloudCharge 补云隙、边光和分叉。威力 8 命中时云腹卷出三臂旋涡。StrikeBolt 以 12 段连续白芯、蓝紫渐变外光画雷道，威力 5 起分叉。StrikeModel 在落点画电环、碎光和格纹牌角。满威力多一圈，紧接转盘 +8 时只保留首圈。威力牌用 5×7 字形，随蓄电点亮描边，按镜头角度错开雷道和席前电花。低视角下按本人牌托上沿调整电光、云影与牌角的位置。其余视角落在目标椅前。原版 `minecraft:textures/misc/white.png` 用作底材，云体、威力牌、落点和全部雷芯用 Forge 无方向光材质。最后用原版半透明自发光层统一画主雷与分叉的光晕，避免透明外缘切断雷芯。重建后生效，不修改世界光照 |
| 天空 | [StormSky 与 StormDome](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/weather) 在原版天空之后叠加三段渐变与两圈共 28 组方云。每组有高低错层的轮廓、云腹和银边，随蓄电收拢，远雾逐渐偏冷。只对当前桌内在座玩家生效。以上均为原创程序几何，沿用项目授权，无需独立贴图。改动需重新构建，无有效牌局时保留原场景 |
| 普通惩罚 | [PenaltyModel 与绘制组件](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/penalty) 在席前左侧画约 0.22×0.32 格的格纹牌摞、色边、弹力带和金属扣。R5 将常态牌心由桌面上方 0.397 格抬到 0.477 格，给反制按钮留空。俯视传递和反弹时按牌数与金属扣中较高的顶边限制高度。BundlePose 采样错页和收紧动作，BundleStrap 绘制扫光及断带卷曲，PenaltyImpact 负责随高度变淡的投影、+8 起橙红火星及 +12 金色火花。DefenseTrail 沿牌摞轨迹绘制接触圈、回弹扇形气浪和越席双弧。近处残影与本体重叠时淡至不绘制，避免残影写入深度遮挡数字。PenaltyDigits 用朝镜头的 5×7 像素字形，数字与 MAX 独立。DefenseCard 用 15×21 单元弯曲反转和跳过牌面。均为代码原创，沿用项目授权。省略装饰时保留牌面、张数、搭扣及断带动作。移除白底材质覆盖后按 F3 + T 恢复 |
| 反制标记与旧局护盾 | [RingPenalty](../../../../src/main/java/dev/gameplat/common/client/colorcards/ring/RingPenalty.java) 用 MC 字体画「+N」，按头像大小和字宽避开计时框。ShieldEffects 保留银白清色环与蓝白盾弧，挡闪电不移除普通惩罚 |
| 报单与终局 | [金色折角和四色纸皇冠](#报单和落冠)随公开事件绘制。平局只收束银白环。[ClientTabletops](../../../../src/main/java/dev/gameplat/common/client/ClientTabletops.java) 只给镜头 6 格内最近的两张有动态效果的桌子保留完整装饰。开局发牌、常驻雷云和落牌余光都参与排序，其余桌仍显示牌面和云体。无世界实体或光源 |
| 界面 | [UiMotion](../../../../src/main/java/dev/gameplat/common/client/ui/UiMotion.java) 共用 160 毫秒过渡。房间侧栏滑动最多 12 个 GUI 单位，榜单淡入，ManagePanel 向下展开，[SettlementPanel](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/SettlementPanel.java) 在终局进度 72% 时从 95% 放大。无播放帧时预留 80 毫秒接收桌面更新，积压时胜利沿用 3 秒队列上限，平局上限仍为 1.2 秒，返回按钮和 Esc 立即生效。按压只改变按钮绘制，选牌在 180 毫秒内下压、弹起并回稳，取消约 120 毫秒回位 |

GF8-R2 在 [OrchardDecor](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/OrchardDecor.java) 共用柔光、星芒和发光顶点。光带和光环使用固定向上的法线与满亮度，实体牌和木章保留环境受光。几何均为项目原创，沿用项目授权及原版白色混凝土底材，无需光影包。正常时长按上表，过渡不足时由客户端按剩余时间压缩或直接同步。

修改后复跑桌面播放、手牌和输入测试，并以双端抓帧核对实际遮挡。普通飞牌和桌面特效按 1.75 格上界检查，雷云与转盘另按牌桌渲染范围检查。特效不改变世界光照、玩家视角或服务端时钟。

### 报单和落冠

[HandCorner](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/HandCorner.java) 在本人牌面右上角绘制最多 14 个 GUI 单位的折角。[RoundEffects](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/RoundEffects.java) 在正反两面绘制同一标识，不读取私牌。两处共用 `LastCardFold` 的 300 毫秒抬升和 160 毫秒收回。`RingBadge` 保留金色计数和行动外框，跳动不改变命中区域。

[VictoryModel](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/victory) 在实际弃牌堆顶展开一圈 32 片四色气浪。红、黄、蓝、绿四条纸带折成八尖皇冠，落在赢家实椅前，轻弹一次。四簇八向像素烟花共用一次纸花声，完整装饰另含 12 片小彩纸与内圈火星。仅本人获胜时点亮席前桌沿。使用原版白色混凝土底材和项目自绘顶点，无实体、世界光源或贴图依赖。程序绘制部分沿用项目授权，修改后重编译。关闭额外装饰仍保留主体。声音按上方清单替换，缺声不影响画面和返回操作。

### 桌心转盘

[WheelRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/wheel/WheelRenderer.java) 从弃牌堆上方浮出盘面，各端用本机镜头朝向绘制，指针固定在十二点方向。第一人称在本桌入座时，[WheelPlacement](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/wheel/WheelPlacement.java) 按世界投影的竖轴换算半径和悬浮高度，目标直径为画高的 36%，圆心距顶约 27%，正常观看时指针距顶至少 5%。不需要按分辨率或 GUI 缩放分别制作素材。

同一局的同一次转盘只在浮出时取一次座位视线，盘心始终位于桌心正上方。环顾时不会追随准星。极窄视野或非标准眼高优先避开满牌堆。路过和第三人称采用固定的 0.48 格半径，圆心距桌心方块底部 1.70 格。四色牌桌渲染范围以桌心为中心向四周各延伸 5 格，高 6.5 格，覆盖宽视野下的指针以及各席上空的云团，碰撞和交互边界不变。

[WheelMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/wheel/WheelMotion.java) 只读取公开阶段和经过时间。前 300 毫秒留给出牌，随后木框弹起。指针随铆钉轻弹，第二秒逐渐减速，临停时八格淡到相同木色。`WheelTrim` 负责木纹、黄铜高光、铆钉与指针投影。停针后命中格抬起，双侧辐条约 110 毫秒内向盘心亮起。`WheelPrize` 画 +0 翡翠四叶草和星光、+2 蓝白光弧和纸屑、+4 金色光波与麦穗、+8 红金星芒。+8 还会压下盘框，`WheelWave` 在桌面先后展开两道各 48 段的气浪，飞出 24 颗火星。结果显示 1.5 秒，含最后 150 毫秒收回。第一批飞牌在停针后 850 毫秒内完成。传云和判定时盘面已收起。

[WheelFace](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/wheel/WheelFace.java) 使用项目自绘几何与 5×7 数字字形，沿用项目授权。仅在运行时取用原版 `minecraft:textures/misc/white.png` 底材，无独立盘面 PNG。[转盘牌](table.md#转盘牌与旧版护盾)缺图时动画仍可显示。调整图形或节奏后重新构建，运行 `WheelPlacementTest`、`WheelMotionTest`、`WheelRendererTest` 和 `WheelPrizeTest`，再从座位和路人视角检查飞牌与指针遮挡。

[原版离屏六帧](../../../assets/color_cards/wheel-preview.png)是 GF8-R4 精修前的历史参考，依次展示转动、减速及四档落点，由绘制顶点采样，不含世界光照或镜头遮挡。

[WheelSounds](../../../../src/main/java/dev/gameplat/common/client/colorcards/audio/WheelSounds.java) 和指针共用铆钉计数。三圈有 24 次过格，低帧率时合并经过的格子，不追补。停针后分别播放双响、木扣、厚木敲和低沉撞击。换声可按上表覆盖单个 OGG，旧局护盾继续使用独立的 `shield`。

[TableMix](../../../../src/main/java/dev/gameplat/common/client/colorcards/audio/TableMix.java) 按桌和局分开取样。非零且有牌可发时，停针同刻的第一张纸声乘 0.25。+0 只有停针声。跨洗牌沿用 GF3 整批的起音与收尾，闪电命中另响雷声，只有实际发牌才响第二批纸声。

旋转和停针期间由盘面显示结果，暂时隐藏重复的席前加牌数字与世界威力标记，保留头顶雷云。第一批飞牌沿摸牌堆一侧绕行。传云开始后恢复威力标记和通常的飞行路线。
