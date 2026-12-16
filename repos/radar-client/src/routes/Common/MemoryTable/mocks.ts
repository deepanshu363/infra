import { createElement, Fragment } from 'react';
import { FETCH_ALL_PERMISSIONS } from '../../../redux/slices/permissions';
import { MemoryTableContextValues, VirtualColumn } from './types';
import { TableBuilder } from './columns';
import { TableState } from '../../../redux/slices/tables/types';
import { User } from '../../../redux/slices/permissions/types';

export type ActiveUser = User & {
  active: boolean;
};

export type UseTableDataMock = <R>(
  processor: (data: User[], table: TableState, context: MemoryTableContextValues<ActiveUser>) => R,
  equalityFn: (left: R, right: any) => boolean,
) => R;

export const mockVirtualColumn: VirtualColumn<ActiveUser> = {
  header: () => 'DUMMY',
  render: row => String(row.id),
  style: { fontSize: 24 },
  title: () => undefined,
  unless: false,
};

const builder = new TableBuilder<ActiveUser>();
builder.INTEGER({ field: 'id' });
builder.STRING({ field: 'name' });
builder.NULLABLE_STRING({ field: 'email' });
builder.RELATIVE_DATE({ field: 'lastLogin' });
builder.BOOLEAN({ field: 'active' });

export const mockContext: MemoryTableContextValues<ActiveUser> = {
  id: 'DUMMY',
  fetch: FETCH_ALL_PERMISSIONS(0),
  selectors: {
    data: state => state.permissions.users.map(u => ({ ...u, active: true })),
    error: state => state.permissions.error,
    fetching: state => state.permissions.fetchingPermissions,
  },
  columns: builder.finalize(),
  help: false,
  head: props => createElement(Fragment, props),
};

export const mockUser: ActiveUser = {
  id: 5,
  name: 'DUMMY_USER',
  email: 'dummy_user@trellix.com',
  lastLogin: 'today',
  active: true,
};
