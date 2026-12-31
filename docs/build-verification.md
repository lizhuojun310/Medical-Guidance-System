# 编译验收记录

日期：2026-12-30
环境：Daytona 沙盒（daytona-large，4 vCPU / 8 GiB / 10 GiB），Temurin JDK 17.0.13，Android SDK platform 37 / build-tools 37.0.0，Gradle 9.3.1
代码：main 89de4ab + 分支 fix/build-default-web-client-id（fb90816、62a3ffa）

## 结果

- `:app:assembleDebug` BUILD SUCCESSFUL in 44s，产物 app-debug.apk 32 MB。
- `:app:testDebugUnitTest --tests com.example.TriageRuleEngineTest` BUILD SUCCESSFUL in 24s，4 个用例全过：胸痛红旗拦截、没有胸痛否定不拦截、咳嗽发热兜底呼吸内科、膝盖痛兜底骨科。

## 发现并修复（已合并 main，08739ff）

1. `R.string.default_web_client_id` 编译期不存在（google-services.json 无 OAuth 客户端时不生成该资源），AuthHelper 两处引用导致编译失败。改为运行时 getIdentifier 查找，缺失时走未登录/报错分支。
2. `debug.keystore` 不在仓库，debug 签名配置指向它，克隆后无法打包。沙盒内用 keytool 生成临时 debug keystore 后打包成功。已按复核意见去掉自定义 debug 签名配置，改用默认 debug 签名，克隆即可打包。

## 沙盒侧调整（未提交）

- settings.gradle.kts 临时删除 foojay-resolver 插件行（沙盒网络拉不到该插件）。
- local.properties 指向沙盒 SDK 路径。

## 2026-12-31 三项测试缺口补齐

新增 5 个用例（`TriageRuleEngineTest`，由 7 个增至 12 个），只用模拟数据，未改功能行为：

1. `followUpRedFlagIntercepted`：首条正常描述不拦截，追问后续消息补充「现在胸痛得厉害」同样触发红旗拦截，deptId 为 emergency。
2. `aiTimeoutFallsBackToRules`：真实触发 `TimeoutCancellationException` 后走规则兜底，咳嗽发热推荐 respiratory，reasoning 含命中关键词。
3. `aiInvalidJsonFallsBackToRules`：非法 JSON 解析抛异常后走规则兜底，胃痛腹泻推荐 gastro，reasoning 含命中关键词。
4. `fallbackRemainingDeptIds`：补齐 cardiology / gastro / neurology / pediatrics / ophth / derm 的 deptId 断言，并断言均存在于 HospitalCatalog。
5. `allCatalogDeptIdsReachableByFallback`：HospitalCatalog 全部 8 个科室均可由兜底规则命中，deptId 集合与目录一致。

### 实跑结果

- 环境：Daytona 沙盒 android-large（4 vCPU / 8 GiB），Temurin JDK 17.0.13，kotlinc-jvm 2.2.20，JUnit 4.13.2。
- 方式：沙盒网络拉不到 Gradle 发行包（services.gradle.org 不通），本次未跑 `:app:testDebugUnitTest`；改用 kotlinc 编译仓库原文件 `TriageRuleEngine.kt`、`HospitalCatalog.kt` 与单测文件实跑，`R`、科室/医生数据类、`TriageResult/TriageUrgency` 用与源码字段一致的最小桩替代（不参与被测逻辑）。
- 结果：`OK (12 tests)`，12 个用例全部通过，0 失败。

### 覆盖范围说明（非全覆盖）

- 已覆盖：红旗首次拦截与变体、否定不误报、追问后续消息红旗、AI 超时与非法 JSON 两条兜底触发路径（规则层）、全部 8 个目录科室 deptId 断言、空输入、未知症状兜底。
- 仍未覆盖：ViewModel 层真实 AI 调用与流式追问的集成行为、Firebase/预约/缴费等模块、UI 与真机行为、Gradle `testDebugUnitTest` 全量单测（含 Robolectric 用例）本次未实跑。补齐三项缺口不等于测试全覆盖。
