import { Link } from 'wouter';
import { Subtitle, SubtitleProps } from './Subtitle';
import { titleToHash } from './helpers';
import { useState } from 'react';

type HashTabProps = SubtitleProps & {
  active: boolean;
  title: string;
};

/**
 * A tab to be displayed in a menu, routed via `location.hash`.
 * Child of `Tabs`.
 *
 * @param props The component props
 * @param props.title The title of the tab
 * @param props.active Whether the tab is active
 * @param props.subtitle The component props
 * @param props.item The type of item we are displaying the count for,
 *                   if the subtitle redux selector returns a number
 */
export const HashTab = ({ active, title, subtitle, item }: HashTabProps) => {
  const [hovered, setHovered] = useState(false);
  return (
    <div>
      <div
        className="border-3 border-bottom border-gray"
        style={{ position: 'absolute', top: 58, width: 10000 }}
      ></div>
      <Link
        to={titleToHash(title)}
        className={
          active || hovered
            ? 'bg-body border-3  border-bottom border-primary'
            : 'bg-body border-3  border-bottom border-gray'
        }
        style={{
          alignItems: 'center',
          cursor: active ? 'default' : 'pointer',
          display: 'flex',
          flexDirection: 'column',
          height: 61,
          padding: '12px 15px 11px',
          textDecoration: 'none',
          transition: 'color 150ms, border 150ms',
        }}
        onMouseEnter={() => setHovered(true)}
        onMouseLeave={() => setHovered(false)}
      >
        <div
          style={{
            display: 'flex',
            fontWeight: active ? 'bold' : undefined,
          }}
        >
          {title}
        </div>
        <div className="text-body" style={{ display: 'flex', fontSize: 12 }}>
          <Subtitle item={item} subtitle={subtitle} />
        </div>
      </Link>
    </div>
  );
};
