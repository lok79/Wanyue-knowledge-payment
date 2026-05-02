<template>
  <view class="study-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在打开学习页" description="课时目录、进度和学习内容正在同步。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="学习页加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadStudyPage">重新加载</button>
          <button class="secondary-btn" @tap="goMyCourses">返回我的课程</button>
        </template>
      </StatePanel>

      <StatePanel
        v-else-if="!catalog || !catalog.list.length"
        tone="empty"
        title="当前课程还没有可学习课时"
        description="教师端尚未配置已启用课时，稍后再回来查看。"
      >
        <template #actions>
          <button class="primary-btn" @tap="goCourseDetail">查看课程详情</button>
          <button class="secondary-btn" @tap="goMyCourses">返回我的课程</button>
        </template>
      </StatePanel>

      <view v-else class="fade-up">
        <view class="study-hero">
          <view class="study-hero-main">
            <view class="study-hero-title">{{ catalog.courseTitle }}</view>
            <view class="study-hero-meta">{{ catalog.teacherName }} · {{ catalog.totalLessonCount }} 节课时 · 已学 {{ catalog.learnedLessonCount }} 节</view>
          </view>
          <view class="study-hero-side">
            <view class="hero-progress-label">总进度</view>
            <view class="hero-progress-value">{{ overallProgressText }}</view>
          </view>
        </view>

        <!-- <view class="study-progress-card"> -->
          <!-- <view class="study-progress-head">
            <text>学习闭环已开启</text>
            <text>{{ reportStatusText }}</text>
          </view> -->
          <!-- <view class="study-progress-track">
            <view class="study-progress-fill" :style="{ width: `${overallProgressBarPercent}%` }" />
          </view> -->
          <!-- <view class="study-progress-note">总进度按已完成课时数计算，自动每 5 秒上报一次，切换课时和离开页面时也会补报。</view> -->
        <!-- </view> -->

        <!-- <view class="current-lesson-card">
          <view class="lesson-status-row">
            <text class="lesson-status-pill">{{ activeLesson ? lessonKindLabel(activeLesson.lessonType, activeLesson.courseType) : '未选择' }}</text>
            <text class="lesson-status-time">{{ currentLessonDurationText }}</text>
          </view>
          <view class="current-lesson-title">{{ activeLesson?.title || '选择课时开始学习' }}</view>
          <view class="current-lesson-meta">
            <text>有效覆盖 {{ activeCoverageText }}</text>
          </view> -->
          <!-- <view class="lesson-nav-row">
            <button class="secondary-btn nav-btn" :disabled="!activeLesson?.previousLessonId" @tap="goAdjacentLesson(activeLesson?.previousLessonId)">
              上一节
            </button>
            <button class="primary-btn nav-btn" :disabled="!activeLesson?.nextLessonId || !canGoNextLesson" @tap="goAdjacentLesson(activeLesson?.nextLessonId)">
              下一节
            </button>
          </view> -->
        <!-- </view> -->

        <view class="lesson-list-card">
          <view class="section-head">
            <view>
              <view class="section-title">课程目录</view>
              <!-- <view class="section-desc">点击课时可切换内容，最近位置会自动恢复。</view> -->
            </view>
            <button class="ghost-btn compact-link-btn" @tap="goCourseDetail">课程详情</button>
          </view>

          <scroll-view scroll-x class="lesson-scroll">
            <view class="lesson-chip-row">
              <view
                v-for="item in catalog.list"
                :key="item.id"
                class="lesson-chip"
                :class="{ 'lesson-chip--active': item.id === activeLessonId, 'lesson-chip--locked': !item.unlocked }"
                @tap="changeLesson(item.id)"
              >
                <view class="lesson-chip-main">
                  <view class="lesson-chip-title">{{ item.title }}</view>
                  <view class="lesson-chip-meta">覆盖 {{ formatPercentDecimal(item.progressPercentDecimal ?? item.progressPercent) }} · {{ item.unlocked ? (item.completed ? '已完成' : '学习中') : '未解锁' }}</view>
                </view>
              </view>
            </view>
          </scroll-view>
        </view>

        <view class="content-card">
          <view class="section-head">
            <view>
              <view class="section-title">课时内容</view>
              <view class="section-desc">{{ lessonProgressHint }}</view>
            </view>
            <button class="secondary-btn compact-ghost-btn" :disabled="reporting" @tap="flushProgress(true)">
              {{ reporting ? '上报中' : '立即上报' }}
            </button>
          </view>

          <StatePanel
            v-if="lessonLoading"
            tone="loading"
            title="正在切换课时"
            description="正在恢复上次学习位置并加载课时内容。"
          />

          <view v-else-if="activeLesson" class="lesson-content">
            <view v-if="isLiveLesson" class="live-placeholder">
              <StatePanel
                v-if="liveRoomLoading"
                tone="loading"
                title="正在同步直播信息"
                description="课时已切到直播课，正在解析对应直播间。"
              />

              <StatePanel
                v-else-if="liveRoomErrorMsg"
                tone="error"
                title="直播信息加载失败"
                :description="liveRoomErrorMsg"
              >
                <template #actions>
                  <button class="primary-btn" @tap="reloadLiveRoomEntry">重新加载</button>
                  <button class="secondary-btn" @tap="goCourseDetail">查看课程详情</button>
                </template>
              </StatePanel>

              <StatePanel
                v-else-if="!liveRoomEntry"
                tone="empty"
                title="当前课时未绑定直播间"
                description="该直播课还没有关联到课程直播场次，请联系讲师配置或先查看课程详情。"
              >
                <template #actions>
                  <button class="primary-btn" @tap="goCourseDetail">课程详情</button>
                  <button class="secondary-btn" @tap="goMyCourses">返回我的课程</button>
                </template>
              </StatePanel>

              <view v-else class="live-linked-card">
                <view class="live-badge">{{ liveRoomStatusText }}</view>
                <view class="live-title">{{ liveRoomEntry.title }}</view>
                <view class="live-desc">{{ liveLessonStateDesc }}</view>
                <view class="live-status-grid">
                  <view class="live-status-item">
                    <text>直播权限</text>
                    <text>{{ liveRoomAccessText }}</text>
                  </view>
                  <view class="live-status-item">
                    <text>场次时间</text>
                    <text>{{ liveRoomTimeText }}</text>
                  </view>
                  <view class="live-status-item">
                    <text>预约人数</text>
                    <text>{{ liveRoomEntry.reservationCount }}</text>
                  </view>
                  <view class="live-status-item">
                    <text>回放状态</text>
                    <text>{{ liveReplayStatusText }}</text>
                  </view>
                </view>
                <view class="live-action-row">
                  <button class="secondary-btn live-action-btn live-action-btn--secondary" @tap="goCourseDetail">课程详情</button>
                  <button class="primary-btn live-action-btn" @tap="openLiveRoomEntry">{{ liveLessonActionText }}</button>
                </view>
              </view>
            </view>

            <!-- #ifdef H5 -->
            <view v-else-if="isH5VideoLesson" class="h5-video-shell">
              <iframe
                v-if="isAliyunVodLesson"
                ref="aliyunPlayerFrameRef"
                :key="aliyunPlayerFrameUrl"
                :src="aliyunPlayerFrameUrl"
                class="media-player aliplayer-frame"
                allow="autoplay; fullscreen"
                allowfullscreen
              ></iframe>
              <video
                v-else
                :id="nativeMediaPlayerId"
                ref="h5VideoRef"
                :key="`h5-video-${activeLesson.lessonId}`"
                class="media-player"
                :controls="h5VideoReady"
                playsinline
                webkit-playsinline
                x5-playsinline
                preload="metadata"
                @timeupdate="handleMediaTimeUpdate"
                @loadedmetadata="handleH5VideoLoadedMetadata"
                @ended="handleMediaEnded"
                @error="handleH5VideoError"
              />

              <view class="playback-rate-row">
                <text class="playback-rate-label">倍速</text>
                <view class="playback-rate-list">
                  <button
                    v-for="rate in playbackRates"
                    :key="rate"
                    class="playback-rate-btn"
                    :class="{ 'playback-rate-btn--active': rate === currentPlaybackRate }"
                    :disabled="!h5VideoReady"
                    @tap="setPlaybackRate(rate)"
                  >
                    {{ formatPlaybackRate(rate) }}
                  </button>
                </view>
              </view>

              <view v-if="!h5VideoReady && !h5VideoError" class="player-status">
                {{ isAliyunVodLesson ? '正在初始化阿里云官方播放器...' : '正在加载视频源...' }}
              </view>
              <view v-if="h5VideoError" class="player-status player-status--error">{{ h5VideoError }}</view>
              <view v-else-if="isAliyunVodLesson" class="player-status">当前课时使用独立 H5 播放页承载阿里云官方播放器，已绕开 uni-app H5 容器限制。</view>
              <view v-else-if="isM3u8VideoLesson" class="player-status">当前为 HLS 播放，进度条、全屏和倍速均可用。</view>
              <view v-if="isAliyunVodLesson" class="player-debug-mark">{{ ALIPLAYER_DEBUG_MARK }}</view>
              <view v-if="isAliyunVodLesson && subtitleDebugText" class="player-debug-subtitle">{{ subtitleDebugText }}</view>
            </view>
            <!-- #endif -->

            <video
              v-else-if="activeLesson.lessonType === 'VIDEO' && activeLesson.mediaUrl"
              :id="nativeMediaPlayerId"
              :key="`video-${activeLesson.lessonId}`"
              class="media-player"
              :src="activeLesson.mediaUrl"
              :initial-time="activeLesson.progressSec"
              controls
              show-center-play-btn
              object-fit="contain"
              @timeupdate="handleMediaTimeUpdate"
              @ended="handleMediaEnded"
            />

            <video
              v-else-if="activeLesson.lessonType === 'AUDIO' && activeLesson.mediaUrl"
              :id="nativeMediaPlayerId"
              :key="`audio-${activeLesson.lessonId}`"
              class="media-player media-player--audio"
              :src="activeLesson.mediaUrl"
              :initial-time="activeLesson.progressSec"
              controls
              @timeupdate="handleMediaTimeUpdate"
              @ended="handleMediaEnded"
            />

            <view v-else-if="activeLesson.lessonType === 'VIDEO' && activeLesson.vodVideoId" class="empty-content">
              <view class="empty-content-title">当前视频课时采用 H5-only 的阿里云 VOD 播放策略</view>
              <view class="empty-content-desc">请切换到 H5 页面继续学习；这不是临时缺口，而是当前产品的明确播放策略。</view>
            </view>

            <scroll-view
              v-else-if="activeLesson.lessonType === 'TEXT' && activeLesson.contentHtml"
              scroll-y
              class="lesson-rich-scroll"
              @scroll="handleTextScroll"
            >
              <rich-text class="lesson-rich-text" :nodes="activeLesson.contentHtml" />
            </scroll-view>

            <view v-else-if="isExternalVideoLesson" class="external-video-card">
              <view class="external-video-head">
                <view class="external-video-badge">{{ activeLesson.externalPlatform === 'BILIBILI' ? 'B 站嵌入播放' : '外链视频' }}</view>
                <view class="external-video-note">自动按停留时长估算到 95%，看完后请手动标记完成。</view>
              </view>

              <!-- #ifdef H5 -->
              <iframe
                v-if="embeddedExternalUrl"
                :src="embeddedExternalUrl"
                class="external-video-frame"
                allow="autoplay; fullscreen"
                allowfullscreen
              ></iframe>
              <view v-else class="external-video-fallback">
                <view class="empty-content-title">当前外链地址不可用</view>
                <view class="empty-content-desc">请检查课时配置中的嵌入链接，建议使用 `player.bilibili.com` 播放地址。</view>
              </view>
              <!-- #endif -->

              <view class="external-video-toolbar">
                <button class="secondary-btn external-video-btn" :disabled="!externalVideoSourceUrl" @tap="openExternalSource">
                  打开原视频
                </button>
                <button
                  class="primary-btn external-video-btn"
                :disabled="reporting || activeLesson.completed"
                @tap="markExternalLessonCompleted"
              >
                  {{ activeLesson.completed ? '已完成' : '标记已学完' }}
                </button>
              </view>
            </view>

            <view v-else class="empty-content">
              <view class="empty-content-title">当前课时暂未配置内容</view>
              <view class="empty-content-desc">请返回课程详情确认课时资源，或稍后再试。</view>
            </view>

            <view class="lesson-foot">
              <view class="lesson-foot-progress">
                <view class="lesson-foot-progress-head">
                  <text class="lesson-foot-label">进度条</text>
                  <text class="lesson-foot-value">{{ activeCoverageText }}</text>
                </view>
                <view class="lesson-foot-progress-track">
                  <view class="lesson-foot-progress-fill" :style="{ width: `${activeCoverageBarPercent}%` }" />
                </view>
              </view>
              <!-- <view class="lesson-foot-item">
                <text class="lesson-foot-label">解锁要求</text>
                <text class="lesson-foot-value">{{ activeLesson.requiredCoveragePercent }}%</text>
              </view> -->
            </view>
          </view>
        </view>

        <view class="summary-card">
          <view class="section-head section-head--summary">
            <view>
              <view class="section-title">AI 课时总结</view>
              <view class="section-desc">点击后再展开，按当前课时生成重点提炼。</view>
            </view>
            <button class="ghost-btn compact-link-btn" :disabled="!activeLesson" @tap="toggleLessonSummary">
              {{ lessonSummaryExpanded ? '收起总结' : '生成总结' }}
            </button>
          </view>

          <view v-if="lessonSummaryExpanded" class="summary-panel fade-up">
            <view v-if="lessonSummaryLoading" class="summary-loading">
              <view class="summary-loading-head">
                <view class="summary-loading-spinner"></view>
                <text>AI 正在整理本课时要点...</text>
              </view>
              <view class="summary-skeleton-line summary-skeleton-line--lg"></view>
              <view class="summary-skeleton-line"></view>
              <view class="summary-skeleton-line"></view>
              <view class="summary-skeleton-line summary-skeleton-line--sm"></view>
            </view>

            <StatePanel
              v-else-if="lessonSummaryErrorMsg"
              tone="error"
              title="课时总结加载失败"
              :description="lessonSummaryErrorMsg"
            >
              <template #actions>
                <button class="primary-btn" @tap="retryLessonSummary">重新生成</button>
              </template>
            </StatePanel>

            <view v-else-if="lessonSummaryText" class="summary-content">
              <view class="summary-content-meta">
                <text>{{ lessonSummaryGeneratedAt ? `更新于 ${formatDateTimeLabel(lessonSummaryGeneratedAt)}` : '已生成课时总结' }}</text>
              </view>
              <rich-text class="summary-content-text summary-markdown" :nodes="lessonSummaryHtml" />
            </view>

            <StatePanel
              v-else
              tone="empty"
              title="当前课时暂未生成总结"
              description="请先完成字幕或稍后重试。"
            />
          </view>
        </view>

        <view class="notes-card">
          <view class="section-head section-head--notes">
            <view>
              <view class="section-title">学习互动</view>
              <view class="section-desc">边学边记，重点和灵感都能挂到对应时间点。</view>
            </view>
            <view class="notes-head-actions">
              <button class="ghost-btn compact-link-btn" :disabled="!courseId" @tap="openCourseNotesPage">课程笔记</button>
              <button class="primary-btn compact-link-btn" :disabled="!activeLesson" @tap="openNoteEditor()">
                记笔记
              </button>
            </view>
          </view>

          <view class="tab-row">
            <button class="tab-btn" :class="{ 'tab-btn--active': activeTab === 'notes' }" @tap="activeTab = 'notes'">笔记</button>
            <!-- <button class="tab-btn" :class="{ 'tab-btn--active': activeTab === 'catalog' }" @tap="activeTab = 'catalog'">目录</button> -->
            <button class="tab-btn" :class="{ 'tab-btn--active': activeTab === 'comments' }" @tap="activeTab = 'comments'">评论</button>
          </view>

          <view v-if="activeTab === 'notes'" class="notes-panel">
            <StatePanel
              v-if="notesLoading"
              tone="loading"
              title="正在同步笔记"
              description="我的笔记和公开笔记正在整理。"
            />
            <StatePanel
              v-else-if="notesErrorMsg"
              tone="error"
              title="笔记加载失败"
              :description="notesErrorMsg"
            >
              <template #actions>
                <button class="primary-btn" @tap="loadNotes()">重新加载</button>
              </template>
            </StatePanel>
            <view v-else class="notes-panel-body">
              <view class="notes-group">
                <view class="notes-group-head">
                  <view class="notes-group-title">我的笔记</view>
                  <view class="notes-group-count">{{ myNotes.length }} 条</view>
                </view>
                <view v-if="myNotes.length" class="note-list">
                  <view class="note-item note-item--mine note-item--mine-group">
                    <view class="note-item-head">
                      <view class="note-author">
                        <image class="note-avatar" :src="resolveAvatar(myNotesOwner?.avatar)" mode="aspectFill" />
                        <view class="note-author-meta">
                          <view class="note-author-name">{{ myNotesOwner?.nickname || '我' }}</view>
                          <view class="note-author-sub">
                            <text>共 {{ myNotes.length }} 条笔记</text>
                          </view>
                        </view>
                      </view>
                    </view>
                    <view class="mine-note-list">
                      <view v-for="note in myNotes" :key="note.id" class="mine-note-entry">
                        <view class="mine-note-entry-head">
                          <text class="mine-note-time">{{ formatNoteTimestamp(note.timestampSec) }}</text>
                          <text class="note-visibility" :class="{ 'note-visibility--private': !note.isPublic }">
                            {{ note.isPublic ? '公开' : '私密' }}
                          </text>
                        </view>
                        <view class="note-content" @tap="seekToNote(note.timestampSec)">{{ note.content }}</view>
                        <view class="note-actions">
                          <button class="ghost-btn note-action-btn" :disabled="!canSeekNotes" @tap="seekToNote(note.timestampSec)">跳到这里</button>
                          <button class="secondary-btn note-action-btn" @tap="openNoteEditor(note)">编辑</button>
                          <button class="ghost-btn note-action-btn note-action-btn--danger" :disabled="deletingNoteId === note.id" @tap="removeNote(note)">
                            {{ deletingNoteId === note.id ? '删除中' : '删除' }}
                          </button>
                        </view>
                      </view>
                    </view>
                  </view>
                </view>
                <view v-else class="note-empty">
                  <view class="note-empty-title">还没有自己的笔记</view>
                  <view class="note-empty-desc">看到重点时记一下，复习时就能直接回到关键片段。</view>
                </view>
              </view>

              <view class="notes-group">
                <view class="notes-group-head">
                  <view class="notes-group-title">公开笔记</view>
                  <view class="notes-group-count">{{ publicNotesTotal }} 条</view>
                </view>
                <view v-if="publicNotes.length" class="note-list note-list--public">
                  <view v-for="note in publicNotes" :key="`public-${note.id}`" class="note-item note-item--public">
                    <view class="note-item-head">
                      <view class="note-author">
                        <image class="note-avatar" :src="resolveAvatar(note.avatar)" mode="aspectFill" />
                        <view class="note-author-meta">
                          <view class="note-author-name">{{ note.nickname || '学员' }}</view>
                          <view class="note-author-sub">
                            <text>{{ formatNoteTimestamp(note.timestampSec) }}</text>
                            <text>{{ formatDateTimeLabel(note.createdAt) }}</text>
                          </view>
                        </view>
                      </view>
                      <text class="note-visibility note-visibility--public">公开</text>
                    </view>
                    <view class="note-content note-content--public" @tap="seekToNote(note.timestampSec)">{{ note.content }}</view>
                    <view class="note-actions note-actions--public">
                      <button class="ghost-btn note-action-btn" :disabled="!canSeekNotes" @tap="seekToNote(note.timestampSec)">跳到这里</button>
                    </view>
                  </view>
                </view>
                <view v-else class="note-empty">
                  <view class="note-empty-title">这节课还没有公开笔记</view>
                  <view class="note-empty-desc">你可以先记下第一条，也可以稍后回来看看别人总结的重点。</view>
                </view>
                <button
                  v-if="publicNotes.length && hasMorePublicNotes"
                  class="secondary-btn notes-more-btn"
                  :disabled="publicNotesLoadingMore"
                  @tap="loadMorePublicNotes"
                >
                  {{ publicNotesLoadingMore ? '加载中' : '加载更多公开笔记' }}
                </button>
              </view>
            </view>
          </view>

          <view v-else-if="activeTab === 'catalog'" class="tab-placeholder">
            <view class="tab-placeholder-title">目录已在上方</view>
            <view class="tab-placeholder-desc">上方目录区支持切换课时，这里先保留为二级操作位。</view>
          </view>

          <view v-else class="comments-panel">
            <StatePanel
              v-if="commentsLoading"
              tone="loading"
              title="正在同步课程评论"
              description="课程评价和我的互动状态正在整理。"
            />
            <StatePanel
              v-else-if="commentsErrorMsg"
              tone="error"
              title="评论加载失败"
              :description="commentsErrorMsg"
            >
              <template #actions>
                <button class="primary-btn" @tap="loadComments">重新加载</button>
              </template>
            </StatePanel>
            <view v-else class="comments-panel-body">
              <view class="comments-summary-card">
                <view>
                  <view class="comments-summary-title">课程评论</view>
                  <view class="comments-summary-desc">不离开学习上下文，也可以直接留下这门课的整体感受。</view>
                </view>
                <button v-if="!myCourseReview?.review" class="primary-btn compact-link-btn" @tap="openCommentForm">写评价</button>
              </view>

              <view class="comments-score-card">
                <view class="comments-score-main">
                  <text class="comments-score-value">{{ courseReviewSummary.avgRating > 0 ? courseReviewSummary.avgRating.toFixed(1) : '--' }}</text>
                  <text class="comments-score-label">综合评分</text>
                </view>
                <view class="comments-score-side">
                  <text>{{ courseReviewSummary.reviewCount }} 条评价</text>
                  <text>{{ myCourseReview?.review ? '你已经评价过这门课' : '完成学习后欢迎留下真实反馈' }}</text>
                </view>
              </view>

              <view v-if="showCommentForm" class="comment-form-card">
                <view class="comment-form-title">写课程评价</view>
                <view class="comment-form-stars">
                  <text
                    v-for="star in 5"
                    :key="star"
                    class="comment-form-star"
                    :class="{ 'comment-form-star--active': star <= commentForm.rating }"
                    @tap="commentForm.rating = star"
                  >{{ star <= commentForm.rating ? '★' : '☆' }}</text>
                  <text class="comment-form-label">{{ reviewStarText(commentForm.rating) }}</text>
                </view>
                <view class="comment-form-tags">
                  <text
                    v-for="tag in commentQuickTags"
                    :key="tag"
                    class="comment-form-tag"
                    :class="{ 'comment-form-tag--active': commentTags.includes(tag) }"
                    @tap="toggleCommentTag(tag)"
                  >{{ tag }}</text>
                </view>
                <textarea
                  v-model="commentForm.content"
                  class="comment-form-textarea"
                  maxlength="500"
                  placeholder="这门课哪里对你最有帮助？"
                />
                <view class="comment-form-actions">
                  <button class="secondary-btn compact-link-btn" @tap="closeCommentForm">取消</button>
                  <button class="primary-btn compact-link-btn" :disabled="commentsSubmitting" @tap="submitComment">
                    {{ commentsSubmitting ? '提交中' : '提交评价' }}
                  </button>
                </view>
              </view>

              <view v-else-if="myCourseReview?.review" class="comment-mine-card">
                <view class="comment-mine-head">
                  <text class="comment-mine-title">我的评价</text>
                  <text class="comment-mine-stars">{{ '★'.repeat(myCourseReview.review.rating) }}{{ '☆'.repeat(5 - myCourseReview.review.rating) }}</text>
                </view>
                <view v-if="splitReviewTags(myCourseReview.review.tags).length" class="comment-mine-tags">
                  <text v-for="tag in splitReviewTags(myCourseReview.review.tags)" :key="tag" class="comment-mine-tag">{{ tag }}</text>
                </view>
                <view v-if="myCourseReview.review.content" class="comment-mine-content">{{ myCourseReview.review.content }}</view>
              </view>

              <view v-if="courseReviews.length" class="comment-list">
                <view v-for="item in courseReviews" :key="item.id" class="comment-item">
                  <view class="comment-item-head">
                    <text class="comment-item-name">{{ item.nickname || '学员' }}</text>
                    <text class="comment-item-stars">{{ '★'.repeat(item.rating) }}{{ '☆'.repeat(5 - item.rating) }}</text>
                  </view>
                  <view v-if="splitReviewTags(item.tags).length" class="comment-item-tags">
                    <text v-for="tag in splitReviewTags(item.tags)" :key="`${item.id}-${tag}`" class="comment-item-tag">{{ tag }}</text>
                  </view>
                  <view v-if="item.content" class="comment-item-content">{{ item.content }}</view>
                  <view class="comment-item-date">{{ formatDateTimeLabel(item.createdAt) }}</view>
                </view>
              </view>
              <view v-else class="note-empty">
                <view class="note-empty-title">还没有课程评论</view>
                <view class="note-empty-desc">你可以先留下第一条评价，帮助后来者更快判断这门课是否适合自己。</view>
              </view>
            </view>
          </view>
        </view>
      </view>

      <view
        v-if="showNoteEditor"
        class="note-editor-mask"
        @tap="closeNoteEditor"
        @touchmove.stop.prevent
      >
        <view class="note-editor-sheet" @tap.stop>
          <view class="note-editor-title">{{ editingNoteId ? '编辑笔记' : '记录笔记' }}</view>
          <view class="note-editor-subtitle">
            <text>{{ activeLesson?.title || '当前课时' }}</text>
            <text> · </text>
            <text>{{ formatNoteTimestamp(noteTimestampSec) }}</text>
          </view>
          <textarea
            v-model.trim="noteContent"
            class="note-editor-textarea"
            maxlength="2000"
            placeholder="记录这一刻的重点、疑问或灵感..."
          />
          <view class="note-editor-meta">
            <text>{{ noteContent.length }}/2000</text>
            <label class="note-public-switch">
              <text>{{ noteIsPublic ? '公开笔记' : '私密笔记' }}</text>
              <switch :checked="noteIsPublic" color="#0a84ff" @change="handleNotePublicChange" />
            </label>
          </view>
          <view class="note-editor-actions">
            <button class="secondary-btn compact-btn" :disabled="noteEditorLoading" @tap="closeNoteEditor">取消</button>
            <button class="primary-btn compact-btn" :disabled="noteEditorLoading || !canSubmitNote" @tap="saveNote">
              {{ noteEditorLoading ? '保存中' : '保存笔记' }}
            </button>
          </view>
        </view>
      </view>

      <view
        v-if="unlockPrompt.visible"
        class="unlock-modal-mask"
        @tap="closeUnlockPrompt"
        @touchmove.stop.prevent
      >
        <view class="unlock-modal" @tap.stop>
          <view class="unlock-modal-glow"></view>
          <view class="unlock-modal-badge">下一课时已解锁</view>
          <view class="unlock-modal-title">继续进入下一节学习？</view>
          <view class="unlock-modal-desc">
            <text>{{ unlockPrompt.fromLessonTitle || activeLesson?.title || '当前课时' }}</text>
            <text> 已达到解锁要求，</text>
            <text>{{ unlockPrompt.lessonTitle }}</text>
            <text> 现在可以开始学习了。</text>
          </view>
          <view class="unlock-modal-card">
            <view class="unlock-modal-main">
              <view class="unlock-modal-lesson">{{ unlockPrompt.lessonTitle }}</view>
              <view class="unlock-modal-meta">点击后将自动切换到新解锁课时</view>
            </view>
          </view>
          <view class="unlock-modal-actions">
            <button class="unlock-modal-btn unlock-modal-btn--ghost" @tap="closeUnlockPrompt">稍后再学</button>
            <button class="unlock-modal-btn unlock-modal-btn--primary" @tap="enterUnlockedLesson">立即进入</button>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { onHide, onLoad, onUnload } from '@dcloudio/uni-app'
