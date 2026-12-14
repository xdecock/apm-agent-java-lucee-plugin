package org.lucee.apm;

/** Lucee 7.1 with the measuring instrumentations on: all the other tests too, they must not be disturbed by them. */
public class Lucee71StatsIT extends AbstractLuceeIT {
    public Lucee71StatsIT() {
        super("7.1");
    }

    @Override
    String extraJavaOpts() {
        return "-Dlucee.apm.unscoped.enabled=true -Dlucee.apm.page-load.enabled=true";
    }
}
