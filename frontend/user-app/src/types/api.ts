export interface ApiEnvelope<T> {
  code: string
  message: string
  data: T
  requestId: string
  timestamp: number
}

export interface TokenResponse {
  accessToken: string
  refreshToken: string
  expireIn: number
}

export interface Profile {
  id: number
  mobile: string | null
  nickname: string
  avatar: string | null
  hasPassword: boolean
  gender: number
  province: string | null
  city: string | null
  district: string | null
  addressDetail: string | null
  birthDate: string | null
  profileTags: string[]
  customTags: string[]
  onboardingCompleted: boolean
  roleType: 'STUDENT' | 'TEACHER' | 'ADMIN'
  teacherAuthStatus: 0 | 1 | 2 | 3
}

export interface AiAvatarPolicy {
  enabled: boolean
  unlimited: boolean
  allowPaid: boolean
  dailyFreeQuota: number
  priceCredit: number
  todayUsed: number
  todayFreeUsed: number
  todayFreeRemaining: number
  todayPaidUsed: number
  todayCreditSpent: number
  creditBalance: number
}

export interface AiAvatarGeneratePayload {
  style?: string
  prompt?: string
  birthDate?: string
  gender?: 0 | 1 | 2
  profileTags?: string[]
}

export interface AiAvatarGenerateResponse extends AiAvatarPolicy {
  chargeType: 'FREE' | 'PAID'
  chargedCredit: number
  avatarUrl: string
}

export interface AiAvatarPromptPreview {
  style: string
  prompt: string
  genderHint: string
  ageHint: string
  ageStyleHint: string
  personalityHint: string
  visualStyleHint: string
  moodHint: string
  hobbyHint: string
}

export interface TeacherAuthStatus {
  status: 0 | 1 | 2 | 3
  remark: string | null
  roleType: 'STUDENT' | 'TEACHER' | 'ADMIN'
  realName: string | null
  intro: string | null
  certFiles: string[]
  submittedAt: string | null
  auditedAt: string | null
}

export interface TeacherAuthApplyPayload {
  realName: string
  intro: string
  certFiles: string[]
}

export interface TeacherAuthPendingItem {
  id: number
  userId: number
  mobile: string | null
  nickname: string
  realName: string
  intro: string
  certFiles: string[]
  createdAt: string
}

export interface TeacherAuthPendingPage {
  list: TeacherAuthPendingItem[]
  total: number
  page: number
  pageSize: number
}

export interface TeacherAuthAuditPayload {
  action: 'PASS' | 'REJECT'
  remark?: string
}

export interface TeacherAccessCheck {
  allowed: boolean
  status: 0 | 1 | 2 | 3
  roleType: 'STUDENT' | 'TEACHER' | 'ADMIN'
  message: string
}

export interface CourseCategory {
  id: number
  parentId: number
  name: string
  sort: number
}

export interface CourseCard {
  id: number
  teacherId: number
  title: string
  coverUrl: string
  courseType: string
  contentForm: string
  priceCent: number
  payType: 'FREE' | 'PAID'
  trialEnabled: boolean
  hot: boolean
  buyCount: number
  avgRating: number
  reviewCount: number
  lessonCount: number
  owned: boolean
  teacherName: string
  categoryName: string | null
  publishAt: string | null
}

export interface CourseHomeBanner {
  id: string
  imageUrl: string
  theme: 'gold' | 'rose' | 'blue'
  eyebrow: string | null
  title: string
  subtitle: string | null
  chip: string | null
  corner: string | null
  linkType: 'NONE' | 'COURSE_LIST' | 'LIVE_SQUARE' | 'NEWS_LIST' | 'CUSTOM_PATH'
  linkValue: string | null
  sort: number
  enabled: boolean
}

export interface CourseHomeResponse {
  categories: CourseCategory[]
  promoBanners: CourseHomeBanner[]
  hotCourses: CourseCard[]
  newestCourses: CourseCard[]
}

export interface CourseListResponse {
  list: CourseCard[]
  total: number
  page: number
  pageSize: number
}

