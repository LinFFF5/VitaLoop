<template>
  <div class="page-wrap">
    <!-- 顶部 4 张汇总卡 -->
    <div v-if="stats" class="kpi-grid-4">
      <el-card shadow="never">
        <div class="kpi-top">
          <span class="k-label">平台用户总数</span>
          <span class="icon-badge is-green"><el-icon><UserFilled /></el-icon></span>
        </div>
        <div class="k-val">{{ stats.userCount }}</div>
      </el-card>
      <el-card shadow="never">
        <div class="kpi-top">
          <span class="k-label">食物 / 运动库规模</span>
          <span class="icon-badge is-blue"><el-icon><Bowl /></el-icon></span>
        </div>
        <div class="k-val">{{ stats.foodCount }} / {{ stats.exerciseCount }}</div>
      </el-card>
      <el-card shadow="never">
        <div class="kpi-top">
          <span class="k-label">DeepSeek / 本地回退</span>
          <span class="icon-badge is-orange"><el-icon><Cpu /></el-icon></span>
        </div>
        <div class="k-val">{{ stats.deepSeekCount }} / {{ stats.fallbackCount }}</div>
      </el-card>
      <el-card shadow="never">
        <div class="kpi-top">
          <div class="k-label-row">
            <span class="k-label">误差修正均值 / 拦截</span>
            <el-popover trigger="click" placement="bottom" :width="260">
              <template #reference>
                <button type="button" class="info-icon-btn" aria-label="审计指标说明">
                  <el-icon><InfoFilled /></el-icon>
                </button>
              </template>
              <div class="popover-copy">
                误差修正均值统计模型自估热量与库内二次校验真实热量的平均绝对差值；拦截总数为白名单过滤掉的越界或虚构条目数。
              </div>
            </el-popover>
          </div>
          <span class="icon-badge is-danger"><el-icon><DocumentChecked /></el-icon></span>
        </div>
        <div class="k-val">
          {{ stats.avgCalorieCorrectionKcal ?? 0 }} <small>kcal</small> / {{ stats.totalBlockedInvalidCount ?? 0 }}
        </div>
      </el-card>
    </div>

    <!-- 2 列 ECharts 迷你可视化图 -->
    <el-row :gutter="16" style="margin-top: 16px;">
      <el-col :xs="24" :lg="9" class="col-gap">
        <el-card shadow="never">
          <template #header><span class="head-title">执行引擎调用占比</span></template>
          <div class="donut-wrap">
            <div ref="providerChartRef" style="height: 220px;"></div>
            <div v-if="stats" class="donut-center">
              <div class="dc-num tabular">{{ (stats.deepSeekCount || 0) + (stats.fallbackCount || 0) }}</div>
              <div class="dc-sub">总调用</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="15">
        <el-card shadow="never">
          <template #header><span class="head-title">近期调用耗时 (ms) 与误差修正 (kcal)</span></template>
          <div ref="latencyChartRef" style="height: 220px;"></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 审计日志表格 -->
    <el-card shadow="never" style="margin-top: 16px;">
      <template #header>
        <div class="card-head">
          <span class="head-title">生成引擎调用与防幻觉审计日志</span>
          <el-radio-group v-model="providerFilter" size="small" @change="loadLogs">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="DEEPSEEK">DEEPSEEK</el-radio-button>
            <el-radio-button value="LOCAL_FALLBACK">LOCAL_FALLBACK</el-radio-button>
          </el-radio-group>
        </div>
      </template>

      <div class="table-scroll">
        <el-table :data="logs" size="small" stripe>
          <el-table-column prop="planDate" label="日期" width="108" />
          <el-table-column prop="userId" label="用户 ID" width="76" />
          <el-table-column label="执行引擎" width="152">
            <template #default="{ row }">
              <el-tag size="small" :type="row.provider === 'DEEPSEEK' ? 'success' : 'info'" effect="plain">
                {{ row.provider }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="latencyMs" label="耗时(ms)" width="90" />
          <el-table-column label="自估(kcal)" width="92">
            <template #default="{ row }">{{ row.llmEstimatedCalories ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="校验(kcal)" width="92">
            <template #default="{ row }">{{ row.verifiedCalories ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="拦截" width="66">
            <template #default="{ row }">
              <el-tag size="small" :type="(row.blockedInvalidCount || 0) > 0 ? 'danger' : 'info'" effect="plain">
                {{ row.blockedInvalidCount ?? 0 }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="fallbackReason" label="回退/备注说明" min-width="200" />
        </el-table>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { api } from '../../api'

const stats = ref(null)
const logs = ref([])
const allLogs = ref([])
const providerFilter = ref('')

const providerChartRef = ref(null)
const latencyChartRef = ref(null)
let providerChart = null
let latencyChart = null

async function loadLogs() {
  const params = { limit: 50 }
  if (providerFilter.value) params.provider = providerFilter.value
  const list = (await api.adminAiLogs(params)) || []
  logs.value = list
  if (!providerFilter.value) {
    allLogs.value = list
  }
}

async function loadAll() {
  const [s] = await Promise.all([api.adminStats(), loadLogs()])
  stats.value = s
  await nextTick()
  renderCharts()
}

function renderCharts() {
  if (providerChartRef.value && stats.value) {
    if (!providerChart) providerChart = echarts.init(providerChartRef.value)
    providerChart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      legend: { bottom: 0, textStyle: { color: '#55665F', fontSize: 12 } },
      series: [
        {
          type: 'pie',
          center: ['50%', '45%'],
          radius: ['54%', '76%'],
          itemStyle: { borderColor: '#FFFFFF', borderWidth: 2, borderRadius: 5 },
          label: { show: false },
          data: [
            { name: 'DEEPSEEK', value: stats.value.deepSeekCount || 0, itemStyle: { color: '#1F7A61' } },
            { name: 'LOCAL_FALLBACK', value: stats.value.fallbackCount || 0, itemStyle: { color: '#E87A3E' } }
          ]
        }
      ]
    })
  }

  if (latencyChartRef.value) {
    if (!latencyChart) latencyChart = echarts.init(latencyChartRef.value)
    const recent = [...allLogs.value].slice(0, 10).reverse()
    const labels = recent.map((l, idx) => `#${l.id ?? idx + 1}`)
    const latencies = recent.map((l) => Number(l.latencyMs || 0))
    const diffs = recent.map((l) =>
      l.llmEstimatedCalories != null && l.verifiedCalories != null
        ? Math.abs(l.llmEstimatedCalories - l.verifiedCalories)
        : 0
    )

    latencyChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['耗时(ms)', '误差修正(kcal)'], textStyle: { color: '#55665F', fontSize: 12 } },
      grid: { left: 48, right: 44, top: 34, bottom: 26 },
      xAxis: { type: 'category', data: labels },
      yAxis: [
        { type: 'value', name: 'ms', splitLine: { lineStyle: { color: '#EEF2EF' } } },
        { type: 'value', name: 'kcal', splitLine: { show: false } }
      ],
      series: [
        {
          name: '耗时(ms)',
          type: 'bar',
          barMaxWidth: 24,
          data: latencies,
          itemStyle: {
            borderRadius: [5, 5, 0, 0],
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: '#3A7CA5' },
              { offset: 1, color: '#83B4D1' }
            ])
          }
        },
        {
          name: '误差修正(kcal)',
          type: 'line',
          yAxisIndex: 1,
          smooth: true,
          symbolSize: 7,
          data: diffs,
          lineStyle: { width: 2.2, color: '#E87A3E' },
          itemStyle: { color: '#E87A3E' }
        }
      ]
    })
  }
}

function handleResize() {
  providerChart?.resize()
  latencyChart?.resize()
}

onMounted(() => {
  loadAll()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  providerChart?.dispose()
  latencyChart?.dispose()
})
</script>

<style scoped>
.kpi-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;
}
.k-label-row {
  display: flex;
  align-items: center;
  gap: 5px;
}
.k-label {
  font-size: 13px;
  color: var(--app-text-secondary);
}
.k-val {
  font-size: 24px;
  font-weight: 700;
  color: var(--app-text);
  margin-top: 8px;
}
.k-val small {
  font-size: 12px;
  font-weight: 500;
  color: var(--app-text-muted);
}
.donut-wrap {
  position: relative;
}
.donut-center {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 198px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
}
.dc-num {
  font-size: 26px;
  font-weight: 700;
  color: var(--app-text);
  line-height: 1.1;
}
.dc-sub {
  font-size: 11.5px;
  color: var(--app-text-muted);
  margin-top: 2px;
}
.card-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.head-title {
  font-weight: 600;
  font-size: 14.5px;
}
.col-gap {
  margin-bottom: 0;
}
@media (max-width: 1200px) {
  .col-gap {
    margin-bottom: 14px;
  }
}
</style>
