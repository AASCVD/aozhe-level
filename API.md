# 奥者等级（aozhe）模组 API

依赖：在 `fabric.mod.json` 的 `depends` 中加入 `"aozhe": "*"`。  
入口类：`com.zeroday.aozhe.api.AozheApi`。

## 1. 注册新法术（推荐，接入法杖/技能书/奥秘台/G 界面）

实现 `com.zeroday.aozhe.api.AozheSpell`，在模组初始化阶段调用 `AozheApi.registerSpell(spell)`。

```java
import com.zeroday.aozhe.api.*;
import com.zeroday.aozhe.wand.WandQuality;
import net.minecraft.resources.Identifier;

AozheApi.registerSpell(new AozheSpell() {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("mymod", "fireball");

    @Override public Identifier id() { return ID; }
    @Override public double manaCost() { return 50.0; }      // 固定法力；或用 manaCostPercentOfMax()
    @Override public double chantTicks() { return 40.0; }    // 2 秒吟唱
    @Override public double cooldownTicks() { return 200.0; }// 10 秒冷却
    @Override public WandQuality quality() { return WandQuality.FINE; } // 该法术技能书固定品质
    @Override public int maxLevel() { return 10; }           // 1 = 不可升级
    @Override public boolean isOffensive() { return true; }  // 攻击型：自动对瞄准中的非己方公会护盾/核心结算护盾伤害
    // 可选：@Override public double guildShieldDamage(AozheSpellContext ctx) { return ctx.estimateGuildShieldDamage(1000.0); }
    @Override public SkillCastResult cast(AozheSpellContext ctx) {
        var player = ctx.player();
        double damage = ctx.scaleDamageWithWand(12.0);        // 基础伤害 × 法杖等级/法术强度/技能倍率
        // 命中伤害请使用 ctx.hurtTarget(target, damage) 或标准 target.hurtServer(level, source, amount)，
        // 不要直接 setHealth/kill/discard；两者都会让公会护盾（ALLOW_DAMAGE/核心 hurtServer）自动吸收。
        return SkillCastResult.SUCCESS;
    }
});
```

注册后自动获得：
- 法术注册表、G 法术界面（未单独指定图标时使用通用紫色星形图标；名称翻译键 `spell.<namespace>.<path>`）
- 技能书：共享物品 `aozhe:skill_book`，品质固定为 `quality()`；创造标签自动出现对应技能书
- `/aozhe book give <spell> <quality>`、奥秘台学习/升级（`maxLevel()` 限制）、法杖法术槽、施法冷却与法力流程

`AozheSpellContext` 可读取：`player()`、`level()`、`wandLevel()`、`spellPowerPercent()`、`healBonus()`、`bladeBonus()`、`wandData()`、`learnedSpell()`、`damageMultiplier()`、`healingMultiplier()`、`durationMultiplier()`、`areaMultiplier()`、`projectileSpeedMultiplier()`、`cooldownMultiplier()`、`flatDamageBonus()`、`estimateGuildShieldDamage(base)`、`scaleDamageWithWand(base)`、`scaleHealing(base)`、`hurtTarget(target, rawDamage)`。

**公会护盾对接（API 法术）**：
- `AozheSpell.isOffensive()` 默认 `false`；返回 `true` 时框架在 `cast` 前自动调用 `GuildApi.strikeShieldAtAim(player, guildShieldDamage(ctx))`，对玩家准星瞄准的最近非己方公会护盾（破罩后为核心）结算伤害，单次上限 100 万；预估值默认 `1000 × damageMultiplier + flatDamageBonus`，可覆盖 `guildShieldDamage(ctx)` 按实际威力调整。
- 实际命中伤害：`ctx.hurtTarget(target, rawDamage)` 或标准 `target.hurtServer(level, source, amount)` 均会被服务端 `ALLOW_DAMAGE` 拦截（ guild 领地内本公会护盾 > 0 且攻击者非本会成员 → 全额计入护盾并取消该次伤害，不会溢出到玩家生命）；公会核心的 `hurtServer` 也会先扣护盾。
- 定向光束：可用 `GuildApi.clipBeamByShield(caster, level, origin, dir, maxRange)` 获取被沿途首个非己方公会保护罩边界截断后的有效射程。
- 直接改写生命/非标准伤害路径：先调用 `GuildApi.absorbSpellDamage(target, attacker, amount)`；返回 `true` 表示护盾已吸收，调用方必须跳过后续扣血。直接 `setHealth`/`kill`/`discard`/`remove` 或方块改动不经过伤害事件，护盾不会拦截——不要用这些绕过标准伤害流程。

