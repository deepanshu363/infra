import { ButtonWithLoading } from '../Common/ButtonWithLoading';
import { FETCH_SERVER, FETCH_SERVER_BY_PRODUCT } from '../../redux/slices/servers';
import { Modal } from '../Common/Modal/Modal';
import { ServerLogs } from '../Admin/Servers/ServerLogs';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export type ServerLogsModalProps = {
  type: 'server' | 'product';
  id: number;
};

/**
 * Modal to display logs for a Server
 */
export const ServerLogsModal = () => {
  const dispatch = useDispatch();
  const props = useAppSelector(state => state.modals.productServerLogs);
  if (!props) {
    return null;
  }
  const action = props.type === 'product' ? FETCH_SERVER_BY_PRODUCT : FETCH_SERVER;
  return (
    <Modal
      title="Server logs"
      margin={0}
      width={860}
      submit={
        <ButtonWithLoading
          id="reload"
          disabled={state => state.servers.fetchingServer}
          onClick={() => dispatch(action(props.id))}
        >
          Reload
        </ButtonWithLoading>
      }
    >
      <ServerLogs />
    </Modal>
  );
};
