import { HIDE_MENU, TOGGLE_MENU } from '../../../../redux/slices/navigation';
import { MdMenu } from 'react-icons/md';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useState } from 'react';

/**
 * The menu button is shown on the left side of the page header
 */
export const MenuButton = () => {
  const dispatch = useDispatch();
  const open = useAppSelector(state => state.navigation.open);
  const [hovered, setHovered] = useState(false);
  return (
    <button
      onBlur={() => dispatch(HIDE_MENU())}
      onClick={e => {
        e.preventDefault();
        e.currentTarget.focus();
        dispatch(TOGGLE_MENU());
      }}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      className={
        hovered || open ? 'bg-secondary text-white' : 'bg-secondary bg-opacity-50 text-white'
      }
      style={{
        alignSelf: 'center',
        border: 'none',
        borderRadius: 32,
        cursor: 'pointer',
        height: 32,
        marginRight: 5,
        outline: 'none',
        padding: 5,
        transition: 'all 150ms',
        width: 32,
      }}
    >
      <MdMenu style={{ fontSize: 22, verticalAlign: -8 }} />
    </button>
  );
};