## 2. 技能书 / 已学法术 / 施法 API

- `AozheApi.createSkillBook(spellId, count)`：生成对应固定品质的技能书物品堆（`spellId` 未注册会抛异常）。
- `AozheApi.getSpellBookQuality(spellId)`：该法术技能书固定品质。
- `AozheApi.isSpellLearned(player, spellId)` / `getLearnedSpell(player, spellId)`：查询学习状态（`LearnedSpell` 含 `level()`、`quality()`）。
- `AozheApi.learnSpell(player, spellId)`：直接教会玩家（Lv.1，固定品质）。
- `AozheApi.setLearnedSpellLevel(player, spellId, level)`：设置等级（自动钳制到 1..maxLevel）。
- `AozheApi.castSpell(player, spellId)`：走正常玩家施法流程（需要主手法杖、已学习、冷却与法力满足，不吃法术槽加成）。
- `AozheApi.createWand(kind, quality, level, random)` / `getWandData(wandStack)`：生成/读取法杖。

## 3. 玩家/世界/怪物数据 API

- `getSynced/getLevel/getExp/getExpToNext/getMana/getMaxMana/getAltarTier/getMaxHealthBonus/getAttackBonus`
- `addExp/addLevels/consumeMana/setMana`
- `getMobLevel(entity)/isBoss(entityType)`
- `getArcaneConcentration(level,x,z)/getArcaneConcentrationNormalized/.../getManaRegenPerSecond`

## 4. 旧版独立技能 API（保留兼容）

`AozheApi.registerSkill(com.zeroday.aozhe.api.Skill)` + `AozheApi.castSkill(skillId, player)`，配合 `SkillContext`、`SkillCastResult`。  
这套是早期独立技能（目前只有 `arcane_bolt` 使用），**不接入法杖、技能书、奥秘台与 G 法术界面**；新内容请使用上面的 `AozheSpell`。

## 5. 自定义法术图标（客户端）

在 client entrypoint 中调用 `com.zeroday.aozhe.api.client.AozheClientApi.registerSpellIcon(spellId, renderer)`。  
图标会用于 G 法术界面（2 倍）与 Alt 法术槽 HUD（1 倍）。绘制区域为左上角 `(x, y)`、基准 16×16 逻辑像素，按 `scale` 放大。

```java
import com.zeroday.aozhe.api.client.AozheClientApi;
import com.zeroday.aozhe.api.client.SpellIconRenderer;

// 方式 A：字符像素图 + 调色板（'.' 透明，0-9a-f 为调色板下标）
AozheClientApi.registerSpellIcon(ID, SpellIconRenderer.pixelMap(
    new int[]{0xFFFFF2C8, 0xFFFF9A3D, 0xFFD9480F, 0xFF5A1A08},
    "................",
    "......0011......",
    ".....012211.....",
    "....01233211....",
    "....01233210....",
    ".....012210.....",
    "......0110......",
    ".......00......."
));

// 方式 B：任意自绘（原版纹理、graphics.fill/blit 等均可）
AozheClientApi.registerSpellIcon(ID, (graphics, x, y, scale) -> {
    // 在 (x, y) 起 16*scale 的区域内绘制，例如 graphics.fill(...)
});
```

## 6. 陷阱法术 / 洞察之眼探测 API

其他模组的陷阱类型法术可以通过注册 `TrapProvider` 接入洞察之眼与统一探测流程。内置冰霜陷阱已用 id `aozhe:frost_trap` 注册。

接口（`com.zeroday.aozhe.api`）：

- `AozheTrap`：
  - `ServerLevel level()`：陷阱所在世界（只扫描与探测玩家相同的 `ServerLevel`）
  - `Vec3 position()`：陷阱中心坐标
  - `int casterLevel()`：陷阱施法者等级；**高于**观察者等级时洞察之眼只有 0.5% 概率显示，否则 60%
  - `long expiresAtGameTick()`：到期绝对服务器 tick（`server.getTickCount()` 时间轴）；`<= now` 视为已过期不显示
  - `boolean isActive()`（默认 true）：陷阱是否仍存在/未被触发
  - `UUID casterId()`（默认 null）：放置者 UUID（可选）
  - `void onRevealedByInsight(ServerPlayer viewer, int durationTicks)`（默认空）：被洞察之眼发现时的回调（可选，如播放自定义提示/粒子）
