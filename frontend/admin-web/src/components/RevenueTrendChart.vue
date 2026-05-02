<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { VChart } from '@visactor/vchart'

const props = defineProps({
  trend: {
    type: Array,
    default: () => [],
  },
})

const chartEl = ref(null)
let chart = null
let resizeObserver = null

const chartRows = computed(() => (props.trend || []).map((item) => ({
  date: item.date,
  dateLabel: formatDateLabel(item.date),
  revenueYuan: Number((Number(item.revenueCent || 0) / 100).toFixed(2)),
  paidOrderCount: Number(item.paidOrderCount || 0),
  newUserCount: Number(item.newUserCount || 0),
})))

function formatDateLabel(date) {
  if (!date || typeof date !== 'string') return '--'
  return date.slice(5).replace('-', '/')
}

function formatMoney(value) {
  return `￥ ${Number(value || 0).toFixed(2)}`
}

function formatCount(value) {
  return `${Number(value || 0)} 个`
}

function getMetricNameByField(field) {
  if (field === 'revenueYuan') return '收益金额'
  if (field === 'paidOrderCount') return '支付订单'
  if (field === 'newUserCount') return '新增用户'
  return ''
}

function getTooltipMetricName(series) {
  const spec = series?.getSpec?.()
  return spec?.name || getMetricNameByField(spec?.yField)
}

function formatMetricValue(metricName, datum) {
  if (metricName === '收益金额') return formatMoney(datum?.revenueYuan)
  if (metricName === '支付订单') return formatCount(datum?.paidOrderCount)
  if (metricName === '新增用户') return formatCount(datum?.newUserCount)
  return ''
}

function buildDimensionTooltipContent(prev, data) {
  const rows = data?.[0]?.data || []
  return rows.map((item, index) => {
    const datum = Array.isArray(item.datum) ? item.datum[0] : item.datum
    const metricName = getTooltipMetricName(item.series)
    return {
      ...(prev?.[index] || {}),
      key: metricName,
      value: formatMetricValue(metricName, datum),
      datum,
    }
  })
}

function buildDimensionTooltipTitle(_, data) {
  const firstRow = data?.[0]?.data?.[0]
  const datum = Array.isArray(firstRow?.datum) ? firstRow.datum[0] : firstRow?.datum
  return {
    value: datum?.dateLabel || '',
  }
}

function buildSpec(rows) {
  return {
    type: 'common',
    autoFit: true,
    padding: { top: 24, right: 56, bottom: 30, left: 56 },
    data: [
      {
        id: 'trendData',
        values: rows,
      },
    ],
    tooltip: {
      activeType: ['mark', 'dimension'],
      dimension: {
        updateTitle: buildDimensionTooltipTitle,
        updateContent: buildDimensionTooltipContent,
      },
    },
    axes: [
      {
        orient: 'bottom',
        type: 'band',
        label: {
          visible: true,
          style: {
            fill: '#64748b',
            fontSize: 12,
          },
        },
        grid: { visible: false },
        domainLine: { visible: false },
        tick: { visible: false },
      },
      {
        orient: 'left',
        type: 'linear',
        seriesIndex: [0],
        label: {
          visible: true,
          style: {
            fill: '#94a3b8',
            fontSize: 12,
          },
        },
        title: {
          visible: true,
          text: '收益金额（元）',
          style: {
            fill: '#475569',
            fontSize: 12,
            fontWeight: 600,
          },
        },
        grid: {
          visible: true,
          style: {
            stroke: '#e2e8f0',
            lineDash: [4, 4],
          },
        },
        domainLine: { visible: false },
      },
      {
        orient: 'right',
        type: 'linear',
        seriesIndex: [1, 2],
        label: {
          visible: true,
          style: {
            fill: '#94a3b8',
            fontSize: 12,
          },
        },
        title: {
          visible: true,
          text: '订单 / 用户',
          style: {
            fill: '#475569',
            fontSize: 12,
            fontWeight: 600,
          },
        },
        grid: { visible: false },
        domainLine: { visible: false },
      },
    ],
    series: [
      {
        type: 'bar',
        name: '收益金额',
        dataId: 'trendData',
        xField: 'dateLabel',
        yField: 'revenueYuan',
        tooltip: {
          mark: {
            title: {
              value: datum => datum?.dateLabel || '',
            },
            content: {
              key: '收益金额',
              value: datum => formatMoney(datum.revenueYuan),
            },
          },
        },
        barWidth: 28,
        barGapInGroup: 0.18,
        label: { visible: false },
        bar: {
          style: {
            fill: '#c2882a',
            cornerRadius: [8, 8, 0, 0],
          },
        },
      },
      {
        type: 'line',
        name: '支付订单',
        dataId: 'trendData',
        xField: 'dateLabel',
        yField: 'paidOrderCount',
        tooltip: {
          mark: {
            title: {
              value: datum => datum?.dateLabel || '',
            },
            content: {
              key: '支付订单',
              value: datum => formatCount(datum.paidOrderCount),
            },
          },
        },
        seriesMark: 'point',
        line: {
          style: {
            stroke: '#2563eb',
            lineWidth: 3,
          },
        },
        point: {
          style: {
            fill: '#2563eb',
            stroke: '#ffffff',
            lineWidth: 2,
            size: 8,
          },
        },
        label: { visible: false },
      },
      {
        type: 'line',
        name: '新增用户',
        dataId: 'trendData',
        xField: 'dateLabel',
        yField: 'newUserCount',
        tooltip: {
          mark: {
            title: {
              value: datum => datum?.dateLabel || '',
            },
            content: {
              key: '新增用户',
              value: datum => formatCount(datum.newUserCount),
            },
          },
        },
        seriesMark: 'point',
        line: {
          style: {
            stroke: '#0f766e',
            lineWidth: 3,
          },
        },
        point: {
          style: {
            fill: '#0f766e',
            stroke: '#ffffff',
            lineWidth: 2,
            size: 8,
          },
        },
        label: { visible: false },
      },
    ],
    legends: {
      visible: false,
    },
  }
}

