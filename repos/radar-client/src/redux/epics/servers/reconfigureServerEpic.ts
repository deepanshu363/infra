import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  RECONFIGURE_SERVER,
  RECONFIGURE_SERVER_FULFILLED,
  RECONFIGURE_SERVER_REJECTED,
} from '../../slices/servers';

export const RECONFIGURE_SERVER_API: Api = {
  action: 'reconfigure',
  controller: 'provisioning',
  method: 'reconfigure',
};

export const reconfigureServerEpic = ajaxPostEpicFactory(
  RECONFIGURE_SERVER_API,
  RECONFIGURE_SERVER,
  RECONFIGURE_SERVER_FULFILLED,
  RECONFIGURE_SERVER_REJECTED,
);
