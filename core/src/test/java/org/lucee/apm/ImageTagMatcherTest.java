package org.lucee.apm;

import static org.assertj.core.api.Assertions.assertThat;

import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;
import org.junit.jupiter.api.Test;

/**
 * The image extension is not in the jar of Lucee, so the matcher test of the versions does not see it: the names of its
 * tag classes are checked here (the extension for Lucee 7 has one class for each servlet API).
 */
class ImageTagMatcherTest {

    private final ElementMatcher<? super TypeDescription> matcher =
            new LuceeExtensionImageTagInstrumentation().getTypeMatcher();

    private boolean matches(String className) {
        return matcher.matches(new TypeDescription.Latent(className, 0, null));
    }

    @Test
    void theTagOfEveryVersionOfTheExtensionMatches() {
        // Lucee 5 and 6
        assertThat(matches("org.lucee.extension.image.tag.Image")).isTrue();
        // Lucee 7 and later
        assertThat(matches("org.lucee.extension.image.tag.jakarta.Image")).isTrue();
        assertThat(matches("org.lucee.extension.image.tag.javax.Image")).isTrue();
    }

    @Test
    void otherClassesDoNot() {
        assertThat(matches("org.lucee.extension.image.tag.jakarta.TagImpl")).isFalse();
        assertThat(matches("org.lucee.extension.image.Image")).isFalse();
        assertThat(matches("lucee.runtime.tag.Image")).isFalse();
    }
}
