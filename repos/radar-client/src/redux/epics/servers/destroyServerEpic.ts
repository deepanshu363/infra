import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  DESTROY_SERVER,
  DESTROY_SERVER_FULFILLED,
  DESTROY_SERVER_REJECTED,
} from '../../slices/servers';

export const DESTROY_SERVER_API: Api = {
  action: 'destroy',
  controller: 'provisioning',
  method: 'destroy',
};

export const destroyServerEpic = ajaxPostEpicFactory(
  DESTROY_SERVER_API,
  DESTROY_SERVER,
  DESTROY_SERVER_FULFILLED,
  DESTROY_SERVER_REJECTED,
);
