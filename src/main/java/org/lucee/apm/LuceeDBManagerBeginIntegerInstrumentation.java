package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import java.util.Collection;
import java.util.Arrays;
import java.sql.Connection;

public class LuceeDBManagerBeginIntegerInstrumentation extends LuceeBaseInstrumentation {

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return hasSuperType(named("lucee.runtime.db.DataSourceManager"));
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("begin")
            .and(takesArguments(1).and(takesArgument(0, int.class)));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "transaction");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeDBManagerBeginIntegerInstrumentation$CfDBMBeginIntegerAdvice";
    }

    public static class CfDBMBeginIntegerAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute(@Advice.Argument(value=0) int isolationMode) {

            if (!Tracing.isActive()) {
                return null;
            }

            String transactionIsolationLvl = String.valueOf(isolationMode);
            switch(isolationMode) {
                case Connection.TRANSACTION_READ_UNCOMMITTED:
                    transactionIsolationLvl = "read_uncommitted";
                    break;
                case Connection.TRANSACTION_READ_COMMITTED:
                    transactionIsolationLvl = "read_committed";
                    break;
                case Connection.TRANSACTION_REPEATABLE_READ:
                    transactionIsolationLvl = "repeatable_read";
                    break;
                case Connection.TRANSACTION_SERIALIZABLE:
                    transactionIsolationLvl = "serializable";
                    break;
                case Connection.TRANSACTION_NONE:
                    transactionIsolationLvl = "none";
                    break;
            }
            
            return Tracing.start("app", "internal", "begin", "BEGIN " + transactionIsolationLvl);
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object span,
                                          @Advice.Thrown @Nullable Throwable t) {
            if (span != null) {
                LuceeErrors.end(span, t);
            }
        }
    }
}
