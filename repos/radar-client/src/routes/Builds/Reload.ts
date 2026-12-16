import { FETCH_BUILDS } from '../../redux/slices/builds';
import { useReload } from '../Common/Layout/Reload/useReload';

export const Reload = () => {
  useReload('builds', FETCH_BUILDS(), state => state.builds.fetching);
  return null;
};
