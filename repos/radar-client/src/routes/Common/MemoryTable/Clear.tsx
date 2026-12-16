import { MdClear } from 'react-icons/md';
import { SET_FILTER } from '../../../redux/slices/tables';
import { useDispatch } from 'react-redux';
import { useTableContext } from './hooks/useTableContext';
import { useTableState } from './hooks/useTableState';

/**
 * Clears the filter when clicked.
 * Only displayed when the filter has a value.
 */
export const Clear = () => {
  const dispatch = useDispatch();
  const filter = useTableState(state => state.filter);
  const { id, help } = useTableContext();
  if (!filter.length) {
    return null;
  }
  return (
    <MdClear
      className="text-danger"
      style={{
        cursor: 'pointer',
        fontSize: 16,
        height: 34,
        padding: 8,
        position: 'absolute',
        right: help ? 40 : 0,
        top: 0,
        width: 34,
        zIndex: 10,
      }}
      onClick={() => dispatch(SET_FILTER({ id, payload: '' }))}
    />
  );
};
