import { count } from '../../../redux/slices/tables/helpers';
import { FormControl } from 'react-bootstrap';
import { SET_FILTER } from '../../../redux/slices/tables';
import { useDispatch } from 'react-redux';
import { useTableContext } from './hooks/useTableContext';
import { useTableData } from './hooks/useTableData';
import { useTableState } from './hooks/useTableState';

/**
 * The input text controil for the table filter
 */
export const Filter = () => {
  const dispatch = useDispatch();
  const { id } = useTableContext();
  const _count = useTableData(count);
  const filter = useTableState(table => table.filter);
  return (
    <FormControl
      placeholder={`Search ${_count} ${id}…`}
      value={filter}
      onChange={e => dispatch(SET_FILTER({ id, payload: (e.target as HTMLInputElement).value }))}
      autoFocus={true}
    />
  );
};
