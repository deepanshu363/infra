package jenkins.branch.buildstrategies.github;

import com.cloudbees.plugins.credentials.CredentialsProvider;
import com.cloudbees.plugins.credentials.common.StandardUsernamePasswordCredentials;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.ProxyConfiguration;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import jenkins.model.Jenkins;
import jenkins.scm.api.SCMHead;
import jenkins.scm.api.SCMRevision;
import jenkins.scm.api.SCMSource;
import jenkins.scm.api.mixin.TagSCMHead;
import org.jenkinsci.plugins.github_branch_source.BranchSCMHead;
import org.jenkinsci.plugins.github_branch_source.GitHubSCMSource;
import org.jenkinsci.plugins.github_branch_source.PullRequestSCMHead;
import org.kohsuke.github.*;

public class GithubHelper implements IGithubHelper {

    @Override
    public String getSha(@NonNull SCMRevision revision) {
        String sha = revision.toString();
        if (sha.contains("+")) {
            sha = sha.substring(0, sha.indexOf("+"));
        }
        return sha;
    }

    @Override
    public GitHubSCMSource getSource(@NonNull SCMSource source) {
        if (source instanceof GitHubSCMSource) {
            return (GitHubSCMSource) source;
        } else {
            throw new GithubHelperException("The source is not a github source.");
        }
    }

    @Override
    public String getExpectedContext(@NonNull SCMHead head) {
        String expectedContext = "continuous-integration/jenkins/";
        if (head instanceof PullRequestSCMHead) {
            PullRequestSCMHead prHead = (PullRequestSCMHead) head;
            if (prHead.isMerge()) {
                expectedContext += "pr-merge";
            } else {
                expectedContext += "pr-head";
            }
        } else if (head instanceof BranchSCMHead || head instanceof TagSCMHead) {
            expectedContext += "branch";
        } else {
            throw new GithubHelperException("The scm head is not supported.");
        }
        return expectedContext;
    }

    @Override
    public String getRepoName(@NonNull GitHubSCMSource source) {
        return source.getRepoOwner() + "/" + source.getRepository();
    }

    @Override
    public StandardUsernamePasswordCredentials getCredentials(@NonNull GitHubSCMSource source) {
        String credentialsId = source.getCredentialsId();
        if (credentialsId == null) {
            throw new GithubHelperException("The source does not contain a credential id.");
        }
        List<CredentialsProvider> providers = CredentialsProvider.enabled();
        StandardUsernamePasswordCredentials credentials = null;
        for (CredentialsProvider provider : providers) {
            for (StandardUsernamePasswordCredentials c :
                    provider.lookupCredentials(StandardUsernamePasswordCredentials.class)) {
                if (c.getId().equals(credentialsId)) {
                    credentials = c;
                    break;
                }
            }
        }
        if (credentials == null) {
            throw new GithubHelperException(
                    String.format("The credential with id '%s' was not found. %n", credentialsId));
        }
        return credentials;
    }

    @Override
    public GitHub connect(@NonNull GitHubSCMSource source, @NonNull StandardUsernamePasswordCredentials credentials) {
        boolean isShared;
        try {
            URI uri = new URI(source.getApiUri());
            String domain = uri.getHost();
            isShared = domain.equals("api.github.com");
        } catch (URISyntaxException e) {
            throw new GithubHelperException(e.getMessage());
        }
        try {
            GitHubBuilder builder = new GitHubBuilder()
                    .withPassword(
                            credentials.getUsername(), credentials.getPassword().getPlainText())
                    .withEndpoint(source.getApiUri());
            if (isShared) {
                Proxy proxy = getProxy();
                builder = builder.withProxy(proxy);
            }
            return builder.build();
        } catch (IOException e) {
            throw new GithubHelperException(e.getMessage());
        }
    }

    private Proxy getProxy() {
        var jenkins = Jenkins.getInstanceOrNull();
        ProxyConfiguration proxyConfiguration;
        if (jenkins == null) {
            throw new GithubHelperException("Unable to get jenkins instance object.");
        }
        proxyConfiguration = jenkins.getProxy();
        if (proxyConfiguration == null) {
            throw new GithubHelperException("Unable to get jenkins proxy configuration.");
        }
        InetSocketAddress sa = new InetSocketAddress(proxyConfiguration.getName(), proxyConfiguration.getPort());
        return new Proxy(Proxy.Type.HTTP, sa);
    }

    @Override
    public String getCommitStatus(GitHub github, String repoName, String sha, String context) {
        try {
            GHRepository repo = github.getRepository(repoName);
            PagedIterable<GHCommitStatus> statuses = repo.listCommitStatuses(sha);
            GHCommitStatus status = null;
            for (GHCommitStatus s : statuses) {
                if (s.getContext().equals(context)) {
                    if (status == null
                            || s.getCreatedAt().getTime()
                                    > status.getCreatedAt().getTime()) {
                        status = s;
                    }
                }
            }
            if (status == null) {
                throw new GithubHelperException("Commit status not found.");
            }
            return status.getState().name();
        } catch (IOException e) {
            throw new GithubHelperException(e.getMessage());
        }
    }
}
