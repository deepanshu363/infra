import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  REBOOT_SERVERS,
  REBOOT_SERVERS_FULFILLED,
  REBOOT_SERVERS_REJECTED,
} from '../../slices/servers';

export const REBOOT_SERVERS_API: Api = {
  action: 'reboot',
  controller: 'provisioning',
  method: 'bulkreboot',
};

export const rebootServersEpic = ajaxPostEpicFactory(
  REBOOT_SERVERS_API,
  REBOOT_SERVERS,
  REBOOT_SERVERS_FULFILLED,
  REBOOT_SERVERS_REJECTED,
  CANCEL,
  (_, state) => ({
    ...state.servers.server,
    ServerIds: state.servers.selectedServers.map(s => s.ServerId),
  }),
);
