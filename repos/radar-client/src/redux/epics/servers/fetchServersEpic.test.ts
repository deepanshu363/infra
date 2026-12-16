import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_SERVERS,
  FETCH_SERVERS_FULFILLED,
  FETCH_SERVERS_REJECTED,
} from '../../slices/servers';
import { fetchServersEpic } from './fetchServersEpic';

ajaxGetEpicTester(
  { fetchServersEpic },
  'product/servers',
  FETCH_SERVERS,
  FETCH_SERVERS_FULFILLED,
  FETCH_SERVERS_REJECTED,
);
