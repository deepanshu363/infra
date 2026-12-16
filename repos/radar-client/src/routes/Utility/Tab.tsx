import startCase from 'lodash/startCase';
import { Link, useLocation } from 'wouter';
import { ReactNode, useState } from 'react';

type TabProps = {
  target: string;
  icon: ReactNode;
};

/**
 * A tab to be displayed in a menu. Child of `Tabs`.
 *
 * @param props The component props
 * @param props.target The URL to go to when clicked
 * @param props.icon The icon to display in the tab
 */
export const Tab = ({ target, icon }: TabProps) => {
  const [hovered, setHovered] = useState(false);
  const [location] = useLocation();
  const isActive = location === target;
  const name = startCase(target.split('/').pop());
  return (
    <div>
      <div
        className="border-3 border-bottom border-gray"
        style={{ position: 'absolute', top: 58, width: 10000 }}
      ></div>
      <Link
        to={target}
        className={
          isActive || hovered
            ? 'bg-body border-3 border-bottom border-primary'
            : 'bg-body border-3 border-bottom border-gray'
        }
        style={{
          alignItems: 'center',
          cursor: isActive ? 'default' : 'pointer',
          display: 'flex',
          height: 61,
          padding: '20px 15px',
          textDecoration: 'none',
          transition: 'color 150ms, border 150ms',
        }}
        onMouseEnter={() => setHovered(true)}
        onMouseLeave={() => setHovered(false)}
      >
        <span style={{ marginRight: 5 }}>{icon}</span> {name}
      </Link>
    </div>
  );
};
