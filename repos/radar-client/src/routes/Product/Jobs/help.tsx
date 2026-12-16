import { MdInfo } from 'react-icons/md';

export const help = {
  main: (
    <div>
      <p>
        <strong>Create or edit a job in Jenkins</strong>
      </p>
      <p>
        To create a new job, select <code>New job</code> option from the job dropdown and fill in
        the rest of the fields. View the inline help for details on each field.
      </p>
      <p>
        To edit a job, select the name of the job to be updated from the dropdown and fill in the
        rest of the fields.
      </p>
      <p>
        Upon successful creation/update, the new or updated job will be created/updated in Jenkins.
        A link to the job will be displayed. If an error occurs, an error message will be displayed.
      </p>
    </div>
  ),
  components: (
    <div>
      <p>
        <strong>Component</strong>
      </p>
      <p>The component you wish to add the job to</p>
    </div>
  ),
  name: (
    <div>
      <p>
        <strong>Name</strong>
      </p>
      <p>This is the name for the job. This name is displayed in Jenkins and Radar.</p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  type: (
    <div>
      <p>
        <strong>Type</strong>
      </p>
      <p>The Jenkins job type. note that the job type cannot be changed after a job is created.</p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  scmProvider: (
    <div>
      <p>
        <strong>Source control management tool</strong>
      </p>
      <p>
        Choose the SCM used for your code repository. <code>GitHub</code> and <code>Git</code> are
        currently supported.
      </p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  repoName: (
    <div>
      <p>
        <strong>GitHub repository name</strong>
      </p>
      <p>The name of your GitHub repository</p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  repoOwner: (
    <div>
      <p>
        <strong>GitHub repository owner</strong>
      </p>
      <p>
        The name of your repository's owner. This is either a GitHub organisation or username. E.g.:
        <code>trellix-products</code>
      </p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  discovery: (
    <div>
      <p>
        <strong>Discovery</strong>
      </p>
      <p>
        Select <code>Branches</code> to discover the branches in your repository
      </p>
      <p>
        Select <code>Tags</code> to discover the tags in your repository
      </p>
      <p>
        Select <code>Both</code> to discover the tags and the branches in your repository
      </p>
    </div>
  ),
  scmScriptPath: (
    <div>
      <p>
        <strong>Jenkinsfile path</strong>
      </p>
      <p>The path to your Jenkinsfile(s) relative to the repository provided above</p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  scmIncludes: (
    <div>
      <p>
        <strong>Source code includes</strong>
      </p>
      <p>
        For Multi-branch jobs: The SCM branches or tags where your code is located. Wildcards are
        accepted. Defaults to <code>*</code>.
      </p>
      <p>For Pipeline jobs: The SCM branch where your code is located</p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  scmExcludes: (
    <div>
      <p>
        <strong>Source code excludes</strong>
      </p>
      <p>
        The SCM tags or branches you wish to exclude from Multi-branch jobs. Wildcards are accepted.
        Defaults to <code>''</code>.
      </p>
    </div>
  ),
  active: (
    <div>
      <p>
        <strong>Active</strong>
      </p>
      <p>
        Click <code>Yes</code> to enable the job
      </p>
      <p>
        Click <code>No</code> to disable the job
      </p>
    </div>
  ),
  prOptions: {
    main: (
      <div>
        <p>
          <strong>Pull requests from</strong>
        </p>
        <p>
          Selecting these options allows your job to automatically build from pull requests with any
          of the selected options.
        </p>
        <p>
          Leaving all checkboxes unchecked will not create any automatic builds from any type of
          pull request.
        </p>
      </div>
    ),
    originHead: (
      <p className="text-info">
        <MdInfo /> This option will build pull requests open from the origin repository.
      </p>
    ),
    originMerge: (
      <p className="text-info">
        <MdInfo /> This option will build pull requests open from the origin repository after
        merging them against the base branch that the pull request is open against.
      </p>
    ),
    forkHead: (
      <p className="text-info">
        <MdInfo /> This option will build pull requests open from forks.
      </p>
    ),
    forkMerge: (
      <p className="text-info">
        <MdInfo /> This option will build pull requests open from forks after merging the head
        against the base branch that the pull request is open against.
      </p>
    ),
  },
  buildForkTrust: {
    main: (
      <div>
        <p>
          <strong>Fork discovery trust level</strong>
        </p>
        <p>Sets the level of trust allowed for building from forks.</p>
        <p>
          <code>Users with write access</code> is the recommended option.
        </p>
      </div>
    ),
    nobody: (
      <p className="text-info">
        <MdInfo /> Pull requests from forks will all be treated as untrusted. This means that where
        Jenkins requires a trusted file (e.g. Jenkinsfile) the contents of that file will be
        retrieved from the target branch on the origin repository and not from the pull request
        branch on the fork repository.
      </p>
    ),
    permission: (
      <p className="text-info">
        <MdInfo /> Pull requests built from forks will be treated as trusted if and only if the fork
        owner has either Admin or Write permissions on the origin repository. This is the
        recommended policy.
      </p>
    ),
    contributors: (
      <p className="text-info">
        <p>
          <MdInfo /> Pull requests from collaborators to the origin repository will be treated as
          trusted, all other pull requests from fork repositories will be treated as untrusted. Note
          that if credentials used by Jenkins for scanning the repository does not have permission
          to query the list of collaborators to the origin repository then only the origin account
          will be treated as trusted - i.e. this will fall back to Nobody.
        </p>
        <p className="text-warning">
          NOTE: all collaborators are trusted, even if they are only members of a team with read
          permission.
        </p>
      </p>
    ),
    everyone: (
      <p className="text-info">
        <p>
          <MdInfo /> All pull requests from forks will be treated as trusted.
        </p>
        <p className="text-warning">
          NOTE: this option can be dangerous if used on a public repository.
        </p>
      </p>
    ),
  },
  remoteAuthToken: (
    <div>
      <p>
        <strong>Remote authentication token</strong>
      </p>
      <p>Required to remotely trigger the job from external sources.</p>
    </div>
  ),
  webhookUrl: (
    <div>
      <p>
        <strong>Webhook URL</strong>
      </p>
      <p>Use this URL to set up a webhook for your repository in Github.</p>
    </div>
  ),
  branchBuildStrategy: (
    <div>
      <p>
        <strong>Branch build strategy</strong>
      </p>
      <ul>
        <li>
          <code>Default</code> always schedules a build automatically.
        </li>
        <li>
          <code>Skip initial build on first branch indexing</code> Will not schedule a build
          automatically for a new branch.
        </li>
        <li>
          <code>Skip initial build when github checks are successful</code> Will not schedule a
          build automatically for a new branch when a <code>SUCCESS</code> status has already been
          reported into the GitHub checks for that commit. Only available for jobs of type{' '}
          <code>GitHub.</code>
        </li>
      </ul>
    </div>
  ),
  noScmTriggerBranch: (
    <div>
      <p>Suppress automatic triggering for this branch</p>
      <p>
        Enter the name of the branch that needs to be suppressed from automatic triggering.{' '}
        <b>Name matching is case insensitive</b>. This name can be a comma separated list of names.
        The name can include Ant style wildcards. Prefixing a name with ! will invert the match. (If
        you have an actual branch name that starts with ! or \\! you will need to escape it with a
        leading \\. The escape only applies to the first character of the name.)
      </p>
      <p>Some examples:</p>
      <ul>
        <li>
          <code>production</code> matches one and only one branch
        </li>
        <li>
          <code>sandbox/*</code> will match <code>sandbox/acme</code> but not{' '}
          <code>sandbox/coyote/wiley</code>
        </li>
        <li>
          <code>sandbox/**</code> will match <code>sandbox/acme</code> and{' '}
          <code>sandbox/coyote/wiley</code>
        </li>
        <li>
          <code>production,staging</code> matches two specific branches
        </li>
        <li>
          <code>production,staging*</code> matches the production branch and any branch starting
          with <code>staging</code>
        </li>
        <li>
          <code>!staging/**,staging/test/**</code> matches any branch that is not the staging
          branch, but will match the staging/test branches
        </li>
        <li>
          <code>\\!starts-with-invert</code> matches the branch with the name{' '}
          <code>!starts-with-invert</code>
        </li>
        <li>
          <code>\\\\!starts-with-escape</code> matches the branch with the name{' '}
          <code>\\!starts-with-escape</code>
        </li>
        <li>
          <code>\\escape-only-for-invert</code> matches the branch with the name{' '}
          <code>\\escape-only-for-invert</code>
        </li>
        <li>
          <code>no-internal-!-escape</code> matches the branch with the name{' '}
          <code>no-internal-!-escape</code>
        </li>
        <li>
          <code>no-internal-\\-escape</code> matches the branch with the name{' '}
          <code>no-internal-\\-escape</code>
        </li>
      </ul>
    </div>
  ),
  githubInstance: (
    <div>
      <p>
        <strong>GitHub instance</strong>
      </p>
      <p>Indicates which GitHub instance your repository is located on</p>
    </div>
  ),
};
