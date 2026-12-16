import { FETCH_SERVER_BY_PRODUCT } from '../../../redux/slices/servers';
import { useAppSelector } from '../../../hooks/useSelector';
import { useReload } from '../../Common/Layout/Reload/useReload';

/**
 * Reload the server info
 */
export const Reload = () => {
  const productId = useAppSelector(state => state.product.id);
  useReload(
    'server info',
    FETCH_SERVER_BY_PRODUCT(productId),
    state => state.servers.fetchingTemplates || state.servers.fetchingServer,
  );
  return null;
};
