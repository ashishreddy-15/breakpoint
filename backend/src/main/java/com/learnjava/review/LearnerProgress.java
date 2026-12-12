package com.learnjava.review;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class LearnerProgress {
    private final JdbcClient jdbc;

    LearnerProgress(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, String> statuses(long userId) {
        return jdbc.sql("SELECT topic_id, status FROM user_topic_progress WHERE user_id = :user")
                .param("user", userId)
                .query((row, index) -> Map.entry(row.getString("topic_id"), row.getString("status")))
                .list().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private void started(long user, String topic) {
        jdbc.sql("""
                INSERT INTO user_topic_progress (user_id, topic_id, status) VALUES (:user, :topic, 'IN_PROGRESS')
                ON CONFLICT (user_id, topic_id) DO NOTHING
                """).param("user", user).param("topic", topic).update();
    }

    public void lock(long user, String topic) {
        started(user, topic);
        jdbc.sql("""
                SELECT status FROM user_topic_progress
                WHERE user_id = :user AND topic_id = :topic FOR UPDATE
                """).param("user", user).param("topic", topic).query(String.class).single();
    }

    public void noteHint(long user, String topic) {
        jdbc.sql("""
                UPDATE user_topic_progress SET hint_pending = true WHERE user_id = :user AND topic_id = :topic
                """).param("user", user).param("topic", topic).update();
        needsReview(user, topic);
    }

    public boolean consumeHint(long user, String topic) {
        return jdbc.sql("""
                UPDATE user_topic_progress SET hint_pending = false
                WHERE user_id = :user AND topic_id = :topic AND hint_pending
                """).param("user", user).param("topic", topic).update() == 1;
    }

    public void needsReview(long user, String topic) {
        setStatus(user, topic, "IN_REVIEW");
        schedule(user, topic, 0);
    }

    public void mastered(long user, String topic, boolean scheduleCurveball) {
        setStatus(user, topic, "MASTERED");
        if (scheduleCurveball) {
            schedule(user, topic, 3);
        } else {
            jdbc.sql("DELETE FROM review_queue_items WHERE user_id = :user AND topic_id = :topic")
                    .param("user", user).param("topic", topic).update();
        }
    }

    private void setStatus(long user, String topic, String status) {
        jdbc.sql("""
                UPDATE user_topic_progress SET status = :status WHERE user_id = :user AND topic_id = :topic
                """).param("user", user).param("topic", topic).param("status", status).update();
    }

    private void schedule(long user, String topic, int days) {
        jdbc.sql("""
                INSERT INTO review_queue_items (user_id, topic_id, due_at)
                VALUES (:user, :topic, now() + make_interval(days => :days))
                ON CONFLICT (user_id, topic_id) DO UPDATE SET due_at = excluded.due_at
                """).param("user", user).param("topic", topic).param("days", days).update();
    }

    List<Due> due(long user) {
        return jdbc.sql("""
                SELECT topic_id, due_at FROM review_queue_items
                WHERE user_id = :user AND due_at <= now()
                ORDER BY due_at, topic_id
                """).param("user", user)
                .query((row, index) -> new Due(row.getString("topic_id"), row.getObject("due_at", OffsetDateTime.class)))
                .list();
    }

    Map<String, String> notes(long user) {
        return jdbc.sql("SELECT topic_id, note FROM user_notes WHERE user_id = :user")
                .param("user", user)
                .query((row, index) -> Map.entry(row.getString("topic_id"), row.getString("note")))
                .list().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    void saveNote(long user, String topic, String note) {
        if (note.isEmpty()) {
            jdbc.sql("DELETE FROM user_notes WHERE user_id = :user AND topic_id = :topic")
                    .param("user", user).param("topic", topic).update();
            return;
        }

        jdbc.sql("""
                INSERT INTO user_notes (user_id, topic_id, note) VALUES (:user, :topic, :note)
                ON CONFLICT (user_id, topic_id) DO UPDATE SET note = excluded.note
                """).param("user", user).param("topic", topic).param("note", note).update();
    }

    record Due(String topicId, OffsetDateTime dueAt) {}
}
