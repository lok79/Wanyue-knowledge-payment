package com.wanyue.common.service;

import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.CourseOverviewRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.InteractionRepository;
import com.wanyue.common.db.LiveRoomRecord;
import com.wanyue.common.db.LiveRepository;
import com.wanyue.common.db.M09Repository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.CourseDtos;
import com.wanyue.common.dto.M09Dtos;
import com.wanyue.common.dto.TeacherHubDtos;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TeacherHubService {
    private static final int SHOWCASE_COURSE_LIMIT = 6;
    private static final int SHOWCASE_LIVE_LIMIT = 6;
    private static final int SHOWCASE_DYNAMIC_LIMIT = 8;
    private static final int DISCOVERY_TEACHER_LIMIT = 4;
    private static final int FOLLOWED_FEED_LIMIT = 8;
    private static final int FOLLOWED_TEACHER_SCAN_LIMIT = 10;
    private static final int LIVE_STATS_SCAN_LIMIT = 12;

    private final UserRepository userRepository;
    private final M09Repository m09Repository;
    private final CourseRepository courseRepository;
    private final LiveRepository liveRepository;
    private final InteractionRepository interactionRepository;

    public TeacherHubService(
            UserRepository userRepository,
            M09Repository m09Repository,
            CourseRepository courseRepository,
            LiveRepository liveRepository,
            InteractionRepository interactionRepository
    ) {
        this.userRepository = userRepository;
        this.m09Repository = m09Repository;
        this.courseRepository = courseRepository;
        this.liveRepository = liveRepository;
        this.interactionRepository = interactionRepository;
    }

    public TeacherHubDtos.TeacherShowcaseResponse getShowcase(long teacherId, Long viewerUserId) {
        UserRecord teacher = requireActiveUser(teacherId);
        List<CourseOverviewRecord> courses = courseRepository.findPublishedCoursesByTeacher(teacherId, null, 0, SHOWCASE_COURSE_LIMIT);
        List<LiveRoomRecord> liveRooms = liveRepository.findVisibleRoomsByTeacher(teacherId, viewerUserId, SHOWCASE_LIVE_LIMIT);
        TeacherHubDtos.TeacherCard teacherCard = buildTeacherCard(teacher, viewerUserId, courses, liveRooms);
        List<CourseDtos.CourseCard> courseCards = courses.stream()
                .map(course -> toCourseCard(course, viewerUserId))
                .toList();
        List<TeacherHubDtos.TeacherLiveCalendarItem> liveCalendar = liveRooms.stream()
                .map(room -> toLiveCalendarItem(room, viewerUserId))
                .toList();
        List<TeacherHubDtos.TeacherDynamicItem> dynamics = buildDynamics(teacher, courses, liveRooms, SHOWCASE_DYNAMIC_LIMIT, false);
        return new TeacherHubDtos.TeacherShowcaseResponse(teacherCard, courseCards, liveCalendar, dynamics);
    }

    public TeacherHubDtos.TeacherDiscoveryResponse getDiscovery(Long viewerUserId) {
        return new TeacherHubDtos.TeacherDiscoveryResponse(
                buildRecommendedTeachers(viewerUserId),
                viewerUserId == null ? List.of() : buildFollowingFeed(viewerUserId)
        );
    }

    private List<TeacherHubDtos.TeacherCard> buildRecommendedTeachers(Long viewerUserId) {
        Map<Long, CourseOverviewRecord> candidates = new LinkedHashMap<>();
        courseRepository.findHomeHotCourses(8).forEach(course -> candidates.putIfAbsent(course.teacherId(), course));
        courseRepository.findHomeNewestCourses(8).forEach(course -> candidates.putIfAbsent(course.teacherId(), course));

        List<TeacherHubDtos.TeacherCard> result = new ArrayList<>();
        for (Map.Entry<Long, CourseOverviewRecord> entry : candidates.entrySet()) {
            UserRecord teacher = findActiveUserOrNull(entry.getKey());
            if (teacher == null) {
                continue;
            }
            List<CourseOverviewRecord> teacherCourses = courseRepository.findPublishedCoursesByTeacher(entry.getKey(), null, 0, 2);
            if (teacherCourses.isEmpty()) {
                teacherCourses = List.of(entry.getValue());
            }
            List<LiveRoomRecord> liveRooms = liveRepository.findVisibleRoomsByTeacher(entry.getKey(), viewerUserId, 2);
            result.add(buildTeacherCard(teacher, viewerUserId, teacherCourses, liveRooms));
            if (result.size() >= DISCOVERY_TEACHER_LIMIT) {
                break;
            }
        }
        return result;
    }

    private List<TeacherHubDtos.TeacherDynamicItem> buildFollowingFeed(long viewerUserId) {
        List<Long> teacherIds = interactionRepository.findFollowedTeacherIds(viewerUserId, FOLLOWED_TEACHER_SCAN_LIMIT);
        List<TeacherHubDtos.TeacherDynamicItem> items = new ArrayList<>();
        for (Long teacherId : teacherIds) {
            UserRecord teacher = findActiveUserOrNull(teacherId);
            if (teacher == null) {
                continue;
            }
            List<CourseOverviewRecord> courses = courseRepository.findPublishedCoursesByTeacher(teacherId, null, 0, 2);
            List<LiveRoomRecord> liveRooms = liveRepository.findVisibleRoomsByTeacher(teacherId, viewerUserId, 3).stream()
                    .filter(room -> room.liveStatus() == 0 || room.liveStatus() == 1)
                    .toList();
            items.addAll(buildDynamics(teacher, courses, liveRooms, FOLLOWED_FEED_LIMIT, true));
        }
        return items.stream()
                .sorted(Comparator.comparing(TeacherHubDtos.TeacherDynamicItem::happenedAt, Comparator.nullsLast(LocalDateTime::compareTo)).reversed())
                .limit(FOLLOWED_FEED_LIMIT)
                .toList();
    }

    private List<TeacherHubDtos.TeacherDynamicItem> buildDynamics(
            UserRecord teacher,
            List<CourseOverviewRecord> courses,
            List<LiveRoomRecord> liveRooms,
            int limit,
            boolean onlyCurrentAndUpcomingLives
    ) {
        TeacherIdentity identity = buildTeacherIdentity(teacher);
        List<TeacherHubDtos.TeacherDynamicItem> items = new ArrayList<>();
        for (CourseOverviewRecord course : courses) {
            LocalDateTime happenedAt = course.publishAt() != null ? course.publishAt() : course.updatedAt();
            items.add(new TeacherHubDtos.TeacherDynamicItem(
                    "course-" + course.id(),
                    "COURSE",
                    teacher.id(),
                    identity.displayName(),
                    identity.avatarUrl(),
                    course.title(),
                    "新课已上架，适合直接加入学习计划或先收藏后持续关注。",
                    course.hot() ? "热门课程" : "新课上架",
                    course.id(),
                    null,
                    course.coverUrl(),
                    happenedAt
            ));
        }
        for (LiveRoomRecord room : liveRooms) {
            if (onlyCurrentAndUpcomingLives && room.liveStatus() == 2) {
                continue;
            }
            LocalDateTime happenedAt = room.liveStatus() == 1
                    ? (room.actualStartTime() != null ? room.actualStartTime() : room.updatedAt())
                    : room.startTime();
            items.add(new TeacherHubDtos.TeacherDynamicItem(
                    "live-" + room.id(),
                    "LIVE",
                    teacher.id(),
                    identity.displayName(),
                    identity.avatarUrl(),
                    room.title(),
                    room.liveStatus() == 1
                            ? "直播正在进行中，可以直接进入直播间继续互动。"
                            : room.liveStatus() == 0
                            ? "新的直播场次已经排上日程，提前预约后更容易被拉回来看。"
                            : "最近一场直播已结束，可回到讲师主页继续关注后续安排。",
                    room.liveStatus() == 1 ? "正在直播" : room.liveStatus() == 0 ? "直播预告" : "最近直播",
                    room.courseId(),
                    room.id(),
                    room.coverUrl(),
                    happenedAt
            ));
        }
        return items.stream()
                .filter(item -> item.happenedAt() != null)
                .sorted(Comparator.comparing(TeacherHubDtos.TeacherDynamicItem::happenedAt).reversed())
                .limit(limit)
                .toList();
    }

    private TeacherHubDtos.TeacherCard buildTeacherCard(
            UserRecord teacher,
            Long viewerUserId,
            List<CourseOverviewRecord> courses,
            List<LiveRoomRecord> liveRooms
    ) {
        TeacherIdentity identity = buildTeacherIdentity(teacher);
        List<LiveRoomRecord> liveRoomsForStats = liveRooms.size() >= LIVE_STATS_SCAN_LIMIT
                ? liveRooms
                : liveRepository.findVisibleRoomsByTeacher(teacher.id(), viewerUserId, LIVE_STATS_SCAN_LIMIT);
        String headline = !identity.intro().isBlank()
                ? identity.intro()
                : !courses.isEmpty()
                ? "主讲《" + courses.get(0).title() + "》"
                : !liveRoomsForStats.isEmpty()
                ? "最近有 " + liveRoomsForStats.size() + " 场直播安排"
                : "持续更新课程与直播内容";
        return new TeacherHubDtos.TeacherCard(
                teacher.id(),
                identity.displayName(),
                identity.avatarUrl(),
                identity.intro(),
                identity.tags(),
                viewerUserId != null && interactionRepository.isFollowActive(viewerUserId, teacher.id()),
                interactionRepository.countFollowers(teacher.id()),
                courseRepository.countPublishedCoursesByTeacher(teacher.id(), null),
                m09Repository.countTeacherPaidStudents(teacher.id()),
                liveRoomsForStats.stream().filter(room -> room.liveStatus() == 1).count(),
                liveRoomsForStats.stream().filter(room -> room.liveStatus() == 0).count(),
                headline
        );
    }

    private TeacherHubDtos.TeacherLiveCalendarItem toLiveCalendarItem(LiveRoomRecord room, Long viewerUserId) {
        boolean reserved = viewerUserId != null && liveRepository.isRoomReserved(room.id(), viewerUserId);
        boolean canReserve = viewerUserId != null && room.liveStatus() == 0;
        boolean canEnter = room.liveStatus() == 1;
        return new TeacherHubDtos.TeacherLiveCalendarItem(
                room.id(),
                room.courseId(),
                room.teacherId(),
                room.title(),
                room.coverUrl(),
                room.summary(),
                room.accessType(),
                room.courseTitle(),
                room.startTime(),
                room.endTime(),
                room.liveStatus(),
                room.reservationCount(),
                reserved,
                canReserve,
                canEnter
        );
    }

    private CourseDtos.CourseCard toCourseCard(CourseOverviewRecord record, Long viewerUserId) {
        boolean owned = record.priceCent() <= 0
                || "FREE".equalsIgnoreCase(record.payType())
                || (viewerUserId != null && courseRepository.hasCourseAccess(viewerUserId, record.id()));
        return new CourseDtos.CourseCard(
                record.id(),
                record.teacherId(),
                record.title(),
                record.coverUrl(),
                record.courseType(),
                record.contentForm(),
                record.priceCent(),
                record.payType(),
                record.trialEnabled(),
                record.hot(),
                record.buyCount(),
                record.avgRating(),
                record.reviewCount(),
                record.lessonCount(),
                owned,
                record.teacherName(),
                record.categoryName(),
                record.publishAt()
        );
    }

    private TeacherIdentity buildTeacherIdentity(UserRecord teacher) {
        M09Dtos.TeacherProfileResponse profile = m09Repository.findTeacherProfile(teacher.id()).orElse(null);
        String displayName = profile != null && profile.displayName() != null && !profile.displayName().isBlank()
                ? profile.displayName().trim()
                : teacher.nickname();
        String avatarUrl = profile != null && profile.avatarUrl() != null && !profile.avatarUrl().isBlank()
                ? profile.avatarUrl().trim()
                : teacher.avatar();
        String intro = profile != null && profile.intro() != null ? profile.intro().trim() : "";
        List<String> tags = splitTags(profile == null ? null : profile.tags());
        return new TeacherIdentity(displayName, avatarUrl, intro, tags);
    }

    private List<String> splitTags(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split("[,，\\n]"))
                .map(String::trim)
                .filter(item -> !item.isBlank())
                .distinct()
                .limit(6)
                .toList();
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "讲师不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "该讲师账号暂不可查看");
        }
        return user;
    }

    private UserRecord findActiveUserOrNull(long userId) {
        return userRepository.findById(userId)
                .filter(user -> user.status() == 1)
                .orElse(null);
    }

    private record TeacherIdentity(
            String displayName,
            String avatarUrl,
            String intro,
            List<String> tags
    ) {
    }
}
