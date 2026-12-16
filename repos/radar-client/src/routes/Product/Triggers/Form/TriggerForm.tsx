import { EditModalProps } from '../../../Modals/types';
import { isMultibranch } from '../../../../redux/slices/triggers/helpers';
import { JobHelp } from './Help/JobHelp';
import { MilestoneHelp } from './Help/MilestoneHelp';
import { Name } from './Fields/Name';
import { NoEditPermission } from './NoEditPermission';
import { Parameters } from './Parameters/Parameters';
import { ParametersHelp } from './Help/ParametersHelp';
import { ProxyForm } from '../../../Common/Form/ProxyForm';
import { Section } from './Section';
import { ShowIf } from '../../../Utility/Show';
import { SourceComponent } from './Fields/SourceComponent';
import { SourceMilestone } from './Fields/SourceMilestone';
import { SourceProduct } from './Fields/SourceProduct';
import { SourceVersion } from './Fields/SourceVersion';
import { TargetBranch } from './Fields/TargetBranch';
import { TargetComponent } from './Fields/TargetComponent';
import { TargetJob } from './Fields/TargetJob';
import { TargetProduct } from './Fields/TargetProduct';
import { WithDisabled } from '../../../Common/Form/WithDisabled';
import { WithFormData } from './WithFormData';

/**
 * The edit trigger form that is displayed in a modal dialog
 *
 * @param props The component props
 * @param props.operation `create` or `edit`
 */
export const TriggerForm = ({ operation }: EditModalProps) => (
  <WithFormData>
    <NoEditPermission operation={operation} />
    <ProxyForm disabled={state => state.triggers.managing}>
      <Name />
      <Section name="When this milestone is reached" help={<MilestoneHelp />}>
        <SourceProduct />
        <WithDisabled selector={state => !state.triggers.trigger.SourceProductId}>
          <SourceComponent />
          <WithDisabled selector={state => !state.triggers.trigger.SourceConfigId}>
            <SourceVersion />
            <SourceMilestone />
          </WithDisabled>
        </WithDisabled>
      </Section>
      <Section name="Trigger this job" help={<JobHelp />}>
        <TargetProduct />
        <TargetComponent />
        <WithDisabled selector={state => !state.triggers.trigger.TargetConfigId}>
          <TargetJob />
          <ShowIf value={isMultibranch}>
            <TargetBranch />
          </ShowIf>
        </WithDisabled>
      </Section>
      <Section name="With these parameters" help={<ParametersHelp />} direction="up">
        <Parameters />
      </Section>
    </ProxyForm>
  </WithFormData>
);
