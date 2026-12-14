package org.lucee.apm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LuceeSourcesTest {

    @Test
    void aUrlKeepsNothingThatIsASecret() {
        assertThat(LuceeSources.describe("https://user:pw@cdn.example.com:8443/img/a.png?X-Amz-Signature=abc#top"))
                .isEqualTo("https://cdn.example.com:8443/img/a.png");
        assertThat(LuceeSources.describe("http://host/a.png?token=1")).isEqualTo("http://host/a.png");
        assertThat(LuceeSources.describe("https://host?token=1")).isEqualTo("https://host");
        assertThat(LuceeSources.describe("https://u@host")).isEqualTo("https://host");
    }

    @Test
    void whatIsNotAUrlIsLeftAlone() {
        assertThat(LuceeSources.describe("/var/www/img/a.png")).isEqualTo("/var/www/img/a.png");
        assertThat(LuceeSources.describe("img/a.png?v=2")).isEqualTo("img/a.png?v=2");
        assertThat(LuceeSources.describe("/tmp/a b/c://d")).isEqualTo("/tmp/a b/c://d");
        assertThat(LuceeSources.describe(null)).isEqualTo("Unknown Image");
    }
}
