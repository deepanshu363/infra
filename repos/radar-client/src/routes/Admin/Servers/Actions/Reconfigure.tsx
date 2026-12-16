import { Action } from './Action';
import { MdBuild } from 'react-icons/md';
import { RECONFIGURE_SERVERS } from '../../../../redux/slices/servers';
import { RECONFIGURE_SERVERS_API } from '../../../../redux/epics/servers/reconfigureServersEpic';

export const Reconfigure = () => (
  <Action
    action={RECONFIGURE_SERVERS}
    api={RECONFIGURE_SERVERS_API}
    icon={<MdBuild />}
    title="Reconfigure"
  />
);
