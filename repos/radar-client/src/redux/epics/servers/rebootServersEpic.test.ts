import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  REBOOT_SERVERS,
  REBOOT_SERVERS_FULFILLED,
  REBOOT_SERVERS_REJECTED,
} from '../../slices/servers';
import { rebootServersEpic, REBOOT_SERVERS_API } from './rebootServersEpic';

ajaxPostEpicTester(
  { rebootServersEpic },
  REBOOT_SERVERS_API,
  REBOOT_SERVERS,
  REBOOT_SERVERS_FULFILLED,
  REBOOT_SERVERS_REJECTED,
  CANCEL,
  [
    {
      request: undefined,
      state: {
        servers: {
          server: { Name: 'DUMMY' },
          selectedServers: [{ ServerId: 1 }, { ServerId: 2 }, { ServerId: 3 }],
        },
      },
      mapped: { ServerIds: [1, 2, 3], Name: 'DUMMY' },
    },
  ],
);
