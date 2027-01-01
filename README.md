代码都是codex写的，如有问题请联系https://openai.com/ 😤

原项目已停止更新，本仓库现为独立维护的主项目。
# blbl-android

一个第三方哔哩哔哩安卓 App，支持触摸、遥控，以及安卓5，适用于平板、TV、车机等设备。

项目地址：https://github.com/mskkjxjs/blbl

## 界面预览

**推荐页**
![推荐页](./example-pic/推荐页.png)

**分类页**
![分类页](./example-pic/分类页.png)

**动态页**
![动态页](./example-pic/动态页.png)

**直播页**
![直播页](./example-pic/直播页.png)

**我的页**
![我的页](./example-pic/我的页.png)

**搜索页**
![搜索页](./example-pic/搜索页.png)

**追番**
![追番](./example-pic/追番.png)

**视频播放页**
![视频播放页](./example-pic/视频播放页.png)

## 功能概览

- 侧边栏导航：搜索 / 推荐 / 分类 / 动态 / 直播 / 我的
- 扫码登录入口
- 视频播放：Media3(ExoPlayer)，支持分辨率/编码/倍速/字幕/弹幕等设置
- 设置页：播放与弹幕偏好等
- 登录后，在视频详情页或播放器选中评论或楼中楼回复，按遥控器右键选中「回复」。按 OK 调出输入法，或按左键返回原评论。
- 在「设置 → 手势与快进」开启「遥控器双击 OK 回复评论」（默认关闭）后，也可以直接在评论上快速按两次 OK 打开回复框。

## 技术栈

- Kotlin + AndroidX + ViewBinding
- Media3(ExoPlayer)/[Ijkplayer](https://github.com/cat3399/ijkplayer)
- OkHttp
- Protobuf-lite
- Material / RecyclerView / ViewPager2

## 构建

环境要求：JDK 17，Android SDK（compileSdk 36）。

调试包：

```
./gradlew assembleDebug
```

发布包（已开启 R8 混淆 + 资源压缩）：

```
./gradlew assembleRelease
```

可选版本参数（本地或 CI）：

```
./gradlew assembleRelease -PversionName=0.2.8 -PversionCode=1000208999
```

## 更新

在“设置 → 关于应用 → 更新通道”选择“仅正式版”或“正式版和测试版”。默认仅接收正式版，启动时自动检查更新。手动选择会保留。切回仅正式版后，等待同版本或更高版本的正式版即可覆盖安装，无需卸载。

应用从 [GitHub Releases](https://github.com/mskkjxjs/blbl/releases) 获取更新说明和安装包。测试版与正式版共用正式签名和包名。开发调试包不参与升级。

### 构建和发布

运行 Android Release 工作流，输入版本号，例如 `0.2.8-beta.1`、`0.2.8-beta.2`、`0.2.8`。主、次、补丁版本各为 0 到 99，测试序号为 1 到 998，正式版保留序号 999。每次分发新包都要递增版本号。

默认仅生成 Actions 构建产物。勾选 publish 后才创建 GitHub Release。测试版自动标记为预发布，不更新 R2 正式版链接。正式发布时同步维护主分支 CHANGELOG.md，便于旧版本发现更新。

## GitHub Actions

仓库包含两套手动触发的工作流：

- Android Debug：手动输入 `version_name`
- Android Release：同上，额外需要签名 Secrets

需要在仓库 Secrets 中配置：

- `RELEASE_KEYSTORE_BASE64`
- `RELEASE_STORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

## 感谢

- https://github.com/SocialSisterYi/bilibili-API-collect B站API收集整理
- https://github.com/xiaye13579/BBLL 优秀的页面设计和操作逻辑，本项目绝大部分页面和操作逻辑都是抄袭BBLL🥰
- https://github.com/bggRGjQaUbCoE/PiliPlus 部分关键功能参考了Piliplus的逻辑
- https://github.com/debugly/ijkplayer 感谢debugly大佬移植的ijkplayer
- 开源第三方B站客户端
- 群友们的详细测试与反馈

## 免责声明

> 不得利用本项目进行任何非法活动。 不得干扰B站的正常运营。 不得传播恶意软件或病毒。 此外，为降低法律风险

1. 🚫禁止在官方平台（b站）及官方账号区域（如b站微博评论区）宣传本项目
2. 🚫禁止在微信公众号平台宣传本项目
3. 🚫禁止利用本项目牟利，本项目无任何盈利行为，第三方盈利与本项目无关