import {
  createNote,
  deleteNote as deleteNoteApi,
  getMyNotesByLesson,
  getPublicNotesByLesson,
  updateNote,
} from '@/api/note'
import { createReview, getMyReviewStatus, getReviewList } from '@/api/interaction'
import {
  getLearnCourseLessons,
  getLearnCourseProgress,
  getLearnLessonAiAsset,
  getLearnLessonDetail,
  reportLearningProgress,
} from '@/api/learn'
import { getLiveCourseEntryRoom } from '@/api/live'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type {
  CourseProgressResponse,
  LearnCourseLessonsResponse,
  LearnLessonDetail,
  LessonProgressItem,
  LiveRoom,
  MyReviewStatus,
  NoteItem,
  ReviewItem,
} from '@/types/api'
import { useAuthStore } from '@/stores/auth'
import { SESSION_CLEARED_EVENT, handleUnauthorized } from '@/utils/session'
import { buildQueryString, resolveApiBaseUrl } from '@/utils/url'
import { resolveImageUrl } from '@/utils/media'

const authStore = useAuthStore()
const REPORT_INTERVAL_MS = 5000
const EXTERNAL_PROGRESS_AUTO_CAP = 95
const MAX_LOCAL_WATCH_DELTA_SEC = 10
const SUMMARY_LOADING_DELAY_MS = 2000
const LEARN_ACCESS_DENIED_CODE = 'B0701'
const playbackRates = [1, 1.25, 1.5, 2] as const
const ALIPLAYER_DEBUG_MARK = 'AliPlayer Iframe Mode v4 · 2026-05-01 字幕回退候选'
const ALIYUN_PLAYER_MESSAGE_SOURCE = 'wanyue-aliplayer-frame'

