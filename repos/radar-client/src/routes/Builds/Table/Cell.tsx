import { CellValue, CellValueProps } from './CellValue';
import { Link } from 'wouter';
import { valueClassName } from '../../../styles/build';

type CellProps = CellValueProps & {
  url: string;
};

export const Cell = ({ column, value, url }: CellProps) => {
  let className = 'text-body';
  if (column.Name === 'Milestone') {
    className = valueClassName(value);
  }
  return (
    <td key={column.Name}>
      <Link to={url} className={className}>
        <CellValue column={column} value={value} />
      </Link>
    </td>
  );
};
