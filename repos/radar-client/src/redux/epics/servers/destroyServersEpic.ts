import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  DESTROY_SERVERS,
  DESTROY_SERVERS_FULFILLED,
  DESTROY_SERVERS_REJECTED,
} from '../../slices/servers';

export const DESTROY_SERVERS_API: Api = {
  action: 'destroy',
  controller: 'provisioning',
  method: 'bulkdestroy',
};

export const destroyServersEpic = ajaxPostEpicFactory(
  DESTROY_SERVERS_API,
  DESTROY_SERVERS,
  DESTROY_SERVERS_FULFILLED,
  DESTROY_SERVERS_REJECTED,
  CANCEL,
  (_, state) => ({
    ...state.servers.server,
    ServerIds: state.servers.selectedServers.map(s => s.ServerId),
  }),
);