type PlaybackRate = (typeof playbackRates)[number]

const courseId = ref(0)
const requestedLessonId = ref(0)
const requestedNoteSeekSec = ref(-1)
const loading = ref(true)
const lessonLoading = ref(false)
const errorMsg = ref('')
const reporting = ref(false)
const catalog = ref<LearnCourseLessonsResponse | null>(null)
const activeLesson = ref<LearnLessonDetail | null>(null)
const activeLessonId = ref(0)
const liveRoomEntry = ref<LiveRoom | null>(null)
const liveRoomLoading = ref(false)
const liveRoomErrorMsg = ref('')
const reportStatusText = ref('')
const notifiedCertificateIds = ref<number[]>([])
const textViewportHeight = ref(0)
const currentPlaybackRate = ref<PlaybackRate>(1)
const h5VideoError = ref('')
const h5VideoReady = ref(false)
const subtitleDebugText = ref('')
const h5VideoRef = ref<unknown>(null)
const aliyunPlayerFrameRef = ref<unknown>(null)
const lessonSummaryExpanded = ref(false)
const lessonSummaryLoading = ref(false)
const lessonSummaryLoaded = ref(false)
const lessonSummaryErrorMsg = ref('')
const lessonSummaryText = ref('')
const lessonSummaryGeneratedAt = ref<string | null>(null)
const lessonSummaryRequestToken = ref(0)
const activeTab = ref<'notes' | 'catalog' | 'comments'>('notes')
const myNotes = ref<NoteItem[]>([])
const publicNotes = ref<NoteItem[]>([])
const notesLoading = ref(false)
const notesErrorMsg = ref('')
const publicNotesLoadingMore = ref(false)
const publicNotesPage = ref(1)
const publicNotesPageSize = 10
const publicNotesTotal = ref(0)
const commentsLoading = ref(false)
const commentsSubmitting = ref(false)
const commentsErrorMsg = ref('')
const courseReviews = ref<ReviewItem[]>([])
const courseReviewSummary = ref({ avgRating: 0, reviewCount: 0, ratingDistribution: {} as Record<number, number> })
const myCourseReview = ref<MyReviewStatus | null>(null)
const showCommentForm = ref(false)
const commentForm = ref({ rating: 5, content: '' })
const commentTags = ref<string[]>([])
const commentQuickTags = ['通俗易懂', '干货满满', '实战性强', '逻辑清晰', '值得复习']
const showNoteEditor = ref(false)
const noteEditorLoading = ref(false)
const editingNoteId = ref(0)
const noteContent = ref('')
const noteIsPublic = ref(true)
const noteTimestampSec = ref(0)
const deletingNoteId = ref(0)
const unlockPrompt = ref({
  visible: false,
  lessonId: 0,
  lessonTitle: '',
  lessonSort: 0,
  fromLessonTitle: '',
})
const lessonSummaryHtml = computed(() => markdownToHtml(lessonSummaryText.value))
const myNotesOwner = computed(() => myNotes.value[0] || null)

let reportTimer: ReturnType<typeof setInterval> | null = null
let externalProgressAnchorAt = 0
let hlsPlayer: import('hls.js').default | null = null
let pendingVideoSeekSec = 0
let pendingWatchedRanges: number[][] = []
let lastNativeMediaTime: number | null = null
let lastUnlockNotifiedLessonId = 0
let sessionCleared = false

