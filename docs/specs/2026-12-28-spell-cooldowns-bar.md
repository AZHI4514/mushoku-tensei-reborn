# 独立冷却与魔术快捷栏

每名玩家按术独立冷却。用 K 准备常用法术，战斗时看左栏，按 V 换术，按 R 施法。

- WHEN 一门术发动并进入冷却，SHALL 只阻止该玩家再施放同一 ID 的术。另一门同学派术可立刻开始，切换、移除再添加不重置冷却。耗魔、熟练度、施法锁、土枪与雷光起算点沿用原规则。
- WHEN 从 K 目录将已学且有效的术加入或移出，SHALL 由服务端核实。按加入次序，去重，最多 10 格。学会第 11 门不受限。移除当前术后选下一个，空栏不施法，引导回 K。新玩家第一门术自动入栏，以后手动添加。迁移无栏旧档时保留原所选及至多十门，主动清空的栏不回填。
- WHEN 在世界中按 V，SHALL 沿栏中有效术逐个前进，从末格回到首格，含冷却中的术，咏唱时锁定。列表、所选随存档、重生保留。
- WHEN 已同步有可用格，SHALL 在视野左边以现有像素图画紧凑栏，只标当前项和各自剩余冷却条。无文字说明、无空位占屏，F1 隐藏。K 的目录、熟练度和原有详情保留。
- 当前正式八术，不增加新法术。容量测试使用合成数据。无待裁决项。

参考 [Iron’s Spells ’n Spellbooks 的装槽方式](https://iron.wiki/#getting-started) 和[贴边与比例条](https://github.com/iron431/irons-spells-n-spellbooks/blob/1.21/src/main/java/io/redspace/ironsspellbooks/gui/overlays/ManaBarOverlay.java)。图像沿用本项目资源。
