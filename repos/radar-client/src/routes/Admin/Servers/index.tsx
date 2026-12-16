import { Actions } from './Actions/Actions';
import { DESTROY_SERVERS_API } from '../../../redux/epics/servers/destroyServersEpic';
import { EXECUTE_SCRIPT_API } from '../../../redux/epics/scripts/executeScriptEpic';
import {
  FETCH_SERVERS,
  RESET_SERVER,
  SET_FILTERED_SERVERS,
  TOGGLE_SERVER,
} from '../../../redux/slices/servers';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { OPEN_URL } from '../../../redux/actions/url';
import { PROVISION_SERVERS_API } from '../../../redux/epics/servers/provisionServersEpic';
import { REBOOT_SERVERS_API } from '../../../redux/epics/servers/rebootServersEpic';
import { RECONFIGURE_SERVERS_API } from '../../../redux/epics/servers/reconfigureServersEpic';
import { Server } from '../../../redux/slices/servers/types';
import { ServerSizeBadge } from './ServerSizeBadge';
import { SHOW_PRODUCT_SERVER_LOGS_MODAL } from '../../../redux/slices/modals';
import { Status } from './Actions/Status';
import { Toggle } from './Actions/Toggle';
import { ToggleAll } from './Actions/ToggleAll';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { useInterval } from 'react-use';
import { usePermissions } from '../../../hooks/usePermissions';

const action = (server: Server) => OPEN_URL(server.Url);

export const Servers = () => {
  const dispatch = useDispatch();
  useInterval(() => {
    dispatch(FETCH_SERVERS());
  }, 10000);
  useEffect(() => {
    return () => {
      dispatch(RESET_SERVER());
    };
  }, [dispatch]);
  const apis = [
    PROVISION_SERVERS_API,
    REBOOT_SERVERS_API,
    RECONFIGURE_SERVERS_API,
    EXECUTE_SCRIPT_API,
    DESTROY_SERVERS_API,
  ];
  // If the user has no permissions at all for performing
  // server actions, we will disable the first table column
  // that contains the checkboxes for selecting servers.
  const unless = usePermissions(apis).every(a => !a.allowed);
  return (
    <>
      <NoPermission apis={apis} item="servers" style={{ margin: 15, marginBottom: 0 }} />
      <MemoryTable<Server>
        actions={[<Actions />]}
        columns={builder =>
          builder
            .VIRTUAL({
              header: () => <ToggleAll />,
              render: server => <Toggle serverId={server.ServerId} />,
              action: server => TOGGLE_SERVER(server),
              style: { cursor: 'default' },
              unless,
            })
            .STRING({ field: 'ProductLongName', human: 'Product', action })
            .NULLABLE_STRING({ field: 'IP', action })
            .NULLABLE_STRING({ field: 'VMName', action })
            .STRING({ field: 'TemplateName', human: 'Template', long: 'template', action })
            .VERSION({ field: 'TemplateVersion', human: 'Version', action })
            .STRING({
              field: 'VMSize',
              human: 'Size',
              action,
              render: server => <ServerSizeBadge size={server.VMSize} />,
            })
            .STRING({
              field: 'Status',
              render: server => <Status server={server} />,
              action: server =>
                SHOW_PRODUCT_SERVER_LOGS_MODAL({
                  type: 'server',
                  id: server.ServerId,
                }),
            })
            .BOOLEAN({
              field: 'Active',
              action,
            })
        }
        fetch={FETCH_SERVERS()}
        help={true}
        id="servers"
        onChange={rows => dispatch(SET_FILTERED_SERVERS(rows))}
        selectors={{
          data: state => state.servers.servers,
          error: state => state.servers.error,
          fetching: state => state.servers.fetchingServers,
        }}
      />
    </>
  );
};
