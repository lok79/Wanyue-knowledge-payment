<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const activeTab = ref('pending')
const filters = reactive({ keyword: '', orderStatus: undefined })
const state = reactive({ mode: 'empty', text: '默认优先展示待处理退款订单。', loading: false })
const orderStatusMap = { 0: '待支付', 1: '已支付', 2: '已关闭', 3: '已退款' }
const payStatusMap = { 0: '未支付', 1: '支付中', 2: '成功', 3: '失败', 4: '已退款' }
const refundAuditStatusMap = { 0: '无申请', 1: '待审核', 2: '已通过', 3: '已驳回' }
const refundStatusMap = { 0: '未退款', 1: '退款中', 2: '退款成功', 3: '退款失败' }
const refundReasonMap = {
  TOO_DIFFICULT: '课程难度太大',
  NOT_AS_EXPECTED: '课程与预期不符',
  NO_TIME_TO_LEARN: '近期无时间学习',
  CONTENT_QUALITY: '内容质量不满意',
  OTHER: '其他原因',
}
const visibleOrders = computed(() => workspaceStore.orders)

function buildQuery() {
  return {
    keyword: filters.keyword?.trim?.() || '',
    orderStatus: filters.orderStatus ?? undefined,
    refundAuditStatus: activeTab.value === 'pending' ? 1 : undefined,
  }
}

function updateStateText(total) {
  const currentTotal = Number(total ?? visibleOrders.value.length)
  if (!visibleOrders.value.length) {
    state.mode = 'empty'
    state.text = activeTab.value === 'pending' ? '当前没有待处理退款订单。' : '没有匹配订单。'
    return
  }
  state.mode = 'normal'
  state.text = activeTab.value === 'pending'
    ? `当前共有 ${currentTotal} 条待处理退款订单。`
    : `共 ${currentTotal} 个订单。`
}

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = activeTab.value === 'pending' ? '正在查询待处理退款订单...' : '正在查询订单...'
  try {
    const result = await workspaceStore.loadOrders(buildQuery(), false)
    updateStateText(result.total)
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

onMounted(() => {
  if (!workspaceStore.orders.length) load()
  else {
    updateStateText()
  }
})

watch(activeTab, () => {
  load()
})

async function approveRefund(row) {
  try {
    await ElMessageBox.confirm(`确认通过订单 ${row.orderNo} 的退款申请，并立即发起原支付通道退款吗？`, '通过退款申请', {
      confirmButtonText: '确认通过',
      cancelButtonText: '取消',
      type: 'warning',
    })
    state.loading = true
    await workspaceStore.auditRefundApply(row.refundApplyId, 'PASS', '审核通过，立即退款')
    await load()
    ElMessage.success('退款申请已通过，已发起退款。')
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '退款审核失败')
    }
  } finally {
    state.loading = false
  }
}

async function reconcileRefund(row) {
  try {
    state.loading = true
    await workspaceStore.reconcileRefundApply(row.refundApplyId)
    await load()
    ElMessage.success('退款状态已同步。')
  } catch (error) {
    ElMessage.error(error.message || '退款状态同步失败')
  } finally {
    state.loading = false
  }
}

async function rejectRefund(row) {
  try {
    const result = await ElMessageBox.prompt('请输入驳回原因，用户可以根据驳回原因重新申请。', '驳回退款申请', {
      confirmButtonText: '确认驳回',
      cancelButtonText: '取消',
      inputPlaceholder: '例如：课程已正常开通，申请原因不足',
      inputValidator: (value) => (String(value || '').trim() ? true : '请填写驳回原因'),
    })
    state.loading = true
    await workspaceStore.auditRefundApply(row.refundApplyId, 'REJECT', result.value.trim())
    await load()
    ElMessage.success('退款申请已驳回。')
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '退款驳回失败')
    }
  } finally {
    state.loading = false
  }
}
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">订单管理</h1>
        <p class="wy-page__desc">默认优先展示待处理退款订单，方便管理员先处理审核，再按条件检索全部订单。</p>
      </div>
    </div>

    <el-card class="wy-card" shadow="never">
      <div class="audit-toolbar">
        <el-radio-group v-model="activeTab" class="audit-switch" size="large">
          <el-radio-button label="pending">待处理退款</el-radio-button>
          <el-radio-button label="all">全部订单</el-radio-button>
        </el-radio-group>
      </div>
    </el-card>

    <el-card class="wy-card" shadow="never">
      <div class="wy-form-inline" style="grid-template-columns:minmax(180px,1.6fr) 180px auto">
        <el-input v-model="filters.keyword" placeholder="订单号、手机号或昵称" clearable />
        <el-select v-model="filters.orderStatus" placeholder="订单状态" clearable>
          <el-option label="待支付" value="0" />
          <el-option label="已支付" value="1" />
          <el-option label="已关闭" value="2" />
          <el-option label="已退款" value="3" />
        </el-select>
        <el-button type="primary" :loading="state.loading" @click="load">查询订单</el-button>
      </div>
    </el-card>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <el-table :data="visibleOrders" border>
        <el-table-column label="订单" min-width="180">
          <template #default="{ row }">
            <div style="font-weight:700">{{ row.orderNo }}</div>
            <div style="color:#64748b">#{{ row.id }}</div>
          </template>
        </el-table-column>
        <el-table-column label="用户" min-width="180">
          <template #default="{ row }">
            <div style="font-weight:700">{{ row.nickname }}</div>
            <div style="color:#64748b">{{ row.mobile || '未绑定' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="courseTitles" label="课程" min-width="260" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }">{{ workspaceStore.money(row.payAmountCent) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="160">
          <template #default="{ row }">
            <div>{{ orderStatusMap[row.orderStatus] || row.orderStatus }}</div>
            <div style="color:#64748b">{{ payStatusMap[row.payStatus] || row.payStatus }}</div>
          </template>
        </el-table-column>
        <el-table-column label="退款申请" min-width="220">
          <template #default="{ row }">
            <div>{{ refundAuditStatusMap[row.refundAuditStatus] || '无申请' }}</div>
            <div style="color:#64748b">{{ refundStatusMap[row.refundStatus] || '未退款' }}</div>
            <div v-if="row.refundReasonCode" style="color:#64748b">{{ refundReasonMap[row.refundReasonCode] || row.refundReasonCode }}</div>
            <div v-if="row.refundAuditRemark" style="color:#64748b">{{ row.refundAuditRemark }}</div>
            <div v-if="row.refundFailReason" style="color:#dc2626">{{ row.refundFailReason }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" min-width="180" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <div style="display:flex; gap:8px; flex-wrap:wrap">
              <el-button
                v-if="row.refundApplyId && row.refundAuditStatus === 1"
                type="primary"
                size="small"
                :loading="state.loading"
                @click="approveRefund(row)"
              >
                通过退款
              </el-button>
              <el-button
                v-if="row.refundApplyId && row.refundAuditStatus === 1"
                type="danger"
                plain
                size="small"
                :loading="state.loading"
                @click="rejectRefund(row)"
              >
                驳回申请
              </el-button>
              <el-button
                v-if="row.refundApplyId && row.refundAuditStatus === 2 && row.refundStatus === 1"
                type="warning"
                plain
                size="small"
                :loading="state.loading"
                @click="reconcileRefund(row)"
              >
                同步退款
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.audit-toolbar {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  flex-wrap: wrap;
}

.audit-switch {
  flex-wrap: wrap;
}
</style>
