export function getStatusBarHeight(extra = 0) {
  try {
    const systemInfo = typeof uni.getWindowInfo === 'function'
      ? uni.getWindowInfo()
      : uni.getSystemInfoSync()

    return Number(systemInfo.statusBarHeight || 0) + extra
  } catch {
    return extra
  }
}
