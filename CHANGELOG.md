# 奥者等级（自然等级）更新日志


---

## 0.4.40（2026-12-21，新增6个辅助功能法术，未同步远程，未发布）

### 新增辅助法术
- 羽落术 `aozhe:feather_fall`（优秀品质，吟唱16t/法力30/冷却200t）：自身与12格内队友缓降400t，防摔伤。
- 踏浪术 `aozhe:water_stride`（精良品质，吟唱24t/法力80/冷却1200t）：队伍水下呼吸2400t + 海豚迅捷800t。
- 工匠祝福 `aozhe:craftsman_blessing`（精良品质，吟唱20t/法力60/冷却1200t）：队伍急迫II 2400t，加速挖掘建造。
- 修复之雨 `aozhe:mending_rain`（精良品质，吟唱40t/法力150/冷却6000t）：修复自身四件盔甲+主副手可耐久装备，每件10%最大耐久。
- 矿脉感知 `aozhe:ore_sense`（优秀品质，吟唱20t/法力50/冷却1200t）：扫描周围12格矿石，粒子标记并回报数量与最近坐标。
- 灵视术 `aozhe:arcane_sight`（精良品质，吟唱24t/法力70/冷却1200t）：队伍夜视3600t，16格内生物发光240t。
- SpellRegistry注册6法术；SpellIcons扩展至33项并生成12张32/16图标；WandSpellScreen补齐样式/效果行；zh/en补齐名称/标签/属性/描述/施法消息/UI文本；全部 canBeMobCarried=false（不进怪物携带池）。
- 自检新增6法术注册/法力/怪物池排除断言，Aozhe selftest:294/294 passed。
- 构建：version=0.4.40；clean build并部署本地实例，打包release0.4.40。

---

## 0.4.39（2026-12-21，补全扩展API缺口：事件/词条池/法杖类型/VFX/怪物/公会/写入接口，未同步远程，未发布）

### 新增
- 写入接口：`AozheApi.setLevel/setExp/setAltarTier/setAttributePoints/addAttributePoints`。
- 随机词条池：`AozheApi.registerCustomAffix(AffixPool.MELEE/ARMOR/WAND,id,weight,minQualityOrdinal,defaultValue,attribute)`、`unregisterCustomAffix`、`getRegisteredCustomAffixIds`；`rollCustomAffixes` 接入近战/盔甲/法杖创建；自定义属性出现在 MeleeAffixPanel 侧栏与 tooltip。
- 外部法杖类型：`registerWandType(id, WandItem)`、`unregisterWandType`、`getRegisteredWandTypeIds`、`createRegisteredWand(id,quality,level,random)`。
- 事件API `AozheEventApi`：`onLevelUp/onAltarUpgrade/onSpellCast/onMeleeHit/onKill/onLootGenerate`，接入 AozheLevelService、AltarService、SpellCastManager、MeleeWeaponSystem、AozheEvents.afterDeath、initializeDropWeapon；异常隔离。
- 怪物API `AozheMobApi`：自定义Boss类型、击杀经验倍率、怪物刷新等级加成、读写怪物等级；`AozheMobLeveling.isBoss` 与 assignLevel、击杀经验结算接入。
- VFX API：`CustomVfxPayload` 网络包（clientboundPlay）、`AozheVfxApi.spawn(level,pos,id)` 64格广播；`AozheClientApi.registerSpellVfx(id, SpellVfxRenderer)` + AozheClientMod 接收回调 `onVfx(ClientLevel,x,y,z)`。
- 公会API：`setGuildShield/setGuildCore/setGuildHalfSize/setGuildAntiCheatById`。
- API.md 补齐0.4.39完整示例；自检新增自定义词条池随机roll+怪物Boss/经验倍率断言，Aozhe selftest:293/293 passed。
- 构建：version=0.4.39；clean build并部署本地实例，打包release0.4.39。

---

## 0.4.38（2026-12-21，新增其他模组自定义特殊属性API，未同步远程，未发布）

### 新增
- 新增 `api/CustomSpecialAttribute` 接口：`onEquippedTick`、`modifyIncomingDamage`、`modifyOutgoingDamage`、`modifySpellDamage`、`displayName`。
- `AozheWeaponApi` / `AozheApi` 新增 `registerSpecialAttribute`、`unregisterSpecialAttribute`、`addSpecialAttribute(stack,id,value)`、`removeSpecialAttribute`、`getSpecialAttributes`；数值存 CUSTOM_DATA `aozhe_custom_specials`，任意武器/盔甲可附着。
- 新增 `special/CustomSpecialAttributeRuntime`：装备栏+主手受击/近战/法术/每20t回调分发，异常隔离；`ArmorIncomingReductionMixin` 接入受击修改，`MeleeWeaponSystem.modifyOutgoingDamage` 接入近战修改，`AozheSpellContext.scaleDamageWithWand` 接入法术修改，`MeleeAffixRuntime.tick` 每20t触发 `onEquippedTick`；`ArmorQualityTooltip`/`MeleeWeaponTooltip` 自动显示 ◆ 自定义属性名（默认语言键 `aozhe_custom.<ns>.<path>`）。
- `API.md` 增加 CustomSpecialAttribute 注册/附着/回调/显示示例；自检新增注册→附着→读取→回调→移除→注销断言，`Aozhe selftest:292/292 passed`。
- 构建：version=0.4.38；clean build并部署本地实例，打包release0.4.38。

---

## 0.4.37（2026-12-21，新增外部模组武器接入等级体系注册API，未同步远程，未发布）

### 新增
- 新增 `api/AozheWeaponApi`：`registerMeleeWeapon(Identifier, Predicate<ItemStack>)` / `registerMeleeWeapon(Identifier, Item...)`、`unregisterMeleeWeapon`、`getRegisteredMeleeWeaponIds`、`initializeMelee(stack, random, sourceLevel, affinity)`、`initializeMeleeForPlayer(player, stack)`、`getMeleeData`、`reapplyMeleeAttributes`；盔甲自定义判定 `registerArmorType` 与 `initializeArmor` / `initializeArmorForPlayer`。
- `AozheApi` 门面同步暴露 `registerMeleeWeapon`、`unregisterMeleeWeapon`、`isMeleeWeapon`、`initializeMeleeWeapon`、`initializeMeleeWeaponForPlayer`、`getMeleeWeaponData`、`reapplyMeleeWeaponAttributes`、`registerArmorType`、`initializeArmor`、`initializeArmorForPlayer`。
- `MeleeWeaponSystem.isMeleeWeapon` 先查外部注册判定器（单判定器异常隔离），因此其他模组武器自动接入：合成台/拾取初始化、升级台、左侧词条面板、tooltip/光泽、攻击力属性写入与命中词条/元素伤害结算。`ArmorQualitySystem.isArmor` 支持 `registerArmorType`。
- `MeleeAffixRuntime.tick` 每20t扫描玩家背包：已注册但未初始化的近战武器按玩家等级自动生成品质/等级/词条/面板属性（外部武器与旧存档未初始化武器均生效）。
- 新增根目录 `API.md`：其他模组注册示例（谓词/Item列表/手动初始化/改等级品质后重写属性/盔甲/法杖说明）。
- 自检新增外部武器注册流程断言：注册STICK谓词→识别→初始化→属性写入→取消注册恢复，Aozhe selftest:291/291 passed。
- 构建：version=0.4.37；clean build并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.36备份.bak），生成release0.4.37包。

---

## 0.4.36（2026-12-21，盔甲新增大数值带负作用特殊属性8条，共56条，未同步远程，未发布）

### 新增
- 盔甲特殊词条48→56条：SPECIALS追加8条常驻大数值负作用词条（id49..56），正面与负面同时作为该件装备属性修饰符生效，不触发冷却；同类只按各件自身效果叠加，正常每件词条数仍由品质决定0~8条。
- 8条：重甲契约(护甲+3/移速-6%)、铁咒重铠(护甲+5/移速-10%)、泰坦之心(最大生命+8/移速-4%)、玻璃大炮(攻击伤害+4/最大生命-4/护甲-1)、狂战之怒(攻击速度+6%/护甲-2)、迅捷脆壳(移速+8%/最大生命-4)、血族契约(最大生命+6/护甲-2)、破釜烈焰(攻击伤害+5/护甲-3)。
- ArmorQualitySystem.applyAttributes扫描本件passive_词条：tradeArmor并入finalArmor(最低0)，tradeHealth并入MAX_HEALTH，tradeSpeed并入MOVEMENT_SPEED，另写ATTACK_DAMAGE/ATTACK_SPEED，全部按部位唯一修饰符ID；onPlayerHurt跳过passive_词条。zh/en新增8条名称与描述；指南书更新“装备特殊词条（56条）”。
- selftest更新：SPECIALS24/AFFIX_COUNT56/AFFIXES56/testarmor全56条；新增重甲契约校验(无品质钻石胸甲护甲8+3=11、移速基准1.0×0.94)；Aozhe selftest:290/290 passed。
- 构建：version=0.4.36；clean build并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.35备份.bak）。

---

## 0.4.35（2026-12-21，盔甲品质/等级额外乘算减伤，解决远区高伤生存，未同步远程，未发布）

### 新增
- 原版护甲公式单次高伤时有效护甲会跌到 armor/5、且ARMOR上限30/韧性上限20，远区高等级怪单次几百伤害时减伤很低。新增高品质/高等级盔甲的额外乘算减伤（乘在原版护甲结算之后，不下调原版公式）：
  - 品质减伤(每件)：普通0 / 优秀2% / 精良4% / 稀有6% / 史诗8% / 传说11% / 神话14% / 传奇18%。
  - 等级减伤(每件渐近)：8%×(1-1/(1+0.03×(Lv-1)))，Lv30约+3.68%，Lv700约+7.60%，渐近上限+8%。
  - 四件合计上限50%。与护甲公式80%上限叠乘后最高约90%总减伤（1-0.2×0.5），且不减免BYPASSES_ARMOR类型伤害（虚空/溺水/中毒/凋零/摔落等）。
- 新增ArmorIncomingReductionMixin(LivingEntity.hurtServer入口ModifyVariable amount)：仅对ServerPlayer且非无视护甲伤害乘以(1-减伤)；已注册aozhe.mixins.json mixins。
- ArmorQualitySystem新增levelDamageReductionPercent/pieceDamageReductionPercent/damageReductionFraction；ArmorQualityTooltip显示“额外减伤：X%（四件上限50%）”；指南书装备页补充品质/等级减伤表与叠乘说明；zh/en新增tooltip.aozhe.armor.dr。
- 自检新增传奇Lv30单件减伤≈21.72%、四件>50%上限断言；Aozhe selftest:289/289 passed（含新mixin服务端加载）。
- 构建：version=0.4.35；clean build并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.34备份.bak）。

---

## 0.4.34（2026-12-21，修复四件护甲共用同一修饰符ID导致护甲值覆盖/脱一件整套消失，未同步远程，未发布）

### 修复
- 根因：ArmorQualitySystem.applyAttributes给四个部位都写同一个修饰符ID（aozhe:armor_quality_armor / toughness / health / knockback / speed）。原版AttributeInstance按修饰符ID存Map，多件同ID互相覆盖：只有一件生效，脱下一件时移除该ID会把剩余护甲的加成一起清掉，护甲条直接消失；再装上数值也不对。
- 修复：按部位生成唯一ID：armor_quality_armor_head/chest/legs/feet、armor_quality_toughness_*、armor_quality_health_*、armor_quality_knockback_*、armor_quality_speed_*；四件加成正确累加，脱下只移除该件。旧存档装备由服务端每20t刷新属性组件自动换成新ID。
- 自检新增四件套校验：四个ARMOR修饰符ID互不相同(size==4)，传奇Lv30全词条四件套总护甲=基础20×1.2+4×(0.279+0.5)=27.116<30；Aozhe selftest:289/289 passed。
- 构建：version=0.4.34；clean build并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.33备份.bak）。

