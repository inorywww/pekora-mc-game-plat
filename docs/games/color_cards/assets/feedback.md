# 四色牌音效与特效

[返回目录](../README.md)

## 田园音效设计

6-F 试听版 v1 在本机 `.local/6f-preview-v1/`。运行目录内的 `python3 orchard.py` 可重新合成纸牌、功能牌、汽水与护盾、界面与提醒、报单与结算五组样音，输出 44.1 kHz、16 位单声道 WAV 和单项压缩包。试听顺序见 `试听顺序.txt`，另用系统工具转出 `orchard-all.m4a`。39 段均为项目原创程序合成，含变体与连播示例，未引用外部或原版录音。脚本和试听文件仅保留于本机，不随模组打包。

**6-F 定稿**　正式版只保留以下 10 种提示，声音变体可共用同一触发条件。39 段试听只作制作参考。正式的 [10 段 OGG](../../../../src/main/resources/assets/pekora_game_plat/sounds/color_cards) 由 [orchard.py](../../../../scripts/assets/sounds/orchard.py) 按音名固定种子合成。采用 v1 的纸张、木琴、钟声和气泡音色，喷发只保留开盖和水花，格挡共用木盾声，通用结束使用中性和弦。无第三方录音或额外游戏依赖。

| 保留音效 | 何时播放 |
| --- | --- |
| 摸牌、落桌 | 每次操作最多一声。组合出牌和批量罚摸都按一次处理，开局发牌不逐张响 |
| 汽水喷发、护盾格挡 | 只在结果发生时播放。挡住汽水只响格挡，传递、增压、安全和普通功能牌靠动画区分 |
| 轮到自己、需要反制、最后 5 秒 | 仅本人听。反制替代普通回合提醒。只在倒计时从 5 秒以上进入最后 5 秒时提醒一次，短响应窗口不重复响 |
| 报单、胜利、通用结束 | 首次进入报单状态时响一次。胜者听胜利，其余参与者和主动旁观者听通用结束。取消额外公共庆祝 |

摸牌、落桌、喷发与格挡跟随方块音量，约 8 格衰减。报单和结算只面向参与者及主动旁观者。结算与普通落牌同时发生时优先结算。选牌、取消、面板开关等操作不另加模组音效。无背景音乐、配音或长循环。正式资源支持资源包逐项替换，移除覆盖后用 F3 + T 恢复。

[声音清单](../../../../src/main/resources/assets/pekora_game_plat/sounds.json) 与 [CardCue](../../../../src/main/java/dev/gameplat/common/client/colorcards/audio/CardCue.java) 对应。下表列出事件 `pekora_game_plat:color_cards.<名称>` 的后缀及基础音量。按原路径覆盖 `assets/pekora_game_plat/sounds/color_cards/<名称>.ogg` 即可换声。若改用另一文件名，给相应事件设置 `"replace": true`，桌面声保留 `"attenuation_distance": 8`。缺失的单项不播放，保留可见提示。

| 原版分类 | 资源后缀与基础音量 | 播放规则 |
| --- | --- | --- |
| 方块 | `draw` 0.55、`place` 0.50、`soda` 0.61、`shield` 0.61 | 桌心单声道，8 格线性衰减。同桌新声替换旧声，近处至多两桌。两桌同时播放时新声乘 0.72，与本机提示同刻再乘 0.72 |
| 玩家 | `turn` 0.48、`respond` 0.54、`warning` 0.48 | 仅本机当前决策者，切到背包也能听见。反制替代回合提醒，选色与反转追加出牌不另响开场音 |
| 玩家 | `announce` 0.45、`win` 0.57、`end` 0.50 | 参与者及主动旁观者本地播放。报单与本人决策同刻时，报单音量乘 0.62。结算优先 |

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
| 触桌与高光 | [CardMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/animation/CardMotion.java) 在原飞行进度 80% 时落桌，再弹起 0.028 格。[PileRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/PileRenderer.java) 调整接触阴影和预告牌背。个人高光由 HandArrival 和 [HandFace](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/HandFace.java) 在 600 毫秒内沿边扫过 |
| 功能牌 | [桌面特效目录](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects) 内 DirectionEffects 控制 500 毫秒反转和 600 毫秒跳过，OrchardDecor 提供双色叶片，ColorEffects 负责清空风带和 400 毫秒扩色。ThinCardModel 按原 UV 从中心揭开指定色贴图，缺图时仍有程序色块及符号。CloverMotion 仅控制个人选色盘，沿用固定扇区 |
| 汽水 | [SodaBottle](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/effects/SodaBottle.java) 组合透明玻璃、琥珀色饮料、四面苹果标签和格纹盖。沿用 `LIGHTNING`、原卡图路径与存档。LightningStyle 按 2～8 级控制气泡、泡沫和瓶盖。LightningEffects 使用服务端判定，标签显示目标色，盖子在判定后半程显示本次结果色，随后按命中与否喷发或继续持有 |
| 普通惩罚与护盾 | [PenaltyRenderer](../../../../src/main/java/dev/gameplat/common/client/colorcards/tabletop/render/PenaltyRenderer.java) 将普通惩罚放在席前左侧，汽水瓶在右侧。PenaltyStyle 分档控制数字、轻弹、汗滴、轻抖和感叹号。ShieldEffects 保留银白清色环与蓝白盾弧。挡汽水不移除普通惩罚 |
| 报单与终局 | RingBadge 在头像旁短暂弹出感叹号。RoundEffects 保留最后一张牌背的金边，约 1 秒内播放胜者落冠、树叶、纸屑和花朵。平局只收束银白环。[ClientTabletops](../../../../src/main/java/dev/gameplat/common/client/ClientTabletops.java) 只给镜头 6 格内最近两张播放中的桌子保留完整装饰。无世界实体或光源 |
| 界面 | [UiMotion](../../../../src/main/java/dev/gameplat/common/client/ui/UiMotion.java) 共用 160 毫秒过渡。房间侧栏滑动最多 12 个 GUI 单位，榜单淡入，ManagePanel 向下展开，[SettlementPanel](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/SettlementPanel.java) 在终局进度 72% 时从 95% 放大。无播放帧时预留 80 毫秒接收桌面更新，积压时最多等 1.2 秒，返回按钮和 Esc 立即生效。按压只改变按钮绘制，选牌和取消沿用 HandReorder 的 180 毫秒插值 |

修改后复跑桌面播放、手牌和输入测试，并以双端抓帧核对实际遮挡。保持桌心上界 1.75 格，特效不改变光照、玩家视角或服务端时钟。
