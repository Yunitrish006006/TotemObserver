# Nexus 協定 7 Observer 驗證檢查點

## 工作邊界

- taskId：`nexus7-observer-integration`。
- 目標／主要概念：完成本機 Nexus 多跳路線更新的 Observer 正式畫面整合驗證。
- 讀取範圍：Nexus、Observer 與相關 Core／模組 provider 契約及測試。
- 寫入範圍：TotemNexus、TotemObserver；其他模組尚未取得擴充授權。
- 完成條件：Client GameTest、正式打包環境、跨模組輸入／清理與三 JVM E2E 通過，並取得獨立審查。
- 停止邊界：不提交、推送或發布；缺少其他模組修改權限時保留阻礙，不將失敗測試標成完成。

## 來源與本次修改

- TotemObserver：`feat/world-debug-scene-slice`，HEAD `3fc14e848500fe711e67a2611dc24ecee40dda72`。
- TotemNexus：`master`，HEAD `0bda1a909e40d8f8d945152eadc87156ba1f21f2`。
- 兩個工作區都有既有未提交改動；上述 HEAD 不包含本次開發內容。
- 沿用前次 Observer 協定 7 相容表、地形 relay 與單元測試修復。
- 本次 Observer 修改：`build.gradle`、`README.md`、`ObserverOwnedE2eSnapshots`、`ObserverNexusE2eBridge`、`ObserverE2eCommon`、`ObserverAbsentOwnerProviderAssertions`、`ObserverCrossModuleProductionSenderClientGameTest`、`ObserverNexusIntegrationFixture`、兩個 E2E 顯示／啟動腳本及本文件。
- 本次 Nexus 修改：`NexusOwnedScreen` 的 Escape 判斷，以及 `NexusObserverProviderClientGameTest` 的實際按鍵測試。
- 平台：Java 25、Minecraft 26.3、Loader 0.19.5、Fabric API 0.160.5+26.3；Nexus 使用倉庫設定的 modern-yarn，Observer 使用其正式命名設定。

## 已取得證據

- Nexus 完整地圖 Client GameTest 與正式打包環境測試通過：`/tmp/nexus-map-runtime-validation.log`，退出碼 0。
- 已檢視原生 1280×720 的 Observer 路線與多中繼路線截圖，時間、成本、干擾與風險資訊可讀。
- Nexus 修正 Escape 後，`test assemble`、Observer 專項 Client GameTest 與正式環境測試再次通過：`/tmp/nexus-observer-escape-validation.log`，退出碼 0。
- Nexus 單元測試報告：87 個測試套件、481 個測試，失敗／錯誤／略過皆為 0。
- Nexus 專項跨模組整合通過：`/tmp/observer-nexus-integration-keycodes-validation.log`，退出碼 0；六個正式畫面截圖位於 `build/run/integrationClientGametest/screenshots/`。
- Observer 單元測試／組裝及整合、E2E 測試編譯通過：`/tmp/observer-nexus7-build-validation.log`。
- Observer 完整 Client GameTest 與正式打包環境測試通過：`/tmp/observer-client-runtime-validation.log`，退出碼 0。
- 缺席 provider 案例實際送出協定 7；截圖仍沿用歷史檔名 `owner-absent-nexus-protocol-six-map-unsupported.png`，檔名不是協定判斷依據。
- 所有權／無 framebuffer 靜態檢查與 `git diff --check` 通過；沒有將靜態檢查視為執行時證據。

## 發現的問題與剩餘驗證

- Minecraft 26.3 的 `InputConstants.KEY_ESCAPE` 為 41，原整合測試硬編碼為 256。
- Remnant 正式畫面已使用遊戲常數；測試修正後其 Escape 案例通過。
- Nexus 正式觀察畫面原本也使用 256，已在本次修正，兩種執行環境均複驗通過。
- Automata、Locksmith、Villagers 的正式觀察畫面仍使用 256，位於目前寫入範圍外；已請求擴充授權，尚未修改。
- 全模組整合測試在 Automata Escape 斷言失敗：`/tmp/observer-nexus-focused-integration.log`。該次因篩選參數未送入遊戲 JVM，實際執行全部模組；不能算 Nexus 專項成功。
- 已將篩選參數移到 Loom `vmArg`，預設仍為 `all`，明確使用 `-PobserverIntegrationFocus=nexus` 才執行 Nexus 專項。
- Nexus 專項曾因測試夾具的縮放／平移舊鍵碼失敗，已改用 `KEY_EQUALS`、`KEY_DOWN`、`MOD_SHIFT`，複驗通過。
- 三 JVM E2E 曾分別暴露無特權顯示後端、目標受生物傷害、Automata 測試編碼器及新版 Nexus 地圖登錄資料問題；各次失敗證據均保留於對應的 `build/e2e/results-*-failure-20261104/` 目錄。
- E2E 專用目標加入伺服器端傷害保護，保留生存模式與觀察授權檢查；每次伺服器執行仍由 Gradle 建立獨立臨時世界，沒有覆寫既有世界。
- Nexus 地形測試資料已先寫入原版 MapSavedData，再以 `NexusMapRecordSavedData.bootstrap` 建立新版 Nexus 地圖登錄，最後建立 Space Unit 綁定；衝突會立即使測試失敗。
- 修復後完整三 JVM E2E 通過，退出碼 0；`observer-native-nexus-terrain-ok.txt`、`observer-native-nexus-map-ok.txt`、`observer-complete.txt` 與 `server-cleanup-ok.txt` 均已產生，且沒有 failure marker。
- 獨立審查尚未進行；已請求唯讀審查代理授權，尚未收到答覆。

## 下一步

Nexus／Observer 的 Nexus 專項修復與執行驗證已完成。全模組整合及獨立審查仍屬後續工作，且受上述授權邊界約束。
