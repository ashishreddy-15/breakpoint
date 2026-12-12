package com.learnjava.practice;

import com.learnjava.auth.Accounts;
import com.learnjava.content.ContentCatalog;
import com.learnjava.content.ContentCatalog.Kind;
import com.learnjava.practice.Attempts.Variant;
import com.learnjava.runner.JavaRunner;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class PracticeController {
    private final Accounts accounts;
    private final ContentCatalog catalog;
    private final Attempts attempts;
    private final JavaRunner runner;

    PracticeController(Accounts accounts, ContentCatalog catalog, Attempts attempts, JavaRunner runner) {
        this.accounts = accounts;
        this.catalog = catalog;
        this.attempts = attempts;
        this.runner = runner;
    }

    @PostMapping("/api/topics/{id}/warmup")
    WarmupResult warmup(@PathVariable String id, @RequestBody Choice request) {
        var warmup = catalog.require(id).warmup();
        ContentCatalog.requireChoice(request.choice(), warmup.options());
        boolean correct = request.choice() == warmup.answer();
        return new WarmupResult(correct, correct ? warmup.feedback() : "Try another answer.");
    }

    @PostMapping("/api/topics/{id}/hint")
    HintResult hint(@PathVariable String id, @RequestBody Hint request, Principal principal) {
        var hints = catalog.require(id).drill().hints();
        if (hints == null || request.index() == null || request.index() < 0 || request.index() >= hints.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No hint at that index.");
        }
        attempts.noteHint(accounts.id(principal.getName()), id);
        return new HintResult(hints.get(request.index()));
    }

    @PostMapping("/api/topics/{id}/attempts")
    AttemptResult run(@PathVariable String id, @RequestBody Submission request, Principal principal) {
        var topic = catalog.require(id);
        var variant = request.variant();
        if (variant == null || (topic.kind() == Kind.SPRING) != (variant == Variant.SPRING)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a drill variant for this topic.");
        }

        var userId = accounts.id(principal.getName());
        String status;
        String output;
        if (variant == Variant.SPRING) {
            ContentCatalog.requireChoice(request.choice(), topic.drill().options());
            boolean correct = request.choice().equals(topic.drill().answer());
            status = correct ? "PASS" : "FAIL";
            output = correct ? "Correct. Explain what happens at runtime." : "Try another answer, or use a hint.";
        } else {
            String source = request.source();
            if (source == null || source.isBlank() || source.length() > 16_000) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Submit up to 16,000 characters of Java source.");
            }
            var result = runner.run(topic.id(), variant.name(), source);
            status = result.status();
            output = result.output();
            if ("BUSY".equals(status) || "UNAVAILABLE".equals(status)) {
                return new AttemptResult(null, status, output);
            }
        }

        long attemptId = attempts.record(userId, topic.id(), variant, status, Boolean.TRUE.equals(request.hinted()));
        return new AttemptResult(attemptId, status, output);
    }

    @PostMapping("/api/attempts/{id}/reveal")
    Rubric reveal(@PathVariable long id, @RequestBody Explanation request, Principal principal) {
        return new Rubric(attempts.reveal(accounts.id(principal.getName()), id, request.explanation()));
    }

    @PostMapping("/api/attempts/{id}/defend")
    DefenseResult defend(@PathVariable long id, @RequestBody Defense request, Principal principal) {
        return new DefenseResult(attempts.defend(accounts.id(principal.getName()), id, request.matched()));
    }

    record Choice(Integer choice) {}
    record WarmupResult(boolean correct, String feedback) {}
    record Hint(Integer index) {}
    record HintResult(String hint) {}
    record Submission(Variant variant, String source, Integer choice, Boolean hinted) {}
    record AttemptResult(Long attemptId, String status, String output) {}
    record Explanation(String explanation) {}
    record Rubric(List<String> rubric) {}
    record Defense(List<Integer> matched) {}
    record DefenseResult(String status) {}
}
