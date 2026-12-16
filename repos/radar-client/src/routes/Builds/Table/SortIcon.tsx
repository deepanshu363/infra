import { FaSort, FaSortDown, FaSortUp } from 'react-icons/fa';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithColumnProps } from '../Common/WithColumnProps';

export const SortIcon = ({ column }: WithColumnProps) => {
  let icon;
  const sortColumn = useAppSelector(state => state.builds.sortColumn);
  const sortAscending = useAppSelector(state => state.builds.sortAscending);
  if (column.Name !== sortColumn) {
    icon = <FaSort />;
  } else if (sortAscending) {
    icon = <FaSortUp />;
  } else {
    icon = <FaSortDown />;
  }
  return (
    <span
      className={column.Name === sortColumn ? 'text-body' : 'text-secondary'}
      style={{
        position: 'absolute',
        top: '4px',
        right: 0,
      }}
    >
      {icon}
    </span>
  );
};
