assets 说明
==========

离线语音识别：请将完整解压后的 Vosk 模型放入子目录「vosk-model」内（与 app/build.gradle 中逻辑一致，全小写）。

官方模型下载：https://alphacephei.com/vosk/models

正确示例（目录名必须一致）：
  vosk-model/conf/...
  vosk-model/am/...
  vosk-model/graph/...

也可多套一层官方解压目录（常见）：
  vosk-model/vosk-model-small-cn-0.22/conf/...

勿只放 zip；外层文件夹名须为 vosk-model。构建后请重新安装 APK；若仍提示缺模型，请核对 APK 内 assets/vosk-model 是否含上述目录。
