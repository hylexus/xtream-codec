<script setup lang="ts">
import {onMounted, ref} from "vue";
import {requestServerConfig} from "../api/demo-query-api.ts";
import {QuickstartServerConfig} from "../types/model.ts";

const config = ref<QuickstartServerConfig>()
onMounted(async () => {
  config.value = await requestServerConfig()
})
</script>

<template>
  <el-card v-if="config" shadow="never">
    <template #header>
      <strong>{{ config.server.type === 'REACTIVE' ? '非阻塞版 · WebFlux' : '阻塞版 · Spring MVC' }}</strong>
      <el-link href="/dashboard-ui/" target="_blank" type="primary">打开 Dashboard</el-link>
    </template>
    <el-descriptions :column="2" border>
      <el-descriptions-item label="指令 TCP">{{ config.jt808.instructionServer.tcpServer.port }}</el-descriptions-item>
      <el-descriptions-item label="指令 UDP">{{ config.jt808.instructionServer.udpServer.port }}</el-descriptions-item>
      <el-descriptions-item label="附件 TCP">{{ config.jt808.attachmentServer.tcpServer.port }}</el-descriptions-item>
      <el-descriptions-item label="附件 UDP">{{ config.jt808.attachmentServer.udpServer.port }}</el-descriptions-item>
    </el-descriptions>
    <h3>发送第一条心跳</h3>
    <ol>
      <li>在服务端本机打开终端，进入包含 <code>demo.py</code> 的示例目录。</li>
      <li>运行 <code>python3 demo.py</code>。终端发送 0x0002，收到 0x8001 表示心跳成功。</li>
      <li>在 <router-link to="/trace-log">请求日志</router-link> 中核对 MySQL 中的请求和响应。</li>
    </ol>
    <p>运行 <code>python3 demo.py --attachment</code>，在 <router-link to="/alarm-info">报警附件</router-link> 里预览上传至 RustFS 的图片。</p>
    <p>有持续连接的设备时，可在 <router-link to="/terminals">在线终端</router-link> 中查询终端参数。</p>
  </el-card>
</template>

<style scoped>
strong { margin-right: 24px; }
li, p { line-height: 2; }
code { background: var(--el-fill-color-light); padding: 3px 6px; overflow-wrap: anywhere; }
a { color: var(--el-color-primary); }
</style>
