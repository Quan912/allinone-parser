# 全能解析 macOS 本机构建

此版本面向 Apple Silicon（arm64）。应用包内包含 Java 21 运行时，可在访达中双击启动。

## 源码来源

- [tidain/YunX-Desktop v1.3.4](https://github.com/tidain/YunX-Desktop/commit/00a030f778a65840e9be65baecb15497a94b04ec)
- [chnpenn/YunX-Desktop-For-Mac 1.3.6](https://github.com/chnpenn/YunX-Desktop-For-Mac/commit/0e6e4840439621d8666e0495b63f4ac0d8f4bfac)

在社区 macOS 移植分支上合入官方 v1.3.4 自共同提交 `3700c1c` 以来的修改，包括下载列表懒加载、浏览器扩展传入的非 ASCII Cookie 兼容和百度网盘下载请求头修复。应用版本号沿用移植分支的 `1.3.6`。源码采用 AGPL-3.0，见仓库根目录的 `LICENSE`。

## 编译和打包

在 Apple Silicon Mac 的源码目录运行以下命令。运行时准备脚本会下载并校验项目指定的 JetBrains JDK 21，并检查 macOS 输入法兼容性。

```bash
bash scripts/setup-macos-runtime.sh > .yunx-runtime-path
export JAVA_HOME="$(cat .yunx-runtime-path)"
./gradlew :desktop:test :desktop:verifyPackagedRuntime
```

构建完成后，应用位于 `desktop/build/compose/binaries/main/app/AllInOneParser.app`。可在访达中双击打开，或复制到「应用程序」。此本地构建未经过 Apple 公证。
