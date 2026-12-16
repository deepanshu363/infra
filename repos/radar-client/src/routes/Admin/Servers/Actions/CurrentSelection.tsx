import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays the number of currently selected servers in the action bar.
 */
export const CurrentSelection = () => {
  const all = useAppSelector(state => state.servers.servers.length);
  const selected = useAppSelector(state => state.servers.selectedServers.length);
  return (
    <div
      data-testid="current-selection"
      className="bg-secondary"
      style={{
        borderRadius: 6,
        padding: '6px 12px',
        display: 'flex',
        flexDirection: 'column',
        flexWrap: 'nowrap',
        fontSize: 12,
        justifyContent: 'center',
        lineHeight: '1em',
        marginRight: 7,
        textAlign: 'center',
      }}
    >
      <div>
        {selected}/{all}
      </div>
      <div> selected</div>
    </div>
  );
};
