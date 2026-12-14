package org.lucee.apm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LuceeErrorsTest {

    @Test
    void theCompiledClassesAndTheContextOfTheServerAreLuceesOwn() {
        assertThat(LuceeErrors.isInternalPath("/opt/lucee/web/cfclasses/CFC1234/page.class"))
                .isTrue();
        assertThat(
                        LuceeErrors.isInternalPath(
                                "/opt/lucee/server/lucee-server/context/temp/compress/d8/73/admin/plugin/note/action_cfc$cf.class"))
                .isTrue();
        assertThat(LuceeErrors.isInternalPath(
                        "/usr/local/tomcat/webapps/ROOT/WEB-INF/lucee-server/context/context/admin/web.cfm"))
                .isTrue();
        // Windows
        assertThat(LuceeErrors.isInternalPath("C:\\lucee\\tomcat\\lucee-server\\context\\temp\\x.cfm"))
                .isTrue();
        assertThat(LuceeErrors.isInternalPath("C:\\inetpub\\site\\WEB-INF\\lucee\\cfclasses\\x.class"))
                .isTrue();
    }

    @Test
    void theApplicationsFilesAreNot() {
        assertThat(LuceeErrors.isInternalPath("/var/www/index.cfm")).isFalse();
        assertThat(LuceeErrors.isInternalPath("/var/www/lucee-server-notes/context.cfm"))
                .isFalse();
        assertThat(LuceeErrors.isInternalPath("/tmp/upload/a.txt")).isFalse();
        assertThat(LuceeErrors.isInternalPath(null)).isFalse();
    }
}
