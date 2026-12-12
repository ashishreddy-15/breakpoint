package com.learnjava.content;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class ContentCatalogTest {
    @Test
    void loadsCodingDrillsWithoutAMultipleChoiceAnswer() throws Exception {
        var catalog = new ContentCatalog(new PathMatchingResourcePatternResolver(), JsonMapper.builder().build());

        var javaTopic = catalog.require("collectors-to-map");
        assertThat(javaTopic.drill().answer()).isNull();
        assertThat(javaTopic.drill().curveballCode()).isNotBlank();

        var springTopic = catalog.require("transaction-self-invocation");
        assertThat(springTopic.drill().answer()).isBetween(0, springTopic.drill().options().size() - 1);
    }
}
