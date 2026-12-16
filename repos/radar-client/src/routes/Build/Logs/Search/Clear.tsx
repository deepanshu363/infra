import { Button } from 'react-bootstrap';
import { MdClear } from 'react-icons/md';
import { SET_QUERY } from '../../../../redux/slices/logs';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays a button that clears the search query
 */
export const Clear = () => {
  const dispatch = useDispatch();
  const disabled = useAppSelector(state => state.logs.query.length === 0);
  return (
    <Button
      variant="danger"
      disabled={disabled}
      onClick={() => dispatch(SET_QUERY(''))}
      style={{ padding: '6px 8px' }}
    >
      <MdClear />
    </Button>
  );
};
