import { shallowEqual } from 'react-redux';
import { TableState } from '../../../../redux/slices/tables/types';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useTableContext } from './useTableContext';

/**
 * This custom hook provides access to the state of a `MemoryTable`.
 * Specifically to the filter, sorting and pagination state.
 *
 * @param selector A redux selector that specifies which part of the data should be returned
 * @param equalityFn A custom equality function to be used when retrieving data from redux
 */
export const useTableState = <T>(
  selector: (state: TableState) => T,
  equalityFn: (left: T, right: any) => boolean = shallowEqual,
): T => {
  const { id } = useTableContext();
  return useAppSelector(state => {
    const table = state.tables.find(t => t.id === id);
    if (!table) {
      throw new Error(`Failed to retrieve state for table '${id}'`);
    } else {
      return selector(table);
    }
  }, equalityFn);
};
