import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  RECONFIGURE_SERVER,
  RECONFIGURE_SERVER_FULFILLED,
  RECONFIGURE_SERVER_REJECTED,
} from '../../slices/servers';
import { reconfigureServerEpic, RECONFIGURE_SERVER_API } from './reconfigureServerEpic';

ajaxPostEpicTester(
  { reconfigureServerEpic },
  RECONFIGURE_SERVER_API,
  RECONFIGURE_SERVER,
  RECONFIGURE_SERVER_FULFILLED,
  RECONFIGURE_SERVER_REJECTED,
);
