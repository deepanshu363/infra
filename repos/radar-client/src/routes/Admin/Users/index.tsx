import { FETCH_ALL_PERMISSIONS } from '../../../redux/slices/permissions';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { User } from '../../../redux/slices/permissions/types';

export const Users = () => (
  <MemoryTable<User>
    columns={builder =>
      builder
        .INTEGER({ field: 'id' })
        .STRING({ field: 'name' })
        .NULLABLE_STRING({ field: 'email' })
        .RELATIVE_DATE({ field: 'lastLogin' })
        .BOOLEAN({ field: 'active' })
    }
    fetch={FETCH_ALL_PERMISSIONS(0)}
    help={true}
    id="users"
    selectors={{
      data: state => state.permissions.users,
      error: state => state.permissions.error,
      fetching: state => state.permissions.fetchingPermissions,
    }}
  />
);
