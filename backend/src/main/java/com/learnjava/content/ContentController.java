package com.learnjava.content;

import com.learnjava.auth.Accounts;
import com.learnjava.content.ContentCatalog.CheatCard;
import com.learnjava.content.ContentCatalog.Kind;
import com.learnjava.review.LearnerProgress;
import java.security.Principal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ContentController {
    private final ContentCatalog content;
    private final Accounts accounts;
    private final LearnerProgress progress;

    ContentController(ContentCatalog content, Accounts accounts, LearnerProgress progress) {
        this.content = content;
        this.accounts = accounts;
        this.progress = progress;
    }

    @GetMapping("/api/tracks")
    List<Track> tracks(Principal principal) {
        var statuses = progress.statuses(accounts.id(principal.getName()));
        var tracks = new LinkedHashMap<String, Track>();
        for (var topic : content.all()) {
            var track = tracks.computeIfAbsent(topic.trackId(),
                    id -> new Track(id, topic.trackTitle(), new ArrayList<>()));
            track.topics().add(new TopicSummary(topic.id(), topic.title(), topic.summary(), topic.kind(),
                    statuses.getOrDefault(topic.id(), "NEW")));
        }
        return new ArrayList<>(tracks.values());
    }

    @GetMapping("/api/topics/{id}")
    PublicTopic topic(@PathVariable String id) {
        var topic = content.require(id);
        var warmup = topic.warmup();
        var drill = topic.drill();
        return new PublicTopic(topic.id(), topic.trackId(), topic.trackTitle(), topic.title(), topic.summary(),
                topic.kind(), topic.cheatCard(), new Card(warmup.prompt(), warmup.snippet(), warmup.options()),
                new PublicDrill(drill.prompt(), drill.snippet(), drill.options(), drill.guidedCode(), drill.blankCode(),
                        drill.curveballPrompt(), drill.curveballCode(), drill.hints() == null ? 0 : drill.hints().size()),
                new PublicDefense(topic.defense().prompt()));
    }

    record Track(String id, String title, List<TopicSummary> topics) {}
    record TopicSummary(String id, String title, String summary, Kind kind, String status) {}
    record PublicTopic(String id, String trackId, String trackTitle, String title, String summary,
                       Kind kind, CheatCard cheatCard, Card warmup, PublicDrill drill, PublicDefense defense) {}
    record Card(String prompt, String snippet, List<String> options) {}
    record PublicDrill(String prompt, String snippet, List<String> options, String guidedCode, String blankCode,
                       String curveballPrompt, String curveballCode, int hintCount) {}
    record PublicDefense(String prompt) {}
}
