import { CSSProperties, memo } from 'react';
import { FaRocket, FaSignOutAlt } from 'react-icons/fa';
import { MdHome } from 'react-icons/md';
import { Option } from './Option';
import { useAppSelector } from '../../../hooks/useSelector';
import { Username } from './Username';
import { VscSettings } from 'react-icons/vsc';

const iconStyle: CSSProperties = {
  fontSize: 18,
  marginRight: 12,
  textAlign: 'center',
  verticalAlign: -4,
};

type MenuProps = {
  location: 'navigation' | 'main-page';
};

/**
 * The `Option`s displayed inside the `Menu`
 *
 * @param props The component props
 * @param props.location Where the `Menu` will be displayed
 */
export const Options = memo(({ location }: MenuProps) => {
  const open = useAppSelector(state => {
    const collapsed = state.navigation.width < 4;
    if ((!collapsed && location === 'main-page') || (collapsed && location === 'navigation')) {
      // Don't render the `Options` in the navigation, if its collapsed.
      // Don't render the `Options` in the main page, if the navigation is not collapsed.
      return false;
    } else {
      return state.navigation.open;
    }
  });
  return (
    <div
      className="border-bottom border-secondary"
      style={{
        // There is a hard-coded height of 188px for this container.
        // If you're adding or removing a menu item, add/remove 47px to/from that.
        height: open ? 188 : 0,
        opacity: open ? 1 : 0,
        overflow: 'hidden',
        position: 'absolute',
        transition: 'all 0.35s',
        width: location === 'main-page' ? 340 : '100vw',
        zIndex: 2000,
      }}
    >
      <Option to="/">
        <MdHome style={iconStyle} />
        Home
      </Option>
      <Option to="/Admin">
        <VscSettings style={iconStyle} />
        Admin
      </Option>
      <Option to="/Launchpad">
        <FaRocket style={iconStyle} />
        Launchpad
      </Option>
      <Option to="/Auth/SignOut">
        <FaSignOutAlt style={iconStyle} />
        Sign out <Username />
      </Option>
    </div>
  );
});
