# EricJC Music — 交接文档（给 Antigravity）

> 交接时间：2026-12-01 · 项目当前可运行、功能完整、已推送到 GitHub

---

## 一、项目是什么

**EricJC Music**：个人音乐播放器（毕业设计），Vue 3 + Spring Boot 全栈，支持双音质、K歌人声分离、多格式歌词、深色模式。

- 仓库：`git@github.com:Er1cJC/ericjc-music-player.git`（main）
- 本地：`E:\Documents\EricJC_Music`
- 最新提交：`53822d3`（深色模式列表歌名修复）

---

## 二、运行环境（必须原样使用）

| 项 | 值 |
|---|---|
| 前端 | Vue 3.5 + Vite 6 + TS，**http://localhost:5173** |
| 后端 | Spring Boot 3.4.1 + Java 22，**http://localhost:18080** |
| 数据库 | MySQL 8，库 `music_player`，账号 `musicplayer` / `Aa778866` |
| JDK | `E:\Program\Jvav\jdk-22` |
| Maven | `E:\Program\IntelliJ IDEA 2024.3.4\plugins\maven\lib\maven3\bin\mvn.cmd`（无独立 Maven） |
| ffmpeg | 在 PATH（7.0.2） |
| K歌分离 | Pymss Studio：`E:\Program\Pymss Studio\python-runtime\runtime-envs\cuda\Scripts\python.exe`，模型目录 `E:\Documents\.pymss-studio\models` |
| GPU | RTX 4060 Laptop 8G（CUDA 可用） |

**启动后端**（workdir `backend`）：
```powershell
$env:JAVA_HOME='E:\Program\Jvav\jdk-22'
& 'E:\Program\IntelliJ IDEA 2024.3.4\plugins\maven\lib\maven3\bin\mvn.cmd' spring-boot:run
```

**启动前端**（workdir `frontend`）：`npm run dev`

**前提**：MySQL80 服务必须 Running（曾设为"自动"启动）。如果后端报 `Connection refused: getsockopt`，就是 MySQL 停了，需 `services.msc` 启动 MySQL80。

**健康检查**：`http://localhost:18080/api/health` → `{"status":"ok"}`；`http://localhost:5173/` → 200。

---

## 三、目录结构（关键文件）

```
frontend/
  src/App.vue              应用壳：全局状态、路由(activeView+history)、双轨播放、弹窗
  src/components/HomeView.vue        首页推荐流
  src/components/LibraryView.vue     我的音乐
  src/components/SongTable.vue       通用歌曲表（main/playlist/recent 三模式）
  src/components/PlaylistDetailView.vue
  src/components/PlayerBar.vue       底部播放条（音质切换/K歌开关/人声推子）
  src/components/DetailOverlay.vue   歌词详情页
  src/components/AdminPanel.vue      管理后台（自包含：6 个页签）
  src/components/ProfileView.vue / LyricStage.vue / ImageCropper.vue
  src/lyrics/parser.ts               自研歌词解析器（LRC/增强LRC/YRC/QRC/KRC/TTML）
  src/types.ts / src/utils.ts        共享类型与工具
  src/styles.css                     ~3340 行，含完整深色模式覆盖
  index.html                         主题初始化内联脚本（防闪白）

backend/src/main/java/com/ericjc/musicplayer/
  controller/  AdminController（含音频处理）、AlbumController、SongController、AuthController、
               BrandingController、FavoriteController、HistoryController、PlaylistController、ProfileController
  service/     AudioProcessService（转码+K歌分离+批量队列）、FileUploadService、SongService
  entity/      Song（含 audioUrlMp3 / audioUrlFlac / vocalsUrl / instrumentalUrl / karaokeStatus）
  dto/         SongDto
  repository/  SongRepository（含 countKaraokeReady / countLosslessReady / 封面复用查询）
  security/    SecurityConfig（/api/admin/** 需要 ROLE_ADMIN）、JwtAuthFilter
backend/scripts/pymss_separate.py    pymss 分离调用脚本
backend/uploads/                     audio / covers / lyrics / karaoke / avatars / branding（均 gitignored）
```

---

## 四、已完成功能

| 模块 | 说明 |
|---|---|
| 认证 | 注册/登录（JWT），角色 USER/ADMIN，管理接口框架层 `hasRole("ADMIN")` |
| 曲库 | 歌曲列表、搜索（标题/歌手/专辑）、收藏、播放历史 |
| 播放 | 播放/暂停/上下首/进度/音量；**播放状态 localStorage 持久化**（刷新恢复歌曲+进度） |
| 双音质 | 192kbps MP3（全部 174 首）+ FLAC（**仅无损源**，5 首）；播放条可切换 |
| K歌模式 | Mel-Band RoFormer 离线分离人声/伴奏；播放条开关 + **人声推子**（0%=纯伴奏，100%=原曲）；**174/174 已生成** |
| 歌词 | 6 种格式解析、逐字流光、横竖屏自适应、切 tab 后重对齐 |
| 歌单 | 新建/改名/删除/加歌/移歌 |
| 个人中心 | 头像裁剪上传、昵称、签名、统计 |
| 管理后台 | 歌曲管理（排序/搜索/编辑/删除）、用户角色、上传歌曲、批量导入（100 首/2GB）、**音频处理（进度面板）**、网站图标 |
| 封面 | **按专辑名复用**：同专辑共享一张封面，上传时自动套用 |
| 主题 | 深色（默认）/浅色切换，localStorage 记忆，防闪白 |
| 导航 | 浏览器前进/后退（History API），歌词页后退可关闭 |

