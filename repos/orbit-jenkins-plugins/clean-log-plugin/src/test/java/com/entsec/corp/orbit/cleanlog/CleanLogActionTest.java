package com.entsec.corp.orbit.cleanlog;

import org.htmlunit.Page;
import org.htmlunit.WebResponse;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class CleanLogActionTest {

    @Test
    void testEndpointStripsGarbage(JenkinsRule j) throws Exception {
        WorkflowJob project = j.createProject(WorkflowJob.class, "test-pipeline");
        project.setDefinition(new CpsFlowDefinition("echo 'Hello, world!'", true));
        WorkflowRun build = j.buildAndAssertSuccess(project);

        JenkinsRule.WebClient wc = j.createWebClient();

        Page page = wc.goTo("job/test-pipeline/1/cleanLogText/progressiveText?start=0", "text/plain");
        WebResponse response = page.getWebResponse();
        String cleanText = response.getContentAsString();

        Assertions.assertEquals(
            "Started\n" +
            "[Pipeline] Start of Pipeline\n" +
            "[Pipeline] echo\n" +
            "Hello, world!\n" +
            "[Pipeline] End of Pipeline\n" +
            "Finished: SUCCESS\n",
            cleanText,
            "The standard log output should be returned."
        );
        Assertions.assertEquals(
            "961",
            response.getResponseHeaderValue("X-Text-Size"),
            "The X-Text-Size header must have correct value for pagination."
        );
    }
}
