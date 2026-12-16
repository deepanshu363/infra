import { Button } from 'react-bootstrap';
import { MdKeyboardArrowDown } from 'react-icons/md';
import { NEXT_MATCH } from '../../../../redux/slices/logs';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays a button that moves to the next result matched by the search query
 */
export const Next = () => {
  const dispatch = useDispatch();
  const disabled = useAppSelector(state => state.logs.matches.length === 0);
  return (
    <Button
      variant="secondary"
      disabled={disabled}
      onClick={() => dispatch(NEXT_MATCH())}
      style={{ borderRadius: 0, padding: '6px 8px' }}
    >
      <MdKeyboardArrowDown style={{ fontSize: 16, verticalAlign: -3 }} />
    </Button>
  );
};
