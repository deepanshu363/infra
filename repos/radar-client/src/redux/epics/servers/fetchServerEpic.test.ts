import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { FETCH_SERVER, FETCH_SERVER_FULFILLED, FETCH_SERVER_REJECTED } from '../../slices/servers';
import { fetchServerEpic } from './fetchServerEpic';

ajaxGetEpicTester(
  { fetchServerEpic },
  [
    {
      payload: 123,
      url: 'provisioning/server?serverId=123',
    },
  ],
  FETCH_SERVER,
  FETCH_SERVER_FULFILLED,
  FETCH_SERVER_REJECTED,
);
