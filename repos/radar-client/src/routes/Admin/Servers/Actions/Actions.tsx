import { CurrentSelection } from './CurrentSelection';
import { Destroy } from './Destroy';
import { Provision } from './Provision';
import { Reboot } from './Reboot';
import { Reconfigure } from './Reconfigure';
import { Scripts } from './Scripts';
import { useAppSelector } from '../../../../hooks/useSelector';

export const Actions = () => {
  const selected = useAppSelector(state => state.servers.selectedServers.length > 0);
  if (selected) {
    return (
      <div style={{ display: 'flex' }}>
        <CurrentSelection />
        <Provision />
        <Reboot />
        <Reconfigure />
        <Scripts />
        <Destroy />
      </div>
    );
  } else {
    return null;
  }
};
