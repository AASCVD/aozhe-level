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
