import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  DESTROY_SERVERS,
  DESTROY_SERVERS_FULFILLED,
  DESTROY_SERVERS_REJECTED,
} from '../../slices/servers';
import { destroyServersEpic, DESTROY_SERVERS_API } from './destroyServersEpic';

ajaxPostEpicTester(
  { destroyServersEpic },
  DESTROY_SERVERS_API,
  DESTROY_SERVERS,
  DESTROY_SERVERS_FULFILLED,
  DESTROY_SERVERS_REJECTED,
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
