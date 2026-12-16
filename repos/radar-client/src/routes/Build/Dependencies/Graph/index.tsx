import { DependencyGraph } from './DependencyGraph';
import { FETCH_BUILD_GRAPH } from '../../../../redux/slices/build';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithDelay } from '../../../Utility/WithDelay';
import { WithLoading } from '../../../Utility/WithLoading';

export const Graph = () => {
  const dispatch = useDispatch();
  const selected = useAppSelector(state => state.build.dependencies.selected === 'Graph');
  useEffect(() => {
    if (selected) {
      dispatch(FETCH_BUILD_GRAPH());
    }
  }, [dispatch, selected]);
  if (!selected) {
    return null;
  } else {
    return (
      <WithLoading
        what="dependency graph"
        error={state => state.build.graph.error}
        selector={state => !state.build.graph.ready && state.build.graph.fetching}
      >
        <WithDelay>
          <DependencyGraph />
        </WithDelay>
      </WithLoading>
    );
  }
};
