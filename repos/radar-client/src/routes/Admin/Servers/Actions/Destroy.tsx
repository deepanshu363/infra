import { Action } from './Action';
import { DESTROY_SERVERS } from '../../../../redux/slices/servers';
import { MdDelete } from 'react-icons/md';
import { DESTROY_SERVERS_API } from '../../../../redux/epics/servers/destroyServersEpic';

export const Destroy = () => (
  <Action
    action={DESTROY_SERVERS}
    api={DESTROY_SERVERS_API}
    icon={<MdDelete />}
    title="Destroy"
    type="danger"
  />
);
