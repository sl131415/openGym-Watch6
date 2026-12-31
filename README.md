<div align="center">

<img src="docs/images/app-icon.png" width="112" height="112" alt="openGym-Watch6 Icon" />

# 红米手表 6 · openGym 全能终端（openGym-Watch6）

**把科学训练、50Hz IMU 掉速追踪、证据分级生理准备度与全天节律规程，装进 Redmi Watch 6**

*A / B+ / B / B·EMA 逐项标注置信度 · 端侧 50Hz 加速度计实时计数 · 零广告零第三方遥测 · MIT 开源*

[![Release](https://img.shields.io/badge/Release-v0.2.1--rw6-30D158?style=flat-square&logo=github)](https://github.com/sl131415/openGym-Watch6/releases/tag/v0.2.1-rw6)
[![Author](https://img.shields.io/badge/Author-SLZ-1C1C1E?style=flat-square&logo=github&logoColor=white)](#作者与联系)
[![Contact](https://img.shields.io/badge/Contact-3179382863%40qq.com-0A84FF?style=flat-square&logo=maildotru&logoColor=white)](mailto:3179382863@qq.com)
[![Watch](https://img.shields.io/badge/Redmi%20Watch%206-432%C3%97514%20%C2%B7%20Vela%204.0-30D158?style=flat-square)](#四大核心模块)
[![Android](https://img.shields.io/badge/Android-8.0%E2%80%9316-3DDC84?style=flat-square&logo=android&logoColor=white)](#快速安装与配对)
[![License](https://img.shields.io/badge/License-MIT-white?style=flat-square)](LICENSE)

[**简体中文**](README.md) · [**English**](README_EN.md) · [**更新日志**](docs/CHANGELOG.md) · [**算法白皮书**](docs/ALGORITHMS.md) · [**下载安装**](https://github.com/sl131415/openGym-Watch6/releases/latest)

<br />

<img src="docs/images/hero-banner.png" width="100%" alt="openGym-Watch6 Hero Banner" />

</div>

---

## 为什么做 openGym-Watch6？

Redmi Watch 6 拥有出色的 `432×514` OLED 大屏和 50Hz 3 轴加速度计，却长期缺乏真正服务于**严肃力量训练与科学恢复**的腕上终端。市面上多数穿戴健康功能喜欢包装黑盒“神秘分数”，甚至宣称“手腕测血管年龄”“传感器读心情”。

**openGym-Watch6** 的设计铁律只有一条：**每一项指标都必须透明公开算法、诚实标注证据等级与置信度，绝不编造生理读数。**

---

## 五大科学算法与证据分级

> 完整公式、置信度动态规则与传感器权限边界见 [**《科学算法与证据分级白皮书》**](docs/ALGORITHMS.md)。

| # | 核心能力 | 证据等级 | 置信度标注 | 底层原理 | 运行位置 | 诚实边界 |
| :-: | :--- | :---: | :---: | :--- | :---: | :--- |
| 1 | **训练准备度 / 恢复分** | **A 级** | `高置信` | 28d 静息心率 RHR Z-score + 7d 睡眠债 + EWMA ACWR + 连续未减载标记 | 自建服务端 | 不替代医疗诊断；历史不足自动降权 |
| 2 | **精力电池 / 疲劳预警** | **B+ 级** | `中高` | 透明充放电账单：睡眠充电 −（压力 + 步数消耗 + 力量组数） | 自建服务端 | 每一项加减分公开可见 |
| 3 | **50Hz IMU 计数 & 掉速（VBT）** | **B+ 级** | `中高·50Hz` | 旋转无关标量去重力 + 峰谷计数 + Tempo + 速度衰减率 | **手表端侧直跑** | 受动作幅度影响，随时可手动改数兜底 |
| 4 | **心肺体能年龄** | **B 级** | `中 / 中低·缺腰围` | 公开流行病学回归公式（RHR + VO₂max 估算 + 腰围 + 年龄） | 自建服务端 | **非 PPG 血管硬化年龄**；缺腰围自动降级提示 |
| 5 | **生理唤醒 × EMA 3秒自评** | **B·EMA** | `需3秒自评` | 压力/RHR 偏移触发 + 手腕 3 秒点选情绪/精力闭环 | 服务端 + 手表 | **传感器只测唤醒度，不硬猜心情正负** |

---

## 四大核心模块 · 432×514 原生 1:1 界面

> 下方截图均直接渲染自本仓库 `wearable/src/pages/index/index.ux` 真实运行代码。

<div align="center">
<img src="docs/images/screens-showcase.png" width="100%" alt="openGym-Watch6 Screens Showcase" />
</div>

1. **力量训练 + 50Hz IMU Pro（翡翠绿 `#30D158`）**：支持双侧/单侧（`L/R`）独立记录、离线待传队列（`outbox`）、组间倒计时震动提醒、**组内「列表」自由切换动作**；单组内一键开启 50Hz 加速度计，实时展示次数、向心/离心节奏、**速度衰减三色微条**、**20%/35% 双段手腕震动提醒**与 **`回填` 胶囊**一键写回当前组。
2. **科学准备度 + 算法透明详情页（科技蓝 `#0A84FF`）**：同步自建服务端真实历史数据，同屏展示恢复分、精力电池、心肺体能年龄与生理唤醒度（均带能量进度条）；**点击任意一张卡片直达透明详情页**，逐项查看子因子彩色进度条与**置信度加减分明细账单**。
3. **全天节律规程 Pro（星云紫 `#A291FF`）**：内置 26/22 分钟 N2 午睡计时、**晨间户外光照 10m 倒计时**、4 小时米诺地尔禁洗护盾、**补剂 E27 钙铁 `<2h` 冲突预警**、14:00 咖啡因硬线与 R7 睡前六步降落清单，全部 7 项节律统一回写云端。
4. **3 秒状态自评与急救工具（极光青 `#40C8E0`）**：手腕 3 秒点选精力（1–5）、情绪标签与今日愉悦事件，一键回写云端并实时提升情绪置信度（`42% → 82%`）；支持 5 秒体重/腰围快录（补齐腰围即提升体能年龄置信度）；内置 **60 秒生理叹息** 与 **5 分钟盆底肌纯震动盲练**。
5. **Android 伴侣桥 `v0.2.1`**：内置纯原生**近 7 天睡眠 & RHR 双轨趋势图**（7h 虚线参考）、**蓝牙链路诊断日志弹窗**（一键复制）、开机/升级自动恢复后台服务与蓝牙单包智能瘦身（`≤ 3500 B`）。

---

## 系统架构

> **为什么需要 Android 伴侣桥？** Redmi Watch 6（Xiaomi Vela 4.0）为纯蓝牙 5.4 手表，无直连公网能力，且光学心率/HRV 原始数据由系统健康服务独占。伴侣桥负责安全连接你的自建服务端，将大型训练快照自动裁剪至蓝牙单包预算（`≤ 3500 B`）后经由蓝牙直推手表。

```mermaid
flowchart LR
    A["小米运动健康 / 穿戴数据"] --> B["自建 openGym 服务端<br/>(/api/watch/readiness & wellness)"]
    B <-->|HTTPS + X-Watch-Token| C["Android 伴侣桥 APK<br/>(蓝牙单包预算裁剪 ≤3500B)"]
    C <-->|"Xiaomi Interconnect SDK (BT 5.4)"| D["Redmi Watch 6 手表端<br/>(Xiaomi Vela 4.0 · 240KB)"]
    D --> E["50Hz 端侧加速度计<br/>计数 / Tempo / VBT 代理"]
    D --> F["A / B+ / B / B·EMA<br/>诚实证据分级仪表盘"]
```

---

## 快速安装与配对

### 1. 下载同源签名双端安装包

前往 [**Releases · v0.2.1-rw6 (SLZ Edition)**](https://github.com/sl131415/openGym-Watch6/releases/tag/v0.2.1-rw6) 下载：

- 手表端：`Watch6-openGym-0.2.0-rw6.rpk`（约 **`270 KB`**，秒装秒开，同源证书可直接覆盖升级）
- 手机桥：`Phone-openGymBridge-0.2.1.apk`（轻量纯原生，已修复云端协议，含 7 天趋势图与诊断日志）
- 校验清单：`SHA256SUMS.txt`

### 2. 3 步上手

1. **安装手表端 `.rpk`**：使用开源工具 [**AstroBox-NG**](https://github.com/AstralSightStudios/AstroBox-ng) 将 `Watch6-openGym-0.2.0-rw6.rpk` 拖入手表安装；安装完断开 AstroBox 并连回「小米运动健康」。
2. **安装手机桥 `.apk`**：在 Android 8.0–16 手机安装 `Phone-openGymBridge-0.2.1.apk`，点击 **「连接并授权手表」**；可先点 **「推送 V0.2.0 演示数据」** 5 秒验收全套表屏与 7 天趋势图！
3. **12 位配对码直连你的自建服务端**：在自建 openGym 网页端「设置 → Watch」生成 12 位配对码，填入手机桥的**服务器地址 + 配对码**，点击 **「一键配对并同步」** 即可完成全部闭环。

---

## 源码编译与校验

> 本公开仓库遵循严格隐私合规要求，**不包含**签名私钥（`signing/`、`wearable/sign/`）、闭源 SDK（`android/app/libs/*.aar`）或任何私人服务器地址。详见 [`PRIVACY.md`](PRIVACY.md) 与 [`SECURITY.md`](SECURITY.md)。

```bash
# 1. 运行手表端全部单元测试（session / IMU / rhythm / protocol）
npm test

# 2. 公开仓库脱敏与安全扫描
npm run check:public

# 3. 构建手表端 .rpk 与包体/签名校验（需自备 wearable/sign/debug/ 调试证书）
npm run build:wearable
npm run check:package
npm run verify:rpk -- wearable/dist/io.github.slz.opengym.watch6.debug.0.1.0-rw6.rpk

# 4. 生成 4 屏交互预览 HTML
npm run preview

# 5. Android 伴侣桥单测与编译（需放置官方 AAR 至 android/app/libs/）
cd android && ./gradlew :app:testDebugUnitTest :app:assembleDebug
```

---

## 仓库结构

```text
openGym-Watch6/
├── android/          # Android 伴侣桥（配对/蓝牙分包裁剪/保活重连/JUnit 单测）
├── wearable/         # Redmi Watch 6 快应用（4 Tab 满血 UI、50Hz IMU、节律引擎）
├── tools/            # 资产生成、包体校验、RPK 验签、四屏预览与脱敏扫描
├── docs/             # 展示图与《科学算法与证据分级白皮书》
├── LICENSE           # MIT License
├── PRIVACY.md        # 隐私与零遥测说明
└── SECURITY.md       # 安全漏洞私下反馈指南
```

---

## 作者与联系

- **作者 / 维护者**：**SLZ**
- **联系邮箱**：[**`3179382863@qq.com`**](mailto:3179382863@qq.com)
- **项目主页**：[https://github.com/sl131415/openGym-Watch6](https://github.com/sl131415/openGym-Watch6)
- **反馈交流**：欢迎提交 [GitHub Issue](https://github.com/sl131415/openGym-Watch6/issues) 或发邮件交流！

---

## 致谢与许可证

- 本项目由 **SLZ** 独立设计与开发；感谢开源健身生态 **`openGym`** 与穿戴管理工具 [**`AstroBox-NG`**](https://github.com/AstralSightStudios/AstroBox-ng) 提供的生态与安装支持。
- 科学算法与信号处理理念致谢公开学术研究 **NTNU HUNT Fitness Age**（Nes et al., *MSSE*）、临床 **EMA** 评估范式，以及开源社区 **`NeuroKit2`**、**`pyhrv`**、**`heartpy`**、**`Smart-Workout-Tracking-ML`**、**`LFTVBT`** 的研究启发。
- 开源协议：[**MIT License**](LICENSE)。如果这个项目帮到了你的训练与恢复，欢迎点一个 **Star ⭐** 支持！

<div align="center">
<sub>Designed &amp; Crafted by <b>SLZ</b> · Contact: <a href="mailto:3179382863@qq.com">3179382863@qq.com</a></sub>
</div>
