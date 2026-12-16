import { Message } from '../Common/Message';
import { Node } from './Node';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * Wrapper for the nodes in the navigation tree.
 * This one sits between Navigation and Node.
 */
export const Tree = () => {
  const data = useAppSelector(state => {
    if (state.navigation.favorites) {
      return state.navigation.data.filter(a => a.isFavorite);
    } else {
      return state.navigation.data;
    }
  }, shallowEqual);
  const haveNodes = useAppSelector(state => state.navigation.haveNodes);
  return (
    <div>
      <div style={{ padding: '15px', display: haveNodes ? 'none' : 'block' }}>
        <Message variant="info">No items found</Message>
      </div>
      <div>
        {data.map(item => (
          <Node key={item.shortName} item={item} path="" offset={8} />
        ))}
      </div>
    </div>
  );
};
