import { shallowEqual } from 'react-redux';
import { TableState } from '../../../../redux/slices/tables/types';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useTableContext } from './useTableContext';
import { MemoryTableContextValues } from '../types';

/**
 * This custom hoook provides indirect access to the data to be displayed in the `MemoryTable`.
 * The processor function can be used to `apply` filtering, sorting and pagination transformations
 * to the data before collecting the results from redux.
 *
 * Additionally, it is possible to use the processor function to reduce the dataset to a primitive,
 * to check if any data is present or how many rows are available.
 *
 * @param processor The function to process the data to be displayed in the table.
 * @param equalityFn A custom equality function to be used when retrieving data from redux
 */
export const useTableData = <T, R>(
  processor: (data: T[], table: TableState, context: MemoryTableContextValues<T>) => R,
  equalityFn: (left: R, right: any) => boolean = shallowEqual,
): R => {
  const context = useTableContext();
  return useAppSelector(state => {
    const table = state.tables.find(t => t.id === context.id);
    if (!table) {
      throw new Error(`Failed to retrieve data for table '${context.id}'`);
    } else {
      return processor(context.selectors.data(state), table, context);
    }
  }, equalityFn);
};
