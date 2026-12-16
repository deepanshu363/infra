import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  RECONFIGURE_SERVERS,
  RECONFIGURE_SERVERS_FULFILLED,
  RECONFIGURE_SERVERS_REJECTED,
} from '../../slices/servers';
import { reconfigureServersEpic, RECONFIGURE_SERVERS_API } from './reconfigureServersEpic';

ajaxPostEpicTester(
  { reconfigureServersEpic },
  RECONFIGURE_SERVERS_API,
  RECONFIGURE_SERVERS,
  RECONFIGURE_SERVERS_FULFILLED,
  RECONFIGURE_SERVERS_REJECTED,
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