async function renderChart() {
  await nextTick()
  if (!chartEl.value) return
  chart?.release()
  chart = null
  chartEl.value.innerHTML = ''
  chart = new VChart(buildSpec(chartRows.value), {
    dom: chartEl.value,
    autoFit: true,
  })
  chart.renderSync()
}

function resizeChart() {
  if (!chart || !chartEl.value) return
  const { clientWidth, clientHeight } = chartEl.value
  if (clientWidth && clientHeight) {
    chart.resize(clientWidth, clientHeight)
  }
}

onMounted(async () => {
  await renderChart()
  resizeObserver = new ResizeObserver(() => resizeChart())
  if (chartEl.value) resizeObserver.observe(chartEl.value)
})

watch(chartRows, () => {
  renderChart()
}, { deep: true })

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  chart?.release()
  chart = null
})
</script>

<template>
  <section class="revenue-trend">
    <div class="revenue-trend__toolbar">
      <div class="revenue-trend__legend">
        <span class="revenue-trend__legend-item">
          <i class="revenue-trend__dot revenue-trend__dot--revenue" />
          收益金额
        </span>
        <span class="revenue-trend__legend-item">
          <i class="revenue-trend__dot revenue-trend__dot--orders" />
          支付订单
        </span>
        <span class="revenue-trend__legend-item">
          <i class="revenue-trend__dot revenue-trend__dot--users" />
          新增用户
        </span>
      </div>
      <span class="revenue-trend__hint">左轴显示元，右轴显示订单与新增用户。</span>
    </div>
    <div ref="chartEl" class="revenue-trend__canvas" />
  </section>
</template>

<style scoped>
.revenue-trend {
  display: grid;
  gap: 18px;
}

.revenue-trend__toolbar {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
  flex-wrap: wrap;
}

.revenue-trend__legend {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.revenue-trend__legend-item {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 36px;
  padding: 0 14px;
  border: 1px solid #e2e8f0;
  border-radius: 999px;
  background: linear-gradient(180deg, #ffffff 0%, #f8fafc 100%);
  color: #334155;
  font-size: 13px;
  font-weight: 600;
}

.revenue-trend__dot {
  width: 10px;
  height: 10px;
  border-radius: 999px;
  display: inline-block;
}

.revenue-trend__dot--revenue {
  background: #c2882a;
}

.revenue-trend__dot--orders {
  background: #2563eb;
}

.revenue-trend__dot--users {
  background: #0f766e;
}

.revenue-trend__hint {
  color: #64748b;
  font-size: 13px;
}

.revenue-trend__canvas {
  min-height: 360px;
}
</style>
