package com.entsec.corp.orbit.cleanlog;

import hudson.Extension;
import hudson.model.Action;
import hudson.model.Run;
import jenkins.model.TransientActionFactory;
import java.util.Collection;
import java.util.Collections;

/**
 * This factory attaches the CleanLogAction to every Jenkins build.
 */
@Extension
public class CleanLogActionFactory extends TransientActionFactory<Run> {

    @Override
    public Class<Run> type() {
        return Run.class;
    }

    @Override
    public Collection<? extends Action> createFor(Run target) {
        return Collections.singletonList(new CleanLogAction(target));
    }
}
