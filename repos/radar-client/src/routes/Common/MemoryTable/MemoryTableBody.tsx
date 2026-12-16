import { apply, getDataColumns } from '../../../redux/slices/tables/helpers';
import { arrayEqualByProps } from '../../../utilities/comparators';
import { MemoryTableBodyCell } from './MemoryTableBodyCell';
import { useTableContext } from './hooks/useTableContext';
import { useTableData } from './hooks/useTableData';

/**
 * Displays the body of a table
 */
export const MemoryTableBody = () => {
  const { columns } = useTableContext();
  const rows = useTableData(
    apply,
    arrayEqualByProps<any>(getDataColumns(columns).map(c => c.field)),
  );
  return (
    <tbody>
      {rows.map((row, index) => (
        <tr key={index}>
          {columns.map((column, index) => (
            <MemoryTableBodyCell key={index} column={column} row={row} />
          ))}
        </tr>
      ))}
    </tbody>
  );
};
