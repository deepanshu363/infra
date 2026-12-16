import { Milestone } from '../../../../../redux/slices/launchpad/types';
import { SelectControl } from '../../../../Common/Form/SelectControl';
import { SET_TRIGGER_SOURCE_MILESTONE } from '../../../../../redux/slices/triggers';
import { stringSelector } from '../../../../../redux/helpers/selectors';

export const SourceMilestone = () => (
  <SelectControl
    name="Source milestone"
    set={SET_TRIGGER_SOURCE_MILESTONE}
    groups={[{ selector: state => state.launchpad.milestones }]}
    selector={state => stringSelector(state.triggers.trigger.SourceMilestoneId)}
    label={(t: Milestone) => t.BuildMilestoneName}
    value={(t: Milestone) => String(t.BuildMileStoneId)}
    required
  />
);
