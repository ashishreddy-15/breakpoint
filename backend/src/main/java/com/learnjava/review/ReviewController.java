package com.learnjava.review;

import com.learnjava.auth.Accounts;
import com.learnjava.content.ContentCatalog;
import com.learnjava.content.ContentCatalog.CheatCard;
import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ReviewController {
    private final Accounts accounts;
    private final ContentCatalog catalog;
    private final LearnerProgress progress;

    ReviewController(Accounts accounts, ContentCatalog catalog, LearnerProgress progress) {
        this.accounts = accounts;
        this.catalog = catalog;
        this.progress = progress;
    }

    @GetMapping("/api/review")
    List<ReviewItem> review(Principal principal) {
        return progress.due(accounts.id(principal.getName())).stream().map(item -> {
            var topic = catalog.find(item.topicId());
            return topic == null ? null : new ReviewItem(topic.id(), topic.title(), item.dueAt());
        }).filter(Objects::nonNull).toList();
    }

    @GetMapping("/api/skim")
    List<SkimItem> skim(Principal principal) {
        var user = accounts.id(principal.getName());
        var notes = progress.notes(user);
        var statuses = progress.statuses(user);
        return catalog.all().stream().map(topic -> new SkimItem(topic.id(), topic.title(), topic.cheatCard(),
                notes.getOrDefault(topic.id(), ""), "IN_REVIEW".equals(statuses.get(topic.id())))).toList();
    }

    @PutMapping("/api/topics/{id}/note")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void note(@PathVariable String id, @RequestBody Note request, Principal principal) {
        catalog.require(id);
        var note = request.note() == null ? "" : request.note().strip();
        if (note.length() > 280 || note.lines().count() > 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Write a single line of up to 280 characters.");
        }
        progress.saveNote(accounts.id(principal.getName()), id, note);
    }

    record ReviewItem(String topicId, String title, OffsetDateTime dueAt) {}
    record SkimItem(String topicId, String title, CheatCard cheatCard, String note, boolean weak) {}
    record Note(String note) {}
}
