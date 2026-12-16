import { Action } from './Action';
import { MdCached } from 'react-icons/md';
import { REBOOT_SERVERS } from '../../../../redux/slices/servers';
import { REBOOT_SERVERS_API } from '../../../../redux/epics/servers/rebootServersEpic';

export const Reboot = () => (
  <Action action={REBOOT_SERVERS} api={REBOOT_SERVERS_API} icon={<MdCached />} title="Reboot" />
);
