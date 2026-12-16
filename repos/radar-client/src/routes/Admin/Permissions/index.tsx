import { useAppSelector } from '../../../hooks/useSelector';
import { ProductPermissions } from './ProductPermissions';
import { UserPermissions } from './UserPermissions';

export const Permissions = () => {
  const type = useAppSelector(state => state.permissions.type);
  if (type === 'Product') {
    return <ProductPermissions />;
  } else {
    return <UserPermissions />;
  }
};
