import { OtherBuild } from './OtherBuild';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays the link to the next build.
 */
export const NextBuild = () => {
  const link = useAppSelector(state => state.build.report.data.Next);
  return <OtherBuild name="next" link={link} />;
};
