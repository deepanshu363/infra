import { MockedFunction, describe, expect, it, vi } from 'vitest';
import reducer, {
  initialState,
  FETCH_ALL_PERMISSIONS,
  FETCH_ALL_PERMISSIONS_FULFILLED,
  FETCH_ALL_PERMISSIONS_REJECTED,
  FETCH_USER_GROUP,
  FETCH_USER_GROUP_FULFILLED,
  FETCH_USER_GROUP_REJECTED,
  FETCH_PRODUCT_GROUP,
  FETCH_PRODUCT_GROUP_FULFILLED,
  FETCH_PRODUCT_GROUP_REJECTED,
  CREATE_PRODUCT_GROUP,
  CREATE_PRODUCT_GROUP_FULFILLED,
  CREATE_PRODUCT_GROUP_REJECTED,
  CREATE_USER_GROUP,
  CREATE_USER_GROUP_FULFILLED,
  CREATE_USER_GROUP_REJECTED,
  EDIT_PRODUCT_GROUP,
  EDIT_PRODUCT_GROUP_FULFILLED,
  EDIT_PRODUCT_GROUP_REJECTED,
  EDIT_USER_GROUP,
  EDIT_USER_GROUP_FULFILLED,
  EDIT_USER_GROUP_REJECTED,
  DELETE_PRODUCT_GROUP,
  DELETE_PRODUCT_GROUP_FULFILLED,
  DELETE_PRODUCT_GROUP_REJECTED,
  DELETE_USER_GROUP,
  DELETE_USER_GROUP_FULFILLED,
  DELETE_USER_GROUP_REJECTED,
  ADD_PRODUCT_USERS,
  ADD_PRODUCT_USERS_FULFILLED,
  ADD_PRODUCT_USERS_REJECTED,
  UPDATE_PRODUCT_USER,
  UPDATE_PRODUCT_USER_FULFILLED,
  UPDATE_PRODUCT_USER_REJECTED,
  REMOVE_PRODUCT_USER,
  REMOVE_PRODUCT_USER_FULFILLED,
  REMOVE_PRODUCT_USER_REJECTED,
  SET_SELECTED_USERS,
  ADD_USERS_TO_GROUP,
  ADD_USERS_TO_GROUP_FULFILLED,
  ADD_USERS_TO_GROUP_REJECTED,
  REMOVE_USERS_FROM_GROUP,
  REMOVE_USERS_FROM_GROUP_FULFILLED,
  REMOVE_USERS_FROM_GROUP_REJECTED,
  ADD_PERMISSIONS_TO_PRODUCT_GROUP,
  ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED,
  ADD_PERMISSIONS_TO_USER_GROUP,
  ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED,
  ADD_PERMISSIONS_TO_GROUP_REJECTED,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED,
  REMOVE_PERMISSIONS_FROM_USER_GROUP,
  REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED,
  REMOVE_PERMISSIONS_FROM_GROUP_REJECTED,
  TOGGLE_PERMISSIONS_GROUP_TYPE,
  SET_PERMISSION_GROUP_NAME,
  TOGGLE_PERMISSIONS_MODE,
  SET_AVAILABLE_FILTER,
  SET_ACTIVE_FILTER,
  SET_AVAILABLE_SELECTED_OPTIONS,
  SET_ACTIVE_SELECTED_OPTIONS,
} from '.';
import { HIDE_MODAL, SHOW_EDIT_PERMISSION_GROUP_MODAL } from '../modals';
import {
  sortProductUsers,
  updateGroupName,
  updateUsersCount,
  updatePermissionsCount,
} from './helpers';
import { AllPermissions, PermissionGroup, ProductUser, User } from './types';

const mockProductUser: ProductUser = {
  id: 1,
  name: 'DUMMY_USER',
  email: 'test.user@trellix.com',
  type: 'LDAP',
  group: { id: 2, name: 'DUMMY_GROUP' },
};

const mockUserGroup: PermissionGroup<number, number> = {
  id: 3,
  name: 'DUMMY_USER_GROUP',
  permissions: 0,
  users: 0,
  restricted: false,
};

const mockProductGroup: PermissionGroup<number, never> = {
  id: 4,
  name: 'DUMMY_PRODUCT_GROUP',
  permissions: 0,
  restricted: false,
};