export interface CourseDetail {
  id: number
  teacherId: number
  title: string
  coverUrl: string
  courseType: string
  contentForm: string
  priceCent: number
  payType: 'FREE' | 'PAID'
  trialEnabled: boolean
  hot: boolean
  buyCount: number
  avgRating: number
  reviewCount: number
  lessonCount: number
  previewLessonCount: number
  owned: boolean
  favorite: boolean
  following: boolean
  teacherName: string
  categoryName: string | null
  publishAt: string | null
}

export interface CourseLessonItem {
  id: number
  lessonType: 'VIDEO' | 'AUDIO' | 'TEXT' | 'LIVE' | 'EXTERNAL_VIDEO'
  title: string
  mediaUrl: string | null
  vodVideoId: string | null
  contentHtml: string | null
  externalPlatform: 'BILIBILI' | null
  externalRef: string | null
  externalUrl: string | null
  durationSec: number
  sort: number
  previewAvailable: boolean
  isTrial: boolean
}

export interface CourseLessonCatalogResponse {
  owned: boolean
  trialEnabled: boolean
  totalLessonCount: number
  previewLessonCount: number
  list: CourseLessonItem[]
}

export interface MyCourseItem {
  courseId: number
  title: string
  coverUrl: string
  courseType: string
  contentForm: string
  teacherName: string
  lessonCount: number
  learnedLessonCount: number
  overallProgressPercent: number
  overallProgressPercentDecimal?: number
  continueLessonId: number | null
  continueLessonTitle: string | null
  lastLearnAt: string | null
  purchased?: boolean
  certificateId?: number | null
}

export interface MyCourseListResponse {
  list: MyCourseItem[]
  total: number
}

export interface LearningPlanCourseItem {
  courseId: number
  teacherId: number
  title: string
  coverUrl: string
  teacherName: string
  contentForm: string
  owned: boolean
  lessonCount: number
  learnedLessonCount: number
  overallProgressPercent: number
  overallProgressPercentDecimal: number
  continueLessonId: number | null
  continueLessonTitle: string | null
  lastLearnAt: string | null
  queuedAt: string | null
  sourceLabel: string
}

export interface LearningPlanOverview {
  weeklyTargetMinutes: number
  weekLearnedMinutes: number
  todayLearnMinutes: number
  todaySuggestedMinutes: number
  weeklyProgressPercent: number
  remainingMinutes: number
  remainingDays: number
  reminderEnabled: boolean
  reminderTime: string
  queueCount: number
  todayPlan: LearningPlanCourseItem[]
  queue: LearningPlanCourseItem[]
  focusCourse: LearningPlanCourseItem | null
}

export interface LearningPlanSettingsPayload {
  weeklyTargetMinutes: number
  reminderEnabled: boolean
  reminderTime: string
}

export interface LearnLessonProgressItem {
  id: number
  lessonType: 'VIDEO' | 'AUDIO' | 'TEXT' | 'LIVE' | 'EXTERNAL_VIDEO'
  title: string
  durationSec: number
  sort: number
  progressSec: number
  progressPercent: number
  progressPercentDecimal?: number
  lastPositionSec: number
  watchedSeconds: number
  requiredCoveragePercent: number
  unlocked: boolean
  lastLearnAt: string | null
  completed: boolean
}

export interface LearnCourseLessonsResponse {
  courseId: number
  courseTitle: string
  coverUrl: string
  teacherName: string
  courseType: string
  contentForm: string
  totalLessonCount: number
  learnedLessonCount: number
  overallProgressPercent: number
  overallProgressPercentDecimal: number
  recentLessonId: number | null
  list: LearnLessonProgressItem[]
}

export interface LearnLessonDetail {
  courseId: number
  courseTitle: string
  coverUrl: string
  teacherName: string
  courseType: string
  lessonId: number
  lessonType: 'VIDEO' | 'AUDIO' | 'TEXT' | 'LIVE' | 'EXTERNAL_VIDEO'
  title: string
  mediaUrl: string | null
  vodVideoId: string | null
  contentHtml: string | null
  externalPlatform: 'BILIBILI' | null
  externalRef: string | null
  externalUrl: string | null
  durationSec: number
  sort: number
  progressSec: number
  progressPercent: number
  progressPercentDecimal: number
  lastPositionSec: number
  watchedSeconds: number
  requiredCoveragePercent: number
  unlocked: boolean
  completed: boolean
  watchedRanges: number[][]
  lastLearnAt: string | null
  subtitleSrtUrl: string | null
  subtitleVttUrl: string | null
  aiSummary: string | null
  previousLessonId: number | null
  nextLessonId: number | null
}

