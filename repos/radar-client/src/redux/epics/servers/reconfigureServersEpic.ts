import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  RECONFIGURE_SERVERS,
  RECONFIGURE_SERVERS_FULFILLED,
  RECONFIGURE_SERVERS_REJECTED,
} from '../../slices/servers';

export const RECONFIGURE_SERVERS_API: Api = {
  action: 'reconfigure',
  controller: 'provisioning',
  method: 'bulkreconfigure',
};

export const reconfigureServersEpic = ajaxPostEpicFactory(
  RECONFIGURE_SERVERS_API,
  RECONFIGURE_SERVERS,
  RECONFIGURE_SERVERS_FULFILLED,
  RECONFIGURE_SERVERS_REJECTED,
  CANCEL,
  (_, state) => ({
    ...state.servers.server,
    ServerIds: state.servers.selectedServers.map(s => s.ServerId),
  }),
);
