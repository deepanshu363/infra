import { BoolControl } from '../../Common/Form/BoolControl';
import { SET_UPDATE_MILESTONE_TAG } from '../../../redux/slices/build';
import { useAppSelector } from '../../../hooks/useSelector';

export const TagGithubControl = () => {
  const milestone = useAppSelector(state =>
    state.build.milestones.data.find(
      m => m.BuildMilestoneName === state.build.milestoneForm.BuildMilestone,
    ),
  );
  if (!milestone || milestone.Actions.every(a => a.Name.toLowerCase().indexOf('github') === -1)) {
    return null;
  }
  return (
    <BoolControl
      name="Tag GitHub"
      selector={state => state.build.milestoneForm.TagGithub}
      set={SET_UPDATE_MILESTONE_TAG}
    />
  );
};
