package org.lucee.apm;

import javax.annotation.Nullable;

/**
 * What the {@code cfexecute} advice needs to name the span.
 */
public final class LuceeCommands {

    private LuceeCommands() {
    }

    /**
     * {@code /usr/bin/ffmpeg -i in.mp4 out.mp3} gives {@code ffmpeg}.
     */
    public static String programName(@Nullable String command) {
        if (command == null) {
            return "unknown";
        }
        String program = command.trim();
        int end = -1;
        if (program.startsWith("\"")) {
            // a quoted path may contain spaces: it ends at the closing quote, whatever follows are arguments
            end = program.indexOf('"', 1);
            program = end > 0 ? program.substring(1, end) : program.substring(1);
        }
        int space = program.indexOf(' ');
        if (space > 0 && end <= 0) {
            program = program.substring(0, space);
        }
        int slash = Math.max(program.lastIndexOf('/'), program.lastIndexOf('\\'));
        program = program.substring(slash + 1);
        return program.isEmpty() ? "unknown" : program;
    }
}