- `TrapProvider`（函数式接口）：`Collection<? extends AozheTrap> getHiddenTraps(ServerPlayer viewer)`；仅在探测法术施放时由服务端主线程调用，返回当前隐藏陷阱（建议返回快照）。

`AozheApi` 新增方法：

- `registerTrapProvider(Identifier providerId, TrapProvider provider)`：注册陷阱提供者（模组初始化阶段调用；`aozhe:frost_trap` 已被内置占用）
- `unregisterTrapProvider(Identifier providerId)`：注销（内置 provider 不可注销）
- `getTrapProviderIds()`：当前已注册的提供者 id 列表
- `revealHiddenTraps(ServerPlayer viewer)`：按洞察之眼默认参数探测（20 格 / 60% / 高等级施法者陷阱 0.5% / 显示 200t），返回发现的陷阱数量
- `revealHiddenTraps(ServerPlayer viewer, double radius, double normalChance, double higherChance, int durationTicks)`：自定义探测法术复用

```java
import com.zeroday.aozhe.api.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import java.util.Collection;
import java.util.List;

public final class MyTrap implements AozheTrap {
    private final ServerLevel level;
    private final Vec3 pos;
    private final int casterLevel;
    private final long expiresAt;
    private boolean active = true;

    public MyTrap(ServerLevel level, Vec3 pos, int casterLevel, long expiresAt) {
        this.level = level; this.pos = pos; this.casterLevel = casterLevel; this.expiresAt = expiresAt;
    }
    @Override public ServerLevel level() { return level; }
    @Override public Vec3 position() { return pos; }
    @Override public int casterLevel() { return casterLevel; }
    @Override public long expiresAtGameTick() { return expiresAt; }
    @Override public boolean isActive() { return active; }
    @Override public void onRevealedByInsight(ServerPlayer viewer, int durationTicks) {
        // 可选：自定义提示音/粒子；统一陷阱标记由 aozhe 自动发送给 viewer
    }
}

// 初始化阶段注册（示例：MyTrapManager 自己维护 activeTraps）
AozheApi.registerTrapProvider(Identifier.fromNamespaceAndPath("mymod", "traps"),
    viewer -> MyTrapManager.activeTrapsSnapshot());

// 自定义探测法术/技能里可直接复用：
int found = AozheApi.revealHiddenTraps(player);                    // 洞察之眼默认规则
int found2 = AozheApi.revealHiddenTraps(player, 30.0, 0.8, 0.01, 200); // 30格 80% / 高等级1%
```

扫描规则：遍历所有提供者的陷阱 → 同维度、`isActive()`、未过期、距离 ≤ radius → 每个陷阱独立掷骰（陷阱 `casterLevel >` 玩家奥者等级用 `higherChance`，否则 `normalChance`）→ 成功的陷阱坐标通过 S2C `RevealTraps` 只发给探测玩家，客户端显示持续 `durationTicks` 的本地标记特效（地面警戒环、六臂雪花棱晶、竖直光柱、顶部菱形标记），并调用 `onRevealedByInsight`。提供者抛出的异常会被记录日志并跳过该提供者/陷阱，不影响其他陷阱扫描。

## 7. 元素 API（自然 / 冰 / 火 / 水 / 暗影 / 光明 / 毒 / 腐化 / 死亡 / 地狱 / 天堂 / 雷 / 金 / 土 / 风）

元素类型：`com.zeroday.aozhe.api.AozheElement`（final 类 + 注册表，固定 15 个内置元素，也允许其他模组注册自定义元素）。

内置常量（id 均为 `aozhe:<path>`，翻译键 `element.aozhe.<path>`，中/英语言文件已带）：