---

## 0.4.33（2026-12-21，护甲条恢复原版绘制仅修正位置，未同步远程，未发布）

### 修复
- 按用户要求护甲条不再自绘：HudMixin的extractArmor Redirect在maxHealth>20时改为直接调用@Shadow原版extractArmor(graphics,player,baseY,rows,rowHeight,startX)，仅把rows参数由多排心行数改为1；原版内部y=baseY-(rows-1)*rowHeight-10=height-49，位于RPG单排心正上方且图标/半甲/空甲/抖动等全部由原版绘制；maxHealth<=20原样调用。
- 构建：version=0.4.33；clean build + selftest；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.32备份.bak）。

---

## 0.4.32（2026-12-21，修复盔甲条位置错乱 + 盔甲属性超过原版上限重平衡，未同步远程，未发布）

### 修复
- 护甲条跑到屏幕中央：原版Hud.extractPlayerHealth按多排红心计算盔甲条y，RPG血条只画一排但原版仍把盔甲条抬高几十行。HudMixin新增extractArmor调用Redirect：maxHealth>20时不调用原版盔甲条，改在快捷栏左上RPG心形正上方(y=height-49)固定画10个护甲图标(full/half/empty)，maxHealth<=20原样调用原版；生命数值文字上移到heartY-20避让。
- 满钻石套护甲显示/属性未满：原版ARMOR属性RangedAttribute上限30、韧性上限20；旧公式(基础+等级+词条)×品质1.5导致测试套总护甲61.7、韧性47被硬截断浪费。重新平衡：
  - 品质只乘基础护甲：优秀+3%/韧性+0.1、精良+6%/+0.2、稀有+9%/+0.3、史诗+12%/+0.5、传说+15%/+0.8、神话+18%/+1.2、传奇+20%/+1.6。
  - 等级成长渐近上限降为每件护甲+0.6、韧性+0.2（Lv30约+0.279/+0.093）。
  - 32条属性词条上限减半级：护甲+0.5、韧性+0.3、生命+1、抗击退+7.5%、移速+1%、元素抗性+1%、荆棘0.5；描述zh/en同步更新；16条特殊效果不变。
  - 满传奇Lv30全词条钻石四件套总护甲=20×1.2+4×0.279+4×0.5≈27.12<30，总韧性=8+6.4+4×0.093+4×0.3≈15.97<20，不再被截断；护甲条10图标全满。
- ArmorQualitySystem.applyAttributes改为组件不等才写入；服务端每20t对已初始化盔甲刷新属性/耐久，旧存档盔甲自动套用新平衡。
- selftest更新期望：传奇Lv30胸甲护甲=8×1.2+lv30护甲成长+0.5、韧性=2+1.6+lv30韧性成长+0.3、生命+1.0、击退+0.075、耐久3425；288/288 passed。
- 构建：version=0.4.32；clean build并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.31备份.bak）。

---

## 0.4.31（2026-12-21，新增 /aozhe testarmor 特殊盔甲生成命令，未同步远程，未发布）

### 新增
- ArmorQualitySystem.createTestArmor(ItemStack)：指定盔甲生成传奇(RELIC)品质、Lv.30、全部48条词条(32属性+16特殊效果)、金色名称“特殊<原名>”并应用属性/耐久/品质光泽。
- 新命令 `/aozhe testarmor`（OP等级2）：给予玩家一整套测试特殊盔甲——特殊钻石头盔/胸甲/护腿/靴子；背包满则掉落在脚下；物品名/转译消息zh/en新增。
- 自检新增testarmor断言(传奇/Lv30/48词条/名称特殊钻石靴子)；Aozhe selftest:288/288 passed。
- 构建：version=0.4.31；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.30备份为.bak）。

---

## 0.4.30（2026-12-21，盔甲品质/等级影响耐久上限，未同步远程，未发布）

### 新增
- 品质附加耐久：普通+0 / 优秀+400 / 精良+800 / 稀有+1200 / 史诗+1600 / 传说+2000 / 神话+2400 / 传奇+2800。
- 装备等级每1级额外+0.1%耐久（Lv.1为0%，Lv.N=0.1%×(N-1)，乘算在（基础耐久+品质附加）之上，不设等级上限）：maxDurability=round((base+qualityBonus)*(1+0.001*(level-1)))。
- ArmorQualitySystem.applyDurability写入DataComponents.MAX_DAMAGE并在applyAttributes末尾调用；服务端每20t扫描背包对已初始化盔甲刷新耐久上限（旧存档自动补），当前损伤保留，超过新上限才钳制；升级台升级后立即刷新。
- ArmorQualityTooltip新增“耐久：当前/上限（品质 +X，等级 +Y%）”行；指南书装备页补充品质耐久表与等级公式；zh/en新增tooltip.aozhe.armor.durability。
- 自检：传奇Lv30钻石胸甲耐久=round((基础528+2800)*1.029)=3425断言（26.3原版胸甲基础耐久以运行时读取为准），原有属性/词条/光泽校验保留；Aozhe selftest:287/287 passed。
- 构建：version=0.4.30；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.29备份为.bak）。

---

## 0.4.29（2026-12-21，盔甲新增16条元素反击/小技能型特殊属性，未同步远程，未发布）

### 新增
- 盔甲特殊词条32→48条：新增16条特殊效果词条（ArmorQualitySystem.SPECIALS），与原32条属性词条共用随机池，每件词条数按品质仍为0~8，同类多件只触发一次，按玩家独立冷却；数值均低倍率+概率+冷却防超模。
- 16条：余烬反震(受击20%对攻击者2点火焰伤害 CD6s)、霜甲(25%缓慢I 1.5s CD8s)、静电回击(15%1点雷伤+轻击退 CD5s)、毒雾护体(15%中毒3s CD8s)、暗影帷幕(20%自身速度I 1.5s CD12s)、圣光护盾(20%吸收3s CD15s)、自然愈合(12%回复1生命 CD6s)、水幕(20%熄灭自身火焰 CD5s)、大地根缚(15%缓慢II 2s CD10s)、风行(20%跳跃提升I 3s CD12s)、金铁棘(25%攻击者1点伤害 CD4s)、死亡印记(12%凋零2s CD10s)、腐化侵蚀(15%虚弱3s CD10s)、净化微光(15%移除自身1个负面效果 CD15s)、地狱余烬(20%点燃攻击者2s CD8s)、天堂恩泽(生命<30%受击10%再生I 3s CD20s)。
- ArmorQualitySystem.onPlayerHurt扩展：按穿戴四件装备去重收集词条，概率+冷却判定，元素伤害走indirectMagic并清攻击者受击冷却，状态/治疗/护盾/清火/净化按类型结算，成功后写冷却；AozheEvents断线清理冷却；指南书/侧栏自动读取新词条名与说明，zh/en新增16条文案；指南书说明改为共48条(32属性+16特殊)。
- 自检更新：STAT_AFFIX_COUNT32/SPECIALS16/AFFIX_COUNT48断言，传奇Lv30胸甲属性校验保持；Aozhe selftest:287/287 passed。
- 构建：version=0.4.29；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.28备份为.bak）。

---

## 0.4.28（2026-12-21，盔甲取消等级硬上限改为递减渐近成长，未同步远程，未发布）

### 调整
- 盔甲等级取消Lv.30硬上限：Lv.1起无上限，升级台可持续消耗以太石升级；取消“已达最高等级”拦截。
- 防超模：每级成长由固定线性改为递减渐近：levelArmorBonus=6*(1-1/(1+0.03*(Lv-1)))，levelToughnessBonus=1.2*(1-1/(1+0.03*(Lv-1)))；单件护甲加成最多逼近+6、韧性最多逼近+1.2，永远无法突破；Lv30约+2.79护甲/+0.56韧性，Lv100约+4.50/+0.90，Lv100000<上限6/1.2。
- get/save/roll移除等级上限钳制；指南书等级说明更新；selftest加入无上限断言(level100000成长>lv30且<6.0001，lv31>lv30)并改为按公式计算Lv30期望；Aozhe selftest:287/287 passed。
- 构建：version=0.4.28；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.27备份为.bak）。

---

## 0.4.27（2026-12-21，盔甲装备品质+等级+32条特殊词条系统，未同步远程，未发布）

### 新增
- 新增 armor/ArmorQualitySystem：全部头盔/胸甲/护腿/靴子（含模组盔甲）在合成台取出或进入玩家背包时随机初始化品质/等级/词条；品质8档与原概率一致(普通75.4478%→传奇0.0002%)。
- 品质加成：优秀护甲+5%；精良+10%/韧性+0.5；稀有+15%/+1；史诗+22%/+2；传说+30%/+3；神话+40%/+5；传奇+50%/+8。
- 装备等级Lv.1~30：每级护甲+0.10、韧性+0.02（满级+2.9护甲/+0.58韧性），在近战武器升级台可与武器共用规则消耗以太石升级（Lv.1-5需1颗，每5级+1颗），到30级提示已满。稀有及以上等级同步玩家等级，其余50%同步/否则玩家等级-5，上限30。
- 32条防御向特殊词条（7族，同类只取最高阶，单件上限）：护甲强化I-V(+0.5/阶,上限+2.5)、韧性强化I-V(+0.25/阶,上限+1.25)、生命强化I-V(+0.5/阶,上限+2.5)、抗击退I-V(+2%/阶,上限+10%)、轻盈I-IV(+0.5%/阶,上限+2%移速)、元素抗性I-IV(-0.5%/阶,上限-2%元素伤害)、荆棘反伤I-IV(+0.25/阶,上限1点)。每件词条数按品质0~8条，全套满配总共也仅+10护甲左右/8%元素抗性/4点反伤，防止超模。
- 词条属性写入装备 ATTRIBUTE_MODIFIERS(护甲/韧性/最大生命/击退抗性/移速)；元素抗性接入 ElementResistanceRegistry.modifyDamage；荆棘接入 AozheEvents 玩家受击对非玩家攻击者反弹；品质光泽接入 QualityGlint(非普通发光)。
- 客户端：ArmorQualityTooltip显示品质、装备等级、品质加成、词条条数；MeleeAffixPanel新增装备分支，悬浮装备在侧栏逐条显示词条名+效果说明（与剑/法杖一致）；指南书新增“装备特殊词条（32条）”页列出品质/等级/各族上限及全部32条说明。
- 自检：传奇Lv30满族钻石胸甲校验：护甲=20.1=(8+2.9+2.5)*1.5、韧性=11.83=2+8+0.58+1.25、生命+2.5、击退抗性+0.10、32条/7族cap正确、品质光泽开启；Aozhe selftest:287/287 passed。
- 构建：version=0.4.27；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.26备份为.bak）。

---

## 0.4.26（2026-12-21，修复词条侧栏与tooltip重叠/半透明，未同步远程，未发布）

