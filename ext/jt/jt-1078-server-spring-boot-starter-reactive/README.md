# JT/T 1078 音视频服务

本扩展仍在开发中，暂未纳入 Maven Central 发布范围。可从仓库运行 [WebFlux 示例](../../../quick-start/jt/jt-1078-server-quick-start-nonblocking/docker/jt-1078-server-quick-start-nonblocking)或 [Servlet 示例](../../../quick-start/jt/jt-1078-server-quick-start-blocking/docker/jt-1078-server-quick-start-blocking)。

## 开发进度

- [ ] 简化代码
- [ ] 解决码流断开时未消费数据未释放的问题
- 传输协议
    - [x] TCP
    - [x] UDP
        - [ ] 支持单个 UDP 包包含多个 RTP 包
        - [ ] 处理 UDP 包乱序
- [ ] 音频
    - [x] ADPCMA
    - [x] G711，移植自 [mazcpnt/maz-g711](https://gitee.com/mazcpnt/maz-g711/blob/master/maz_cpnt_g711.c)
    - [ ] G726
    - [x] AAC，感谢 [@sky](https://gitee.com/hui_hui_zhou/open-source-repository) 提供参考
- [ ] 视频
    - [x] H.264
    - [ ] H.265
- SIM 卡号
    - [x] `BCD[6]`
    - [x] `BCD[10]`，感谢 [@sky](https://gitee.com/hui_hui_zhou/open-source-repository)
- [ ] 开发 [jt-1078-server-dashboard-ui](../jt-1078-server-dashboard-ui)

## 音视频资料和参考实现

- ADPCMA
    - [MultimediaWiki · IMA ADPCM](https://wiki.multimedia.cx/index.php/IMA_ADPCM)
    - [https://www.hentai.org.cn/article?id=8](https://www.hentai.org.cn/article?id=8)
    - [Symphonia](https://github.com/pdeljanov/Symphonia.git)
    - [IMA ADPCM 文档](https://www.cs.columbia.edu/~hgs/audio/dvi/IMA_ADPCM.pdf)
    - [Microchip 应用笔记](https://ww1.microchip.com/downloads/en/AppNotes/00643b.pdf)
- 视频与封装
    - [Adobe FLV 文件格式规范](https://rtmp.veriskope.com/pdf/video_file_format_spec_v10.pdf)
    - [matrixy/jtt1078-video-server](https://gitee.com/matrixy/jtt1078-video-server)
    - [sky/jt1078](https://gitee.com/hui_hui_zhou/open-source-repository)
    - [ldming/JT1078](https://gitee.com/ldming/JT1078)
    - [https://www.bilibili.com/video/BV1nG4y1u7HT](https://www.bilibili.com/video/BV1nG4y1u7HT)
    - [https://www.jianshu.com/p/916899d4833b](https://www.jianshu.com/p/916899d4833b)
    - [https://www.jianshu.com/p/07657d85617e](https://www.jianshu.com/p/07657d85617e)
    - [https://www.cnblogs.com/chyingp/p/flv-getting-started.html](https://www.cnblogs.com/chyingp/p/flv-getting-started.html)
    - [https://www.cnblogs.com/CoderTian/p/8278369.html](https://www.cnblogs.com/CoderTian/p/8278369.html)
    - [FLV 样例文件](https://sample-videos.com/index.php#sample-flv-video)

源码归属见[第三方源码声明](../../../THIRD-PARTY-SOURCE-NOTICES.txt)，分发材料见[第三方许可材料](../../../THIRD-PARTY-MATERIALS.md)。
