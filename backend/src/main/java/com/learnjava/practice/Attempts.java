package com.learnjava.practice;

import com.learnjava.content.ContentCatalog;
import com.learnjava.review.LearnerProgress;
import java.util.HashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class Attempts {
    private final JdbcClient jdbc;
    private final ContentCatalog catalog;
    private final LearnerProgress progress;

    Attempts(JdbcClient jdbc, ContentCatalog catalog, LearnerProgress progress) {
        this.jdbc = jdbc;
        this.catalog = catalog;
        this.progress = progress;
    }

    @Transactional
    void noteHint(long user, String topic) {
        progress.lock(user, topic);
        progress.noteHint(user, topic);
    }

    @Transactional
    long record(long user, String topic, Variant variant, String result, boolean hinted) {
        progress.lock(user, topic);
        boolean usedHint = progress.consumeHint(user, topic) || hinted;
        var attempt = jdbc.sql("""
                INSERT INTO drill_attempts (user_id, topic_id, variant, result, hinted)
                VALUES (:user, :topic, :variant, :result, :hinted) RETURNING id
                """).param("user", user).param("topic", topic).param("variant", variant.name())
                .param("result", result).param("hinted", usedHint).query(Long.class).single();
        if (usedHint || !"PASS".equals(result)) {
            progress.needsReview(user, topic);
        }
        return attempt;
    }

    @Transactional
    List<String> reveal(long user, long attemptId, String explanation) {
        var attempt = eligibleAttempt(user, attemptId);
        if (explanation == null || explanation.isBlank() || explanation.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Write an explanation of up to 2,000 characters.");
        }
        if (attempt.explanation() == null) {
            jdbc.sql("UPDATE drill_attempts SET explanation = :explanation WHERE id = :id")
                    .param("explanation", explanation.strip()).param("id", attemptId).update();
        }
        return catalog.require(attempt.topic()).defense().rubric();
    }

    @Transactional
    String defend(long user, long attemptId, List<Integer> matched) {
        var attempt = eligibleAttempt(user, attemptId);
        if (attempt.explanation() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Write your explanation and reveal the rubric first.");
        }
        if (attempt.completedStatus() != null) {
            return attempt.completedStatus();
        }

        var rubric = catalog.require(attempt.topic()).defense().rubric();
        if (matched == null || matched.stream().anyMatch(index -> index == null || index < 0 || index >= rubric.size())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select only points from the revealed rubric.");
        }

        boolean needsReview = attempt.hinted() || new HashSet<>(matched).size() < rubric.size();
        String status = needsReview ? "IN_REVIEW" : "MASTERED";
        progress.lock(user, attempt.topic());
        boolean superseded = jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM drill_attempts
                    WHERE user_id = :user AND topic_id = :topic AND id > :id
                      AND (completed_status IS NOT NULL OR result <> 'PASS' OR hinted)
                )
                """).param("user", user).param("topic", attempt.topic()).param("id", attemptId)
                .query(Boolean.class).single();
        if (!superseded) {
            if (needsReview) {
                progress.needsReview(user, attempt.topic());
            } else {
                progress.mastered(user, attempt.topic(), attempt.variant() == Variant.BLANK);
            }
        }
        jdbc.sql("UPDATE drill_attempts SET completed_status = :status WHERE id = :id")
                .param("status", status).param("id", attemptId).update();
        return status;
    }

    private Attempt eligibleAttempt(long user, long id) {
        var attempt = jdbc.sql("""
                SELECT topic_id, variant, result, hinted, explanation, completed_status
                FROM drill_attempts WHERE user_id = :user AND id = :id FOR UPDATE
                """).param("user", user).param("id", id)
                .query((row, index) -> new Attempt(row.getString("topic_id"), Variant.valueOf(row.getString("variant")),
                        row.getString("result"), row.getBoolean("hinted"), row.getString("explanation"),
                        row.getString("completed_status")))
                .optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found."));
        if (!"PASS".equals(attempt.result()) || attempt.variant() == Variant.GUIDED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pass the final drill before submitting your explanation.");
        }
        return attempt;
    }

    enum Variant { GUIDED, BLANK, CURVEBALL, SPRING }
    private record Attempt(String topic, Variant variant, String result, boolean hinted, String explanation,
                           String completedStatus) {}
}
