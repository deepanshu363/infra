import { useTableContext } from './hooks/useTableContext';
import { MemoryTableHeadCell } from './MemoryTableHeadCell';

/**
 * Displays the header for a table.
 */
export const MemoryTableHead = () => {
  const { columns, head } = useTableContext();
  const HeadAsElement = head;
  return (
    <thead>
      <HeadAsElement>
        <tr>
          {columns.map((column, index) => (
            <MemoryTableHeadCell key={index} column={column} />
          ))}
        </tr>
      </HeadAsElement>
    </thead>
  );
};