| 常量 | id | 中文 |
|---|---|---|
| `AozheElement.NATURE` | `aozhe:nature` | 自然 |
| `AozheElement.ICE` | `aozhe:ice` | 冰 |
| `AozheElement.FIRE` | `aozhe:fire` | 火 |
| `AozheElement.WATER` | `aozhe:water` | 水 |
| `AozheElement.SHADOW` | `aozhe:shadow` | 暗影 |
| `AozheElement.LIGHT` | `aozhe:light` | 光明 |
| `AozheElement.POISON` | `aozhe:poison` | 毒 |
| `AozheElement.CORRUPTION` | `aozhe:corruption` | 腐化 |
| `AozheElement.DEATH` | `aozhe:death` | 死亡 |
| `AozheElement.HELL` | `aozhe:hell` | 地狱 |
| `AozheElement.HEAVEN` | `aozhe:heaven` | 天堂 |
| `AozheElement.LIGHTNING` | `aozhe:lightning` | 雷 |
| `AozheElement.METAL` | `aozhe:metal` | 金 |
| `AozheElement.EARTH` | `aozhe:earth` | 土 |
| `AozheElement.WIND` | `aozhe:wind` | 风 |

`AozheElement` 方法：`id()`、`path()`、`namespace()`、`translationKey()`、`isBuiltin()`、`byId(String)`（支持 `"aozhe:ice"` 或内置短名 `"ice"`）、`byIdentifier(Identifier)`、`builtins()`、`all()`、`register(Identifier)` / `register(namespace, path)`（注册或获取自定义元素，同 id 幂等；名称翻译键 `element.<namespace>.<path>`）。

`AozheApi` 元素相关方法：

- `getElements()` / `registerElement(Identifier)`：列出全部元素 / 注册自定义元素。
- `registerSpellElement(Identifier spellId, AozheElement element)`：为法术设置或覆盖元素归属（`null` 移除）；`getSpellElement(spellId)` 查询（未归类返回 null）；`getSpellElements()` 返回全部归类只读快照。
- `registerEntityTypeElement(EntityType<?> type, AozheElement element)`：为生物/实体类型注册默认元素（`null` 移除）；`getDefaultEntityElement(type)` 查询。
- `getEntityElement(LivingEntity entity)`：读取实体当前元素——优先个体持久化归属，否则回退实体类型默认元素；服务端/客户端均可用（个体归属持久化到实体 NBT 并同步给追踪客户端）。
- `setEntityElement(LivingEntity entity, AozheElement element)`：设置个体元素（覆盖类型默认；`null` 清除个体覆盖回退默认）；`clearEntityElement(entity)` 等价清除覆盖。
- `registerEntityTypeElementResistance(EntityType<?> type, AozheElement element, double resistancePercent)`：注册实体类型对某元素的抗性百分比（正数减伤、负数增伤）；`getEntityElementResistance(entity, element)` 查询；`modifyElementDamage(target, element, damage)` 结算一次元素伤害（抗性 × 元素对立倍率）。
- **元素对立/克制表 API**：`ELEMENT_ADVANTAGE_MULTIPLIER`（1.5）、`ELEMENT_DISADVANTAGE_MULTIPLIER`（0.75）、`registerElementCounter(attacker, defender)`、`removeElementCounter`、`doesElementCounter`、`getElementCounters(AozheElement)`（它克谁）、`getElementsCountering(AozheElement)`（谁克它）、`getElementCounterMultiplier(attacker, defender)`、`getElementCounterMultiplierAgainst(target, attacker)`、`getElementCounters()` 全表快照。内置 30 条关系：每个元素克 2 种、被 2 种克（死亡与地狱互克）；规则：克制 ×1.5、被克 ×0.75、同系/无关/无元素 ×1.0，与元素抗性乘区独立相乘。

当前内置法术归类（可在初始化阶段用 `registerSpellElement` 覆盖或为未归类法术补充）：

| 元素 | 法术 id |
|---|---|
| 自然 | `aozhe:nature_burst`、`aozhe:rejuvenation`、`aozhe:thunder`、`aozhe:vines`、`aozhe:wind_step`、`aozhe:stone_wall`、`aozhe:shock_arrow` |
| 冰 | `aozhe:ice_hammer`、`aozhe:frost_trap`、`aozhe:frost_armor`、`aozhe:falling_ice` |
| 火 | `aozhe:fire_oil` |
| 水 | `aozhe:mirror_reflection` |
| 暗影 | `aozhe:shadow_step` |
| 光明 | `aozhe:paladin_shield`、`aozhe:purify`、`aozhe:insight_eye` |
| 毒 | `aozhe:thorns_skin` |
| 雷 | `aozhe:thunder_spear` |
| 未归类（保留扩展） | `aozhe:blade`（剑刃）、`aozhe:taunt_banner` 等 |

自定义生物/法术示例：

