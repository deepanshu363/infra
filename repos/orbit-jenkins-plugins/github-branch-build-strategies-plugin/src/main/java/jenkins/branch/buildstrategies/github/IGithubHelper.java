package jenkins.branch.buildstrategies.github;

import com.cloudbees.plugins.credentials.common.StandardUsernamePasswordCredentials;
import edu.umd.cs.findbugs.annotations.NonNull;
import jenkins.scm.api.SCMHead;
import jenkins.scm.api.SCMRevision;
import jenkins.scm.api.SCMSource;
import org.jenkinsci.plugins.github_branch_source.GitHubSCMSource;
import org.kohsuke.github.GitHub;

public interface IGithubHelper {
    String getSha(@NonNull SCMRevision revision);

    GitHubSCMSource getSource(@NonNull SCMSource source);

    String getExpectedContext(@NonNull SCMHead head);

    String getRepoName(@NonNull GitHubSCMSource source);

    StandardUsernamePasswordCredentials getCredentials(@NonNull GitHubSCMSource source);

    GitHub connect(@NonNull GitHubSCMSource source, @NonNull StandardUsernamePasswordCredentials credentials);

    String getCommitStatus(GitHub github, String repoName, String sha, String context);
}
