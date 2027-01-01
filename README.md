# RinPlayer

一款专注于**本地带字幕/歌词音频**播放的 Android 播放器。使用 Jetpack Compose 构建，界面设计参考 [NeriPlayer](https://github.com/cwuom/NeriPlayer)。

## 功能特性

- **本地音频播放**通过系统文件选择器授权文件夹（SAF），自动扫描并管理其中的音频文件
  - 在通用设置中选择默认文件夹后立即扫描，首页再次添加时从该位置打开
  - 在文件夹菜单点「刷新」扫描新增、修改或删除的文件。未变化的音频复用已有元数据
  - 临时读取失败时保留已有条目，完整遍历后才清理确认消失的文件
- **字幕/歌词**：
  - 支持 `.vtt`、`.lrc`、`.txt` 三种格式
  - 按文件名规则匹配音频所在子目录的字幕。优先使用设置中的规则，也支持 `track.wav.vtt` 这样的完整文件名
  - 扫描时建立字幕索引。后续增删字幕后，点文件夹菜单中的「刷新」即可更新。旧版升级后尚未刷新的目录仍可自动查找
  - 支持手动添加字幕文件，选择结果会被记住，重启后自动恢复
  - 字幕偏移同步（±10 秒）、字号、颜色、背景透明度、位置调节
  - `TXT` 字幕可按总时长均分或按固定秒数生成时间轴
- **播放控制**：
  - 播放进度波形条（动画波形 + 拖拽 seek）
  - 倍速（0.5x – 2x）、快进快退步长、循环、随机
  - 设置页与播放页共用一次性睡眠定时器。可倒计时、播完当前曲目或播完整个队列后停止
  - 手动切歌后定时器继续生效。队列定时期间按实际播放顺序播放到结尾，结束或取消后恢复循环设置
  - 记住播放位置，返回继续播放
- **媒体库**：
  - 文件夹管理（重命名、自定义封面，默认取文件夹下第一个有封面的作品封面）
  - 收藏、最近播放、播放列表
- **主题与个性化**：
  - 深色 / 浅色 / 跟随系统，一键切换 + 圆形揭示动画
  - 跟随当前音频封面取色，无封面时使用自定义主题种子色（HSV 取色器）
  - 播放页使用封面主色深色渐变，可隐藏封面给字幕留出空间
  - 动效开关控制页面过渡、明暗主题切换、字幕滚动动画和播放波形
  - 自定义背景图（模糊、不透明度可调）
  - 毛玻璃效果（haze）、触觉反馈
- **诊断**：运行时日志 / 崩溃日志查看与导出

## 技术栈

- Kotlin + Jetpack Compose（Material 3）
- Media3 ExoPlayer
- Room（数据库）
- DataStore（偏好设置）
- Coil（图片加载）
- Navigation Compose

## 构建

环境要求：JDK 17+、Android SDK（compileSdk 36）。

```bash
# 调试包
./gradlew :app:assembleDebug

# 单元测试和 Robolectric 回归测试（包括 Room v1 到 v2 升级）
./gradlew :app:testDebugUnitTest

# Lint
./gradlew :app:lintDebug
```

> 注：Windows 下若 Gradle 用户目录路径含非 ASCII 字符（如中文用户名），测试任务可能因 `GradleWorkerMain` 加载失败而报错，可将 `GRADLE_USER_HOME` 指向 ASCII 路径。

## 目录结构

```
app/src/main/java/com/rinplayer/app/
├── core/player/      # 播放核心（PlayerManager、音频焦点、睡眠定时）
├── data/             # Room 数据库 / 仓库（文件夹、播放列表、设置等）
├── domain/model/     # 领域模型
├── service/          # 前台播放服务
├── subtitle/         # 字幕解析（VTT / LRC / TXT / 编码检测 / 匹配）
├── ui/               # Compose UI（主页、播放页、字幕、播放列表、设置）
│   ├── home/         # 主页
│   ├── player/       # 播放页与字幕视图
│   ├── playlist/     # 收藏 / 最近 / 播放列表
│   ├── settings/     # Miuix 风格设置页
│   └── theme/        # 主题系统
└── util/             # 封面提取 / 取色 / 背景存储等
```

## 许可

RinPlayer 使用 **GPL-3.0** 许可。项目大量参考并复用了 [NeriPlayer](https://github.com/cwuom/NeriPlayer)（GPL-3.0）的代码与设计，依据 GPL-3.0 条款，本项目同样以 GPL-3.0 发布。

详见 [LICENSE](./LICENSE)。

## 致谢

- [NeriPlayer](https://github.com/cwuom/NeriPlayer) — UI 设计、组件与实现的重要参考
- [AndroidX](https://developer.android.com/jetpack)、[Compose Multiplatform](https://www.jetbrains.com/lp/compose-multiplatform/)、[Media3](https://developer.android.com/media/media3) 等开源生态
