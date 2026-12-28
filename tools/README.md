# tools

## extract_gopeed_web_assets.py

从 Gopeed 的 macOS 二进制中提取随包分发的 Flutter Web 资源（`dist/` 目录），用于本地核对与二次打包。

Gopeed 的 Go 二进制把 Web 前端资源以 Go `embed.FS` 形式嵌进 Mach-O 的 `__DATA` 段。该脚本解析 Mach-O 的 load commands，定位 `dist/index.html` 记录，逐条校验资产名、长度与摘要后原样导出。

```bash
python3 tools/extract_gopeed_web_assets.py <gopeed-binary> <output-dir>
```

输出目录会得到完整的 `dist/` 树（`index.html`、`main.dart.js`、`flutter_bootstrap.js` 等）。

脚本只做**读取与导出**，不修改 Gopeed 二进制；是否使用提取出的资源、如何再分发，请自行确认 Gopeed 的 GPL-3.0 授权要求。
