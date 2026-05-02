import { request } from './http'
import type { AlipayPrepayResponse, PayOrderStatusResponse, WechatPrepayResponse } from '@/types/api'

export function createWechatPrepay(orderNo: string) {
  return request<WechatPrepayResponse>('/api/pay/v1/prepay', {
    method: 'POST',
    data: { orderNo },
  })
}

export function createAlipayPrepay(orderNo: string) {
  return request<AlipayPrepayResponse>('/api/pay/v1/prepay/alipay', {
    method: 'POST',
    data: { orderNo, channel: 'ALIPAY' },
  })
}

export function getPayOrderStatus(orderNo: string) {
  return request<PayOrderStatusResponse>(`/api/pay/v1/order/${encodeURIComponent(orderNo)}/status`)
}

export function reconcileAlipayOrder(orderNo: string) {
  return request<PayOrderStatusResponse>(`/api/pay/v1/order/${encodeURIComponent(orderNo)}/reconcile/alipay`, {
    method: 'POST',
  })
}

export function reconcileWechatOrder(orderNo: string) {
  return request<PayOrderStatusResponse>(`/api/pay/v1/order/${encodeURIComponent(orderNo)}/reconcile/wechat`, {
    method: 'POST',
  })
}
