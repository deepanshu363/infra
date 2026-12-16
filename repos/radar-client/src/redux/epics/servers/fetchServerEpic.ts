import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import { FETCH_SERVER, FETCH_SERVER_FULFILLED, FETCH_SERVER_REJECTED } from '../../slices/servers';

export const fetchServerEpic = ajaxGetEpicFactory(
  (serverId: number) => `provisioning/server?serverId=${serverId}`,
  FETCH_SERVER,
  FETCH_SERVER_FULFILLED,
  FETCH_SERVER_REJECTED,
);
