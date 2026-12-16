import { AllPermissions, PermissionGroup, User } from '../../redux/slices/permissions/types';

export const mock_user_1: User = {
  id: 1,
  email: 'user.one@trellix.com',
  lastLogin: '2021-01-01',
  name: 'User One',
  active: true,
};
export const mock_user_2: User = {
  id: 2,
  email: 'user.two@trellix.com',
  lastLogin: '2022-02-02',
  name: 'User Two',
  active: true,
};
export const mock_user_3: User = {
  id: 3,
  email: 'user.three@trellix.com',
  lastLogin: '2023-03-03',
  name: 'User Three',
  active: true,
};

export const mock_user_group: PermissionGroup<string[], User[]> = {
  id: 1,
  name: 'group 1',
  permissions: ['build/build'],
  restricted: true,
  users: [mock_user_1, mock_user_2],
};

export const mock_product_group: PermissionGroup<string[], never> = {
  id: 1,
  name: 'group 1',
  permissions: ['build/build'],
  restricted: true,
};

export const mock_no_permissions: AllPermissions = {
  Groups: {
    ProductGroups: [],
    UserGroups: [],
  },
  Permissions: [],
  Product: [],
  Users: [],
};

export const mock_permissions: AllPermissions = {
  Groups: {
    ProductGroups: [
      {
        id: 1,
        name: 'group 1',
        permissions: 1,
        restricted: true,
      },
      {
        id: 2,
        name: 'group 2',
        permissions: 1,
        restricted: false,
      },
    ],
    UserGroups: [
      {
        id: 3,
        name: 'group 3',
        permissions: 1,
        restricted: true,
        users: 2,
      },
      {
        id: 4,
        name: 'group 4',
        permissions: 1,
        restricted: false,
        users: 2,
      },
    ],
  },
  Permissions: ['build/build', 'signing/signing', 'docker/docker'],
  Product: [
    {
      id: 1,
      name: 'User One',
      email: 'test.user@trellix.com',
      group: {
        id: 3,
        name: 'group 3',
      },
      type: 'LDAP',
    },
  ],
  Users: [mock_user_1, mock_user_2, mock_user_3],
};
