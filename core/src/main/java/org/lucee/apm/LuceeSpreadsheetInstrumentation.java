package org.lucee.apm;

import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.isInterface;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.not;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collection;
import javax.annotation.Nullable;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

/**
 * Instruments the writing of spreadsheets with Apache POI, which is what Lucee spreadsheet libraries are made of
 * (the {@code lucee-spreadsheet} library, the Spreadsheet extension...). Lucee has no hook for it: these are plain Java
 * objects that the CFML code drives cell by cell, and only the final serialisation is a single, heavy, operation.
 * That is the one measured: building the cells is CFML time, and stays part of the surrounding span or transaction.
 * <p>
 * Where {@code write(OutputStream)} is declared depends on the format:
 * {@code HSSFWorkbook} (xls) and {@code SXSSFWorkbook} (streaming xlsx) declare it, but {@code XSSFWorkbook} (xlsx)
 * inherits a final one from {@code POIXMLDocument}, so this class has to be matched too. The streaming workbook calls
 * the xlsx one, hence the guard: one span for one export.
 * </p>
 */
public class LuceeSpreadsheetInstrumentation extends LuceeInstrumentation {

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return not(isInterface())
                .and(hasSuperType(named("org.apache.poi.ss.usermodel.Workbook"))
                        .or(named("org.apache.poi.ooxml.POIXMLDocument")) // POI 4+
                        .or(named("org.apache.poi.POIXMLDocument"))); // POI 3
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("write").and(takesArguments(1)).and(takesArgument(0, OutputStream.class));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "spreadsheet");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeSpreadsheetInstrumentation$WriteAdvice";
    }

    public static class WriteAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeWrite(@Advice.This Object workbook) {
            if (!Tracing.isActive() || Guards.WRITING.get() != null) {
                return null;
            }
            Guards.WRITING.set(Boolean.TRUE);
            try {
                Object state = Tracing.start(
                        "app",
                        "internal",
                        "spreadsheet-write",
                        "Write " + workbook.getClass().getSimpleName());
                if (state == null) {
                    Guards.WRITING.remove();
                }
                return state;
            } catch (Throwable t) {
                Guards.WRITING.remove();
                throw t;
            }
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterWrite(@Advice.Enter @Nullable Object span, @Advice.Thrown @Nullable Throwable t) {
            if (span != null) {
                try {
                    // a failing write fails the span, the error is reported where the request gives up on it
                    LuceeErrors.markFailed(span, t);
                } finally {
                    Guards.WRITING.remove();
                    Tracing.close(span);
                }
            }
        }
    }
}
