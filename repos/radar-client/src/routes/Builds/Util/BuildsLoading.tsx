import { useAppSelector } from '../../../hooks/useSelector';
import Loading from '../../Common/Loading';

export const BuildsLoading = () => {
  const fetching = useAppSelector(state => state.builds.fetching);
  const haveBuilds = useAppSelector(state => !!state.builds.builds);
  if (!haveBuilds && fetching) {
    return <Loading item="builds" style={{ margin: 15 }} />;
  } else {
    return null;
  }
};