export interface LearnLessonPlayAuthResponse {
  lessonId: number
  vodVideoId: string
  playAuth: string
  playUrl?: string | null
  subtitleSrtUrl?: string | null
  subtitleVttUrl?: string | null
}

export interface LearnLessonAiAssetResponse {
  lessonId: number
  transcriptStatus: string
  transcriptProvider: string | null
  transcriptReady: boolean
  transcriptJsonUrl: string | null
  subtitleSrtUrl: string | null
  subtitleVttUrl: string | null
  aiSummary: string | null
  transcriptGeneratedAt: string | null
  summaryGeneratedAt: string | null
}

export interface LearnProgressReportPayload {
  courseId: number
  lessonId: number
  progressSec: number
  progressPercent: number
  lastPositionSec?: number
  durationSec?: number
  watchedRanges?: number[][]
}

export interface LearnProgressReportResponse {
  success: boolean
  lastLearnAt: string
  progressSec: number
  progressPercent: number
  progressPercentDecimal: number
  lastPositionSec: number
  watchedSeconds: number
  completed: boolean
  issuedCertificate?: CertificateItem | null
  certificateJustIssued?: boolean
}

export interface NoteItem {
  id: number
  userId: number
  nickname: string
  avatar: string | null
  courseId: number
  lessonId: number
  lessonTitle: string | null
  timestampSec: number
  content: string
  isPublic: boolean
  createdAt: string
  updatedAt: string
}

export interface NoteListResponse {
  list: NoteItem[]
  total: number
  page: number
  pageSize: number
}

export interface LessonProgressItem {
  lessonId: number
  progressSec: number
  progressPercent: number
  progressPercentDecimal: number
  lastPositionSec: number
  watchedSeconds: number
  requiredCoveragePercent: number
  unlocked: boolean
  completed: boolean
  lastLearnAt: string | null
}

export interface CourseProgressResponse {
  courseId: number
  totalLessonCount: number
  learnedLessonCount: number
  overallProgressPercent: number
  overallProgressPercentDecimal: number
  recentLessonId: number | null
  list: LessonProgressItem[]
}

export interface CertificateItem {
  id: number
  courseId: number
  courseTitle: string
  courseCoverUrl: string
  certificateNo: string
  completedAt: string
  userName: string
  teacherName: string | null
}

export interface CertificateListResponse {
  list: CertificateItem[]
}

export interface CartItem {
  id: number
  courseId: number
  courseTitle: string
  coverUrl: string | null
  teacherName: string | null
  priceCent: number
  courseStatus: number
  selected: boolean
  orderable: boolean
  createdAt: string
  updatedAt: string
}

export interface CartListResponse {
  list: CartItem[]
  total: number
  selectedCount: number
  selectedAmountCent: number
}

export interface CartActionResponse {
  success: boolean
}

export interface OrderItem {
  courseId: number
  courseTitle: string
  priceCent: number
}

export interface RefundApplySummary {
  id: number
  reasonCode: 'TOO_DIFFICULT' | 'NOT_AS_EXPECTED' | 'NO_TIME_TO_LEARN' | 'CONTENT_QUALITY' | 'OTHER'
  reasonLabel: string
  auditStatus: 1 | 2 | 3
  refundStatus: 0 | 1 | 2 | 3
  auditRemark: string | null
  failReason: string | null
  appliedAt: string
  auditedAt: string | null
  refundedAt: string | null
  updatedAt: string
}

export interface OrderSummary {
  id: number
  orderNo: string
  orderStatus: 0 | 1 | 2 | 3
  totalAmountCent: number
  payAmountCent: number
  payStatus: 0 | 1 | 2 | 3 | 4
  courseCount: number
  createdAt: string
  updatedAt: string
  expireAt: string
  remainingSeconds: number
  closable: boolean
  refundable: boolean
  refundApply: RefundApplySummary | null
  items: OrderItem[]
}

export interface OrderDetail extends OrderSummary {}

export interface OrderListResponse {
  list: OrderSummary[]
  total: number
}