---

## 五、必须遵守的约定

### 1. 改动后的验证与交付流程
```
改代码 → 前端 npm run build（vue-tsc 类型检查 + vite 构建）/ 后端 mvn -q compile
      → 中文 commit message → git push（失败重试 3~5 次，网络常断）
```
用户已明确授权**自动 push**，不需要逐次确认。

### 2. 测试数据必须清理
临时管理员账号流程：
```powershell
# 注册
POST /api/auth/register  {"username":"dshtestN","password":"Dshtest123!"}
# 提权
mysql -u musicplayer -pAa778866 -e "UPDATE music_player.users SET role='ADMIN' WHERE username='dshtestN';"
# 登录拿 token → 调用管理接口
# 用完删除（favorites/play_history/playlists/users）
```

### 3. PowerShell 5.1 + 中文编码坑（务必注意）
- **不要**用 `mysql -N -e "..."` 然后读中文输出 → 会乱码。用 SQL 文件 + 管道：
  ```powershell
  Get-Content $sqlFile | mysql -u musicplayer -pAa778866 --default-character-set=utf8mb4
  ```
- PowerShell **不支持 `<` 重定向**，必须用 `Get-Content file | mysql`
- SQL 里建临时表要先 `USE music_player;`
- **.bat 文件必须纯 ASCII + CRLF**（中文会破坏 cmd 解析，之前踩过坑）

### 4. CSS/深色模式坑
- 深色模式靠 `[data-theme='dark']` 选择器覆盖，已有 **208+ 条规则**
- **新增任何 UI 都要检查深色模式**：显式 `color: #111827` 这类深色在暗背景下会消失
- **批量扫描深色规则时要处理多行选择器**（`.a,\n.b { ... }`），单行解析会漏（`.song-cell strong` 就是这样漏掉的）
- 封面图片用 **z-index 层级方案**（`img` 在上层、字母占位在下层），**不要依赖 `@load` 事件**（缓存命中时 load 不触发）

### 5. 音频处理注意事项
- 转码/分离在**单线程队列**里串行（GPU 不能并发），批量 K歌约 30–60 秒/首
- 上传新歌会自动触发：192k MP3（必有）+ FLAC（仅无损源）+ K歌分离（异步）
- 无 K歌轨的歌曲，播放条按钮显示禁用
- FFmpeg 参数、pymss 路径在 `application.yml` 的 `app.audio.*` 里配置

---

## 六、当前数据状态

| 项 | 值 |
|---|---|
| 歌曲 | 174 首 |
| 专辑 | 35 个（封面已统一，无不一致） |
| K歌轨 | 174/174 完成 |
| 真无损（有 FLAC） | 5 首（Echoes、忘情牛肉面、ばかみたい、圣诞星、朋友的酒） |
| 只有 192k MP3 | 169 首（源本身是有损格式，**不生成假 FLAC**） |
| uploads 占用 | 约 4.3 GB，E 盘剩余 ~99 GB |
| 默认管理员 | EricJC（密码用户自知） |

---

## 七、已知事项 / 建议下一步

1. **深色模式是最容易出问题的地方**：改任何页面后，切到深色看一遍；用 WCAG 对比度 ≥4.5:1 自检（正文 `#e4e9f1` 15.6:1、次要 `#9fadbf` 8.4:1）。
2. **歌词解析器**（`src/lyrics/parser.ts`）没有正式单元测试，建议把之前的断言落地成测试（毕业设计加分项）。
3. **生产构建部署**未做（目前只有 dev server）。若需要，`npm run build` 产物 + 后端静态托管。
4. `backend/src/main/java/.../controller/注解.txt` 是**用户自己的学习笔记**，不要提交。
5. 用户对 UI 要求高（参考 Spotify/网易云），改样式前先看现有设计语言（玫瑰红 `#e11d48`/`#f43f5e`、圆角 8–18px、卡片半透明）。

---

## 八、一句话总结

项目**已完整可运行**，前端 5173 / 后端 18080 / MySQL 3306 均正常。核心风险是**深色模式的显式颜色覆盖**和**中文编码/多行 CSS 选择器**两个坑，交接时请重点检查这两类问题。
