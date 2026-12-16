import { FETCH_NAVIGATION } from '../../redux/slices/navigation';
import { Tree } from './Tree';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithLoading } from '../Utility/WithLoading';

/**
 * Wrapped navigation tree with associated controls.
 */
export const Navigation = () => {
  const dispatch = useDispatch();
  useEffect(() => {
    dispatch(FETCH_NAVIGATION());
  }, [dispatch]);
  return (
    <div
      style={{
        height: 'calc(100vh - 106px)',
        whiteSpace: 'nowrap',
        overflow: 'auto',
      }}
    >
      <div style={{ minWidth: '100%', width: 'fit-content' }}>
        <WithLoading
          what="the navigation"
          selector={state => state.navigation.fetching}
          error={state => state.navigation.error}
        >
          <Tree />
        </WithLoading>
      </div>
    </div>
  );
};
