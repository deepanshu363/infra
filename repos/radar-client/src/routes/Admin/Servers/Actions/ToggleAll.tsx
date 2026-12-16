import { TOGGLE_SERVERS } from '../../../../redux/slices/servers';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useRef } from 'react';

export const ToggleAll = () => {
  const dispatch = useDispatch();
  const all = useAppSelector(state => state.servers.servers.length);
  const selected = useAppSelector(state => state.servers.selectedServers.length);
  const toggleAllRef = useRef() as React.MutableRefObject<HTMLInputElement>;
  if (toggleAllRef?.current) {
    toggleAllRef.current.indeterminate = selected > 0 && selected < all;
  }
  return (
    <input
      type="checkbox"
      onChange={() => dispatch(TOGGLE_SERVERS())}
      checked={all === selected}
      ref={toggleAllRef}
    />
  );
};
