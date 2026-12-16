import { Job } from '../../../../../redux/slices/jobs/types';
import { LoadingControl } from '../../../../Common/Form/LoadingControl';
import { SelectControl } from '../../../../Common/Form/SelectControl';
import { SET_TRIGGER_TARGET_JOB } from '../../../../../redux/slices/triggers';
import { stringSelector } from '../../../../../redux/helpers/selectors';

export const TargetJob = () => (
  <LoadingControl
    name="Target job"
    error={state => state.jobs.jobs.error}
    loading={state => state.jobs.jobs.fetching}
  >
    <SelectControl
      name="Target job"
      set={SET_TRIGGER_TARGET_JOB}
      groups={[{ selector: state => state.jobs.jobs.data }]}
      selector={state => stringSelector(state.triggers.trigger.TargetJobId)}
      label={(t: Job) => t.Name}
      value={(t: Job) => String(t.Id)}
      required
    />
  </LoadingControl>
);
