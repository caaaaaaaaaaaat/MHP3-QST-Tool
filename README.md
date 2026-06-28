# MHp3配信任务管理器

> 供使用 PPSSPP 模拟器游玩《怪物猎人P3》的用户方便地管理配信任务的 Android 应用。

## 简介

本应用用于配合 PPSSPP 模拟器管理《怪物猎人 Portable 3rd》的配信任务（Download Quest）。
配信任务文件存放在 PPSSPP 的 `PSP/SAVEDATA/ULJM05800QST` 目录下，本工具提供以下能力：

- **导入配信**：支持从压缩包（ZIP）、本地文件夹导入，自动校验配信结构。
- **切换配信**：一键将选中的配信任务部署到 PPSSPP 工作区（`ULJM05800QST`），未启用时显示圆圈图标，启用后显示对号图标。
- **导出配信**：将配信打包为 ZIP 并通过系统分享发送到 QQ / 微信等平台。
- **删除配信**：删除正在启用的配信时，同时清除工作区配信文件。
- **多语言**：简体中文、English、日本語，默认跟随系统语言。
- **PSP 目录设置**：首次启动时引导选择 PSP 数据目录，也可在设置页随时更改。
- **关于页**：展示版本号、作者信息。

## 配信任务结构

一个合法的配信任务必须是一个名为 `ULJM05800QST` 的文件夹，且其中以下 5 个文件**缺一不可**：

| 文件 | 说明 |
|------|------|
| `ICON0.PNG` | 配信图标 |
| `MHP3RD.BIN` | 配信数据 |
| `PARAM.SFO` | 参数信息 |
| `PIC1.PNG` | 背景图 |
| `Thumbs.db` | 缩略图缓存 |

导入时若结构不符合要求，应用会提示「非法的配信文件」。

> ⚠️ **重要**：本应用**绝不会**触碰 `ULJM05800` 文件夹——那是你的游戏存档。

## 使用说明

### 安装

在[Releases](https://github.com/caaaaaaaaaaaat/MHp3QuestManager/releases)中下载apk文件安装到安卓手机

### 首次使用

1. 安装并运行 [PPSSPP](https://www.ppsspp.org/) 模拟器至少一次（以创建 PSP 数据目录）。
2. 打开「MHp3配信任务管理器」。
3. 应用会请求「所有文件访问权限」，请授予（用于读写 PSP 数据目录）。
4. 若未检测到 PSP 目录，应用会弹出引导对话框，请选择 PSP 数据目录（通常为 `PSP` 或 `PPSSPP/PSP` 文件夹）。
5. 应用自动定位到 `SAVEDATA/ULJM05800QST` 工作区。

### 导入配信

1. 主界面点击右下角 **+** 按钮。
2. 选择导入方式：
   - **从压缩包导入**：选择一个包含 `ULJM05800QST` 文件夹的 ZIP。
   - **从文件夹导入**：选择包含 `ULJM05800QST` 子文件夹的目录。
3. 输入配信任务名称（自定义标识）。
4. 校验通过后，配信会保存到应用内部，并显示在列表中。

### 切换 / 导出 / 删除

- **切换**：点击列表项的 ⭕（未启用）或 ✓（已启用）图标，将该配信部署到 PPSSPP 工作区。
- **导出**：点击分享图标，将配信打包为 ZIP 并通过系统分享。
- **删除**：点击垃圾桶图标；若删除的是正在启用的配信，工作区配信文件也会一并清除。

### 设置

- 主界面右上角齿轮图标进入设置。
- **PSP 目录设置**：更改 PPSSPP 的 PSP 数据目录位置。
- **多语言设置**：简体中文 / English / 日本語 / 跟随系统。
- **关于**：查看版本号与作者信息。

## 技术栈

| 组件 | 版本 |
|------|------|
| 语言 | Kotlin 2.0.21 |
| 构建 | Gradle 8.9（本地分发包） |
| AGP | 8.7.3 |
| 最低 SDK | 24 (Android 7.0) |
| 目标 SDK | 34 (Android 14) |
| UI | Material Design 3 + ViewBinding |
| 语言切换 | AppCompat `setApplicationLocales` + `autoStoreLocales` |

## 构建方法

```bash
# 使用本地 Gradle 8.9 分发包（无需联网获取 Gradle）
./gradlew assembleDebug
```

构建产物：`app/build/outputs/apk/debug/app-debug.apk`

## 项目结构

```
app/src/main/
├── java/com/xiaoyi/mhp3qst/
│   ├── Mhp3App.kt              # Application 入口
│   ├── Constants.kt            # 常量（配信文件夹名、必需文件等）
│   ├── data/
│   │   ├── Quest.kt            # 配信任务数据模型
│   │   └── QuestRepository.kt  # 配信仓库（增删查改 + 活跃状态）
│   ├── util/
│   │   ├── FileUtils.kt        # 文件复制/删除/名清理
│   │   ├── LocaleHelper.kt    # 多语言切换（系统语言兜底 zh-CN）
│   │   ├── QuestValidator.kt  # 配信结构校验
│   │   ├── StorageHelper.kt   # 存储路径 + 工作区检测 + 权限检查
│   │   └── ZipUtils.kt        # 压缩/解压配信
│   └── ui/
│       ├── main/               # 主页（配信列表 + 导入）
│       ├── settings/           # 设置页（多语言 + PSP 目录设置）
│       ├── about/              # 关于页
│       └── dialog/             # 导入选择 / 命名对话框
└── res/
    ├── values/                 # 简体中文（默认）
    ├── values-en/              # English
    ├── values-ja/              # 日本語
    ├── values-zh-rCN/          # 简体中文（显式）
    └── ...                     # 图标、主题、布局
```

## 扩展性

- **新增配信格式**：在 `Constants.kt` 中扩展，并在 `QuestValidator.kt` 中加入校验。
- **新增设置项**：在 `res/xml/preferences.xml` 中添加，无需改逻辑。
- **新增语言**：新建 `values-<tag>/strings.xml` 并在 `locale_config.xml` 中登记。

## 权限说明

| 权限 | 用途 |
|------|------|
| `READ_EXTERNAL_STORAGE` | Android 9 及以下读取配信 |
| `WRITE_EXTERNAL_STORAGE` | Android 9 及以下写入配信 |
| `MANAGE_EXTERNAL_STORAGE` | Android 11+ 读写 PSP 数据目录 |

## 版本

v0.3 — 移除 QQ 导入、新增 PSP 目录手动设置、优化图标

v0.4 — 修复浅色模式工具栏标题/图标不可见问题