export interface WechatPayParams {
  appId: string
  timeStamp: string
  nonceStr: string
  package: string
  signType: string
  paySign: string
  payNo: string
  amountCent: string
  notifyUrl: string
}

export interface WechatPrepayResponse {
  channel: 'WECHAT'
  payNo: string
  amountCent: number
  payParams: WechatPayParams
}

export interface AlipayPrepayResponse {
  channel: 'ALIPAY'
  payNo: string
  amountCent: number
  payUrl: string
  payForm: string
}

export interface PayOrderStatusResponse {
  orderNo: string
  orderStatus: 0 | 1 | 2 | 3
  payStatus: 0 | 1 | 2 | 3 | 4
  statusMessage: string | null
  channel: 1 | 2 | null
  payAmountCent: number
  payNo: string | null
  thirdTradeNo: string | null
  accessGranted: boolean
  items: OrderItem[]
}

export interface OssPolicyRequest {
  scene: string
  fileName: string
  contentType?: string
}

export interface OssPolicyResponse {
  host: string
  bucket: string
  objectKey: string
  accessKeyId: string
  policy: string
  signature: string
  successActionStatus: string
  expireAt: number
  maxFileSizeBytes: number
  publicUrl: string
}

export interface SmsSendResponse {
  sent: boolean
  expireSeconds: number
  cooldownSeconds: number
  devCode?: string | null
}

export interface AuthorizeUrlResponse {
  authorizeUrl: string
}

export interface ToggleResponse {
  active: boolean
}

export interface FavoriteItem {
  id: number
  courseId: number
  title: string
  coverUrl: string | null
  teacherId: number
  teacherName: string
  priceCent: number
  createdAt: string
}

export interface FavoriteListResponse {
  list: FavoriteItem[]
  total: number
  page: number
  pageSize: number
}

export interface MessageItem {
  id: number
  bizType: string
  bizId: number | null
  title: string
  content: string
  read: boolean
  createdAt: string
}

export interface MessageListResponse {
  list: MessageItem[]
  total: number
  unreadCount: number
  page: number
  pageSize: number
}

export interface NewsItem {
  id: number
  title: string
  summary: string | null
  coverUrl: string | null
  publishAt: string | null
}

export interface NewsListResponse {
  list: NewsItem[]
  total: number
  page: number
  pageSize: number
}

export interface NewsDetailResponse extends NewsItem {
  contentHtml: string
}

export interface FeedbackCreatePayload {
  content: string
  imageUrls: string[]
}

export interface FeedbackCreateResponse {
  id: number
  status: number
  createdAt: string
}

export interface ReportCreatePayload {
  reportType: 'COURSE' | 'TEACHER'
  targetTeacherId: number
  targetCourseId: number
  reasonCode: string
  reasonText: string
  content: string
  evidenceUrls: string[]
}

export interface ReportItem {
  id: number
  reporterUserId: number
  reporterNicknameSnapshot: string
  reportType: 'COURSE' | 'TEACHER'
  targetTeacherId: number
  targetCourseId: number | null
  targetTeacherNameSnapshot: string | null
  targetCourseTitleSnapshot: string | null
  reasonCode: string
  reasonText: string
  content: string
  evidenceUrls: string[]
  status: 0 | 1 | 2 | 3
  adminRemark: string | null
  handledBy: number | null
  handledAt: string | null
  appealStatus: 0 | 1
  appealContent: string | null
  appealEvidenceUrls: string[]
  appealSubmittedAt: string | null
  createdAt: string
}

export interface ReportCreateResponse {
  id: number
  status: 0 | 1 | 2 | 3
  createdAt: string
}

export interface ReportListResponse {
  list: ReportItem[]
  total: number
  page: number
  pageSize: number
}

export interface LiveRoom {
  id: number
  courseId: number | null
  teacherId: number
  title: string
  coverUrl: string | null
  summary: string | null
  accessType: 'PUBLIC' | 'TEACHER_MEMBER'
  squareVisible: boolean
  courseTitle: string | null
  teacherName: string | null
  teacherAvatar: string | null
  startTime: string
  endTime: string | null
  actualStartTime: string | null
  actualEndTime: string | null
  liveStatus: 0 | 1 | 2
  pushUrl: string | null
  playUrl: string | null
  replayUrl: string | null
  reservationCount: number
  viewerMember: boolean
  viewerFollowing: boolean
  reserved: boolean
  canReserve: boolean
  canEnter: boolean
  createdAt: string
  updatedAt: string
}

