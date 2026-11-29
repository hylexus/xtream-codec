## Why

调度器页逐张展开原始指标树，难以比较各调度器的执行中和待执行任务。最大执行耗时在服务端被截断到整数秒。

## What Changes

- 用一张总览表横向比较各调度器的当前任务数、累计完成数和平均执行耗时。
- 提供单调度器详情，展示细分提交指标、耗时与元数据。
- 让 `completed.max` 保留亚秒精度，沿用秒作为接口单位。

## Capabilities

### New Capabilities

- `jt808-dashboard-scheduler-overview`：定义调度器实时统计与详情的展示，以及最大耗时的精度。

### Modified Capabilities

无。

## Impact

涉及 `/schedulers` 前端和 `metrics/schedulers` SSE 指标模型。最大耗时可以返回带小数的秒数。
