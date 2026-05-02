import type { RefundApplySummary } from '@/types/api'

export function formatPriceCent(priceCent: number) {
  return priceCent > 0 ? `¥ ${(priceCent / 100).toFixed(2)}` : '免费'
}

export function formatCoursePrice(priceCent: number, payType: 'FREE' | 'PAID', owned = false) {
  if (owned && payType === 'PAID' && priceCent > 0) {
    return '已购买'
  }
  return formatPriceCent(priceCent)
}

export function getOrderStatusLabel(status: number) {
  switch (status) {
    case 0:
      return '待支付'
    case 1:
      return '已支付'
    case 2:
      return '已关闭'
    case 3:
      return '已退款'
    default:
      return '未知状态'
  }
}

export function getRefundStatusLabel(refundApply: RefundApplySummary | null | undefined) {
  if (!refundApply) {
    return ''
  }
  if (refundApply.auditStatus === 1) {
    return '退款待审核'
  }
  if (refundApply.auditStatus === 3) {
    return '退款已驳回'
  }
  if (refundApply.refundStatus === 1) {
    return '退款处理中'
  }
  if (refundApply.refundStatus === 2) {
    return '已退款'
  }
  if (refundApply.refundStatus === 3) {
    return '退款失败'
  }
  return '退款处理中'
}

export function getOrderDisplayStatusLabel(orderStatus: number, refundApply?: RefundApplySummary | null) {
  return refundApply ? getRefundStatusLabel(refundApply) : getOrderStatusLabel(orderStatus)
}

export function getOrderDisplayStatusTone(orderStatus: number, refundApply?: RefundApplySummary | null) {
  if (refundApply) {
    if (refundApply.auditStatus === 1) {
      return 'refund-pending'
    }
    if (refundApply.auditStatus === 3) {
      return 'refund-rejected'
    }
    if (refundApply.refundStatus === 3) {
      return 'refund-failed'
    }
    if (refundApply.refundStatus === 1) {
      return 'refund-processing'
    }
    if (refundApply.refundStatus === 2) {
      return 'refunded'
    }
    return 'refund-processing'
  }
  if (orderStatus === 0) {
    return 'pending'
  }
  if (orderStatus === 2) {
    return 'closed'
  }
  if (orderStatus === 3) {
    return 'refunded'
  }
  return 'paid'
}

export function formatRemainingSeconds(seconds: number) {
  if (!seconds || seconds <= 0) {
    return '即将关闭'
  }
  const hour = Math.floor(seconds / 3600)
  const minute = Math.floor((seconds % 3600) / 60)
  const second = seconds % 60
  if (hour > 0) {
    return `${hour}小时${minute}分${second}秒`
  }
  return `${minute}分${String(second).padStart(2, '0')}秒`
}

export function formatDateTime(value: string) {
  if (!value) {
    return '--'
  }
  return value.replace('T', ' ').slice(0, 19)
}
