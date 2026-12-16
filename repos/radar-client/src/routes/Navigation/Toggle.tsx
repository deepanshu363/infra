import { FaChevronLeft, FaChevronRight } from 'react-icons/fa';
import { TOGGLE_NAVIGATION } from '../../redux/slices/navigation';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useState } from 'react';

/**
 * Allows the user to toggle whether
 * the navigation tree is displayed or not
 */
export const Toggle = () => {
  const dispatch = useDispatch();
  const [hovered, setHovered] = useState(false);
  const isCollapsed = useAppSelector(state => state.navigation.width < 4);
  return (
    <div
      className={hovered ? 'bg-primary text-white' : 'bg-secondary text-white'}
      style={{
        borderRadius: '0 6px 0 0',
        bottom: 0,
        cursor: 'pointer',
        fontSize: 20,
        fontWeight: 'bold',
        left: 0,
        padding: '0 3px 0 1px',
        position: 'absolute',
        transition: 'all 350ms',
        zIndex: 2000,
      }}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onClick={() => {
        setHovered(false);
        dispatch(TOGGLE_NAVIGATION());
      }}
      title={isCollapsed ? 'Show Menu' : 'Hide Menu'}
    >
      {isCollapsed ? (
        <FaChevronRight style={{ verticalAlign: -4 }} />
      ) : (
        <FaChevronLeft style={{ verticalAlign: -4 }} />
      )}
    </div>
  );
};
