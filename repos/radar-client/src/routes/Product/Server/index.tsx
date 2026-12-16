import {
  FETCH_SERVER_BY_PRODUCT,
  FETCH_TEMPLATES,
  RESET_SERVER,
} from '../../../redux/slices/servers';
import { Reload } from './Reload';
import { ServerActions } from './ServerActions';
import { ServerForm } from './ServerForm';
import { ServerInfo } from './ServerInfo';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithDelay } from '../../Utility/WithDelay';
import { WithLoading } from '../../Utility/WithLoading';
import { useAppSelector } from '../../../hooks/useSelector';

/**
 * Top level component for product server management
 */
export const Server = () => {
  const dispatch = useDispatch();
  const productId = useAppSelector(state => state.product.id);
  useEffect(() => {
    dispatch(FETCH_SERVER_BY_PRODUCT(productId));
    dispatch(FETCH_TEMPLATES());
    return () => {
      dispatch(RESET_SERVER());
    };
  }, [dispatch, productId]);
  return (
    <WithDelay>
      <Reload />
      <WithLoading
        what="server"
        selector={state => state.servers.fetchingServer || state.servers.fetchingTemplates}
        error={state => state.servers.error}
      >
        <ServerInfo />
        <ServerActions />
        <ServerForm />
      </WithLoading>
    </WithDelay>
  );
};