const mockUser: User = {
  id: 5,
  name: 'DUMMY_USER',
  email: 'dummy_user@trellix.com',
  lastLogin: 'today',
  active: true,
};
const mockAllPermissions: AllPermissions = {
  Groups: {
    ProductGroups: ['DUMMY_PRODUCT_GROUP' as any],
    UserGroups: ['DUMMY_USER_GROUP' as any],
  },
  Permissions: ['DUMMY_PERMISSION'],
  Users: ['DUMMY_USER' as any],
  Product: ['DUMMY_PRODUCT' as any],
};

const sortProductUsersMock = sortProductUsers as MockedFunction<typeof sortProductUsers>;
const updateGroupNameMock = updateGroupName as MockedFunction<typeof updateGroupName>;
const updateUsersCountMock = updateUsersCount as MockedFunction<typeof updateUsersCount>;
const updatePermissionsCountMock = updatePermissionsCount as MockedFunction<
  typeof updatePermissionsCount
>;

vi.mock('./helpers', () => ({
  sortProductUsers: vi.fn(),
  updateGroupName: vi.fn(),
  updateUsersCount: vi.fn(),
  updatePermissionsCount: vi.fn(),
}));

describe('permissions reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('FETCH_ALL_PERMISSIONS', () => {
    expect(
      reducer(
        { ...initialState, ...mockAllPermissions, productId: 123 },
        FETCH_ALL_PERMISSIONS(123),
      ),
    ).toEqual({
      ...initialState,
      ...mockAllPermissions,
      productId: 123,
      fetchingPermissions: true,
    });
  });

  it('FETCH_ALL_PERMISSIONS with product change', () => {
    expect(
      reducer(
        { ...initialState, ...mockAllPermissions, productId: 234 },
        FETCH_ALL_PERMISSIONS(123),
      ),
    ).toEqual({
      ...initialState,
      ...mockAllPermissions,
      productId: 123,
      fetchingPermissions: true,
    });
  });

  it('FETCH_ALL_PERMISSIONS_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, fetchingPermissions: true },
        FETCH_ALL_PERMISSIONS_FULFILLED(mockAllPermissions),
      ),
    ).toEqual({
      ...initialState,
      permissions: ['DUMMY_PERMISSION'],
      users: ['DUMMY_USER'],
      productUsers: ['DUMMY_PRODUCT'],
      groups: {
        ProductGroups: ['DUMMY_PRODUCT_GROUP'],
        UserGroups: ['DUMMY_USER_GROUP'],
      },
    });
  });
  it('FETCH_ALL_PERMISSIONS_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, fetchingPermissions: true },
        FETCH_ALL_PERMISSIONS_REJECTED('OOPS!'),
      ),
    ).toEqual({ ...initialState, error: 'OOPS!' });
  });

  it('FETCH_PRODUCT_GROUP', () => {
    expect(reducer(initialState, FETCH_PRODUCT_GROUP(1))).toEqual({
      ...initialState,
      fetchingGroup: true,
    });
  });
  it('FETCH_PRODUCT_GROUP_FULFILLED', () => {
    const group = { ...mockProductGroup, permissions: ['A', 'B'] };
    expect(
      reducer({ ...initialState, fetchingGroup: true }, FETCH_PRODUCT_GROUP_FULFILLED(group)),
    ).toEqual({ ...initialState, group, active: { users: [], permissions: ['A', 'B'] } });
  });
  it('FETCH_PRODUCT_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, fetchingGroup: true }, FETCH_PRODUCT_GROUP_REJECTED('OOPS!')),
    ).toEqual({ ...initialState, fetchingGroupError: 'OOPS!' });
  });

  it('FETCH_USER_GROUP', () => {
    expect(reducer(initialState, FETCH_USER_GROUP(1))).toEqual({
      ...initialState,
      fetchingGroup: true,
    });
  });
  it('FETCH_USER_GROUP_FULFILLED', () => {
    const group = { ...mockProductGroup, permissions: ['A', 'B'], users: [mockUser] };
    expect(
      reducer({ ...initialState, fetchingGroup: true }, FETCH_USER_GROUP_FULFILLED(group)),
    ).toEqual({ ...initialState, group, active: { users: [mockUser], permissions: ['A', 'B'] } });
  });
  it('FETCH_USER_GROUP_FULFILLED without users', () => {
    const group = { ...mockProductGroup, permissions: ['A', 'B'] };
    expect(
      reducer({ ...initialState, fetchingGroup: true }, FETCH_USER_GROUP_FULFILLED(group)),
    ).toEqual({ ...initialState, group, active: { users: [], permissions: ['A', 'B'] } });
  });
  it('FETCH_USER_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, fetchingGroup: true }, FETCH_USER_GROUP_REJECTED('OOPS!')),
    ).toEqual({ ...initialState, fetchingGroupError: 'OOPS!' });
  });

  it('SET_PERMISSION_GROUP_NAME', () => {
    expect(reducer(initialState, SET_PERMISSION_GROUP_NAME('DUMMY'))).toEqual({
      ...initialState,
      form: { ...initialState.form, name: 'DUMMY' },
    });
  });

  it('CREATE_PRODUCT_GROUP', () => {
    expect(reducer({ ...initialState, form: mockProductGroup }, CREATE_PRODUCT_GROUP())).toEqual({
      ...initialState,
      managing: true,
      form: mockProductGroup,
    });
  });
  it('CREATE_PRODUCT_GROUP_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true, form: mockProductGroup },
        CREATE_PRODUCT_GROUP_FULFILLED(123),
      ),
    ).toEqual({
      ...initialState,
      groups: {
        ...initialState.groups,
        ProductGroups: [{ ...mockProductGroup, id: 123 }],
      },
      form: mockProductGroup,
    });
  });
  it('CREATE_PRODUCT_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, CREATE_PRODUCT_GROUP_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('CREATE_USER_GROUP', () => {
    expect(reducer({ ...initialState, form: mockProductGroup }, CREATE_USER_GROUP())).toEqual({
      ...initialState,
      managing: true,
      form: mockProductGroup,
    });
  });
  it('CREATE_USER_GROUP_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true, form: mockUserGroup },
        CREATE_USER_GROUP_FULFILLED(123),
      ),
    ).toEqual({
      ...initialState,
      groups: {
        ...initialState.groups,
        UserGroups: [{ ...mockUserGroup, id: 123 }],
      },
      form: mockUserGroup,
    });
  });
  it('CREATE_USER_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, CREATE_USER_GROUP_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('EDIT_PRODUCT_GROUP', () => {
    expect(reducer({ ...initialState, form: mockProductGroup }, EDIT_PRODUCT_GROUP())).toEqual({
      ...initialState,
      managing: true,
      form: mockProductGroup,
    });
  });
  it('EDIT_PRODUCT_GROUP_FULFILLED', () => {
    const groups = [{ ...mockProductGroup, name: 'NEW_NAME' }];
    updateGroupNameMock.mockImplementationOnce(() => groups);
    expect(
      reducer(
        { ...initialState, managing: true, form: mockProductGroup },
        EDIT_PRODUCT_GROUP_FULFILLED(),
      ),
    ).toEqual({
      ...initialState,
      groups: {
        ...initialState.groups,
        ProductGroups: groups,
      },
      form: mockProductGroup,
    });
  });
  it('EDIT_PRODUCT_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, EDIT_PRODUCT_GROUP_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('EDIT_USER_GROUP', () => {
    expect(reducer({ ...initialState, form: mockUserGroup }, EDIT_USER_GROUP())).toEqual({
      ...initialState,
      managing: true,
      form: mockUserGroup,
    });
  });
  it('EDIT_USER_GROUP_FULFILLED', () => {
    const groups = [{ ...mockUserGroup, name: 'NEW_NAME' }];
    updateGroupNameMock.mockImplementationOnce(() => groups);
    expect(
      reducer(
        { ...initialState, managing: true, form: mockUserGroup },
        EDIT_USER_GROUP_FULFILLED(),
      ),
    ).toEqual({
      ...initialState,
      groups: {
        ...initialState.groups,
        UserGroups: groups,
      },
      form: mockUserGroup,
    });
  });
  it('EDIT_USER_GROUP_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, EDIT_USER_GROUP_REJECTED('OOPS!'))).toEqual(
      initialState,
    );
  });

  it('DELETE_PRODUCT_GROUP', () => {
    expect(reducer(initialState, DELETE_PRODUCT_GROUP(1))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('DELETE_PRODUCT_GROUP_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          groups: {
            ...initialState.groups,
            ProductGroups: [mockProductGroup],
          },
        },
        DELETE_PRODUCT_GROUP_FULFILLED(4),
      ),
    ).toEqual(initialState);
  });
  it('DELETE_PRODUCT_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, DELETE_PRODUCT_GROUP_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('DELETE_USER_GROUP', () => {
    expect(reducer(initialState, DELETE_USER_GROUP(1))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('DELETE_USER_GROUP_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          groups: {
            ...initialState.groups,
            UserGroups: [mockUserGroup],
          },
        },
        DELETE_USER_GROUP_FULFILLED(3),
      ),
    ).toEqual(initialState);
  });
  it('DELETE_USER_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, DELETE_USER_GROUP_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('ADD_PRODUCT_USERS', () => {
    expect(
      reducer(initialState, ADD_PRODUCT_USERS({ groupId: 4, productId: 2, userIds: [5] })),
    ).toEqual({ ...initialState, managing: true });
  });
  it('ADD_PRODUCT_USERS_FULFILLED', () => {
    sortProductUsersMock.mockImplementationOnce(g => g);
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          groups: {
            ...initialState.groups,
            ProductGroups: [mockProductGroup],
          },
          users: [mockUser],
          active: {
            users: [mockUser],
            permissions: [],
          },
        },
        ADD_PRODUCT_USERS_FULFILLED({ groupId: 4, productId: 2, userIds: [5] }),
      ),
    ).toEqual({
      ...initialState,
      groups: {
        ...initialState.groups,
        ProductGroups: [mockProductGroup],
      },
      productUsers: [
        {
          id: 5,
          name: 'DUMMY_USER',
          email: 'dummy_user@trellix.com',
          type: 'Unknown',
          group: {
            id: 4,
            name: 'DUMMY_PRODUCT_GROUP',
          },
        },
      ],
      users: [mockUser],
    });
  });
  it('ADD_PRODUCT_USERS_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, ADD_PRODUCT_USERS_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('UPDATE_PRODUCT_USER', () => {
    expect(
      reducer(initialState, UPDATE_PRODUCT_USER({ groupId: 4, productId: 2, userId: 1 })),
    ).toEqual({ ...initialState, managing: true });
  });
  it('UPDATE_PRODUCT_USER_FULFILLED', () => {
    sortProductUsersMock.mockImplementationOnce(g => g);
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          groups: {
            ...initialState.groups,
            ProductGroups: [mockProductGroup],
          },
          productUsers: [mockProductUser, { ...mockProductUser, id: 7 }],
        },
        UPDATE_PRODUCT_USER_FULFILLED({ groupId: 4, productId: 2, userId: 1 }),
      ),
    ).toEqual({
      ...initialState,
      groups: {
        ...initialState.groups,
        ProductGroups: [mockProductGroup],
      },
      productUsers: [
        { ...mockProductUser, group: { id: 4, name: 'DUMMY_PRODUCT_GROUP' } },
        { ...mockProductUser, id: 7 },
      ],
    });
  });
  it('UPDATE_PRODUCT_USER_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, UPDATE_PRODUCT_USER_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('REMOVE_PRODUCT_USER', () => {
    expect(reducer(initialState, REMOVE_PRODUCT_USER({ productId: 2, userIds: [1] }))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('REMOVE_PRODUCT_USER_FULFILLED', () => {
    sortProductUsersMock.mockImplementationOnce(g => g);
    expect(
      reducer(
        { ...initialState, managing: true, productUsers: [mockProductUser] },
        REMOVE_PRODUCT_USER_FULFILLED({ productId: 2, userIds: [1] }),
      ),
    ).toEqual({ ...initialState, productUsers: [] });
  });
  it('REMOVE_PRODUCT_USER_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, REMOVE_PRODUCT_USER_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('SET_SELECTED_USERS', () => {
    expect(reducer(initialState, SET_SELECTED_USERS([mockUser]))).toEqual({
      ...initialState,
      active: { users: [mockUser], permissions: [] },
    });
  });

  it('ADD_USERS_TO_GROUP', () => {
    expect(reducer(initialState, ADD_USERS_TO_GROUP(['DUMMY_USER']))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('ADD_USERS_TO_GROUP_FULFILLED', () => {
    updateUsersCountMock.mockImplementationOnce(() => [{ ...mockUserGroup, users: 9 }]);
    expect(
      reducer(
        { ...initialState, managing: true, users: [mockUser] },
        ADD_USERS_TO_GROUP_FULFILLED(['DUMMY_USER']),
      ),
    ).toEqual({
      ...initialState,
      users: [mockUser],
      active: { users: [mockUser], permissions: [] },
      groups: {
        ProductGroups: [],
        UserGroups: [
          {
            id: 3,
            name: 'DUMMY_USER_GROUP',
            permissions: 0,
            restricted: false,
            users: 9,
          },
        ],
      },
    });
  });
  it('ADD_USERS_TO_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, ADD_USERS_TO_GROUP_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('REMOVE_USERS_FROM_GROUP', () => {
    expect(reducer(initialState, REMOVE_USERS_FROM_GROUP(['DUMMY_USER']))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('REMOVE_USERS_FROM_GROUP_FULFILLED', () => {
    updateUsersCountMock.mockImplementationOnce(() => [{ ...mockUserGroup, users: 9 }]);
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          users: [mockUser],
          active: { users: [mockUser], permissions: [] },
        },
        REMOVE_USERS_FROM_GROUP_FULFILLED(['DUMMY_USER']),
      ),
    ).toEqual({
      ...initialState,
      users: [mockUser],
      groups: {
        ProductGroups: [],
        UserGroups: [
          {
            id: 3,
            name: 'DUMMY_USER_GROUP',
            permissions: 0,
            restricted: false,
            users: 9,
          },
        ],
      },
    });
  });
  it('REMOVE_USERS_FROM_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, REMOVE_USERS_FROM_GROUP_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('ADD_PERMISSIONS_TO_PRODUCT_GROUP', () => {
    expect(reducer(initialState, ADD_PERMISSIONS_TO_PRODUCT_GROUP(['DUMMY_USER']))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED', () => {
    updatePermissionsCountMock.mockImplementationOnce(() => [{ ...mockUserGroup, permissions: 9 }]);
    expect(
      reducer(
        { ...initialState, managing: true, permissions: ['PERMISSION'] },
        ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED(['DUMMY_PERMISSION']),
      ),
    ).toEqual({
      ...initialState,
      active: { users: [], permissions: ['DUMMY_PERMISSION'] },
      groups: {
        ProductGroups: [
          {
            id: 3,
            name: 'DUMMY_USER_GROUP',
            permissions: 9,
            restricted: false,
            users: 0,
          },
        ],
        UserGroups: [],
      },
      permissions: ['PERMISSION'],
    });
  });
  it('ADD_PERMISSIONS_TO_USER_GROUP', () => {
    expect(reducer(initialState, ADD_PERMISSIONS_TO_USER_GROUP(['DUMMY_PERMISSION']))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED', () => {
    updatePermissionsCountMock.mockImplementationOnce(() => [{ ...mockUserGroup, permissions: 9 }]);
    expect(
      reducer(
        { ...initialState, managing: true, permissions: ['PERMISSION'] },
        ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED(['DUMMY_PERMISSION']),
      ),
    ).toEqual({
      ...initialState,
      active: { users: [], permissions: ['DUMMY_PERMISSION'] },
      groups: {
        ProductGroups: [],
        UserGroups: [
          {
            id: 3,
            name: 'DUMMY_USER_GROUP',
            permissions: 9,
            restricted: false,
            users: 0,
          },
        ],
      },
      permissions: ['PERMISSION'],
    });
  });
  it('ADD_PERMISSIONS_TO_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, ADD_PERMISSIONS_TO_GROUP_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP', () => {
    expect(
      reducer(initialState, REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP(['DUMMY_PERMISSION'])),
    ).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED', () => {
    updatePermissionsCountMock.mockImplementationOnce(() => [{ ...mockUserGroup, permissions: 9 }]);
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          permissions: ['DUMMY_PERMISSION'],
          active: { users: [], permissions: ['DUMMY_PERMISSION'] },
        },
        REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED(['DUMMY_PERMISSION']),
      ),
    ).toEqual({
      ...initialState,
      groups: {
        ProductGroups: [
          {
            id: 3,
            name: 'DUMMY_USER_GROUP',
            permissions: 9,
            restricted: false,
            users: 0,
          },
        ],
        UserGroups: [],
      },
      permissions: ['DUMMY_PERMISSION'],
    });
  });
  it('REMOVE_PERMISSIONS_FROM_USER_GROUP', () => {
    expect(reducer(initialState, REMOVE_PERMISSIONS_FROM_USER_GROUP(['DUMMY_PERMISSION']))).toEqual(
      {
        ...initialState,
        managing: true,
      },
    );
  });
  it('REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED', () => {
    updatePermissionsCountMock.mockImplementationOnce(() => [{ ...mockUserGroup, permissions: 9 }]);
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          permissions: ['DUMMY_PERMISSION'],
          active: { users: [], permissions: ['DUMMY_PERMISSION'] },
        },
        REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED(['DUMMY_PERMISSION']),
      ),
    ).toEqual({
      ...initialState,
      groups: {
        ProductGroups: [],
        UserGroups: [
          {
            id: 3,
            name: 'DUMMY_USER_GROUP',
            permissions: 9,
            restricted: false,
            users: 0,
          },
        ],
      },
      permissions: ['DUMMY_PERMISSION'],
    });
  });
  it('REMOVE_PERMISSIONS_FROM_GROUP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, REMOVE_PERMISSIONS_FROM_GROUP_REJECTED('OOPS!')),
    ).toEqual(initialState);
  });

  it('TOGGLE_PERMISSIONS_GROUP_TYPE to user', () => {
    expect(reducer({ ...initialState, type: 'Product' }, TOGGLE_PERMISSIONS_GROUP_TYPE())).toEqual(
      initialState,
    );
  });

  it('TOGGLE_PERMISSIONS_GROUP_TYPE to product', () => {
    expect(reducer(initialState, TOGGLE_PERMISSIONS_GROUP_TYPE())).toEqual({
      ...initialState,
      type: 'Product',
    });
  });

  it('TOGGLE_PERMISSIONS_MODE to edit', () => {
    expect(reducer({ ...initialState, mode: 'Add' }, TOGGLE_PERMISSIONS_MODE())).toEqual(
      initialState,
    );
  });

  it('TOGGLE_PERMISSIONS_MODE to add', () => {
    expect(reducer(initialState, TOGGLE_PERMISSIONS_MODE())).toEqual({
      ...initialState,
      mode: 'Add',
    });
  });

  it('SET_AVAILABLE_FILTER', () => {
    expect(reducer(initialState, SET_AVAILABLE_FILTER('DUMMY'))).toEqual({
      ...initialState,
      filters: {
        ...initialState.filters,
        available: 'DUMMY',
      },
    });
  });

  it('SET_ACTIVE_FILTER', () => {
    expect(reducer(initialState, SET_ACTIVE_FILTER('DUMMY'))).toEqual({
      ...initialState,
      filters: {
        ...initialState.filters,
        active: 'DUMMY',
      },
    });
  });

  it('SET_AVAILABLE_SELECTED_OPTIONS', () => {
    expect(reducer(initialState, SET_AVAILABLE_SELECTED_OPTIONS(['DUMMY']))).toEqual({
      ...initialState,
      selected: {
        ...initialState.selected,
        available: ['DUMMY'],
      },
    });
  });

  it('SET_ACTIVE_SELECTED_OPTIONS', () => {
    expect(reducer(initialState, SET_ACTIVE_SELECTED_OPTIONS(['DUMMY']))).toEqual({
      ...initialState,
      selected: {
        ...initialState.selected,
        active: ['DUMMY'],
      },
    });
  });

  it('HIDE_MODAL', () => {
    expect(
      reducer(
        { ...initialState, active: { ...initialState.active, users: [mockUser] } },
        HIDE_MODAL(),
      ),
    ).toEqual(initialState);
  });

  it('SHOW_EDIT_PERMISSION_GROUP_MODAL when create', () => {
    expect(reducer(initialState, SHOW_EDIT_PERMISSION_GROUP_MODAL(mockUserGroup))).toEqual({
      ...initialState,
      form: mockUserGroup,
    });
  });

  it('SHOW_EDIT_PERMISSION_GROUP_MODAL when edit', () => {
    expect(
      reducer({ ...initialState, form: mockUserGroup }, SHOW_EDIT_PERMISSION_GROUP_MODAL()),
    ).toEqual(initialState);
  });
});
