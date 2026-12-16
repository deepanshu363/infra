import { ADD_PARAMETER } from '../../../../../redux/slices/webhook';
import { arrayEqualByProp } from '../../../../../utilities/comparators';
import { Button } from 'react-bootstrap';
import { MdAddCircleOutline } from 'react-icons/md';
import { useAppSelector } from '../../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const Add = () => {
  const dispatch = useDispatch();
  const availableParameters = useAppSelector(
    state =>
      state.jobs.parameters.data.filter(
        p => state.webhook.parameters.map(p => p.name).indexOf(p.name) === -1,
      ),
    arrayEqualByProp('name'),
  );
  return (
    <Button
      style={{ width: '100%' }}
      onClick={() => dispatch(ADD_PARAMETER(availableParameters[0]))}
      disabled={!availableParameters.length}
    >
      {availableParameters.length ? (
        <span>
          <MdAddCircleOutline /> Add parameter
        </span>
      ) : (
        'No parameters available'
      )}
    </Button>
  );
};
