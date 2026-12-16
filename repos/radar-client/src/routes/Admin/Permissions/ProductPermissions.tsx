import { Create } from './Actions/Create';
import { CREATE_PRODUCT_GROUP_API } from '../../../redux/epics/permissions/createProductGroupEpic';
import { Delete } from './Actions/Delete';
import { DELETE_PRODUCT_GROUP_API } from '../../../redux/epics/permissions/deleteProductGroupEpic';
import { Edit } from './Actions/Edit';
import { EDIT_PRODUCT_GROUP_API } from '../../../redux/epics/permissions/editProductGroupEpic';
import { EditPermissions } from './Actions/EditPermissions';
import { FETCH_ALL_PERMISSIONS } from '../../../redux/slices/permissions';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { PermissionGroup } from '../../../redux/slices/permissions/types';
import { SHOW_EDIT_PERMISSION_GROUP_MODAL } from '../../../redux/slices/modals';
import { Toggles } from './Actions/Toggles';
import { usePermission } from '../../../hooks/usePermissions';

export const ProductPermissions = () => {
  const action = usePermission(EDIT_PRODUCT_GROUP_API)
    ? (group: PermissionGroup<number, never>) => SHOW_EDIT_PERMISSION_GROUP_MODAL(group)
    : undefined;
  const unless = !usePermission(DELETE_PRODUCT_GROUP_API);
  return (
    <>
      <NoPermission
        apis={[CREATE_PRODUCT_GROUP_API, EDIT_PRODUCT_GROUP_API, DELETE_PRODUCT_GROUP_API]}
        item="product groups"
        style={{ margin: 15, marginBottom: 0 }}
      />
      <MemoryTable<PermissionGroup<number, never>>
        actions={[
          <Toggles />,
          <IfAllowed api={CREATE_PRODUCT_GROUP_API}>
            <Create />
          </IfAllowed>,
        ]}
        columns={builder =>
          builder
            .STRING({
              field: 'name',
              action,
              render: group => <Edit group={group} />,
            })
            .VIRTUAL({
              render: group => <EditPermissions group={group} />,
            })
            .VIRTUAL({
              render: group => <Delete group={group} />,
              unless,
            })
        }
        fetch={FETCH_ALL_PERMISSIONS(0)}
        help={false}
        id="product groups"
        selectors={{
          data: state => state.permissions.groups.ProductGroups,
          error: state => state.permissions.error,
          fetching: state => state.permissions.fetchingPermissions,
        }}
      />
    </>
  );
};
