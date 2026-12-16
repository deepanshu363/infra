import capitalize from 'lodash/capitalize';
import lowerCase from 'lodash/lowerCase';
import {
  SET_JOB_ACTIVE,
  SET_JOB_COMPONENT,
  SET_JOB_FORK_TRUST,
  SET_JOB_GITHUB_INSTANCE,
  SET_JOB_NAME,
  SET_JOB_PR_FORK_HEAD,
  SET_JOB_PR_FORK_MERGE,
  SET_JOB_PR_ORIGIN_HEAD,
  SET_JOB_PR_ORIGIN_MERGE,
  SET_JOB_REPO_NAME,
  SET_JOB_REPO_OWNER,
  SET_JOB_SCM,
  SET_JOB_SCM_BRANCH_BUILD_STRATEGY,
  SET_JOB_SCM_DISCOVERY,
  SET_JOB_SCM_EXCLUDES,
  SET_JOB_SCM_INCLUDES,
  SET_JOB_SCM_NO_TRIGGER_BRANCH,
  SET_JOB_SCM_SCRIPT_PATH,
  SET_JOB_TYPE,
} from '../../../redux/slices/jobs';
import { BoolControl } from '../../Common/Form/BoolControl';
import { CheckboxesControl } from '../../Common/Form/CheckboxesControl';
import { Component } from '../../../redux/slices/launchpad/types';
import { EditModalProps } from '../../Modals/types';
import { GithubInstance } from '../../../redux/slices/jobs/types';
import { help } from './help';
import { NoPermission } from '../../Auth/NoPermission';
import { ProxyForm } from '../../Common/Form/ProxyForm';
import { RadioControl } from '../../Common/Form/RadioControl';
import { ReadonlyTextControl } from '../../Common/Form/ReadonlyTextControl';
import { RootState } from '../../../redux/store';
import { SelectControl } from '../../Common/Form/SelectControl';
import { ShowIf } from '../../Utility/Show';
import { TextControl } from '../../Common/Form/TextControl';
import { UPDATE_JOB_API } from '../../../redux/epics/jobs/updateJobEpic';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithDisabled } from '../../Common/Form/WithDisabled';

/**
 * Form for editing a docker image in a modal
 *
 * @param props The component props
 * @param props.operation `'create'` or `'edit'`
 */
