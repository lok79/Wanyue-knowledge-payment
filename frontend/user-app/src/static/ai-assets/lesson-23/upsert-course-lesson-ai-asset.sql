insert into course_lesson_ai_asset (
    lesson_id,
    transcript_status,
    transcript_provider,
    source_media_url,
    transcript_task_id,
    transcript_json_url,
    subtitle_srt_url,
    subtitle_vtt_url,
    ai_summary,
    summary_model,
    transcript_generated_at,
    summary_generated_at,
    created_at,
    updated_at
) values (
    23,
    'SUCCESS',
    'BAILIAN_PARAFORMER',
    'http://vod.lok779.icu/customerTrans/3402665c766f0c542090384c80e0b9cd/1e1b85d6-19db4570282-0005-5dd3-3ab-79667.mp4',
    '',
    '/static/ai-assets/lesson-23/transcript.raw.json',
    '/static/ai-assets/lesson-23/lesson.srt',
    '/static/ai-assets/lesson-23/lesson.vtt',
    '# 课时总结

## 本节概览
本节课围绕“MySQL的事务原理”展开，介绍了事务的基本概念、ACID特性、日志机制（如redo日志）、隔离级别（如可重复读、读已提交）以及多版本并发控制（MVCC）等内容。课程还涉及事务的实现机制和优化策略。

## 核心要点
1. 事务具有四大特性：原子性、一致性、隔离性和持久性（ACID）。
2. 事务的实现依赖于日志机制，如redo日志用于保证数据的一致性和恢复能力。
3. 隔离级别决定了事务在并发操作中的行为，常见的包括可重复读和读已提交。
4. 多版本并发控制（MVCC）通过版本链管理数据的可见性，避免了读写冲突。
5. 可重复读隔离级别确保同一事务中多次查询结果一致，而读已提交则返回最新已提交的数据。
6. 事务的提交通过redo日志实现，即使数据库重启也能保证数据持久化。
7. 数据库通过锁机制（如共享锁、排他锁）来处理并发操作中的数据冲突。
8. 隔离级别与事务机制需根据业务需求合理选择，以平衡性能与一致性。
9. 在可重复读隔离级别下，即使数据已被更新，事务仍会读取到旧数据。
10. 事务的优化策略包括拆分事务、减少事务范围、避免长事务等。

## 方法步骤
原文未明确给出完整步骤

## 关键术语
- ACID
- redo日志
- 可重复读（RR）
- 读已提交（RC）
- MVCC（多版本并发控制）
- 隔离级别
- 事务
- 锁机制
- 版本链
- 原子性
- 一致性
- 持久性
- 隔离性

## 可复习问题
1. 事务的ACID特性分别指什么？
2. 什么是redo日志？它的作用是什么？
3. 可重复读隔离级别和读已提交隔离级别有什么区别？
4. MVCC是如何实现数据可见性的？
5. 事务的优化策略有哪些？如何选择合适的隔离级别？',
    'qwen-turbo',
    '2026-05-01 20:16:53',
    '2026-05-01 20:16:53',
    now(),
    now()
)
on duplicate key update
    transcript_status = values(transcript_status),
    transcript_provider = values(transcript_provider),
    source_media_url = values(source_media_url),
    transcript_task_id = values(transcript_task_id),
    transcript_json_url = values(transcript_json_url),
    subtitle_srt_url = values(subtitle_srt_url),
    subtitle_vtt_url = values(subtitle_vtt_url),
    ai_summary = values(ai_summary),
    summary_model = values(summary_model),
    transcript_generated_at = values(transcript_generated_at),
    summary_generated_at = values(summary_generated_at),
    updated_at = now();
