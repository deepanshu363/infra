import { Delete } from './Actions/Delete';
import { Edit } from './Actions/Edit';
import { FETCH_ALL_PERMISSIONS } from '../../../redux/slices/permissions';
import { Footer } from './Footer';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { ProductUser } from '../../../redux/slices/permissions/types';
import { REMOVE_PRODUCT_USER_API } from '../../../redux/epics/permissions/removeProductUserEpic';
import { Toggles } from './Actions/Toggles';
import { UPDATE_PRODUCT_USER_API } from '../../../redux/epics/permissions/updateProductUserEpic';
import { useAppSelector } from '../../../hooks/useSelector';
import { usePermission } from '../../../hooks/usePermissions';
import { WithDisabled } from '../../Common/Form/WithDisabled';

export const EditUsers = () => {
  const productId = useAppSelector(state => state.product.id);
  const unless = !usePermission(REMOVE_PRODUCT_USER_API, productId);
  return (
    <WithDisabled selector={state => state.permissions.managing}>
      <NoPermission
        apis={[UPDATE_PRODUCT_USER_API, REMOVE_PRODUCT_USER_API]}
        item="users"
        productId={productId}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <MemoryTable<ProductUser>
        actions={[<Toggles />]}
        id="product users"
        columns={builder =>
          builder
            .STRING({ field: 'name' })
            .NULLABLE_STRING({ field: 'email' })
            .STRING({
              field: 'group',
              map: group => group.name,
              render: user => <Edit user={user} />,
            })
            .VIRTUAL({
              render: user => <Delete id={user.id} />,
              unless,
            })
        }
        fetch={FETCH_ALL_PERMISSIONS(productId)}
        help={true}
        selectors={{
          data: state => state.permissions.productUsers,
          error: state => state.permissions.error,
          fetching: state => state.permissions.fetchingPermissions,
        }}
      />
      <Footer />
    </WithDisabled>
  );
};
