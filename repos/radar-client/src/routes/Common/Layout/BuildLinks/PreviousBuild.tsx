import { OtherBuild } from './OtherBuild';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays the link to the previous build.
 */
export const PreviousBuild = () => {
  const link = useAppSelector(state => state.build.report.data.Previous);
  return <OtherBuild name="previous" link={link} />;
};
