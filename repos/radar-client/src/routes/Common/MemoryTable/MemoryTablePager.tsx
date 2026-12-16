import { SET_PAGE_FOCUS, SET_PAGE_NUMBER, SET_PAGE_SIZE } from '../../../redux/slices/tables';
import { count } from '../../../redux/slices/tables/helpers';
import { Pager } from '../Pager/Pager';
import { useTableContext } from './hooks/useTableContext';
import { useTableData } from './hooks/useTableData';
import { useTableState } from './hooks/useTableState';

/**
 * Displays the pagination controls for a table.
 */
export const MemoryTablePager = () => {
  const { id } = useTableContext();
  const pager = useTableState(state => state.pager);
  const _count = useTableData(count);
  return (
    <Pager
      count={() => _count}
      selector={() => pager}
      actions={{
        focus: payload => SET_PAGE_FOCUS({ id, payload }),
        number: payload => SET_PAGE_NUMBER({ id, payload }),
        size: payload => SET_PAGE_SIZE({ id, payload }),
      }}
    />
  );
};
