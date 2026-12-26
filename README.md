# 知乐记账

个人接单经营管理 App（Android，Kotlin + Jetpack Compose + Material3，不依赖 miuix）。记录课程设计等项目的账号、合同金额、多次回款、多次成本、平台佣金与账号运营成本，并区分「预计利润」与「已结清利润」。

## 页面

底部固定 5 个 Tab（Android / 小米 HyperOS 风格简洁界面）：**首页 / 项目 / 订单 / 账号 / 我的**

- **首页**：日程问候 + 简约主卡（本月经营利润 = 本月订单利润 − 本月运营成本）＋ 预计利润 / 已结清利润 ＋ 2×2 资金（已到账、客户待付款、平台待放款、已垫付成本）＋ 订单进度（进行中 / 待交付 / 待回款 / 待付佣金，点击直接跳到对应筛选的订单列表）＋ 最近订单。
- **项目**：搜索 + 按账号筛选；卡片显示名称、账号、编号、状态、订单数、项目收入、订单利润、已到账 / 待回款 / 待付佣金；点 ⋮ 可置顶 / 上移 / 下移 / 置底。项目利润不扣账号运营成本。
- **项目详情**：预计总利润主卡、经营数据、项目信息、订单列表（状态可直接推进、⋮ 可排序）、回款情况、佣金情况、历史手工流水与删除项目。
- **订单**：列表 + 搜索 + 筛选（全部 / 进行中 / 待交付 / 待回款 / 平台待放款 / 待付佣金 / 已结清 / 已完成）；列表与详情中的业务状态可直接点击推进（已下单 → 制作中 → 待交付 → 已交付 → 已完成，交付日期用底部弹层选择），回退 / 取消 / 直接完成收在「更多」里；订单详情分三区，回款、成本、佣金、退款均用底部快捷弹层录入：
  1. 业务进度：已下单 → 制作中 → 待交付 → 已交付 → 已完成（可取消，取消后不计入统计）
  2. 资金进度：回款记录（直接收款 / 平台交易，支持定金 + 尾款多次收款、平台待放款 → 放款到账、平台手续费、退款）、登记平台放款、标记收款到账、编辑 / 删除记录
  3. 成本与佣金：成本记录（名称、金额、支付日期、支付状态，可追加、标记已支付、删除）、佣金（按比例或手动金额，可多次登记实际支付）
- **账号**：运营账号（名称、自动编号、启用日期、状态 运营中/暂停/已停用、默认补单单价 4 元/次、备注）；账号详情展示本月经营利润、本月订单利润、本月运营成本、累计运营成本、待付运营成本、项目列表、关联项目、运营成本明细（可按类型筛选）；支持底部快捷录入补单（次数 × 单价实时合计）/ 推广 / 其他费用；运营成本分「补单费用 / 推广费用 / 其他运营成本」三类，支持补录、编辑、删除、已支付/待支付。
- **我的**：个人资料（本地）、外观设置（浅色 / 深色模式，立即生效）、默认佣金比例、数据备份与恢复（导出 / 导入 / 清空，兼容旧版 JSON）、关于知乐记账（检查更新、版本信息）、本地存储说明。

## 账号 / 项目 / 订单层级

- 一个运营账号可以管理多个项目；一个项目只能属于一个账号；一个项目可以有多个订单。
- 账号运营成本只记在账号下，不分摊到项目或订单。
- 账号经营利润 = 该账号订单利润合计 − 该账号运营成本；整体经营利润 = 所有账号订单利润 − 所有账号运营成本（不重复扣）。
- 停用账号保留历史数据，不影响统计与查看。

## 订单编号规则

`ZLNN-P<序号>-<YYYY.MM.DD><类别>`，例如 `ZLNN-P1-2026.12.24机械设计`：

- 前缀固定 `ZLNN-P`；序号取现有订单中该前缀的最大序号 + 1；
- 日期为创建日期，点号分隔（`2026.12.24`）；
- 类别默认可选 `机械设计 / 土木工程 / 数媒`，也可以自定义填写，跟在日期后；
- 编辑现有订单不改变其单号。

## 计算口径

金额全部用 `Long` 分存储，比例计算用 `BigDecimal` 四舍五入到分（`HALF_UP`）。

- **预计成本**：有成本记录时为全部记录之和；没有成本记录时回退订单的「预计成本」。
- **已支付成本**：成本记录中 `paid = true` 的金额之和；待支付成本不计入实际支出，但计入预计利润。
- **应付佣金**：
  - 比例模式：`max(0, 合同金额 − 成本基数) × 佣金比例`（成本基数默认 = 订单成本，可单独调整；佣金比例默认取项目默认比例，订单可改；新建订单默认 40%）
  - 手动模式：直接填写佣金金额
  - 修改项目默认比例不影响历史订单
- **已付佣金**：佣金支付记录之和；**待付佣金** = `max(0, 应付佣金 − 已付佣金)`。佣金没付也计入利润。
- **回款**：
  - 直接收款：`received = true` 时计入已到账
  - 平台交易：客户已付款、平台未放款 → 计入「平台待放款」，不算已到账；登记放款到账后按 `金额 − 平台手续费` 计入实际到账；平台手续费与佣金分开，到账时才计入利润
  - 客户待付款 = `max(0, 合同金额 − 客户已付总额 − 平台待放款 + 已退款)`
  - **结清**：合同金额 > 0 且 `客户已付总额 ≥ 合同金额` 且未退款；合同金额为 0 时需业务状态为已完成
  - 资金状态：已退款 / 已结清 / 平台待放款（有待放款时）/ 部分到账 / 未收款
