<p align="center">
  <img src="docs/images/icon.png" width="108" height="108" alt="ClassFlow 应用图标" />
</p>

<h1 align="center">ClassFlow（课序）</h1>

<p align="center">
  面向西南财经大学在校学生的轻量级 Android 校园课表与日常辅助应用<br/>
  西南财经大学《移动技术开发与创业》期末课程作业
</p>

---

## 项目简介

ClassFlow（课序）基于 Android 原生技术栈（Java 11 + XML + SQLite + ViewPager2 + WebView）独立开发，围绕大学生高频校园场景，提供**周课表浏览与教务一键导入、极简待办清单、双源校园资讯聚合、深浅色自适应主题与零权限 JSON 课表备份**等核心能力，注重小屏可读性、操作流畅度与日常实用性。

---

## 核心功能

### 1. 周课表与教务一键导入
- **按周滑页浏览**：基于 `ViewPager2` + `FragmentStateAdapter` 实现整学期周课表左右滑动切换，内置整学期内存副本缓存、版本号比对去重与邻页预加载，切周即划即显不闪烁。
- **自动定位当前周**：依据开学日期自动计算当前教学周，表头左上角显示月份、当天日期高亮圆角底托；浏览非本周时顶部出现「· 回到今天」快捷入口。
- **舒展排版与手势交互**：去多余网格线（仅保留午休与晚间两条柔和分隔线），左侧时间列同步显示每节课的起止时间；短按课程卡片查看完整详情（轻点弹窗或外部任意位置关闭），长按弹出紧凑操作框快速编辑或删除。
- **教务导入与手动维护**：内置 `WebView` 登录校内教务系统，复用会话 Cookie 由 `OkHttp` 直连课表 JSON 接口一键解析导入；同时支持手动新增与编辑单条课程安排。
- **每日一言与横屏适配**：课表顶部集成每日一言轻阅读卡片（按自然日缓存，轻点换一句）；提供 `layout-land` 横屏单行紧凑头部布局。

### 2. 极简待办清单
- 支持随时新增、编辑与删除校园待办事项；
- 勾选完成后自动置底并添加删除线，支持一键清理全部已完成事项；
- 独立持久化于本地 SQLite 数据库（版本 v2 自动平滑升级建表）。

### 3. 双源校园资讯
- 异步依次拉取并合并西南财经大学**教务处**与**校团委**公开通知公告（单站异常不影响另一站），按发布日期倒序汇总，通过不同色系来源标签区分出处；
- 支持首次加载进度提示、断网/超时居中重试按钮、内存缓存免重复等待，以及右上角手动刷新与点击跳转系统浏览器阅读原文。

### 4. 我的设置与课表备份
- **学期配置**：支持修改学期名称、教学周数（1–30 周）与第 1 周开学日期（采用紧凑「年 / 月 / 日」三列 `NumberPicker` 滚轮选择器，自动校验大小月与闰年天数）。
- **深浅色自动适配**：默认跟随系统日间与夜间模式（`MODE_NIGHT_FOLLOW_SYSTEM`），同时支持手动切换「跟随系统 / 浅色 / 深色」；配合 `values-night` 双套色值与 `EdgeToEdge` 的 `SystemBarStyle.auto` 实现界面配色与状态栏图标同步自适应。
- **课表 JSON 备份**：基于 Android SAF 系统文件选择器零权限导出与导入 UTF-8 JSON 课表文件，导入前进行结构校验并弹窗二次确认，方便本地留存与换机迁移。

---

## 界面展示

| 课表主页（浅色） | 课表主页（深色） | 极简待办 |
| :---: | :---: | :---: |
| <img src="docs/images/01_schedule_light.png" width="220" alt="课表主页浅色" /> | <img src="docs/images/02_schedule_dark.png" width="220" alt="课表主页深色" /> | <img src="docs/images/03_todo.png" width="220" alt="极简待办" /> |

| 双源校园资讯 | 我的设置与备份 |
| :---: | :---: |
| <img src="docs/images/04_news.png" width="220" alt="双源校园资讯" /> | <img src="docs/images/05_mine.png" width="220" alt="我的设置与备份" /> |

---

## 技术栈与第三方工具库说明

本项目全部业务代码与界面布局均为原创独立编写，**未搬运任何第三方项目源码**。

