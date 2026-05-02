export function isMobile(value: string) {
  return /^1\d{10}$/.test(value)
}

export function requireMobile(value: string) {
  if (!isMobile(value)) {
    return '请输入 11 位手机号'
  }
  return ''
}

export function requirePassword(value: string) {
  if (value.length < 6 || value.length > 64) {
    return '密码长度需为 6-64 位'
  }
  return ''
}

export function requireCode(value: string) {
  if (!/^\d{4,6}$/.test(value)) {
    return '请输入短信验证码'
  }
  return ''
}

export function requireRealName(value: string) {
  const trimmed = value.trim()
  if (!trimmed) {
    return '请输入真实姓名'
  }
  if (trimmed.length > 64) {
    return '真实姓名不能超过 64 个字符'
  }
  return ''
}

export function requireTeacherIntro(value: string) {
  const trimmed = value.trim()
  if (!trimmed) {
    return '请输入讲师简介'
  }
  if (trimmed.length > 1000) {
    return '讲师简介不能超过 1000 个字符'
  }
  return ''
}
