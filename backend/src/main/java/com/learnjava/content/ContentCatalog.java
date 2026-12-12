package com.learnjava.content;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Component
public class ContentCatalog {
    private final Map<String, Topic> topics;

    ContentCatalog(ResourcePatternResolver resources, ObjectMapper mapper) throws IOException {
        Map<String, Topic> loaded = new LinkedHashMap<>();
        for (var resource : resources.getResources("classpath:/topics/*.json")) {
            try (var stream = resource.getInputStream()) {
                var topic = mapper.readValue(stream, Topic.class);
                if (topic.kind() == Kind.SPRING) {
                    var drill = topic.drill();
                    if (drill.answer() == null || drill.options() == null
                            || drill.answer() < 0 || drill.answer() >= drill.options().size()) {
                        throw new IllegalStateException("Missing or invalid Spring drill answer for " + topic.id());
                    }
                }
                if (loaded.putIfAbsent(topic.id(), topic) != null) {
                    throw new IllegalStateException("Duplicate topic ID " + topic.id());
                }
            }
        }
        if (loaded.isEmpty()) {
            throw new IllegalStateException("No learning topics were found.");
        }
        topics = Collections.unmodifiableMap(loaded);
    }

    public List<Topic> all() {
        return List.copyOf(topics.values());
    }

    public Topic find(String id) {
        return topics.get(id);
    }

    public Topic require(String id) {
        var topic = find(id);
        if (topic == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Topic not found.");
        }
        return topic;
    }

    public static void requireChoice(Integer choice, List<String> options) {
        if (choice == null || choice < 0 || choice >= options.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose one of the available answers.");
        }
    }

    public record Topic(String id, String trackId, String trackTitle, String title, String summary,
                        Kind kind, CheatCard cheatCard, Warmup warmup, Drill drill, Defense defense) {}
    public enum Kind { SPRING, JAVA }
    public record CheatCard(String rule, String syntax, List<String> traps, String oneLiner) {}
    public record Warmup(String prompt, String snippet, List<String> options, int answer, String feedback) {}
    public record Drill(String prompt, String snippet, List<String> options, Integer answer, String guidedCode,
                        String blankCode, String curveballPrompt, String curveballCode, List<String> hints) {}
    public record Defense(String prompt, List<String> rubric) {}
}
