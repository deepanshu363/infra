import { IfAllowed, IfDisallowed } from '../../../Auth/IfAllowed';
import { ProductUser } from '../../../../redux/slices/permissions/types';
import { UPDATE_PRODUCT_USER_API } from '../../../../redux/epics/permissions/updateProductUserEpic';
import { Update } from './Update';
import { useAppSelector } from '../../../../hooks/useSelector';

type EditProps = {
  user: ProductUser;
};

export const Edit = ({ user }: EditProps) => {
  const productId = useAppSelector(state => state.product.id);
  return (
    <>
      <IfAllowed api={UPDATE_PRODUCT_USER_API} productId={productId}>
        <Update user={user} />
      </IfAllowed>
      <IfDisallowed api={UPDATE_PRODUCT_USER_API} productId={productId}>
        {user.group.name}
      </IfDisallowed>
    </>
  );
};
