import { request } from './http'
import type {
  CartActionResponse,
  CartItem,
  CartListResponse,
  OrderDetail,
  OrderListResponse,
  RefundApplySummary,
} from '@/types/api'

export function addCartItem(courseId: number) {
  return request<CartItem>('/api/cart/v1/items', {
    method: 'POST',
    data: { courseId },
  })
}

export function getCartItems() {
  return request<CartListResponse>('/api/cart/v1/items')
}

export function updateCartItem(itemId: number, selected: boolean) {
  return request<CartItem>(`/api/cart/v1/items/${itemId}`, {
    method: 'PUT',
    data: { selected },
  })
}

export function deleteCartItem(itemId: number) {
  return request<CartActionResponse>(`/api/cart/v1/items/${itemId}`, {
    method: 'DELETE',
  })
}

export function deleteCartItems(itemIds: number[]) {
  return request<CartActionResponse>('/api/cart/v1/items', {
    method: 'DELETE',
    data: { itemIds },
  })
}

export function createOrder(payload: { source: 'cart'; itemIds: number[] } | { source: 'direct'; courseId: number }) {
  return request<OrderDetail>('/api/order/v1/create', {
    method: 'POST',
    data: payload,
  })
}

export function getOrderList() {
  return request<OrderListResponse>('/api/order/v1/list')
}

export function getOrderDetail(orderId: number) {
  return request<OrderDetail>(`/api/order/v1/${orderId}`)
}

export function closeOrder(orderId: number) {
  return request<OrderDetail>(`/api/order/v1/${orderId}/close`, {
    method: 'POST',
  })
}

export function applyRefund(orderId: number, reasonCode: RefundApplySummary['reasonCode']) {
  return request<RefundApplySummary>(`/api/order/v1/${orderId}/refund/apply`, {
    method: 'POST',
    data: { reasonCode },
  })
}
