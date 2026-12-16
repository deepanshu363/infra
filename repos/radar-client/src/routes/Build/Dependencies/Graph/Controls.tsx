import { Button } from 'react-bootstrap';
import { DECREASE_GRAPH_DEPTH, INCREASE_GRAPH_DEPTH } from '../../../../redux/slices/build';
import { FaMinusCircle, FaPlusCircle } from 'react-icons/fa';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithDisabled } from '../../../Common/Form/WithDisabled';

export const Controls = () => {
  const dispatch = useDispatch();
  const depth = useAppSelector(state => state.build.graph.depth);
  return (
    <WithDisabled selector={state => state.build.graph.fetching}>
      Depth{' '}
      <Button size="sm" disabled={depth < 2} onClick={() => dispatch(DECREASE_GRAPH_DEPTH())}>
        <FaMinusCircle />
      </Button>
      <span style={{ width: 10, margin: 5 }}>{depth}</span>
      <Button size="sm" onClick={() => dispatch(INCREASE_GRAPH_DEPTH())}>
        <FaPlusCircle />
      </Button>
    </WithDisabled>
  );
};
