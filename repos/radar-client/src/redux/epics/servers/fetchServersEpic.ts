import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_SERVERS,
  FETCH_SERVERS_FULFILLED,
  FETCH_SERVERS_REJECTED,
} from '../../slices/servers';

export const fetchServersEpic = ajaxGetEpicFactory(
  'product/servers',
  FETCH_SERVERS,
  FETCH_SERVERS_FULFILLED,
  FETCH_SERVERS_REJECTED,
);
