package com.entsec.corp.orbit.cleanlog;

import hudson.console.AnnotatedLargeText;
import hudson.model.Action;
import hudson.model.Run;
import org.kohsuke.stapler.StaplerRequest;
import org.kohsuke.stapler.StaplerResponse;

import java.io.IOException;

/**
 * This custom build action exposes a clean, unannotated progressive
 * console log API at `cleanLogText/progressiveText`.
 *
 * It reads the raw log stream and processes it through PlainTextConsoleOutputStream.
 * This strips out all embedded ConsoleNote annotations on the fly.
 */
public class CleanLogAction implements Action {

    private final Run<?, ?> build;

    public CleanLogAction(Run<?, ?> build) {
        this.build = build;
    }

    @Override
    public String getIconFileName() { return null; }

    @Override
    public String getDisplayName() { return null; }

    @Override
    public String getUrlName() { return "cleanLogText"; }

    public void doProgressiveText(StaplerRequest req, StaplerResponse rsp) throws IOException {
        rsp.setContentType("text/plain;charset=UTF-8");
        long startOffset = 0;
        String startParam = req.getParameter("start");
        if (startParam != null) {
            try {
                startOffset = Long.parseLong(startParam);
            } catch (NumberFormatException e) {
                startOffset = 0;
            }
        }
        AnnotatedLargeText<?> logText = build.getLogText();
        if (startOffset > logText.length()) {
            startOffset = logText.length();
        }
        long currentFileSize = logText.length();
        rsp.setHeader("X-Text-Size", String.valueOf(currentFileSize));
        if (!logText.isComplete()) {
            rsp.setHeader("X-More-Data", "true");
        }
        logText.writeLogTo(startOffset, rsp.getOutputStream());
    }
}
