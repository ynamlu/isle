# 心屿分享页

这是情绪手账二维码指向的落地页。

## 安装入口

「下载正式版」打开最新的 GitHub Release，提供签名 APK 和校验文件。

## 部署

把 `share/` 下的静态网页资源上传到静态托管或 Cloudflare Workers Assets，使用 `index.html` 作为入口。需要一起上传 `about.html`、`style.css`、`icon.png`、`island.svg`、`screenshot.webp` 和 `screenshot.png`（不上传 `README.md`）。

页面特性：

- 首页预览图优先加载 35 KB 的 `screenshot.webp`，以 `screenshot.png` 作为兼容回退；
- 内置微信/QQ 浏览器打开引导条，提示用户点击右上角「在浏览器中打开」以正常下载 APK；
- 按钮下方标注当前版本与系统要求（Android 8.0+，优先选 `arm64-v8a`，暂不支持 iOS）；
- 支持 `prefers-color-scheme: dark` 深色模式与绝对路径的 Open Graph 分享卡片元标签。

## 配置二维码地址

部署完成后，在项目根目录的 `local.properties` 中添加：

```properties
SHARE_QR_URL=https://你的域名/
```

然后重新构建 APK：

```bash
./gradlew :app:assembleDebug
```

手账图右下角的二维码会指向这个地址。

## 当前地址

当前部署地址：

```text
https://isle.ynatech.xyz/
```

如果未配置 `SHARE_QR_URL`，构建默认也使用该地址。
