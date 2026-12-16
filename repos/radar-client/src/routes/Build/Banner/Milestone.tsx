import { ColoredMilestone } from '../../Build/Common/ColoredMilestone';
import { useAppSelector } from '../../../hooks/useSelector';

/**
 * Shows the current milestone at the top of the build page
 */
export const Milestone = () => {
  const value = useAppSelector(state => state.build.report.data.MileStone);
  return <ColoredMilestone>{value}</ColoredMilestone>;
};
