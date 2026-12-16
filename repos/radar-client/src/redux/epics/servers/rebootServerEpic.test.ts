import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  REBOOT_SERVER,
  REBOOT_SERVER_FULFILLED,
  REBOOT_SERVER_REJECTED,
} from '../../slices/servers';
import { rebootServerEpic, REBOOT_SERVER_API } from './rebootServerEpic';

ajaxPostEpicTester(
  { rebootServerEpic },
  REBOOT_SERVER_API,
  REBOOT_SERVER,
  REBOOT_SERVER_FULFILLED,
  REBOOT_SERVER_REJECTED,
);
