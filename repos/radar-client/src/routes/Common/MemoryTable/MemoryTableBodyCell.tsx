import { useDispatch } from 'react-redux';
import { TableColumn } from './types';

type MemoryTableBodyCellProps = {
  column: TableColumn<any>;
  row: any;
};

/**
 * Displays a cell in the table given
 * the intersection between a row and a column.
 *
 * @param props The component props
 * @param props.column The column specification
 * @param props.row The row of data
 */
export const MemoryTableBodyCell = ({ column, row }: MemoryTableBodyCellProps) => {
  const dispatch = useDispatch();
  const onClick = () => {
    if (column.action) {
      dispatch(column.action(row));
    }
  };
  const style = {
    cursor: column.action ? 'pointer' : undefined,
    ...column.style,
  };
  if (column.field !== undefined) {
    return (
      <td
        key={column.field}
        title={column.title(row, column.field)}
        style={style}
        onClick={onClick}
      >
        {column.render(row, column.field)}
      </td>
    );
  } else if (!column.unless) {
    return (
      <td style={style} onClick={onClick}>
        {column.render(row)}
      </td>
    );
  } else {
    return null;
  }
};