### 开发环境
- **语言与界面**：Java 11 + XML（`ConstraintLayout`、Material Design 3）
- **SDK 配置**：`minSdk 26`（Android 8.0+）、`compileSdk 37`、`targetSdk 37`
- **本地存储**：原生 SQLite（`SQLiteOpenHelper` v2：`semesters`、`courses`、`schedules`、`todos` 四张表）+ `SharedPreferences` + SAF JSON 文件读写
- **发布优化**：Release 构建开启 R8 代码混淆、资源压缩与语言裁剪（仅保留 `zh` / `en`），并已完成 APK 签名可直接安装，最终安装包体积约 `1.73 MB`

### 第三方开源依赖（Gradle 引入）

| 依赖库 | 版本 | 用途说明 |
| --- | --- | --- |
| `androidx.appcompat:appcompat` | `1.8.0` | `AppCompatActivity` 与 `AppCompatDelegate` 日夜间模式兼容 |
| `androidx.activity:activity-ktx` | `1.13.0` | `EdgeToEdge` 系统栏反色与 `ActivityResultContracts`（SAF 文件读写） |
| `androidx.constraintlayout:constraintlayout` | `2.2.2` | 主界面、编辑页、设置页与弹窗约束布局 |
| `com.google.android.material:material` | `1.14.0` | Material Components 3 控件、`DayNight` 主题与底部导航栏 |
| `com.squareup.okhttp3:okhttp` | `4.12.0` | 复用 WebView 登录态请求教务课表 JSON、拉取每日一言 |
| `org.jsoup:jsoup` | `1.11.3` | 请求并解析教务处与校团委公开通知网页 HTML 结构 |

### 外部公开数据来源
- **每日一言**：Hitokoto（一言）开放接口
- **校园资讯**：西南财经大学教务处官网、共青团西南财经大学委员会官网公开通知栏目

---

## 工程目录与构建运行

```text
ClassFlow/
├── android/                          # Android Studio 工程根目录
│   ├── app/
│   │   ├── build.gradle.kts          # 应用模块构建与 Release 压缩配置
│   │   ├── proguard-rules.pro        # R8 / ProGuard 规则
│   │   └── src/main/
│   │       ├── java/io/github/shitianyaa/classflow/
│   │       │   ├── MainActivity.java           # 主容器、四页底栏与主题初始化
│   │       │   ├── ScheduleFragment.java       # 课表父页、ViewPager2、缓存与每日一言
│   │       │   ├── WeekScheduleFragment.java   # 单周课表网格渲染、详情与长按操作
│   │       │   ├── WeekPageAdapter.java        # 周课表 ViewPager2 适配器
│   │       │   ├── CourseEditActivity.java     # 手动新增 / 编辑课程
│   │       │   ├── EduBrowserActivity.java     # 内置教务浏览器与 Cookie 桥接导入
│   │       │   ├── EduScheduleParser.java      # 正方教务 JSON 与周次/节次解析
│   │       │   ├── DBHelper.java               # SQLite v2 建表与升级
│   │       │   ├── CourseManager.java          # 学期与课程数据访问层
│   │       │   ├── ScheduleEntry.java          # 课程安排模型与教学周计算
│   │       │   ├── TodoFragment.java           # 极简待办页面（配套 Adapter/Manager/Item）
│   │       │   ├── NewsFragment.java           # 双源校园资讯页面（配套 Adapter/Item）
│   │       │   └── MineFragment.java           # 学期设置、滚轮日期、主题与 JSON 备份
│   │       └── res/
│   │           ├── layout/                     # 竖屏页面、列表项与弹窗布局
│   │           ├── layout-land/                # 课表横屏单行头部适配
│   │           ├── values/                     # 浅色配色、主题与文案
│   │           └── values-night/               # 深色模式自适应配色
│   └── gradle/libs.versions.toml     # 依赖版本集中管理
├── docs/images/                      # README 展示图标与真机截图
└── README.md
```

### 构建与安装方式
1. **直接体验**：前往本仓库 [Releases](https://github.com/shitianyaa/ClassFlow/releases) 下载已签名的 `ClassFlow.apk`（约 `1.73 MB`），在 Android 8.0 及以上设备直接安装即可使用。
2. **源码构建**：使用 Android Studio 打开 `android/` 目录，等待 Gradle 同步完成后直接运行 `app` 模块；或在 `android/` 目录下执行 `./gradlew assembleRelease` 构建已签名的 Release 安装包。
