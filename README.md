# 知乐记账

个人接单经营管理 App（Android，Kotlin + Jetpack Compose + Material3，不依赖 miuix）。记录课程设计等项目的合同金额、多次回款、多次成本、平台佣金，并区分「预计利润」与「已结清利润」。

## 页面

底部四个 Tab：**首页 / 项目 / 订单 / 设置**

- **首页**：核心利润卡（已结清利润 + 预计利润分开显示、互不重复）、经营数据（待回款、已到账、平台待放款、已垫付成本、待付佣金、进行中订单）、待处理事项（待制作、待交付、待回款、待付佣金）、最近订单。
- **项目**：名称、描述、创建日期、默认佣金比例、订单数、累计收入、累计成本、预计利润、已结清利润；项目卡片可长按或点 ⋮ 置顶 / 上移 / 下移 / 置底。
- **项目详情**：统计卡、订单列表（⋮ 可排序）、已到账记录等。
- **订单**：列表 + 筛选（全部 / 进行中 / 待回款 / 已完成 / 已取消）；订单详情分三区：
  1. 业务进度：已下单 → 制作中 → 待交付 → 已交付 → 已完成（可取消，取消后不计入统计）
  2. 资金进度：回款记录（直接收款 / 平台交易，支持定金 + 尾款多次收款、平台待放款 → 放款到账、平台手续费）、登记平台放款、标记收款到账、编辑 / 删除记录
  3. 成本与佣金：成本记录（名称、金额、支付日期、支付状态，可追加、标记已支付、删除）、佣金（按比例或手动金额，可多次登记实际支付）
- **设置**：默认佣金比例、账本导出 / 导入（兼容旧版 JSON）、清空全部数据、检查更新、版本信息、本地存储说明。

## 计算口径

金额全部用 `Long` 分存储，比例计算用 `BigDecimal` 四舍五入到分（`HALF_UP`）。

- **预计成本**：有成本记录时为全部记录之和；没有成本记录时回退订单的「预计成本」。
- **已支付成本**：成本记录中 `paid = true` 的金额之和；待支付成本不计入实际支出，但计入预计利润。
- **应付佣金**：
  - 比例模式：`max(0, 合同金额 − 成本基数) × 佣金比例`（成本基数默认 = 订单成本，可单独调整；佣金比例默认取项目默认比例，订单可改）
  - 手动模式：直接填写佣金金额
- **已付佣金**：佣金支付记录之和；**待付佣金** = `max(0, 应付佣金 − 已付佣金)`（状态：未付 / 部分 / 已付 / 无佣金）。佣金没付也计入利润。
- **回款**：
  - 直接收款：`received = true` 时计入已到账
  - 平台交易：客户已付款、平台未放款 → 计入「平台待放款」，不算已到账；登记放款到账后按 `金额 − 平台手续费` 计入实际到账；平台手续费在放款到账时才计入利润
  - 客户待付款 = `max(0, 合同金额 − 客户已付总额 − 平台待放款)`
  - **结清**：合同金额 > 0 且 `客户已付总额 ≥ 合同金额`；合同金额为 0 时需业务状态为已完成
  - 资金状态：已结清 / 平台待放款（有待放款时）/ 部分到账 / 未收款
- **预计利润**（未结清订单）：`合同金额 − 预计成本 − 应付佣金 − 已到账佣金对应的平台手续费`
- **已结清利润**（已结清订单）：`合同金额 − 已支付成本 − 应付佣金 − 已到账的平台手续费`
- 首页「已结清利润」只累计已结清订单；「预计利润」只累计未结清订单，两者不重复。取消订单、软删除记录不参与统计。
- 利润 ≠ 现金余额；订单取消 / 退款通过标记取消及编辑回款 / 成本记录调整。

## 数据与迁移

- 本地存储：`SharedPreferences` 文件 `zhile_projects`，v2 账本 key 为 `ledger_v2`。
- 旧版（知乐记账 1.x，`ledger_v1`）首次启动时自动迁移，**旧 key 原样保留**：
  - 项目：`note → description`，`start → createdAt`
  - 订单：`title → name`，`date → createdAt`，`price/cost → 合同金额/预计成本（分）`，`costBase = 预计成本`，比例缺失按 40%
  - 订单生成一条「成本」记录（旧版成本视为已支付，支付日期 = 订单日期）
  - 已收货订单生成一条直接收款记录（金额 = 售价，收款日期 = 收货日期）；已付佣金生成一条佣金支付记录
  - 旧版手工流水（`entries`）原样保留为「历史手工流水」
- 导出 JSON 包含 `version: 2`、`projects / orders / costs / payments / commissions / entries`；导入同时兼容 v1、v2，合并时按 id 去重，缺失/软删除的项目自动跳过，并先给出导入预览。
- 软删除（`deletedAt`）：删除项目会级联删除其订单；订单、成本、回款、佣金记录删除后不再计入统计。

## 工程结构

```
compose/                              Android 工程
  app/src/main/java/com/zhile/jizhang/
    MainActivity.kt                   入口、四个 Tab、页面栈路由
    data/Format.kt                    金额（分）格式化与解析、日期工具
    data/Model.kt                     数据模型与 JSON 读写
    data/Calc.kt                      利润 / 回款 / 佣金 / 汇总计算（纯函数）
    data/Store.kt                     本地存储、v1 迁移、导入导出
    data/Updater.kt / UpdateCenter.kt 检查更新与下载
    ui/theme/Ui.kt                    浅色蓝白主题与基础组件
    ui/Widgets.kt                     订单摘要卡、排序菜单
    ui/screens/                       Home / Projects / Orders / ProjectDetail /
                                      ProjectEdit / OrderDetail / OrderEdit / Settings
  app/src/test/java/com/zhile/jizhang/data/CalcTest.kt   计算逻辑单元测试
  version.txt                         versionCode / versionName（发版时自增）
keystore/zhile-release.jks            签名密钥（storePassword/keyPassword zhile2026，alias zhile）
version.json                          更新清单备份
发版.sh                               一键升版本 → 编译 release → 建 GitHub Release
```

## 构建与测试

需要 JDK 17、Gradle 8.13、Android SDK（compileSdk 36 / build-tools 36.0.0）。

```bash
export JAVA_HOME=D:/重要文件/Tools/jdk
export ANDROID_HOME=D:/重要文件/Tools/android-sdk
cd compose
gradle :app:assembleDebug          # debug 产物（与 release 同签名）
gradle :app:assembleRelease        # release 产物：app/build/outputs/apk/release/app-release.apk
gradle :app:testDebugUnitTest      # 运行 CalcTest 计算逻辑单元测试
```

> 注意：工程路径含中文时，`gradle.properties` 里不要加 `-Dfile.encoding=UTF-8`——Windows 上测试进程读取 `@argfile` 类路径会用系统编码，导致 `ClassNotFoundException`。

## 发版

```bash
GH_TOKEN=<GitHub token> bash 发版.sh "更新说明" [版本名]
```

发版脚本会把 `compose/version.txt` 的 versionCode 加一、编译 release、复制成 `zhile-<版本名>-b<versionCode>.apk` 与 `zhile-latest.apk`，并发布到 `xuekele0717/zhile-jizhang` 的 GitHub Release。App 内「检查更新」读取该仓库 latest release 的 `zhile-<版本名>-b<versionCode>.apk`。