### 修复
- 截图侧栏与特殊法杖tooltip互相覆盖、背景透出tooltip文字：旧逻辑计算tooltip尺寸后若左右都放不下就贴屏幕右边，直接压在tooltip上；且afterForeground先于原版tooltip绘制，背景alpha240半透明并被tooltip盖住。
- MeleeAffixPanel定位重写：按原版DefaultTooltipPositioner规则估算tooltip真实bounds(tx=mouseX+12,超界则mouseX-24-width,ty=mouseY-12,底超界则height-th-6，宽=最长行+16,高=行数×行高+10)；比较tooltip左右真实剩余空间，选更宽一侧，侧栏宽度=min(360,该侧空间)（最小100），只在tooltip旁边显示，不再贴边压住tooltip；空间变窄时说明自动换行更多。
- 面板背景改为完全不透明0xFF120B22、边框0xFF8A6BE0；高度上限280。
- 构建：version=0.4.26；clean build + selftest；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.25备份.bak）。

---

## 0.4.25（2026-12-21，词条侧栏显示具体效果说明，剑/法杖统一，未同步远程，未发布）

### 调整
- 用户反馈侧栏只有名称+数值看不出加成。MeleeAffixPanel重写为带说明的两行式列表：每条先显示名称行（近战[T阶]名称绿色 / 法杖名称+数值青色），下一行缩进显示灰色具体效果说明，按面板宽度自动换行，条目之间空一行；面板宽度上限400、高度上限300，滚轮滚动/滚动条保留；页脚改为“显示第 a-b 行 / 共N行”。
- 近战说明来自 MeleeAffixText.describe(def)（全部200条已有）；法杖说明来自 wand_attr.aozhe.<id>.desc（原23条+扩展177条已有，本次补齐旧版6条 spell_power/mana_cost/cooldown/cast_speed/heal/blade 的zh/en说明）。
- 构建：version=0.4.25；clean build + selftest；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.24备份.bak）。

---

## 0.4.24（2026-12-21，法杖词条显示与近战一致：左侧滚动面板，未同步远程，未发布）

### 调整
- MeleeAffixPanel泛化为近战武器/法杖共用：法杖悬浮时同样在原版tooltip旁显示独立词条面板（右侧不足自动切左/贴边），逐条列出全部法杖特殊词条“名称 +数值%”，标题“法杖词条（共N条）”，滚轮翻页+滚动条+底部范围；普通/空词条不显示。
- WandItem tooltip删除特殊词条逐条/族概览列表（与近战剑一致，只保留左侧面板）；tooltip不再因200词条超屏。新增 tooltip.aozhe.wand.panel_title zh/en。
- 指南书：0.4.23已加入原23条页+12个扩展族页（每页逐阶列出全部177条扩展词条名称/默认数值/说明/族上限）+专属与旧版页；共200条全部在指南书可查。
- 构建：version=0.4.24；clean build + selftest；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.23备份.bak）。

---

## 0.4.23（2026-12-21，法杖特殊词条扩展至200条，未同步远程，未发布）

### 新增
- 法杖特殊词条随机池 23 → 200 条：保留原有23条，新增177条扩展词条（12个数值族，按阶位I~XV命名，除枯竭增幅XII阶外其余15阶）。
- 12族与单族上限（同类多阶只取最高阶生效，绝不按200条求和，防超模）：奥术增幅(全法术伤害+0.5%/阶,上限+7.5%)、治愈增幅(治疗/护盾+0.5%/阶,上限+7.5%)、持久咏唱(持续+0.6%/阶,上限+9%)、广域咏唱(范围+0.5%/阶,上限+7.5%)、奥术冷却(冷却-0.4%/阶,上限-6%)、奥术省蓝(法力消耗-0.5%/阶,上限-7.5%)、奥术蓄力(吟唱速度+0.7%/阶,上限+10.5%)、奥术投射(投射物速度+0.8%/阶,上限+12%)、背水增幅(HP<40%法伤+0.6%/阶,上限+9%)、旺盛增幅(HP>70%法伤/治疗/持续+0.5%/阶,上限+7.5%)、奥术击杀回蓝(法杖击杀回最大法力0.08%/阶,上限1.2%)、枯竭增幅(法力<20%法伤+0.6%/阶,12阶,上限+7.2%)。
- 实装：WandSpecialAttr.POOL=200 (BASE_COUNT23/EXTENDED_COUNT177/TOTAL_COUNT200) 程序化生成ID `xa_<family>_<tier>`，defaultValue按阶计算；SpecialAttrEngine新增 extendedValue(data/attrs,family,cap) 取最高阶并钳制上限，prepareCast结算伤害/治疗/持续/范围/冷却/投射速度/低血/高血/低蓝，manaCostFactor接入省蓝族，击杀回蓝接入onProjectileHitResolved；SpellCastManager.requiredChantTicks接入蓄力族；WandSpellScreen法力/冷却预览同步；WandItem tooltip词条>24时显示总数+12族最高阶概览避免超屏。
- 指南书：原23条页保留；新增12页扩展族词条（每阶名称/默认数值/说明/族上限）；专属与旧版页保留。zh/en 语言新增177条词条名/描述、12族名称/描述及汇总标题。
- `/aozhe testwand` 现给予全部200条特殊词条；测试文案更新。
- 自检：testwand断言200条齐全、value>0、12族cap在all-200法杖上分别等于7.5/7.5/9/7.5/6/7.5/10.5/12/9/7.5/1.2/7.2；Aozhe selftest:286/286 passed。
- 构建：version=0.4.23；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.22备份为.bak）。

---

## 0.4.22（2026-12-21，修复RPG血条导致饥饿条消失，未同步远程，未发布）

### 修复
- 0.4.21在extractPlayerHealth HEAD整体cancel，连原版同方法内的护甲条、饥饿条extractFood、坐骑生命一起取消，截图只剩心形+经验条、饥饿条消失。
- HudMixin改为@Redirect仅重定向extractPlayerHealth内部对extractHearts(...)的调用：maxHealth<=20调用@Shadow原版extractHearts；>20才用RPG单排10颗心；原版护甲/饥饿/坐骑生命/经验条全部照常绘制。
- 客户端离线runClient验证新Redirect注入成功（无Mixin报错/无新crash到ResourceManager reload阶段）。
- 构建：version=0.4.22；clean build + selftest 286/286；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.21备份.bak）。

---

## 0.4.21（2026-12-21，原版血条改为RPG式单排10颗心，未同步远程，未发布）