```java
// 注册元素生物默认元素（初始化阶段）
AozheApi.registerEntityTypeElement(MyEntities.FROST_WRAITH, AozheElement.ICE);

// 生成个体时覆盖/指定元素（持久化 + 同步客户端）
AozheElement element = AozheApi.getEntityElement(mob);   // 未设置返回类型默认，否则 null
AozheApi.setEntityElement(mob, AozheElement.CORRUPTION);
AozheElement current = AozheApi.getEntityElement(mob);   // AozheElement.CORRUPTION

// 给自定义法术归类 + 自定义元素
AozheElement arcane = AozheApi.registerElement(Identifier.fromNamespaceAndPath("mymod", "arcane"));
AozheApi.registerSpellElement(Identifier.fromNamespaceAndPath("mymod", "fireball"), AozheElement.FIRE);
AozheApi.registerSpellElement(Identifier.fromNamespaceAndPath("mymod", "arcane_blast"), arcane);

// 读取任意法术元素（内置或已注册）
AozheElement e = AozheApi.getSpellElement(ShadowStepSpell.ID); // AozheElement.SHADOW
AozheElement noElement = AozheApi.getSpellElement(BladeSpell.ID); // null（剑刃无元素）
```

说明：元素归属是纯数据/标签 API，不自动改动第三方法术的伤害公式；第三方法术可自行调用 `AozheApi.modifyElementDamage(target, element, damage)` / `getEntityElementResistance` / `getElementCounterMultiplierAgainst` 接入抗性与克制结算。内置法术与自然爆、落冰等已接入；特殊属性“元素轮转/元素反应”等现有机制通过 `SpecialAttrEngine.elementOf` 已同步使用法术归类（未归类法术继续以 spell path 作为元素标识）。



## 8. 公会 API 与护盾规则

入口：`com.zeroday.aozhe.api.GuildApi`（`AozheApi` 中同名代理方法也全部可用）；只读快照 `AozheGuild`。

- 查询：`getGuild(player)`、`getGuildByPlayer(uuid)`、`getGuildById(id)`、`getGuildAt(level,x,z)`、`isInGuild`、`isOwner`、`areTeammates`、`isInTerritory`、`isProtectedMember`、`distanceToBoundary(g,x,z)`、`getAimedGuild(caster)`。
- 操作（服务端、按控制中心规则校验）：`createGuild`、`renameGuild`、`invitePlayer`、`kickMember`、`setAntiCheat`、`expandTerritory`。
- 护盾/法术对接：
  - `isShieldProtected(target)`：目标（本公会领地内的公会成员，或公会核心）是否正处于有效护盾保护下。
  - `strikeShieldAtAim(caster, estimatedDamage)`：第三方攻击法术对施法者准星瞄准的最近非己方公会护盾/核心结算伤害，单次上限 100 万；`AozheSpell.isOffensive()` 为 true 的 API 法术已自动调用。
  - `clipBeamByShield(caster, level, origin, dir, maxRange)`：定向光束被沿途首个非己方公会护盾边界截断后的有效射程。
  - `absorbSpellDamage(target, attacker, amount)`：第三方非标准伤害路径的显式护盾兜底；返回 true 表示护盾吸收，调用方必须跳过后续扣血。
- **护盾保证范围**：经标准 `LivingEntity.hurtServer`（含 Fabric `ALLOW_DAMAGE`）对领地内本公会成员造成的任何来源伤害，只要护盾 > 0 且攻击者非本公会成员，全部计入护盾并取消该次伤害（即使这一下把盾打空，也不会有溢出伤害）；公会核心 `hurtServer` 同样先扣盾、破盾才会伤到核心；同公会玩家互相免疫伤害。**不保证范围**：第三方直接调用 `setHealth`/`kill`/`discard`/`remove`、绕过伤害事件的 Mixin/自定义伤害、非伤害效果（传送、药水效果、击退、吸取/删除物品、修改方块、爆炸破坏方块等）不属于伤害事件拦截范围；这类第三方法术必须自行调用 `absorbSpellDamage`（并避免绕过标准伤害事件），否则护盾不能阻止。非成员进入领地由反作弊按 tick 拉出边界；敌对怪物在领地内不生成并被定期推出。
- 公会勋章/核心模板（内部实现，非第三方稳定接口）：`GuildCoreTemplateScreen`、`GuildMedalScreen`、`GuildMedals`、`GuildMedalItem`；其他模组应通过客户端包/API 或自行交互，不直接依赖内部类。
