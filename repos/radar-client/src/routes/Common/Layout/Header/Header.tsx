import { Breadcrumbs } from './Breadcrumbs';
import { Dark } from './Dark';
import { Favorite } from './Favorite';
import { GetSupport } from './GetSupport';
import { MenuButton } from './MenuButton';
import { NextBuild } from '../BuildLinks/NextBuild';
import { PreviousBuild } from '../BuildLinks/PreviousBuild';
import { ReloadButton } from '../Reload/ReloadButton';

/**
 * This header is displayed at the top of each
 * page after a user has logged in
 */
export const Header = () => {
  return (
    <div
      className="bg-dark text-white border-bottom border-secondary"
      style={{
        display: 'flex',
        height: 47,
        padding: 9,
        width: '100%',
        fontSize: 14,
        fontWeight: 600,
        position: 'absolute',
        top: 0,
        left: 0,
      }}
    >
      <MenuButton />
      <Breadcrumbs />
      <div style={{ flexGrow: 1 }}></div>
      <PreviousBuild />
      <NextBuild />
      <Favorite />
      <ReloadButton />
      <Dark />
      <GetSupport />
    </div>
  );
};
