import { Button } from 'react-bootstrap';
import { MdKeyboardArrowUp } from 'react-icons/md';
import { PREV_MATCH } from '../../../../redux/slices/logs';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays a button that moves to the previous result matched by the search query
 */
export const Prev = () => {
  const dispatch = useDispatch();
  const disabled = useAppSelector(state => state.logs.matches.length === 0);
  return (
    <Button
      variant="secondary"
      disabled={disabled}
      onClick={() => dispatch(PREV_MATCH())}
      style={{ borderRadius: 0, padding: '6px 8px' }}
    >
      <MdKeyboardArrowUp style={{ fontSize: 16, verticalAlign: -3 }} />
    </Button>
  );
};
