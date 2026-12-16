import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  PROVISION_SERVER,
  PROVISION_SERVER_FULFILLED,
  PROVISION_SERVER_REJECTED,
} from '../../slices/servers';
import { provisionServerEpic, PROVISION_SERVER_API } from './provisionServerEpic';

ajaxPostEpicTester(
  { provisionServerEpic },
  PROVISION_SERVER_API,
  PROVISION_SERVER,
  PROVISION_SERVER_FULFILLED,
  PROVISION_SERVER_REJECTED,
  CANCEL,
  [
    {
      request: { ProductId: 123 },
      state: { servers: { server: { Name: 'DUMMY' } } },
      mapped: { ProductId: 123, Name: 'DUMMY' },
    },
  ],
);
