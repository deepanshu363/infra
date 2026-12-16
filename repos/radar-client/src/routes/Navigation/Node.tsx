import { Hovered } from '../Utility/Hovered';
import { Link } from 'wouter';
import { NavigationNode } from '../../redux/slices/navigation/types';
import { NodeIcon } from './NodeIcon';
import { SET_NAVIGATION_PATH_STATE } from '../../redux/slices/navigation';
import { shallowEqual, useDispatch } from 'react-redux';
import { useAppSelector } from '../../hooks/useSelector';
import { nextPath } from '../../redux/slices/navigation/helpers';

type NodeProps = {
  item: NavigationNode;
  path: string;
  offset: number;
};

/**
 * Recursively renders a node from the navigation tree.
 * Returns null if the node is hidden by the filter.
 *
 * @param props The component props
 * @param props.item The node to render
 * @param props.path The path to the parent element
 * @param props.offset The number of pixels to indent the node on the left
 */
export const Node = ({ item, path, offset }: NodeProps) => {
  const dispatch = useDispatch();
  path = nextPath(path, item);
  /**
   * While it may seem natural to store information about whether a node
   * is open, hidden or active in the node itself (item) doing so results
   * in poor performance as the useSelector hook in the parent component
   * Navigation will force a re-render of every single node on any change
   * to the state.
   *
   * Storing the node state in a separate object allows to re-render only
   * the nodes that have had a change to in their state, as the state is
   * retrieved in each node via the useSelector hooks below.
   *
   * This approach also has an additional benefit, where it is possible to
   * swap the object containing the states of nodes based on a condition,
   * in this case whether the filter is active.
   */
  const active = useAppSelector(state => state.navigation.activePath === path);
  const { open, hidden } = useAppSelector(
    state => state.navigation.paths[state.navigation.paths.current][path],
    shallowEqual,
  );
  if (hidden) {
    return null;
  } else {
    const openable = !!item.children?.length;
    return (
      <div>
        <Hovered>
          <Link
            to={path}
            onClick={() => {
              if (openable) {
                dispatch(SET_NAVIGATION_PATH_STATE({ path, state: !active || !open }));
              }
            }}
            style={{
              fontWeight: active ? 'bold' : undefined,
              display: 'block',
              padding: '4px 5px',
              paddingLeft: offset + 'px',
            }}
          >
            <NodeIcon active={active} openable={openable} open={open} /> {item.longName}
          </Link>
        </Hovered>
        {open &&
          item.children?.map(item => (
            <Node key={item.shortName} item={item} path={path} offset={offset + 18} />
          ))}
      </div>
    );
  }
};