- **退款**：订单详情可登记退款（金额、日期、备注）；已退款金额从实际到账扣除、计入退款支出、该订单不再计入已结清利润。
- **预计利润**（未结清订单）：`合同金额 − 退款 − 预计成本 − 应付佣金 − 已到账平台手续费`
- **已结清利润**（已结清订单）：`合同金额 − 已支付成本 − 应付佣金 − 已到账平台手续费`
- **运营成本**：补单费用 = 次数 × 单价（记录实际日期与单价快照；修改账号默认单价只影响新记录，不自动生成）；推广费用与其他运营成本按金额记；支持已支付 / 待支付。已支付计入现金流，待支付计入利润但不计入现金流。
- **账号经营利润**：订单利润合计 − 账号运营成本（含未支付）；本月经营利润 = 本月结清订单的利润 − 本月运营成本。
- 首页「已结清利润」只累计已结清订单；「预计利润」只累计未结清订单，两者不重复。取消 / 退款 / 软删除记录不参与已结清利润。利润 ≠ 现金余额。

## 数据与迁移

- 本地存储：`SharedPreferences` 文件 `zhile_projects`，v3 账本 key 为 `ledger_v3`。
- 首次启动时自动迁移旧账本（旧 key 原样保留）：
  - 从 `ledger_v2` 读取：生成一个默认账号「默认账号」（自动编号 ZH0001），所有现有项目归入该账号；订单、成本、回款、佣金、手工流水原样保留；账号运营成本为空。
  - 从 `ledger_v1`（知乐记账 1.x）读取：按 v2 规则转换（项目 note→description、start→createdAt；订单 title→name、date→createdAt、price/cost 转分、比例缺省 40%；生成成本记录、已收货直接收款记录、已付佣金记录；旧手工 entries 保留）后再归入默认账号。
- 导出 JSON 包含 `version: 3`、`defaultCommissionRate / accounts / projects / orders / costs / payments / commissions / refunds / opCosts / entries`；导入同时兼容 v1、v2、v3，合并时按 id 去重，缺失 / 软删除的项目自动跳过，并先给出导入预览。
- 软删除（`deletedAt`）：删除账号 / 项目 / 订单为软删除并保留历史；删除项目会级联删除其订单；订单、成本、回款、退款、佣金、运营成本记录删除后不再计入统计。

## 主题

我的 → 外观设置：浅色 / 深色两套主题（按小米 HyperOS 风格配色：背景 #F5F6F8、卡片 #FFFFFF、主色 #3478F6、正文 #202534、辅助文字 #8A91A0、分割线 #ECEEF2、正向 #19A477、风险 #E46B65），选择后立即生效并保存在本地，全部页面自动适配。

## 工程结构

```
compose/                              Android 工程
  app/src/main/java/com/zhile/jizhang/
    MainActivity.kt                   入口、5 个 Tab、页面栈路由
    data/Format.kt                    金额（分）格式化与解析、日期工具
    data/Model.kt                     数据模型与 JSON 读写
    data/Calc.kt                      利润 / 回款 / 佣金 / 运营成本 / 汇总计算（纯函数）
    data/Store.kt                     本地存储、v1/v2 迁移、导入导出
    data/Updater.kt / UpdateCenter.kt 检查更新与测速下载
    ui/theme/Ui.kt                    主题系统（浅色 / 深色 HyperOS 配色）与基础组件
    ui/theme/Hyper.kt                 HyperOS 风格组件（顶栏、分组、快捷底部弹层、动作面板等）
    ui/Widgets.kt                     订单摘要卡、排序菜单
    ui/screens/                       Home / Projects / ProjectDetail / ProjectEdit /
                                      Orders / OrderDetail / OrderEdit /
                                      Accounts / AccountDetail / AccountEdit / OpCostEdit /
                                      CashFlow / Settings
  app/src/test/java/com/zhile/jizhang/data/
    CalcTest.kt                       计算逻辑单元测试（12 项）
    CalcV3Test.kt                     v3 账号 / 运营成本 / 退款 / 单号规则测试（6 项）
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
gradle :app:testDebugUnitTest      # 运行 CalcTest / CalcV3Test 单元测试（共 18 项）
```

> 注意：工程路径含中文时，`gradle.properties` 里不要加 `-Dfile.encoding=UTF-8`——Windows 上测试进程读取 `@argfile` 类路径会用系统编码，导致 `ClassNotFoundException`。

## 发版

```bash
GH_TOKEN=<GitHub token> bash 发版.sh "更新说明" [版本名]
```

发版脚本会把 `compose/version.txt` 的 versionCode 加一、编译 release、复制成 `zhile-<版本名>-b<versionCode>.apk` 与 `zhile-latest.apk`，并发布到 `xuekele0717/zhile-jizhang` 的 GitHub Release。App 内「检查更新」读取该仓库 latest release 的 `zhile-<版本名>-b<versionCode>.apk`。
