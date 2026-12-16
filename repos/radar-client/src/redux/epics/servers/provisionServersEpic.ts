import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  PROVISION_SERVERS,
  PROVISION_SERVERS_FULFILLED,
  PROVISION_SERVERS_REJECTED,
} from '../../slices/servers';

export const PROVISION_SERVERS_API: Api = {
  action: 'provision',
  controller: 'provisioning',
  method: 'bulkprovision',
};

export const provisionServersEpic = ajaxPostEpicFactory(
  PROVISION_SERVERS_API,
  PROVISION_SERVERS,
  PROVISION_SERVERS_FULFILLED,
  PROVISION_SERVERS_REJECTED,
  CANCEL,
  (_, state) => ({
    ...state.servers.server,
    ProductIds: state.servers.selectedServers.map(s => s.ProductId),
  }),
);
