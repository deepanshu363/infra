import { CSSProperties } from 'react';
import { FaSort, FaSortDown, FaSortUp } from 'react-icons/fa';
import { useTableState } from './hooks/useTableState';

type SortIconProps = {
  column: string;
};

/**
 * Displays the sort icon for a data column in the table header.

 * @param props The component props
 * @param props.column The column specification
 */
export const SortIcon = ({ column }: SortIconProps) => {
  const style: CSSProperties = {
    alignSelf: 'flex-end',
    marginLeft: 5,
    marginBottom: 3,
  };
  const icons = [
    <FaSort className="text-secondary" style={{ ...style }} />,
    <FaSortUp className="text-body" style={style} />,
    <FaSortDown className="text-body" style={style} />,
  ] as const;
  const state = useTableState(table => {
    if (table.sortColumn === column) {
      if (table.sortAscending) {
        return 1;
      } else {
        return 2;
      }
    } else {
      return 0;
    }
  });
  return icons[state];
};
