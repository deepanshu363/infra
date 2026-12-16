import { useAppSelector } from '../../../hooks/useSelector';

/**
 * Shows the job name at the top of the build page
 */
export const JobName = () => {
  const name = useAppSelector(state => state.build.record.data.BuildSystemJobName);
  if (!name || !name.trim().length) {
    return <>{'\u2013'}</>;
  } else {
    return <span title={name}>{name}</span>;
  }
};
