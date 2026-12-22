# 奥者等级（自然等级）更新日志


> 2026-12-22：已回退到0.4.52，0.4.53-0.4.55的元素攻击扩展全部撤回。

---

## 0.4.55（2026-12-22，元素攻击再重做：传说超级法术+240张独立图标）

### 威力/机制重做
- 品质梯度：quick普通40伤害/0.5s/2%/7s；trick稀有95/1.0s/5%/22s并+10%破抗+元素诡术；heavy史诗560/2.4s/10%/40s，贯穿射线全部敌人+35%破抗；ultra传说2200/5s/18%/180s，贯穿全部敌人+65%破抗+落点冲击波（单体副效果也带5格冲击波，AOE副效果范围额外×1.25）并附加元素诡术效果+在地形炸坑（单体3.5格/AOE最大8格，跳过基岩流体方块实体），施法后虚弱II/缓慢II/饥饿II 8秒并损失12%最大生命。
- 副效果：long射程40单体×1.0/CD1.0；short射程12单体×1.35/CD0.8；long_aoe射程36半径10×0.95/CD1.2；short_aoe射程16半径7×1.15/CD1.0。
- 射线命中函数改findEntitiesOnRay返回按距离排序列表；heavy/ultra贯穿；zh/en 240法术文案同步。

### 图标/特效
- 240个法术全部独立图标：spell_elem_<element>_<type>_<sub>.png 32/16，每个组合独立文件；元素专属像素纹章（叶/冰晶/火焰/水滴/暗影眼/光耀日/毒滴/腐化涡/死神骷髅/炼狱角门/天罚翼环/闪电/金属剑盾/大地山岩/疾风弧），类型边框构图（普通斜速线、稀有三角符文、史诗金框冲击、传说金红双框新星王冠），副效果独立角标（远距矛箭/近距角框/远域外环菱形/近域内环爆点）；SpellIcons扩容400动态kind100..339一法术一贴图。
- 特效加强：kind34射线宽度quick0.11/heavy0.34/trick0.22/ultra0.78，ultra光束寿命26t/爆发46t；客户端回收调整32/48t；保留15元素三色、脉冲环、落点三环/地面环/放射碎片/ultra垂直光柱。
- version=0.4.55；selftest297/297；本地部署，未上传网站。

---

## 0.4.54（2026-12-22，元素攻击法术品质重做+全元素特效）

### 平衡重做
- 品质梯度：quick普通、trick精良、heavy史诗、ultra传说。
- 主类型：quick42伤害/10t/2%法力/160t冷却；trick65/24t/4%/400t并强化元素特殊机制；heavy320/50t/8%/700t +20%破抗；ultra900/80t/12%/1500t +35%破抗且附加元素诡术效果，施法后虚弱II/缓慢II/饥饿II 160t并损失10%最大生命。
- 副效果：long射程36单体×1.0/CD1.0；short射程14单体×1.25/CD0.8；long_aoe射程32半径8×0.95/CD1.15；short_aoe射程16半径6×1.10/CD1.0。
- zh/en 240法术 stats/desc/tag按品质重生成。

### 特效重做
- 新增 SpellVfxEntities.ELEMENTAL_ATTACK_VFX(kind34) 并在AozheClientMod注册SpellVfxRenderer，避免renderer null崩溃。
- 服务端每个元素法术生成射线VFX(style=-(元素索引*10+类型序+1)，linkEnd=impact-start)与落点爆发VFX(style=元素*1000+类型*100+半径)，客户端kind34 16t/40t回收，server tick kind34直接返回。
- SpellVfxRenderer.renderElementalAttack：15元素专属三色渐变；射线含抖动/闪电锯齿/多层光球+菱形核心+流动脉冲环+落点爆环；落点爆发含中心多层球、扩散双/三环、地面环、放射碎片、ultra额外大范围三环与垂直光柱、lightning额外电弧碎片；按heavy/quick/ultra/trick区分粗细和规模。
- selftest297/297；version=0.4.54；本地部署，未上传网站。

---

## 0.4.53（2026-12-22，扩展240个元素攻击法术矩阵）

### 新增
- 新 ElementalAttackSpells：15内置元素(nature/ice/fire/water/shadow/light/poison/corruption/death/hell/heaven/lightning/metal/earth/wind) × 4主类型 × 4副效果 = 240个唯一法术，全部注册SpellRegistry。
- 主类型：heavy(高伤190/吟唱3.5s/法力6%/冷却30s/品质稀有)；quick(低伤48/吟唱0.6s/法力2%/冷却8s/普通)；ultra(超高伤460/吟唱5s/法力10%/冷却60s/史诗，施法后虚弱II+缓慢II+饥饿II 6s并自损5%最大生命)；trick(低伤28/吟唱1.5s/法力3%/冷却15s/优秀，15元素各自特殊机制：毒/冻缓/点燃/击退水下呼吸/致盲隐身/标记治疗/剧毒/凋零/处决/点燃饥饿/圣光治疗/闪电链3目标/破甲击退/减速抗性/击飞加速)。
- 副效果：long(射程32单体/伤害×0.9/CD×1.0)、short(射程12单体/伤害×1.15/CD×0.8)、long_aoe(射程28/半径6/伤害×0.85/CD×1.2)、short_aoe(射程14/半径4/伤害×1.0/CD×1.0)。伤害遵循元素抗性/对立表、CastRuntime倍率与特殊属性；视线射线命中、AOE球范围伤害、公会护盾拦截、法术击杀经验。
- 粒子束/落点元素粒子与音效；60张元素×类型32/16图标(spell_elem_<element>_<type>.png)；SpellIcons扩容动态映射kind100..159；WandSpellScreen生成法术样式/描述/配色；zh/en生成240×4条翻译(name/tag/stats/desc)。
- 自检新增矩阵断言(240唯一/15元素/4类型/4副效果/60 ultra)，selftest297/297 passed。
- version=0.4.53；本地部署，未上传网站。

---

