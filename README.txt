Reader Pro Android — v3.6.1 工程预览（未编译）

基于桌面版 3.6 HTML，保留大字卡、医学词库、词根、原文/归类、重复和选区导出逻辑。此版通过 Android 系统 TTS 的离线语音生成 WAV，再在 WebView 中编码 MP3 并保存到 Download/ReaderPro。不是内嵌 Kokoro 模型。必须先在手机上安装离线英语语音；如需 Kokoro，请安装 sherpa-onnx 的独立 TTS Engine 版并在手机设置中设为首选引擎，重开 Reader Pro。引擎所暴露的声音决定实际音色，英美口音选项是偏好而非强制。Android 10+。不包含锁屏/后台播放服务、跨设备同步或内置在线翻译。桌面旧数据不会自动迁移。未编译、未在真机测试，不保证安装或功能成功。

在 GitHub 自动编译：
1. 新建自己的 GitHub 私有仓库（或空仓库），将解压后的所有文件及 .github 文件夹上传到仓库根目录（保留层级）。建议通过 GitHub Desktop 提交整个文件夹，因为浏览器上传可能漏掉隐藏目录。
2. Actions -> Build Reader Pro Android APK -> Run workflow -> main。若首次 push 到 main 自动触发则直接打开运行记录。
3. 构建成功后在该运行记录底部 Artifacts 下载 Reader-Pro-Android-debug；解压获得 app-debug.apk。
4. 传到手机，允许来源安装，安装 APK。Debug 签名仅用于个人测试，不适用于正式发布；若后续构建签名不同，可能不能覆盖安装，卸载会清除本地草稿与笔记，先导出备份。

本机编译：安装 Android Studio/SDK API 35、JDK 17、Gradle 8.9、Python 3、Node.js/npm；在项目根目录执行 gradle :app:assembleDebug。编译时 prepare_encoder.py 会从 npm 下载 lamejs@1.2.1 并打包（LGPL 许可，见包内许可证，项目源码：https://github.com/zhuker/lamejs）。APK 生成于 app/build/outputs/apk/debug/app-debug.apk。

Kokoro 安卓系统引擎官方发布页：https://k2-fsa.github.io/sherpa/onnx/tts/apk-engine.html 。选择 TTS Engine APK 而非普通 TTS demo APK；多数现代 Android 手机为 arm64-v8a，仍需按自己手机架构选。安装后在手机的文字转语音设置选择该引擎，并下载/启用相应离线语音。若引擎不支持 Android 的 synthesizeToFile 或不暴露离线 Voice，本预览版会显示失败，而非自动联网。可以先测试短文本。应用本身没有 INTERNET 权限；外部查词由浏览器单独打开，其他第三方引擎的行为取决于其自身权限。