### 调整
- HudMixin直接替换原版Hud.extractPlayerHealth：maxHealth>20时取消原版多排心形，改为RPG式单排10颗心（原版快捷栏左上位置，每颗=最大生命/10，支持满心/半心/空容器，比例缩放），中毒/凋零沿用原版status心形贴图；吸收护盾改心形下方金色细条；上方一行小字显示当前/最大生命（有护盾追加护盾值）；maxHealth<=20仍保持原版红心。
- 取代0.4.20的独立矩形血条，统一使用原版hud/heart/*精灵与RenderPipelines.GUI_TEXTURED绘制。
- 构建：version=0.4.21；clean build + selftest；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.20备份.bak）。

---

## 0.4.20（2026-12-21，高生命上限紧凑血条，未同步远程，未发布）

### 新增
- 截图 Lv698 最大生命718导致原版HUD排出36排红心+吸收黑心遮挡视野；新增 client mixin HudMixin 注入 Hud.extractPlayerHealth HEAD：玩家最大生命>40时取消原版成排心形，改画单条紧凑血条（位于快捷栏左上方，80x7像素，红底+高光+25%刻度，金色细条显示吸收护盾，上方文字“生命 当前/最大”或“生命 当前/最大 +护盾护盾”）。
- 最大生命<=40（20心以内）保持原版心形显示；新增 lang hud.aozhe.compact_health / compact_health_absorb（zh/en）。
- 构建：version=0.4.20；clean build + selftest；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.19备份.bak）。

---

## 0.4.19（2026-12-21，品质分色自定义光泽，未同步远程，未发布）

### 新增
- 不再只共用原版紫色附魔光泽：新增7张品质着色Glint纹理 assets/aozhe/textures/misc/glint/tier1..7.png（基于原版128x128旋涡图案按亮度重着色）：优秀=绿、精良=青、稀有=蓝、史诗=紫、传说=金、神话=红、传奇=彩虹渐变。
- QualityGlintRender：复制原版 ITEM_CUTOUT_GLINT 的 RenderSetup（Sampler0=物品图集、GlintSampler=品质纹理、GLINT_TEXTURING、useLightmap/useOverlay/affectsCrumbling/AFFECTS_OUTLINE），通过 RenderTypeAccessor 调用原版 RenderType.create 生成缓存的自定义RenderType；普通品质仍不发光。
- 渲染链路注入：QualityGlint.tierOf(stack)读取品质档位(0..7)；ItemModelResolverMixin在updateForLiving/NonLiving/TopItem返回时把档位写入ItemStackRenderStateMixin新增字段；ItemStackLayerRenderStateMixin.submit用ThreadLocal把档位传给同步创建的Submit；ItemFeatureRendererSubmitMixin在Submit构造时捕获档位；ItemFeatureRendererMixin在prepareMainSubmit重定向BakedQuad.MaterialInfo.itemGlintRenderType()返回对应品质的自定义RenderType。
- 客户端测试：离线runClient -x downloadAssets --offline成功通过Mixin加载与游戏初始化到字体/Realms阶段（无Mixin注入错误、无崩溃；开发缓存缺资源对象导致资源重载报错，非模组问题）；未完成实机目视渲染验证。
- 自检保持 286/286 passed。
- 构建：version=0.4.19；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.18备份为.bak）。

---

## 0.4.18（2026-12-21，品质系统原版附魔光泽特效，未同步远程，未发布）

### 新增
- 原版附魔光泽实现核对：ItemStack.hasFoil() 优先返回 ENCHANTMENT_GLINT_OVERRIDE（Boolean组件），否则调用 Item.isFoil(stack)；CuboidItemModelWrapper/SpecialModelWrapper 据 hasFoil 设置 LayerRenderState.FoilType.STANDARD；ItemFeatureRenderer 用 GLINT 渲染管线叠加 enchanted_glint_item 纹理与 GlintAlpha 流动。
- 新增 com.zeroday.aozhe.item.QualityGlint：品质高于“普通(COMMON)”的近战武器与法杖（优秀/精良/稀有/史诗/传说/神话/传奇）写入 DataComponents.ENCHANTMENT_GLINT_OVERRIDE=true，直接复用原版附魔光泽；普通品质不写入覆盖，保留原版附魔自身光泽。
- 自动刷新：MeleeWeaponSystem.applyAttributes末尾、WandComponents.set、客户端ItemTooltipCallback悬浮时、服务端每20t背包扫描调用QualityGlint.refresh，新老物品都会补上光泽；仅非普通品质生效。
- 自检新增品质光泽断言：testsword/testwand设置覆盖，普通铁剑与未初始化普通物品不设置；Aozhe selftest:286/286 passed。
- 构建：version=0.4.18；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.17备份为.bak）。

---

## 0.4.17（2026-12-21，修复退出重进血量被补满，未同步远程，未发布）

### 修复
- 退出重进血量变满：旧applyAttributes在上限提高时把 `(新上限-旧上限)` 加到当前生命，重进时旧上限为原版20、新上限718，当前20被补到718形成免费满血。
- 生命/攻击/移速修饰符改用 `addOrReplacePermanentModifier` 永久修饰符：随玩家NBT保存并在读档时先于Health加载，角色带着真实剩余生命值读档（如300/718不会变满）；旧存档/重生时自动升级为永久修饰符。
- applyAttributes移除按上限差额补血，仅钳制超上限生命；死亡重生下一tick仍会回满（正常重生）；管理员 `/aozhe setlevel` 与 `/aozhe addlevels`（正数）会主动回满生命。
- 构建：version=0.4.17；clean build + selftest；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.16备份.bak）。

---

## 0.4.16（2026-12-21，修复死亡重生后奥者生命上限加成丢失，未同步远程，未发布）

### 修复
- 截图Lv698/祭坛7000阶/法力4.12K/105K但死亡重生后只有原版10颗心：重生瞬间原版重置属性/生命，AFTER_RESPAWN里的applyAttributes执行时新玩家奥者数据尚未完成copyOnDeath复制或随后被原版覆盖，导致奥者生命修饰符丢失。
- AozheLevelService新增 ensureAttributes(player)：检查MAX_HEALTH上的aozhe:level_health修饰符是否存在且数值等于maxHealthBonus(data)，不一致则applyAttributes重算。
- AozheEvents.AFTER_RESPAWN 保留立即apply/sync，并通过 server.execute 下一tick在玩家存活时再次applyAttributes、setHealth(getMaxHealth())并sync；END_SERVER_TICK每20t对在线玩家调用ensureAttributes自愈。生命/攻击/移速/法力上限加成在重生或维度切换后不再退回原版20血。
- 构建：version=0.4.16；clean build + selftest；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.15备份.bak）。

---

## 0.4.15（2026-12-21，/aozhe setlevel 归一化经验与法力，未同步远程，未发布）

### 修复
- `/aozhe setlevel <level>` 之前只改等级，旧经验与当前法力原样保留；Lv700 截图出现 273K/245B 经验与 37/1.65K 法力即源于此。setLevel 现在归零经验并补满法力后 applyAttributes/sync；`/aozhe addlevels <正数>` 同样归零经验并补满法力，降级时若旧经验超过新等级需求则归零。
- 截图其余数值核对为设计内：Lv700 处于经验曲线 651..850 段指数3.3，expToNext=floor(100*700^3.3)=244,806,831,005≈245B；祭坛0阶时法力上限=baseMana150 + min(700*150, initialCap1500+0*150)=1650=1.65K；生命/力量同样受祭坛阶数上限约束。需要用 `/aozhe settier <阶>` 提升祭坛阶数解锁更高上限（或调整配置）。
- 构建：version=0.4.15；clean build + selftest 285/285；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.14备份.bak）。

---

## 0.4.14（2026-12-21，指南书补法杖词条 + /aozhe testwand 特殊法杖，未同步远程，未发布）

### 新增
- 指南书补充法杖词条：
  - “法杖特殊词条（23/23）”页：列出全部23条新版随机池词条（名称、默认数值、完整效果说明），说明法杖品质与法术强度/法力降低出现规则。
  - “法杖专属与旧版词条”页：极冰法杖专属“冰冰冰”、自然法杖专属“自然祝福”说明；旧版6条（法术强度/法力消耗/冷却缩减/施法速度/治疗加成/剑刃伤害）旧存档兼容说明。
- `/aozhe testwand`（OP等级2）：给执行玩家“特殊法杖”——创世法杖底材(wand_20)、金色名称“特殊法杖”、Lv.700固定、传奇(TRANSCENDENT)品质、10/10法术槽并预装前10个已注册法术、hasSpellPower/manaCostReduction均为true（Lv.700达到70%/60%上限）、全部23条新版特殊属性取默认值。背包满掉落。
- 自检：MeleeWeaponSelfCheck 新增 testwand 断言（名称特殊法杖、品质ordinal7、Lv700、10槽装满、23条特殊属性齐全无重复、双基础属性true）；Aozhe selftest:285/285 passed。
- 构建：version=0.4.14；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.13备份为.bak）。

---

## 0.4.13（2026-12-21，修复大量词条追加伤害被受击冷却吞掉 + 全主动词条强制审计，未同步远程，未发布）

### 修复
- **根因（部分词条没效果）**：Minecraft 26.3 的 LivingEntity 受击冷却字段是 `damageCooldownTime`（不是旧版 invulnerableTime）。主攻击命中后目标 damageCooldownTime>0，词条在 AFTER_DAMAGE 里追加的元素伤害/凋零等全部被冷却拦截，只有第一个技能可能生效。此前只清 invulnerableTime 无效。
- MeleeAffixRuntime.dealElementDamage 与 GiantBullEntity.performChargeHit（含和平难度 fallback）现在同时清空 `damageCooldownTime=0` 再 hurtServer，失败时恢复原值；词条附加元素伤害、多个词条同时触发、范围伤害与巨牛冲撞不再被受击冷却吞掉。
- 补齐遗漏效果：DEAL_DAMAGE 中 死亡·灵魂收割者 击杀回复3点生命、金·点金术 击杀额外获得经验；ALL_VULN 死神印记目标受伤+5% 现在也作用于主物理/元素攻击；ELEMENT_VULN 暗影侵蚀作用于同元素主攻击；XP_SELF/KILL_XP 对无网络连接测试假玩家加守卫但不影响真实玩家。
- 自检升级为**逐条强制审计**：MeleeWeaponSelfCheck 对全部200条中除被动/击杀外的117条主动命中词条逐条绕过概率/冷却执行（每条前重置假人满血与受击冷却），断言全部有效执行无空实现；并保留测试剑面板125.92、20类词条执行、假人掉血等断言。Aozhe selftest:284/284 passed。
- 构建：version=0.4.13；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.12备份为.bak）。

---

## 0.4.12（2026-12-21，近战武器玩家等级使用限制，未同步远程，未发布）

### 新增
- 近战武器等级限制：`MeleeWeaponSystem.meetsLevelRequirement(weaponLevel, playerLevel)` 要求 `weaponLevel <= max(1, playerLevel)`；武器等级高于玩家奥者等级时无法使用（玩家0级仍允许Lv.1基础武器）。
- 低于要求时：`modifyOutgoingDamage` 直接返回0伤害，动作栏每20t节流提示“武器等级 Lv.X 高于你的奥者等级 Lv.Y，无法使用！”；`MeleeAffixRuntime.onHit/onKill` 同样跳过，不触发任何词条/击杀效果。玩家等级读取 `AozheLevelService.data(player).level`。
- Tooltip新增红色“使用要求：奥者等级 Lv.X（低于此刻无法造成伤害与触发词条）”；zh/en新增 tooltip.aozhe.melee.requirement 与 message.aozhe.melee.level_too_low。
- 自检：新增等级限制纯断言（Lv10可用13/10级、9级不可用；玩家0级可Lv1不可Lv2）；运行时测试假玩家设为15级以通过测试剑；Aozhe selftest:283/283 passed。
- 构建：version=0.4.12；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.11备份为.bak）。

---

## 0.4.11（2026-12-21，取消原版武器面板内的词条概览 + 旧武器属性自动刷新，未同步远程，未发布）

### 调整
- 原版武器 tooltip 不再显示“词条：共N条（按元素分组概览）”及任何词条分组行；特殊词条统一只在左侧独立面板 MeleeAffixPanel（滚轮翻页完整列表）显示。原版 tooltip 保留：等级、品质、品质加成、元素攻击/全元素、元素祝福。
- 旧存档武器属性自动刷新：客户端 ItemTooltipCallback 在悬浮未刷新武器时立即 applyAttributes；服务端 MeleeAffixRuntime.tick 每20t扫描在线玩家背包，为已初始化但 attributesApplied=false 的近战武器补写面板属性（使用 Item.BASE_ATTACK_DAMAGE_ID），修复旧测试剑仍残留自定义修饰符ID导致蓝色“+124.92 攻击伤害”的问题；新建武器面板应为绿色总攻击力125.92。
- 构建：version=0.4.11；clean build + selftest 282/282；部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.10备份.bak）。

---

## 0.4.10（2026-12-21，攻击力绿色面板修复 + 词条侧栏面板 + 指南书全部词条，未同步远程，未发布）

### 调整
- 攻击力面板变回绿色：applyAttributes 合并主手 ATTACK_DAMAGE 时改用原版 `Item.BASE_ATTACK_DAMAGE_ID`（原版主手基础攻击修饰符ID），不再自定义ID；工具提示按原版绿色样式显示总攻击力（如125.92）。MeleeWeaponData 新增 attributesApplied 持久化标记，用于区分已写入面板属性的武器与旧存档武器，避免旧武器首次命中补写后重复判定。
- 悬浮武器特殊词条侧栏：新增 client/MeleeAffixPanel，在所有容器界面（背包/创造背包/箱子/模组容器）悬浮带词条的近战武器时，在原版武器 tooltip 右侧（空间不足自动切到左侧，屏幕不够时贴边）显示独立词条面板；逐条列出全部词条 [T1] 名称，标题显示总数，底部显示“显示 a-b / 共N条”，支持鼠标滚轮在面板上翻页与滚动条；普通武器/无词条不显示。ContainerScreenAccessor 新增 hoveredSlot 访问器；AozheClientMod 注册。
- 指南书全部特殊词条：GuideBookScreen.buildPages 新增1页“近战武器规则”（适用/等级/升级台/品质概率与加成/元素替换/词条总数） + 15页各元素（每页13条，T1~T5名称+效果说明）+1页通用（5条）；新增 MeleeAffixText.describe 根据 MeleeAffix 数据生成全部200条中文效果说明。全部词条已更新到指南书，支持既有翻页与滚动。
- 自检：MeleeWeaponSelfCheck 分组断言扩展为验证全部200条指南书描述非空；Aozhe selftest:282/282 passed。
- 构建：version=0.4.10；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.9备份为.bak）。

---

## 0.4.9（2026-12-21，近战武器面板攻击力显示等级+品质，未同步远程，未发布）

### 调整
- MeleeWeaponSystem新增 applyAttributes/hasAppliedAttributes：把武器等级与品质的攻击力写入原版 ATTRIBUTE_MODIFIERS 的主手 ATTACK_DAMAGE 单个修饰符，总面板攻击力=(玩家基础1 + 原版武器攻击修饰符 + 1.3×(level-1) + 品质固定攻击)×(1+品质百分比)。例：测试钻石剑(钻石剑基础7 + Lv10 11.7 + 传奇固定60)×1.6=125.92，面板“攻击伤害”直接显示125.92而非原版7。
- 生成时自动刷新属性：rollAndSave(掉落/合成)、createTestSword(命令)、MeleeUpgradeService.tryUpgrade(升级台+1级)后调用applyAttributes；原版工具提示中的攻击伤害会随等级/品质/升级变化。
- 运行时避免重复加成：modifyOutgoingDamage 检测 hasAppliedAttributes；已写入面板属性的武器不再额外加等级/品质（原版按面板攻击力×力量/攻速/暴击结算）；旧存档未刷新属性的武器首次命中时补写属性并在当次按旧公式补算，旧武器也可用升级台/重发命令刷新。词条/元素/祝福等仍在命中时额外结算，不进入面板物理攻击力。
- 自检新增测试剑面板属性断言：单个主手ATTACK_DAMAGE修饰符，总攻击力125.92=(7+11.7+60)*1.6；运行时测试按面板基础攻击调用。Aozhe selftest:282/282 passed。
- 构建：version=0.4.9；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.8备份为.bak）。

---

## 0.4.8（2026-12-21，测试假人伤害准确统计 + 词条分组修正，未同步远程，未发布）

### 修复
- 测试假人显示伤害不准确：旧 `TestDummyEntity.hurtServer` 累加的是外部传入的原始 `amount`（近战伤害修改 Mixin/词条追加伤害之前的值），且嵌套词条伤害会多次调用；现在改为 `before - after` 实际生命减少量，并用 damageRecordDepth 只在最外层 hurtServer 记账（嵌套 hurtServer 不重复累计），累计伤害与实际掉血一致，动作栏“最近伤害/剩余/累计”以真实HP变化为准。
- 测试假人血量固定：AozheEvents ENTITY_LOAD 跳过 TestDummyEntity 的怪物等级成长缩放，保持 MAX_HEALTH=100000 不再变成136945.92；旧存档假人读档也不再套用等级属性，按新上限钳制。
- Tooltip分组修正：按词条ID区间分组（1..195 = 15元素×13，196..200 = 通用5），不再按def.element是否为空判断；修复“通用61、各元素8~11”的错误显示，现在每元素13条、通用5条。
- 自检：新增词条ID分组断言（15×13+5），Aozhe selftest:281/281 passed。
- 构建：version=0.4.8；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.7备份.bak）。

---

## 0.4.7（2026-12-21，修复测试剑200词条 tooltip 超出屏幕，未同步远程，未发布）

### 修复
- MeleeWeaponTooltip 自适应屏幕高度：按 `window.getGuiScaledHeight()`/字体行高计算可用行数；普通武器词条数+基础行能放下时仍逐条显示名称；放不下时（测试剑200条）改为按元素分组概览（每元素/通用一组，显示 T1-T5×数量，单行放不下时按可用行数每行并列多组），保证 tooltip 不超出屏幕上下边界。
- 新增 zh/en 文案 `tooltip.aozhe.melee.affix_summary`（词条共X条按元素分组概览）与 `tooltip.aozhe.melee.group.universal`（通用/Universal）；等级/品质/品质加成/元素攻击/元素祝福行保留。
- 构建：version=0.4.7；clean build + selftest 280/280；部署 26.3测试/mods 与 美丽新世界/mods。

---

## 0.4.6（2026-12-21，新增测试钻石剑命令与测试假人，未同步远程，未发布）

### 新增
- `/aozhe testsword`（OP权限等级2，与其它 /aozhe 命令一致）：给执行玩家一把“特殊钻石剑”——钻石剑底材、Lv.10固定、传奇(RELIC)品质、全部200条词条(1..200)、同时拥有全部15种元素攻击(`MeleeWeaponData.allElements=true`)、附60%自然元素祝福用于联测祝福计算；物品名金色“特殊钻石剑”。
- 全部元素同时攻击：`modifyOutgoingDamage` 对 allElements 计算并乘以15种元素各自(抗性×克制×同元素词条加成)的平均倍率；`MeleeAffixRuntime.onHit` 一次主命中触发全部15元素与元素共鸣/护盾联动；tooltip 显示“元素攻击：全部15种元素同时生效（替换原版物理攻击）”。
- `/aozhe testdummy`：在准星前方4格生成测试假人 `aozhe:test_dummy`（测试假人，也加入奥者创造标签页与刷怪蛋 `test_dummy_spawn_egg`）。100,000生命、0攻击、0移速、不注册AI、不移动不反击、不可推动、不自然生成；每5t在攻击者动作栏显示“最近伤害/剩余生命/累计伤害”，空手右键重置满血并清空累计。
- 测试假人模型/贴图：木桩+底座+麻布躯干红白靶环+头（麻布X眼）+横臂，128×64贴图；TestDummyRenderer/CreativeTabs/AozheMod/AozheClientMod注册。
- **修复测试发现的递归风险**：`MeleeWeaponDamageMixin`、AozheEvents 的自然/巨牛剑特效与词条 onHit 均增加 `DamageTypeTags.IS_PLAYER_ATTACK` 限定，词条附加的 indirectMagic 伤害不再被当成直接近战二次套用武器等级/品质/元素/翻倍或递归触发词条。
- 自检：MeleeWeaponSelfCheck 新增 testsword 数据断言、假人注册断言，以及真实服务端上下文运行时测试（假人加入世界，用测试剑对假人调用统一伤害与 onHit，一次触发全部200词条+15元素无递归爆炸、伤害有限且>7、假人100000血实际下降）；Aozhe selftest: 280/280 passed。
- 构建：gradle.properties→0.4.6；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.5备份为.bak）。

---

## 0.4.5（2026-12-21，定位“困难/无护甲仍无伤害”为公会保护罩吸收并补提示，未同步远程，未发布）

### 修复/诊断
- 排查本地 `26.3测试\aozhe_guilds.json`：存在公会“qw233er的工会”（主世界，core=-1199,-59,-1239，halfSize=200，shieldCurrent=419,999,828.9 / shieldMax=420,000,000，满盾状态）。玩家位于公会领地且为成员，巨牛（非公会生物）的冲撞伤害被 `GuildManager.allowDamage` 正常计入公会保护罩并取消对玩家生命伤害；原有 `damageShield` 只通知 ServerPlayer 攻击者，巨牛作为攻击者时受害者无任何提示，导致看起来“无防护也无伤害但缓慢生效”。
- 现在非玩家生物攻击公会保护成员并触发护盾吸收时，向受保护成员本人发送动作栏提示 `公会保护罩吸收了 X 点伤害（护盾 当前/最大）`（10t节流），与该伤害被护盾吸收的事实一致。保护罩机制本身未改；离开200格公会领地（或护盾被打破）后巨牛冲撞会正常扣血；仍保留0.4.4和平难度fallback。
- zh/en 新增 message.aozhe.guild.shield_absorbed；编译+selftest 277/277 passed。

---

## 0.4.4（2026-12-21，巨牛和平难度无伤害修复，未同步远程，未发布）

### 修复
- 现象：无护甲/无防护仍无伤害，但缓慢II成功触发。根因：`level.damageSources().mobAttack(this)` 属于 `scalesWithDifficulty` 伤害，`Player.hurtServer` 在和平难度下把伤害置0并直接返回false（所以后续击退/缓慢仍执行，生命值不变）。
- 修复：`performChargeHit` 先按原 `mobAttack` 结算；若目标是玩家且返回false且当前难度为 `Difficulty.PEACEFUL`，改用带同一巨牛攻击者归属、但不被和平难度清零的 `indirectMagic(this,this)` 重试面板攻击力伤害；仍尊重保护罩/免伤/无敌等其它拦截，不绕过正常防护。命中后继续施加击退/缓慢II、设置100t冷却。
- 自检：Aozhe selftest:277/277 passed（原有世界冲撞伤害、无刷新、冷却测试保持通过）。
- 构建：gradle.properties→0.4.4；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.3备份为.bak）。

---

## 0.4.3（2026-12-21，巨牛冲刺伤害与受击刷新修复，未同步远程，未发布）

### 修复
- 受击刷新冲刺导致原地卡死：`GiantBullEntity.hurtServer` 改为仅在 `!isChargeBusy()`（无蓄力/无冲刺）且 `attackCooldownTicks<=0` 时启动冲撞；蓄力20t/冲刺期间再次受击不再重置 chargeWindupTicks、不清空 chargeTicks、不改锁定目标，连续攻击不会把巨牛永久钉在原地。冷却期间受击也不启动无伤害冲撞。
- 冲刺没有伤害：
  - `canChargeHit` 命中距离增加 +1.0 容差，并忽略死亡目标；
  - `performChargeHit` 冲撞前临时清空目标 invulnerableTime（若未命中则恢复），避免目标刚受击的无敌帧吞掉整次冲撞伤害；创造/旁观玩家仍不受伤；
  - 撞中时即使伤害被保护罩/减伤拦截，也照常施加击退与缓慢 II 5秒；命中后仍设置攻击冷却100t（5秒）。
- 自检：GiantBullSelfCheck 世界内测试新增“蓄力第6t再次受击不重置 windup（15→15）”“冲撞后目标实际掉血（60→45.08）”“冷却已设置100t”“仍施加缓慢II与击退”，Aozhe selftest: 277/277 passed。
- 构建：gradle.properties→0.4.3；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.2备份为.bak）。

---

## 0.4.2（2026-12-21，近战武器品质补充：原版武器元素替换，未同步远程，未发布）

### 调整
- MeleeQuality 新增 `elementChance`：稀有0.5% / 史诗1% / 传说1.5% / 神话2% / 传奇3%，普通/优秀/精良0。
- MeleeWeaponData 新增 `weaponElement`（存于 CUSTOM_DATA aozhe_melee.weaponElement）；仅原版近战武器（剑/斧/重锤/三叉戟，`canGainInnateElement` 排除自然之剑与巨牛之剑）在品质生成时按品质概率掷骰，命中则从15种内置元素（自然/冰/火/水/暗影/光明/毒/腐化/死亡/地狱/天堂/雷/金/土/风）随机一种写入。
- 元素替换结算：`MeleeWeaponSystem.modifyOutgoingDamage` 将拥有 weaponElement 的原版武器整次攻击按该元素目标抗性×元素克制缩放，并吃同元素词条加成（整次攻击视为该元素攻击，替换原版物理）；无元素时保持原版物理。自然之剑仍固定自然元素；巨牛之剑仍无元素。
- 元素祝福与武器元素联动：若武器已有 weaponElement，祝福元素优先取该元素；自然之剑取自然；无元素武器仍随机15元素之一。
- Tooltip 新增青蓝色“元素攻击：%s（替换原版物理攻击）”；zh/en lang 新增 tooltip.aozhe.melee.element。
- 自检：MeleeWeaponSelfCheck 新增2项（五档元素概率常量与低品质0、稀有阈值0.5%边界、仅原版武器可获元素且模组双剑排除），Aozhe selftest: 277/277 passed。
- 构建：gradle.properties→0.4.2；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.1备份为.bak）。

---

## 0.4.1（2026-12-21，移除击杀自动升级 + 新增近战武器升级台，未同步远程，未发布）

### 调整
- **移除“近战武器击杀生物自动+1级”**：`MeleeAffixRuntime.onKill` 不再改写武器等级，击杀类词条仍正常触发。
- **新增近战武器升级台** `aozhe:melee_upgrade_table`（方块/物品/创造页/菜单/客户端Screen/服务端网络包全链路）：
  - 右键打开界面（`MeleeUpgradeTableBlock` → `MeleeUpgradeMenu`）：槽0仅接受适用的近战武器（原版剑/斧/重锤/三叉戟、自然之剑、巨牛之剑），槽1接受以太石 `aozhe:aether_stone`，并显示玩家背包。
  - 点击“升级武器 +1级”发送 `WandPayloads.UpgradeMeleeWeapon` → `MeleeUpgradeService.tryUpgrade`：校验武器与材料，消耗以太石并把 `MeleeWeaponData.level` +1（保存到物品 CUSTOM_DATA，无等级上限），播放 ANVIL_USE/PLAYER_LEVELUP 音效并提示新等级与 `+1.3×(level-1)` 攻击力。每级固定提升 +1.3 攻击力。
  - 材料消耗规则：`stonesNeeded = 1 + (当前等级-1)/5`（Lv.1-5 每次1颗，Lv.6-10 每次2颗，Lv.11-15 每次3颗，依此类推）。
  - 界面 `MeleeUpgradeScreen` 显示武器名、当前等级→下一级、下一级攻击加成、以太石 have/need 与消耗计划，含升级/关闭按钮；小窗适配。
  - 合成配方（有序）：以太石×5（上下左右）+ 铁块×1（中心）→ 近战武器升级台×1；新增 blockstate/block model/物品定义及 top/front/side/bottom 16×16贴图；zh/en 文案。
  - 自检：MeleeWeaponSelfCheck 新增2项（升级台方块/物品/菜单注册、材料公式与下一级加成 1.3/6.5），Aozhe selftest: 275/275 passed；服务端网络包/菜单类型注册无误。
- 构建：gradle.properties→0.4.1；clean build 并部署 26.3测试/mods 与 美丽新世界/mods（旧0.4.0备份为.bak）。远程未动。

---

## 0.4.0（2026-12-21，近战武器等级/品质/合成掉落/200词条系统，未同步远程，未发布）

### 新增：近战武器等级与品质系统
- 适用范围 `MeleeWeaponSystem.isMeleeWeapon`：原版全部剑/斧（ItemTags.SWORDS/AXES）、重锤 MACE、三叉戟 TRIDENT，以及自然之剑、巨牛之剑。剑/斧/重锤/三叉戟持有/合成/掉落时自动接入；无数据时按 Lv.1 普通处理。
- 等级：`MeleeWeaponData.level`（最低1，无上限），每级攻击力 `+1.3`（`ATTACK_PER_LEVEL=1.3`，实际加值 `1.3×(level-1)`）。近战武器击杀生物（AFTER_DEATH）自动 +1 级，并在动作栏提示新等级与攻击加成。
- 品质概率（严格合计100%）：普通75.4478%、优秀15%、精良5%、稀有3%、史诗1.5%、传说0.05%、神话0.002%、传奇0.0002%；加成与词条区间严格按需求：
  普通0%/0条；优秀+10%攻击/0~2词条；精良+15%/0~3；稀有+20%/1~5且元素祝福概率0.005%(10%)；史诗+30%+20固定攻击/2~6且0.015%(20%)；传说+40%+40/3~8且0.115%(30%)；神话+50%+50/3~10且1.115%(40%)；传奇+60%+60/3~12且5.115%(60%)。
- 掉落与合成等级：`rollLevel` 高品质（稀有及以上）强制同步来源等级；其余品质 50% 同步、50% 取 `max(1, 来源等级-5)`。巨牛之剑/自然之剑由对应生物掉落时按生物等级掷品质与等级（高品质必定同步生物等级）；玩家从合成台取出成品武器（Mixin ResultSlot.onTake HEAD）按本次掉落概率决定品质，等级跟随玩家等级-5或同步、高品质强制同步。
- 伤害结算：唯一 `MeleeWeaponDamageMixin`（LivingEntity.hurtServer HEAD ModifyVariable）调用 `modifyOutgoingDamage`：原版最终攻击力（含力量/攻速蓄力/暴击）+ 等级×1.3 + 品质固定攻击，再乘品质百分比与条件增伤；自然之剑随后乘目标自然抗性×元素克制与自然词条加成；巨牛之剑随后按30%/3%/0.05%概率×2/×4/×6；元素祝福按攻击力百分比作为额外元素攻击并结算目标该元素抗性/克制与元素加成。原NatureSwordDamageMixin/GiantBullSwordDamageMixin合并删除。
- 元素祝福：成为 `MeleeWeaponData.blessingPercent/blessingElement`；自然之剑取自然元素，其余武器从15元素随机；主攻击附加 `攻击力×祝福百分比` 的该元素伤害。

### 新增：200条特殊词条（数据驱动 MeleeAffixes / MeleeAffixRuntime）
- 1~195按15元素×13条（T1四条/T2四条/T3三条/T4一条/T5一条）全部录入并在zh/en lang生成对应名称；196~200通用：元素亲和(全元素+1%)、元素导管(触发元素法术冷却-5%)、元素共鸣(连续不同元素触发后元素伤害+3%持续5s CD10s)、元素护盾(触发元素法术获得2点吸收3s CD15s)、万法归一(命中5%随机T3元素范围法术 CD20s 单次伤害上限8)。
- 实现类型：命中/击杀概率与每玩家每词条冷却；单体元素伤害、范围元素伤害、AOE附带减速/点燃/中毒/凋零/致盲/破甲/击退/牵引/治疗/吸收；自身速度/吸收/治疗/经验；击杀回复/吸收/速度/额外经验/小爆炸/额外常见掉落；吸血（0.5%上限1 / 1%上限3）、元素伤害加成%、亲和附带1点元素微弹、对减速/燃烧/潮湿/亡灵/中毒/护甲目标+4%、地狱低血+4%、暗影侵蚀/死神印记易伤、临时反伤荆棘、定身（Boss改减速）、护甲削减（ARMOR临时修饰符）、潮湿自定义状态、稳固+5%击退抗性/疾风+4%攻速（持有时同步属性修饰符，切换移除）。
- 词条伤害统一走 `dealElementDamage`：目标元素抗性×克制、装备同元素加成、条件增伤、易伤、共鸣buff均参与；因在AFTER_DAMAGE中追加，临时清空目标受击无敌帧后结算；所有元素触发调用元素导管共鸣/护盾。
- 部分玩法实现说明：潮湿为模组自定义状态（用于水词条条件）；“反伤1点”为3秒临时反伤buff；“定身”用高等级缓慢实现；“牵引0.3/0.5秒”为向玩家方向的一次牵引冲量；“财富祝福/点金术”直接给予经验；“财富掠夺”额外掉落随机常见物品（金粒/铁粒/箭/面包/附魔瓶）；“财富微光”造成1点金元素伤害并给1点经验。
- 自检：新增 MeleeWeaponSelfCheck 9项（200词条完整性、品质概率总和/边界/加成/词条数量/祝福概率、适用武器范围、等级公式无上限、高品质同步规则、随机生成持久化往返），Aozhe selftest: 273/273 passed；MeleeWeaponDamageMixin/CraftingWeaponQualityMixin 在runServer正常注入。
- 构建：gradle.properties→0.4.0；clean build成功并部署 26.3测试/mods 与 美丽新世界/mods。

---

## 0.3.16（2026-12-21，巨牛肉图标原版风格定制细化，未同步远程，未发布）

### 调整
- 不再直接照搬原版16×16：以原版 raw beef/cooked beef 的斜切牛排轮廓、红/褐配色为底，升级为32×32并做定制细化——外圈加厚深红/深褐焦边，生肉内部加交错粉色大理石脂纹、浅粉高光与深红肌理，熟肉加三道对角焦烤痕、暖橙肉汁高光与油亮边缘；保留原版像素画质感同时更厚实、更像“巨牛”专属肉排。物品/模型/效果不变。
- 构建：gradle.properties→0.3.16；Aozhe selftest:264/264 passed；clean build 并部署 26.3测试/mods 与 美丽新世界/mods。

---

## 0.3.15（2026-12-21，重画巨牛肉图标，未同步远程，未发布）

### 调整
- 生巨牛肉/熟巨牛肉排图标放弃自画的圆饼状32×32贴图，改为直接采用原版 `minecraft:textures/item/beef.png` 与 `cooked_beef.png` 的16×16像素画与配色（斜切厚牛排轮廓、深红描边、肌肉/脂肪纹理、熟肉焦褐烤痕），完全对齐原版食物图标风格；模型/物品ID/效果不变。
- 构建：gradle.properties→0.3.15；Aozhe selftest:264/264 passed；clean build 并部署 26.3测试/mods 与 美丽新世界/mods。

---

## 0.3.14（2026-12-21，巨牛游走 AI 与全部模组生物音效，未同步远程，未发布）

### 修复
- 巨牛不会四处走动：`registerGoals` 新增优先级5的 `BullWanderGoal`（继承 `WaterAvoidingRandomStrollGoal`，速度倍率 `WANDER_SPEED_MULTIPLIER=0.85`）；巨牛空闲时会缓慢随机游走并避水。`isChargeBusy()`（蓄力>0或冲刺>0）期间 `canUse/canContinueToUse` 返回 false，保证受击蓄力/冲撞仍原地起步且不被游走覆盖。自检增加巨牛已注册游走目标断言，Aozhe selftest: 264/264 passed。
- 模组生物受击/死亡/环境音不再使用默认玩家音效（LivingEntity 默认 GENERIC_HURT/GENERIC_DEATH）：
  - 巨牛 `GiantBullEntity`：HOGLIN_HURT / HOGLIN_DEATH / HOGLIN_AMBIENT（冲刺仍 RAVAGER_ATTACK，蓄力起手 HOGLIN_ANGRY）
  - 自然精灵 `NatureSpiritEntity`：ALLAY_HURT / ALLAY_DEATH / ALLAY_AMBIENT_WITHOUT_ITEM
  - 冰魔 `IceDemonEntity`：WITHER_SKELETON_HURT / WITHER_SKELETON_DEATH / WITHER_SKELETON_AMBIENT
  - 公会核心 `GuildCoreEntity`：IRON_GOLEM_HURT / IRON_GOLEM_DEATH / SHULKER_AMBIENT
  - 嘲讽战旗 `AozheTauntBannerEntity`：WOOD_HIT / WOOD_BREAK
- 构建：gradle.properties→0.3.14；clean build成功；已同步部署 26.3测试/mods 与 美丽新世界/mods。

---

## 0.3.13（2026-12-21，本地微调巨牛比例，未同步远程，未发布）

### 调整
- 巨牛外观已用0.3.12原版牛骨架确认正常；按反馈“有点短”，`GiantBullRenderer.scale` 由等比 `(1.95,1.95,1.95)` 调整为 `(1.95,2.00,2.35)`：宽度基本不变、肩高+2.5%、前后长度+约20.5%，让牛身更修长、不再短墩，仍保持脚底接地。碰撞箱/属性/掉落/AI不变。
- 构建：gradle.properties→0.3.13；Aozhe selftest:263/263 passed；已部署 26.3测试/mods 与 美丽新世界/mods。

---

## 0.3.12（2026-12-21，本地再次重做巨牛模型：原版牛骨架，未同步远程，未发布）

### 重做
- 放弃手工方块拼装模型（0.3.11 实机仍像乱堆方块、角像奶油块、腿被躯干遮住）。`GiantBullModel` 改为继承 `QuadrupedModel<CowRenderState>`，直接复用 `CowModel.createBaseCowModel()` 的原版牛几何（标准牛头/口鼻/双角/横向躯干/四条完整牛腿）与步态动画，仅在根节点额外叠加 `bison_hump` 肩峰方块（texOffs18,4，10×6×12，y≈-2.5..3.5）形成野牛隆起前肩。
- `GiantBullRenderer` 改用 `CowRenderState` + `GiantBullModel`，通过 `scale()` 将整只牛等比放大 1.95 倍，阴影0.8/半径1.25；贴图 `giant_bull.png` 改为 64×64 原版牛 UV 布局重着色：深棕毛色、暖棕浅斑、暗粉鼻吻/乳房、象牙色双角，深色毛区与肩峰呼应。
- 构建：gradle.properties→0.3.12；Aozhe selftest:263/263 passed；clean build 成功并部署到 26.3测试/mods 与 美丽新世界/mods（旧0.3.11备份为.bak）。本次仍未有客户端实机截图，仅确认编译与自检；原版CowModel几何本身经过游戏验证，不再使用自造坐标。

---

## 0.3.11（2026-12-21，本地重做巨牛模型，未同步远程，未发布）

### 重做
- 按现实野牛（美洲野牛）轮廓重做 `GiantBullModel`：不再是方盒拼凑，新增高耸肩峰 `hump`+`shoulder`（y=0..17，深色鬃毛）、较窄较低后躯 `body`（y=8..18）与中段 `barrel`（y=5..17）形成由肩向臀下降的背线；左右 `mane_left/right` 深色鬃毛垂在肩侧、`chest_ruff` 前胸垂毛；低垂巨头 `head`（y=8..20）、蓬松额毛 `forelock`、宽粉鼻吻 `snout`、下颌胡须 `beard`、双耳与眼睛；象牙角改为两段：角根向两侧平伸、角尖向上弯（±0.28 rad）；粗短前后腿从 y=16 到脚底 y=24；尾巴末端加毛簇 `tuft`。
- 实体贴图新增深色长毛区（x160..255）：肩峰/鬃裙/额毛/胡须/尾巴毛簇使用深棕毛发色块，后躯/桶身保持中棕，角象牙色、鼻吻粉色；用侧视轮廓预览核对了肩峰最高点、低垂头部、粉鼻/角位置、腿落地与前后背线。
- 构建：gradle.properties→0.3.11；Aozhe selftest: 263/263 passed；clean build 成功并同步部署 26.3测试/mods 与 美丽新世界/mods（旧0.3.10备份为.bak）。

---

## 0.3.10（2026-12-21，本地修复版，未同步远程，未发布）

### 修复
- 巨牛模型上下颠倒（游戏内看起来像四脚朝天躺着的棕色板子）：0.3.9 的 `GiantBullModel` 使用了反的 y 轴（腿从枢轴向上延伸），与 Minecraft 实体模型 y 向下、y=24 为脚底的坐标约定相反。已重写：躯干 y=5..21（枢轴 y=13），四条腿从躯干下沿 y=12 向下延伸 12px 至 y=24 脚底，头枢轴 y=10（y=2..18）、口鼻向前突出，象牙角从头顶向上（负 y）弯出，尾巴从后端向下垂；`setupAnim` 仅做 x/z 1.35 放大，不再改动脚底基线。贴图区域不变。
- 构建：gradle.properties→0.3.10；clean build 成功；Aozhe selftest: 263/263 passed；已同步安装到本地 26.3测试/mods 与 美丽新世界/mods（旧 0.3.9 备份为 .bak）。

---

## 0.3.9（2026-12-21，本地新增内容，未同步远程，未发布）

### 新增：巨牛与巨牛系列物品
- **巨牛**（`aozhe:giant_bull`，中立 Creature，体型 2.3×2.6）：MAX_HEALTH 650、ATTACK_DAMAGE 11、MOVEMENT_SPEED 0.12（缓慢）、击退抗性 0.75、跟随范围 32；温带/温暖主世界（baseTemperature≥0.15）稀有自然生成（权重1，每次1只），带 `giant_bull_spawn_egg` 刷怪蛋并加入奥者创造标签页。模型 `GiantBullModel`（256×128 贴图，宽厚躯干/巨角/四腿/尾巴）与 `GiantBullRenderer` 注册。
- **巨牛 AI**：`hurtServer` 受到玩家/生物伤害后 `startCharge` → 原地蓄力 `CHARGE_WINDUP_TICKS=20`（1秒，停步、面向攻击者、愤怒粒子与 HOGLIN_ANGRY 音效）→ `beginCharge` 朝目标冲刺（`CHARGE_SPEED=0.85`，最大50 tick，途中缓慢修正方向，RAVAGER_ATTACK 音效）→ 进入碰撞范围后调用 `mobAttack` 造成属性面板11点伤害；命中成功施加击退（原版 `knockback(0.9, ...)`，目标约6格）与 `SLOWNESS` 持续100 tick（5秒）等级 amplifier 1（缓慢 II）；`ATTACK_COOLDOWN_TICKS=100`（5秒），冷却中命中不结算。未受击时中立，仅 FloatGoal/LookAtPlayerGoal/RandomLookAroundGoal。世界内自检：受伤后原地蓄力水平位移<0.05、冲刺>1格、命中施加缓慢 II 与击退速度>0.4。
- **巨牛掉落**：`dropCustomDeathLoot` 100% 掉 `RAW_GIANT_BEEF` 1~5 个、50% 掉原版皮革 1~5 个、0.005% 掉 `GIANT_BULL_SWORD`。
- **生巨牛肉**（`aozhe:raw_giant_beef`）：食物 nutrition=3（恢复3点饱食度）；Consumable 1.6s EAT，进食后施加 `NAUSEA` 100 tick（5秒）等级0（反胃）。
- **熟巨牛肉排**（`aozhe:cooked_giant_beef`）：nutrition=20（恢复20点饱食度）；Consumable 施加 `STRENGTH` 2400 tick（2分钟）amplifier=2（力量 III）。熔炉配方：`raw_giant_beef` → `cooked_giant_beef`，200 tick，0.35 经验。
- **巨牛之剑**（`aozhe:giant_bull_sword`，耐久500，无元素）：原版 `ATTACK_DAMAGE` 修饰符 +7（玩家基础1→总攻击力8），原版剑攻速 -2.4（1.6次/秒）。新增 `GiantBullSwordDamageMixin`（`LivingEntity.hurtServer` HEAD ModifyVariable）：直接近战命中时按互斥档位把原版最终伤害翻倍：0.05% ×6（roll<0.0005）、3% ×4（<0.0305）、30% ×2（<0.3305）、其余 ×1；由玩家攻击随机源每次命中掷骰。命中实际造成伤害且未拦截后（AFTER_DAMAGE）0.05% 概率给予攻击者 `STRENGTH` 40 tick（2秒）amplifier=2（力量 III）。
- **资源**：`assets/aozhe/items|models/item/{raw_giant_beef,cooked_giant_beef,giant_bull_sword,giant_bull_spawn_egg}.json`；32×32 物品贴图与256×128巨牛贴图；zh/en 名称与 tooltip；`data/aozhe/recipe/cooked_giant_beef.json`。
- **自检**：新增 `GiantBullSelfCheck` 12项（注册/数值/蓄力与冷却常量/掉落概率/食物营养与状态效果/剑属性与倍率边界/力量概率 + 1项世界内蓄力冲刺命中测试），Aozhe selftest: 263/263 passed；GiantBullSwordDamageMixin 在 runServer 正常注入。

---

## 0.3.8（2026-12-21，本地修复版，未同步远程，未发布）

### 调整
- 自然之剑总攻击力设为 6（而非之前 +6 叠加基础 1 得到 7）：`createProperties` 使用 `.sword(MATERIAL, NATURE_DAMAGE - 1.0F, -2.4F)`，即 ATTACK_DAMAGE 修饰符 +5，加玩家基础 1 → 面板总攻击力 6；整次 6 点攻击力全部视为自然元素伤害，受力量、攻击力属性、攻速蓄力/暴击影响后按目标自然抗性×元素克制缩放一次。满蓄力无力量、无抗性目标 = 6；力量 I = 9；自然精灵（自然抗性90%）= 0.6；克制目标 ×1.5 = 9。
- tooltip 更新为“攻击力：6 点自然元素伤害（整次攻击按目标自然抗性与元素克制缩放）”。
- 自检断言 ATTACK_DAMAGE 修饰符 +5.0（加基础1=总6.0）、ATTACK_SPEED -2.4。构建0.3.8本地；远程服务器未触碰。

---

## 0.3.7（2026-12-21，本地修复版，未同步远程，未发布）

### 调整
- 自然之剑元素伤害并入原版攻击力：`NatureSwordItem.createProperties` 由 `.sword(MATERIAL, 0.0F, -2.4F)` 改为 `.sword(MATERIAL, 6.0F, -2.4F)`，原版 `ATTACK_DAMAGE` 修饰符 +6（玩家基础1 → 总攻击力7），元素伤害不再于 `hurtEnemy` 里二次 `hurtServer` 追加。力量效果、模组力量加点、攻击力属性、攻击速度蓄力、暴击、横扫均由原版攻击流程统一生效；攻击间隔回到原版，无需 PlayerAttackMixin/额外阈值判定（已删除 PlayerAttackMixin 与攻速跟踪表）。
- 新增 common `NatureSwordDamageMixin`（`LivingEntity.hurtServer` HEAD `@ModifyVariable(argsOnly=true)`）：仅当伤害来源为玩家本人直接近战且主手为自然之剑时，把原版最终攻击力乘以目标自然抗性×元素克制倍率；不再追加第二个伤害事件。举例：力量+3 → 原版攻击力7变10，再乘自然倍率；自然精灵自然抗性90% → ×0.1。
- 回血改由 `ServerLivingEntityEvents.AFTER_DAMAGE` 触发：仅在自然之剑实际命中造成伤害且未被护盾/免伤拦截时按0.05%概率恢复10%最大生命；不再依赖 hurtEnemy 额外调用。
- 更新自然之剑中英文 tooltip：说明 +6 自然元素伤害已计入原版攻击力，受力量效果/攻击力/攻速影响，并按目标自然抗性与元素克制缩放。
- 自检：NatureFeatureSelfCheck 改为断言物品 ATTACK_DAMAGE 修饰符 +6.0、ATTACK_SPEED -2.4（1.6次/秒）；NatureSwordDamageMixin 在 runServer 正常注入，Aozhe selftest: 250/250 passed。

---

## 0.3.6（2026-12-21，本地修复版，未同步远程，未发布）

### 修复
- 自然之剑原版攻击间隔：原版 `Player.attack` 每次点击都会调用 `ItemStack.hurtEnemy`（用于耐久与附魔）且已在调用前通过 `onAttack()` 清零攻速计时器；旧 `NatureSwordItem.hurtEnemy` 无条件追加 6 点自然伤害和回血，导致连点无视剑的 1.6 攻速间隔。新增服务端 `PlayerAttackMixin`（`Player.attack(Entity)` HEAD，在计时器清零前用 `getAttackStrengthScale(0.5F)` 记录本次挥击是否满蓄力），`NatureSwordItem.MIN_ATTACK_STRENGTH=0.9F`；未满蓄力时只结算原版按攻速衰减后的物理伤害与正常耐久消耗，不触发额外自然伤害/回血；满蓄力才结算 6 点自然元素伤害与 0.05% 回血。剑属性保持原版剑攻速（ATTACK_SPEED -2.4 → 1.6 次/秒，0.625s 间隔）与耐久 870。
- 自然之剑/自然法杖持握姿势：`assets/aozhe/models/item/nature_sword.json` 与 `wand_22.json`（自然法杖）的 parent 由 `minecraft:item/generated` 改为 `minecraft:item/handheld`；其余 wand_01~21 已是 handheld。其他玩家/第三人称按剑/法杖持握方式显示，不再像普通物品平举。
- 自检：NatureFeatureSelfCheck 增加攻击蓄力阈值 0.89/0.9/1.0 与常量断言；Aozhe selftest: 250/250 passed。PlayerAttackMixin 在 runServer 正常应用无注入异常。

---

## 0.3.5（2026-12-20，本地修复版，未同步远程，未发布）

### 修复
- 公会保护罩拦截弹射物：`GuildManager.interceptProjectile` 对保护罩方形柱体（可视幕墙同高：核心 Y-1 至 Y+18，边界外扩 0.35）做线段裁剪；非成员发射的剑刃（SpellVfxEntity kind2）、震荡箭（kind13）、雷矛（kind15）、玩家自然爆法球（NatureOrbManager）从罩外进入时在边界截停、播放护盾格挡特效并销毁弹射物，不再穿透；公会成员或已在罩内的弹射物不拦截，交由目标受击吸收。
- 护盾伤害改为实际伤害：移除施法入口 `SpellCastManager.finishSpell` 对 `GuildManager.onSpellCast` 的统一 1000×倍率预扣；剑刃等弹射物撞罩时按自身真实伤害字段扣盾（`MAX_DAMAGE_PER_HIT=1,000,000` 单次上限不变），瞬发/持续法术命中受保护成员时按 `ALLOW_DAMAGE` 传入的实际伤害扣盾，不再出现“剑刃对保护罩固定1000”与施法时预扣+命中重复扣盾。圣光炮仍走既有光束边界裁剪与实际平射伤害。
- 自检：GuildMedalSelfCheck 增加弹射物边界交点（西侧 x=-19.85,y=65）、未穿过侧边不拦截、罩内起点不拦截、高于18格不拦截、实际伤害150扣盾（1000→850）、单次上限100万扣光剩余护盾等断言；Aozhe selftest: 249/249 passed。

---

## 0.3.4（2026-12-20，本地修复版，未同步远程，未发布）

### 修复
- 闪光陷阱（傻瓜蛋）归属加固：抽出 `FlashTrapManager.canTrigger(ownerId, fromPlayer, entity)` 纯判定，放置者本人永不触发，其他存活非旁观非创造玩家必定触发；tick 命中循环再显式跳过 ownerId 双重保险；白屏包只发给被闪目标（`ServerPlayNetworking.send(target,...)`），不加给放置者。新增 FlashTrapSelfCheck：玩家放置者/另一玩家双向归属判定 + 真实自然精灵放置/旁侧触发世界 tick 测试（不把无连接假玩家加入世界）。
- UI 默认小窗适配：G 键法术界面 `WandSpellScreen` 可见行数按当前 GUI 高度动态计算（默认 240 高从 4 行降为 3 行，仍可滚轮翻页），面板宽高/位置按屏幕夹取，按钮不再被挤出屏幕；法杖修复器/聚法台/祭坛/奥秘台面板 topPos/leftPos 夹到屏幕内，奥秘台升级按钮在矮窗口自动上移；公会核心底部“核心模板/关闭”按钮在矮窗口移到屏幕内，公会勋章面板不再顶出屏幕上方。
- 圣光炮第一人称视线遮挡：`SpellVfxRenderer.renderHolyBeam` 检测镜头离炮口距离（camDistSq<4，即第一人称施法者），将光束基宽收窄至 55%、从镜头前方 beamStart 起绘制（跳过贴脸近段丝带/螺旋/能量环/光粒）、隐藏炮口大光环与多层光球；其他玩家/第三人称镜头仍看到完整粗光束、炮口法阵与末端冲击。

---

## 0.3.3（2026-12-20，本地/远程修复版，未发布）

### 修复
- 修复自然爆命中自然精灵导致服务端崩溃（Crash Report: `java.util.ConcurrentModificationException` at `NatureOrbManager.tick(NatureOrbManager.java:133)`，`ArrayList$Itr.remove`）。根因：`tick` 用 `Iterator` 直接遍历 `ORBS`，玩家自然爆球在 `explode` 中 `hurtServer` 命中自然精灵 → 精灵受击反击 `spawnSpiritOrb` 立即 `ORBS.add(...)` 生成反击球 → 迭代器检测到 modCount 改变，随后 `iterator.remove()` 抛 CME 导致服务端 tick 崩溃。公会领地边缘并非根因，只是当时战斗发生位置。
- `NatureOrbManager.tick` 改为对 `new ArrayList<>(ORBS)` 快照遍历，移除时用 `ORBS.remove(orb)`；爆炸期间反击新增的法球进入下一 tick 再处理，不再触碰正在遍历的集合。单个法球 tick 异常捕获记录并丢弃该球，不拖垮服务端 tick。
- 新增回归自检：在已加载区块放置自然精灵，创建施法者并发射玩家自然爆法球，调用 `NatureOrbManager.tick` 触发爆炸命中精灵并生成反击球；断言无异常且反击球确实生成。`Aozhe selftest: 237/237 passed`。

---

## 0.3.2（2026-12-20，本地修复版，未发布）

### 修复
- 修复退出重进/重新进入世界后法术冷却消失：冷却原本仅存于 `SpellCastManager.COOLDOWNS` 内存表，`DISCONNECT` 时 `onPlayerLeave` 直接清空，重新加入后没有任何冷却恢复。
- `AozhePlayerData` 新增持久字段 `spell_cooldowns`（法术 id → 剩余 tick，`Codec.unboundedMap(STRING, LONG)`，旧存档缺字段默认空表，兼容旧数据）。冷却剩余 tick 快照会在施法写入冷却时、设置冷却 API、切换槽位同步、每 20 tick 周期、玩家断开前写入玩家附件数据并随玩家存档保存；离线期间暂停计时，重进后以当前服务端 tick + 剩余 tick 重建到期点，再通过现有 `SpellCooldown` 包重发客户端，HUD/施法拦截恢复冷却显示。
- JOIN 时先 `restoreCooldowns` 再 `syncCooldowns`；AFTER_RESPAWN 也重新下发冷却；DISCONNECT 调用 `onPlayerLeave(ServerPlayer)` 先持久化再清理会话态。
- 冷却过期后周期持久化会从内存和玩家数据中清除对应项；无效/未知法术 id 或 ≤0 的持久值会被忽略。

### 自检
- 新增 CooldownPersistenceSelfCheck：有效正值保留、0/负数/空 id 过滤、旧存档默认空表、玩家数据 NBT 编解码往返保留剩余 tick 且不影响等级/其他字段、移除旧存档字段后仍可加载。

---

## 0.3.1（2026-12-20，本地修复版，未发布）

### 修复
- 修复退出重进后法杖槽位显示与实际施法错位（例如 1 号显示成 3 号）：客户端 `WandClientState.selectedSlot` 为静态字段，退出世界时只清了冷却却未清槽位；服务端 `WandSelection` 离开时已重置为 0。重进后客户端仍从旧槽位（如 2）循环、服务端从 0 循环，双方永久错位。
- 退出/回到标题/进入新世界时客户端调用 `WandClientState.resetForSession`：槽位归 0、清冷却、停止吟唱视觉残留。
- 槽位切换包改为发送**绝对目标槽位**（0 基）而非 delta；服务端规范化后 `WandSelection.setSlot` 并回发新 S2C `aozhe:slot_selected` 权威槽位；客户端收到即覆盖本地 `selectedSlot`。加入服务器（JOIN）与重生（AFTER_RESPAWN）时服务端也主动下发选中槽位，修正任何会话残留/跨世界切换。
- 槽位公式 `WandSelection.normalizeSlot/nextSlot` 统一规范化负数/越界值，客户端与服务端共用同一规则。

### 自检
- 新增 WandSlotSelfCheck：规范化 0/2/3/-1/0槽数、上下滚循环、越界旧槽位先规范化、退出重进后双方首次滚动均为 1、绝对目标槽位不被二次叠加。

---

## 0.3.0（2026-12-20，本地开发版，未发布）

### 新增
- 新增方块「奥法法杖修复器」（`aozhe:wand_repairer`，英文 Arcane Wand Repairer）：可放置的奥术修复台（硬度 3.5、爆炸抗性 6.0、自发光 9），右键已放置方块打开专用修复 UI（紫/青奥术面板，208×236）。方块物品模型渲染为立体方块。
- 修复界面：槽 0 只放法杖（WandItem），槽 1 只放秘石（Aether Stone）；显示法杖名称、品质、等级、当前/最大耐久与耐久条，以及所需/拥有的秘石数量与本次修复预览；提供“修复”与“关闭”按钮；关闭或退出时两件物品自动退回玩家背包/掉落。
- 修复规则：每颗秘石恢复 50 点耐久（`WandRepairerService.DURABILITY_PER_STONE=50`）；点击修复按当前损坏值自动计算最少所需秘石 `ceil(缺失耐久/50)`，在不超过放入数量的前提下消耗并尽量恢复；例如缺失 120、放入 2 颗→消耗 2 颗恢复 100，放入 10 颗→只消耗 3 颗恢复满；耐久已满不消耗；修复后保留法杖所有 WandData/法术槽/词条组件，仅修改耐久损坏值。没有法杖/秘石或耐久已满时在聊天栏提示。
- 获取：加入奥者创造标签页；新增无序合成配方：铁锭 ×1 + 秘石 ×2 + 裂化石 ×1 → 奥法法杖修复器 ×1，并附带配方解锁成就。新增方块材质 16×16（正面奥术齿轮+星晶法杖、侧面符文石砖、顶面法阵、底面暗纹）、blockstate、block model、物品 model 指向方块模型、方块掉落表。
- 同步：新增 `WandRepairerBlock` 方块注册、菜单类型 `aozhe:wand_repairer`、客户端屏幕注册、C2S `aozhe:repair_wand` 包（仅当当前容器为修复器菜单时执行服务端权威修复）。

### 自检
- 新增 WandRepairerSelfCheck：每颗 50 耐久、所需秘石取整（0/1/50/51/120/250/负值）、满耐久不消耗、恰好/不足/多余秘石、部分修复剩余损坏、负数量防护等 21 项纯规则测试。

---

## 0.2.2（2026-12-20，本地修复版，未发布）

### 修复
- 生存背包“属性加点”入口不再放在左上角压住头盔槽/背包格子：改为面板右侧外沿（间距 6px），窄屏回退左侧外沿；悬停提示在靠近屏幕右缘时自动翻到左侧；创造背包页同步放到右侧外沿，避免同样压住槽位。
- 修复圣光炮【超频】/【极限】惩罚扣血不生效：每秒扣血本应扣最大生命的 0.5%（5 秒起）/叠加至 2.5%（10 秒起），但之前会被满饱食度/饱和度的自然生命恢复完全抵消。现在引导进入超频阶段后至引导结束期间压制治疗，每秒按最大生命比例直接扣当前生命，确保生命条真实下降；扣到 0 会走死亡流程；引导结束后的【透支】生命恢复 -90% 保持原逻辑。
- 修复圣光炮光束对目标扣血不生效：命中判定改为“光束线段与目标碰撞箱外扩半径的裁剪”，不再要求命中目标中心；每个 0.1 秒伤害段先清除原版受击冷却（damageCooldownTime）再走标准 hurtServer，避免后续伤害段被无敌帧吞掉；固定部分与目标最大生命百分比附加、100% 最大生命伤害均可实际扣血/致死（仍受保护罩、免伤与游戏模式过滤约束）。

### 自检
- 新增圣光炮回归自检：单段伤害公式与上限、连续两段伤害均扣血、10% 最大生命扣血、100% 最大生命致死、光束碰撞箱裁剪与真实世界实体查询；以及超频/极限惩罚 5 秒/10 秒门槛、0.5%/s 与叠加 2.5%/s 的比例、按最大生命基数扣当前生命（含 53 最大生命实例）、连续每秒扣血与 0 下限。
- 新增属性入口布局自检：生存/创造背包面板右外沿（含 195px 创造面板）、窄屏回退。

---

## 0.2.1（2026-12-20，本地开发版，未发布）

### 新增
- 新增精良法术「奥法飞行」（`aozhe:arcane_flight`）：精良品质、Lv.1 不可升级；无吟唱、无法力消耗、无冷却。
- 释放后获得“奥法飞行”效果：可飞行。飞行时每秒消耗 20 点法力；连续飞行 5 分钟后每秒耗蓝 +20，10 分钟后再 +20，15 分钟后再 +2% 最大法力（加法叠加）。
- 再次释放关闭飞行；落地或不飞行时不消耗法力且连续飞行计时清零；法力不足、死亡或退出时自动关闭并恢复原有飞行权限。
- 玩家奥者等级达到 15 级后自动学习（精良品质）；怪物携带概率为无，不进入怪物随机装配、怪物技能书掉落与通用宝箱随机法术池。
- 新增奥法飞行专属 32×32 / 16×16 图标、G 界面与指南书词条、中英文文本与自动自检。

### 实现说明
- 无吟唱法术走点击即结算路径，不进入拉弓吟唱与冷却表；精良品质由已学习法术品质与 `WandQuality.FINE` 固定。
- 本次仅在本地构建与自测，未同步 Modrinth / CurseForge / GitHub。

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
