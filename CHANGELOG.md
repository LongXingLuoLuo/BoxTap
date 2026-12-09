# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.0.1] - 2026-12-10

### Changed
- 应用图标重设计：采用暖橘包裹底色（`#F2843A`）与纯白圆润萌箱 `> ◡ <` 表情，并新增 Android 13+ 单色主题图标（`ic_launcher_monochrome`）。
- 桌面小组件升级为双栏布局（默认推荐 4×2）：左侧独立醒目色块展示最高 `44sp` 大号待取件数，右侧改为可滚动待取件列表（`RemoteViewsService`），支持点击单条复制直达及一键标已取。

## [1.0.0] - 2026-12-10

### Added
- 短信取件码自动解析（`PickupSmsParser`）：重点适配近邻宝 `凭<码>到<位置>...取件` 及常见 `取件码` 模板，自动去横杠复制纯数字；内置菜鸟驿站、丰巢、兔喜、妈妈驿站、京东、速递易识别规则与验证码防误抓过滤。
- 桌面小组件（`BoxTapWidgetProvider`）：展示「待取 N 件」，支持点击主卡复制纯码、点击右侧「已取」切换下一件。
- 柜点链接绑定与支付宝直达：支持为每排柜子绑定二维码链接并通过 `alipays://platformapi/startapp?saId=10000007&qrcode=...` 跳转支付宝取件页，未绑定时退回支付宝扫一扫，设置页支持当场测试链接。
- 多件取件通知栏：静默常驻展示当前取件码与剩余件数，支持「已取 · 切下一个」一键标记并自动复制下一件纯码。
- 国产 ROM 适配：短信权限接收为主，提供通知栏监听（`PickupNotificationListenerService`）可选兜底、历史 7 天短信补扫与忽略电池优化引导。
- CI/CD：配置 GitHub Actions，推送 `v*` 标签自动运行测试、打包并发布 GitHub Release。
