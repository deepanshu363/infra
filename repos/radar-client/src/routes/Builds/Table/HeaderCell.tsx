import startCase from 'lodash/startCase';
import { SortIcon } from './SortIcon';
import { useDispatch } from 'react-redux';
import { BUILDS_TABLE_SET_SORT_COLUMN } from '../../../redux/slices/builds';
import { WithColumnProps } from '../Common/WithColumnProps';

export const HeaderCell = ({ column }: WithColumnProps) => {
  const dispatch = useDispatch();
  return (
    <th
      style={{
        // shrink numberic columns to make more space for strings
        width: column.Type === 'Int32' || column.Name === 'ComponentVersion' ? '1px' : '',
        verticalAlign: 'top',
        padding: '2px 13px 2px 5px',
        cursor: 'pointer',
      }}
      key={column.Name}
      onClick={() => dispatch(BUILDS_TABLE_SET_SORT_COLUMN(column.Name))}
    >
      {startCase(column.Name)}
      <SortIcon column={column} />
    </th>
  );
};
