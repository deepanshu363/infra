package jenkins.branch.buildstrategies.github;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertThrows;

import jenkins.scm.api.SCMHead;
import jenkins.scm.api.mixin.ChangeRequestCheckoutStrategy;
import jenkins.scm.impl.mock.*;
import org.jenkinsci.plugins.github_branch_source.BranchSCMHead;
import org.jenkinsci.plugins.github_branch_source.GitHubSCMSource;
import org.jenkinsci.plugins.github_branch_source.PullRequestSCMHead;
import org.junit.Test;

public class GithubHelperTest {
    @Test
    public void getSimpleShaTest() {
        MockSCMHead head = new MockSCMHead("master");
        MockSCMRevision revision = new MockSCMRevision(head, "test hash");
        IGithubHelper helper = new GithubHelper();
        assertThat(helper.getSha(revision), is("test hash"));
    }

    @Test
    public void getMergeShaTest() {
        MockSCMHead head = new MockSCMHead("master");
        MockSCMRevision revision = new MockSCMRevision(head, "test hash+test merge revision");
        IGithubHelper helper = new GithubHelper();
        assertThat(helper.getSha(revision), is("test hash"));
    }

    @Test
    public void getSourceSuccessTest() {
        GitHubSCMSource source = new GitHubSCMSource("test owner", "test repo");
        IGithubHelper helper = new GithubHelper();
        assertThat(helper.getSource(source), is(source));
    }

    @Test
    public void getSourceErrorTest() {
        MockSCMSource source = new MockSCMSource("controller", "test repo");
        IGithubHelper helper = new GithubHelper();
        assertThrows(GithubHelperException.class, () -> helper.getSource(source));
    }

    @Test
    public void getContextForMergePullRequestSuccessTest() {
        SCMHead head = new PullRequestSCMHead(
                "test name",
                "test owner",
                "test repo",
                "test branch",
                123,
                null,
                null,
                ChangeRequestCheckoutStrategy.HEAD);
        IGithubHelper helper = new GithubHelper();
        assertThat(helper.getExpectedContext(head), is("continuous-integration/jenkins/pr-head"));
    }

    @Test
    public void getContextForHeadPullRequestSuccessTest() {
        SCMHead head = new PullRequestSCMHead(
                "test name",
                "test owner",
                "test repo",
                "test branch",
                123,
                null,
                null,
                ChangeRequestCheckoutStrategy.MERGE);
        IGithubHelper helper = new GithubHelper();
        assertThat(helper.getExpectedContext(head), is("continuous-integration/jenkins/pr-merge"));
    }

    @Test
    public void getContextForBranchSuccessTest() {
        SCMHead head = new BranchSCMHead("master");
        IGithubHelper helper = new GithubHelper();
        assertThat(helper.getExpectedContext(head), is("continuous-integration/jenkins/branch"));
    }

    @Test
    public void getContextErrorTest() {
        SCMHead head = new MockSCMHead("master");
        IGithubHelper helper = new GithubHelper();
        assertThrows(GithubHelperException.class, () -> helper.getExpectedContext(head));
    }

    @Test
    public void getRepoNameForPullRequestTest() {
        GitHubSCMSource source = new GitHubSCMSource("test owner", "test repo");
        IGithubHelper helper = new GithubHelper();
        assertThat(helper.getRepoName(source), is("test owner/test repo"));
    }
}
