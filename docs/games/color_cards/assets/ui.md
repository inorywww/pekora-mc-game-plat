# 四色牌界面素材

[返回目录](../README.md)

> **仅源仓库**　`scripts/assets/` 内的界面源文件和生成工具不随 Windows 试玩副本分发。替换成品请看下方规格。

## 田园界面规格

[6-D 已确认](../decisions.md#阶段-6--田园像素风美术)。第三组已接入以下样式。沿用 MC 字体、本地化、阶段 5 的操作与焦点逻辑。图片不烘焙文字，背景和边框适配现有点击区域。共用样式按实际复用情况提取，允许资源包替换，缺图时回退程序绘制。

| 场景 | 视觉要求 |
| --- | --- |
| 房间 | 右侧半透明奶油白亚麻布底板，浅木边框、少量红缝线。皇冠、绿勾和灰点分别表示房主、已准备和未准备。四色牌按实际入座人数显示头像和名称，人数分母取已摆的配套椅数。斗地主保留三行和空位 |
| 手牌与说明 | 半透明深棕底板、浅木细边，宽度随内容变化，等待时随手牌缩至约 80%。悬停说明用米白正文和蜂蜜黄标题 |
| 圆环与计时 | 透明背景，半透明深棕轨道、奶油白箭头、木质头像框和浅底深字余牌数。青白行动外框、金色报单内框与数字可共存。金色闪电与威力数字、灰色离线头像、中央暂停符号及归位人数沿用原有条件。本人计时条用蜂蜜黄，普通决策最后 5 秒转橙红，不常闪、不显示秒数 |
| 操作按钮 | 像素切角与轻微立体感。出牌、准备、开局与普通确认用蜂蜜黄，摸牌、重选、取消和返回用深棕，清空与让座用苹果红。默认有边框，悬停提亮，按下微沉，禁用降低饱和度与亮度并用灰棕色 |
| 特殊决策 | 反弹、转移、叠加、抵消分别配反转、跳过、加牌和盾牌图标。接受保留惩罚数。四色四叶草选色盘中心留空，左上红菱、右上黄三角、左下蓝圆、右下绿方，保留原扇区与分隔线。CloverMotion 控制顺时针逐叶展开和 250 毫秒收尾，ColorWheel 复用四叶贴图与扇区回退，PetalEffects 按盘半径画火星、扫光、波纹和嫩芽。装饰不扩大点击区 |
| 管理 | 仅在有权限且显示指针时显示齿轮。紧凑浅色下拉菜单，危险项红字，二次确认沿用浅色弹窗。提前恢复仍单击生效 |
| 结算和胜场榜 | 浅色成绩单，红缝线或浅木边框。胜者皇冠，本人行浅青高亮。结算只保留头像、昵称、结果和余牌数。榜单前三用金银铜奖牌，不改排名与统计方式 |

### 界面贴图与回退

[界面源文件](../../../../scripts/assets/ui)由项目原创，不依赖第三方图片、字体或图标包。在 `scripts/assets/` 执行 `python3 -B -m ui.theme` 生成素材，追加 `--check` 可只读复核。使用本地资源包覆盖 [textures/gui/common/](../../../../src/main/resources/assets/pekora_game_plat/textures/gui/common) 中的同名透明 PNG，保留命名空间、相对路径、比例和透明区域。F3 + T 重载后 [UiTexture](../../../../src/main/java/dev/gameplat/common/client/ui/UiTexture.java) 清除界面和卡牌的查找缓存。关闭资源包后恢复内置素材。

| 文件名（省略 .png） | 规格 | 用途与缺图行为 |
| --- | --- | --- |
| `linen`、`cocoa` | 11×11 | 浅色房间、菜单、成绩单和深色手牌、说明。[UiFrame](../../../../src/main/java/dev/gameplat/common/client/ui/UiFrame.java) 固定四侧各 5 单位，拉伸中间 1 单位。缺图或区域太小则画底色和轮廓 |
| `honey`、`wood`、`apple`、`disabled` | 11×11 | [UiButton](../../../../src/main/java/dev/gameplat/common/client/ui/UiButton.java) 分别用于主要、次要、危险和禁用。保留悬停提亮、按下沉一格与文字，缺图沿用面板回退 |
| `turn_track`、`lightning` | 92×92、9×9 | 环形轨道、闪电标记。缺图分别显示点线及程序折线，方向箭头、状态、数字、倒计时和行动框单独绘制 |
| `leaf_red`、`leaf_yellow`、`leaf_blue`、`leaf_green` | 各 36×36 | 每张对应一个扇区，保留中央空心，缺图用对应色扇形。辅助形状与点击独立于贴图 |
| `reverse`、`skip`、`stack`、`shield` | 各 11×11 | 反弹、转移、叠加、抵消，缺图或文字过长时优先保留操作文字 |
| `crown`、`ready`、`waiting`、`gear` | 各 11×11 | 房主、已准备、未准备及管理。缺图退回状态文字、程序皇冠或齿轮 |
| `gold`、`silver`、`bronze` | 各 11×11 | 前三名奖牌，独立保留名次数字 |

### 四色牌胜场榜（4D.7）

- [LeaderboardPanel](../../../../src/main/java/dev/gameplat/common/client/room/LeaderboardPanel.java) 绘制房间上方入口和居中榜单，复用原版字体。中英文文本使用 `assets/pekora_game_plat/lang/{zh_cn,en_us}.json` 的 `gui.pekora_game_plat.board.*`。
- [LeaderboardLayout](../../../../src/main/java/dev/gameplat/common/client/room/LeaderboardLayout.java) 常规尺寸 274×216 GUI 单位。通常用整数倍缩放，极小窗口才按可用空间缩小。最多 10 行，每行 13 单位，浅青色标识本人。入口命中由 RoomPanelLayout.onLeaderboard 处理，返回按钮由 LeaderboardLayout.onBack 处理。
- 前三名按服务端排名显示奖牌，长名预留统计列后截短。保留文字、行高和点击区域，换肤时检查空榜、本人高亮及长名截断。

## 四色牌对局界面

[头像圆环](../../../../src/main/java/dev/gameplat/common/client/colorcards/ring)使用半透明深棕色轨道，中央透明。与斗地主共用的 [RingLayout、RingFlow、RingTrack、RingFace 和 RingTimer](../../../../src/main/java/dev/gameplat/common/client/ring) 不读取具体游戏数据。RingLayout 按 GUI 尺寸采用 16、20 或 24 单位方形头像。RingPortrait 和房间共用 [PlayerPortrait](../../../../src/main/java/dev/gameplat/common/client/PlayerPortrait.java)，从原版连接读取当前玩家皮肤，缺图回退原版默认皮肤，空席不取皮肤。圆环和结算按[女仆身份标识](../../../common/assets.md#女仆身份标识)取同桌实体头像，取不到时显示文字。状态使用原版字体及语言文件中的 `status_away`、`status_offline` 和 `seat_vacant`，本人三角用矩形绘制。RingBadge 右下角数字向左扩展至三位，余牌数为浅底深字，报单加金色内框和金色数字底板，闪电图标在左上角。RingTrack 以深色轨道、7 个奶油白切向箭头和两层青白描边表现方向及行动席，暂停时绘制两道短竖线。TurnRing 统一分层，RingTimer 用 2 单位宽细条或方形外圈绘制进度，使用蜂蜜黄，剩余 5 秒起转橙红，与收起界面共用阈值。更换样式只改绘制层，不打包玩家皮肤或第三方资源。

[screen 目录](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen)中，MatchPanel 绘制个人操作提示和按钮，HandPanel 绘制个人手牌，HandFace 沿用 CardFaceRenderer 将悬停牌置顶放大约 8%，HandMotion 负责倾斜、邻牌让位和选牌回弹，ButtonMotion 保留按钮立体边沿、按压位移、胜利扫光和紧迫提示，移除按钮下方的额外投影。等待他人时手牌保持原亮度，本人处于 3 秒自动窗口时 HandFace 在每张手牌上叠加约 25% 的中性灰（ARGB 0x40808080），随收牌透明度变化。选中金边、多选才在左下显示序号，程序牌面重叠时仅保留左上牌值，悬停恢复完整牌面，禁用时叠加 35% 黑色遮罩，CardInspection 悬停功能牌 800 毫秒后用原版字体按最大 156 GUI 单位换行，深色底板上用蜂蜜黄标题和米白正文显示 `title_*` 与 `inspect_*` 文案，避让操作行和上排手牌，点击收起。ManagePanel 绘制管理按钮与确认框，SettlementPanel 绘制结算。ScreenStyle 集中处理按钮样式、颜色与文本，圆环显示当前行动者的进度条，按 [TurnProgress](../../../../src/main/java/dev/gameplat/common/client/colorcards/ring/TurnProgress.java) 从服务端快照平滑倒数，剩余 5 秒进入警示色，HandPageControls 在多页时绘制两侧 12 GUI 单位宽的翻页按钮和底部页点，当前页亮白、含已选牌的页点加金边，单页隐藏。沿用项目自绘矩形、原版字体和语言文件，无新增外部素材。

[私人预告](../../../../src/main/java/dev/gameplat/common/client/colorcards/ring/RingPreview.java)沿用圆环坐标，反转在内圈画一对青色方向箭头，跳过、摸牌攻击和闪电为目标头像加半透明边框，分别附叉号、加牌数或 EffectIcons 闪电图形。HandFace 在可追加牌左侧画 3 单位宽青条，用浅金色遮罩和边框标出同色清空附带牌。MatchPanel 普通回合使用两个 78×20 按钮，中间留 50 单位避开桌面顶牌，清空时标减牌数，收尾时出牌按钮外绘 3 层金色描边。素材均为项目自绘图元与游戏字体，无新增第三方资源。替换时保留本人可见性、原有点击区域和程序绘制回退。

[ColorWheel](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/ColorWheel.java) 由 HandArea.wheel 定位，外半径最多 36 GUI 单位，内圈留空，悬停外扩 3 单位而命中区固定。红菱形、黄三角、蓝圆形、绿方形与牌面底色对应。[DecisionOverlay](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/DecisionOverlay.java) 在按钮上方或窄屏顶部显示惩罚和奖励，反制按钮各 92×20，奖励各 78×20。[EffectIcons](../../../../src/main/java/dev/gameplat/common/client/colorcards/card/EffectIcons.java) 为圆环和操作区共用的闪电图形、反转图形。反制图标和四叶草贴图见[界面贴图与回退](#界面贴图与回退)。接受按钮只显示本次惩罚张数。

[ActionFeedback](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/ActionFeedback.java) 和 HandPanel 绘制短提示、误点红框与等待图标。红框沿实际悬停牌边缘向内 2 GUI 单位，持续 150 毫秒。八点等待图标占 22×22，按 100 毫秒轮换亮度。CardInspection 复用悬停说明框展示不可用原因，提示文字来自中英文语言文件。均为原创程序绘制，使用游戏字体。替换时保留时间、区域和不同亮度，缺图回退到当前绘制，无外部素材。

屏幕上方的 [CurrentCard](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/CurrentCard.java) 在离顶边 5 GUI 单位处绘制 32～40 × 48～60 的只读顶牌。与桌面共用牌面与指定色资源包路径，缺图时由 CardFaceRenderer 按显示色绘制。沿用项目自绘资源及授权。

[MatchDisplay](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/MatchDisplay.java) 在等待 HUD 上复用圆环、手牌和原有资源包回退。已移除旧的「轮到你了 · 右键桌面」提示与对应语言键。无新增外部素材。

[SettlementPanel](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/SettlementPanel.java) 使用亚麻底板和浅青本人行，2～8 席在所有宽度下都纵向排列。[WinnerSeal](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/WinnerSeal.java) 在胜者行绘制 13×10 GUI 单位的四色纸冠和一遍金色扫光。沿用项目授权，无新增外部素材，修改需重编译。房主皇冠仍走原贴图。头像为 12～16 GUI 单位，真人缺皮肤回退原版默认头像，电脑用物种，女仆沿用联动头像，空席画横线。按钮在同一面板内淡入，命中范围按 SettlementBox 和当前缩放换算，结算文字来自中英文语言文件。

[局外管理面板](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/OutsideManagementScreen.java)由项目代码绘制。[OutsideMenu](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/OutsideMenu.java) 在屏幕中央按授权项排布按钮，宽度不超过 200 GUI 单位，预留两侧各 12 单位。沿用 `UiFrame.LINEN`、通用按钮、原版字体与在座管理的确认框，标题取自 `color_cards.manage_table`。无新增贴图或音效。替换沿用通用框体和按钮的资源包及纯色回退，保留点击区域。

8-R 第一组在 [MatchDisplay](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/MatchDisplay.java) 的缩小手牌上方使用原版字体绘制恢复提示，保留圆环计时。两款游戏共用 `gui.pekora_game_plat.card.restore`，可在语言资源中替换，沿用项目授权，无新增贴图。

[ManagePanel](../../../../src/main/java/dev/gameplat/common/client/colorcards/screen/ManagePanel.java) 在右上角距边缘 8 GUI 单位处绘制 20×20 齿轮按钮，按 ColorCardsUiLayout 的位置向下展开。主题替换保留齿轮命中区域、危险操作区分和确认文本换行。菜单和确认均用浅色底板，危险项用红字，危险确认用苹果红按钮。

[RingTrack.pause](../../../../src/main/java/dev/gameplat/common/client/ring/RingTrack.java) 在暂停时绘制居中双竖线和归位人数，使用 26×28 GUI 单位底衬。项目自绘，替换图标时保留下半部人数空间，无主题时沿用纯色图元和原版字体。

[HandTransform](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandTransform.java) 在 HandPanel 内对手牌、底衬、翻页控件和淡出残影统一缩放。GF3 离手牌使用变换后的屏幕位置单独绘制。[HandImpact](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand/HandImpact.java) 按实际收牌数撑开同排并在末张入手后回弹 180 毫秒，仍按呈现位置命中。等待时水平居中缩至 80%，上移 36 个 GUI 单位。生存状态有护甲、额外血量或氧气消耗时上移 46 个单位，均不超过窗口高度的 20%。底板本身还有约 5.6 个单位的下边距。世界 HUD 显示时还按 Forge 实测高度避让状态栏与底条。查看或决策时用 200 毫秒展开。替换牌面保留原布局和输入逆变换，圆环及出牌按钮独立绘制。项目自绘，无外部资源，缺少主题时沿用程序牌面。

尺寸以 GUI 单位计算。替换按钮背景时保留 ColorCardsUiLayout 的点击矩形。[手牌布局](../../../../src/main/java/dev/gameplat/common/client/colorcards/hand)由 HandArea 和 CardHandLayout 提供边界。单牌 36×52，基础间距 2，跨颜色组额外留白最多 4，先压缩组间留白再缩小步进，横向步进至少 18，双排间距按行首相隔 76 计算。页点中心距底部 11。本人使用[共用读条](../../../common/assets.md#两款游戏的个人读条)，普通决策贴可用底边，自动操作跟随实际第一行手牌。Esc 收起时隐藏动作按钮，恢复提示放在手牌上方，避开自动条。在座对手仍看头像外沿。替换外观时保留实体 ID 与点击矩形，放大牌绘制在上层。手牌逐张查找贴图，缺图时继续由代码绘制。牌面资源沿用下节约定。