export const EditJobForm = ({ operation }: EditModalProps) => {
  const jobId = useAppSelector(state => Number(state.jobs.job.id));
  const isGitPipelineActive = useAppSelector(
    state => state.jobs.job.type === 'pipeline' && state.jobs.job.scmProvider === 'git',
  );
  const isMultibranch = (state: RootState) =>
    state.jobs.job.scmProvider === 'github' || state.jobs.job.type === 'mb pipeline';
  return (
    <ProxyForm disabled={state => state.jobs.managing}>
      <ShowIf value={operation === 'edit'}>
        <NoPermission
          item="this job"
          apis={[UPDATE_JOB_API]}
          productId={state => state.product.id}
          style={{ marginBottom: 15 }}
        />
      </ShowIf>
      <SelectControl
        name="Component"
        help={help.components}
        set={SET_JOB_COMPONENT}
        groups={[
          {
            selector: state =>
              state.launchpad.products
                .find(p => p.ProductID === state.product.id)
                ?.ComponentConfigs.filter(c => c.Active)
                .sort((a, b) => a.LongName.localeCompare(b.LongName)) ?? [],
          },
        ]}
        selector={state => String(state.jobs.job.componentConfigId || '')}
        label={(c: Component) => c.LongName}
        value={(c: Component) => c.Id.toString()}
        required
      />
      <WithDisabled selector={state => !Boolean(state.jobs.job.componentConfigId)}>
        <TextControl
          name="Job name"
          help={help.name}
          set={SET_JOB_NAME}
          selector={state => state.jobs.job.name}
          placeholder="E.g.: my_job"
        />
        <SelectControl
          name="GitHub instance"
          help={help.githubInstance}
          set={SET_JOB_GITHUB_INSTANCE}
          groups={[{ selector: state => state.jobs.githubInstances.data }]}
          selector={state => String(state.jobs.job.githubInstanceId || '')}
          label={(g: GithubInstance) => g.Name}
          value={(g: GithubInstance) => g.Id.toString()}
        />
        <RadioControl
          name="SCM"
          help={help.scmProvider}
          set={SET_JOB_SCM}
          selector={state => state.jobs.job.scmProvider}
          options={[
            { value: 'github', label: 'GitHub' },
            { value: 'git', label: 'Git' },
          ]}
        />
        <TextControl
          name="Repository owner"
          help={help.repoOwner}
          set={SET_JOB_REPO_OWNER}
          selector={state => state.jobs.job.repoOwner}
          placeholder="E.g.: trellix-products"
        />
        <TextControl
          name="Repository name"
          help={help.repoName}
          set={SET_JOB_REPO_NAME}
          selector={state => state.jobs.job.repoName}
          placeholder="E.g.: sample_repo"
        />
        <ShowIf value={state => state.jobs.job.scmProvider === 'github'}>
          <CheckboxesControl
            name="Pull requests from"
            help={help.prOptions.main}
            options={[
              {
                label: 'Origin head',
                help: help.prOptions.originHead,
                set: SET_JOB_PR_ORIGIN_HEAD,
                selector: state => state.jobs.job.buildOriginPRHead,
              },
              {
                label: 'Origin merge',
                help: help.prOptions.originMerge,
                set: SET_JOB_PR_ORIGIN_MERGE,
                selector: state => state.jobs.job.buildOriginPRMerge,
              },
              {
                label: 'Fork head',
                help: help.prOptions.forkHead,
                set: SET_JOB_PR_FORK_HEAD,
                selector: state => state.jobs.job.buildForkPRHead,
              },
              {
                label: 'Fork merge',
                help: help.prOptions.forkMerge,
                set: SET_JOB_PR_FORK_MERGE,
                selector: state => state.jobs.job.buildForkPRMerge,
              },
            ]}
          />
          <ShowIf
            value={state => state.jobs.job.buildForkPRHead || state.jobs.job.buildForkPRMerge}
          >
            <RadioControl
              name="Fork discovery trust level"
              help={help.buildForkTrust.main}
              set={SET_JOB_FORK_TRUST}
              selector={state => state.jobs.job.buildForkTrust}
              options={[
                {
                  value: 'Nobody',
                  label: 'Nobody',
                  help: help.buildForkTrust.nobody,
                },
                {
                  value: 'Permission',
                  label: 'Users with write access',
                  help: help.buildForkTrust.permission,
                },
                {
                  value: 'Contributors',
                  label: 'Contributors',
                  help: help.buildForkTrust.contributors,
                },
                { value: 'Everyone', label: 'Everyone', help: help.buildForkTrust.everyone },
              ]}
            />
          </ShowIf>
        </ShowIf>
        <ShowIf value={state => state.jobs.job.scmProvider === 'git'}>
          <RadioControl
            name="Job type"
            help={help.type}
            set={SET_JOB_TYPE}
            selector={state => state.jobs.job.type}
            options={[
              { value: 'mb pipeline', label: 'Multi-branch' },
              { value: 'pipeline', label: 'Pipeline' },
            ]}
            disabled={Boolean(jobId)}
          />
        </ShowIf>
        <TextControl
          name="Jenkinsfile path"
          help={{
            ...help.scmScriptPath,
            style: isGitPipelineActive ? { top: undefined, bottom: 30 } : {},
          }}
          set={SET_JOB_SCM_SCRIPT_PATH}
          selector={state => state.jobs.job.scmScriptPath}
          placeholder="E.g.: Jenkinsfile"
        />
        <ShowIf value={isMultibranch}>
          <RadioControl
            name="Discovery"
            help={help.discovery}
            set={SET_JOB_SCM_DISCOVERY}
            selector={state => state.jobs.job.scmDiscovery}
            options={[
              { value: 'branches', label: 'Branches' },
              { value: 'tags', label: 'Tags' },
              { value: 'both', label: 'Both' },
            ]}
          />
        </ShowIf>
        <TextControl
          name="Includes"
          help={{
            ...help.scmIncludes,
            style: isGitPipelineActive ? { top: undefined, bottom: 30 } : {},
          }}
          set={SET_JOB_SCM_INCLUDES}
          selector={state => state.jobs.job.scmIncludes}
          placeholder="E.g.: master"
        />
        <ShowIf value={isMultibranch}>
          <TextControl
            name="Excludes"
            help={help.scmExcludes}
            set={SET_JOB_SCM_EXCLUDES}
            selector={state => state.jobs.job.scmExcludes}
            placeholder="E.g.: master"
            required={false}
          />
          <TextControl
            name="Suppress trigger for branch"
            help={{
              content: help.noScmTriggerBranch,
              style: { top: undefined, width: 600, bottom: 30 },
            }}
            set={SET_JOB_SCM_NO_TRIGGER_BRANCH}
            selector={state => state.jobs.job.noScmTriggerBranch}
            placeholder="E.g.: *"
            required={false}
          />
          <SelectControl
            mode="Select"
            name="Branch build strategy"
            help={{
              content: help.branchBuildStrategy,
              style: { top: undefined, bottom: 30 },
            }}
            set={SET_JOB_SCM_BRANCH_BUILD_STRATEGY}
            selector={state => state.jobs.job.branchBuildStrategy ?? ''}
            groups={[
              {
                selector: state => state.jobs.branchBuildStrategies[state.jobs.job.scmProvider],
              },
            ]}
            label={(j: string) => capitalize(lowerCase(j))}
            value={(j: string) => j}
          />
        </ShowIf>
        <ShowIf value={state => Boolean(state.jobs.job.remoteAuthToken)}>
          <ReadonlyTextControl
            name="Remote token"
            help={help.remoteAuthToken}
            selector={state => String(state.jobs.job.remoteAuthToken)}
          />
        </ShowIf>
        <ShowIf value={state => !isMultibranch(state) && Boolean(state.jobs.job.id)}>
          <BoolControl
            name="Active"
            help={{ content: help.active, style: { top: undefined, bottom: 30 } }}
            set={SET_JOB_ACTIVE}
            selector={state => state.jobs.job.active}
          />
        </ShowIf>
      </WithDisabled>
    </ProxyForm>
  );
};
