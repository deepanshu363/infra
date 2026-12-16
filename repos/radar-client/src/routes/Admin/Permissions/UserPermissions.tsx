import { Create } from './Actions/Create';
import { CREATE_USER_GROUP_API } from '../../../redux/epics/permissions/createUserGroupEpic';
import { Delete } from './Actions/Delete';
import { DELETE_USER_GROUP_API } from '../../../redux/epics/permissions/deleteUserGroupEpic';
import { Edit } from './Actions/Edit';
import { EDIT_USER_GROUP_API } from '../../../redux/epics/permissions/editUserGroupEpic';
import { EditPermissions } from './Actions/EditPermissions';
import { EditUsers } from './Actions/EditUsers';
import { FETCH_ALL_PERMISSIONS } from '../../../redux/slices/permissions';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { PermissionGroup } from '../../../redux/slices/permissions/types';
import { SHOW_EDIT_PERMISSION_GROUP_MODAL } from '../../../redux/slices/modals';
import { Toggles } from './Actions/Toggles';
import { usePermission } from '../../../hooks/usePermissions';

export const UserPermissions = () => {
  const action = usePermission(EDIT_USER_GROUP_API)
    ? (group: PermissionGroup<number, number>) => SHOW_EDIT_PERMISSION_GROUP_MODAL(group)
    : undefined;
  const unless = !usePermission(DELETE_USER_GROUP_API);
  return (
    <>
      <NoPermission
        apis={[CREATE_USER_GROUP_API, EDIT_USER_GROUP_API, DELETE_USER_GROUP_API]}
        item="user groups"
        style={{ margin: 15, marginBottom: 0 }}
      />
      <MemoryTable<PermissionGroup<number, number>>
        actions={[
          <Toggles />,
          <IfAllowed api={CREATE_USER_GROUP_API}>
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
              render: group => <EditUsers group={group} />,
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
        id="user groups"
        selectors={{
          data: state => state.permissions.groups.UserGroups,
          error: state => state.permissions.error,
          fetching: state => state.permissions.fetchingPermissions,
        }}
      />
    </>
  );
};
