package org.lucee.apm;

/** Lucee 7.1 with the measuring instrumentations on: all the other tests too, they must not be disturbed by them. */
public class Lucee71StatsOtelIT extends AbstractOtelIT {
    public Lucee71StatsOtelIT() {
        super("7.1");
    }

    @Override
    String extraJavaOpts() {
        return "-Dotel.instrumentation.lucee-unscoped.enabled=true -Dotel.instrumentation.lucee-page-load.enabled=true";
    }
}