onLoad((query) => {
  if (!authStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  sessionCleared = false
  uni.$on(SESSION_CLEARED_EVENT, handleSessionCleared)
  // #ifdef H5
  window.addEventListener('message', handleAliyunPlayerMessage)
  window.addEventListener('beforeunload', handleBeforeUnload)
  document.addEventListener('visibilitychange', handleVisibilityChange)
  // #endif
  courseId.value = Number(query?.courseId || 0)
  requestedLessonId.value = Number(query?.lessonId || 0)
  requestedNoteSeekSec.value = Math.max(-1, Number(query?.noteSec ?? -1))
  loadStudyPage()
})

onHide(() => {
  if (sessionCleared) {
    return
  }
  void flushProgress(true)
})

onUnload(() => {
  stopReportTimer()
  uni.$off(SESSION_CLEARED_EVENT, handleSessionCleared)
  if (!sessionCleared) {
    void flushProgress(true)
  }
  disposeH5VideoPlayer()
  // #ifdef H5
  window.removeEventListener('message', handleAliyunPlayerMessage)
  window.removeEventListener('beforeunload', handleBeforeUnload)
  document.removeEventListener('visibilitychange', handleVisibilityChange)
  // #endif
})

async function loadStudyPage() {
  if (!courseId.value) {
    errorMsg.value = '缺少课程编号，无法打开学习页。'
    loading.value = false
    return
  }
  loading.value = true
  errorMsg.value = ''
  stopReportTimer()
  try {
    const [lessonCatalog, progress] = await Promise.all([
      getLearnCourseLessons(courseId.value),
      getLearnCourseProgress(courseId.value),
    ])
    catalog.value = mergeCatalogProgress(lessonCatalog, progress)
    const nextLessonId =
      requestedLessonId.value ||
      progress.recentLessonId ||
      lessonCatalog.recentLessonId ||
      lessonCatalog.list[0]?.id ||
      0
    const initialLesson = resolveAccessibleLessonTarget(nextLessonId)
    if (initialLesson.blockedLesson) {
      showLessonLockedToast(initialLesson.blockedLesson.requiredCoveragePercent)
    }
    if (initialLesson.lessonId) {
      requestedLessonId.value = initialLesson.lessonId
      await loadLesson(initialLesson.lessonId)
    }
    await loadComments()
    startReportTimer()
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '学习页加载失败'
  } finally {
    loading.value = false
  }
}

async function loadLesson(lessonId: number) {
  lessonLoading.value = true
  try {
    const lesson = await getLearnLessonDetail(lessonId)
    activeLesson.value = lesson
    activeLessonId.value = lesson.lessonId
    resetLessonSummaryState(lesson)
    textViewportHeight.value = 0
    resetExternalProgressAnchor()
    h5VideoError.value = ''
    h5VideoReady.value = false
    subtitleDebugText.value = ''
    updateCatalogLessonProgress({
      lessonId: lesson.lessonId,
      progressSec: lesson.progressSec,
      progressPercent: lesson.progressPercent,
      progressPercentDecimal: lesson.progressPercentDecimal,
      lastPositionSec: lesson.lastPositionSec,
      watchedSeconds: lesson.watchedSeconds,
      requiredCoveragePercent: lesson.requiredCoveragePercent,
      unlocked: lesson.unlocked,
      completed: lesson.completed,
      lastLearnAt: lesson.lastLearnAt,
    })
    if (lesson.lessonType === 'TEXT') {
      disposeH5VideoPlayer()
      await nextTick()
      measureTextViewport()
    } else if (lesson.lessonType === 'VIDEO') {
      await initH5VideoPlayer()
    } else {
      disposeH5VideoPlayer()
    }
    if (lesson.lessonType === 'LIVE' || lesson.courseType === 'LIVE') {
      await loadLiveRoomEntry(lesson.courseId)
    } else {
      resetLiveRoomEntry()
    }
    await loadNotes()
    if (requestedNoteSeekSec.value >= 0) {
      const targetSec = requestedNoteSeekSec.value
      requestedNoteSeekSec.value = -1
      seekToNote(targetSec, false)
    }
  } catch (error) {
    if (isLessonCoverageDeniedError(error)) {
      const blockedLesson = catalog.value?.list.find((item) => item.id === lessonId)
      const fallbackLessonId = findFallbackUnlockedLessonId(lessonId)
      showLessonLockedToast(blockedLesson?.requiredCoveragePercent)
      if (fallbackLessonId && fallbackLessonId !== lessonId) {
        requestedLessonId.value = fallbackLessonId
        await loadLesson(fallbackLessonId)
      }
      return
    }
    errorMsg.value = error instanceof ApiError ? error.message : '课时内容加载失败'
  } finally {
    lessonLoading.value = false
  }
}

async function changeLesson(lessonId: number) {
  if (!lessonId || lessonId === activeLessonId.value) {
    return
  }
  closeUnlockPrompt()
  const targetLesson = catalog.value?.list.find((item) => item.id === lessonId)
  if (targetLesson && !targetLesson.unlocked) {
    showLessonLockedToast(targetLesson.requiredCoveragePercent)
    return
  }
  await flushProgress(true)
  requestedLessonId.value = lessonId
  await loadLesson(lessonId)
  if (activeLesson.value && (activeLesson.value.lessonType === 'LIVE' || activeLesson.value.courseType === 'LIVE') && liveRoomEntry.value?.id) {
    openLiveRoomEntry()
  }
}

function sleep(ms: number) {
  if (ms <= 0) {
    return Promise.resolve()
  }
  return new Promise((resolve) => setTimeout(resolve, ms))
}

function resetLessonSummaryState(lesson: LearnLessonDetail | null) {
  lessonSummaryExpanded.value = false
  lessonSummaryLoading.value = false
  lessonSummaryLoaded.value = false
  lessonSummaryErrorMsg.value = ''
  lessonSummaryGeneratedAt.value = null
  lessonSummaryText.value = lesson?.aiSummary?.trim() || ''
  lessonSummaryRequestToken.value += 1
}

function toggleLessonSummary() {
  if (!activeLesson.value) {
    return
  }
  lessonSummaryExpanded.value = !lessonSummaryExpanded.value
  if (lessonSummaryExpanded.value && !lessonSummaryLoaded.value && !lessonSummaryLoading.value) {
    void loadLessonSummaryWithDelay()
  }
}

function retryLessonSummary() {
  void loadLessonSummaryWithDelay(true)
}

async function loadLessonSummaryWithDelay(force = false) {
  if (!activeLesson.value) {
    return
  }
  if (lessonSummaryLoading.value) {
    return
  }
  if (lessonSummaryLoaded.value && !force) {
    return
  }
  const lessonId = activeLesson.value.lessonId
  const requestToken = lessonSummaryRequestToken.value + 1
  lessonSummaryRequestToken.value = requestToken
  lessonSummaryLoading.value = true
  lessonSummaryErrorMsg.value = ''
  const startedAt = Date.now()
  try {
    const aiAsset = await getLearnLessonAiAsset(lessonId)
    const elapsed = Date.now() - startedAt
    if (elapsed < SUMMARY_LOADING_DELAY_MS) {
      await sleep(SUMMARY_LOADING_DELAY_MS - elapsed)
    }
    if (requestToken !== lessonSummaryRequestToken.value || activeLesson.value?.lessonId !== lessonId) {
      return
    }
    const fallbackSummary = activeLesson.value?.aiSummary?.trim() || ''
    lessonSummaryText.value = aiAsset.aiSummary?.trim() || fallbackSummary
    lessonSummaryGeneratedAt.value = aiAsset.summaryGeneratedAt || null
    lessonSummaryLoaded.value = true
  } catch (error) {
    const elapsed = Date.now() - startedAt
    if (elapsed < SUMMARY_LOADING_DELAY_MS) {
      await sleep(SUMMARY_LOADING_DELAY_MS - elapsed)
    }
    if (requestToken !== lessonSummaryRequestToken.value || activeLesson.value?.lessonId !== lessonId) {
      return
    }
    lessonSummaryErrorMsg.value = error instanceof ApiError ? error.message : '课时总结生成失败'
  } finally {
    if (requestToken === lessonSummaryRequestToken.value) {
      lessonSummaryLoading.value = false
    }
  }
}

async function loadLiveRoomEntry(targetCourseId: number) {
  if (!targetCourseId) {
    resetLiveRoomEntry()
    return
  }
  liveRoomLoading.value = true
  liveRoomErrorMsg.value = ''
  try {
    liveRoomEntry.value = await getLiveCourseEntryRoom(targetCourseId)
  } catch (error) {
    liveRoomEntry.value = null
    liveRoomErrorMsg.value = error instanceof ApiError ? error.message : '直播信息加载失败'
  } finally {
    liveRoomLoading.value = false
  }
}

function resetLiveRoomEntry() {
  liveRoomEntry.value = null
  liveRoomLoading.value = false
  liveRoomErrorMsg.value = ''
}

function reloadLiveRoomEntry() {
  if (!activeLesson.value) {
    return
  }
  void loadLiveRoomEntry(activeLesson.value.courseId)
}

function openLiveRoomEntry() {
  if (!liveRoomEntry.value?.id) {
    return
  }
  uni.navigateTo({ url: `/pages/live/room?id=${liveRoomEntry.value.id}` })
}

function goAdjacentLesson(lessonId: number | null | undefined) {
  if (!lessonId) {
    return
  }
  void changeLesson(lessonId)
}

function handleMediaTimeUpdate(event: Event) {
  if (!activeLesson.value) {
    return
  }
  const detail = (event as Event & { detail?: { currentTime?: number; duration?: number } }).detail || {}
  const mediaTarget = event.target instanceof HTMLMediaElement ? event.target : null
  const currentTime = Math.round(detail.currentTime ?? mediaTarget?.currentTime ?? 0)
  const duration = activeLesson.value.durationSec || Math.round(detail.duration ?? mediaTarget?.duration ?? 0)
  const progressPercent = duration > 0 ? Math.min(100, Math.round((currentTime / duration) * 100)) : activeLesson.value.progressPercent
  appendNativeWatchedRange(currentTime)
  patchActiveProgress(currentTime, isCoverageTrackedActiveLesson() ? activeLesson.value.progressPercent : progressPercent)
}

function handleH5VideoLoadedMetadata() {
  const video = getH5NativeVideoElement()
  if (!video) {
    return
  }
  if (pendingVideoSeekSec > 0) {
    try {
      video.currentTime = Math.min(pendingVideoSeekSec, Number.isFinite(video.duration) && video.duration > 0 ? video.duration : pendingVideoSeekSec)
    } catch {
      // Ignore browsers that block seeking before enough data is loaded.
    }
  }
  video.playbackRate = currentPlaybackRate.value
  h5VideoReady.value = true
}

function handleH5VideoError() {
  h5VideoReady.value = false
  h5VideoError.value = '当前视频源在浏览器中无法播放，请优先检查 m3u8 和 ts 分片的跨域配置。'
}

function handleMediaEnded() {
  if (!activeLesson.value) {
    return
  }
  const currentTime = activeLesson.value.durationSec || activeLesson.value.progressSec
  appendNativeWatchedRange(currentTime)
  patchActiveProgress(currentTime, activeLesson.value.progressPercent)
  void flushProgress(true)
}

function handleTextScroll(event: { detail: { scrollTop?: number; scrollHeight?: number } }) {
  if (!activeLesson.value || activeLesson.value.lessonType !== 'TEXT') {
    return
  }
  const scrollTop = event.detail.scrollTop || 0
  const scrollHeight = event.detail.scrollHeight || 0
  const denominator = Math.max(scrollHeight, textViewportHeight.value || 1)
  const progressPercent = denominator <= (textViewportHeight.value || 0)
    ? 100
    : Math.min(100, Math.round(((scrollTop + textViewportHeight.value) / denominator) * 100))
  patchActiveProgress(activeLesson.value.progressSec, progressPercent)
}

function resetExternalProgressAnchor() {
  externalProgressAnchorAt = Date.now()
  pendingWatchedRanges = []
  lastNativeMediaTime = null
}

async function initH5VideoPlayer() {
  disposeH5VideoPlayer()
  currentPlaybackRate.value = 1
  pendingVideoSeekSec = activeLesson.value?.progressSec || 0
  h5VideoReady.value = false
  h5VideoError.value = ''

  // #ifdef H5
  if (!activeLesson.value || activeLesson.value.lessonType !== 'VIDEO') {
    return
  }
  if (activeLesson.value.vodVideoId) {
    await nextTick()
    return
  }
  if (!activeLesson.value.mediaUrl) {
    h5VideoError.value = '当前视频课时未配置可播放地址。'
    return
  }
  await nextTick()
  const video = getH5NativeVideoElement()
  if (!video) {
    h5VideoError.value = '未找到浏览器原生 video 节点，H5 播放器初始化失败。'
    return
  }
  const sourceUrl = activeLesson.value.mediaUrl.trim()
  video.crossOrigin = 'anonymous'
  video.pause()
  video.removeAttribute('src')
  video.load()
  if (isM3u8Url(sourceUrl)) {
    await attachHlsSource(video, sourceUrl)
  } else {
    video.src = sourceUrl
    video.load()
  }
  // #endif
}

function disposeH5VideoPlayer() {
  // #ifdef H5
  h5VideoReady.value = false
  if (hlsPlayer) {
    hlsPlayer.destroy()
    hlsPlayer = null
  }
  const nativeVideo = getH5NativeVideoElement()
  if (nativeVideo) {
    nativeVideo.pause()
    lastNativeMediaTime = null
    nativeVideo.removeAttribute('src')
    nativeVideo.load()
  }
  // #endif
}

async function attachHlsSource(video: HTMLVideoElement, sourceUrl: string) {
  // #ifdef H5
  if (video.canPlayType('application/vnd.apple.mpegurl')) {
    video.src = sourceUrl
    video.load()
    return
  }
  const hlsModule = await import('hls.js')
  const Hls = hlsModule.default
  if (!Hls.isSupported()) {
    h5VideoError.value = '当前浏览器不支持 m3u8 播放。'
    return
  }

  const hls = new Hls({
    enableWorker: true,
  })
  hlsPlayer = hls
  hls.on(Hls.Events.MANIFEST_PARSED, () => {
    h5VideoReady.value = true
    h5VideoError.value = ''
    const media = getH5NativeVideoElement()
    if (media) {
      media.playbackRate = currentPlaybackRate.value
    }
  })
  hls.on(Hls.Events.ERROR, (_event, data) => {
    if (!data.fatal) {
      return
    }
    if (data.type === 'mediaError') {
      hls.recoverMediaError()
      return
    }
    h5VideoReady.value = false
    h5VideoError.value = data.details === 'manifestLoadError' || data.details === 'fragLoadError'
      ? 'm3u8 或分片加载失败，通常是跨域、鉴权过期或地址不可访问。'
      : 'm3u8 播放初始化失败，请稍后重试。'
    hls.destroy()
    if (hlsPlayer === hls) {
      hlsPlayer = null
    }
  })
  hls.loadSource(sourceUrl)
  hls.attachMedia(video)
  // #endif
}

function isM3u8Url(url: string) {
  return /\.m3u8(\?|$)/i.test(url)
}

function setPlaybackRate(rate: PlaybackRate) {
  currentPlaybackRate.value = rate
  if (isAliyunVodLesson.value) {
    postMessageToAliyunFrame('set-rate', { rate })
    return
  }
  const video = getH5NativeVideoElement()
  if (video && h5VideoReady.value) {
    video.playbackRate = rate
  }
}

function formatPlaybackRate(rate: number) {
  return `${rate}x`
}

function getH5NativeVideoElement() {
  const refValue = h5VideoRef.value as
    | HTMLVideoElement
    | { $el?: Element | null }
    | null
    | undefined

  if (!refValue) {
    return null
  }
  if (typeof HTMLVideoElement !== 'undefined' && refValue instanceof HTMLVideoElement) {
    return refValue
  }

  const root = '$el' in refValue ? refValue.$el : null
  if (!root) {
    return null
  }
  if (root instanceof HTMLVideoElement) {
    return root
  }
  if (root instanceof Element) {
    return root.querySelector('video')
  }
  return null
}

function getAliyunPlayerFrameElement() {
  const refValue = aliyunPlayerFrameRef.value as HTMLIFrameElement | { $el?: Element | null } | null | undefined
  if (!refValue) {
    return null
  }
  if (typeof HTMLIFrameElement !== 'undefined' && refValue instanceof HTMLIFrameElement) {
    return refValue
  }
  const root = '$el' in refValue ? refValue.$el : null
  if (root instanceof HTMLIFrameElement) {
    return root
  }
  if (root instanceof Element) {
    return root.querySelector('iframe')
  }
  return null
}

function getNativeMediaContext() {
  if (!activeLesson.value?.lessonId) {
    return null
  }
  return uni.createVideoContext(nativeMediaPlayerId.value)
}

function postMessageToAliyunFrame(type: string, payload: Record<string, unknown> = {}) {
  // #ifdef H5
  const frame = getAliyunPlayerFrameElement()
  frame?.contentWindow?.postMessage({
    source: 'wanyue-study-page',
    type,
    ...payload,
  }, window.location.origin)
  // #endif
}

function pauseActivePlayback() {
  if (!activeLesson.value) {
    return
  }
  if (isAliyunVodLesson.value) {
    postMessageToAliyunFrame('pause')
    return
  }
  const h5Video = getH5NativeVideoElement()
  if (h5Video) {
    h5Video.pause()
    return
  }
  getNativeMediaContext()?.pause()
}

function playActivePlayback() {
  if (!activeLesson.value) {
    return
  }
  if (isAliyunVodLesson.value) {
    postMessageToAliyunFrame('play')
    return
  }
  const h5Video = getH5NativeVideoElement()
  if (h5Video) {
    void h5Video.play?.().catch(() => {})
    return
  }
  getNativeMediaContext()?.play()
}

function seekNativePlayer(timestampSec: number) {
  const safeValue = Math.max(0, Math.round(timestampSec || 0))
  if (isAliyunVodLesson.value) {
    postMessageToAliyunFrame('seek', { time: safeValue })
    return
  }
  const h5Video = getH5NativeVideoElement()
  if (h5Video) {
    try {
      h5Video.currentTime = safeValue
      return
    } catch {
      pendingVideoSeekSec = safeValue
    }
  }
  getNativeMediaContext()?.seek(safeValue)
}

function handleSessionCleared() {
  sessionCleared = true
  reportStatusText.value = '登录状态已清理'
  stopReportTimer()
  reporting.value = false
  // #ifdef H5
  postMessageToAliyunFrame('stop')
  // #endif
  disposeH5VideoPlayer()
}

function handleAliyunPlayerMessage(event: MessageEvent) {
  // #ifdef H5
  if (event.origin !== window.location.origin) {
    return
  }
  const data = event.data as {
    source?: string
    type?: string
    lessonId?: number
    currentTime?: number
    duration?: number
    progressPercent?: number
    watchedRanges?: number[][]
    message?: string
    subtitleUrl?: string
    cueCount?: number
  } | null
  if (!data || data.source !== ALIYUN_PLAYER_MESSAGE_SOURCE || !activeLesson.value || data.lessonId !== activeLesson.value.lessonId) {
    return
  }
  if (data.type === 'unauthorized') {
    handleUnauthorized(data.message || '登录已过期，请重新登录')
    return
  }
  if (data.type === 'ready') {
    h5VideoReady.value = true
    h5VideoError.value = ''
    return
  }
  if (data.type === 'subtitle-loading') {
    subtitleDebugText.value = `字幕加载中：${data.subtitleUrl || 'unknown'}`
    return
  }
  if (data.type === 'subtitle-ready') {
    subtitleDebugText.value = `字幕已加载：${data.cueCount || 0} 条`
    return
  }
  if (data.type === 'subtitle-error') {
    subtitleDebugText.value = `字幕加载失败：${data.message || 'unknown'}`
    return
  }
  if (data.type === 'progress') {
    const duration = activeLesson.value.durationSec || Math.round(data.duration || 0)
    const currentTime = Math.max(0, Math.round(data.currentTime || 0))
    const progressPercent = duration > 0
      ? Math.min(100, Math.round((currentTime / duration) * 100))
      : Math.max(0, Math.round(data.progressPercent || activeLesson.value.progressPercent))
    appendWatchedRanges(data.watchedRanges)
    patchActiveProgress(currentTime, isCoverageTrackedActiveLesson() ? activeLesson.value.progressPercent : progressPercent)
    return
  }
  if (data.type === 'paused') {
    void flushProgress(false)
    return
  }
  if (data.type === 'saved') {
    const payload = data as typeof data & {
      lastLearnAt?: string
      progressSec?: number
      progressPercent?: number
      progressPercentDecimal?: number
      lastPositionSec?: number
      watchedSeconds?: number
      completed?: boolean
      issuedCertificate?: import('@/types/api').CertificateItem | null
      certificateJustIssued?: boolean
    }
    const savedPosition = Math.max(0, Math.round(payload.lastPositionSec ?? payload.progressSec ?? activeLesson.value.progressSec))
    const savedPercent = Math.max(0, Math.round(payload.progressPercent ?? activeLesson.value.progressPercent))
    const savedPercentDecimal = Number(payload.progressPercentDecimal ?? activeLesson.value.progressPercentDecimal ?? savedPercent)
    patchActiveProgress(savedPosition, savedPercent, payload.lastLearnAt, {
      progressPercentDecimal: savedPercentDecimal,
      watchedSeconds: Math.max(0, Math.round(payload.watchedSeconds ?? activeLesson.value.watchedSeconds)),
      completed: Boolean(payload.completed ?? activeLesson.value.completed),
    })
    updateCatalogLessonProgress({
      lessonId: activeLesson.value.lessonId,
      progressSec: savedPosition,
      progressPercent: savedPercent,
      progressPercentDecimal: savedPercentDecimal,
      lastPositionSec: savedPosition,
      watchedSeconds: Math.max(0, Math.round(payload.watchedSeconds ?? activeLesson.value.watchedSeconds)),
      requiredCoveragePercent: activeLesson.value.requiredCoveragePercent,
      unlocked: activeLesson.value.unlocked,
      completed: Boolean(payload.completed ?? activeLesson.value.completed),
      lastLearnAt: payload.lastLearnAt || activeLesson.value.lastLearnAt,
    }, { notifyNextUnlocked: true })
    refreshCatalogSummary()
    maybeNotifyCertificate(payload.issuedCertificate, payload.certificateJustIssued)
    return
  }
  if (data.type === 'save-error') {
    reportStatusText.value = data.message ? `上报失败：${data.message}` : '上报失败'
    return
  }
  if (data.type === 'ended') {
    handleMediaEnded()
    return
  }
  if (data.type === 'error') {
    h5VideoReady.value = false
    h5VideoError.value = data.message || '阿里云播放器初始化失败'
  }
  // #endif
}

function handleBeforeUnload() {
  if (sessionCleared) {
    return
  }
  void flushProgress(false)
}

function handleVisibilityChange() {
  if (sessionCleared) {
    return
  }
  if (document.visibilityState === 'hidden') {
    void flushProgress(false)
  }
}

async function loadNotes() {
  if (!activeLesson.value?.lessonId) {
    myNotes.value = []
    publicNotes.value = []
    publicNotesPage.value = 1
    publicNotesTotal.value = 0
    return
  }
  notesLoading.value = true
  notesErrorMsg.value = ''
  try {
    publicNotesPage.value = 1
    const [myResponse, publicResponse] = await Promise.all([
      getMyNotesByLesson(activeLesson.value.lessonId),
      getPublicNotesByLesson(activeLesson.value.lessonId, 1, publicNotesPageSize),
    ])
    myNotes.value = myResponse.list
    publicNotes.value = publicResponse.list
    publicNotesTotal.value = publicResponse.total
  } catch (error) {
    notesErrorMsg.value = error instanceof ApiError ? error.message : '笔记加载失败'
  } finally {
    notesLoading.value = false
  }
}

async function loadComments() {
  if (!courseId.value) {
    courseReviews.value = []
    myCourseReview.value = null
    return
  }
  commentsLoading.value = true
  commentsErrorMsg.value = ''
  try {
    const [reviewList, reviewStatus] = await Promise.all([
      getReviewList(courseId.value),
      getMyReviewStatus(courseId.value),
    ])
    courseReviews.value = reviewList.list
    courseReviewSummary.value = {
      avgRating: reviewList.avgRating,
      reviewCount: reviewList.reviewCount,
      ratingDistribution: reviewList.ratingDistribution,
    }
    myCourseReview.value = reviewStatus
  } catch (error) {
    commentsErrorMsg.value = error instanceof ApiError ? error.message : '评论加载失败'
  } finally {
    commentsLoading.value = false
  }
}

function openCommentForm() {
  commentForm.value = { rating: 5, content: '' }
  commentTags.value = []
  showCommentForm.value = true
}

function closeCommentForm() {
  if (commentsSubmitting.value) {
    return
  }
  showCommentForm.value = false
}

function toggleCommentTag(tag: string) {
  const index = commentTags.value.indexOf(tag)
  if (index >= 0) {
    commentTags.value.splice(index, 1)
    return
  }
  commentTags.value.push(tag)
}

async function submitComment() {
  if (!courseId.value || commentsSubmitting.value) {
    return
  }
  commentsSubmitting.value = true
  try {
    await createReview({
      courseId: courseId.value,
      rating: commentForm.value.rating,
      tags: commentTags.value.join(','),
      content: commentForm.value.content.trim(),
    })
    showCommentForm.value = false
    await loadComments()
    uni.showToast({ title: '评价已提交', icon: 'none' })
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '提交失败', icon: 'none' })
  } finally {
    commentsSubmitting.value = false
  }
}

function reviewStarText(rating: number) {
  const map: Record<number, string> = {
    1: '非常差',
    2: '较差',
    3: '一般',
    4: '推荐',
    5: '强烈推荐',
  }
  return map[rating] || ''
}

function splitReviewTags(tags: string | null | undefined) {
  if (!tags) {
    return []
  }
  return tags.split(',').map((item) => item.trim()).filter(Boolean)
}

