import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  DESTROY_SERVER,
  DESTROY_SERVER_FULFILLED,
  DESTROY_SERVER_REJECTED,
} from '../../slices/servers';
import { destroyServerEpic, DESTROY_SERVER_API } from './destroyServerEpic';

ajaxPostEpicTester(
  { destroyServerEpic },
  DESTROY_SERVER_API,
  DESTROY_SERVER,
  DESTROY_SERVER_FULFILLED,
  DESTROY_SERVER_REJECTED,
);
