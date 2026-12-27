# 四色牌音效与特效

[返回目录](../README.md)

> **仅源仓库**　`scripts/assets/` 中的音效合成与导出脚本用于制作素材。Windows 试玩副本使用导出后的音效文件。

> [GF1](../plans/game-feel.md#gf1-移除主动旁观) 后报单与结算提示只给本局在座参赛者，附近局外人仅听公共桌面声。分组依据见[已确认的 F-G](../decisions.md#f-g-音效整体设计)。

## GF2.1 连续样音

[三段场景与时间点](../history/game-feel.md#gf21-三段连续样音)保存在本机 `.local/gf2-preview-v1/`，有 44.1 kHz、16 位单声道 WAV 和 MP3。Sound 生成的纸张、机械拨片、电弧经切片、调速和滤波，混入 [orchard.py](../../../../scripts/assets/sounds/orchard.py) 原创木琴、纸牌和木敲声，无第三方录音。目录内用 `python3 -B render.py` 和本机素材重建 WAV，`check/` 下 TSV 记录各层起点与混音前峰值。玩家确认 v1，整段仅供试听，不入包。

## 田园音效设计

**现行资源**　共 51 段，含 50 段短声与一段循环轻风，解码为 16 位单声道 PCM 约 1.90 MiB。按[公共换声和校验方法](../../../common/assets.md#田园素材制作与管理)使用[导出脚本](../../../../scripts/assets/sounds/export.py)，或直接覆盖 `assets/pekora_game_plat/sounds/color_cards/<名称>.ogg`。[声音清单](../../../../src/main/resources/assets/pekora_game_plat/sounds.json) 与 [CardCue](../../../../src/main/java/dev/gameplat/common/client/colorcards/audio/CardCue.java) 对应，事件名为 `pekora_game_plat:color_cards.<名称>`。下表列后缀和基础音量。

GF8-R5 将 `assets/pekora_game_plat/sounds.json` 中当时全部 46 段设为 `preload: true`，避免只预载发牌和重拍时，重载后首次甩风晚于重拍。GF8-R7.1 加四色选色声，R7.2 加轻风，均预加载。只有持云时本桌在座者听循环声，无背景音乐、配音或面板开关声。

| 原版分类 | 资源后缀与基础音量 | 播放规则 |
| --- | --- | --- |
| 方块 | `draw` 0.55、`place` 0.50、`shield` 0.61 | 桌心单声道，8 格线性衰减。同桌保留一层主动作和一层摸牌纸声。优先本桌，路人取最近两桌。两桌同时播放时非本桌新声乘 0.72，与本机提醒重合再乘 0.72 |
| 方块 | `whip` 0.46、`tap` 0.48、`slam` 0.61 | 甩风、轻拍、重拍。单出和组合末张用 `slam`，旧 `place` 保留资源键 |
| 方块 | `deal` 0.46、`stack` 0.47、`catch` 0.52、`recycle` 0.49 | 快拨、厚纸、末张收束与回收。均用原桌心位置和 8 格衰减 |
| 方块 | `reverse` 0.52、`stamp` 0.58、`bloom` 0.50、`swirl` 0.59 | 主动反转、实际跳过木章触桌、旧版变色键、清空风起。反转风声以 0.72 倍速播放，旋风按档调整音高，在重拍时切断，未确认选色只用本人 `petal` |
| 方块 | `bloom_red`、`bloom_yellow`、`bloom_blue`、`bloom_green` 各 0.50 | 服务端确认颜色后只播放对应的一声。与旧 `bloom` 共用混音类别，旧键不叠播。超时确认也按最终颜色播放 |
| 方块 | `tension` 0.52、`thud` 0.55、`clasp` 0.55 | 首发、叠加撞击、扣上 MAX。桌心 8 格衰减，悬停时静音 |
| 方块 | `compress` 0.51、`rebound` 0.62、`vault` 0.50、`snap` 0.58 | 防御反转压拍与回弹、跳板、断带。保留 GF3 末张收声，反制提醒只给决策者 |
| 方块 | `ratchet` 0.43、`lock_zero` 0.58、`lock_two` 0.56、`lock_four` 0.61、`lock_eight` 0.68 | 机械拨片与独立停针音。+0 双响在同一文件内 |
| 玩家 | `storm_wind` 0.32 | 只在本桌在座时随云量调节，个人提示优先时压到当前增益的 55%。传云不重启，落雷后与天气同步收尾 |
| 方块 | `cloud` 0.49、`charge` 0.51、`fizzle` 0.49、`thunder` 与 `thunder_short` 各 0.65 | 传云、蓄电、泄气、落雷。两种雷声只选一种，不循环 |
| 玩家 | `hover` 0.25、`riffle` 0.30、`select` 0.41、`deselect` 0.32 | 本人轻拨、快划、选中和取消。连续划牌合并，240 毫秒内不重复起一串纸声 |
| 玩家 | `invalid` 0.39、`press` 0.42、`petal` 0.30、`settle` 0.29 | 本人误点闷木声、按钮木扣、试选花瓣、批量入手归位。操作声独立于提醒，提醒期间新操作声乘 0.60 |
| 玩家 | `turn` 0.48、`respond` 0.54、`warning` 0.48 | 仅本机当前决策者，切到背包也能听见。反制替代回合提醒，选色与反转追加出牌不另响开场音 |
| 玩家 | `announce` 0.45、`win` 0.57、`finish` 和 `end` 各 0.50 | 胜者用 `win`，其余参赛者用 `finish`，平局用 `end`。报单与本人决策同刻时，报单音量乘 0.62。结算优先 |

提醒用固定音高。倒计时从 5 秒以上进入最后 5 秒才提醒一次。首次报单响一次，末手另有一次公开重拍，结算不加公共庆祝。旧局护盾挡闪电只响格挡。

**音源与制作**　6-F 试听 v1 留在本机 `.local/6f-preview-v1/`。目录内运行 `python3 orchard.py` 重建纸牌、功能牌、汽水与护盾、界面与提醒、报单与结算五组样音（44.1 kHz、16 位单声道 WAV 和单项压缩包）。`试听顺序.txt` 列顺序，系统工具另转 `orchard-all.m4a`。39 段含变体与连播，均为原创合成，不随包发布。

[基础音效](../../../../src/main/resources/assets/pekora_game_plat/sounds/color_cards)由 [orchard.py](../../../../scripts/assets/sounds/orchard.py) 按音名固定种子合成，无需试听文件。6-F 的 10 种提示保留 7 种原音，格挡用木盾，通用结束用中性和弦。GF6 移除汽水声，GF7 重制报单和胜利。GF2～5 继续用 `orchard.py` 合成，[GF2 的 18 段](../history/game-feel.md#回归与审查)和[GF4 的 29 段](../history/game-feel.md#gf4-回归与复查)均为当时的累计数。以下均为项目原创，沿用项目授权。

| 阶段 | 数量和时长 | 合成与触发 |
| --- | --- | --- |
| GF2 操作 | 8 段，0.11～0.24 秒 | [生成脚本](../../../../scripts/assets/sounds/orchard.py)合成带通噪声纸纹、短滑音、木扣和归位声。悬停、抽出、推回、抽牌和落桌按本机次序轮换音高 1、1.035、0.97 |
| GF3 纸牌 | 7 段，0.11～0.42 秒 | 纸边噪声与木桌敲击。发牌轻拨，起始牌重拍。每组一次甩风，前几张渐强，按实际碰撞发声，低帧率跳过错失轻拍。连摸 2～4、5～8、9～12 张分别用轻拍、快拨、厚纸。跨洗牌加翻纸，整批收尾一次 |
| GF4 功能牌 | 4 段，0.29～0.57 秒 | 清空有附带牌时才以旋风替代甩风。短风卷、小旋风、大龙卷增益依次乘 0.58、0.79、1，音高乘 1.36、1.13、0.96。暂停、拆桌或丢失时间线即停 |
| GF5 惩罚与反制 | 7 段，0.17～0.47 秒 | +4～+10 逐档加重，+12 重撞与扣响合一。弹回、转移不重复扣响，大反弹与强化断带只改增益和音高。自动或主动接受只响一次断带，落手声按实发数 |
| GF6 转盘与闪电 | 10 段，0.105～0.484 秒 | [storm.py](../../../../scripts/assets/sounds/storm.py) 替换旧 `soda.ogg` 后共 45 个音源。满威力落雷紧接转盘 +8 时保留起音，尾声从约 484 缩至 253 毫秒 |
| GF7 报单与胜利 | 约 554、1,486、1,438 毫秒 | [crown.py](../../../../scripts/assets/sounds/crown.py) 固定种子合成折纸、扣冠、纸花和两版收尾。重制 `announce`、`win`，新增 `finish`，当时共 46 个音源 |

## 田园动画与特效

[6-E 设计](../interaction.md#四色牌特殊效果)已接入。下列几何、贴图、着色器和拟音为项目原创，沿用项目授权。资源相对 `assets/pekora_game_plat/`，按[公共方法](../../../common/assets.md#资源清单)独立覆盖[卡面与牌背](table.md#田园四色牌制作规格)和[界面图标](ui.md#界面贴图与回退)。运行时可用原版白色混凝土、`minecraft:textures/misc/white.png` 和游戏字体。修改 Java 轨迹、尺寸或配色需重编。移除装饰仍保留静态牌面、提示和点击。

| 场景 | 绘制与调整入口 |
| --- | --- |
| 触桌与高光 | [CardMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/CardMotion.java) 在 80% 时前缘触桌，88% 时压平，随后回弹 0.017 格。[PileRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/PileRenderer.java) 调整接触阴影和预告牌背。个人高光由 HandArrival 和 [HandFace](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/HandFace.java) 在 600 毫秒内沿边扫过 |
| 轨迹与气浪 | [FlightEffects](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/FlightEffects.java) 沿实际曲线画短像素线。白色气浪最多保留 165 毫秒，组合末张带 4 片叶子。省略装饰时保留牌面、飞行和落点 |
| 反转与跳过 | [桌面特效目录](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects) 中的 TurnArrows 绘制金边双箭、交汇星光和定向风带，SkipStamp 绘制黄铜包边木章、印纹、气浪和越席光点。两段各 800 毫秒，换向在 400 毫秒，落章在 320 毫秒。头像 RingBadge 在落章时覆盖 `textures/gui/common/skip.png`，缺图用像素方框和斜杠 |
| 跳过留印 | [SkipStamp](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/SkipStamp.java) 复用项目原创 21×21 像素章面和落点，贴桌抬高 0.004 格，正座、角座、牌堆旁每像素分别为 0.017、0.014、0.009 格。仅保留红金印泥，最后 400 毫秒淡出。替换章面需修改 `seal()` 并编译。无生效事件时不绘制 |
| 席前报单 | 复用[报单通知与桌牌](../../../common/assets.md#报单通知与桌牌)，立牌锚点在牌背旁，与雷云高度无关 |
| 变色与清空 | ColorEffects 和 ColorBloom 负责 800 毫秒扩色、桌布映色和桌沿光带。[四色动作](#四色变色素材)分别绘制爆燃、麦浪、水冠与开花，ColorMotif 在素材不可用时绘制像素图案。ColorVortex 按附带数绘制 0～3 道向内风带，清空牌触桌后按本次颜色展开 165 毫秒气浪。关闭装饰仍保留牌背轨迹与扩色。ThinCardModel 按原 UV 揭开指定色，缺图时仍有程序色块及符号。CloverMotion 只控制个人选色盘 |
| 雷云与落雷 | [LightningEffects](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/LightningEffects.java) 投影[头顶云与雷道](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/lightning)。SeatCloud 将五片透明积云按纵深错开，沿椅位浮动和传递。[CR2](../plans/last-card-storm.md#cr2-四色牌雷暴) 将原约 1.4～2.2 格的云改为基础宽 1.9～3.6 格，云底基准距桌面 3.01 格。CloudShell、CloudModel 提供两档体素回退，CloudCharge 共用云腹亮度。StrikePulse 同步先导、主雷、复闪和席前映光。StrikeBolt 用 RibbonSection 连接亮芯与柔边，目标第一人称避开牌托 |
| 天空 | 仅本桌在座者见雷云、云影和天空。[StormSky 与 StormDome](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/weather) 独立移动积雨云与碎云，随昼夜和降水调色。原版云高于视点 8 格时投影到云底，深度测试保留前景。雨雪先绘时随降水提高透射，低威力加蓝灰天光。独立透明缓冲或贴近云层改用天空阶段，分层[材质降级](#雷暴素材) |
| 光影兼容 | [StormPass](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/weather/StormPass.java) 在世界合成后以原版程序画三张云图、云间电弧与公开雷道，保留移动和明暗，关闭局部扰动。席位上方的云图缺失或天空不可绘制时改用立体云，主雷、分叉和头像提示独立 |
| 普通惩罚 | [PenaltyModel 与绘制组件](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/penalty) 在席前左侧画约 0.22×0.32 格的格纹牌摞、色边、弹力带和金属扣。R5 为避让按钮，牌心从桌面上方 0.397 抬到 0.477 格。俯视传递和反弹按数字与扣顶较高者限高。BundlePose 采样错页和收紧，BundleStrap 画扫光与断带卷曲。PenaltyImpact 随高度淡化投影，+8 起橙红火星，+12 金色火花 |
| 反制 | DefenseTrail 画接触圈、回弹扇形气浪和越席双弧。近处重叠残影淡出，避免深度遮挡。PenaltyDigits 用朝镜头的 5×7 数字，MAX 独立。DefenseCard 用 15×21 单元弯曲反转和跳过牌。关装饰保留牌面、张数、搭扣和断带 |
| 反制标记与旧局护盾 | [RingPenalty](../../../../src/main/java/dev/gameplat/common/client/colorcards/ring/RingPenalty.java) 用 MC 字体画「+N」，按头像大小和字宽避开计时框。ShieldEffects 保留银白清色环与蓝白盾弧，挡闪电不移除普通惩罚 |
| 报单与终局 | [金色折角和四色纸皇冠](#报单和落冠)随公开事件绘制。平局只收束银白环。[ClientTabletops](../../../../src/main/java/dev/gameplat/common/client/ClientTabletops.java) 只给镜头 6 格内最近的两张有动态效果的桌子保留完整装饰。开局发牌、常驻雷云和落牌余光都参与排序，其余桌仍显示牌面和云体。无世界实体或光源 |
| 界面 | ManagePanel 向下展开。[SettlementPanel](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/SettlementPanel.java) 在终局进度 72% 时从 95% 放大。无播放帧时预留 80 毫秒等桌面更新，积压时胜利上限 3 秒、平局 1.2 秒，返回和 Esc 立即生效。按压只改绘制，选牌下压弹起回稳 180 毫秒，取消约 120 毫秒 |

GF8-R2 在 [OrchardDecor](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/OrchardDecor.java) 共用柔光、星芒和发光顶点。光带和光环使用固定向上的法线与满亮度，实体牌和木章保留环境受光。正常时长按上表，过渡不足时由客户端按剩余时间压缩或直接同步。

修改后复跑桌面播放、手牌和输入测试，并以双端抓帧核对实际遮挡。普通飞牌和桌面特效按 1.75 格上界检查，雷云与转盘另按牌桌渲染范围检查。特效不改变世界光照、玩家视角或服务端时钟。

### 四色变色素材

GF8-R7.1 的源工程和工具只留 Mac，构建与 Windows 试玩只读导出品。

| 运行资源 | 制作与规格 | 替换与回退 |
| --- | --- | --- |
| [textures/effect/color_cards/bloom.png](../../../../src/main/resources/assets/pekora_game_plat/textures/effect/color_cards/bloom.png) | Mac 使用独立 Python 3.13 环境和 Blender 的 bpy 5.2.6 运行 `python -B scripts/assets/bloom_atlas.py`。加 `--check` 会重新离线渲染，跳过日期、耗时等运行信息并逐字节对照。正交相机一次渲染 768×192 RGBA，四行依次是火焰、太阳、水滴、花朵。每行 16 帧，从左至右，每格 48×48 | 资源包保持 16×4 正方格和透明背景，可等比改变尺寸。半像素内收防串帧。读取失败、无透明通道或格子错误时改画双面像素纹样 |
| [models/effect/color_cards/wheat.json](../../../../src/main/resources/assets/pekora_game_plat/models/effect/color_cards/wheat.json) | Mac 上 `artwork/color_cards/effect/wheat.bbmodel` 使用 11 种单色和 26 个方块。执行 `python3 -B scripts/assets/blockbench_effect.py`，加 `--check` 只核对。底部中心为原点，Y 向上，高度归一化 | 资源包替换导出的 JSON，每块指定 `from`、`to` 和六位 RRGGBB 字符串 `color`，保持小规模。读取失败单独回退像素麦穗，太阳继续播放 |
| `sounds/color_cards/bloom_*.ogg` | Mac 端 `scripts/assets/sounds/bloom.py` 合成，复用上方导出脚本。红约 150 毫秒爆燃，黄先清铃后风声，蓝约 320 毫秒撞水，绿先抽叶再开花 | 同路径替换 44.1 kHz 单声道 OGG，约 0.68～0.70 秒。保留起音点和预加载。静音不影响动作和时限 |

移除资源覆盖并按 F3 + T 可恢复随包素材。每次重载独立解析两项图形资源，整体切换至新结果。远桌或关闭装饰仍可通过顶牌辨色。手动检验可固定同一桌面，静音分别观察火星反弹、麦穗横向起伏、水滴撞出双圈、藤蔓末端开花，再从邻座复查。

### 雷暴素材

[CloudFlicker](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/weather/CloudFlicker.java) 按公开威力在云层之间安排短闪。[SheetLightning](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/weather/SheetLightning.java) 共用同一批顶点绘制远云亮斑、主弧及较短的副弧。+2～3 仅局部透光，+4～5 每组 1～2 道，+6 为 3 道，+7 为 3～4 道，+8 为 4～6 道，沿两侧云带错时展开。首次主弧偏离桌心方向约 13～18°，高度约 15～19°，留出顶部牌面的位置。副弧不增加雷声或地面映光。

GF8-R7.2 云图可等比放大，保留透明通道。参考图不参与运行。

| 资源 | 规格与用途 | 缺失或加载异常时 |
| --- | --- | --- |
| `textures/effect/color_cards/storm_banks.png` | 1536×384，水平无缝远云，360 秒一周 | 渐变天空与两圈共 28 组程序云 |
| `textures/effect/color_cards/storm_scud.png` | 1024×256，水平无缝碎云，165 秒一周。两层均以同名 `.png.mcmeta` 开启线性过滤 | 只省略碎云 |
| `textures/effect/color_cards/storm_billow.png` | 768×768 RGBA，2×2 等分，依次为主体、云顶、云腹和云絮，保留单元透明边距和同名 `.png.mcmeta` 线性过滤 | 体素云，保留云影、蓄电和传递 |
| `textures/gui/common/storm.png` | 12×12，RingBadge 在头像旁添加描边金色数字 | 退回闪电符号，保留数字 |
| `shaders/core/effect_flow.json`、`.vsh`、`.fsh` | GLSL 150，POSITION_TEX_COLOR，`Flow` 三分量控制相位、UV 扭曲和辉光。只作用于当前材质 | 编译、链接、参数校验失败或粒子设为最少时使用原版贴图着色器。远近云、放电和落点仍随同一进度播放 |
| `sounds/color_cards/storm_wind.ogg` | 4 秒，44.1 kHz 单声道 Vorbis，`sounds.json` 的 `color_cards.storm_wind`，相对听者播放 | 可单独静音，保留公共的传云、判定和落雷短声 |

Mac 制作入口为 `scripts/assets/storm_sky.py`（Python 与 NumPy，调用同目录 `storm_billow.py` 离线采样积云密度和方向光）和 `scripts/assets/sounds/storm.py`。运行 `python3 -B scripts/assets/storm_sky.py --check`、`python3 -B scripts/assets/sounds/export.py --check` 核对导出品。运行客户端和独立服均不依赖制作环境或外部光影。

### 报单和落冠

[HandCorner](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/HandCorner.java) 在本人牌面右上角绘制最多 14 个 GUI 单位的折角。[RoundEffects](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/RoundEffects.java) 在正反两面绘制同一标识，不读取私牌。两处共用 `LastCardFold` 的 300 毫秒抬升和 160 毫秒收回。`RingBadge` 保留金色计数和行动外框，跳动不改变命中区域。

[VictoryModel](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/victory) 在实际弃牌堆顶展开一圈 32 片四色气浪。红、黄、蓝、绿四条纸带折成八尖皇冠，落在赢家实椅前，轻弹一次。四簇八向像素烟花共用一次纸花声，完整装饰另含 12 片小彩纸与内圈火星。仅本人获胜时点亮席前桌沿。关闭额外装饰仍保留主体，缺声不影响画面与返回。

### 桌心转盘

[WheelRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/wheel/WheelRenderer.java) 从弃牌堆上方浮出盘面，各端用本机镜头朝向绘制，指针固定在十二点方向。第一人称在本桌入座时，[WheelPlacement](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/wheel/WheelPlacement.java) 按世界投影的竖轴换算半径和悬浮高度，目标直径为画高的 36%，圆心距顶约 27%，正常观看时指针距顶至少 5%。起转时按 5°～18.5° 内的实际俯角定位，超出范围则按配套椅的默认俯角 5° 定位。大视野及角座优先保证渲染边界。不需要按分辨率或 GUI 缩放分别制作素材。

同一局的同一次转盘只在浮出时取一次座位视线，盘心始终位于桌心正上方。环顾时不会追随准星。极窄视野或非标准眼高优先避开满牌堆。路过和第三人称采用固定的 0.48 格半径，圆心距桌心方块底部 1.70 格。四色牌桌渲染范围以桌心为中心向四周各延伸 6 格，高 8 格，覆盖宽视野下的指针以及各席上空的云团，碰撞和交互边界不变。

[WheelMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/wheel/WheelMotion.java) 只读取公开阶段和经过时间。前 300 毫秒留给出牌，随后木框弹起。指针随铆钉轻弹，前两秒落牌和快转，第三秒沿当前速度连续减速，所有扇区的颜色与数字保持可见。`WheelTrim` 负责木纹、黄铜高光、铆钉与指针投影。停针后命中格抬起，双侧辐条约 110 毫秒内向盘心亮起。`WheelPrize` 画 +0 翡翠四叶草和星光、+2 蓝白光弧和纸屑、+4 金色光波与麦穗、+8 红金星芒。+8 还会压下盘框，`WheelWave` 在桌面先后展开两道各 48 段的气浪，飞出 24 颗火星。结果显示 1.5 秒，含最后 150 毫秒收回。第一批飞牌在停针后 850 毫秒内完成。传云和判定时盘面已收起。

[WheelFace](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/wheel/WheelFace.java) 用 5×7 数字字形和原版白色底材，无独立盘面 PNG。[转盘牌](table.md#转盘牌与旧版护盾)缺图不影响动画。改图形或节奏后跑 `WheelPlacementTest`、`WheelMotionTest`、`WheelRendererTest`、`WheelPrizeTest`，再从座位与路人视角查飞牌和指针遮挡。

[原版离屏六帧](../../../assets/color_cards/wheel-preview.png)是 GF8-R4 精修前的历史参考，依次展示转动、减速及四档落点，由绘制顶点采样，不含世界光照或镜头遮挡。

[WheelSounds](../../../../src/main/java/dev/gameplat/common/client/colorcards/audio/WheelSounds.java) 和指针共用铆钉计数。三圈有 24 次过格，低帧率时合并经过的格子，不追补。停针后分别播放双响、木扣、厚木敲和低沉撞击。换声可按上表覆盖单个 OGG，旧局护盾继续使用独立的 `shield`。

[TableMix](../../../../src/main/java/dev/gameplat/common/client/colorcards/audio/TableMix.java) 按桌和局分开取样。非零且有牌可发时，停针同刻的第一张纸声乘 0.25。+0 只有停针声。跨洗牌沿用 GF3 整批的起音与收尾，闪电命中另响雷声，只有实际发牌才响第二批纸声。

旋转和停针期间由盘面显示结果，暂时隐藏重复的席前加牌数字，保留头顶雷云和头像威力。第一批飞牌沿摸牌堆一侧绕行。传云期间暂隐头像标记，落定后显示在新持有者的头像旁。