async function loadMorePublicNotes() {
  if (!activeLesson.value?.lessonId || !hasMorePublicNotes.value || publicNotesLoadingMore.value) {
    return
  }
  publicNotesLoadingMore.value = true
  try {
    const nextPage = publicNotesPage.value + 1
    const response = await getPublicNotesByLesson(activeLesson.value.lessonId, nextPage, publicNotesPageSize)
    publicNotesPage.value = response.page
    publicNotesTotal.value = response.total
    publicNotes.value = publicNotes.value.concat(response.list)
  } catch (error) {
    uni.showToast({
      title: error instanceof ApiError ? error.message : '加载失败',
      icon: 'none',
    })
  } finally {
    publicNotesLoadingMore.value = false
  }
}

function openNoteEditor(note?: NoteItem) {
  if (!activeLesson.value) {
    return
  }
  pauseActivePlayback()
  showNoteEditor.value = true
  editingNoteId.value = note?.id || 0
  noteContent.value = note?.content || ''
  noteIsPublic.value = note?.isPublic ?? true
  if (note) {
    noteTimestampSec.value = note.timestampSec
    return
  }
  if (activeLesson.value.lessonType === 'TEXT') {
    noteTimestampSec.value = 0
    return
  }
  noteTimestampSec.value = Math.max(0, Math.round(activeLesson.value.lastPositionSec || activeLesson.value.progressSec || 0))
}

function closeNoteEditor() {
  if (noteEditorLoading.value) {
    return
  }
  showNoteEditor.value = false
  editingNoteId.value = 0
  noteContent.value = ''
  noteIsPublic.value = true
  noteTimestampSec.value = 0
}

function handleNotePublicChange(event: Event) {
  const detail = (event as Event & { detail?: { value?: boolean } }).detail
  noteIsPublic.value = Boolean(detail?.value)
}

async function saveNote() {
  if (!activeLesson.value || !canSubmitNote.value || noteEditorLoading.value) {
    return
  }
  noteEditorLoading.value = true
  const isEditing = Boolean(editingNoteId.value)
  try {
    if (editingNoteId.value) {
      await updateNote(editingNoteId.value, {
        content: noteContent.value.trim(),
        isPublic: noteIsPublic.value,
      })
    } else {
      await createNote({
        lessonId: activeLesson.value.lessonId,
        courseId: activeLesson.value.courseId,
        timestampSec: activeLesson.value.lessonType === 'TEXT' ? 0 : noteTimestampSec.value,
        content: noteContent.value.trim(),
        isPublic: noteIsPublic.value,
      })
    }
    closeNoteEditor()
    await loadNotes()
    uni.showToast({
      title: isEditing ? '笔记已更新' : '笔记已保存',
      icon: 'none',
    })
  } catch (error) {
    uni.showToast({
      title: error instanceof ApiError ? error.message : '保存失败',
      icon: 'none',
    })
  } finally {
    noteEditorLoading.value = false
  }
}

function seekToNote(timestampSec: number, resumePlayback = true) {
  if (!activeLesson.value) {
    return
  }
  if (!canSeekNotes.value) {
    uni.showToast({
      title: '当前仅支持视频课时跳转笔记时间点',
      icon: 'none',
    })
    return
  }
  const safeValue = Math.max(0, Math.round(timestampSec || 0))
  seekNativePlayer(safeValue)
  patchActiveProgress(safeValue, activeLesson.value.progressPercent)
  if (resumePlayback) {
    playActivePlayback()
  }
}

function removeNote(note: NoteItem) {
  uni.showModal({
    title: '删除笔记',
    content: '删除后将无法恢复，确认继续吗？',
    success: async (result) => {
      if (!result.confirm || deletingNoteId.value) {
        return
      }
      deletingNoteId.value = note.id
      try {
        await deleteNoteApi(note.id)
        await loadNotes()
        uni.showToast({
          title: '笔记已删除',
          icon: 'none',
        })
      } catch (error) {
        uni.showToast({
          title: error instanceof ApiError ? error.message : '删除失败',
          icon: 'none',
        })
      } finally {
        deletingNoteId.value = 0
      }
    },
  })
}

function appendNativeWatchedRange(currentTime: number) {
  const video = getH5NativeVideoElement()
  if (!video || video.paused || video.seeking) {
    lastNativeMediaTime = Math.max(0, Math.round(currentTime))
    return
  }
  if (lastNativeMediaTime === null) {
    lastNativeMediaTime = Math.max(0, Math.round(currentTime))
    return
  }
  const start = Math.min(lastNativeMediaTime, Math.max(0, Math.round(currentTime)))
  const end = Math.max(lastNativeMediaTime, Math.max(0, Math.round(currentTime)))
  if (end > start && end - start <= MAX_LOCAL_WATCH_DELTA_SEC) {
    appendWatchedRanges([[start, end]])
  }
  lastNativeMediaTime = Math.max(0, Math.round(currentTime))
}

function appendWatchedRanges(ranges?: number[][]) {
  if (!ranges || !ranges.length) {
    return
  }
  for (const range of ranges) {
    if (!Array.isArray(range) || range.length < 2) {
      continue
    }
    const start = Math.max(0, Math.round(Number(range[0]) || 0))
    const end = Math.max(0, Math.round(Number(range[1]) || 0))
    if (end > start) {
      pendingWatchedRanges.push([start, end])
    }
  }
}

function isCoverageTrackedActiveLesson() {
  return activeLesson.value?.lessonType === 'VIDEO' || activeLesson.value?.lessonType === 'AUDIO'
}

function syncExternalVideoProgress(markCompleted = false) {
  if (!activeLesson.value || activeLesson.value.lessonType !== 'EXTERNAL_VIDEO') {
    return
  }
  const now = Date.now()
  if (!externalProgressAnchorAt) {
    externalProgressAnchorAt = now
  }
  const elapsedSec = Math.max(0, Math.floor((now - externalProgressAnchorAt) / 1000))
  externalProgressAnchorAt = now

  const nextProgressSec = activeLesson.value.progressSec + elapsedSec
  const nextProgressPercent = markCompleted
    ? 100
    : Math.max(
      activeLesson.value.progressPercent,
      Math.min(EXTERNAL_PROGRESS_AUTO_CAP, estimateExternalVideoPercent(nextProgressSec, activeLesson.value.durationSec)),
    )

  patchActiveProgress(nextProgressSec, nextProgressPercent)
}

function estimateExternalVideoPercent(progressSec: number, durationSec: number) {
  if (durationSec > 0) {
    return Math.round((progressSec / durationSec) * 100)
  }
  return Math.round(progressSec / 6)
}

async function flushProgress(forceToast = false) {
  if (sessionCleared || !authStore.isLoggedIn || !activeLesson.value || !courseId.value || reporting.value) {
    return
  }
  if (isAliyunVodLesson.value) {
    postMessageToAliyunFrame('flush-progress')
    if (forceToast) {
      uni.showToast({ title: '播放器进度保存中', icon: 'none' })
    }
    return
  }
  syncExternalVideoProgress(false)
  reporting.value = true
  try {
    const response = await reportLearningProgress({
      courseId: courseId.value,
      lessonId: activeLesson.value.lessonId,
      progressSec: activeLesson.value.progressSec,
      progressPercent: activeLesson.value.progressPercent,
      lastPositionSec: activeLesson.value.lastPositionSec || activeLesson.value.progressSec,
      durationSec: activeLesson.value.durationSec,
      watchedRanges: pendingWatchedRanges,
    })
    pendingWatchedRanges = []
    reportStatusText.value = `已记录 ${formatDateTimeLabel(response.lastLearnAt)}`
    patchActiveProgress(response.lastPositionSec, response.progressPercent, response.lastLearnAt, {
      progressPercentDecimal: response.progressPercentDecimal,
      watchedSeconds: response.watchedSeconds,
      completed: response.completed,
    })
    updateCatalogLessonProgress({
      lessonId: activeLesson.value.lessonId,
      progressSec: response.lastPositionSec,
      progressPercent: response.progressPercent,
      progressPercentDecimal: response.progressPercentDecimal,
      lastPositionSec: response.lastPositionSec,
      watchedSeconds: response.watchedSeconds,
      requiredCoveragePercent: activeLesson.value.requiredCoveragePercent,
      unlocked: activeLesson.value.unlocked,
      completed: response.completed,
      lastLearnAt: response.lastLearnAt,
    }, { notifyNextUnlocked: true })
    refreshCatalogSummary()
    maybeNotifyCertificate(response.issuedCertificate, response.certificateJustIssued)
    if (forceToast) {
      uni.showToast({ title: '进度已保存', icon: 'none' })
    }
  } catch (error) {
    reportStatusText.value = error instanceof ApiError ? `上报失败：${error.message}` : '上报失败'
  } finally {
    reporting.value = false
  }
}

function patchActiveProgress(
  progressSec: number,
  progressPercent: number,
  lastLearnAt?: string | null,
  patch: Partial<Pick<LearnLessonDetail, 'progressPercentDecimal' | 'watchedSeconds' | 'completed'>> = {},
) {
  if (!activeLesson.value) {
    return
  }
  const safePosition = Math.max(0, Math.round(progressSec))
  const normalizedProgressPercent = normalizeDisplayedProgressPercent(progressPercent, activeLesson.value.requiredCoveragePercent)
  const normalizedProgressPercentDecimal = normalizeDisplayedProgressDecimal(
    patch.progressPercentDecimal ?? activeLesson.value.progressPercentDecimal ?? normalizedProgressPercent,
    activeLesson.value.requiredCoveragePercent,
  )
  const completed = patch.completed ?? normalizedProgressPercent >= activeLesson.value.requiredCoveragePercent
  activeLesson.value = {
    ...activeLesson.value,
    progressSec: safePosition,
    lastPositionSec: safePosition,
    progressPercent: normalizedProgressPercent,
    progressPercentDecimal: normalizedProgressPercentDecimal,
    lastLearnAt: lastLearnAt ?? activeLesson.value.lastLearnAt,
    ...patch,
    completed,
  }
}

function maybeNotifyCertificate(
  certificate?: import('@/types/api').CertificateItem | null,
  justIssued?: boolean,
) {
  if (!certificate?.id || !justIssued) {
    return
  }
  if (notifiedCertificateIds.value.includes(certificate.id)) {
    return
  }
  notifiedCertificateIds.value = notifiedCertificateIds.value.concat(certificate.id)
  uni.showModal({
    title: '恭喜获得证书',
    content: `你已完成《${certificate.courseTitle}》，证书编号 ${certificate.certificateNo}`,
    confirmText: '查看证书',
    cancelText: '稍后查看',
    success: (result) => {
      if (result.confirm) {
        uni.navigateTo({ url: `/pages/certificate/detail?id=${certificate.id}` })
      }
    },
  })
}

async function markExternalLessonCompleted() {
  if (!activeLesson.value || activeLesson.value.lessonType !== 'EXTERNAL_VIDEO') {
    return
  }
  syncExternalVideoProgress(true)
  await flushProgress(true)
}

function openExternalSource() {
  if (!externalVideoSourceUrl.value) {
    return
  }
  window.open(externalVideoSourceUrl.value, '_blank', 'noopener,noreferrer')
}

function updateCatalogLessonProgress(
  progress: LessonProgressItem,
  options: { notifyNextUnlocked?: boolean } = {},
) {
  if (!catalog.value) {
    return
  }
  const previousList = catalog.value.list
  let nextUnlockedLessonId = 0
  let nextUnlockedLessonTitle = ''
  const requiredCoveragePercent = progress.requiredCoveragePercent ?? previousList.find((item) => item.id === progress.lessonId)?.requiredCoveragePercent ?? 100
  const normalizedProgressPercent = normalizeDisplayedProgressPercent(progress.progressPercent, requiredCoveragePercent)
  const normalizedProgressPercentDecimal = normalizeDisplayedProgressDecimal(
    progress.progressPercentDecimal ?? progress.progressPercent,
    requiredCoveragePercent,
  )
  const patchedList = previousList.map((item) => item.id === progress.lessonId ? {
    ...item,
    progressSec: progress.progressSec,
    progressPercent: normalizedProgressPercent,
    progressPercentDecimal: normalizedProgressPercentDecimal,
    lastPositionSec: progress.lastPositionSec ?? progress.progressSec,
    watchedSeconds: progress.watchedSeconds ?? 0,
    requiredCoveragePercent,
    unlocked: progress.unlocked ?? item.unlocked,
    lastLearnAt: progress.lastLearnAt,
    completed: progress.completed ?? normalizedProgressPercent >= requiredCoveragePercent,
  } : item)
  const nextList = patchedList.map((item, index) => {
    const unlocked = index === 0 ? true : Boolean(patchedList[index - 1]?.completed)
    if (
      options.notifyNextUnlocked
      && unlocked
      && !previousList[index]?.unlocked
      && previousList[index - 1]?.id === progress.lessonId
      && item.id !== lastUnlockNotifiedLessonId
    ) {
      nextUnlockedLessonId = item.id
      nextUnlockedLessonTitle = item.title
    }
    return item.unlocked === unlocked ? item : {
      ...item,
      unlocked,
    }
  })
  catalog.value = {
    ...catalog.value,
    list: nextList,
  }
  if (nextUnlockedLessonId && nextUnlockedLessonTitle) {
    lastUnlockNotifiedLessonId = nextUnlockedLessonId
    const nextUnlockedLesson = nextList.find((item) => item.id === nextUnlockedLessonId)
    openUnlockPrompt({
      lessonId: nextUnlockedLessonId,
      lessonTitle: nextUnlockedLessonTitle,
      lessonSort: nextUnlockedLesson?.sort ?? 0,
      fromLessonTitle: previousList.find((item) => item.id === progress.lessonId)?.title || activeLesson.value?.title || '',
    })
  }
}

function openUnlockPrompt(payload: {
  lessonId: number
  lessonTitle: string
  lessonSort?: number
  fromLessonTitle?: string
}) {
  unlockPrompt.value = {
    visible: true,
    lessonId: payload.lessonId,
    lessonTitle: payload.lessonTitle,
    lessonSort: payload.lessonSort ?? 0,
    fromLessonTitle: payload.fromLessonTitle || '',
  }
}

function closeUnlockPrompt() {
  unlockPrompt.value = {
    ...unlockPrompt.value,
    visible: false,
  }
}

async function enterUnlockedLesson() {
  const targetLessonId = unlockPrompt.value.lessonId
  if (!targetLessonId) {
    closeUnlockPrompt()
    return
  }
  closeUnlockPrompt()
  await changeLesson(targetLessonId)
}

function refreshCatalogSummary() {
  if (!catalog.value) {
    return
  }
  const learnedLessonCount = catalog.value.list.filter((item) => item.completed).length
  const overallProgressPercentDecimal = calculateOverallCourseProgressDecimal(catalog.value.list, learnedLessonCount)
  catalog.value = {
    ...catalog.value,
    learnedLessonCount,
    overallProgressPercent: Math.min(100, Math.round(overallProgressPercentDecimal)),
    overallProgressPercentDecimal,
    recentLessonId: activeLessonId.value || catalog.value.recentLessonId,
  }
}

