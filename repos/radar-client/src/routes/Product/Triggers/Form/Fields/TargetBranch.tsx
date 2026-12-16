import { LoadingControl } from '../../../../Common/Form/LoadingControl';
import { SelectControl } from '../../../../Common/Form/SelectControl';
import { SET_TRIGGER_TARGET_BRANCH } from '../../../../../redux/slices/triggers';

export const TargetBranch = () => (
  <LoadingControl
    name="Target branch"
    error={state => state.jobs.branches.error}
    loading={state => state.jobs.branches.fetching}
  >
    <SelectControl
      name="Target branch"
      set={SET_TRIGGER_TARGET_BRANCH}
      groups={[{ selector: state => state.jobs.branches.data }]}
      selector={state => state.triggers.trigger.TargetBranch ?? ''}
      label={(b: string) => b}
      value={(b: string) => b}
      required
    />
  </LoadingControl>
);
