# 奥者等级（自然等级）更新日志


---

## 0.2.0（2026-12-20）

### 新增
- **元素对立表**：补全内置元素为 15 种——新增金、土、风；自然/冰/火/水/暗影/光明/毒/腐化/死亡/地狱/天堂/雷/金/土/风。每个元素克制 2 种、被 2 种克制：克制方伤害 ×1.5，被克方伤害 ×0.75，同系/无关/无元素 ×1.0，与目标元素抗性乘区叠加。奥者指南新增动态“元素对立表”页（按已注册元素实时生成，支持 API 自定义元素/关系）。
- **元素 API**：`AozheApi` 新增 `registerElementCounter`、`removeElementCounter`、`doesElementCounter`、`getElementCounters(AozheElement)`、`getElementsCountering`、`getElementCounterMultiplier`、`getElementCounterMultiplierAgainst`、`getElementCounters()` 全表快照及克制/被克倍率常量；`AozheElement` 新增 `METAL`、`EARTH`、`WIND`。
- **自然精灵**：中立 3D 绿色球体生物（苔藓叶脉纹理 + 顶部摇摆嫩芽 + 暖光眼睛 + 环绕光点）；生命 60；默认自然元素；抗性自然 +90%、冰 −30%、火 −80%、地狱 −80%。不会主动攻击；受击后 2 秒冷却释放追踪绿色小球，命中/碰墙爆炸（半径 1.5 格，基础 6 点自然伤害，受目标抗性与元素克制影响）。主世界非寒冷群系稀有自然生成，另有生成蛋。
- **自然精灵掉落**（各自独立判定）：自然核心 0.5%；自然法杖 0.005%；绿芒套装随机一件 0.005%；自然之剑 0.005%。
- **自然核心**：升级自然系法术的必需品。奥秘台中每次升级自然元素法术消耗 1 个；既有自然系法术与自然爆均适用；奥秘台界面显示自然核心槽位与数量。
- **自然法杖**：全品质自带“自然祝福”20%（基础），槽位 0 预装自然爆。自然法术伤害/治疗/持续时间 ×(1 + 祝福%/100)；火/地狱元素法术伤害 ×0.5。
- **自然爆**：普通品质可无限升级；吟唱 0.5s、法力 33、冷却 3s；发射绿色小球，碰敌人/方块爆炸，半径 3 格 15 点自然元素伤害，射程 10 格，伤害封顶 150 亿；接入投射物词条、元素克制与指南图鉴。
- **自然之剑**：耐久 870；每次成功命中附带 6 点自然元素伤害（受抗性与克制缩放）；每次攻击 0.05% 概率恢复自身 10% 最大生命值。
- **绿芒套装**（护甲每件 +1，四件合计 4）：头盔耐久 940、胸甲 1200、护腿 955、靴子 850；单件使“自然祝福”额外 +5/+6/+2/+2 个百分点（全四件 35%）；四件套“自然力量”：自然元素伤害/治疗/持续时间额外 ×1.10。
- **公会核心模板**：所有公会成员均可打开公会核心——普通成员直接进入“核心模板”，会长在原控制中心底部通过“核心模板”按钮进入。模板只有两个功能：**退出公会**、**获得xxx公会勋章**。普通成员退出仅移出自己；会长退出会解散公会并移除核心。
- **xxx公会勋章**：物品 `aozhe:guild_medal`，xxx 为公会完整名字，显示为“<公会名>公会勋章”（如公会名“星辉”→“星辉公会勋章”）；公会改名会刷新在线成员持有勋章的名字。会长创建公会完毕自动获得一枚；其他成员可在核心模板领取（背包满则掉落）。只有该公会成员携带本公会勋章才能使用。
- **勋章界面**：①消耗 120 点法力传送到公会核心旁的安全位置（支持跨维度，法力不足/落点不可用不扣法力）；②向在线公会成员发起传送请求，对方打开勋章界面可接受/拒绝；接受后请求方传送到接受方身边（支持跨维度）。请求 60 秒过期；退会、被踢、解散、断线时自动清理请求并关闭界面。

### 调整
- **自然爆界面与说明**：G 键法术界面加入自然爆专属绿色样式、真实名称/分类/属性/效果说明（伤害、半径 3 格、射程 10 格、倍率与 150 亿上限）与专属 32×32 / 16×16 绿色小球图标，不再显示为“自定义法术”。
- **美术重绘**：自然之剑与绿芒四件套物品图标改用原版钻石剑/钻石盔甲重着色（翡翠绿 + 金色高光/叶徽），装备外观层改用原版钻石装备层重着色；自然法杖重绘为扭木藤蔓法杖+发光绿宝石；自然精灵改为苔藓叶脉贴图并增加嫩芽与眼睛。