function calculateOverallCourseProgressDecimal(
  lessons: Array<Pick<LearnCourseLessonsResponse['list'][number], 'durationSec' | 'watchedSeconds' | 'progressSec' | 'completed'>>,
  learnedLessonCount: number,
) {
  const totalDurationSec = lessons.reduce((sum, lesson) => sum + Math.max(0, lesson.durationSec || 0), 0)
  if (totalDurationSec <= 0) {
    return lessons.length ? truncateOneDecimal(Math.min(100, (learnedLessonCount * 100) / lessons.length)) : 0
  }
  const learnedDurationSec = lessons.reduce((sum, lesson) => {
    const durationSec = Math.max(0, lesson.durationSec || 0)
    if (durationSec <= 0) {
      return sum
    }
    const watchedSeconds = Math.max(0, lesson.watchedSeconds || lesson.progressSec || 0)
    return sum + Math.min(durationSec, watchedSeconds)
  }, 0)
  const progressPercentDecimal = truncateOneDecimal(Math.min(100, (learnedDurationSec * 100) / totalDurationSec))
  return progressPercentDecimal >= 85 ? 100 : progressPercentDecimal
}

function mergeCatalogProgress(lessonCatalog: LearnCourseLessonsResponse, progress: CourseProgressResponse) {
  const progressMap = new Map(progress.list.map((item) => [item.lessonId, item]))
  return {
    ...lessonCatalog,
    learnedLessonCount: progress.learnedLessonCount,
    overallProgressPercent: progress.overallProgressPercent,
    overallProgressPercentDecimal: progress.overallProgressPercentDecimal ?? progress.overallProgressPercent,
    recentLessonId: progress.recentLessonId || lessonCatalog.recentLessonId,
    list: lessonCatalog.list.map((item) => {
      const latest = progressMap.get(item.id)
      return latest ? {
        ...item,
        progressSec: latest.progressSec,
        progressPercent: latest.progressPercent,
        progressPercentDecimal: latest.progressPercentDecimal ?? latest.progressPercent,
        lastPositionSec: latest.lastPositionSec,
        watchedSeconds: latest.watchedSeconds,
        requiredCoveragePercent: latest.requiredCoveragePercent,
        unlocked: latest.unlocked,
        lastLearnAt: latest.lastLearnAt,
        completed: latest.completed,
      } : item
    }),
  }
}

function resolveAccessibleLessonTarget(preferredLessonId: number) {
  const preferredLesson = catalog.value?.list.find((item) => item.id === preferredLessonId)
  if (!preferredLesson) {
    return {
      lessonId: preferredLessonId,
      blockedLesson: null,
    }
  }
  if (preferredLesson.unlocked) {
    return {
      lessonId: preferredLesson.id,
      blockedLesson: null,
    }
  }
  return {
    lessonId: findFallbackUnlockedLessonId(preferredLessonId),
    blockedLesson: preferredLesson,
  }
}

function findFallbackUnlockedLessonId(blockedLessonId: number) {
  const lessonList = catalog.value?.list || []
  const blockedIndex = lessonList.findIndex((item) => item.id === blockedLessonId)
  if (blockedIndex > 0) {
    for (let index = blockedIndex - 1; index >= 0; index -= 1) {
      if (lessonList[index]?.unlocked) {
        return lessonList[index].id
      }
    }
  }
  return lessonList.find((item) => item.unlocked)?.id || 0
}

function isLessonCoverageDeniedError(error: unknown) {
  return error instanceof ApiError
    && error.code === LEARN_ACCESS_DENIED_CODE
    && /覆盖率未达到|不能进入下一课时|不能播放下一课时/.test(error.message)
}

function showLessonLockedToast(requiredCoveragePercent = 85) {
  uni.showToast({
    title: `上一课时有效覆盖达到 ${requiredCoveragePercent}% 后可学习`,
    icon: 'none',
  })
}

function startReportTimer() {
  stopReportTimer()
  reportTimer = setInterval(() => {
    void flushProgress(false)
  }, REPORT_INTERVAL_MS)
}

function stopReportTimer() {
  if (!reportTimer) {
    return
  }
  clearInterval(reportTimer)
  reportTimer = null
}

function measureTextViewport() {
  uni.createSelectorQuery()
    .select('.lesson-rich-scroll')
    .boundingClientRect((rect) => {
      const nodeRect = Array.isArray(rect) ? rect[0] : rect
      textViewportHeight.value = nodeRect?.height || 0
    })
    .exec()
}

function goMyCourses() {
  uni.navigateBack({
    fail: () => uni.reLaunch({ url: '/pages/learn/index' }),
  })
}

function goCourseDetail() {
  if (!courseId.value) {
    return
  }
  uni.navigateTo({ url: `/pages/course/detail?id=${courseId.value}` })
}

function openCourseNotesPage() {
  if (!courseId.value) {
    return
  }
  uni.navigateTo({
    url: `/pages/learn/notes?${buildQueryString({
      courseId: courseId.value,
      courseTitle: catalog.value?.courseTitle || activeLesson.value?.courseTitle || '',
    })}`,
  })
}

function formatDuration(value: number) {
  if (!value) {
    return '时长待补充'
  }
  return formatClockDuration(value)
}

function formatClockDuration(value: number, emptyText = '0分00秒') {
  if (!value) {
    return emptyText
  }
  const minute = Math.floor(value / 60)
  const second = value % 60
  return `${minute}分${String(second).padStart(2, '0')}秒`
}

function formatNoteTimestamp(value: number) {
  const safeValue = Math.max(0, Math.round(value || 0))
  const minute = Math.floor(safeValue / 60)
  const second = safeValue % 60
  return `${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
}

function roundOneDecimal(value: number) {
  return Math.round(value * 10) / 10
}

function truncateOneDecimal(value: number) {
  return Math.floor(value * 10) / 10
}

function normalizeDisplayedProgressPercent(value: number, requiredCoveragePercent = 100) {
  const safeValue = Number.isFinite(value) ? Math.max(0, Math.min(100, Math.round(value))) : 0
  return safeValue >= requiredCoveragePercent ? 100 : safeValue
}

function normalizeDisplayedProgressDecimal(value: number, requiredCoveragePercent = 100) {
  const safeValue = Number.isFinite(value) ? Math.max(0, Math.min(100, value)) : 0
  return safeValue >= requiredCoveragePercent ? 100 : safeValue
}

function formatPercentDecimal(value: number) {
  const safeValue = Number.isFinite(value) ? Math.max(0, Math.min(100, value)) : 0
  const rounded = roundOneDecimal(safeValue)
  return Number.isInteger(rounded) ? `${rounded}%` : `${rounded.toFixed(1)}%`
}

function formatOverallProgressPercent(value: number) {
  const safeValue = Number.isFinite(value) ? Math.max(0, Math.min(100, value)) : 0
  const truncated = truncateOneDecimal(safeValue)
  return Number.isInteger(truncated) ? `${truncated}%` : `${truncated.toFixed(1)}%`
}

function lessonKindLabel(lessonType: string, courseType?: string) {
  if (lessonType === 'LIVE' || courseType === 'LIVE') {
    return '直播课'
  }
  switch (lessonType) {
    case 'VIDEO':
      return '视频课'
    case 'AUDIO':
      return '音频课'
    case 'TEXT':
      return '图文课'
    case 'LIVE':
      return '直播课'
    case 'EXTERNAL_VIDEO':
      return '外链视频课'
    default:
      return lessonType || '课时'
  }
}

function escapeHtml(raw: string) {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function escapeHtmlAttr(raw: string) {
  return escapeHtml(raw).replace(/`/g, '&#96;')
}

function renderMarkdownInline(raw: string) {
  let text = escapeHtml(raw)
  text = text.replace(/`([^`]+)`/g, '<code>$1</code>')
  text = text.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
  text = text.replace(/\*([^*]+)\*/g, '<em>$1</em>')
  text = text.replace(/\[([^\]]+)\]\((https?:\/\/[^\s)]+)\)/g, (_match, label: string, url: string) => {
    return `<a href="${escapeHtmlAttr(url)}">${label}</a>`
  })
  return text
}

function markdownToHtml(markdown: string) {
  const normalized = String(markdown || '').replace(/\r\n/g, '\n').trim()
  if (!normalized) {
    return ''
  }

  const lines = normalized.split('\n')
  const htmlParts: string[] = []
  let paragraphLines: string[] = []
  let orderedListItems: string[] = []
  let unorderedListItems: string[] = []
  let codeFenceLines: string[] = []
  let inCodeFence = false

  const flushParagraph = () => {
    if (!paragraphLines.length) {
      return
    }
    htmlParts.push(`<p>${paragraphLines.map((line) => renderMarkdownInline(line)).join('<br/>')}</p>`)
    paragraphLines = []
  }

  const flushOrderedList = () => {
    if (!orderedListItems.length) {
      return
    }
    htmlParts.push(`<ol>${orderedListItems.join('')}</ol>`)
    orderedListItems = []
  }

  const flushUnorderedList = () => {
    if (!unorderedListItems.length) {
      return
    }
    htmlParts.push(`<ul>${unorderedListItems.join('')}</ul>`)
    unorderedListItems = []
  }

  const flushCodeFence = () => {
    if (!codeFenceLines.length) {
      htmlParts.push('<pre><code></code></pre>')
      return
    }
    htmlParts.push(`<pre><code>${escapeHtml(codeFenceLines.join('\n'))}</code></pre>`)
    codeFenceLines = []
  }

  for (const rawLine of lines) {
    const line = rawLine.replace(/\t/g, '  ')
    const trimmed = line.trim()

    if (/^```/.test(trimmed)) {
      flushParagraph()
      flushOrderedList()
      flushUnorderedList()
      if (inCodeFence) {
        flushCodeFence()
        inCodeFence = false
      } else {
        inCodeFence = true
        codeFenceLines = []
      }
      continue
    }

    if (inCodeFence) {
      codeFenceLines.push(rawLine)
      continue
    }

    if (!trimmed) {
      flushParagraph()
      flushOrderedList()
      flushUnorderedList()
      continue
    }

    const headingMatch = trimmed.match(/^(#{1,6})\s+(.+)$/)
    if (headingMatch) {
      flushParagraph()
      flushOrderedList()
      flushUnorderedList()
      const level = Math.min(6, headingMatch[1].length)
      htmlParts.push(`<h${level}>${renderMarkdownInline(headingMatch[2].trim())}</h${level}>`)
      continue
    }

    const orderedMatch = trimmed.match(/^(\d+)\.\s+(.+)$/)
    if (orderedMatch) {
      flushParagraph()
      flushUnorderedList()
      orderedListItems.push(`<li>${renderMarkdownInline(orderedMatch[2].trim())}</li>`)
      continue
    }

    const unorderedMatch = trimmed.match(/^[-*]\s+(.+)$/)
    if (unorderedMatch) {
      flushParagraph()
      flushOrderedList()
      unorderedListItems.push(`<li>${renderMarkdownInline(unorderedMatch[1].trim())}</li>`)
      continue
    }

    flushOrderedList()
    flushUnorderedList()
    paragraphLines.push(trimmed)
  }

  if (inCodeFence) {
    flushCodeFence()
  }
  flushParagraph()
  flushOrderedList()
  flushUnorderedList()

  return htmlParts.join('')
}

function formatDateTimeLabel(value: string | null | undefined) {
  if (!value) {
    return '尚未记录'
  }
  return value.replace('T', ' ').slice(5, 16)
}

function normalizeLiveRoomMediaUrl(value: string | null | undefined) {
  const trimmed = value?.trim()
  if (!trimmed || trimmed.startsWith('mock://')) {
    return ''
  }
  return trimmed
}

function resolveAvatar(src: string | null | undefined) {
  return resolveImageUrl(src || '', 'image')
}

const lessonProgressHint = computed(() => {
  if (!activeLesson.value) {
    return '选择一个课时开始学习。'
  }
  if (activeLesson.value.lessonType === 'LIVE' || activeLesson.value.courseType === 'LIVE') {
    return '直播课会解析课程对应直播间，并直接跳转到真实直播间查看状态。'
  }
  if (activeLesson.value.lessonType === 'TEXT') {
    return '滚动阅读会更新进度，离开页面前会自动保存。'
  }
  if (activeLesson.value.lessonType === 'EXTERNAL_VIDEO') {
    return 'H5 内嵌 B 站播放器，进度按停留时长估算，上限 95%，看完后请手动完成。'
  }
  if (isAliyunVodLesson.value) {
    // return '当前课时使用阿里云官方播放器，走 vid + playauth 鉴权，长视频播放更稳定。'
    return ''
  }
  if (isM3u8VideoLesson.value) {
    return '当前课时使用 HLS 播放，浏览器会分片加载，长视频拖动更稳定。'
  }
  return '播放器时间会自动同步，重新进入时恢复到上次位置。'
})

const overallProgressBarPercent = computed(() => {
  if (!catalog.value) {
    return 0
  }
  return Math.max(0, Math.min(100, catalog.value.overallProgressPercentDecimal ?? catalog.value.overallProgressPercent))
})

const overallProgressText = computed(() => formatOverallProgressPercent(overallProgressBarPercent.value))

const activeCoverageText = computed(() => {
  if (!activeLesson.value) {
    return '0%'
  }
  return formatPercentDecimal(activeLesson.value.progressPercentDecimal ?? activeLesson.value.progressPercent)
})

const activeCoverageBarPercent = computed(() => {
  if (!activeLesson.value) {
    return 0
  }
  return Math.max(0, Math.min(100, activeLesson.value.progressPercentDecimal ?? activeLesson.value.progressPercent))
})

const hasMorePublicNotes = computed(() => publicNotes.value.length < publicNotesTotal.value)
const canSubmitNote = computed(() => noteContent.value.trim().length > 0 && noteContent.value.trim().length <= 2000)
const canSeekNotes = computed(() => activeLesson.value?.lessonType === 'VIDEO')
const nativeMediaPlayerId = computed(() => `study-media-${activeLesson.value?.lessonId || 0}`)

const isLiveLesson = computed(() => {
  if (!activeLesson.value) {
    return false
  }
  return activeLesson.value.lessonType === 'LIVE' || activeLesson.value.courseType === 'LIVE'
})

const liveRoomStatusText = computed(() => {
  if (!liveRoomEntry.value) {
    return '直播课'
  }
  return ['未开始', '直播中', '已结束'][liveRoomEntry.value.liveStatus] || '直播课'
})

const liveRoomAccessText = computed(() => {
  if (!liveRoomEntry.value) {
    return '待同步'
  }
  if (liveRoomEntry.value.accessType === 'TEACHER_MEMBER') {
    return liveRoomEntry.value.canEnter ? '会员可进入' : '仅会员可进入'
  }
  return '公开直播'
})

