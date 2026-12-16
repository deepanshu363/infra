import { arrayEqualByProps } from '../../../utilities/comparators';
import { FETCH_SERVER, FETCH_SERVER_BY_PRODUCT, RESET_SERVER } from '../../../redux/slices/servers';
import { LocalTime } from '../../Utility/LocalTime';
import { Message } from '../../Common/Message';
import { ShowIf, ShowUnless } from '../../Utility/Show';
import { Table } from 'react-bootstrap';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithLoading } from '../../Utility/WithLoading';

export const ServerLogs = () => {
  const dispatch = useDispatch();
  const logs = useAppSelector(
    state => state.servers.server.Logs,
    arrayEqualByProps(['Timestamp', 'Message']),
  );
  const colors: { [key: string]: string } = {
    Warn: 'text-warning',
    Error: 'text-danger',
  };
  const props = useAppSelector(state => state.modals.productServerLogs);
  if (!props) {
    return null;
  }
  const action = props.type === 'product' ? FETCH_SERVER_BY_PRODUCT : FETCH_SERVER;
  useEffect(() => {
    dispatch(RESET_SERVER());
    dispatch(action(props.id));
  }, [dispatch, props.id]);
  return (
    <WithLoading
      what="server"
      selector={state => state.servers.fetchingServer && !state.servers.server.ProductId}
      error={state => state.servers.error}
    >
      <ShowUnless value={logs.length > 0}>
        <Message variant="info" style={{ margin: 15 }}>
          There are no logs to display.
        </Message>
      </ShowUnless>
      <ShowIf value={logs.length > 0}>
        <Table striped hover style={{ margin: 0 }}>
          <thead>
            <tr>
              <th style={{ borderBottomWidth: 1 }}>Timestamp</th>
              <th style={{ borderBottomWidth: 1 }}>Operation</th>
              <th style={{ borderBottomWidth: 1 }}>Type</th>
              <th style={{ borderBottomWidth: 1 }}>Message</th>
            </tr>
          </thead>
          <tbody>
            {logs.map((log, index) => (
              <tr key={index}>
                <td className={colors[log.Type]}>
                  <LocalTime utc={log.Timestamp} />
                </td>
                <td className={colors[log.Type]}>{log.Operation}</td>
                <td className={colors[log.Type]}>{log.Type}</td>
                <td className={colors[log.Type]} style={{ overflowWrap: 'anywhere' }}>
                  {log.Message}
                </td>
              </tr>
            ))}
          </tbody>
        </Table>
      </ShowIf>
    </WithLoading>
  );
};