### 修复
- **中立/模组生物无法被法术选中**：玩家法术统一目标判定，不再要求生物实现原版 `Enemy`；自然精灵与其他模组的中立/自定义 `LivingEntity` 均可被命中。落冰新增准星优先：20 格内瞄准且可见的生物优先，否则 `Enemy` 优先、其次其他 `Mob`、同级取最近；并修复火油、冰霜陷阱、冰锤/寒冰场、缠藤、雷矛雷链、闪光陷阱的玩家分支目标过滤。
- **冷却中仍能做拉弓动作**：新增 `ChantCancel` 服务端通知，拒绝使用时立即取消客户端本地拉弓/吟唱姿态并清空计时；进入世界与 Alt+滚轮切换法术槽时重发全部生效冷却，避免客户端缓存过期导致误拉弓。
- **元素抗性说明修正**：冰魔火/地狱抗性维持 −70%；按实际对立表火不克制冰，冰魔受到火/地狱均为 1.70×（此前文字说明有误，以游戏内元素表为准）。

### English changelog (for Modrinth)
**0.2.0 — 2026-12-20**

- Added the 15-element opposition chart (Metal, Earth and Wind added): counters deal x1.5, countered elements deal x0.75, neutral x1.0; shown as a live page in the in-game guide and exposed through new AozheApi element-counter methods.
- Added the neutral **Nature Spirit** (3D emerald orb, 60 HP, Nature +90%, Ice -30%, Fire/Hell -80%). When hurt it fires a homing green orb (6 Nature damage, 2s cooldown). Rare natural spawns and spawn egg. Drops: Nature Core 0.5%; Nature Staff / random Green Radiance piece / Nature Sword 0.005% each.
- Added **Nature Core** (required for upgrading Nature spells), **Nature Staff** (all qualities: Nature's Blessing 20%: Nature spell damage/healing/duration up, Fire/Hell damage -50%; pre-installed Nature Burst), **Nature Burst** (0.5s chant, 33 mana, 3s cooldown, 15 Nature damage in 3-block radius, 10-block range, upgradable, 15 billion cap), **Nature Sword** (870 durability, +6 Nature damage per hit, 0.05% chance to heal 10% max HP), and **Green Radiance armor set** (4 armor total, durability 940/1200/955/850, boosts Nature's Blessing by 5/6/2/2 percentage points; full set: Nature effects +10%).
- Added the **Guild Core Template** for all guild members: Leave Guild / Get <Guild Name> Guild Medal. Guild leaders receive a medal automatically on creating a guild and leave disbands the guild.
- Added **<Guild Name> Guild Medal** (guild-member only): open its UI to teleport beside the guild core for 120 mana, or send/accept/deny guild-member teleport requests (requester teleports to accepter; 60s expiry; cross-dimension supported).
- Nature Burst now has a proper built-in spell entry, icon and description in the wand spell screen. Redrew Nature Sword, Green Radiance armor icons/layers, Nature Staff and Nature Spirit art.
- Fixed player spells ignoring neutral / modded mobs that do not implement vanilla `Enemy` (Falling Ice now prefers the aimed target, then hostile mobs, then other mobs; fixed Fire Oil, Frost Trap, Ice Hammer, Vines, Thunder Spear chains, Flash Trap).
- Fixed being able to draw the bow while a spell is on cooldown (server `ChantCancel` packet + cooldown resync on join and slot switch).
- Open-source release: full source code is published under the MIT License at https://github.com/AASCVD/aozhe-level, and version 0.2.0 was uploaded to Modrinth and CurseForge.

---

## 0.1.0（2026-12-20，早期版本，已被 0.2.0 取代）

### 新增
- 初始发布：奥者等级/经验/自由属性点、21 法杖、23 法术（含稀有傻瓜蛋、史诗圣光炮、优秀圣光福照）、奥者祭坛/聚法台/奥秘台、强化怪物与战利品、公会领地/保护罩/核心、奥者指南书；Minecraft 26.3 Fabric，Java 25，Fabric API，中英文。

---

## 下次更新模板（复制到最上方填写）

## x.y.z（YYYY-MM-DD）

### 新增
- 

### 调整
- 

### 修复
- 

### English changelog
- 
