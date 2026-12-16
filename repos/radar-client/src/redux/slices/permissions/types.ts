export type PermissionGroup<P, U> = {
  id: number;
  name: string;
  permissions: P;
  restricted: boolean;
  users?: U;
};

export type PermissionGroups = {
  ProductGroups: PermissionGroup<number, never>[];
  UserGroups: PermissionGroup<number, number>[];
};

export type User = {
  email: string | null;
  id: number;
  lastLogin: string;
  name: string;
  active: boolean;
};

export type ProductUser = {
  group: {
    id: number;
    name: string;
  };
  id: number;
  name: string;
  email: string | null;
  type: string;
};

export type PermissionGroupType = 'User' | 'Product';
export type PermissionMode = 'Add' | 'Edit';

export type PermissionsState = {
  productId: number;
  managing: boolean;
  error: string;
  groups: PermissionGroups;
  users: User[];
  permissions: string[];
  fetchingPermissions: boolean;
  group?: PermissionGroup<string[], User[]>;
  fetchingGroup: boolean;
  fetchingGroupError: string;
  productUsers: ProductUser[];
  active: {
    users: User[];
    permissions: string[];
  };
  type: PermissionGroupType;
  mode: PermissionMode;
  form: PermissionGroup<number, number> | PermissionGroup<number, never>;
  filters: {
    available: string;
    active: string;
  };
  selected: {
    available: string[];
    active: string[];
  };
};

export type AddProductUserRequest = {
  groupId: number;
  productId: number;
  userIds: number[];
};
export type UpdateProductUserRequest = {
  groupId: number;
  productId: number;
  userId: number;
};
export type RemoveProductUserRequest = {
  productId: number;
  userIds: number[];
};

export type AllPermissions = {
  Permissions: string[];
  Users: User[];
  Groups: PermissionGroups;
  Product: ProductUser[];
};
