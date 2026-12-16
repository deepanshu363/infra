import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  PROVISION_SERVER,
  PROVISION_SERVER_FULFILLED,
  PROVISION_SERVER_REJECTED,
} from '../../slices/servers';
import { CANCEL } from '../../actions/cancel';
import { Api } from '../../helpers/types';

export const PROVISION_SERVER_API: Api = {
  action: 'provision',
  controller: 'provisioning',
  method: 'provision',
};

export const provisionServerEpic = ajaxPostEpicFactory(
  PROVISION_SERVER_API,
  PROVISION_SERVER,
  PROVISION_SERVER_FULFILLED,
  PROVISION_SERVER_REJECTED,
  CANCEL,
  (payload, state) => ({ ...state.servers.server, ...payload }),
);
