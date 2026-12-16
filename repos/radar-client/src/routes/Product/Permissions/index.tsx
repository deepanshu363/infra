import { AddUsers } from './AddUsers';
import { EditUsers } from './EditUsers';
import { useAppSelector } from '../../../hooks/useSelector';

export const ProductPermissions = () => {
  const type = useAppSelector(state => state.permissions.mode);
  if (type === 'Add') {
    return <AddUsers />;
  } else {
    return <EditUsers />;
  }
};
