/*
 * The MIT License
 *
 * Copyright (c) 2024, Musarubra US LLC.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package jenkins.branch.buildstrategies.github;

import com.cloudbees.plugins.credentials.common.StandardUsernamePasswordCredentials;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.TaskListener;
import jenkins.branch.BranchBuildStrategy;
import jenkins.branch.BranchBuildStrategyDescriptor;
import jenkins.scm.api.SCMHead;
import jenkins.scm.api.SCMRevision;
import jenkins.scm.api.SCMSource;
import org.jenkinsci.plugins.github_branch_source.*;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;
import org.kohsuke.github.*;
import org.kohsuke.stapler.DataBoundConstructor;

@Restricted(NoExternalUse.class)
@Extension
public class SkipInitialBuildWhenGithubChecksAreSuccessful extends BranchBuildStrategy {

    @DataBoundConstructor
    public SkipInitialBuildWhenGithubChecksAreSuccessful() {}

    /**
     * {@inheritDoc}
     */
    @Deprecated
    public boolean isAutomaticBuild(
            @NonNull SCMSource source,
            @NonNull SCMHead head,
            @NonNull SCMRevision currRevision,
            @CheckForNull SCMRevision prevRevision,
            @NonNull TaskListener taskListener) {
        return isAutomaticBuild(source, head, currRevision, prevRevision, prevRevision, taskListener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isAutomaticBuild(
            @NonNull SCMSource source,
            @NonNull SCMHead head,
            @NonNull SCMRevision currRevision,
            @CheckForNull SCMRevision lastBuiltRevision,
            @CheckForNull SCMRevision lastSeenRevision,
            @NonNull TaskListener taskListener) {
        if (lastSeenRevision != null && !lastSeenRevision.equals(currRevision)) {
            taskListener.getLogger().println("Not an initial build.");
            return true;
        }
        try {
            IGithubHelper helper = new GithubHelper();
            GitHubSCMSource ghSource = helper.getSource(source);
            String repoName = helper.getRepoName(ghSource);
            String context = helper.getExpectedContext(head);
            StandardUsernamePasswordCredentials credentials = helper.getCredentials(ghSource);
            String sha = helper.getSha(currRevision);
            GitHub github = helper.connect(ghSource, credentials);
            String status = helper.getCommitStatus(github, repoName, sha, context);
            if (status.equals("SUCCESS")) {
                taskListener.getLogger().println("Skipping build as commit has status SUCCESS.");
                return false;
            } else {
                taskListener.getLogger().format("Build should be scheduled as commit has status '%s'.%n", status);
                return true;
            }
        } catch (GithubHelperException e) {
            taskListener.getLogger().println(e.getMessage());
            return true;
        }
    }

    /**
     * Our descriptor.
     */
    @Extension
    public static class DescriptorImpl extends BranchBuildStrategyDescriptor {
        /**
         * {@inheritDoc}
         */
        @NonNull
        @Override
        public String getDisplayName() {
            return Messages.SkipInitialBuildWhenGithubChecksAreSuccessful_displayName();
        }
    }
}