const liveRoomTimeText = computed(() => {
  if (!liveRoomEntry.value) {
    return '待同步'
  }
  return `${formatDateTimeLabel(liveRoomEntry.value.startTime)} - ${liveRoomEntry.value.endTime ? formatDateTimeLabel(liveRoomEntry.value.endTime) : '待定'}`
})

const liveReplayStatusText = computed(() => {
  if (!liveRoomEntry.value) {
    return '未同步'
  }
  if (normalizeLiveRoomMediaUrl(liveRoomEntry.value.replayUrl)) {
    return '已有回放'
  }
  return liveRoomEntry.value.liveStatus === 2 ? '暂无回放' : '待生成'
})

const liveLessonStateDesc = computed(() => {
  if (!liveRoomEntry.value) {
    return '当前课时还没有解析到关联直播间。'
  }
  if (liveRoomEntry.value.liveStatus === 1) {
    return liveRoomEntry.value.canEnter
      ? '当前直播正在进行中，点击按钮可直接进入真实直播间。'
      : '当前直播正在进行中，但你的账号暂时还不具备进入权限。'
  }
  if (liveRoomEntry.value.liveStatus === 2) {
    return normalizeLiveRoomMediaUrl(liveRoomEntry.value.replayUrl)
      ? '直播已结束，直播间页会按真实回放地址展示后续动作。'
      : '直播已结束，但当前房间还没有配置真实回放地址。'
  }
  if (liveRoomEntry.value.reserved) {
    return '直播尚未开始，你已预约该场直播，开播后可直接进入。'
  }
  if (liveRoomEntry.value.canReserve) {
    return '直播尚未开始，当前场次支持预约，点击后进入直播间即可处理。'
  }
  return '直播尚未开始，可以先进入直播间查看开播时间和权限说明。'
})

const liveLessonActionText = computed(() => {
  if (!liveRoomEntry.value) {
    return '查看状态'
  }
  if (liveRoomEntry.value.liveStatus === 1) {
    return liveRoomEntry.value.canEnter ? '进入直播间' : '查看权限'
  }
  if (liveRoomEntry.value.liveStatus === 2) {
    return normalizeLiveRoomMediaUrl(liveRoomEntry.value.replayUrl) ? '查看回放' : '查看状态'
  }
  return liveRoomEntry.value.reserved ? '查看直播间' : liveRoomEntry.value.canReserve ? '预约直播' : '查看直播间'
})

const canGoNextLesson = computed(() => {
  if (!activeLesson.value) {
    return false
  }
  return activeLesson.value.progressPercent >= activeLesson.value.requiredCoveragePercent
})

const isExternalVideoLesson = computed(() => activeLesson.value?.lessonType === 'EXTERNAL_VIDEO')
const isAliyunVodLesson = computed(() => activeLesson.value?.lessonType === 'VIDEO' && Boolean(activeLesson.value?.vodVideoId))
const isH5VideoLesson = computed(() => activeLesson.value?.lessonType === 'VIDEO' && Boolean(activeLesson.value?.vodVideoId || activeLesson.value?.mediaUrl))
const isM3u8VideoLesson = computed(() => Boolean(activeLesson.value?.mediaUrl && isM3u8Url(activeLesson.value.mediaUrl)))
const aliyunPlayerFrameUrl = computed(() => {
  if (!activeLesson.value || !activeLesson.value.vodVideoId) {
    return ''
  }
  return `/static/aliplayer.html?${buildQueryString({
    lessonId: activeLesson.value.lessonId,
    courseId: activeLesson.value.courseId,
    apiBase: resolveApiBaseUrl(),
    v: '2026-05-01-subtitle-fallback',
  })}`
})

const currentLessonDurationText = computed(() => {
  if (!activeLesson.value) {
    return '选择课时开始学习'
  }
  if (activeLesson.value.lessonType === 'EXTERNAL_VIDEO') {
    return activeLesson.value.durationSec ? `参考时长 ${formatClockDuration(activeLesson.value.durationSec)}` : '外链嵌入播放'
  }
  return formatDuration(activeLesson.value.durationSec)
})

const embeddedExternalUrl = computed(() => {
  const url = activeLesson.value?.externalUrl?.trim()
  if (!url) {
    return ''
  }
  return url
})

const externalVideoSourceUrl = computed(() => {
  if (!activeLesson.value || activeLesson.value.lessonType !== 'EXTERNAL_VIDEO') {
    return ''
  }
  if (activeLesson.value.externalPlatform === 'BILIBILI' && activeLesson.value.externalRef) {
    return `https://www.bilibili.com/video/${activeLesson.value.externalRef}`
  }
  return activeLesson.value.externalUrl || ''
})

</script>

<style scoped lang="scss">
.study-page {
  min-height: 100vh;
  padding-bottom: 44rpx;
  position: relative;
}

.study-hero,
.study-progress-card,
.current-lesson-card,
.lesson-list-card,
.content-card,
.summary-card,
.notes-card {
  margin-top: 22rpx;
  padding: 28rpx;
  border-radius: 32rpx;
  border: 1rpx solid rgba(17, 24, 39, 0.08);
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 18rpx 56rpx rgba(15, 23, 42, 0.06);
}

.study-hero {
  display: flex;
  justify-content: space-between;
  gap: 24rpx;
  background:
    radial-gradient(circle at top right, rgba(10, 132, 255, 0.18), transparent 26%),
    rgba(255, 255, 255, 0.95);
}

.study-hero-main {
  flex: 1;
}

.study-hero-title {
  color: var(--wy-ink);
  font-size: 42rpx;
  font-weight: 900;
  line-height: 1.24;
}

.study-hero-meta,
.study-progress-head,
.study-progress-note,
.section-desc {
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.6;
}

.study-hero-meta {
  margin-top: 14rpx;
}

.study-hero-side {
  min-width: 150rpx;
  text-align: right;
}

.hero-progress-label {
  color: var(--wy-muted);
  font-size: 22rpx;
}

.hero-progress-value {
  margin-top: 10rpx;
  color: #0a84ff;
  font-size: 52rpx;
  font-weight: 900;
}

.study-progress-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.study-progress-track {
  overflow: hidden;
  height: 16rpx;
  margin-top: 18rpx;
  border-radius: 999rpx;
  background: rgba(17, 24, 39, 0.08);
}

.study-progress-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #111827, #0a84ff);
}

.study-progress-note {
  margin-top: 14rpx;
}

.lesson-status-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.lesson-status-pill {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(10, 132, 255, 0.12);
  color: #0a84ff;
  font-size: 23rpx;
  font-weight: 800;
}

.lesson-status-time {
  color: var(--wy-muted);
  font-size: 23rpx;
}

.current-lesson-title {
  margin-top: 20rpx;
  color: var(--wy-ink);
  font-size: 36rpx;
  font-weight: 900;
  line-height: 1.34;
  word-break: break-word;
}

.current-lesson-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 16rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.5;
}

.lesson-nav-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16rpx;
  margin-top: 24rpx;
}

.section-title {
  color: var(--wy-ink);
  font-size: 32rpx;
  font-weight: 800;
}

.nav-btn {
  width: 100%;
  min-height: 78rpx;
  padding: 0 22rpx;
  font-size: 24rpx;
  line-height: 78rpx;
}

.section-head {
  display: flex;
  align-items: start;
  justify-content: space-between;
  gap: 18rpx;
}

.section-head--notes {
  align-items: center;
}

.section-head--summary {
  align-items: center;
}

.notes-head-actions {
  display: flex;
  gap: 12rpx;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.compact-link-btn,
.compact-ghost-btn {
  min-width: 152rpx;
  min-height: 74rpx;
  padding: 0 24rpx;
  font-size: 24rpx;
  line-height: 74rpx;
}

.summary-panel {
  margin-top: 22rpx;
}

.summary-loading,
.summary-content {
  padding: 24rpx;
  border-radius: 24rpx;
  border: 1rpx solid rgba(10, 132, 255, 0.12);
  background:
    radial-gradient(circle at top right, rgba(10, 132, 255, 0.1), transparent 34%),
    #f8fbff;
}

.summary-loading-head {
  display: flex;
  align-items: center;
  gap: 12rpx;
  color: #0a84ff;
  font-size: 24rpx;
  font-weight: 700;
}

.summary-loading-spinner {
  width: 28rpx;
  height: 28rpx;
  border-radius: 50%;
  border: 3rpx solid rgba(10, 132, 255, 0.22);
  border-top-color: #0a84ff;
  animation: summary-spin 800ms linear infinite;
}

.summary-skeleton-line {
  height: 20rpx;
  margin-top: 14rpx;
  border-radius: 999rpx;
  background: linear-gradient(90deg, rgba(148, 163, 184, 0.2), rgba(226, 232, 240, 0.86), rgba(148, 163, 184, 0.2));
  background-size: 300% 100%;
  animation: summary-shimmer 1300ms ease-in-out infinite;
}

.summary-skeleton-line--lg {
  margin-top: 20rpx;
  width: 96%;
}

.summary-skeleton-line--sm {
  width: 62%;
}

.summary-content-meta {
  color: var(--wy-muted);
  font-size: 22rpx;
}

.summary-content-text {
  margin-top: 16rpx;
  color: var(--wy-ink);
  font-size: 26rpx;
  line-height: 1.8;
  word-break: break-word;
}

.summary-markdown :deep(h1),
.summary-markdown :deep(h2),
.summary-markdown :deep(h3),
.summary-markdown :deep(h4),
.summary-markdown :deep(h5),
.summary-markdown :deep(h6) {
  margin: 18rpx 0 10rpx;
  color: var(--wy-ink);
  font-weight: 900;
  line-height: 1.4;
}

.summary-markdown :deep(h1) {
  font-size: 34rpx;
}

.summary-markdown :deep(h2) {
  font-size: 30rpx;
}

.summary-markdown :deep(h3) {
  font-size: 28rpx;
}

.summary-markdown :deep(p) {
  margin: 0 0 14rpx;
  color: var(--wy-ink);
  font-size: 26rpx;
  line-height: 1.8;
}

.summary-markdown :deep(ol),
.summary-markdown :deep(ul) {
  margin: 8rpx 0 14rpx;
  padding-left: 36rpx;
}

.summary-markdown :deep(li) {
  margin-bottom: 10rpx;
  color: var(--wy-ink);
  font-size: 26rpx;
  line-height: 1.8;
}

.summary-markdown :deep(strong) {
  font-weight: 800;
}

.summary-markdown :deep(code) {
  padding: 2rpx 8rpx;
  border-radius: 10rpx;
  background: rgba(15, 23, 42, 0.08);
  color: #0f172a;
  font-size: 24rpx;
}

.summary-markdown :deep(pre) {
  margin: 10rpx 0 14rpx;
  padding: 18rpx;
  border-radius: 16rpx;
  background: #0f172a;
}

.summary-markdown :deep(pre code) {
  padding: 0;
  border-radius: 0;
  background: transparent;
  color: #e2e8f0;
  font-size: 23rpx;
  white-space: pre-wrap;
}

@media (max-width: 420px) {
  .summary-markdown :deep(h1) {
    font-size: 32rpx;
  }

  .summary-markdown :deep(h2) {
    font-size: 28rpx;
  }
}

@keyframes summary-spin {
  to {
    transform: rotate(360deg);
  }
}

@keyframes summary-shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0% 50%;
  }
}

.tab-row {
  display: flex;
  gap: 12rpx;
  margin-top: 22rpx;
  padding: 8rpx;
  border-radius: 999rpx;
  background: #f5f7fb;
}

.tab-btn {
  flex: 1;
  min-height: 72rpx;
  border-radius: 999rpx;
  background: transparent;
  color: var(--wy-muted);
  font-size: 25rpx;
  font-weight: 700;
  line-height: 72rpx;
}

.tab-btn--active {
  background: #fff;
  color: #0a84ff;
  box-shadow: 0 10rpx 24rpx rgba(10, 132, 255, 0.12);
}

.notes-panel {
  margin-top: 22rpx;
}

.notes-panel-body,
.notes-group,
.note-list {
  display: flex;
  flex-direction: column;
}

.notes-panel-body {
  gap: 24rpx;
}

.notes-group {
  gap: 18rpx;
}

.notes-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.notes-group-title {
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 800;
}

.notes-group-count {
  color: var(--wy-muted);
  font-size: 23rpx;
}

.note-list {
  gap: 18rpx;
}

.note-item {
  padding: 24rpx;
  border-radius: 28rpx;
  background: #f8fafc;
  border: 1rpx solid rgba(17, 24, 39, 0.06);
}

.note-item--mine {
  background:
    radial-gradient(circle at top right, rgba(10, 132, 255, 0.12), transparent 28%),
    #f8fbff;
}

