import { Add } from './Actions/Add';
import { ADD_PRODUCT_USERS_API } from '../../../redux/epics/permissions/addProductUsersEpic';
import { FETCH_ALL_PERMISSIONS } from '../../../redux/slices/permissions';
import { Footer } from './Footer';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { Toggles } from './Actions/Toggles';
import { useAppSelector } from '../../../hooks/useSelector';
import { usePermission } from '../../../hooks/usePermissions';
import { User } from '../../../redux/slices/permissions/types';
import { WithDisabled } from '../../Common/Form/WithDisabled';

export const AddUsers = () => {
  const productId = useAppSelector(state => state.product.id);
  const unless = !usePermission(ADD_PRODUCT_USERS_API, productId);
  return (
    <WithDisabled selector={state => state.permissions.managing}>
      <NoPermission
        apis={[ADD_PRODUCT_USERS_API]}
        item="users"
        productId={productId}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <MemoryTable<User>
        actions={[<Toggles />]}
        id="available users"
        columns={builder =>
          builder
            .STRING({ field: 'name' })
            .NULLABLE_STRING({ field: 'email' })
            .VIRTUAL({
              render: user => <Add id={user.id} />,
              unless,
            })
        }
        fetch={FETCH_ALL_PERMISSIONS(productId)}
        help={false}
        selectors={{
          data: state =>
            state.permissions.users.filter(
              u => state.permissions.productUsers.map(pu => pu.id).indexOf(u.id) === -1,
            ),
          error: state => state.permissions.error,
          fetching: state => state.permissions.fetchingPermissions,
        }}
      />
      <Footer />
    </WithDisabled>
  );
};
