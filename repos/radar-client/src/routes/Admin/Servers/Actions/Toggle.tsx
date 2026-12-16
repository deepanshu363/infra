import { useAppSelector } from '../../../../hooks/useSelector';

type ToggleProps = {
  serverId: number;
};

export const Toggle = ({ serverId }: ToggleProps) => {
  const checked = useAppSelector(
    state => !!state.servers.selectedServers.find(s => s.ServerId === serverId),
  );
  return <input type="checkbox" onChange={() => null} checked={checked} />;
};
