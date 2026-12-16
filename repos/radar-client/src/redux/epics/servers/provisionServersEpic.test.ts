import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  PROVISION_SERVERS,
  PROVISION_SERVERS_FULFILLED,
  PROVISION_SERVERS_REJECTED,
} from '../../slices/servers';
import { provisionServersEpic, PROVISION_SERVERS_API } from './provisionServersEpic';

ajaxPostEpicTester(
  { provisionServersEpic },
  PROVISION_SERVERS_API,
  PROVISION_SERVERS,
  PROVISION_SERVERS_FULFILLED,
  PROVISION_SERVERS_REJECTED,
  CANCEL,
  [
    {
      request: undefined,
      state: {
        servers: {
          server: { Name: 'DUMMY' },
          selectedServers: [{ ProductId: 1 }, { ProductId: 2 }, { ProductId: 3 }],
        },
      },
      mapped: { ProductIds: [1, 2, 3], Name: 'DUMMY' },
    },
  ],
);
