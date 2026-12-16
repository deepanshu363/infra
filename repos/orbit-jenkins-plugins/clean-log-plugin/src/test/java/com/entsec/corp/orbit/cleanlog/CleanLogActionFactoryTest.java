package com.entsec.corp.orbit.cleanlog;

import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class CleanLogActionFactoryTest {

    @Test
    void testActionIsAttachedToPipelineBuild(JenkinsRule j) throws Exception {
        WorkflowJob project = j.createProject(WorkflowJob.class, "test-pipeline");
        project.setDefinition(new CpsFlowDefinition("echo 'Hello, world!'", true));
        WorkflowRun build = j.buildAndAssertSuccess(project);
        CleanLogAction action = build.getAction(CleanLogAction.class);
        Assertions.assertNotNull(
            action,
            "The CleanLogAction is not attached to the build."
        );
        Assertions.assertEquals(
            "cleanLogText",
            action.getUrlName(),
            "The action URL must be 'cleanLogText'."
        );
    }
}
