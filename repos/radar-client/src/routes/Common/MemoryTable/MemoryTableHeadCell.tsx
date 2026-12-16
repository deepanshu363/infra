import { SET_SORT_ORDER } from '../../../redux/slices/tables';
import { SortIcon } from './SortIcon';
import { TableColumn } from './types';
import { useDispatch } from 'react-redux';
import { useTableContext } from './hooks/useTableContext';

type MemoryTableHeadCellProps = {
  column: TableColumn<any>;
};

/**
 * Displays a cell in the table header.
 *
 * @param props The component props
 * @param props.column The column specification
 */
export const MemoryTableHeadCell = ({ column }: MemoryTableHeadCellProps) => {
  const dispatch = useDispatch();
  const { id } = useTableContext();
  if (column.field !== undefined) {
    return (
      <th
        key={column.field}
        style={{ cursor: 'pointer' }}
        onClick={() => dispatch(SET_SORT_ORDER({ id, payload: column.field }))}
      >
        <div style={{ display: 'flex', justifyContent: 'space-between' }}>
          {column.header}
          <SortIcon column={column.field} />
        </div>
      </th>
    );
  } else if (!column.unless) {
    return <th style={{ width: 0, ...column.style }}>{column.header()}</th>;
  } else {
    return null;
  }
};
