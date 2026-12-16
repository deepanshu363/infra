import {
  COLLAPSE_ALL_NAVIGATION_NODES,
  FETCH_NAVIGATION,
  TOGGLE_FAVORITES,
} from '../../../redux/slices/navigation';
import { Control } from './Control';
import { Help } from '../Help';
import { MdFavorite, MdInfoOutline, MdRefresh, MdWarning } from 'react-icons/md';
import { SHOW_POPUP_MODAL } from '../../../redux/slices/modals';
import { useAppSelector } from '../../../hooks/useSelector';
import { VscCollapseAll } from 'react-icons/vsc';

/**
 * Navigation controls that allow the user to:
 * - Reload the navigation data
 * - Collapse all open nodes in the pagination
 * - Display the filter help in a modal
 */
export const Controls = () => {
  const error = useAppSelector(state => state.navigation.filterError);
  const favorites = useAppSelector(state => state.navigation.favorites);
  return (
    <div
      className="text-muted"
      style={{
        cursor: 'pointer',
        fontSize: 12,
        width: 10000,
        height: 25,
        overflow: 'hidden',
      }}
    >
      <Control
        icon={<MdFavorite />}
        name="Favorites"
        action={TOGGLE_FAVORITES()}
        className={favorites ? 'text-danger' : undefined}
      />
      <Control icon={<MdRefresh />} name="Reload" action={FETCH_NAVIGATION()} />
      <Control icon={<VscCollapseAll />} name="Collapse" action={COLLAPSE_ALL_NAVIGATION_NODES()} />
      <Control
        icon={error ? <MdWarning /> : <MdInfoOutline />}
        name="Help"
        action={SHOW_POPUP_MODAL({
          title: 'Navigation filter',
          message: <Help />,
          width: 1280,
        })}
        className={error ? 'text-danger' : undefined}
      />
    </div>
  );
};
