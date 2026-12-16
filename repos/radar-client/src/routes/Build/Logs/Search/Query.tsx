import { FormControl } from 'react-bootstrap';
import { NEXT_MATCH, SET_QUERY } from '../../../../redux/slices/logs';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * Displays the search query
 */
export const Query = () => {
  const dispatch = useDispatch();
  const value = useAppSelector(state => state.logs.query);
  return (
    <FormControl
      className="bg-transparent"
      onChange={e => dispatch(SET_QUERY((e.target as HTMLInputElement).value))}
      onKeyDown={e => {
        if (e.key === 'Enter') {
          dispatch(NEXT_MATCH());
        }
      }}
      placeholder="Search console log…"
      style={{ paddingRight: 55 }}
      type="text"
      value={value}
    />
  );
};
