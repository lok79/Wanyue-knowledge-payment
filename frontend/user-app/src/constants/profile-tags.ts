export const BUILTIN_PROFILE_TAGS = [
  '在校生',
  '考研党',
  '职场新人',
  '转行中',
  '自由职业',
  '宝妈',
  '创业者',
  '教师',
  '公务员备考',
  '兴趣学习者',
  '提升成绩',
  '考证上岸',
  '求职面试',
  '升职加薪',
  '副业变现',
  '兴趣提升',
  '个人成长',
  '学霸',
  '学渣',
  '自律',
  '拖延症',
  '行动派',
  '慢热型',
  '卷王',
  '夜猫子',
  '直播课',
  '录播课',
  '图文专栏',
  '训练营',
  '题库练习',
  '1对1答疑',
] as const

export const PROFILE_TAG_MAX_SELECTED = 20
export const PROFILE_TAG_MAX_CUSTOM = 30
export const PROFILE_TAG_MAX_LENGTH = 12

export const ONBOARDING_IDENTITY_TAGS = [
  '在校生',
  '考研党',
  '职场新人',
  '转行中',
  '自由职业',
  '宝妈',
  '创业者',
  '教师',
  '公务员备考',
  '兴趣学习者',
] as const

export const ONBOARDING_GOAL_TAGS = [
  '提升成绩',
  '考证上岸',
  '求职面试',
  '升职加薪',
  '副业变现',
  '兴趣提升',
  '个人成长',
] as const

export const ONBOARDING_STYLE_TAGS = [
  '学霸',
  '学渣',
  '自律',
  '拖延症',
  '行动派',
  '慢热型',
  '卷王',
  '夜猫子',
] as const

export const ONBOARDING_CONTENT_TAGS = [
  '直播课',
  '录播课',
  '图文专栏',
  '训练营',
  '题库练习',
  '1对1答疑',
] as const

export function normalizeProfileTag(value: string | null | undefined) {
  if (typeof value !== 'string') {
    return ''
  }
  return value.trim()
}

export function normalizeProfileTagList(tags: string[] | null | undefined, limit = PROFILE_TAG_MAX_SELECTED) {
  if (!tags?.length) {
    return []
  }
  const normalized: string[] = []
  const seen = new Set<string>()
  for (const tag of tags) {
    const item = normalizeProfileTag(tag)
    if (!item || seen.has(item)) {
      continue
    }
    seen.add(item)
    normalized.push(item)
    if (normalized.length >= limit) {
      break
    }
  }
  return normalized
}

export function buildAvailableProfileTags(customTags: string[] | null | undefined) {
  return normalizeProfileTagList(
    [...BUILTIN_PROFILE_TAGS, ...normalizeProfileTagList(customTags, PROFILE_TAG_MAX_CUSTOM)],
    BUILTIN_PROFILE_TAGS.length + PROFILE_TAG_MAX_CUSTOM,
  )
}

export function formatProfileTagSummary(tags: string[] | null | undefined, emptyLabel = '未设置') {
  const normalized = normalizeProfileTagList(tags, PROFILE_TAG_MAX_SELECTED)
  if (!normalized.length) {
    return emptyLabel
  }
  if (normalized.length === 1) {
    return normalized[0]
  }
  if (normalized.length === 2) {
    return `${normalized[0]} · ${normalized[1]}`
  }
  return `${normalized[0]} +${normalized.length - 1}`
}