export interface LiveSquareItem {
  id: number
  teacherId: number
  title: string
  coverUrl: string | null
  summary: string | null
  accessType: 'PUBLIC' | 'TEACHER_MEMBER'
  teacherName: string | null
  teacherAvatar: string | null
  startTime: string
  endTime: string | null
  liveStatus: 0 | 1 | 2
  reservationCount: number
  viewerMember: boolean
  reserved: boolean
  canReserve: boolean
  canEnter: boolean
}

export interface LiveSquarePageResponse {
  list: LiveSquareItem[]
  total: number
  page: number
  pageSize: number
}

export interface LiveMockChatItem {
  id: number
  roomId: number
  nickname: string
  content: string
  sort: number
}

export interface LiveMockReplay {
  id: number
  roomId: number
  replayTitle: string
  coverUrl: string | null
  jumpUrl: string | null
}

export interface LiveReservationResponse {
  roomId: number
  reserved: boolean
  reservationCount: number
}

export interface LiveChatMessage {
  id: number
  roomId: number
  senderUserId: number
  senderNickname: string
  senderAvatar: string | null
  content: string
  messageType: 'TEXT'
  createdAt: string
}

export interface LiveChatMessagePageResponse {
  list: LiveChatMessage[]
  nextBeforeId: number
  hasMore: boolean
}

export interface LiveChatNotice {
  roomId: number
  content: string | null
  updatedAt: string | null
}

export interface LiveChatSendPayload {
  content: string
}

export interface TeacherCardSummary {
  teacherId: number
  displayName: string
  avatarUrl: string | null
  intro: string
  tags: string[]
  following: boolean
  followerCount: number
  courseCount: number
  studentCount: number
  livingLiveCount: number
  upcomingLiveCount: number
  headline: string
}

export interface TeacherLiveCalendarItem {
  roomId: number
  courseId: number | null
  teacherId: number
  title: string
  coverUrl: string | null
  summary: string | null
  accessType: 'PUBLIC' | 'TEACHER_MEMBER'
  courseTitle: string | null
  startTime: string
  endTime: string | null
  liveStatus: 0 | 1 | 2
  reservationCount: number
  reserved: boolean
  canReserve: boolean
  canEnter: boolean
}

export interface TeacherDynamicItem {
  id: string
  dynamicType: 'COURSE' | 'LIVE'
  teacherId: number
  teacherName: string
  teacherAvatarUrl: string | null
  title: string
  summary: string
  chip: string
  courseId: number | null
  roomId: number | null
  coverUrl: string | null
  happenedAt: string
}

export interface TeacherShowcaseResponse {
  teacher: TeacherCardSummary
  courses: CourseCard[]
  liveCalendar: TeacherLiveCalendarItem[]
  dynamics: TeacherDynamicItem[]
}

export interface TeacherDiscoveryResponse {
  recommendedTeachers: TeacherCardSummary[]
  followingFeed: TeacherDynamicItem[]
}

export interface ReviewItem {
  id: number
  userId: number
  nickname: string
  avatar: string
  rating: number
  tags: string
  content: string
  createdAt: string
}

export interface ReviewListResponse {
  list: ReviewItem[]
  total: number
  page: number
  pageSize: number
  avgRating: number
  reviewCount: number
  ratingDistribution: Record<number, number>
}

export interface MyReviewStatus {
  reviewed: boolean
  review: ReviewItem | null
}

export interface ReviewCreateRequest {
  courseId: number
  rating: number
  tags?: string
  content?: string
}

export interface CheckinStatus {
  checkedInToday: boolean
  streakDays: number
  totalDays: number
  lastCheckinDate: string | null
}

export interface CheckinResult {
  alreadyCheckedIn: boolean
  streakDays: number
  totalDays: number
  todayLearnSeconds: number
}

export interface CalendarDay {
  date: string
  learnSeconds: number
  isToday: boolean
}

export interface CalendarResponse {
  days: CalendarDay[]
  streakDays: number
  totalDays: number
}
