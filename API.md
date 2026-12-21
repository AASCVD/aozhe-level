# Aozhe Level 扩展 API

## 其他模组近战武器接入等级/品质/词条系统

在附属模组初始化阶段注册一次判定器（客户端、服务端都可调用；注册表为 JVM 静态，服务端初始化时注册即可）：

```java
import com.zeroday.aozhe.AozheMod;
import com.zeroday.aozhe.api.AozheApi;
import com.zeroday.aozhe.api.AozheWeaponApi;
import net.minecraft.world.item.ItemStack;

// 推荐：按物品实例注册
AozheApi.registerMeleeWeapon(AozheMod.id("my_mod_sword"), stack -> stack.is(MyModItems.MY_SWORD));

// 或者直接传 Item 列表
AozheApi.registerMeleeWeapon(AozheMod.id("my_mod_blades"), MyModItems.MY_SWORD, MyModItems.MY_DAGGER);
```

注册后自动获得：
- 合成台取出/玩家背包拾取时自动生成品质、等级（按玩家奥者等级）、词条、元素祝福，并写入攻击力面板属性
- 左侧词条面板、tooltip 品质/等级/词条显示、品质光泽
- 升级台升级（以太石规则）、`/aozhe test` 等现有逻辑兼容
- 近战命中的等级/品质攻击力、词条与元素伤害结算

手动控制（任务奖励、商店、Boss 掉落等）：

```java
// 按给定来源等级生成
MeleeWeaponData data = AozheWeaponApi.initializeMelee(stack, random, sourceLevel, null);

// 按玩家当前奥者等级生成
MeleeWeaponData data = AozheWeaponApi.initializeMeleeForPlayer(serverPlayer, stack);

MeleeWeaponData current = AozheWeaponApi.getMeleeData(stack);
current.level = 10; current.quality = MeleeQuality.RARE; current.save(stack);
AozheWeaponApi.reapplyMeleeAttributes(stack);
```

取消注册：`AozheApi.unregisterMeleeWeapon(Identifier id)`。

## 其他模组盔甲

默认所有带原版 `EQUIPPABLE`（HEAD/CHEST/LEGS/FEET）组件的物品自动接入 `ArmorQualitySystem`（品质/等级/56条词条/额外减伤/耐久/工具提示）。非标准物品可用：

```java
AozheApi.registerArmorType(AozheMod.id("my_mod_armor"), stack -> stack.is(MyModItems.MY_ARMOR));
ArmorQualitySystem.Data data = AozheWeaponApi.initializeArmorForPlayer(serverPlayer, stack);
```

## 法杖

其他模组可直接构造本模组的 `WandItem(kind, properties)` 注册为物品使用，自动拥有法杖数据、法术槽、聚法台与词条面板；`kind` 为 0..21（对应现有法杖外观/元素）。

## 已有 API

等级/经验/法力/属性点/公会/法术/技能/陷阱/元素克制等继续通过 `com.zeroday.aozhe.api.AozheApi` 访问，见 `src/main/java/com/zeroday/aozhe/api/`。

## 其他模组自定义特殊属性（CustomSpecialAttribute）

```java
Identifier myAttr = AozheMod.id("my_mod_lifesteal");
AozheApi.registerSpecialAttribute(myAttr, new CustomSpecialAttribute() {
    @Override
    public float modifyIncomingDamage(ServerPlayer p, ItemStack stack, double value, DamageSource src, float amount) {
        return amount * (float) (1.0 - value * 0.01); // value=10 -> 减伤10%
    }
    @Override
    public float modifyOutgoingDamage(ServerPlayer p, ItemStack stack, double value, LivingEntity target, DamageSource src, float amount) {
        return amount * (float) (1.0 + value * 0.01);
    }
    @Override
    public double modifySpellDamage(ServerPlayer p, ItemStack stack, double value, Identifier spellId, double amount) {
        return amount;
    }
    @Override
    public void onEquippedTick(ServerPlayer p, ItemStack stack, double value) { }
});

// 附着到任意武器/盔甲，value 为自定义倍率/百分比数值；工具栏自动显示 ◆
AozheApi.addSpecialAttribute(weaponStack, myAttr, 15.0);
AozheApi.removeSpecialAttribute(weaponStack, myAttr);
Map<Identifier, Double> attrs = AozheApi.getSpecialAttributes(weaponStack);
```

- 受击：装备的头/胸/腿/脚/主手全部属性依次调用 `modifyIncomingDamage`（无视护甲伤害跳过）
- 近战：主手近战最终伤害后调用 `modifyOutgoingDamage`
- 法术：`AozheSpellContext.scaleDamageWithWand` 计算后调用 `modifySpellDamage`
- 装备每 20 tick 调用一次 `onEquippedTick`
- 显示：近战/盔甲 tooltip 自动追加 `◆` 属性名；默认读取语言键 `aozhe_custom.<namespace>.<path>`；可在 `displayName(Identifier,double)` 自定义文本
- 未注册的属性 ID 或回调抛异常会被忽略，不影响其他属性
