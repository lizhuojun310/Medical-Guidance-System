# 编译验收记录

日期：2026-12-30
环境：Daytona 沙盒（daytona-large，4 vCPU / 8 GiB / 10 GiB），Temurin JDK 17.0.13，Android SDK platform 37 / build-tools 37.0.0，Gradle 9.3.1
代码：main 89de4ab + 分支 fix/build-default-web-client-id（fb90816、62a3ffa）

## 结果

- `:app:assembleDebug` BUILD SUCCESSFUL in 44s，产物 app-debug.apk 32 MB。
- `:app:testDebugUnitTest --tests com.example.TriageRuleEngineTest` BUILD SUCCESSFUL in 24s，4 个用例全过：胸痛红旗拦截、没有胸痛否定不拦截、咳嗽发热兜底呼吸内科、膝盖痛兜底骨科。

## 发现并修复（独立分支，未合 main）

1. `R.string.default_web_client_id` 编译期不存在（google-services.json 无 OAuth 客户端时不生成该资源），AuthHelper 两处引用导致编译失败。改为运行时 getIdentifier 查找，缺失时走未登录/报错分支。
2. `debug.keystore` 不在仓库，debug 签名配置指向它，克隆后无法打包。沙盒内用 keytool 生成临时 debug keystore 后打包成功。建议：把 debug.keystore 加入仓库（仅 debug 用途）或改用默认 debug 签名。

## 沙盒侧调整（未提交）

- settings.gradle.kts 临时删除 foojay-resolver 插件行（沙盒网络拉不到该插件）。
- local.properties 指向沙盒 SDK 路径。
