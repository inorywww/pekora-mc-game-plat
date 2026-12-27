# 四色牌界面素材

[返回目录](../README.md)

> **仅源仓库**　`scripts/assets/` 内的界面源文件和生成工具不随 Windows 试玩副本分发。替换成品请看下方规格。

## 田园界面规格

[6-D 已确认](../decisions.md#阶段-6--田园像素风美术)，[阶段 6 第三组](../history/stage-6.md#第三组--界面与操作反馈)接入，沿用阶段 5 输入与焦点。面板、按钮、字体、头像和榜单看[共用控件](../../../common/assets.md#房间面板替换入口)，圆环、顶牌与自动操作看[共用尺寸和读条](../../../common/assets.md#两款游戏的个人读条)。下文尺寸用 GUI 单位，贴图用像素。

### 界面贴图与回退

在 `scripts/assets/` 用 `python3 -B -m ui.theme` 从[界面源文件](../../../../scripts/assets/ui)生成原创素材，追加 `--check` 只读核对。按[资源包约定](../../../common/assets.md#资源清单)覆盖 `textures/gui/common/` 下同名透明 PNG。

| 文件名（省略 .png） | 像素 | 用途与回退 |
| --- | --- | --- |
| `lightning` | 9×9 | 金色闪电，缺图画折线。雷云见[雷暴素材](feedback.md#雷暴素材) |
| `leaf_red`、`leaf_yellow`、`leaf_blue`、`leaf_green` | 36×36 | 左上红菱、右上黄三角、左下蓝圆、右下绿方，中心留空。缺图画对应色扇形，辅助形状、分隔线和命中独立 |
| `reverse`、`skip`、`stack`、`shield` | 11×11 | 反弹、转移、叠加、抵消。缺图或文字太长优先保留操作文字 |

### 四色牌胜场榜（4D.7）

[榜单布局、奖牌与缺图处理](../../../common/assets.md#房间面板替换入口)由两款游戏共用。四色牌按胜场显示，换肤不改[排名和统计](../../../common/gameplay.md#5-积分与战绩)。

## 四色牌对局界面

**公开信息**　[头像圆环](../../../../src/main/java/dev/gameplat/common/client/colorcards/ring)由 TurnRing 分层。RingBadge 右下角浅底深字向左扩展至三位，报单加金色内框和数字底板，保留行动外框。闪电与威力在左上。本人三角用矩形绘制，离线头像变灰，状态键为 `status_away`、`status_offline`、`seat_vacant`。[TurnProgress](../../../../src/main/java/dev/gameplat/common/client/colorcards/ring/TurnProgress.java) 按服务端快照平滑倒数。

[CurrentCard](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/CurrentCard.java) 共用弃牌堆贴图、指定色与 `CardFaceRenderer` 回退，转盘时侧移。[MatchDisplay](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/MatchDisplay.java) 在等待时保留圆环、缩小手牌和上方的恢复提示，避开自动条。8-R 已移除「轮到你了 · 右键桌面」和旧语言键。

**手牌**　[screen 目录](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen)的 HandPanel、MatchPanel 和 ScreenStyle 分管手牌、提示按钮和样式。换图保持实体 ID、ColorCardsUiLayout 点击矩形及逆变换。[牌面与命中](table.md#四色牌牌面与换肤约定)列尺寸、重排和收发动画。

- HandFace 将悬停牌置顶放大约 8%，叠牌时程序图只露左上牌值，悬停恢复完整牌。[HandMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/HandMotion.java) 控制倾斜、让位和回弹。等待他人时保持亮度，本人 3 秒自动窗口的灰色遮罩随收牌透明度变化，禁用时叠 35% 黑色。悬停用浅色描边，选中加暖金边和微光，多选才在左下标序号。
- HandPageControls 在多页时绘制两侧宽 12 的翻页按钮。页点中心距底 11，当前亮白，含选牌加金边。
- [HandTransform](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandTransform.java) 统一缩放手牌、底衬、翻页和淡出残影。等待时居中缩至 80%，上移 36。生存模式有护甲、额外血量或耗氧时上移 46，均不超过屏高 20%。底板下边距约 5.6，世界 HUD 还要避让状态栏和底条。查看或决策用 200 毫秒展开。
- GF3 的离手牌按变换后的屏幕位置单独绘制。[HandImpact](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandImpact.java) 随收牌数撑开同排，末张入手后回弹 180 毫秒，按呈现位置命中。

**本人操作反馈**　[ButtonMotion](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/ButtonMotion.java) 保留立体边沿、按压位移、胜利扫光和紧迫提示，无额外下投影。

| 场景 | 绘制与安全间距 |
| --- | --- |
| [私人预告](../../../../src/main/java/dev/gameplat/common/client/colorcards/ring/RingPreview.java) | 内圈一对青箭头预告反转。跳过、摸牌攻击、闪电为目标头像加半透明框和叉号、加牌数或闪电。HandFace 在可追加牌左侧画宽 3 青条，清空附带牌加浅金遮罩和边框 |
| 普通出牌 | MatchPanel 两个 78×20 按钮间留 50 避让顶牌，清空标减牌数，收尾时加三层金边 |
| [ColorWheel](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/ColorWheel.java) | HandArea.wheel 定位，外半径最多 36。悬停外扩 3，命中不变。CloverMotion 顺时针逐叶展开，收尾 250 毫秒。PetalEffects 按半径画火星、扫光、波纹和嫩芽 |
| [DecisionOverlay](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/DecisionOverlay.java) | 按钮上方或窄屏顶部显示惩罚和奖励。反制按钮 92×20，奖励 78×20，接受只标本次张数。[EffectIcons](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/EffectIcons.java) 共用闪电和反转图形 |
| CardInspection | 悬停功能牌 800 毫秒显示 `title_*` 和 `inspect_*`，宽最多 156。深色板配浅木边、蜂蜜黄标题和米白正文，避开操作行和上排手牌。不可用原因复用说明框，点击收起 |
| [ActionFeedback](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/ActionFeedback.java) | 短提示和误点红框由中英文文案与程序图元组成。误点时沿实际牌边向内画 2 单位宽的红框，持续 150 毫秒。等待图标 22×22，八点每 100 毫秒轮换亮度 |

**管理与结算**　权限及操作见[界面管理](../interaction.md#四色牌界面状态与管理)。

- [ManagePanel](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/ManagePanel.java) 在右上距边 8 画 20×20 齿轮，按 ColorCardsUiLayout 向下展开。浅色菜单、危险项红字，危险确认用苹果红，保留确认文本换行。
- [局外管理面板](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/OutsideManagementScreen.java)的 [OutsideMenu](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/OutsideMenu.java) 居中排授权项，最宽 200，两侧各留 12。复用 `UiFrame.LINEN` 与在座确认框，标题用 `color_cards.manage_table`。
- [SettlementPanel](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/SettlementPanel.java) 以亚麻底纵排 2～8 席，仅列头像、昵称、结果和余牌数。本人行浅青，头像 12～16，电脑取物种，女仆沿用[联动头像](../../../common/assets.md#女仆身份标识)，空位画横线。按钮随板淡入，按 SettlementBox 和当前缩放换算命中。
- [WinnerSeal](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/WinnerSeal.java) 在胜者行绘制 13×10 四色纸冠，加一遍金色扫光。房主皇冠仍用贴图。