.note-item--mine-group {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.note-item--public {
  padding: 22rpx 24rpx;
  border-radius: 24rpx;
  background: #fff;
  border: 1rpx solid rgba(148, 163, 184, 0.18);
  box-shadow: 0 10rpx 26rpx rgba(15, 23, 42, 0.04);
}

.note-item-head,
.note-actions,
.note-author,
.note-author-sub,
.mine-note-entry-head,
.mine-note-list,
.mine-note-entry {
  display: flex;
}

.note-item-head {
  align-items: start;
  justify-content: space-between;
  gap: 16rpx;
}

.note-author {
  flex: 1;
  min-width: 0;
  gap: 14rpx;
}

.note-avatar {
  width: 72rpx;
  height: 72rpx;
  border-radius: 50%;
  background: #e2e8f0;
  flex-shrink: 0;
}

.note-author-meta {
  min-width: 0;
  flex: 1;
}

.note-author-name {
  color: var(--wy-ink);
  font-size: 27rpx;
  font-weight: 700;
}

.note-author-sub {
  gap: 12rpx;
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
  flex-wrap: wrap;
}

.note-author-sub--entry {
  margin-top: 0;
}

.note-visibility {
  flex-shrink: 0;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(10, 132, 255, 0.12);
  color: #0a84ff;
  font-size: 22rpx;
  font-weight: 700;
}

.note-visibility--private {
  background: rgba(71, 85, 105, 0.12);
  color: #475569;
}

.note-visibility--public {
  background: rgba(226, 232, 240, 0.76);
  color: #475569;
}

.note-content {
  margin-top: 18rpx;
  color: var(--wy-ink);
  font-size: 27rpx;
  line-height: 1.75;
  white-space: pre-wrap;
}

.note-content--public {
  margin-top: 16rpx;
  font-size: 26rpx;
  line-height: 1.82;
}

.mine-note-list,
.mine-note-entry {
  flex-direction: column;
}

.mine-note-list {
  gap: 20rpx;
}

.mine-note-entry {
  padding-top: 20rpx;
  border-top: 1rpx solid rgba(148, 163, 184, 0.16);
}

.mine-note-entry:first-child {
  padding-top: 0;
  border-top: 0;
}

.mine-note-entry-head {
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.mine-note-time {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 800;
  line-height: 1.2;
}

.note-actions {
  gap: 12rpx;
  margin-top: 20rpx;
  flex-wrap: wrap;
}

.note-actions--public {
  margin-top: 18rpx;
  justify-content: flex-start;
}

.note-action-btn,
.notes-more-btn {
  min-height: 70rpx;
  padding: 0 22rpx;
  font-size: 23rpx;
  line-height: 70rpx;
}

.note-action-btn--danger {
  color: #d9480f;
}

.notes-more-btn {
  width: 100%;
}

.note-list--public {
  gap: 14rpx;
}

.note-empty,
.tab-placeholder {
  padding: 48rpx 28rpx;
  border-radius: 26rpx;
  background: #f8fafc;
  text-align: center;
}

.note-empty-title,
.tab-placeholder-title {
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 800;
}

.note-empty-desc,
.tab-placeholder-desc {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.7;
}

.comments-panel,
.comments-panel-body,
.comment-list {
  display: flex;
  flex-direction: column;
}

.comments-panel {
  margin-top: 22rpx;
}

.comments-panel-body {
  gap: 18rpx;
}

.comments-summary-card,
.comments-score-card,
.comment-form-card,
.comment-mine-card,
.comment-item {
  padding: 24rpx;
  border-radius: 26rpx;
  background: #f8fafc;
  border: 1rpx solid rgba(17, 24, 39, 0.06);
}

.comments-summary-card,
.comments-score-card,
.comment-form-stars,
.comment-form-actions,
.comment-mine-head,
.comment-item-head {
  display: flex;
}

.comments-summary-card,
.comments-score-card,
.comment-item-head {
  justify-content: space-between;
  gap: 18rpx;
}

.comments-summary-title,
.comment-form-title,
.comment-mine-title,
.comment-item-name {
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 800;
}

.comments-summary-desc,
.comments-score-label,
.comments-score-side,
.comment-item-date,
.comment-item-content {
  color: var(--wy-muted);
  font-size: 23rpx;
  line-height: 1.6;
}

.comments-summary-desc {
  margin-top: 10rpx;
}

.comments-score-main {
  display: flex;
  flex-direction: column;
}

.comments-score-value {
  color: var(--wy-ink);
  font-size: 58rpx;
  font-weight: 900;
  line-height: 1;
}

.comments-score-label {
  margin-top: 8rpx;
}

.comments-score-side {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 10rpx;
  text-align: right;
}

.comment-form-stars,
.comment-form-actions {
  align-items: center;
  gap: 10rpx;
}

.comment-form-stars {
  margin-top: 18rpx;
}

.comment-form-star,
.comment-mine-stars,
.comment-item-stars {
  color: #ffb35f;
}

.comment-form-star {
  font-size: 42rpx;
}

.comment-form-star--active {
  color: #ff9b2f;
}

.comment-form-label {
  margin-left: 8rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
}

.comment-form-tags,
.comment-mine-tags,
.comment-item-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 18rpx;
}

.comment-form-tag,
.comment-mine-tag,
.comment-item-tag {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
}

.comment-form-tag {
  border: 1rpx solid rgba(17, 24, 39, 0.08);
  background: #fff;
  color: var(--wy-muted);
}

.comment-form-tag--active,
.comment-mine-tag,
.comment-item-tag {
  background: rgba(10, 132, 255, 0.1);
  color: #0a84ff;
}

.comment-form-textarea {
  width: 100%;
  min-height: 160rpx;
  margin-top: 18rpx;
  padding: 22rpx;
  border-radius: 22rpx;
  background: #fff;
  color: var(--wy-ink);
  font-size: 27rpx;
  line-height: 1.7;
  box-sizing: border-box;
}

.comment-form-actions {
  justify-content: flex-end;
  margin-top: 18rpx;
}

.comment-mine-stars {
  font-size: 24rpx;
}

.comment-mine-content,
.comment-item-content {
  margin-top: 14rpx;
  white-space: pre-wrap;
}

.comment-list {
  gap: 14rpx;
}

.comment-item-date {
  margin-top: 12rpx;
}

.lesson-scroll {
  margin-top: 22rpx;
  white-space: nowrap;
}

.lesson-chip-row {
  display: inline-flex;
  gap: 14rpx;
  padding-bottom: 10rpx;
}

.lesson-chip {
  display: flex;
  align-items: center;
  gap: 14rpx;
  width: 360rpx;
  padding: 18rpx 20rpx;
  border-radius: 24rpx;
  background: #f8fafc;
  transition: transform 180ms ease, box-shadow 180ms ease, background 180ms ease;
}

.lesson-chip--active {
  background: linear-gradient(135deg, rgba(10, 132, 255, 0.16), rgba(10, 132, 255, 0.06));
  box-shadow: 0 12rpx 28rpx rgba(10, 132, 255, 0.12);
}

.lesson-chip--locked {
  opacity: 0.58;
}

.lesson-chip-main {
  flex: 1;
  min-width: 0;
}

.lesson-chip-title {
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 700;
  white-space: normal;
  line-height: 1.35;
}

.lesson-chip-meta {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.lesson-content {
  margin-top: 24rpx;
}

.media-player {
  width: 100%;
  height: 420rpx;
  border-radius: 26rpx;
  background: #0f172a;
}

.media-player--audio {
  height: 180rpx;
}

.h5-video-shell {
  border-radius: 28rpx;
}

.aliplayer-host,
.aliplayer-frame {
  overflow: hidden;
  position: relative;
}

.aliplayer-host :deep(.prism-player) {
  width: 100% !important;
  height: 100% !important;
  background: #0f172a;
}

.playback-rate-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-top: 20rpx;
  flex-wrap: wrap;
}

.playback-rate-label {
  color: var(--wy-muted);
  font-size: 24rpx;
  font-weight: 700;
}

.playback-rate-list {
  display: flex;
  gap: 12rpx;
  flex-wrap: wrap;
}

.playback-rate-btn {
  min-width: 96rpx;
  min-height: 64rpx;
  padding: 0 18rpx;
  border-radius: 999rpx;
  border: 1rpx solid rgba(17, 24, 39, 0.1);
  background: #fff;
  color: var(--wy-ink);
  font-size: 22rpx;
  line-height: 64rpx;
}

.playback-rate-btn--active {
  border-color: rgba(10, 132, 255, 0.2);
  background: rgba(10, 132, 255, 0.1);
  color: #0a84ff;
}

.player-status {
  margin-top: 16rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
  line-height: 1.6;
}

.player-status--error {
  color: #d9480f;
}

.player-debug-mark {
  margin-top: 12rpx;
  color: #0a84ff;
  font-size: 22rpx;
  font-weight: 700;
  line-height: 1.5;
}

.player-debug-subtitle {
  margin-top: 8rpx;
  color: #16a34a;
  font-size: 22rpx;
  line-height: 1.5;
}

.live-placeholder {
  border-radius: 30rpx;
}

.live-badge {
  display: inline-flex;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.14);
  color: #ffd7d7;
  font-size: 23rpx;
  font-weight: 800;
}

.live-title {
  margin-top: 24rpx;
  font-size: 38rpx;
  font-weight: 900;
  line-height: 1.34;
}

.live-desc {
  margin-top: 16rpx;
  color: rgba(255, 255, 255, 0.72);
  font-size: 25rpx;
  line-height: 1.7;
}

.live-status-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16rpx;
  margin-top: 28rpx;
}

.live-status-item {
  padding: 20rpx;
  border-radius: 22rpx;
  background: rgba(255, 255, 255, 0.1);
}

.live-status-item text {
  display: block;
}

.live-status-item text:first-child {
  color: rgba(255, 255, 255, 0.58);
  font-size: 22rpx;
}

.live-status-item text:last-child {
  margin-top: 10rpx;
  color: #fff;
  font-size: 28rpx;
  font-weight: 800;
}

.live-action-btn {
  margin-top: 28rpx;
}

.live-linked-card {
  padding: 34rpx;
  border-radius: 30rpx;
  background:
    radial-gradient(circle at 90% 0%, rgba(255, 59, 48, 0.16), transparent 28%),
    linear-gradient(145deg, #111827, #253044);
  color: #fff;
}

.live-action-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16rpx;
  margin-top: 28rpx;
}

.live-action-btn {
  width: 100%;
  margin-top: 0;
}

.live-action-btn--secondary {
  background: rgba(255, 255, 255, 0.14);
  color: #fff;
  border-color: rgba(255, 255, 255, 0.2);
}

.live-action-row .live-action-btn:last-child {
  background: rgba(255, 255, 255, 0.22);
  color: #fff;
}

.external-video-card {
  padding: 28rpx;
  border-radius: 28rpx;
  background:
    radial-gradient(circle at top right, rgba(0, 174, 236, 0.14), transparent 28%),
    #f8fbff;
  border: 1rpx solid rgba(0, 174, 236, 0.12);
}

.external-video-head {
  display: flex;
  justify-content: space-between;
  gap: 18rpx;
  align-items: start;
}

.external-video-badge {
  flex-shrink: 0;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(0, 174, 236, 0.12);
  color: #0c7aa7;
  font-size: 23rpx;
  font-weight: 800;
}

.external-video-note {
  color: var(--wy-muted);
  font-size: 23rpx;
  line-height: 1.6;
  text-align: right;
}

.external-video-frame {
  width: 100%;
  height: 420rpx;
  margin-top: 22rpx;
  border: 0;
  border-radius: 24rpx;
  background: #111827;
}

.external-video-fallback {
  margin-top: 22rpx;
}

.external-video-toolbar {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16rpx;
  margin-top: 22rpx;
}

.external-video-btn {
  width: 100%;
  min-height: 78rpx;
  font-size: 24rpx;
  line-height: 78rpx;
}

.lesson-rich-scroll {
  height: 720rpx;
  padding: 26rpx;
  border-radius: 26rpx;
  background: #f8fafc;
}

.lesson-rich-text {
  color: var(--wy-ink);
  font-size: 28rpx;
  line-height: 1.82;
}

.empty-content {
  padding: 60rpx 28rpx;
  border-radius: 26rpx;
  background: #f8fafc;
  text-align: center;
}

.empty-content-title {
  color: var(--wy-ink);
  font-size: 32rpx;
  font-weight: 800;
}

.empty-content-desc {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.65;
}

.lesson-foot {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 180rpx;
  gap: 14rpx;
  margin-top: 24rpx;
  align-items: stretch;
}

.lesson-foot-progress {
  padding: 22rpx 24rpx;
  border-radius: 22rpx;
  background: #f8fafc;
}

.lesson-foot-progress-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20rpx;
}

.lesson-foot-progress-track {
  margin-top: 16rpx;
  height: 14rpx;
  border-radius: 999rpx;
  background: #dbe4f0;
  overflow: hidden;
}

.lesson-foot-progress-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #60a5fa 0%, #2563eb 100%);
}

.lesson-foot-item {
  padding: 22rpx 20rpx;
  border-radius: 22rpx;
  background: #f8fafc;
}

.lesson-foot-label {
  display: block;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.lesson-foot-value {
  display: block;
  margin-top: 10rpx;
  color: var(--wy-ink);
  font-size: 26rpx;
  font-weight: 700;
  line-height: 1.4;
}

.note-editor-mask {
  position: fixed;
  inset: 0;
  z-index: 91;
  display: flex;
  align-items: flex-end;
  background: rgba(15, 23, 42, 0.5);
}

.note-editor-sheet {
  width: 100%;
  padding: 34rpx 28rpx calc(34rpx + env(safe-area-inset-bottom));
  border-radius: 34rpx 34rpx 0 0;
  background:
    radial-gradient(circle at top right, rgba(10, 132, 255, 0.18), transparent 34%),
    #fff;
  box-shadow: 0 -20rpx 60rpx rgba(15, 23, 42, 0.16);
}

.note-editor-title {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.note-editor-subtitle {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
  line-height: 1.6;
}

.note-editor-textarea {
  width: 100%;
  height: 260rpx;
  margin-top: 24rpx;
  padding: 24rpx;
  border-radius: 24rpx;
  background: #f8fafc;
  color: var(--wy-ink);
  font-size: 28rpx;
  line-height: 1.7;
  box-sizing: border-box;
}

.note-editor-meta,
.note-public-switch,
.note-editor-actions {
  display: flex;
  align-items: center;
}

.note-editor-meta {
  justify-content: space-between;
  gap: 16rpx;
  margin-top: 18rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
}

.note-public-switch {
  gap: 14rpx;
}

.note-editor-actions {
  gap: 14rpx;
  margin-top: 26rpx;
}

.unlock-modal-mask {
  position: fixed;
  inset: 0;
  z-index: 90;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 36rpx;
  background: rgba(15, 23, 42, 0.48);
  backdrop-filter: blur(10rpx);
}

.unlock-modal {
  position: relative;
  width: 100%;
  max-width: 620rpx;
  padding: 42rpx 34rpx 32rpx;
  border-radius: 36rpx;
  overflow: hidden;
  background:
    radial-gradient(circle at top right, rgba(10, 132, 255, 0.22), transparent 34%),
    linear-gradient(180deg, rgba(255, 255, 255, 0.98), rgba(247, 250, 255, 0.98));
  box-shadow: 0 32rpx 90rpx rgba(15, 23, 42, 0.22);
}

.unlock-modal-glow {
  position: absolute;
  top: -72rpx;
  right: -48rpx;
  width: 220rpx;
  height: 220rpx;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(10, 132, 255, 0.18), rgba(10, 132, 255, 0));
}

.unlock-modal-badge {
  position: relative;
  display: inline-flex;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: rgba(10, 132, 255, 0.12);
  color: #0a84ff;
  font-size: 22rpx;
  font-weight: 800;
}

.unlock-modal-title {
  position: relative;
  margin-top: 22rpx;
  color: var(--wy-ink);
  font-size: 40rpx;
  font-weight: 900;
  line-height: 1.3;
}

.unlock-modal-desc {
  position: relative;
  margin-top: 16rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
  line-height: 1.7;
}

.unlock-modal-card {
  position: relative;
  display: flex;
  align-items: center;
  gap: 18rpx;
  margin-top: 26rpx;
  padding: 24rpx;
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.76);
  border: 1rpx solid rgba(10, 132, 255, 0.1);
}

.unlock-modal-main {
  min-width: 0;
  flex: 1;
}

.unlock-modal-lesson {
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 800;
  line-height: 1.4;
  word-break: break-word;
}

.unlock-modal-meta {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
  line-height: 1.5;
}

.unlock-modal-actions {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16rpx;
  margin-top: 30rpx;
}

.unlock-modal-btn {
  min-height: 82rpx;
  border-radius: 999rpx;
  font-size: 26rpx;
  font-weight: 800;
  line-height: 82rpx;
}

.unlock-modal-btn--ghost {
  background: rgba(148, 163, 184, 0.12);
  color: var(--wy-ink);
}

.unlock-modal-btn--primary {
  background: linear-gradient(135deg, #0a84ff, #2b5fff);
  color: #fff;
  box-shadow: 0 18rpx 34rpx rgba(43, 95, 255, 0.24);
}
</style>
