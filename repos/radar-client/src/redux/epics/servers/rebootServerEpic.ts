import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  REBOOT_SERVER,
  REBOOT_SERVER_FULFILLED,
  REBOOT_SERVER_REJECTED,
} from '../../slices/servers';

export const REBOOT_SERVER_API: Api = {
  action: 'reboot',
  controller: 'provisioning',
  method: 'reboot',
};

export const rebootServerEpic = ajaxPostEpicFactory(
  REBOOT_SERVER_API,
  REBOOT_SERVER,
  REBOOT_SERVER_FULFILLED,
  REBOOT_SERVER_REJECTED,
);
