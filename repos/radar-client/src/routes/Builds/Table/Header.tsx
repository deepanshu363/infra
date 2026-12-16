import { HeaderCell } from './HeaderCell';
import { shallowEqual } from 'react-redux';
import { filterColumn } from '../../../utilities/builds';
import { useAppSelector } from '../../../hooks/useSelector';

export const Header = () => {
  const columns = useAppSelector(state => state.builds.columns, shallowEqual);
  const location = useAppSelector(state => state.builds.location, shallowEqual);
  return (
    <thead>
      <tr>
        {columns.filter(filterColumn(location)).map(c => (
          <HeaderCell column={c} key={c.Name} />
        ))}
      </tr>
    </thead>
  );
};
