# 静界（FocusGuard）

**刷短视频不是你决定的，是手指先动了。** 静界不跟你讲道理，它在你要学习、要睡觉的那段时间里，直接把这些 App 拦在启动之前，并如实记下今天被拦了几次、省回多少分钟。

不用意志力对抗算法，用规则替自己站岗。Android 13 及以上，全部记录留在这台手机上。

## 下载安装

**[⬇ 下载 0.7.1 APK](https://github.com/gm517/jingjie/releases/latest)**（28 MB，正式签名，直接装）

> 公开仓库发布的这一版是**纯本地版**：没有内置任何云端地址，不联网、不消耗任何人的服务器额度；记录全部留在本机。想用「多设备同步」请按下面「多设备同步」一节的步骤自建一个自己的 Supabase 再编译。

装完打开 App，按首页「防护状态」逐项开启权限即可。**无障碍服务**是拦截能力的唯一来源，缺它整个 App 等于装饰；「显示在其他应用上层」是拦截页能否盖住目标 App 的前提。

## 长什么样

| 首页 | 一键专注 | 拦截页 |
|---|---|---|
| <img src="docs/screenshots/home.png" width="240"> | <img src="docs/screenshots/focus-card.png" width="240"> | <img src="docs/screenshots/block.png" width="240"> |

| 自律看板 | 应用分组 |
|---|---|
| <img src="docs/screenshots/dashboard.png" width="240"> | <img src="docs/screenshots/groups.png" width="240"> |

## 它能做什么

- **分组管控**：读本机已装应用，自己建分组（社交 / 短视频 / 游戏），一次性管一组，不用逐个设
- **定时屏蔽**：自定义计划名与起止时间，重复规则支持工作日、周末、自选星期，到点自动开、到点自动解
- **弹性额度**：给分组或单个 App 配额度 —— 单次会话时长或每日总限额，用完锁死
- **一键专注**：先选只锁哪个分组，15/25/45/60 分钟一轮（默认 25），走完给一段 5/10/15 分钟的放松，自动接下一轮，最多 4 轮
- **拦截页**：被拦时告诉你「现在在专注哪个分组、还剩多久」，可关掉 App，或付出一点摩擦换 5/15 分钟放行；文案可以自定义
- **放行摩擦三选一**：等待 10 秒之后，从「抄一遍长句 / 解一道数学题 / 写一句至少 10 个字的理由」里选一种；写的理由会跟着放行记录一起存下来
- **自律看板**：今日概览（专注分钟 / 拦截次数 / 最常被点开的 App）、7×24 拦截热力图、App 用时排行、专注时间轴
- **本周报告**：看板顶部一句话结论（「本周放行 N 次，其中 M 次在 23 点后」）+ 本周专注对比上周、拦截次数、最常被拦 App、复犯率（放行后 30 分钟内又被拦下的比例）
- **主屏小组件**：今日专注分钟、拦截/放行次数、此刻状态（专注中 / 放松中 / 空闲），点一下打开首页的一键专注
- **长按图标快捷方式**：两条——「开始专注」（沿用上次的分组与时长）、「结束循环」
- **纯本地**：所有使用记录与配置存在本机；可选登录后做多设备同步，不登录一个字节都不上传

## 技术概况

包名 `com.yinzijun.focusguard` · minSdk 33（Android 13）· targetSdk 36 · compileSdk 37.2 · Kotlin + Jetpack Compose + Room

## 版本演进

M0 – M5 已完成（骨架 + 权限向导 + 防护自检 + 分组 + 一键专注 + 拦截页 + 固定睡眠时段 + 自律看板 + 定时计划 + 弹性额度），版本 0.5.0。

0.5.0 补的是「不补就一夜失效」的那几块：规则只读锁、主密码 + 应用锁 + 防卸载、精确闹钟 + 开机自启、放行摩擦、宽限时段。

0.6.0 加了可选的「多设备同步」：手机和平板用同一个账号登录，专注与拦截记录合并到一处。默认仍然纯本地，不登录一个字节都不发。

0.6.3 把「一键专注」从单轮改成**分组 + 放松的循环**：

- 开始前先选**只锁哪个分组**（默认「全部受管」），专注期间只有这个分组的 App 被拦，别的分组照常
- 专注走完给一段**放松**（5 / 10 / 15 分钟，默认 5）：放松期间专注拦截全放开，但**定时计划、额度、睡眠屏蔽仍然生效**
- 放松结束自动接下一轮，最多 4 轮；撞上睡眠时段、或你点「结束循环」就停；放松可以「跳过」，不能延长
- 提前结束（长按 3 秒）**不给放松**，只弹一条回执「这次只专注了 N 分钟」
- 放松单独统计：首页「今天」多一行「放松 N 分钟 · 不计入专注」，看板的时间轴与专注时长不含放松
- 循环状态全部落盘：进程被系统杀掉、手机重启之后，打开 App 能把倒计时和当前阶段接回来（服务里有心跳，按数据库里的会话状态推进，不依赖某个协程活着）
- 0.6.3 真机修复：OriginOS 把无障碍服务存成短名 `包名/.类名`，原来用全名做字符串比较会误判成「未开启」，改为先查 `AccessibilityManager` 的已启用列表、再逐条 `unflattenFromString` 比对设置值

0.7.0 是日常体验的一轮补齐：

- **放行摩擦三选一**：设置里在「抄一遍长句 / 解一道数学题 / 写一句至少 10 个字的理由」里选一种，等待 10 秒三种都保留；数学题答错换一道新题重来，不扣本轮放行次数；写下的理由落库（`block_event.passReason`，DB 升到 v7），在看板时间轴的「今天的放行」里能看到当时写了什么
- **看板「本周报告」卡**：一句话结论「本周放行 N 次，其中 M 次在 23 点后」+ 本周专注分钟（与上周对比）、拦截次数、最常被拦 App、复犯率（放行后 30 分钟内同一 App 又被拦下的比例）
- **主屏小组件**：今日专注分钟 + 拦截/放行次数 + 此刻状态（专注中·某分组·剩多久 / 放松中 / 空闲）；点一下打开首页；状态一变主动刷新，另有 30 分钟兜底
- **长按图标快捷方式**：「开始专注」按上次选的分组、时长、放松时长与硬模式直接开始；「结束循环」一条搞定；改选项后快捷方式标签跟着变
- **正式签名与纯本地公开版**：Release 包改用正式签名密钥（keystore 在工程外，密码只在本机 `local.properties`，不进 git）；GitHub 发布的包用 `-PnoSync=true` 编译，Supabase 地址与 anon key 留空，陌生人下载不消耗作者额度
- 另外核对了 0.6.3 的待办：「放松通知栏的跳过放松按钮」在 0.6.3 代码里其实已经实现（`FocusSessionService` 的 break 通知带两个 action），这次在模拟器上实测通过并删掉了误记的待办

0.7.1 是真机复验补出来的一个**静默失效**修复：

- **「后台弹出界面」权限提示**：vivo / iQOO（OriginOS）、小米 / 红米（HyperOS）、OPPO / 一加（ColorOS）、华为 / 荣耀会把应用在后台拉起 Activity 的行为单独卡一道「后台弹出界面」开关。它没开时，无障碍服务里 `startActivity(拦截页)` 不抛异常、拦截页也不出现——专注中打开受管 App 像什么都没发生。0.7.1 在首页「防护状态」卡与首次引导里按机型加一行「后台弹出界面（必开）」的说明与「去设置」按钮（vivo 实测可直达权限管理页）；这个开关系统没有读取接口，所以只能提示，不能自动检测
- 首页底部那行「全程离线」改为按构建区分：纯本地公开版说「没配云端地址」，带 Supabase 配置的版本说「只有主动登录同步后才会联网」
- 0.7.0 其余功能不变

## 多设备同步（0.6.0，可选）

一句话：**默认纯本地；你自己登录之后才联网，只上传「包名、时间、动作、时长」四样。**

- 不建规则表、不动额度：分组、计划、额度、提示词、密码都只在本机，两台设备各管各的
- 云端只存一张流水表 `fg_event`，行级安全按 `auth.uid()` 隔离，别人拿到 anon key 也读不到你的行
- 离线优先：网断了照常拦，记录标 `synced=0` 留在本地，联网后补齐；上传用「设备 id + 本机自增 id」做幂等键，重复上传不会写重
- 登录态单独存 `focusguard_sync.xml`，退出登录只清凭据和「另一台设备」的镜像，本机记录一条不删
- 设置页显示「今天各设备」：你的平板专注多少分钟、被拦几次，和手机上的数字并排看

### 开通步骤（三步，约 5 分钟）

> 从 GitHub 下载的公开包是**纯本地版**（没配云端地址，同步卡片是关的）。要用同步，自己建一个 Supabase 项目再把地址和 key 编进自己的包：

1. 注册 [supabase.com](https://supabase.com) → New project（Region 选 Singapore 更快），等它初始化完
2. 左侧 SQL Editor → New query → 把仓库根目录的 `supabase_schema.sql` 整段粘进去 → Run
3. Project Settings → API 里复制 **Project URL** 和 **anon public key**，填进 `local.properties`：

```properties
SUPABASE_URL=https://xxxxxxxx.supabase.co
SUPABASE_ANON_KEY=eyJhbGciOi...
```

然后编译安装（不带 `-PnoSync=true` 就会把这两个值打进包里）：

```powershell
.\gradlew.bat :app:assembleRelease
```

两台设备都走这三步（第 2 步只需做一次），在设置页「多设备同步」里用同一个邮箱注册/登录即可。

> anon key 是设计上可公开的客户端密钥，真正的隔离靠 RLS 策略，所以它能出现在客户端里；**service_role key 绝对不能填**。
>
> 注册后默认要求邮箱验证，去收件箱点一下链接再回来登录。想省掉这一步可以在 Authentication → Providers → Email 里关掉 Confirm email。

- M0 工程骨架、主题、响应式导航（手机底部 4 tab / ≥600dp 侧边导航轨 + 列表-详情双栏）
- M0 权限向导：无障碍、悬浮窗、通知、使用情况访问、电池白名单，逐项检测与跳转
- M0 首页防护状态卡（ON_RESUME 重检）+ 一键专注入口（按钮按必需权限锁定）
- M0 无障碍服务：只输出前台包名到 logcat，用于验证绑定是否稳
- M1 应用分组：读取本机已安装应用、分组增删改、应用加入/移出、管控计数（已落到 Room）
- M2 一键专注（前台服务 + 通知栏倒计时 + 进程被杀后恢复）
- M2 拦截页：专注 / 睡眠两种文案、呼吸圆、今天第 N 次、关掉 / 5 分钟 / 15 分钟
- M2 每轮屏蔽 2 次放行额度，用完只剩「关掉」；硬模式开关（默认关）
- M2 提前结束专注需长按 3 秒，结束后弹回执「这次只专注了 N 分钟」
- M2 固定睡眠时段 23:30–07:00 自动拦截（首页可整体关掉睡眠屏蔽）
- M2 首页「今天」卡：专注分钟 / 拦截次数 / 放行次数 + 本周放行与深夜放行
- M3 自律模式总开关（首页顶部与设置页各一处）：关掉后不判定、不拦截、睡眠时段一并暂停，
  关掉时若正在专注会自动收尾，避免出现「在计时但没人管」
- M3 拦截页文案自定义：专注主标题 + 额度用完提示词，设置里可改、可恢复默认、带实时预览
- M3 自律看板四面板：今日概览（专注/拦截/放行/估算省下）、7×24 拦截热力图（近 28 天）、
  App 用时排行（UsageStats 事件流自算，带分组色标，仅列可启动应用）、专注时间轴（半小时格 + 会话列表）
- M3 看板平板双栏布局（左：概览 + 热力图；右：用时 + 时间轴）
- M4 定时屏蔽计划：计划名 + 起止 `HH:mm` + 重复规则（每天 / 工作日 / 周末 / 任选星期，bitmask 存储），
  到点自动开、到点自动解，支持跨零点计划；规则页可随时开关单条计划
- M4 首页「定时计划」卡：显示当前正在执行的计划名与时间窗（无启用计划时给出新建引导）
- M5 弹性额度：按分组或按单个 App 设「单次会话上限 / 每日累计上限」，两条可只填一条；
  超额即锁定，只剩「关掉」，不给放行按钮；每日额度零点重置，单次额度离开 App 后重置
- M5 额度页实时显示今日已用时长（10 秒刷新），App 级规则覆盖分组级规则
- 拦截页文案三类均可自定义：专注主标题、睡眠主标题、额度用完提示词（可恢复默认，带预览）
- 规则页（第 4 个 tab）同时承载定时计划与弹性额度，底部固定「优先级」说明卡
- 0.5.0 规则只读锁：正在执行的计划、当日额度已用满的额度规则一律只读，开关禁用、点击弹只读说明，
  「没有例外，也没有密码可以绕过」——防止在拦截生效的那一刻自己把规矩改掉
- 0.5.0 主密码（PBKDF2-SHA256，12 万次迭代，16 字节随机盐，库里只有哈希）：启动与回到前台都要密码，
  可设「离开多少秒后重新上锁」；锁定时窗口加 `FLAG_SECURE`，截屏/录屏拿到的是空白
- 0.5.0 关掉自律模式需要密码（首页与设置页两处入口都拦），防止一滑就全停
- 0.5.0 防卸载：DeviceAdmin 只声明 `force-lock`，卸载前必须先停用管理员，停用时系统弹确认 + 劝退文案；
  文案里写明这只是加一道摩擦，Android 不允许普通应用真正阻止卸载
- 0.5.0 精确闹钟：`setExactAndAllowWhileIdle` 打在计划的下一个边界上，到点零交互拉起拦截页；
  计划增删改即时重排；`BOOT_COMPLETED` / 应用更新 / 改时间 / 改时区都会重排
- 0.5.0 放行摩擦：点「这次是正事」先等 10 秒，再把指定句子一字不差抄一遍才放行；
  句子可在设置里自定义（留空用默认「我选择把时间留给更重要的事」）
- 0.5.0 宽限时段：计划多一种模式「宽限」，命中时一切放行。优先级更新为
  **宽限 > 专注 > 额度 > 屏蔽计划 > 睡眠**
- 0.5.0 首页防护状态改为每秒兜底重查（原来只在 ON_RESUME 查），在别的入口开关权限后回到首页不会显示旧状态

## 构建

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:assembleDebug                                            # 开发调试包
.\gradlew.bat :app:assembleRelease -PnoSync=true                            # 纯本地公开版（不带任何云端配置）
.\gradlew.bat :app:assembleRelease                                          # 带本机 local.properties 里的 Supabase 配置
```

- **正式签名**：`app/build.gradle.kts` 从 `local.properties` 读 `JINGJIE_STORE_FILE / JINGJIE_STORE_PASSWORD / JINGJIE_KEY_ALIAS / JINGJIE_KEY_PASSWORD`；keystore 放在工程外，四项缺任一项就退回 debug 签名。这些值和 `SUPABASE_*` 一样不进版本库。
- **纯本地公开版**：加 `-PnoSync=true` 编译时 `SUPABASE_URL` 与 `SUPABASE_ANON_KEY` 强制为空，App 里同步卡片显示「这一版没有配置云端地址，同步功能是关的」，不发一个网络请求。
- 产物：`app/build/outputs/apk/debug/app-debug.apk`、`app/build/outputs/apk/release/app-release.apk`

本机工具链：AGP 9.5.3（内置 Kotlin，勿再应用 `org.jetbrains.kotlin.android`）、Kotlin Compose 编译器插件 2.2.10、KSP 2.3.15、Gradle 9.6、JDK 25（Android Studio JBR）、SDK 平台 android-37.2、build-tools 36.0.0、Room 2.8.5、Compose BOM 2026.12.00。

产物：`app/build/outputs/apk/debug/app-debug.apk`

## 安装后必做的五步（OriginOS / iQOO）

这两台机器（Neo8、Pad5 Pro）都是 OriginOS，权限不给全，拦截会静默失效：

1. 设置 → 应用 → 权限管理 → 顶部「权限」→ 后台弹出界面，打开「静界」（**最容易漏的一步**：不开它，首页五项全绿、专注也正常跑，但打开受管 App 就是不被拦，也不报错）
2. 设置 → 应用与权限 → 权限管理 → 权限 → 自启动，打开「静界」
3. 设置 → 电池 → 后台耗电管理 → 静界 → 允许后台高耗电
4. 多任务界面把「静界」卡片下拉加锁（最容易被忽略）
5. 允许「显示在其他应用上层」

首页「防护状态」卡对 vivo / 小米 / OPPO / 华为 / 荣耀机型会把第 1 步单独列出来，附一个「去设置」按钮。

## 关键设计约束

- **拦截页由无障碍服务拉起全屏 Activity**，前提是持有 `SYSTEM_ALERT_WINDOW`——这是官方列明的后台启动 Activity 豁免条件。
- **前台服务只从前台启动**（用户点「开始专注」），不走后台启动，避开 Android 15+ 对后台启动前台服务的收紧。
- **默认不联网**：Manifest 声明了 `INTERNET`（同步用），但只有你在「多设备同步」里主动登录后才会访问 Supabase；不登录时分组、专注、拦截记录全部只在本机。公开仓库的纯本地版把云端配置留空，同步入口直接关闭，一个网络请求都不发。
- **App 与分组一对一**（`app_entry.groupId` 可空外键，未分组即不受管），不做多对多，避免同一 App 被两套规则同时命中。
- 分组删除时组内 App 只回到「未分组」（外键 `ON DELETE SET NULL`），不卸载、不丢数据。
- 拦截判定顺序（从高到低）：**一键专注 > 弹性额度 > 定时计划 > 固定睡眠时段**。额度超额时 0 放行，页面只剩「关掉」；App 级额度规则覆盖其所属分组的规则。
- **每轮屏蔽最多 2 次放行**（5 分钟或 15 分钟），额度按「这一轮」重置：新的一次专注会话、某条计划的一个新时段、或新的一天睡眠时段开始，都会重新给 2 次。用完只剩「关掉」。
- **额度计时在拦截页驻留时暂停**：被拦下的这段时间不计入当日用量，避免「罚站也算刷手机」。
- 跨零点的计划（如 23:30–01:00）按「归属开始那一天」判断重复规则，凌晨段用 `anchor.minusDays(1)` 取星期。
- **放行一律落库**（`block_event.action = PASSED` + 分钟数），首页才能说出「本周放行 N 次，其中 M 次在深夜」。深夜 = 23 点后或 6 点前。
- **提前结束专注要长按 3 秒**，结束后弹回执告知实际专注了多久。这是刻意保留的摩擦，不做成一键退出。
- 拦截判定顺序：未分组 → 放行；既无专注又不在睡眠时段 → 放行；同一 App 仍在放行有效期内 → 放行；否则拦截。（自 M4/M5 起由上面「优先级」那条取代）
- 通知权限是 Android 13+ 的运行时权限，必须在 App 内请求：拿不到时前台服务照常跑，但通知栏里完全看不到倒计时（系统把该应用的通知判为 off）。

## 数据表（Room v7，`focusguard.db`）

- `group_def(id, name, colorHex, sortOrder, createdAt)`
- `app_entry(packageName PK, label, groupId FK→group_def ON DELETE SET NULL, isSystem, updatedAt)`
- `focus_session(id, startedAt, plannedMinutes, endedAt?, endedEarly, hardMode, synced, groupId?, phase)`（v5 加 `synced`，v6 加 `groupId`、`phase`：`focus` / `break`）
- `block_event(id, packageName, label, at, action, mode, sessionId?, passMinutes, synced, passReason)`，索引 `at`、`packageName`（v5 加 `synced`，v7 加 `passReason`：写理由摩擦时填的那句话）
- `schedule_plan(id, name, startMinute, endMinute, daysMask, enabled, createdAt, mode)`（v3 建表，v4 加 `mode`）
- `quota_rule(id, targetType, targetKey, sessionMinutes, dailyMinutes)`，唯一索引 `targetType + targetKey`（v3 新增）
- `remote_event(clientId PK, deviceId, deviceName, kind, packageName, label, at, minutes)`（v5 新增，只存「另一台设备」的记录，本机记录不进这张表）
- 投影 `GroupSummary(group + appCount)` 供分组列表显示计数

`action` 取 `BLOCKED / CLOSED / PASSED`，`mode` 取 `FOCUS / SLEEP / PLAN / QUOTA`。迁移：`MIGRATION_1_2`（加 `focus_session`、`block_event`）、`MIGRATION_2_3`（加 `schedule_plan`、`quota_rule` + 唯一索引）、`MIGRATION_3_4`（`schedule_plan` 加 `mode`）、`MIGRATION_4_5`（两张流水表加 `synced` + 建 `remote_event`）、`MIGRATION_5_6`（`focus_session` 加 `groupId`、`phase`）、`MIGRATION_6_7`（`block_event` 加 `passReason`），升级不丢分组与历史。`mode` 取 `BLOCK`（屏蔽）/ `ALLOW`（宽限）。

`daysMask` 位定义：bit0 周一 … bit6 周日，常量 `WORKDAYS=0b0011111`、`WEEKEND=0b1100000`、`EVERYDAY=0b1111111`。`targetType` 取 `APP`（key = 包名）或 `GROUP`（key = 分组 id 字符串）。

`AppRepository.syncInstalled()` 每次进分组页时用 `queryIntentActivities(ACTION_MAIN + CATEGORY_LAUNCHER)` 拉取已安装应用，`insertIgnore` 新增、`refreshMeta` 只更新名称/图标标记（绝不覆盖 groupId）、`deleteStale` 清理已卸载。

## 开发小记

- 用 `adb shell am force-stop` 杀过本应用后，系统的无障碍授权会被清掉，需要重新在设置里打开（真机同样如此，不是 bug）。
- `adb shell input text` 只能注入 ASCII，中文分组名请在真机输入法里输入；UI 本身对中文无限制。
- debug 包可通过 `adb shell run-as com.yinzijun.focusguard` 直接看数据库。
- 真机上两个只在真机暴露的问题（模拟器上不会出现）：
  1. `queryIntentActivities` 不能带 `MATCH_DEFAULT_ONLY`，否则只声明了 `MAIN + LAUNCHER` 没有 `CATEGORY_DEFAULT` 的国产 App（抖音就是）整批消失；同时 Manifest 里必须写 `<queries>` 声明「能启动的应用」，光靠 `QUERY_ALL_PACKAGES` 在 Android 16 上不够。
  2. 放行额度与放行授权要落盘（`Prefs.passWindow / passesUsed / passGrants`）。只放内存里的话，进程被系统回收后重开 App 额度会白送一遍。
- 无障碍服务里对同一个包的重复拉起做了 400ms 去抖。原本是 3000ms，结果 Chrome 首次启动会在 1 秒内再抛一次前台事件，去抖把第二次吞掉，拦截页被 Chrome 自己的启动流程顶到后台（`visible=false`）。改短之后才稳定压住。
- 模拟器是 production build，`adb root` 不可用，没法改设备时钟去验证 23:30 的窗口。验证睡眠拦截时临时把 `GuardState.SLEEP_START_MINUTE/END_MINUTE` 改成当前时间段，测完必须改回 `23 * 60 + 30` / `7 * 60` 再出包。
- 拦截页的「今天第 N 次」和「今天」卡都读 `block_event`；`BLOCKED` 事件用 `rememberSaveable` 守卫，旋转屏幕不会重复计数。
- 看板的 App 用时不用 `UsageStats.totalTimeInForeground`（它给的是跨天累计，跨零点就虚高），改成自己扫 `UsageEvents` 的 RESUME/PAUSE 配对求和；未收尾的会话不计数，并过滤掉 60 秒以下的噪音与没有启动入口的系统组件（桌面、权限控制器之类）。
- 「自律模式」关掉时直接让 `GuardState.evaluate()` 在入口返回「放行」，而不是逐个分支判空：这样以后加定时计划、额度这些新入口时，不会漏一层判断。睡眠窗口的 StateFlow 也在开关处一起压掉，否则首页会显示「正处于睡眠时段」却没拦。
- 额度计时踩过一个真 bug：一开始每 10 秒 tick 用同一个「当前时间 - 开始时间」写库，等于每 10 秒把「已用」重写成「这一段的总时长」，单次计时永远回不到 0。修法是拆成两个时间戳——`sessionBeginAt`（连续使用起点，切走才重置）与 `lastFlushAt`（只结算增量的锚点），每次只累加 `now - lastFlushAt`。
- 额度用量落盘在 `Prefs.quotaDay + Prefs.quotaUsage`（`包名|毫秒` 换行），而不是每条 tick 写库：这是高频写，走 SharedPreferences 内存态更省电，杀进程也不丢当天账。
- 无障碍服务里 tick 周期是 10 秒（`TICK_MS = 10_000`），同时驱动额度结算与睡眠窗口判定；前台事件仍是 400ms 去抖，避免阻塞正常启动。
- 密码只存 PBKDF2 结果（`迭代数$盐$哈希`，全 Base64）：忘记密码没有找回路径，只能重装，重装会把记录一起清掉。这句写在锁屏上，不写在一百页的条款里。
- 锁定时给窗口加 `FLAG_SECURE`：实测 `adb shell screencap` 拿到的是 0 字节文件，截图和录屏都看不到锁屏内容。
- 精确闹钟的验证方法：`adb shell dumpsys alarm | findstr PLAN_ALARM`，能看到 `type=RTC_WAKEUP origWhen=… exactAllowReason=permission` 才说明真的排上了；只看到 `alarm_cancelled` 是重排时取消旧的那条，属正常。
- 开机自启只能靠 `BOOT_COMPLETED` 重新排闹钟，因为 AlarmManager 的账在重启后全清。`FocusGuardApp.onCreate` 里也调一次 `reschedule`，覆盖应用更新和直接被拉起的情况。
- 首页「防护状态」原来只在 `ON_RESUME` 重查，用 adb 或系统快捷开关改了权限、人还停在首页时会显示旧状态；改成每秒兜底重查一次 `PermissionChecker.snapshot()`，代价是每秒读一次 settings。
- 放行摩擦的句子做成 `Prefs.pass_sentence`（可自定义），顺带解决了模拟器上 `adb shell input text` 打不出中文没法过抄写关的测试难题。
- 同步层踩的第一个坑：`rememberCoroutineScope()` 是主线程调度器，阻塞式 OkHttp 直接调用会抛 `NetworkOnMainThreadException`（它的 message 还是 null，界面上只显示一句「登录失败」）。修法是 `SyncManager` 里所有网络方法统一 `withContext(Dispatchers.IO)`，别指望调用方记得切线程。
- 同步联调用了本机一个假 Supabase（PowerShell 起 TcpListener 监听 127.0.0.1:8799，模拟器经 `10.0.2.2` 访问）：能验证登录、批量上传的 JSON 结构、拉取解析与「今天各设备」的聚合；RLS 这种真正由 Postgres 负责的部分只能等真项目验证。明文 http 只在那次联调时临时开了 `usesCleartextTraffic`，已移除。
- 小组件用 AppWidgetProvider + RemoteViews（没引 Glance）：刷新时机有两路——`GuardRepository` 写会话/流水、切换自律模式、服务切阶段时主动推一次，另外系统每 30 分钟调一次 `onUpdate` 兜底；小组件里不放「开始专注」按钮，点击只打开首页，避免在桌面上误触直接锁机。
- 长按图标的快捷方式用 `ShortcutManagerCompat.setDynamicShortcuts`，Intent 走已经 export 的 MainActivity（自定义 action），在 `onCreate` / `onNewIntent` 里分发后把 action 改成 `MAIN` 再 `finish()`，不额外暴露广播接口。
- `adb shell` 不能启动未导出的 FocusSessionService（`Requires permission not exported`），模拟器又是 production build 不能 `adb root`；验证 1 分钟短循环时是靠 `run-as` 改 `shared_prefs/focusguard_prefs.xml` 里的 `focus_minutes / focus_break`，`am force-stop` 之后再用 `settings put secure enabled_accessibility_services` 把无障碍补回来。注意 adb shell 里 `run-as ... sh -c 'cat > 文件'` 的引号必须整段作为单个参数传，否则 `>` 会被外层 shell 吃掉变成 Permission denied。
- 0.7.0 模拟器实测时 `am force-stop` 后无障碍被系统清掉，首页显示「不可拦截」；重新 `settings put secure enabled_accessibility_services 包名/包名.service.FocusAccessibilityService` + `accessibility_enabled 1` 即可恢复，不用重装。
- 0.7.1 真机（iQOO Neo8 / OriginOS）排查记：拦截第一次成功、关掉拦截页再开抖音就不再被拦，且 `logcat` 里静界自己的日志几乎看不到。把诊断写进 `files/diag.log` 才看到真相——`evaluate` 判了 `blocked=true`，`startActivity(BlockActivity)` 也没抛异常，但 `topResumedActivity` 仍是抖音：**OriginOS 的「后台弹出界面」开关（设置 → 应用 → 权限管理 → 顶部「权限」→ 后台弹出界面 → 静界）没开时，后台 `startActivity` 被系统静默吞掉**。第一次能拦只是因为刚离开静界前台、系统还在宽限期。这个开关没有 `appops` / `settings` 读取接口，`com.vivo.permissionmanager` 也不给第三方查，所以只能在首页与引导里按机型提示 + 用 `com.vivo.permissionmanager/.activity.PurviewTabActivity` 直接跳权限管理页（实测可拉起，落在「应用」标签，用户需自己切到「权限」）。模拟器与 AOSP 没有这道策略，所以模拟器全绿也不能替代真机复验。

## 代码结构

```
app/src/main/java/com/yinzijun/focusguard/
├── MainActivity.kt            入口，固定深色主题
├── FocusGuardApp.kt           Application，初始化本地存储 + GuardState.bootstrap
├── core/
│   ├── design/                配色、字体、主题
│   ├── permission/            五项系统授权的检测、跳转与运行时请求；OemPermissions 记国产 ROM 的「后台弹出界面」说明与跳转
│   ├── prefs/                 轻量开关存储（自律模式、睡眠屏蔽、硬模式、拦截页文案、放行额度）
│   ├── util/                  时间工具（当日/本周起点、时段判断、倒计时与时长格式化）
│   ├── usage/                 UsageReader：用 UsageEvents 自算今日各 App 前台时长
│   ├── data/                  Room：AppDatabase、各 DAO（含 PlanDao / QuotaDao）、Graph（服务定位器）
│   ├── repo/                  GroupRepository、AppRepository、GuardRepository、StatsRepository、PlanRepository、QuotaRepository
│   ├── security/              Passcode（PBKDF2 校验）、AppLock（前后台上锁）、FocusAdminReceiver（防卸载）
│   ├── alarm/                 PlanAlarms（精确闹钟排程）、PlanAlarmReceiver（到点拦截）、BootReceiver（开机重排）
│   ├── notify/                Notifier：计划边界与告警两个通知渠道
│   ├── sync/                  SupabaseClient（注册/登录/推送/拉取，OkHttp + org.json）
│   │                          SyncState（token、设备 id 与设备名）、SyncManager（离线优先的增量同步）
│   └── guard/                 GuardState：拦截判定引擎（宽限 / 专注 / 额度 / 计划 / 睡眠优先级）
│                              QuotaState：额度计时（双时间戳增量结算 + 自然日重置）
│                              RuleLock：正在执行的规则只读判定
│                              ForegroundTracker：无障碍写、闹钟与拦截页读的前台包名快照
├── service/
│   ├── FocusAccessibilityService.kt   监听前台包名 → 问 GuardState → 拉起拦截页
│   └── FocusSessionService.kt         专注会话前台服务（倒计时通知、到点结算）
├── widget/
│   ├── JingjieWidgetProvider.kt       主屏小组件（今日专注 / 拦截放行 / 此刻状态）
│   └── Shortcuts.kt                   长按图标的动态快捷方式（开始专注 / 结束循环）
└── ui/
    ├── FocusGuardRoot.kt      向导 / 锁屏 / 主界面的切换
    ├── adaptive/AppScaffold.kt 手机底部导航 + 平板导航轨
    ├── common/                权限行、权限请求、色板、App 图标、占位页、PasscodeDialog（二次确认）
    ├── lock/                  LockScreen（深色全屏密码锁）
    ├── home/                  HomeScreen（自律模式开关 + 防护自检 + 今天卡 + 一键专注 + 睡眠屏蔽）
    ├── block/                 拦截页（BlockActivity + 深色全屏 BlockScreen，读自定义文案 + 放行摩擦）
    ├── groups/                分组列表 / 详情 / 选应用（手机单栏、平板双栏）
    ├── rules/                 规则页：定时计划（屏蔽/宽限）+ 弹性额度（TabRow 切换，含优先级说明）
    ├── stats/                 自律看板四面板（手机单栏滚动、平板左右双栏）
    ├── onboarding/            权限向导
    └── settings/              设置：自律模式开关、应用锁、放行摩擦、防卸载、三类文案编辑与预览、隐私说明
```

## 待办（对标同类开源项目后筛出的候选）

- 网页与短视频流阻断（Chrome / YouTube Shorts / Reels），目前只按 App 粒度
- 放行摩擦再加两种：扫二维码 / 碰 NFC 标签
- Intent API：让桌面快捷方式或其他 App 调用「开始专注某分组」「结束循环」
- 同步第二阶段：规则（分组/计划/额度）跟随账号下发，冲突按「最后修改时间」定
- 同步第三阶段：跨设备合并扣减额度（两台设备合计超限一起拦），需要服务器权威计数
- 数据导出 / 备份，换机时带走 90 天记录
- 30 分钟全局暂停一档（目前只能整体关自律模式）
- 平板「规则」页双栏细化（现在只是 padding 差异）