# Changelog / 更新日志

## 1.5.0 — Unreleased / 开发中

### English

1. Added: Card slot bags can link to AE2 wireless access points to supply materials for configuration-card actions.
2. Added: Building Gadgets 2 building and exchanging can apply the configuration card held in the off hand.
3. Fixed: Moving a card slot bag or using its materials while a menu is open no longer duplicates, loses or overwrites its contents.
4. Fixed: Upgrade installation now uses actually extracted materials, preventing free upgrades from renamed items or failed extraction.
5. Fixed: Clearing and downgrading preserve existing output and return unused materials when extraction or upgrade processing fails.
6. Fixed: Card and bag actions enforce access and range checks, with batch operations limited to 4096 selected blocks and 256 machines.
7. Fixed: Stale menu actions no longer affect newly opened menus, and multiplayer now requires matching mod protocols.
8. Fixed: Corrected configuration-card and BG2 compatibility hooks and isolated client GUI code from dedicated servers.
9. Fixed: IPN screen compatibility no longer rewrites configuration files or overwrites existing settings.
10. Fixed: One-click machine upgrade transfers settle actual changes to prevent duplicated or lost upgrade items on failure.
11. Optimized: AE2 material extraction and crafting-request compatibility, with clear diagnostics when integration fails.
12. Fixed: BG2 integration captures the card at build time, prevents incorrect pastes after item switches, overlapping builds or world changes, and limits work per tick.
13. Fixed: Factory upgrades extract materials before applying changes, refund unapplied steps and clearly report partial completion.
14. Optimized: Standard factories use native installers, and machine conversions without a safe upgrade-data export are rejected.
15. Optimized: Updated Minecraft 1.20.1 compatibility for Forge 47.4.29 and Curios 5.14.1, while selecting JEI 15.20.0.135 to avoid the known dedicated-server recipe display regression.
16. Fixed: Restored clean factory item stacking compatibility with Mekanism Extras 1.5.0 while retaining the older factory item target.

### 中文

1. 新增：卡槽包可绑定 AE2 无线接入点，为配置卡操作提供材料。
2. 新增：Building Gadgets 2 建造与替换支持联动副手配置卡。
3. 修复：移动卡槽包或在界面打开时取用材料不再复制、丢失或覆盖袋内物品。
4. 修复：升级安装按实际扣除材料结算，避免改名物品或取料失败造成免费升级。
5. 修复：清除与降配正确处理已有输出，取料或升级异常时退还未使用材料。
6. 修复：配置卡与袋子按钮统一校验操作权限和范围，批量操作限制为4096格选区及256台机器。
7. 修复：过期界面操作不再作用于新菜单，联机双方须使用匹配的模组协议。
8. 修复：配置卡和BG2兼容注入的加载问题，并隔离专用服务器不应加载的客户端界面代码。
9. 修复：IPN界面兼容不再改写用户配置文件，避免覆盖已有设置。
10. 修复：机器界面一键装卸按实际变更结算，避免异常时升级卡重复或丢失。
11. 优化：AE2取料和合成请求兼容性，并为兼容失败提供明确日志。
12. 修复：BG2联动保存建造时的配置卡，避免换手、重复建造或切换世界后误用配置，并限制每刻处理量。
13. 修复：工厂升级先实际扣取材料，未执行的步骤退还材料，部分完成时明确提示。
14. 优化：标准工厂复用原生安装器，并拒绝无法安全导出升级数据的机器迁移。
15. 优化：更新 Minecraft 1.20.1 下 Forge 47.4.29 与 Curios 5.14.1 的兼容基线，JEI 选用 15.20.0.135 以避开已知独服配方显示回归。
16. 修复：恢复 Mekanism Extras 1.5.0 干净工厂物品的堆叠兼容，并保留旧版工厂物品适配。
